/*
 * 错误文本模块实现。
 *
 * 只覆盖打开文件时最常见的几类错误；未覆盖的数值统一回退为
 * “未知错误”，并把原始 errno 数值交给调用方展示，便于排查。
 */

#include "error_text.h"

#include <errno.h>
#include <stdio.h>
#include <string.h>

/* 一条 errno 映射记录 */
typedef struct {
    int code;
    const char *symbol;
    const char *reason;
} error_entry;

/*
 * 映射表：用 #ifdef 保护，避免在某些平台上宏不存在导致编译失败。
 * 排序无要求，查找时遍历比较。
 */
static const error_entry ERROR_ENTRIES[] = {
#ifdef ENOENT
    { ENOENT, "ENOENT", "文件或路径不存在" },
#endif
#ifdef EACCES
    { EACCES, "EACCES", "没有访问权限，或文件正被其他程序占用" },
#endif
#ifdef EPERM
    { EPERM, "EPERM", "操作不被允许，权限不足" },
#endif
#ifdef EISDIR
    { EISDIR, "EISDIR", "指定的是目录，不是文件" },
#endif
#ifdef ENAMETOOLONG
    { ENAMETOOLONG, "ENAMETOOLONG", "路径或文件名过长" },
#endif
#ifdef EMFILE
    { EMFILE, "EMFILE", "当前进程打开的文件数已达上限" },
#endif
#ifdef ENFILE
    { ENFILE, "ENFILE", "系统打开的文件总数已达上限" },
#endif
#ifdef ENOMEM
    { ENOMEM, "ENOMEM", "内存不足" },
#endif
#ifdef EINVAL
    { EINVAL, "EINVAL", "路径参数非法（例如包含不允许的字符）" },
#endif
#ifdef ELOOP
    { ELOOP, "ELOOP", "路径中的符号链接层数过多" },
#endif
#ifdef ENOSPC
    { ENOSPC, "ENOSPC", "磁盘空间不足" },
#endif
#ifdef EROFS
    { EROFS, "EROFS", "文件系统为只读，无法写入" },
#endif
#ifdef EIO
    { EIO, "EIO", "发生输入输出错误" },
#endif
};

/* 表中记录条数 */
static size_t error_entry_count(void) {
    return sizeof(ERROR_ENTRIES) / sizeof(ERROR_ENTRIES[0]);
}

const char *error_text_reason(int errno_value) {
    size_t index;
    for (index = 0; index < error_entry_count(); index++) {
        if (ERROR_ENTRIES[index].code == errno_value) {
            return ERROR_ENTRIES[index].reason;
        }
    }
    return "未知错误（请参考系统描述）";
}

const char *error_text_symbol(int errno_value) {
    size_t index;
    for (index = 0; index < error_entry_count(); index++) {
        if (ERROR_ENTRIES[index].code == errno_value) {
            return ERROR_ENTRIES[index].symbol;
        }
    }
    return NULL;
}

int error_text_describe(int errno_value, char *buffer, size_t buffer_size) {
    int written;

    if (buffer == NULL || buffer_size == 0) {
        return -1;
    }

    if (error_text_symbol(errno_value) != NULL) {
        written = snprintf(buffer, buffer_size,
                           "%s [errno=%s(%d)]",
                           error_text_reason(errno_value),
                           error_text_symbol(errno_value),
                           errno_value);
    } else {
        written = snprintf(buffer, buffer_size,
                           "%s [errno=%d]",
                           error_text_reason(errno_value),
                           errno_value);
    }

    if (written < 0 || (size_t)written >= buffer_size) {
        return -1;
    }
    return 0;
}
