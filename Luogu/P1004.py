import sys

# 快速读入所有数据
data = sys.stdin.read().split()
if not data:
    exit()

n = int(data[0])
val = [[0] * (n + 1) for _ in range(n + 1)]

idx = 1
while idx < len(data):
    x, y, v = int(data[idx]), int(data[idx+1]), int(data[idx+2])
    idx += 3
    if x == 0 and y == 0 and v == 0:
        break
    val[x][y] = v

# dp[k][i1][i2] 表示两个人同时走了k步，分别在第i1行和第i2行时的最大得分
dp = [[[0] * (n + 1) for _ in range(n + 1)] for _ in range(2 * n + 1)]

# 总步数 k 从 2 走到 2*n (因为起点(1,1)的步数算作2)
for k in range(2, 2 * n + 1):
    # 小人A可能所在的行 i1，范围受限于步数 k 和 边界 n
    for i1 in range(max(1, k - n), min(n, k - 1) + 1):
        for i2 in range(max(1, k - n), min(n, k - 1) + 1):
            j1 = k - i1
            j2 = k - i2
            
            # 当前格子的得分
            if i1 == i2:
                score = val[i1][j1] # 两人踩在同一格，只算一次
            else:
                score = val[i1][j1] + val[i2][j2] # 不同格，算两次
            
            # 从四个方向转移过来（两人各自可能向下或向右）
            dp[k][i1][i2] = max(
                dp[k-1][i1-1][i2-1], # 都向下
                dp[k-1][i1-1][i2],   # A下，B右
                dp[k-1][i1][i2-1],   # A右，B下
                dp[k-1][i1][i2]      # 都向右
            ) + score

print(dp[2 * n][n][n])