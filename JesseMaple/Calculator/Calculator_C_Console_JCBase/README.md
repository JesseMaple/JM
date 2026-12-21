# Calculator

一个用 C23 写的命令行计算器，表达式求值部分由手写递归下降解析器完成，字符串、容器和 I/O 依赖 [JCBase](https://github.com/JokerChau/JCBase)。

**注意：该项目目前已经完结**

## 获取

目前没有发布预编译的可执行文件，只能从源码构建。项目位于仓库 `JesseMaple/JM` 的 `JesseMaple/Calculator/C_console_JCBase` 目录下：

```bash
git clone https://github.com/JesseMaple/JM.git
cd JM/JesseMaple/Calculator/C_console_JCBase
```

（目录名是 `C_console_JCBase`，`console` 首字母小写。）只想要这个目录可以用稀疏检出：

```bash
git clone --filter=blob:none --sparse https://github.com/JesseMaple/JM.git
cd JM
git sparse-checkout set JesseMaple/Calculator/C_console_JCBase
```

JCBase 已经作为子项目放在 `lib/JCBase/` 下，不需要另外下载。要升级 JCBase，把新版本的 `JCBase/` 目录覆盖到 `lib/JCBase/` 即可。

## 构建

需要：

- CMake 3.21 或更高；
- 支持 C23 的 C 编译器（GCC 13+ / Clang 16+ / 较新的 MSVC）；
- 非 MSVC 平台会额外链接 `libm`（已在 `CMakeLists.txt` 里处理）。

命令行：

```bash
cmake -S . -B build -DCMAKE_BUILD_TYPE=Release
cmake --build build
```

Windows 上运行 `build\Calculator.exe`，其它平台运行 `./build/Calculator`。

在 CLion 里打开项目目录，等 CMake 自动导入后直接运行 `Calculator` 即可。第一次打开或者改过 `CMakeLists.txt` 后，记得执行一次 **Reload CMake Project**。

## 使用

启动后进入命令模式：

| 命令 | 作用 |
|---|---|
| `start` | 进入表达式模式 |
| `method` | 列出运算符 |
| `help` | 列出命令 |
| `version` | 显示版本 |
| `exit` | 退出程序 |

进入 `start` 后每行输入一个表达式，结果以 `= ...` 输出。输入 `return` 或空行返回命令模式。

示例：

```text
Calculator > start
Expression > 1 + 2 * 3
= 7
Expression > 2 ^ 3 ^ 2
= 512
Expression > (-2) & 2
= 1.41421i
= -1.41421i
Expression > (-8) & 3
= 1+1.73205i
= -2
= 1-1.73205i
Expression > return
Calculator > exit
```

## 表达式语法

```
expr   := term (('+' | '-') term)*
term   := unary (('*' | '/' | '//' | '%') unary)*
unary  := ('+' | '-') unary | power
power  := factor (('^' | '&') unary)?
factor := 数字 | '(' expr ')'
```

优先级从低到高：

| 优先级 | 运算符 | 结合性 |
|---|---|---|
| 1 | `+` `-`（二元） | 左 |
| 2 | `*` `/` `//` `%` | 左 |
| 3 | `+` `-`（一元） | 右 |
| 4 | `^` `&` | **右** |
| 5 | 括号、数字 | — |

由此得到的约定：

- `-2^2` = `-(2^2)` = `-4`；
- `(-2)^2` = `4`；
- `2^3^2` = `2^(3^2)` = `512`；
- `2^3&2` = `2^(3&2)`；
- `2^-2` = `0.25`。

## 运算规则

| 运算 | 说明 |
|---|---|
| `+` `-` `*` | 复数运算 |
| `/` | 复数除法；除数为 0 报错 |
| `//` | 整数除法，向零截断；只接受实数（虚部为 0） |
| `%` | 取模，符号随被除数（与 C 一致）；只接受实数 |
| `^` | 幂，右结合 |
| `&` | 开方：`a & n` = `a^(1/n)`，左为被开方数，右为次数，右结合；整数次数返回全部 `|n|` 个根 |

结果是复数时按以下格式输出：

- 虚部为 0：`= 7`
- 实部为 0：`= 1.41421i`
- 都有：`= 1+2i` / `= 1-2i`

打印时会清掉 `1e-12` 量级的数值误差，所以 `(-2)&2` 显示为 `1.41421i`，不会带一个 `8.6e-17` 的实部。

### 多值结果与错误

- `&` 的整数次数会展开成 `|n|` 个根，按 `k = 0..|n|-1`、角度 `(θ + 2kπ)/n` 排列，θ 取主值 `(-π, π]`；
- 多个多值参与运算时按**左外右内**做笛卡尔展开，结果**不去重**（例如 `(4&2)*(4&2)` 输出 4 个结果：`4, -4, -4, 4`）；
- 每条分支出错时只记录一条错误并停止该分支，其余分支继续。比如 `(1&4)+(0&0)` 输出 4 条 `invalid`，而 `(1&0)+2` 只输出 1 条 `hasAny`；
- 数值与错误按出现顺序输出，语法错误只产生一条错误（如空表达式、缺少右括号）。

根的数量超过 10000 时报错 `次数太大`。非整数次数（如 `2 & 2.5`）只返回主值，不展开。

### 特殊值与错误

| 情况 | 结果 |
|---|---|
| `0^0` | 报错 `0^0 未定义` |
| `8 & 0` | 报错 `invalid` |
| `1 & 0` | 报错 `hasAny` |
| `a & 0`（a ≠ 1） | 报错 `invalid` |
| `0 & n`（n > 0） | 返回一个 `0` |
| 负数开方，如 `(-2)&2` | 返回全部根 `1.41421i`、`-1.41421i` |
| 负数奇次根，如 `(-8)&3` | 返回全部 3 个根：`1+1.73205i`、`-2`、`1-1.73205i` |
| `a & -n` | 支持，返回 `|n|` 个根 |
| 结果溢出成 `inf` | 报错 `结果溢出` |
| 数字字面量溢出（如 `1e999`） | 报错 `数字太大` |
| 除数为 0（`/`、`//`、`%`） | 报错 |
| 复数参与 `//` 或 `%` | 报错 `invalid` |

说明：

- `//` 和 `%` 使用 `long long` 运算，与 C 的向零截断一致；
- 空白只用于分隔，`1 2` 会报 `表达式末尾有多余字符`；
- 语法错误（缺右括号、缺数字等）都有对应的错误信息。

## 项目结构

```
Calculator/
├── main.c            命令循环与结果输出
├── parser.h          解析器接口，CalcNumber / ParseEntry / ParseResult
├── parser.c          递归下降解析、复数运算与多值展开
├── CMakeLists.txt    构建配置（静态链接 JCBase）
└── lib/JCBase/       JCBase 子项目
```

解析器内部用 `jccstr_viewBuffer` 取一次指针，再用 `char*` 扫描；字符串的生命周期由 `crazyString` 管理。

## 解析器接口

```c
typedef struct { double re; double im; } CalcNumber;

typedef struct {
    bool        isError;
    CalcNumber  value;    /* isError == false 时有效 */
    const char* error;    /* isError == true 时有效 */
} ParseEntry;

typedef struct {
    ParseEntry* entries;
    size_t      count;
} ParseResult;

ParseResult parse_expression(jc_czyString text);
void parse_result_free(ParseResult* result);
```

调用方按 `entries` 数组顺序遍历；数值与错误混排，错误文本是静态字符串，不需要释放。用完调用 `parse_result_free`。

## 许可证

暂无。
