cmake_minimum_required(VERSION 3.21)
project(Calculator C)

# Calculator 用 C23
set(CMAKE_C_STANDARD 23)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_C_EXTENSIONS OFF)

# 源码是 UTF-8：让编译器也按 UTF-8 读源码、生成字符串常量
if(MSVC)
    add_compile_options(/utf-8)
else()
    add_compile_options(-finput-charset=UTF-8 -fexec-charset=UTF-8)
endif()

# JCBase 作为子项目：静态库，不需要测试和安装规则
set(JCBASE_BUILD_SHARED OFF CACHE BOOL "" FORCE)
set(JCBASE_BUILD_TESTS  OFF CACHE BOOL "" FORCE)
set(JCBASE_INSTALL      OFF CACHE BOOL "" FORCE)
set(JCBASE_ASAN         OFF CACHE BOOL "" FORCE)

add_subdirectory(lib/JCBase)

add_executable(Calculator main.c
        parser.c
        parser.h)

# 静态链接：jcbase 会把头文件目录和 JCBASE_STATIC 宏一并传给 Calculator
target_link_libraries(Calculator PRIVATE jcbase)

# 解析器用到 pow / hypot / atan2 等数学函数，非 MSVC 需要链接 libm
if(NOT MSVC)
    target_link_libraries(Calculator PRIVATE m)
endif()
