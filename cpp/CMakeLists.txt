cmake_minimum_required(VERSION 3.18.1)
project("nodebridge")

# libnode.so จาก nodejs-mobile (setup.mjs ดาวน์โหลดมาไว้ที่ app/libnode/bin/<abi>/)
add_library(node SHARED IMPORTED)
set_target_properties(node PROPERTIES
    IMPORTED_LOCATION ${CMAKE_CURRENT_SOURCE_DIR}/../../../libnode/bin/${ANDROID_ABI}/libnode.so)

add_library(nodebridge SHARED nodebridge.cpp)
target_link_libraries(nodebridge node log)
