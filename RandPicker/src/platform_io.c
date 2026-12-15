/*
 * 平台输入输出模块实现。
 *
 * 关键设计：
 *   1. 输出：控制台走 WriteConsoleW，管道/重定向走 UTF-8 字节；
 *   2. 输入：控制台走 ReadConsoleW 逐块读取并按行切分，管道按 UTF-8 字节读取；
 *   3. 全部失败路径都返回 -1，由上层决定如何提示，不在本模块内输出。
 */

#include "platform_io.h"

#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#ifdef _WIN32
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#else
#include <unistd.h>
#endif

/* ================= 内部工具 ================= */

#ifdef _WIN32
/* 判断某个标准流是否连接着控制台窗口 */
static int stream_is_console(unsigned long std_id) {
    HANDLE handle = GetStdHandle(std_id);
    DWORD mode = 0;
    if (handle == NULL || handle == INVALID_HANDLE_VALUE) {
        return 0;
    }
    return GetConsoleMode(handle, &mode) ? 1 : 0;
}
#endif

/* 把 UTF-8 文本写入指定标准流：控制台用宽字符，其他用字节 */
static int write_stream(const char *utf8_text, int to_stderr) {
    if (utf8_text == NULL) {
        return -1;
    }

#ifdef _WIN32
    {
        HANDLE handle = GetStdHandle(to_stderr ? STD_ERROR_HANDLE : STD_OUTPUT_HANDLE);
        DWORD mode = 0;
        if (handle != NULL && handle != INVALID_HANDLE_VALUE && GetConsoleMode(handle, &mode)) {
            wchar_t *wide = NULL;
            size_t total;
            size_t offset = 0;
            if (io_utf8_to_wide(utf8_text, &wide) != 0) {
                return -1;
            }
            total = wcslen(wide);
            while (offset < total) {
                DWORD chunk = (DWORD)((total - offset) > 8192 ? 8192 : (total - offset));
                DWORD written = 0;
                if (!WriteConsoleW(handle, wide + offset, chunk, &written, NULL) || written == 0) {
                    free(wide);
                    return -1;
                }
                offset += (size_t)written;
            }
            free(wide);
            return 0;
        }
    }
#endif

    {
        FILE *stream = to_stderr ? stderr : stdout;
        size_t length = strlen(utf8_text);
        if (length == 0) {
            return 0;
        }
        if (fwrite(utf8_text, 1, length, stream) != length) {
            return -1;
        }
        if (fflush(stream) != 0) {
            return -1;
        }
    }
    return 0;
}

/* 格式化后写入标准流，内部先算长度再一次性输出，避免截断 */
static int vprintf_stream(const char *utf8_format, va_list args, int to_stderr) {
    va_list copy;
    char small_buffer[512];
    int needed;

    if (utf8_format == NULL) {
        return -1;
    }

    va_copy(copy, args);
    needed = vsnprintf(NULL, 0, utf8_format, copy);
    va_end(copy);
    if (needed < 0) {
        return -1;
    }

    if ((size_t)needed < sizeof(small_buffer)) {
        vsnprintf(small_buffer, sizeof(small_buffer), utf8_format, args);
        return write_stream(small_buffer, to_stderr);
    }

    {
        char *buffer = (char *)malloc((size_t)needed + 1);
        int result;
        if (buffer == NULL) {
            return -1;
        }
        vsnprintf(buffer, (size_t)needed + 1, utf8_format, args);
        result = write_stream(buffer, to_stderr);
        free(buffer);
        return result;
    }
}

#ifdef _WIN32
/* 从控制台读取一行：内部保留缓冲，支持一次提交多行与超长行 */
static int read_line_console(char **out_line) {
    static wchar_t buffer[8192];
    static size_t buffer_len = 0;
    static size_t buffer_pos = 0;
    static int reached_eof = 0;

    wchar_t *line = NULL;
    size_t line_len = 0;
    size_t line_cap = 0;
    HANDLE handle = GetStdHandle(STD_INPUT_HANDLE);

    if (out_line == NULL) {
        return -1;
    }
    *out_line = NULL;
    if (reached_eof) {
        return 0;
    }

    for (;;) {
        int end_of_line = 0;

        if (buffer_pos >= buffer_len) {
            DWORD read_count = 0;
            buffer_len = 0;
            buffer_pos = 0;
            if (handle == NULL || handle == INVALID_HANDLE_VALUE) {
                free(line);
                return -1;
            }
            if (!ReadConsoleW(handle, buffer, (DWORD)(sizeof(buffer) / sizeof(buffer[0])), &read_count, NULL)) {
                free(line);
                return -1;
            }
            if (read_count == 0) {
                /* 控制台输入结束 */
                reached_eof = 1;
                if (line_len == 0) {
                    free(line);
                    return 0;
                }
                break;
            }
            buffer_len = (size_t)read_count;
        }

        while (buffer_pos < buffer_len) {
            wchar_t wc = buffer[buffer_pos++];
            if (wc == L'\r' || wc == L'\n') {
                /* 兼容一次读取到多行的情况：吞掉紧随其后的换行符 */
                if (wc == L'\r' && buffer_pos < buffer_len && buffer[buffer_pos] == L'\n') {
                    buffer_pos++;
                }
                end_of_line = 1;
                break;
            }
            if (wc == 0x1A) {
                /* 控制台按 Ctrl+Z 视为输入结束 */
                reached_eof = 1;
                end_of_line = 1;
                break;
            }
            if (line_len + 1 >= line_cap) {
                size_t new_cap = (line_cap == 0) ? 128 : line_cap * 2;
                wchar_t *grown = (wchar_t *)realloc(line, new_cap * sizeof(wchar_t));
                if (grown == NULL) {
                    free(line);
                    return -1;
                }
                line = grown;
                line_cap = new_cap;
            }
            line[line_len++] = wc;
        }
        if (end_of_line) {
            break;
        }
    }

    if (line == NULL) {
        line = (wchar_t *)malloc(sizeof(wchar_t));
        if (line == NULL) {
            return -1;
        }
    }
    line[line_len] = L'\0';

    {
        int result = io_wide_to_utf8(line, out_line);
        free(line);
        return (result == 0) ? 1 : -1;
    }
}
#endif

/* 从管道/重定向读取一行 UTF-8 字节，自动去掉 CR，首个行首的 BOM 会被剥离 */
static int read_line_pipe(char **out_line) {
    static int first_line = 1;

    size_t capacity = 128;
    size_t length = 0;
    char *buffer = (char *)malloc(capacity);
    int ch;

    if (buffer == NULL) {
        return -1;
    }

    for (;;) {
        ch = fgetc(stdin);
        if (ch == EOF) {
            if (ferror(stdin)) {
                free(buffer);
                return -1;
            }
            if (length == 0) {
                free(buffer);
                return 0;
            }
            break;
        }
        if (ch == '\n') {
            break;
        }
        if (ch == '\r') {
            continue;
        }
        if (length + 1 >= capacity) {
            size_t new_capacity = capacity * 2;
            char *grown = (char *)realloc(buffer, new_capacity);
            if (grown == NULL) {
                free(buffer);
                return -1;
            }
            buffer = grown;
            capacity = new_capacity;
        }
        buffer[length++] = (char)ch;
    }
    buffer[length] = '\0';

    if (first_line) {
        first_line = 0;
        if (length >= 3
            && (unsigned char)buffer[0] == 0xEF
            && (unsigned char)buffer[1] == 0xBB
            && (unsigned char)buffer[2] == 0xBF) {
            memmove(buffer, buffer + 3, length - 3 + 1);
            length -= 3;
        }
    }

    *out_line = buffer;
    return 1;
}

/* ================= 对外接口 ================= */

int io_init(void) {
    /* 当前实现不需要修改任何全局状态：控制台走宽字符接口，
       因此既不调用 chcp，也不修改系统环境变量。 */
    return 0;
}

int io_out_is_console(void) {
#ifdef _WIN32
    return stream_is_console(STD_OUTPUT_HANDLE);
#else
    return isatty(fileno(stdout)) ? 1 : 0;
#endif
}

int io_in_is_console(void) {
#ifdef _WIN32
    return stream_is_console(STD_INPUT_HANDLE);
#else
    return isatty(fileno(stdin)) ? 1 : 0;
#endif
}

int io_write_out(const char *utf8_text) {
    return write_stream(utf8_text, 0);
}

int io_write_err(const char *utf8_text) {
    return write_stream(utf8_text, 1);
}

int io_printf_out(const char *utf8_format, ...) {
    va_list args;
    int result;
    va_start(args, utf8_format);
    result = vprintf_stream(utf8_format, args, 0);
    va_end(args);
    return result;
}

int io_printf_err(const char *utf8_format, ...) {
    va_list args;
    int result;
    va_start(args, utf8_format);
    result = vprintf_stream(utf8_format, args, 1);
    va_end(args);
    return result;
}

int io_read_line(char **out_line) {
    if (out_line == NULL) {
        return -1;
    }
    *out_line = NULL;
#ifdef _WIN32
    if (stream_is_console(STD_INPUT_HANDLE)) {
        return read_line_console(out_line);
    }
#endif
    return read_line_pipe(out_line);
}

void io_free_line(char *line) {
    free(line);
}

int io_utf8_to_wide(const char *utf8_text, wchar_t **out_wide) {
    if (utf8_text == NULL || out_wide == NULL) {
        return -1;
    }
    *out_wide = NULL;

#ifdef _WIN32
    {
        int count = MultiByteToWideChar(CP_UTF8, 0, utf8_text, -1, NULL, 0);
        wchar_t *wide;
        if (count <= 0) {
            return -1;
        }
        wide = (wchar_t *)malloc((size_t)count * sizeof(wchar_t));
        if (wide == NULL) {
            return -1;
        }
        if (MultiByteToWideChar(CP_UTF8, 0, utf8_text, -1, wide, count) <= 0) {
            free(wide);
            return -1;
        }
        *out_wide = wide;
        return 0;
    }
#else
    {
        size_t count = mbstowcs(NULL, utf8_text, 0);
        wchar_t *wide;
        if (count == (size_t)-1) {
            return -1;
        }
        wide = (wchar_t *)malloc((count + 1) * sizeof(wchar_t));
        if (wide == NULL) {
            return -1;
        }
        if (mbstowcs(wide, utf8_text, count + 1) == (size_t)-1) {
            free(wide);
            return -1;
        }
        *out_wide = wide;
        return 0;
    }
#endif
}

int io_wide_to_utf8(const wchar_t *wide_text, char **out_utf8) {
    if (wide_text == NULL || out_utf8 == NULL) {
        return -1;
    }
    *out_utf8 = NULL;

#ifdef _WIN32
    {
        int count = WideCharToMultiByte(CP_UTF8, 0, wide_text, -1, NULL, 0, NULL, NULL);
        char *utf8;
        if (count <= 0) {
            return -1;
        }
        utf8 = (char *)malloc((size_t)count);
        if (utf8 == NULL) {
            return -1;
        }
        if (WideCharToMultiByte(CP_UTF8, 0, wide_text, -1, utf8, count, NULL, NULL) <= 0) {
            free(utf8);
            return -1;
        }
        *out_utf8 = utf8;
        return 0;
    }
#else
    {
        size_t count = wcstombs(NULL, wide_text, 0);
        char *utf8;
        if (count == (size_t)-1) {
            return -1;
        }
        utf8 = (char *)malloc(count + 1);
        if (utf8 == NULL) {
            return -1;
        }
        if (wcstombs(utf8, wide_text, count + 1) == (size_t)-1) {
            free(utf8);
            return -1;
        }
        *out_utf8 = utf8;
        return 0;
    }
#endif
}
