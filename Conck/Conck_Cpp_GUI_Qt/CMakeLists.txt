# ============================================================================
#  Conck_Cpp_GUI_Qt
#  Qt 6 动态链接（官方预编译共享库 / DLL）+ C++26
# ============================================================================
cmake_minimum_required(VERSION 3.30)

project(Conck_Cpp_GUI_Qt LANGUAGES CXX)

# ----------------------------------------------------------------------------
# 1. Qt 安装位置
#    自动查找，优先顺序：
#      1) 命令行 -DQT_KIT=...
#      2) 环境变量 QTDIR
#      3) 常见安装目录（C:/Qt、D:/Qt、E:/Qt、%USERPROFILE%/Qt 等）
#      4) 以上都找不到时，交给 find_package(Qt6) 按 CMAKE_PREFIX_PATH / Qt6_DIR 查找
#    两台电脑路径不同也不需要改文件。
# ----------------------------------------------------------------------------
set(QT_KIT "" CACHE PATH "Qt6 kit 目录（留空则自动查找）")

# 校验一个候选路径是不是合法的 Qt kit
function(_conck_check_qt_kit path out_valid)
    if(EXISTS "${path}/lib/cmake/Qt6/Qt6Config.cmake")
        set(${out_valid} TRUE PARENT_SCOPE)
    else()
        set(${out_valid} FALSE PARENT_SCOPE)
    endif()
endfunction()

set(_qt_valid FALSE)

# 1) 命令行 -DQT_KIT
if(QT_KIT)
    _conck_check_qt_kit("${QT_KIT}" _qt_valid)
    if(NOT _qt_valid)
        message(STATUS "QT_KIT='${QT_KIT}' 不是有效的 Qt kit，继续自动查找")
        set(QT_KIT "")
    endif()
endif()

# 2) 环境变量 QTDIR
if(NOT _qt_valid AND DEFINED ENV{QTDIR} AND NOT "$ENV{QTDIR}" STREQUAL "")
    _conck_check_qt_kit("$ENV{QTDIR}" _qt_valid)
    if(_qt_valid)
        set(QT_KIT "$ENV{QTDIR}")
    else()
        message(STATUS "环境变量 QTDIR='$ENV{QTDIR}' 不是有效的 Qt kit，继续自动查找")
    endif()
endif()

# 3) 常见安装目录：找 <root>/<版本>/<kit>/lib/cmake/Qt6/Qt6Config.cmake
if(NOT _qt_valid)
    if(MSVC)
        set(_qt_kit_pattern "*msvc*")
    else()
        set(_qt_kit_pattern "*mingw*")
    endif()

    foreach(_qt_root
            "C:/Qt" "D:/Qt" "E:/Qt"
            "$ENV{USERPROFILE}/Qt"
            "D:/codetool/Qt" "E:/codetool/Qt"
            "C:/Program Files/Qt")
        if(EXISTS "${_qt_root}")
            file(GLOB _qt_configs
                "${_qt_root}/*/${_qt_kit_pattern}/lib/cmake/Qt6/Qt6Config.cmake")
            if(NOT _qt_configs)
                file(GLOB _qt_configs
                    "${_qt_root}/*/*/lib/cmake/Qt6/Qt6Config.cmake")
            endif()
            if(_qt_configs)
                list(SORT _qt_configs)
                list(LENGTH _qt_configs _qt_count)
                math(EXPR _qt_last "${_qt_count} - 1")
                list(GET _qt_configs ${_qt_last} _qt_cfg)
                string(REGEX REPLACE "/lib/cmake/Qt6/Qt6Config.cmake$" "" QT_KIT "${_qt_cfg}")
                set(_qt_valid TRUE)
                break()
            endif()
        endif()
    endforeach()
endif()

if(NOT _qt_valid)
    # 4) 让 find_package 自己按 CMAKE_PREFIX_PATH / Qt6_DIR 找；
    #    找不到时由下面的 find_package 报错。
    message(STATUS "未在常见目录中找到 Qt6，尝试通过 CMAKE_PREFIX_PATH / Qt6_DIR 查找")
else()
    message(STATUS "使用 Qt kit: ${QT_KIT}")
    list(APPEND CMAKE_PREFIX_PATH "${QT_KIT}")
    list(APPEND CMAKE_PROGRAM_PATH "${QT_KIT}/bin")   # moc / uic / rcc / windeployqt
endif()

# ----------------------------------------------------------------------------
# 2. C++ 标准：C++26
# ----------------------------------------------------------------------------
# 编译器/CMake 支持的最高标准。MSVC 下 CXX23 会被映射为 /std:c++latest，
# 已经开启最新预览特性；如果这里超出 CMake 认识的范围（例如对 MSVC 写 26），
# try_compile 的测试工程会在生成阶段失败。
if(CMAKE_CXX_STANDARD_LATEST VERSION_LESS 26)
    message(STATUS "CMake 只支持到 C++${CMAKE_CXX_STANDARD_LATEST}，改用该标准")
    set(CMAKE_CXX_STANDARD ${CMAKE_CXX_STANDARD_LATEST})
else()
    set(CMAKE_CXX_STANDARD 26)
endif()
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)             # 用 -std=c++26，而不是 -std=gnu++26

set(CMAKE_EXPORT_COMPILE_COMMANDS ON)     # 生成 compile_commands.json 给 CLion / clangd

# ----------------------------------------------------------------------------
# 3. Qt 的 moc / uic / rcc 自动化
#    Q_OBJECT、.ui、.qrc 都要靠这些工具生成代码，缺一不可。
# ----------------------------------------------------------------------------
set(CMAKE_AUTOMOC ON)
set(CMAKE_AUTOUIC ON)
set(CMAKE_AUTORCC ON)

# ----------------------------------------------------------------------------
# 4. 查找 Qt 模块
#    Qt6::Core / Qt6::Gui / Qt6::Widgets 是 IMPORTED 目标，链接到
#    Qt6Core.dll / Qt6Gui.dll / Qt6Widgets.dll 的导入库（libQt6Core.a 等）。
#    这就是“动态链接”：可执行文件里没有 Qt 的代码副本，运行时才加载 Qt DLL。
#    —— 前提是 QT_KIT 指向共享库版本的 Qt；静态 Qt kit 会走静态链接。
# ----------------------------------------------------------------------------
find_package(Qt6 REQUIRED COMPONENTS Core Gui Widgets)
find_package(Qt6 REQUIRED COMPONENTS Core Gui Widgets Sql)
qt_standard_project_setup()               # Qt 6.3+：统一设置 AUTOMOC / AUTOUIC 等

# ----------------------------------------------------------------------------
# 5. 目标
# ----------------------------------------------------------------------------
add_executable(Conck_Cpp_GUI_Qt
        Conck_Cpp_GUI_Qt/main.cpp
        Conck_Cpp_GUI_Qt/MainWindow.cpp
        Conck_Cpp_GUI_Qt/MainWindow.h
        Conck_Cpp_GUI_Qt/ContactInfoController.cpp
        Conck_Cpp_GUI_Qt/ContactInfoController.h
        Conck_Cpp_GUI_Qt/NoRectException.cpp
        Conck_Cpp_GUI_Qt/NoRectException.h
        Conck_Cpp_GUI_Qt/CICer.cpp
        Conck_Cpp_GUI_Qt/CICer.h
        Conck_Cpp_GUI_Qt/ContactEventHandler.cpp
        Conck_Cpp_GUI_Qt/ContactEventHandler.h
        Conck_Cpp_GUI_Qt/Contact.cpp
        Conck_Cpp_GUI_Qt/Contact.h
        Conck_Cpp_GUI_Qt/ContactDisplayCard.cpp
        Conck_Cpp_GUI_Qt/ContactDisplayCard.h)

target_link_libraries(Conck_Cpp_GUI_Qt PRIVATE
    Qt6::Core
    Qt6::Gui
    Qt6::Widgets          # 只写 Qt6::Widgets 也行，它已经隐含 Core 和 Gui
    Qt6::Sql
)

# 想做纯窗口程序（不弹控制台）时把下面这行打开。
# 注意：那之后入口点变成 WinMain，main() 仍可用，因为 Qt 的
#       Qt6::EntryPoint 提供了 WinMain 包装；调试输出要改用 qDebug()。
# set_target_properties(Conck_Cpp_GUI_Qt PROPERTIES WIN32_EXECUTABLE ON)

# ----------------------------------------------------------------------------
# 6. 运行期部署：把 Qt DLL 复制到 exe 旁边
#    动态链接的程序启动时必须能加载 Qt6Core.dll 等，否则会报
#    “无法启动此程序，因为计算机中丢失 Qt6Core.dll”。
#    windeployqt 会把 Qt DLL + platforms 插件 + MinGW 运行时一起拷过来，
#    这样在 CLion 里直接点运行就能跑，不用改 PATH。
#
#    注意：windeployqt 对“还没用到任何 Qt 符号的 exe”会报
#    “does not seem to be a Qt executable”，所以这里用一段小脚本包一层，
#    部署失败只警告、不中断构建。
# ----------------------------------------------------------------------------
option(QT_DEPLOY_ON_BUILD "构建后运行 windeployqt，把 Qt DLL 复制到可执行文件目录" ON)

if(WIN32 AND QT_DEPLOY_ON_BUILD)
    if(QT_KIT)
        find_program(QT_DEPLOY_TOOL NAMES windeployqt windeployqt6
            HINTS "${QT_KIT}/bin" NO_DEFAULT_PATH)
    else()
        find_program(QT_DEPLOY_TOOL NAMES windeployqt windeployqt6)
    endif()

    if(QT_DEPLOY_TOOL)
        set(_qt_deploy_script "${CMAKE_BINARY_DIR}/qt_windeployqt.cmake")
        file(WRITE "${_qt_deploy_script}" [=[
# 由 CMakeLists.txt 在 configure 阶段生成：调用 windeployqt，失败不中断构建
execute_process(
    COMMAND "${WINDEPLOYQT}" --no-translations --no-opengl-sw "${EXE}"
    WORKING_DIRECTORY "${EXE_DIR}"
    RESULT_VARIABLE _qt_deploy_result
    OUTPUT_VARIABLE _qt_deploy_out
    ERROR_VARIABLE  _qt_deploy_err)
if(NOT _qt_deploy_result EQUAL 0)
    message(WARNING
        "windeployqt 返回 ${_qt_deploy_result}，已跳过 Qt DLL 部署。\n"
        "常见原因：该 exe 目前还没有引用任何 Qt 符号（does not seem to be a Qt executable）。\n"
        "输出：${_qt_deploy_out}${_qt_deploy_err}")
endif()
]=])

        add_custom_command(TARGET Conck_Cpp_GUI_Qt POST_BUILD
            COMMAND ${CMAKE_COMMAND}
                    "-DWINDEPLOYQT=${QT_DEPLOY_TOOL}"
                    "-DEXE=$<TARGET_FILE:Conck_Cpp_GUI_Qt>"
                    "-DEXE_DIR=$<TARGET_FILE_DIR:Conck_Cpp_GUI_Qt>"
                    -P "${_qt_deploy_script}"
            VERBATIM
            COMMENT "windeployqt：部署 Qt 动态库（DLL）到可执行文件目录")
    else()
        message(WARNING
            "找不到 windeployqt，运行前请手动把 Qt 的 bin 目录加入 PATH。")
    endif()
endif()
