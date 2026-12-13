# ============================================================================
#  Conck_Cpp_GUI_Qt
#  Qt 6 动态链接（官方预编译共享库 / DLL）+ C++26
# ============================================================================
cmake_minimum_required(VERSION 3.30)

project(Conck_Cpp_GUI_Qt LANGUAGES CXX)

# ----------------------------------------------------------------------------
# 1. Qt 安装位置
#    E:\AmberDeveloperTools\Coder\Qt 下装了多个 kit：
#      6.12.0/msvc2022_64、6.12.1/msvc2022_64、6.12.1/mingw_64、
#      6.12.1/llvm-mingw_64 ...
#    默认用 6.12.1 的 mingw_64：它是共享库(QT_CONFIG += shared)版本，
#    与 CLion 自带的 MinGW-w64 GCC 15.2 匹配，不用额外配 MSVC 环境。
#    换 kit（例如 msvc2022_64）只需要改下面这一行。
# ----------------------------------------------------------------------------
set(QT_KIT "E:/AmberDeveloperTools/Coder/Qt/6.12.1/mingw_64"
    CACHE PATH "Qt6 kit 目录（必须是共享库/动态链接版本的 Qt 安装目录）")

if(NOT EXISTS "${QT_KIT}/lib/cmake/Qt6/Qt6Config.cmake")
    message(FATAL_ERROR
        "在 QT_KIT='${QT_KIT}' 下找不到 lib/cmake/Qt6/Qt6Config.cmake。\n"
        "请把 QT_KIT 改成实际的 Qt kit 目录（包含 bin/ 与 lib/cmake/Qt6/ 的那一层）。")
endif()

list(APPEND CMAKE_PREFIX_PATH "${QT_KIT}")
list(APPEND CMAKE_PROGRAM_PATH "${QT_KIT}/bin")   # moc / uic / rcc / windeployqt

# ----------------------------------------------------------------------------
# 2. C++ 标准：C++26
# ----------------------------------------------------------------------------
set(CMAKE_CXX_STANDARD 26)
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
qt_standard_project_setup()               # Qt 6.3+：统一设置 AUTOMOC / AUTOUIC 等

# ----------------------------------------------------------------------------
# 5. 目标
# ----------------------------------------------------------------------------
add_executable(Conck_Cpp_GUI_Qt main.cpp
        MainWindow.cpp
        MainWindow.h
        OperationWindow.cpp
        OperationWindow.h
        OperationInfo.cpp
        OperationInfo.h)

target_link_libraries(Conck_Cpp_GUI_Qt PRIVATE
    Qt6::Core
    Qt6::Gui
    Qt6::Widgets          # 只写 Qt6::Widgets 也行，它已经隐含 Core 和 Gui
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
    find_program(QT_DEPLOY_TOOL NAMES windeployqt windeployqt6
        HINTS "${QT_KIT}/bin" NO_DEFAULT_PATH)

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
            "在 ${QT_KIT}/bin 下找不到 windeployqt，运行前请手动把该目录加入 PATH。")
    endif()
endif()
