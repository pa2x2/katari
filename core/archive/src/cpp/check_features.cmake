# libarchive's build leaves out a library it doesn't find without failing, and archives compressed with it, or whose
# names need converting to UTF-8 (iconv, as in older Japanese comic archives), would then not open in the app.
file(READ ${CONFIG_HEADER} config)
foreach(feature HAVE_LIBZ HAVE_LIBBZ2 HAVE_LIBLZMA HAVE_LIBZSTD HAVE_LIBLZ4 HAVE_ICONV)
    if(NOT config MATCHES "#define ${feature} 1")
        message(FATAL_ERROR "libarchive was configured without ${feature}; see ${CONFIG_HEADER}")
    endif()
endforeach()
