cmake_minimum_required(VERSION 3.22)
project(pure_android NONE)

if(NOT DEFINED PURE_ROOT)
    get_filename_component(PURE_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../../../.." ABSOLUTE)
endif()

set(PORTABLEKIT_ANDROID_APP ON CACHE BOOL "" FORCE)

if(SDL3_ROOT)
    set(SDL_SHARED ON CACHE BOOL "" FORCE)
    set(SDL_STATIC OFF CACHE BOOL "" FORCE)
    set(SDL_TEST OFF CACHE BOOL "" FORCE)
    add_subdirectory("${SDL3_ROOT}" "${CMAKE_BINARY_DIR}/sdl3")
    list(APPEND CMAKE_PREFIX_PATH "${CMAKE_BINARY_DIR}/sdl3" "${SDL3_ROOT}")
endif()

add_subdirectory("${PURE_ROOT}" "${CMAKE_BINARY_DIR}/pure")