cmake_minimum_required(VERSION 3.5)
project(oss_entry)

add_library(entry SHARED napi_init.cpp)

add_library(oss SHARED IMPORTED)
set_target_properties(oss PROPERTIES
    IMPORTED_LOCATION ${CMAKE_CURRENT_SOURCE_DIR}/../../../libs/arm64-v8a/liboss.so)

target_link_libraries(entry PUBLIC libace_napi.z.so libhilog_ndk.z.so oss)
