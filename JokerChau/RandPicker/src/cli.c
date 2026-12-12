/*
 * 命令解析模块实现。
 *
 * 支持的命令：
 *   read <文件路径>   读取文本文件并追加到内存池
 *   process           随机抽取一个选项并输出其名称
 *   clear             清空内存池
 *   help              显示用法
 *   quit              立即退出
 *
 * 设计要点：
 *   1. 命令名忽略大小写，文件路径保持原样（不做大小写转换）；
 *   2. read 的路径取命令名之后的整段内容，因此路径可以包含空格，
 *      也允许用一对双引号把路径括起来；
 *   3. 所有错误提示都写到标准错误，正常结果写到标准输出，
 *      两者分离便于脚本判断与自动化测试。
 *
 * 《TODO:后续可增加 list 命令，用于查看内存池中的全部选项》
 * 《TODO:后续可增加“按权重抽取”的可选参数》
 */

#include "cli.h"

#include <ctype.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "error_text.h"
#include "file_loader.h"
#include "option_store.h"
#include "platform_io.h"
#include "rng_picker.h"

/* 帮助文本 */
static const char *HELP_TEXT =
    "可用命令：\n"
    "  read <文件路径>  按行读取文本文件，每行作为一个选项加入内存池（追加，可重复执行）\n"
    "  process          从内存池中随机抽取一个选项并输出其名称\n"
    "  clear            清空内存池中已经读取的全部选项\n"
    "  help             显示本帮助信息\n"
    "  quit             立即退出程序\n"
    "说明：命令不区分大小写；空行与纯空白行会被忽略；\n"
    "      路径中包含空格时，可以用一对双引号把路径括起来。\n";

/* 比较命令名：只比较 ASCII 字母，忽略大小写 */
static int command_equals(const char *left, const char *right) {
    while (*left != '\0' && *right != '\0') {
        int a = tolower((unsigned char)*left);
        int b = tolower((unsigned char)*right);
        if (a != b) {
            return 0;
        }
        left++;
        right++;
    }
    return (*left == '\0' && *right == '\0') ? 1 : 0;
}

/* 复制一段文本并去掉首尾的空格与制表符，失败返回 NULL */
static char *duplicate_trimmed(const char *text) {
    size_t length;
    size_t begin = 0;
    char *copy;

    while (text[begin] == ' ' || text[begin] == '\t') {
        begin++;
    }
    length = strlen(text + begin);
    while (length > 0 && (text[begin + length - 1] == ' ' || text[begin + length - 1] == '\t')) {
        length--;
    }

    copy = (char *)malloc(length + 1);
    if (copy == NULL) {
        return NULL;
    }
    memcpy(copy, text + begin, length);
    copy[length] = '\0';
    return copy;
}

/* 去掉路径首尾成对的双引号 */
static void strip_quotes(char *text) {
    size_t length = strlen(text);
    if (length >= 2 && text[0] == '"' && text[length - 1] == '"') {
        memmove(text, text + 1, length - 2);
        text[length - 2] = '\0';
    }
}

/* 输出“文件打不开”的完整说明：中文原因 + errno 数值 + 路径 + 系统描述 */
static void report_open_failure(const char *path, int errno_value) {
    char description[256];

    if (error_text_describe(errno_value, description, sizeof(description)) != 0) {
        snprintf(description, sizeof(description), "未知错误 [errno=%d]", errno_value);
    }

    io_printf_err("文件打开失败：%s\n", description);
    io_printf_err("路径：%s\n", path);
    io_printf_err("系统描述：%s\n", strerror(errno_value));
}

/* 处理 read 命令，argument 为命令名之后的整段文本 */
static void handle_read(const char *argument) {
    char *path = duplicate_trimmed(argument);
    char **lines = NULL;
    size_t loaded = 0;
    size_t ignored = 0;
    size_t failed = 0;
    size_t added = 0;
    size_t index;
    int errno_value = 0;
    int status;

    if (path == NULL) {
        io_write_err("读取失败：内存不足，无法处理该命令。\n");
        return;
    }

    strip_quotes(path);
    if (path[0] == '\0') {
        io_write_err("参数缺失：read 命令需要一个文件路径，例如 read test_data\\水果.txt\n");
        free(path);
        return;
    }

    status = file_loader_load(path, &lines, &loaded, &ignored, &failed, &errno_value);
    if (status == -1) {
        report_open_failure(path, errno_value);
        free(path);
        return;
    }
    if (status == -2) {
        io_write_err("读取失败：内存不足，无法完成文件加载。\n");
        free(path);
        return;
    }
    if (status == -3) {
        io_write_err("读取失败：读取过程中发生输入输出错误。\n");
        free(path);
        return;
    }

    /* 逐条追加到内存池：保留旧选项，符合“二次 read 追加”的要求 */
    for (index = 0; index < loaded; index++) {
        if (option_store_add(lines[index]) != 0) {
            break;
        }
        added++;
    }
    file_loader_free_lines(lines, loaded);

    if (added != loaded) {
        io_printf_err("读取失败：内存不足，仅成功加入 %llu 个选项。\n",
                      (unsigned long long)added);
    } else {
        io_printf_out("读取完成：新增 %llu 个选项，当前共 %llu 个选项。\n",
                      (unsigned long long)added,
                      (unsigned long long)option_store_count());
    }

    if (ignored + failed > 0) {
        io_printf_out("已忽略 %llu 行（其中空行或纯空白行 %llu 行，读取失败 %llu 行）。\n",
                      (unsigned long long)(ignored + failed),
                      (unsigned long long)ignored,
                      (unsigned long long)failed);
    }

    free(path);
}

/* 处理 process 命令：随机抽取并输出选项名称 */
static void handle_process(void) {
    size_t total = option_store_count();
    size_t index;
    const char *name;

    if (total == 0) {
        io_write_err("内存池为空：请先使用 read <文件路径> 载入选项。\n");
        return;
    }

    index = rng_pick_index(total);
    name = option_store_get(index);
    if (name == NULL) {
        io_write_err("抽取失败：内存池状态异常。\n");
        return;
    }
    io_printf_out("%s\n", name);
}

int cli_execute(const char *line) {
    const char *cursor;
    char command[64];
    size_t command_length = 0;

    if (line == NULL) {
        return 0;
    }

    cursor = line;
    while (*cursor == ' ' || *cursor == '\t') {
        cursor++;
    }
    if (*cursor == '\0') {
        return 0;
    }

    while (cursor[command_length] != '\0'
           && cursor[command_length] != ' '
           && cursor[command_length] != '\t'
           && command_length + 1 < sizeof(command)) {
        command[command_length] = cursor[command_length];
        command_length++;
    }
    command[command_length] = '\0';
    cursor += command_length;
    while (*cursor == ' ' || *cursor == '\t') {
        cursor++;
    }

    if (command_equals(command, "help")) {
        io_write_out(HELP_TEXT);
        return 0;
    }
    if (command_equals(command, "quit")) {
        io_write_out("已退出。\n");
        return 1;
    }
    if (command_equals(command, "clear")) {
        option_store_clear();
        io_write_out("已清空内存池。\n");
        return 0;
    }
    if (command_equals(command, "process")) {
        handle_process();
        return 0;
    }
    if (command_equals(command, "read")) {
        handle_read(cursor);
        return 0;
    }

    io_printf_out("未知命令：%s\n输入 help 查看用法。\n", command);
    return 0;
}
