#ifndef RANDPICK_CLI_H
#define RANDPICK_CLI_H

/*
 * 命令解析模块。
 *
 * 对外只暴露一个接口：把一整行文本交给 cli_execute，
 * 由它完成命令识别、参数解析与各功能模块的调用。
 */

/* 执行一条命令：返回 0 继续等待下一条命令，返回 1 表示用户要求退出。 */
int cli_execute(const char *line);

#endif /* RANDPICK_CLI_H */
