# C_reads.py
#
# 处理 read 命令，把文件内容读成元素列表。
# 对应 help 里的定义：read [together] <file_name...>
#
# 形式：
#   read <file>                 单文件
#   read together <file> ...    多文件，按文件顺序合并成一个列表
#
# 解析方式由 config.json 里的 type 决定：
#   line -> 一行一个元素
#   csv  -> 按逗号切字段，保留空串

import B_deal_csv
import B_deal_line
from B_deal_json import load_config

_READERS = {
    "line": B_deal_line.read_file,
    "csv": B_deal_csv.read_file,
}


def b_read(args: list[str]) -> list[str] | None:
    """成功返回元素列表，失败返回 None。"""
    if len(args) < 2:
        print("Unknown command")
        return None

    together = args[1] == "together"
    files = args[2:] if together else args[1:]

    if not files:
        print("No file given")
        return None

    if not together and len(files) > 1:
        print("Too many files (use 'read together' for multiple files)")
        return None

    cfg = load_config()
    kind = cfg.get("type", "line")

    reader = _READERS.get(kind)
    if reader is None:
        print(f"Unknown type in config: {kind}")
        return None

    result: list[str] = []
    for path in files:
        try:
            part = reader(path)
        except FileNotFoundError:
            print(f"File not found: {path}")
            return None
        except OSError as e:
            print(f"Failed to read {path}: {e}")
            return None

        result.extend(part)
        print(f"Read {len(part)} element(s) from {path}")

    print(f"Total: {len(result)} element(s), type = {kind}")
    return result
