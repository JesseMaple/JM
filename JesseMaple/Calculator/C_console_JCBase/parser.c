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
// 结果用复数表示（CalcNumber）。这样 -2&2 能得出 i√2。

#include "parser.h"

#include <ctype.h>
#include <math.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdlib.h>

/* 解析过程中的游标与错误信息 */
typedef struct
{
    const char* cursor;
    const char* error;
} Parser;

static CalcNumber parse_expression_inner(Parser* ps);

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
 * z ^ w。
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

/*
 * z & w = z ^ (1 / w)。
 * 返回：0 成功；-1 invalid；-3 1&0。
 */
static int number_root(CalcNumber z, CalcNumber w, CalcNumber* out)
{
    if (is_zero(w))
    {
        if (z.re == 1.0 && z.im == 0.0)
        {
            return -3;
        }
        return -1;
    }

    CalcNumber one = make_number(1.0, 0.0);
    CalcNumber inverse;
    if (!number_div(one, w, &inverse))
    {
        return -1;
    }
    return number_pow(z, inverse, out);
}

/* 结果必须有限；无穷大和 NaN 都算错 */
static bool check_finite(Parser* ps, CalcNumber n, const char* message)
{
    if (isfinite(n.re) && isfinite(n.im))
    {
        return true;
    }
    if (ps->error == NULL)
    {
        ps->error = message;
    }
    return false;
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

/* 前向声明：factor / unary 互相递归 */
static CalcNumber parse_factor(Parser* ps);
static CalcNumber parse_unary(Parser* ps);

/*
 * power := factor (('^' | '&') unary)?
 * 右结合：2^3^2 = 2^(3^2)，2^3&2 = 2^(3&2)。
 */
static CalcNumber parse_power(Parser* ps)
{
    CalcNumber value = parse_factor(ps);
    if (ps->error != NULL)
    {
        return make_number(0.0, 0.0);
    }

    skip_spaces(ps);
    char op = *ps->cursor;
    if (op != '^' && op != '&')
    {
        return value;
    }

    ps->cursor++;
    CalcNumber right = parse_unary(ps);
    if (ps->error != NULL)
    {
        return make_number(0.0, 0.0);
    }

    CalcNumber out;
    int rc;
    if (op == '^')
    {
        rc = number_pow(value, right, &out);
        if (rc != 0)
        {
            set_error(ps, rc == -2 ? "0^0 未定义" : "除数为 0");
            return make_number(0.0, 0.0);
        }
    }
    else
    {
        rc = number_root(value, right, &out);
        if (rc != 0)
        {
            if (rc == -3)
            {
                set_error(ps, "hasAny");
            }
            else
            {
                set_error(ps, "invalid");
            }
            return make_number(0.0, 0.0);
        }
    }

    if (!check_finite(ps, out, "结果溢出"))
    {
        return make_number(0.0, 0.0);
    }
    return out;
}

/* unary := ('+' | '-') unary | power */
static CalcNumber parse_unary(Parser* ps)
{
    skip_spaces(ps);

    if (*ps->cursor == '+')
    {
        ps->cursor++;
        return parse_unary(ps);
    }
    if (*ps->cursor == '-')
    {
        ps->cursor++;
        CalcNumber value = parse_unary(ps);
        return make_number(-value.re, -value.im);
    }

    return parse_power(ps);
}

/* factor := 数字 | '(' expr ')' */
static CalcNumber parse_factor(Parser* ps)
{
    skip_spaces(ps);

    if (ps->error != NULL)
    {
        return make_number(0.0, 0.0);
    }

    char ch = *ps->cursor;

    if (ch == '(')
    {
        ps->cursor++;
        CalcNumber value = parse_expression_inner(ps);
        if (ps->error != NULL)
        {
            return make_number(0.0, 0.0);
        }
        skip_spaces(ps);
        if (*ps->cursor != ')')
        {
            set_error(ps, "缺少右括号");
            return make_number(0.0, 0.0);
        }
        ps->cursor++;
        return value;
    }

    char* end = NULL;
    double value = strtod(ps->cursor, &end);
    if (end == ps->cursor)
    {
        set_error(ps, "这里需要一个数字");
        return make_number(0.0, 0.0);
    }
    if (!isfinite(value))
    {
        set_error(ps, "数字太大");
        return make_number(0.0, 0.0);
    }
    ps->cursor = end;
    return make_number(value, 0.0);
}

/* 把实数取整到 long long（// 和 % 用） */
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

/* term := unary (('*' | '/' | '//' | '%') unary)* */
static CalcNumber parse_term(Parser* ps)
{
    CalcNumber value = parse_unary(ps);

    for (;;)
    {
        if (ps->error != NULL)
        {
            return make_number(0.0, 0.0);
        }
        skip_spaces(ps);

        if (ps->cursor[0] == '/' && ps->cursor[1] == '/')
        {
            ps->cursor += 2;
            CalcNumber right = parse_unary(ps);
            if (ps->error != NULL)
            {
                return make_number(0.0, 0.0);
            }

            long long left_int;
            long long right_int;
            if (!to_integer(value, &left_int) || !to_integer(right, &right_int))
            {
                set_error(ps, "invalid");
                return make_number(0.0, 0.0);
            }
            if (right_int == 0)
            {
                set_error(ps, "整数除法的除数为 0");
                return make_number(0.0, 0.0);
            }
            value = make_number((double)(left_int / right_int), 0.0);
        }
        else if (*ps->cursor == '*')
        {
            ps->cursor++;
            CalcNumber right = parse_unary(ps);
            if (ps->error != NULL)
            {
                return make_number(0.0, 0.0);
            }
            value = number_mul(value, right);
            if (!check_finite(ps, value, "结果溢出"))
            {
                return make_number(0.0, 0.0);
            }
        }
        else if (*ps->cursor == '/')
        {
            ps->cursor++;
            CalcNumber right = parse_unary(ps);
            if (ps->error != NULL)
            {
                return make_number(0.0, 0.0);
            }
            CalcNumber out;
            if (!number_div(value, right, &out))
            {
                set_error(ps, "除数为 0");
                return make_number(0.0, 0.0);
            }
            value = out;
            if (!check_finite(ps, value, "结果溢出"))
            {
                return make_number(0.0, 0.0);
            }
        }
        else if (*ps->cursor == '%')
        {
            ps->cursor++;
            CalcNumber right = parse_unary(ps);
            if (ps->error != NULL)
            {
                return make_number(0.0, 0.0);
            }

            long long left_int;
            long long right_int;
            if (!to_integer(value, &left_int) || !to_integer(right, &right_int))
            {
                set_error(ps, "invalid");
                return make_number(0.0, 0.0);
            }
            if (right_int == 0)
            {
                set_error(ps, "取模的除数为 0");
                return make_number(0.0, 0.0);
            }
            value = make_number((double)(left_int % right_int), 0.0);
        }
        else
        {
            break;
        }
    }

    return value;
}

/* expr := term (('+' | '-') term)* */
static CalcNumber parse_expression_inner(Parser* ps)
{
    CalcNumber value = parse_term(ps);

    for (;;)
    {
        if (ps->error != NULL)
        {
            return make_number(0.0, 0.0);
        }
        skip_spaces(ps);

        if (*ps->cursor == '+')
        {
            ps->cursor++;
            CalcNumber right = parse_term(ps);
            if (ps->error != NULL)
            {
                return make_number(0.0, 0.0);
            }
            value = number_add(value, right);
            if (!check_finite(ps, value, "结果溢出"))
            {
                return make_number(0.0, 0.0);
            }
        }
        else if (*ps->cursor == '-')
        {
            ps->cursor++;
            CalcNumber right = parse_term(ps);
            if (ps->error != NULL)
            {
                return make_number(0.0, 0.0);
            }
            value = number_sub(value, right);
            if (!check_finite(ps, value, "结果溢出"))
            {
                return make_number(0.0, 0.0);
            }
        }
        else
        {
            break;
        }
    }

    return value;
}

int parse_expression(jc_czyString text, CalcNumber* out_result, const char** out_error)
{
    if (text == NULL || out_result == NULL)
    {
        if (out_error != NULL)
        {
            *out_error = "参数为空";
        }
        return -1;
    }

    const char* buffer = jccstr_viewBuffer(text);

    Parser ps = { buffer, NULL };

    skip_spaces(&ps);
    if (*ps.cursor == '\0')
    {
        if (out_error != NULL)
        {
            *out_error = "表达式为空";
        }
        return -1;
    }

    CalcNumber value = parse_expression_inner(&ps);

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
        if (out_error != NULL)
        {
            *out_error = ps.error;
        }
        return -1;
    }

    *out_result = value;
    return 0;
}
