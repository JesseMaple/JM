#ifndef RANDPICK_RNG_PICKER_H
#define RANDPICK_RNG_PICKER_H

#include <stddef.h>

/*
 * 随机采样模块。
 *
 * 采用 64 位 xorshift* 伪随机数发生器 + 拒绝采样，
 * 保证返回的下标在 [0, count) 内严格均匀（不存在取模偏差）。
 */

/* 用当前时间、进程号与时钟计数播种；程序启动时调用一次即可。 */
void rng_seed_from_time(void);

/* 用指定种子播种，便于单元测试复现序列；传入 0 会自动替换为非零种子。 */
void rng_seed_with(unsigned long long seed);

/* 返回 [0, count) 内的均匀随机下标；count 为 0 时返回 0（由调用方负责空池判断）。 */
size_t rng_pick_index(size_t count);

#endif /* RANDPICK_RNG_PICKER_H */
