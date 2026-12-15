#ifndef RANDPICK_OPTION_STORE_H
#define RANDPICK_OPTION_STORE_H

#include <stddef.h>

/*
 * 选项池模块。
 *
 * 职责：把文本行保存在堆内存中，供随机抽取使用；容量按需翻倍扩容。
 *
 * 对外约定：
 *   1. 接口只使用 C 原生类型，不向调用方暴露内部结构；
 *   2. 存入时复制一份文本，调用方的缓冲区随后可以释放或改写；
 *   3. 空池、越界下标都不会导致崩溃。
 */

/* 向池尾追加一个选项：成功返回 0，失败（内存不足或参数为空）返回 -1，
   失败时池内容保持不变。 */
int option_store_add(const char *utf8_text);

/* 清空池中全部选项并释放内存，之后可以继续添加。 */
void option_store_clear(void);

/* 返回当前选项数量。 */
size_t option_store_count(void);

/* 按下标取选项（从 0 开始）；越界或空池返回 NULL。 */
const char *option_store_get(size_t index);

#endif /* RANDPICK_OPTION_STORE_H */
