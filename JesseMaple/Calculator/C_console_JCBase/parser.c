//
// Created by JokerChau on 2026/12/12.
//
// 递归下降求值：
//   expr   := term (('+' | '-') term)*
//   term   := factor (('*' | '/' | '//' | '%') factor)*
//   factor := 数字 | '(' expr ')' | ('+' | '-') factor
//
// 边界用 crazyString 管理生命周期，内部用 char* 扫描：
// viewBuffer 借一次指针，扫描期间不修改、不释放，指针一直有效。

#include "parser.h"

#include <ctype.h>
#include <stddef.h>
#include <stdlib.h>

/* 解析过程中的游标与错误信息 */
typedef struct {
    const char *cursor;
    const char *error;
} Parser;

static double parse_expression_inner(Parser *ps);

static void skip_spaces(Parser *ps) {
    while (isspace((unsigned char)*ps->cursor)) {
        ps->cursor++;
    }
}

static void set_error(Parser *ps, const char *message) {
    if (ps->error == nullptr) {
        ps->error = message;
    }
}

/* factor := 数字 | '(' expr ')' | ('+' | '-') factor */
static double parse_factor(Parser *ps) {
    skip_spaces(ps);
    if (ps->error != nullptr) {
        return 0.0;
    }

    char ch = *ps->cursor;

    if (ch == '(') {
        ps->cursor++;
        double value = parse_expression_inner(ps);
        if (ps->error != nullptr) {
            return 0.0;
        }
        skip_spaces(ps);
        if (*ps->cursor != ')') {
            set_error(ps, "缺少右括号");
            return 0.0;
        }
        ps->cursor++;
        return value;
    }

    if (ch == '+') {
        ps->cursor++;
        return parse_factor(ps);
    }

    if (ch == '-') {
        ps->cursor++;
        return -parse_factor(ps);
    }

    char *end = nullptr;
    double value = strtod(ps->cursor, &end);
    if (end == ps->cursor) {
        set_error(ps, "这里需要一个数字");
        return 0.0;
    }
    if (!(value > -1e308 && value < 1e308)) {   /* 溢出成 inf 或 nan */
        set_error(ps, "数字太大");
        return 0.0;
    }
    ps->cursor = end;
    return value;
}

/* term := factor (('*' | '/' | '//' | '%') factor)* */
static double parse_term(Parser *ps) {
    double value = parse_factor(ps);

    for (;;) {
        if (ps->error != nullptr) {
            return 0.0;
        }
        skip_spaces(ps);

        if (ps->cursor[0] == '/' && ps->cursor[1] == '/') {
            ps->cursor += 2;
            double right = parse_factor(ps);
            if (ps->error != nullptr) {
                return 0.0;
            }
            if ((long long)right == 0) {
                set_error(ps, "整数除法的除数为 0");
                return 0.0;
            }
            value = (double)((long long)value / (long long)right);
        }
        else if (*ps->cursor == '*') {
            ps->cursor++;
            value *= parse_factor(ps);
        }
        else if (*ps->cursor == '/') {
            ps->cursor++;
            double right = parse_factor(ps);
            if (ps->error != nullptr) {
                return 0.0;
            }
            if (right == 0.0) {
                set_error(ps, "除数为 0");
                return 0.0;
            }
            value /= right;
        }
        else if (*ps->cursor == '%') {
            ps->cursor++;
            double right = parse_factor(ps);
            if (ps->error != nullptr) {
                return 0.0;
            }
            if ((long long)right == 0) {
                set_error(ps, "取模的除数为 0");
                return 0.0;
            }
            value = (double)((long long)value % (long long)right);
        }
        else {
            break;
        }
    }

    return value;
}

/* expr := term (('+' | '-') term)* */
static double parse_expression_inner(Parser *ps) {
    double value = parse_term(ps);

    for (;;) {
        if (ps->error != nullptr) {
            return 0.0;
        }
        skip_spaces(ps);

        if (*ps->cursor == '+') {
            ps->cursor++;
            value += parse_term(ps);
        }
        else if (*ps->cursor == '-') {
            ps->cursor++;
            value -= parse_term(ps);
        }
        else {
            break;
        }
    }

    return value;
}

int parse_expression(jc_czyString text, double *out_result, const char **out_error) {
    if (text == nullptr || out_result == nullptr) {
        if (out_error != nullptr) {
            *out_error = "参数为空";
        }
        return -1;
    }

    const char *buffer = jccstr_viewBuffer(text);
    if (buffer == nullptr) {
        if (out_error != nullptr) {
            *out_error = "字符串无效";
        }
        return -1;
    }

    Parser ps = { buffer, nullptr };

    skip_spaces(&ps);
    if (*ps.cursor == '\0') {
        if (out_error != nullptr) {
            *out_error = "表达式为空";
        }
        return -1;
    }

    double value = parse_expression_inner(&ps);

    if (ps.error == nullptr) {
        skip_spaces(&ps);
        if (*ps.cursor != '\0') {
            set_error(&ps, "表达式末尾有多余字符");
        }
    }

    if (ps.error != nullptr) {
        if (out_error != nullptr) {
            *out_error = ps.error;
        }
        return -1;
    }

    *out_result = value;
    return 0;
}
