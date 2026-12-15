/*
 * RandPick 主程序。
 *
 * 职责：初始化平台输入输出、打印启动提示、循环读取命令并交给命令解析模块。
 * 具体的 read / process / clear 逻辑都在 cli.c 与各功能模块中，主程序不承担业务逻辑。
 */

#include "cli.h"
#include "platform_io.h"
#include "rng_picker.h"

int main(void) {
    if (io_init() != 0) {
        io_write_err("初始化失败：无法准备标准输入输出。\n");
        return 1;
    }

    /* 随机种子只播种一次：同一进程内多次 process 会得到不同结果 */
    rng_seed_from_time();

    io_write_out("=== RandPick 随机选项抽取器 ===\n");
    io_write_out("输入 help 查看用法，输入 quit 退出。\n");

    for (;;) {
        char *line = NULL;
        int status;
        int action;

        /* 提示符只在真正的控制台窗口显示，管道模式下保持输出干净 */
        if (io_in_is_console()) {
            io_write_out("RandPick> ");
        }

        status = io_read_line(&line);
        if (status == 0) {
            io_write_out("\n");
            break;
        }
        if (status < 0) {
            io_write_err("读取命令失败，程序退出。\n");
            return 1;
        }

        action = cli_execute(line);
        io_free_line(line);
        if (action == 1) {
            break;
        }
    }

    return 0;
}
