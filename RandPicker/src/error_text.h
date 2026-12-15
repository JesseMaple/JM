#ifndef RANDPICK_ERROR_TEXT_H
#define RANDPICK_ERROR_TEXT_H

#include <stddef.h>

/*
 * 错误文本模块：把 errno 数值翻译成普通用户能看懂的中文原因。
 *
 * 说明：不同平台的 errno 数值并不完全一致，因此以“符号名”为键查表，
 * 查不到时回退到通用描述，保证任何数值都能输出一段可读文本。
 */

/* 返回 errno 对应的中文原因（静态字符串，调用方不需要释放）。 */
const char *error_text_reason(int errno_value);

/* 返回 errno 的符号名，例如 "ENOENT"；无法识别返回 NULL。 */
const char *error_text_symbol(int errno_value);

/* 生成“中文原因 [errno=符号(数值)]”形式的说明文本，成功返回 0。 */
int error_text_describe(int errno_value, char *buffer, size_t buffer_size);

#endif /* RANDPICK_ERROR_TEXT_H */
