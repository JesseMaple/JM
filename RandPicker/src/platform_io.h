#ifndef RANDPICK_PLATFORM_IO_H
#define RANDPICK_PLATFORM_IO_H

#include <wchar.h>

/*
 * 平台输入输出模块。
 *
 * 职责：屏蔽 Windows 控制台与管道（重定向）在字符编码上的差异：
 *   1. 控制台窗口使用 WriteConsoleW / ReadConsoleW（宽字符），避免 GBK 代码页把中文弄乱；
 *   2. 管道、文件重定向使用 UTF-8 字节，便于自动化测试做字节级比对；
 *   3. 文件路径统一转换为宽字符，保证中文路径可用。
 *
 * 接口约定：只使用 C 原生类型（int、char *、wchar_t *、size_t 等），
 * 返回值 0 表示成功，-1（或负数）表示失败。
 */

/* 初始化标准输入输出环境，成功返回 0。 */
int io_init(void);

/* 标准输出是否连接到控制台窗口（是返回 1，否返回 0）。 */
int io_out_is_console(void);

/* 标准输入是否连接到控制台窗口（是返回 1，否返回 0）。 */
int io_in_is_console(void);

/* 把 UTF-8 文本写到标准输出，成功返回 0。 */
int io_write_out(const char *utf8_text);

/* 把 UTF-8 文本写到标准错误，成功返回 0。 */
int io_write_err(const char *utf8_text);

/* 按 UTF-8 格式串格式化后写到标准输出，成功返回 0。 */
int io_printf_out(const char *utf8_format, ...);

/* 按 UTF-8 格式串格式化后写到标准错误，成功返回 0。 */
int io_printf_err(const char *utf8_format, ...);

/*
 * 读取一行命令（不含换行符）。
 * 返回 1：读取成功，*out_line 指向堆内存，调用方需用 io_free_line 释放；
 * 返回 0：输入结束（EOF / Ctrl+Z）；
 * 返回 -1：读取失败。
 */
int io_read_line(char **out_line);

/* 释放 io_read_line 返回的行。 */
void io_free_line(char *line);

/* UTF-8 转宽字符，成功返回 0，结果由调用方释放。 */
int io_utf8_to_wide(const char *utf8_text, wchar_t **out_wide);

/* 宽字符转 UTF-8，成功返回 0，结果由调用方释放。 */
int io_wide_to_utf8(const wchar_t *wide_text, char **out_utf8);

#endif /* RANDPICK_PLATFORM_IO_H */
