cmake_minimum_required(VERSION 3.22)
project(katari_pdf CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
# The app finds PDFium beside the library on Android, and loads it first on the desktop.
set(CMAKE_SKIP_RPATH ON)

set(pdfium_library ${PDFIUM_DIR}/lib/libpdfium.so)
configure_file(${pdfium_library} ${CMAKE_CURRENT_BINARY_DIR}/libpdfium.so COPYONLY)
add_library(pdfium SHARED IMPORTED)
set_target_properties(pdfium PROPERTIES
    IMPORTED_LOCATION ${pdfium_library}
    INTERFACE_INCLUDE_DIRECTORIES ${PDFIUM_DIR}/include
)

add_library(katari_pdf SHARED
    bindings/document_bindings.cpp
    bindings/outline_bindings.cpp
    bindings/page_bindings.cpp
    bindings/text_bindings.cpp
    bindings/link_bindings.cpp
    bindings/picture_bindings.cpp
    files/descriptor_file.cpp
    pages/open_page.cpp
    pages/page_drawing.cpp
    pages/rendered_picture.cpp
)
target_include_directories(katari_pdf PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
if(NOT ANDROID)
    target_include_directories(katari_pdf PRIVATE ${JNI_INCLUDE_DIR} ${JNI_INCLUDE_DIR}/linux)
endif()
target_compile_options(katari_pdf PRIVATE -Wall -Wextra -Werror -fvisibility=hidden -ffunction-sections)
target_link_libraries(katari_pdf PRIVATE pdfium)
# Keeps the C++ runtime's symbols from clashing with other copies loaded in the process.
target_link_options(katari_pdf PRIVATE
    -Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/exports.map
    -Wl,--gc-sections
    -Wl,--no-undefined
    -Wl,--strip-all
)
