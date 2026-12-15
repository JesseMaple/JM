#ifndef RANDPICK_FILE_LOADER_H
#define RANDPICK_FILE_LOADER_H

#include <stddef.h>

/*
 * 文件加载模块：按行读取 UTF-8 文本文件。
 *
 * 规则：
 *   1. 正常行原样作为选项返回（行尾的换行符与 CR 已去掉）；
 *   2. 空行、纯空白行：忽略，计入 ignored；
 *   3. 单行读取失败（行内含 NUL 字节、单行超过 1 MiB）：跳过该行，
 *      计入 failed，继续读取后面的行；
 *   4. 文件打不开：返回 -1 并通过 out_errno 带出 errno 数值，调用方的内存池不受影响。
 *
 * 所有输出参数都可以传 NULL，表示调用方不需要该结果。
 */

/* 单行最大字节数，超过即视为该行读取失败 */
#define FILE_LOADER_MAX_LINE_BYTES (1024u * 1024u)

/*
 * 加载文件。
 * 返回 0：成功（可能一行有效内容都没有）；
 * 返回 -1：文件打不开，*out_errno 为 errno 数值；
 * 返回 -2：内存不足；
 * 返回 -3：读取过程中发生输入输出错误。
 * 成功时 *out_lines 必须用 file_loader_free_lines 释放。
 */
int file_loader_load(const char *utf8_path,
                     char ***out_lines,
                     size_t *out_count,
                     size_t *out_ignored,
                     size_t *out_failed,
                     int *out_errno);

/* 释放 file_loader_load 返回的行数组。 */
void file_loader_free_lines(char **lines, size_t count);

#endif /* RANDPICK_FILE_LOADER_H */
