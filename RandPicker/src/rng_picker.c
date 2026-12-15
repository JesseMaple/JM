/*
 * 随机采样模块实现。
 *
 * 为什么不用 rand()：
 *   1. rand() 的取值范围通常只有 15~31 位，选项很多时下标会有偏差；
 *   2. “rand() % count” 在 count 不能整除取值范围时会产生取模偏差；
 *   3. 各个 C 运行库的 rand() 序列质量差异较大。
 * 这里的做法：xorshift64* 产生 64 位随机数，再用拒绝采样把范围裁成
 * count 的整数倍，剩下的余数完全均匀。
 */

#include "rng_picker.h"

#include <stdint.h>
#include <time.h>

#ifdef _WIN32
#include <process.h>
#else
#include <unistd.h>
#endif

/* 非零初始状态，避免极端情况下全零状态导致发生器停摆 */
static unsigned long long g_state = 0x9E3779B97F4A7C15ULL;

/* xorshift64*：一次迭代得到 64 位随机值 */
static unsigned long long next_random_value(void) {
    unsigned long long x = g_state;
    x ^= x >> 12;
    x ^= x << 25;
    x ^= x >> 27;
    g_state = x;
    return x * 0x2545F4914F6CDD1DULL;
}

void rng_seed_with(unsigned long long seed) {
    if (seed == 0) {
        seed = 0x9E3779B97F4A7C15ULL;
    }
    g_state = seed;
    /* 先空转几次，削弱相近种子之间的相关性 */
    next_random_value();
    next_random_value();
}

void rng_seed_from_time(void) {
    unsigned long long seed = (unsigned long long)time(NULL);
    seed ^= ((unsigned long long)clock() << 16);
#ifdef _WIN32
    seed ^= ((unsigned long long)_getpid() << 32);
#else
    seed ^= ((unsigned long long)getpid() << 32);
#endif
    rng_seed_with(seed);
}

size_t rng_pick_index(size_t count) {
    unsigned long long limit = (unsigned long long)count;
    unsigned long long range;
    unsigned long long value;

    if (count <= 1) {
        return 0;
    }

    /* 把 64 位空间裁成 count 的整数倍：落在 [0, range) 内的数取模后严格均匀 */
    range = (UINT64_MAX / limit) * limit;
    if (range == 0) {
        /* 理论上不会发生（count 不超过 2^64-1），保留保护 */
        return 0;
    }

    do {
        value = next_random_value();
    } while (value >= range);

    return (size_t)(value % limit);
}
