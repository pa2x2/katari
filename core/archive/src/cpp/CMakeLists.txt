# Builds the libarchive the desktop app reads archives with, with zlib, bzip2, xz (liblzma), zstd and lz4 built in, so
# it needs nothing but glibc and opens the same archives whatever libraries a system has. It exports only libarchive's
# own functions: the compression libraries inside never stand in for, or get replaced by, the system's copies other
# libraries in the process load.
#
# It reads every format and filter libarchive has without further libraries, which covers what the local source opens:
# zip, RAR (RAR5 included), 7z and tar, and the epubs and comic book archives that are one of those. Left out are the
# crypto libraries (only AES-encrypted zip and 7z need them) and the XML parsers (only xar needs them).
cmake_minimum_required(VERSION 3.22)
project(katari_libarchive C)

include(ExternalProject)

# The compression libraries are installed here, where libarchive's build finds them.
set(prefix ${CMAKE_BINARY_DIR}/prefix)

# Builds the CMake project in source_dir, with the options after it, and installs it into the prefix.
function(add_component name source_dir)
    ExternalProject_Add(${name}
        SOURCE_DIR ${source_dir}
        CMAKE_ARGS
            -DCMAKE_TOOLCHAIN_FILE=${CMAKE_TOOLCHAIN_FILE}
            -DCMAKE_MAKE_PROGRAM=${CMAKE_MAKE_PROGRAM}
            -DCMAKE_BUILD_TYPE=Release
            -DCMAKE_POSITION_INDEPENDENT_CODE=ON
            -DCMAKE_FIND_ROOT_PATH=${prefix}
            -DCMAKE_INSTALL_PREFIX=${prefix}
            -DCMAKE_INSTALL_LIBDIR=lib
            ${ARGN}
    )
endfunction()

add_component(zlib ${ZLIB_SOURCE_DIR} -DZLIB_BUILD_SHARED=OFF -DZLIB_BUILD_TESTING=OFF)
add_component(xz ${XZ_SOURCE_DIR}
    -DBUILD_SHARED_LIBS=OFF -DXZ_NLS=OFF -DXZ_DOC=OFF -DXZ_TOOL_XZ=OFF -DXZ_TOOL_XZDEC=OFF -DXZ_TOOL_LZMADEC=OFF
    -DXZ_TOOL_LZMAINFO=OFF -DXZ_TOOL_SCRIPTS=OFF
)
add_component(zstd ${ZSTD_SOURCE_DIR}/build/cmake
    -DZSTD_BUILD_SHARED=OFF -DZSTD_BUILD_PROGRAMS=OFF -DZSTD_BUILD_TESTS=OFF -DZSTD_MULTITHREAD_SUPPORT=OFF
    -DZSTD_LEGACY_SUPPORT=OFF
)
add_component(lz4 ${LZ4_SOURCE_DIR}/build/cmake -DBUILD_SHARED_LIBS=OFF -DBUILD_STATIC_LIBS=ON -DLZ4_BUILD_CLI=OFF)

# bzip2 1.0.8 builds with a plain Makefile only.
add_library(bz2 STATIC
    ${BZIP2_SOURCE_DIR}/blocksort.c
    ${BZIP2_SOURCE_DIR}/huffman.c
    ${BZIP2_SOURCE_DIR}/crctable.c
    ${BZIP2_SOURCE_DIR}/randtable.c
    ${BZIP2_SOURCE_DIR}/compress.c
    ${BZIP2_SOURCE_DIR}/decompress.c
    ${BZIP2_SOURCE_DIR}/bzlib.c
)
target_compile_definitions(bz2 PRIVATE _FILE_OFFSET_BITS=64)
set_target_properties(bz2 PROPERTIES POSITION_INDEPENDENT_CODE ON ARCHIVE_OUTPUT_DIRECTORY ${prefix}/lib)
file(COPY ${BZIP2_SOURCE_DIR}/bzlib.h DESTINATION ${prefix}/include)

# Without a pkg-config, libarchive's build looks for libraries in the prefix alone.
add_component(libarchive ${LIBARCHIVE_SOURCE_DIR}
    -DPKG_CONFIG_EXECUTABLE=
    -DBUILD_SHARED_LIBS=ON
    -DENABLE_OPENSSL=OFF -DENABLE_MBEDTLS=OFF -DENABLE_NETTLE=OFF -DENABLE_CNG=OFF -DENABLE_MD=OFF -DENABLE_LIBB2=OFF
    -DENABLE_LZO=OFF -DENABLE_LIBXML2=OFF -DENABLE_BSDXML=OFF -DENABLE_EXPAT=OFF -DENABLE_PCREPOSIX=OFF
    -DENABLE_PCRE2POSIX=OFF -DENABLE_LIBGCC=OFF -DENABLE_ACL=OFF -DENABLE_XATTR=OFF
    -DENABLE_TAR=OFF -DENABLE_CPIO=OFF -DENABLE_CAT=OFF -DENABLE_UNZIP=OFF -DENABLE_TEST=OFF
    -DENABLE_ZLIB=ON -DENABLE_BZip2=ON -DENABLE_LZMA=ON -DENABLE_ZSTD=ON -DENABLE_LZ4=ON -DENABLE_ICONV=ON
    -DPOSIX_REGEX_LIB=LIBC
    "-DCMAKE_SHARED_LINKER_FLAGS=-Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/exports.map -Wl,--strip-all"
)
add_dependencies(libarchive zlib bz2 xz zstd lz4)
ExternalProject_Get_Property(libarchive BINARY_DIR)
ExternalProject_Add_Step(libarchive check_features
    COMMAND ${CMAKE_COMMAND} -DCONFIG_HEADER=${BINARY_DIR}/config.h
        -P ${CMAKE_CURRENT_SOURCE_DIR}/check_features.cmake
    DEPENDEES configure
    DEPENDERS build
)

add_custom_target(library ALL
    COMMAND ${CMAKE_COMMAND} -E copy ${prefix}/lib/libarchive.so ${CMAKE_BINARY_DIR}/libarchive.so
    DEPENDS libarchive
)
