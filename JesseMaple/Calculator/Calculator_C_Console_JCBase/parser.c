//
// Created by JokerChau on 2026/12/12.
//
// 递归下降求值：
//   expr   := term (('+' | '-') term)*
//   term   := unary (('*' | '/' | '//' | '%') unary)*
//   unary  := ('+' | '-') unary | power
//   power  := factor (('^' | '&') unary)?
//   factor := 数字 | '(' expr ')'
//
// 边界用 crazyString 管理生命周期，内部用 char* 扫描：
// viewBuffer 借一次指针，扫描期间不修改、不释放，指针一直有效。
//
// 求值结果是一个 ParseEntry 数组：数值与错误按出现顺序排列。
// 多值来自开方（& 返回全部根）。多值运算按左外右内的顺序展开；
// 某条分支出错时只记录该错误并停止该分支，其余分支继续。

#include "parser.h"

#include <ctype.h>
#include <math.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define CALC_PI 3.14159265358979323846
#define CALC_MAX_ROOT_COUNT 10000

/* 解析过程中的游标与语法错误 */
typedef struct
{
    const char* cursor;
    const char* error;
} Parser;

/* 求值过程中动态增长的条目数组 */
typedef struct
{
    ParseEntry* data;
    size_t count;
    size_t capacity;
    bool failed;   /* 分配失败 */
} EntryList;

/* 二元运算符 */
typedef enum
{
    OP_ADD,
    OP_SUB,
    OP_MUL,
    OP_DIV,
    OP_IDIV,
    OP_MOD,
    OP_POW,
    OP_ROOT
} BinaryOp;

/* ---------------- 条目数组 ---------------- */

static void list_push(EntryList* list, ParseEntry entry)
{
    if (list->failed)
    {
        return;
    }
    if (list->count == list->capacity)
    {
        size_t next = list->capacity == 0 ? 4 : list->capacity * 2;
        ParseEntry* data = (ParseEntry*)realloc(list->data, next * sizeof(ParseEntry));
        if (data == NULL)
        {
            list->failed = true;
            return;
        }
        list->data = data;
        list->capacity = next;
    }
    list->data[list->count++] = entry;
}

static void list_push_value(EntryList* list, CalcNumber value)
{
    ParseEntry entry;
    entry.isError = false;
    entry.value = value;
    entry.error = NULL;
    list_push(list, entry);
}

static void list_push_error(EntryList* list, const char* message)
{
    ParseEntry entry;
    entry.isError = true;
    entry.value.re = 0.0;
    entry.value.im = 0.0;
    entry.error = message;
    list_push(list, entry);
}

static void list_free(EntryList* list)
{
    free(list->data);
    list->data = NULL;
    list->count = 0;
    list->capacity = 0;
    list->failed = false;
}

static EntryList list_empty(void)
{
    EntryList list = { NULL, 0, 0, false };
    return list;
}

/* ---------------- 复数运算 ---------------- */

static CalcNumber make_number(double re, double im)
{
    /* 把 -0.0 归一成 0.0，避免 atan2 因符号零改变角度 */
    if (re == 0.0) re = 0.0;
    if (im == 0.0) im = 0.0;
    CalcNumber n = { re, im };
    return n;
}

static bool is_zero(CalcNumber n)
{
    return n.re == 0.0 && n.im == 0.0;
}

static bool check_finite(CalcNumber n)
{
    return isfinite(n.re) && isfinite(n.im);
}

static CalcNumber number_add(CalcNumber a, CalcNumber b)
{
    return make_number(a.re + b.re, a.im + b.im);
}

static CalcNumber number_sub(CalcNumber a, CalcNumber b)
{
    return make_number(a.re - b.re, a.im - b.im);
}

static CalcNumber number_mul(CalcNumber a, CalcNumber b)
{
    return make_number(a.re * b.re - a.im * b.im,
                       a.re * b.im + a.im * b.re);
}

static bool number_div(CalcNumber a, CalcNumber b, CalcNumber* out)
{
    double denom = b.re * b.re + b.im * b.im;
    if (denom == 0.0)
    {
        return false;
    }
    out->re = (a.re * b.re + a.im * b.im) / denom;
    out->im = (a.im * b.re - a.re * b.im) / denom;
    return true;
}

/*
 * z ^ w（主值）。
 * 返回：0 成功；-1 无效（如 0 的负次幂）；-2 0^0。
 */
static int number_pow(CalcNumber z, CalcNumber w, CalcNumber* out)
{
    if (is_zero(z))
    {
        if (is_zero(w))
        {
            return -2;
        }
        if (w.im == 0.0 && w.re > 0.0)
        {
            *out = make_number(0.0, 0.0);
            return 0;
        }
        return -1;
    }

    /* 实数正底数、实数指数：直接用 pow */
    if (z.im == 0.0 && z.re > 0.0 && w.im == 0.0)
    {
        *out = make_number(pow(z.re, w.re), 0.0);
        return 0;
    }

    /* 负数底数、整数指数：按奇偶保留实数结果 */
    if (z.im == 0.0 && z.re < 0.0 && w.im == 0.0)
    {
        double rounded = nearbyint(w.re);
        if (fabs(w.re - rounded) < 1e-12)
        {
            long long n = (long long)rounded;
            double sign = (n % 2 != 0) ? -1.0 : 1.0;
            *out = make_number(sign * pow(-z.re, (double)n), 0.0);
            return 0;
        }

        /* 负数的奇次方根：(-8)^(1/3) = -2 */
        if (w.re != 0.0)
        {
            double inv = 1.0 / w.re;
            double inv_round = nearbyint(inv);
            if (fabs(inv - inv_round) < 1e-12)
            {
                long long n = (long long)inv_round;
                if (n % 2 != 0)
                {
                    *out = make_number(-pow(-z.re, w.re), 0.0);
                    return 0;
                }
            }
        }
    }

    /* 一般情况：exp(w * log z) */
    double radius = hypot(z.re, z.im);
    double angle = atan2(z.im, z.re);
    double log_r = log(radius);
    double exp_re = w.re * log_r - w.im * angle;
    double exp_im = w.re * angle + w.im * log_r;
    double mag = exp(exp_re);
    *out = make_number(mag * cos(exp_im), mag * sin(exp_im));
    return 0;
}

/* ---------------- 二元运算的求值 ---------------- */

/* 把实数取整到 long long（//、%、& 的整数次数用） */
static bool to_integer(CalcNumber n, long long* out)
{
    if (n.im != 0.0)
    {
        return false;
    }
    if (!(n.re > -9.2e18 && n.re < 9.2e18))
    {
        return false;
    }
    *out = (long long)n.re;
    return true;
}

/* 开方：a & n 返回全部根（n != 0 的整数次）或主值（非整数次） */
static void apply_root(EntryList* out, CalcNumber z, CalcNumber w)
{
    if (w.im == 0.0)
    {
        double rounded = nearbyint(w.re);
        if (fabs(w.re - rounded) < 1e-12)
        {
            long long n = (long long)rounded;

            if (n == 0)
            {
                if (z.re == 1.0 && z.im == 0.0)
                {
                    list_push_error(out, "hasAny");
                }
                else
                {
                    list_push_error(out, "invalid");
                }
                return;
            }

            if (is_zero(z))
            {
                if (n > 0)
                {
                    list_push_value(out, make_number(0.0, 0.0));
                }
                else
                {
                    list_push_error(out, "除数为 0");
                }
                return;
            }

            long long count = n > 0 ? n : -n;
            if (count > CALC_MAX_ROOT_COUNT)
            {
                list_push_error(out, "次数太大");
                return;
            }

            double radius = hypot(z.re, z.im);
            double theta = atan2(z.im, z.re);
            double base = pow(radius, 1.0 / (double)n);
            if (!isfinite(base))
            {
                list_push_error(out, "结果溢出");
                return;
            }

            double step = 2.0 * CALC_PI / (double)n;
            double angle0 = theta / (double)n;
            for (long long k = 0; k < count; ++k)
            {
                double angle = angle0 + step * (double)k;
                CalcNumber root = make_number(base * cos(angle), base * sin(angle));
                if (!check_finite(root))
                {
                    list_push_error(out, "结果溢出");
                    return;
                }
                list_push_value(out, root);
            }
            return;
        }

        /* 非整数次数：取主值 */
        if (w.re == 0.0)
        {
            list_push_error(out, "除数为 0");
            return;
        }
        CalcNumber exponent = make_number(1.0 / w.re, 0.0);
        CalcNumber value;
        int rc = number_pow(z, exponent, &value);
        if (rc != 0)
        {
            list_push_error(out, rc == -2 ? "0^0 未定义" : "除数为 0");
            return;
        }
        if (!check_finite(value))
        {
            list_push_error(out, "结果溢出");
            return;
        }
        list_push_value(out, value);
        return;
    }

    /* 复数次数：取主值 */
    CalcNumber one = make_number(1.0, 0.0);
    CalcNumber inverse;
    if (!number_div(one, w, &inverse))
    {
        list_push_error(out, "除数为 0");
        return;
    }
    CalcNumber value;
    int rc = number_pow(z, inverse, &value);
    if (rc != 0)
    {
        list_push_error(out, rc == -2 ? "0^0 未定义" : "除数为 0");
        return;
    }
    if (!check_finite(value))
    {
        list_push_error(out, "结果溢出");
        return;
    }
    list_push_value(out, value);
}

/* 对一对数值执行二元运算，把结果或错误追加到 out */
static void apply_binary(EntryList* out, CalcNumber a, CalcNumber b, BinaryOp op)
{
    CalcNumber value;

    switch (op)
    {
    case OP_ADD:
        value = number_add(a, b);
        if (!check_finite(value))
        {
            list_push_error(out, "结果溢出");
            return;
        }
        list_push_value(out, value);
        return;

    case OP_SUB:
        value = number_sub(a, b);
        if (!check_finite(value))
        {
            list_push_error(out, "结果溢出");
            return;
        }
        list_push_value(out, value);
        return;

    case OP_MUL:
        value = number_mul(a, b);
        if (!check_finite(value))
        {
            list_push_error(out, "结果溢出");
            return;
        }
        list_push_value(out, value);
        return;

    case OP_DIV:
        if (!number_div(a, b, &value))
        {
            list_push_error(out, "除数为 0");
            return;
        }
        if (!check_finite(value))
        {
            list_push_error(out, "结果溢出");
            return;
        }
        list_push_value(out, value);
        return;

    case OP_IDIV:
    case OP_MOD:
    {
        long long left;
        long long right;
        if (!to_integer(a, &left) || !to_integer(b, &right))
        {
            list_push_error(out, "invalid");
            return;
        }
        if (right == 0)
        {
            list_push_error(out, op == OP_IDIV ? "整数除法的除数为 0" : "取模的除数为 0");
            return;
        }
        value = make_number(op == OP_IDIV ? (double)(left / right) : (double)(left % right), 0.0);
        list_push_value(out, value);
        return;
    }

    case OP_POW:
    {
        int rc = number_pow(a, b, &value);
        if (rc != 0)
        {
            list_push_error(out, rc == -2 ? "0^0 未定义" : "除数为 0");
            return;
        }
        if (!check_finite(value))
        {
            list_push_error(out, "结果溢出");
            return;
        }
        list_push_value(out, value);
        return;
    }

    case OP_ROOT:
        apply_root(out, a, b);
        return;
    }
}

/*
 * 合并左右两个分支列表。
 * 左外右内展开；某个分支出错就记录错误、停止该分支，其余继续。
 */
static EntryList list_combine(EntryList* left, EntryList* right, BinaryOp op)
{
    EntryList out = list_empty();

    if (left->failed || right->failed)
    {
        out.failed = true;
        list_free(left);
        list_free(right);
        return out;
    }

    for (size_t i = 0; i < left->count; ++i)
    {
        ParseEntry left_entry = left->data[i];
        if (left_entry.isError)
        {
            list_push(&out, left_entry);
            continue;
        }

        for (size_t j = 0; j < right->count; ++j)
        {
            ParseEntry right_entry = right->data[j];
            if (right_entry.isError)
            {
                list_push(&out, right_entry);
                continue;
            }
            apply_binary(&out, left_entry.value, right_entry.value, op);
        }
    }

    list_free(left);
    list_free(right);
    return out;
}

/* ---------------- 词法辅助 ---------------- */

static void skip_spaces(Parser* ps)
{
    while (isspace((unsigned char)*ps->cursor))
    {
        ps->cursor++;
    }
}

static void set_error(Parser* ps, const char* message)
{
    if (ps->error == NULL)
    {
        ps->error = message;
    }
}

/* ---------------- 语法规则 ---------------- */

static EntryList parse_expr(Parser* ps);
static EntryList parse_term(Parser* ps);
static EntryList parse_unary(Parser* ps);
static EntryList parse_power(Parser* ps);
static EntryList parse_factor(Parser* ps);

/* power := factor (('^' | '&') unary)?，右结合 */
static EntryList parse_power(Parser* ps)
{
    EntryList left = parse_factor(ps);
    if (ps->error != NULL)
    {
        return left;
    }

    skip_spaces(ps);
    if (*ps->cursor != '^' && *ps->cursor != '&')
    {
        return left;
    }

    BinaryOp op = *ps->cursor == '^' ? OP_POW : OP_ROOT;
    ps->cursor++;
    EntryList right = parse_unary(ps);
    if (ps->error != NULL)
    {
        list_free(&left);
        return right;
    }
    return list_combine(&left, &right, op);
}

/* unary := ('+' | '-') unary | power */
static EntryList parse_unary(Parser* ps)
{
    skip_spaces(ps);

    if (*ps->cursor == '+' || *ps->cursor == '-')
    {
        char op = *ps->cursor++;
        EntryList value = parse_unary(ps);
        if (op == '-' && ps->error == NULL)
        {
            for (size_t i = 0; i < value.count; ++i)
            {
                if (!value.data[i].isError)
                {
                    value.data[i].value = make_number(-value.data[i].value.re,
                                                      -value.data[i].value.im);
                }
            }
        }
        return value;
    }

    return parse_power(ps);
}

/* factor := 数字 | '(' expr ')' */
static EntryList parse_factor(Parser* ps)
{
    EntryList out = list_empty();
    skip_spaces(ps);

    if (*ps->cursor == '(')
    {
        ps->cursor++;
        EntryList value = parse_expr(ps);
        if (ps->error != NULL)
        {
            return value;
        }
        skip_spaces(ps);
        if (*ps->cursor != ')')
        {
            set_error(ps, "缺少右括号");
            return value;
        }
        ps->cursor++;
        return value;
    }

    char* end = NULL;
    double number = strtod(ps->cursor, &end);
    if (end == ps->cursor)
    {
        set_error(ps, "这里需要一个数字");
        return out;
    }
    if (!isfinite(number))
    {
        set_error(ps, "数字太大");
        return out;
    }
    ps->cursor = end;
    list_push_value(&out, make_number(number, 0.0));
    return out;
}

/* term := unary (('*' | '/' | '//' | '%') unary)* */
static EntryList parse_term(Parser* ps)
{
    EntryList value = parse_unary(ps);

    for (;;)
    {
        if (ps->error != NULL)
        {
            return value;
        }
        skip_spaces(ps);

        BinaryOp op;
        if (ps->cursor[0] == '/' && ps->cursor[1] == '/')
        {
            op = OP_IDIV;
            ps->cursor += 2;
        }
        else if (*ps->cursor == '*')
        {
            op = OP_MUL;
            ps->cursor++;
        }
        else if (*ps->cursor == '/')
        {
            op = OP_DIV;
            ps->cursor++;
        }
        else if (*ps->cursor == '%')
        {
            op = OP_MOD;
            ps->cursor++;
        }
        else
        {
            break;
        }

        EntryList right = parse_unary(ps);
        if (ps->error != NULL)
        {
            list_free(&right);
            return value;
        }
        value = list_combine(&value, &right, op);
    }

    return value;
}

/* expr := term (('+' | '-') term)* */
static EntryList parse_expr(Parser* ps)
{
    EntryList value = parse_term(ps);

    for (;;)
    {
        if (ps->error != NULL)
        {
            return value;
        }
        skip_spaces(ps);

        BinaryOp op;
        if (*ps->cursor == '+')
        {
            op = OP_ADD;
            ps->cursor++;
        }
        else if (*ps->cursor == '-')
        {
            op = OP_SUB;
            ps->cursor++;
        }
        else
        {
            break;
        }

        EntryList right = parse_term(ps);
        if (ps->error != NULL)
        {
            list_free(&right);
            return value;
        }
        value = list_combine(&value, &right, op);
    }

    return value;
}

/* ---------------- 对外接口 ---------------- */

static ParseResult single_error(const char* message)
{
    ParseResult result = { NULL, 0 };
    result.entries = (ParseEntry*)malloc(sizeof(ParseEntry));
    if (result.entries == NULL)
    {
        return result;
    }
    result.entries[0].isError = true;
    result.entries[0].value.re = 0.0;
    result.entries[0].value.im = 0.0;
    result.entries[0].error = message;
    result.count = 1;
    return result;
}

ParseResult parse_expression(jc_czyString text)
{
    if (text == NULL)
    {
        return single_error("参数为空");
    }

    const char* buffer = jccstr_viewBuffer(text);
    if (buffer == NULL)
    {
        return single_error("参数为空");
    }

    Parser ps = { buffer, NULL };

    skip_spaces(&ps);
    if (*ps.cursor == '\0')
    {
        return single_error("表达式为空");
    }

    EntryList result = parse_expr(&ps);

    if (ps.error == NULL)
    {
        skip_spaces(&ps);
        if (*ps.cursor != '\0')
        {
            set_error(&ps, "表达式末尾有多余字符");
        }
    }

    if (ps.error != NULL)
    {
        list_free(&result);
        return single_error(ps.error);
    }

    if (result.failed)
    {
        list_free(&result);
        return single_error("内存不足");
    }

    ParseResult out = { result.data, result.count };
    return out;
}

void parse_result_free(ParseResult* result)
{
    if (result == NULL)
    {
        return;
    }
    free(result->entries);
    result->entries = NULL;
    result->count = 0;
}
