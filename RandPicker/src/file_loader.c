/*
 * 文件加载模块实现。
 *
 * 读取策略：
 *   - 以二进制方式逐字节读取，这样能识别行内的 NUL 字节（文本模式下会被当作字符串结束）；
 *   - 行缓冲按需扩容，单行超过 1 MiB 时标记失败并丢弃该行剩余内容；
 *   - 只从文件开头剥离 UTF-8 BOM，行尾只去掉一个 CR；
 *   - 任何一行的失败都不会中断整个文件的加载。
 */

#include "file_loader.h"

#include <errno.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "platform_io.h"

#ifdef _WIN32
#include <wchar.h>
#endif

/* 行缓冲初始容量 */
#define LINE_INITIAL_CAPACITY 128

/* 模块内部使用的行缓冲 */
typedef struct {
    char *data;
    size_t length;
    size_t capacity;
    int has_nul;    /* 行内出现 NUL 字节 */
    int too_long;   /* 超过单行上限 */
} line_buffer;

/* 用完一行后重置标记，缓冲区保留复用 */
static void line_buffer_reset(line_buffer *buffer) {
    buffer->length = 0;
    buffer->has_nul = 0;
    buffer->too_long = 0;
}

/* 保证缓冲区至少还能放下 need 个字节 */
static int line_buffer_reserve(line_buffer *buffer, size_t need) {
    size_t new_capacity;
    char *grown;

    if (buffer->capacity >= need) {
        return 0;
    }
    new_capacity = (buffer->capacity == 0) ? LINE_INITIAL_CAPACITY : buffer->capacity;
    while (new_capacity < need) {
        new_capacity *= 2;
    }
    grown = (char *)realloc(buffer->data, new_capacity);
    if (grown == NULL) {
        return -1;
    }
    buffer->data = grown;
    buffer->capacity = new_capacity;
    return 0;
}

/* 追加一个字节 */
static int line_buffer_append(line_buffer *buffer, int byte) {
    if (line_buffer_reserve(buffer, buffer->length + 2) != 0) {
        return -1;
    }
    buffer->data[buffer->length++] = (char)byte;
    return 0;
}

/* 补上字符串结束符 */
static int line_buffer_terminate(line_buffer *buffer) {
    if (line_buffer_reserve(buffer, buffer->length + 1) != 0) {
        return -1;
    }
    buffer->data[buffer->length] = '\0';
    return 0;
}

/* 用宽字符路径打开文件，返回 NULL 时 errno 已被 CRT 设置 */
static FILE *open_file_for_reading(const char *utf8_path) {
#ifdef _WIN32
    wchar_t *wide_path = NULL;
    FILE *file;
    if (io_utf8_to_wide(utf8_path, &wide_path) != 0) {
        errno = EINVAL;
        return NULL;
    }
    file = _wfopen(wide_path, L"rb");
    free(wide_path);
    return file;
#else
    return fopen(utf8_path, "rb");
#endif
}

/*
 * 读取一行到行缓冲。
 * 返回 1：读到一行（内容可能被标记为超长或含 NUL，由调用方判断）；
 * 返回 0：文件结束；
 * 返回 -1：输入输出错误；
 * 返回 -2：内存不足。
 */
static int read_one_line(FILE *file, line_buffer *buffer) {
    int saw_any_byte = 0;
    int ch;

    line_buffer_reset(buffer);

    for (;;) {
        ch = fgetc(file);
        if (ch == EOF) {
            if (ferror(file)) {
                return -1;
            }
            if (!saw_any_byte) {
                return 0;
            }
            break;
        }
        saw_any_byte = 1;
        if (ch == '\n') {
            break;
        }
        /* 已判定超长的行：只等待换行，避免继续占用内存 */
        if (buffer->too_long) {
            continue;
        }
        if (ch == 0) {
            buffer->has_nul = 1;
            continue;
        }
        if (buffer->length >= FILE_LOADER_MAX_LINE_BYTES) {
            buffer->too_long = 1;
            continue;
        }
        if (line_buffer_append(buffer, ch) != 0) {
            return -2;
        }
    }

    /* 去掉行尾的 CR（兼容 CRLF 换行） */
    if (!buffer->too_long && buffer->length > 0 && buffer->data[buffer->length - 1] == '\r') {
        buffer->length--;
    }
    if (line_buffer_terminate(buffer) != 0) {
        return -2;
    }
    return 1;
}

/* 仅从文件第一行剥离 UTF-8 BOM */
static void strip_utf8_bom(line_buffer *buffer) {
    if (buffer->too_long || buffer->has_nul || buffer->length < 3) {
        return;
    }
    if ((unsigned char)buffer->data[0] == 0xEF
        && (unsigned char)buffer->data[1] == 0xBB
        && (unsigned char)buffer->data[2] == 0xBF) {
        memmove(buffer->data, buffer->data + 3, buffer->length - 3);
        buffer->length -= 3;
        buffer->data[buffer->length] = '\0';
    }
}

/* 判断空行或纯空白行（空格、制表符、垂直制表符、换页符） */
static int is_blank_line(const char *text, size_t length) {
    size_t index;
    if (length == 0) {
        return 1;
    }
    for (index = 0; index < length; index++) {
        if (text[index] != ' ' && text[index] != '\t'
            && text[index] != '\v' && text[index] != '\f') {
            return 0;
        }
    }
    return 1;
}

/* 复制一段指定长度的文本 */
static char *duplicate_bytes(const char *text, size_t length) {
    char *copy = (char *)malloc(length + 1);
    if (copy == NULL) {
        return NULL;
    }
    memcpy(copy, text, length);
    copy[length] = '\0';
    return copy;
}

/* 保证行数组至少有 needed 个槽位 */
static int ensure_line_capacity(char ***lines, size_t *capacity, size_t needed) {
    size_t new_capacity;
    char **grown;

    if (*capacity >= needed) {
        return 0;
    }
    new_capacity = (*capacity == 0) ? 8 : *capacity;
    while (new_capacity < needed) {
        new_capacity *= 2;
    }
    grown = (char **)realloc(*lines, new_capacity * sizeof(char *));
    if (grown == NULL) {
        return -1;
    }
    *lines = grown;
    *capacity = new_capacity;
    return 0;
}

int file_loader_load(const char *utf8_path,
                     char ***out_lines,
                     size_t *out_count,
                     size_t *out_ignored,
                     size_t *out_failed,
                     int *out_errno) {
    FILE *file = NULL;
    line_buffer buffer;
    char **lines = NULL;
    size_t count = 0;
    size_t capacity = 0;
    size_t ignored = 0;
    size_t failed = 0;
    int first_line = 1;
    int result = 0;

    if (out_lines != NULL) {
        *out_lines = NULL;
    }
    if (out_count != NULL) {
        *out_count = 0;
    }
    if (out_ignored != NULL) {
        *out_ignored = 0;
    }
    if (out_failed != NULL) {
        *out_failed = 0;
    }
    if (out_errno != NULL) {
        *out_errno = 0;
    }
    if (utf8_path == NULL) {
        if (out_errno != NULL) {
            *out_errno = EINVAL;
        }
        return -1;
    }

    file = open_file_for_reading(utf8_path);
    if (file == NULL) {
        if (out_errno != NULL) {
            *out_errno = errno;
        }
        return -1;
    }

    memset(&buffer, 0, sizeof(buffer));

    for (;;) {
        int status = read_one_line(file, &buffer);
        if (status == 0) {
            break;
        }
        if (status == -1) {
            result = -3;
            break;
        }
        if (status == -2) {
            result = -2;
            break;
        }

        if (first_line) {
            first_line = 0;
            strip_utf8_bom(&buffer);
        }

        if (buffer.too_long || buffer.has_nul) {
            failed++;
            continue;
        }
        if (is_blank_line(buffer.data, buffer.length)) {
            ignored++;
            continue;
        }
        if (ensure_line_capacity(&lines, &capacity, count + 1) != 0) {
            result = -2;
            break;
        }
        lines[count] = duplicate_bytes(buffer.data, buffer.length);
        if (lines[count] == NULL) {
            result = -2;
            break;
        }
        count++;
    }

    free(buffer.data);
    fclose(file);

    if (result != 0) {
        file_loader_free_lines(lines, count);
        return result;
    }

    if (out_lines != NULL) {
        *out_lines = lines;
    } else {
        file_loader_free_lines(lines, count);
    }
    if (out_count != NULL) {
        *out_count = count;
    }
    if (out_ignored != NULL) {
        *out_ignored = ignored;
    }
    if (out_failed != NULL) {
        *out_failed = failed;
    }
    return 0;
}

void file_loader_free_lines(char **lines, size_t count) {
    size_t index;
    if (lines == NULL) {
        return;
    }
    for (index = 0; index < count; index++) {
        free(lines[index]);
    }
    free(lines);
}
