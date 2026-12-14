//
// Created by JokerChau on 2026/12/12.
//

#ifndef CALCULATOR_PARSER_H
#define CALCULATOR_PARSER_H

#include "JC_crazyString.h"

/* 计算结果，可能是复数 */
typedef struct
{
    double re;
    double im;
} CalcNumber;

/*
 * 计算一个算术表达式。
 *
 * 优先级从低到高：
 *   +  -
 *   *  /  //  %
 *   一元 +、-
 *   ^  &（幂/开方，同级，右结合）
 *   括号
 *
 * 成功返回 0，结果写入 *out_result；
 * 失败返回 -1，*out_error 指向一段静态错误文本（不需要释放）。
 */
int parse_expression(jc_czyString text, CalcNumber* out_result, const char** out_error);

#endif //CALCULATOR_PARSER_H
