/*
 * 选项池模块实现。
 *
 * 内部使用“指针数组 + 每条选项独立堆内存”的结构：
 *   - 扩容时只搬移指针，不搬移字符串，添加操作的平均成本接近 O(1)；
 *   - 所有字符串由本模块复制并持有，调用方无需保持原缓冲区有效。
 */

#include "option_store.h"

#include <stdint.h>
#include <stdlib.h>
#include <string.h>

/* 初始容量，容量不足时按 2 倍增长 */
#define OPTION_STORE_INITIAL_CAPACITY 16

/* 模块内部状态，不对外暴露 */
static char **g_items = NULL;
static size_t g_count = 0;
static size_t g_capacity = 0;

/* 复制一份 UTF-8 文本到新申请的堆内存，失败返回 NULL */
static char *duplicate_text(const char *text) {
    size_t length = strlen(text);
    char *copy = (char *)malloc(length + 1);
    if (copy == NULL) {
        return NULL;
    }
    memcpy(copy, text, length + 1);
    return copy;
}

/* 保证至少有 needed 个槽位，成功返回 0 */
static int ensure_capacity(size_t needed) {
    size_t new_capacity;
    char **grown;

    if (needed <= g_capacity) {
        return 0;
    }

    new_capacity = (g_capacity == 0) ? OPTION_STORE_INITIAL_CAPACITY : g_capacity;
    while (new_capacity < needed) {
        /* 防止容量翻倍时溢出 */
        if (new_capacity > SIZE_MAX / 2) {
            return -1;
        }
        new_capacity *= 2;
    }

    /* 防止“槽位数 × 指针大小”溢出 */
    if (new_capacity > SIZE_MAX / sizeof(char *)) {
        return -1;
    }

    grown = (char **)realloc(g_items, new_capacity * sizeof(char *));
    if (grown == NULL) {
        return -1;
    }
    g_items = grown;
    g_capacity = new_capacity;
    return 0;
}

int option_store_add(const char *utf8_text) {
    char *copy;

    if (utf8_text == NULL) {
        return -1;
    }

    /* 先扩容再复制：任何一步失败都不会留下半条选项 */
    if (ensure_capacity(g_count + 1) != 0) {
        return -1;
    }

    copy = duplicate_text(utf8_text);
    if (copy == NULL) {
        return -1;
    }

    g_items[g_count] = copy;
    g_count++;
    return 0;
}

void option_store_clear(void) {
    size_t index;
    for (index = 0; index < g_count; index++) {
        free(g_items[index]);
    }
    free(g_items);
    g_items = NULL;
    g_count = 0;
    g_capacity = 0;
}

size_t option_store_count(void) {
    return g_count;
}

const char *option_store_get(size_t index) {
    if (index >= g_count) {
        return NULL;
    }
    return g_items[index];
}
