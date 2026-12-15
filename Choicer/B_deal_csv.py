# B_deal_csv.py
#
# 按 CSV 规则读取文件：逗号分隔，字段保留空串。
# 例："a,,b" -> ["a", "", "b"]
#
# 多个行会按顺序拼成一个扁平的元素列表。

def read_file(path: str) -> list[str]:
    result: list[str] = []
    with open(path, encoding="utf-8", newline="") as f:
        for line in f:
            result.extend(line.rstrip("\r\n").split(","))
    return result
