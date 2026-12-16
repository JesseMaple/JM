//
// Created by JokerChau on 2026/12/12.
//

#ifndef CALCULATOR_PARSER_H
#define CALCULATOR_PARSER_H

#include "JC_crazyString.h"
#include <stdbool.h>
#include <stddef.h>

/* 计算结果，可能是复数 */
typedef struct
{
    double re;
    double im;
} CalcNumber;

/* 解析结果中的一项：要么是一个数值，要么是一条错误 */
typedef struct
{
    bool isError;
    CalcNumber value;    /* isError == false 时有效 */
    const char* error;   /* isError == true 时有效 */
} ParseEntry;

/* 解析器按出现顺序返回的所有结果/错误 */
typedef struct
{
    ParseEntry* entries;
    size_t count;
} ParseResult;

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
 * 结果可能是复数、可能是多个（例如 & 的多个根）。
 * 返回的数组里，数值与错误按计算过程中出现的顺序排列；
 * 出错的分支停止并留下一条错误，其余分支继续。
 */
ParseResult parse_expression(jc_czyString text);

/* 释放 ParseResult 里的数组；错误文本本身是静态字符串，不用释放 */
void parse_result_free(ParseResult* result);

#endif //CALCULATOR_PARSER_H
