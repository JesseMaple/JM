# B_deal_line.py
#
# 按行读取文件：一行一个元素。
# 换行符（\n / \r\n）由 Python 的通用换行处理，这里只去掉行尾的 \n。
# 空行会保留为空串 ""。

def read_file(path: str) -> list[str]:
    with open(path, encoding="utf-8") as f:
        return [line.rstrip("\n") for line in f]
