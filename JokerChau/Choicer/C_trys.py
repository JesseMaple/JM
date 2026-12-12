# C_trys.py
#
# 处理 try 命令：从当前元素列表里随机抽取一个。
# 对应 help 里的定义：try --try extraction once
#
# mode 决定抽完怎么处理：
#   choose_one            -> 抽一个，列表不变
#   choose_one_&_remove   -> 抽一个，并从列表里删掉（不放回）
#
# options 由 main 传入，是同一个 list 对象；删除是原地操作，
# 调用方看到的列表会同步变短。

import random

from B_deal_json import load_config

_MODES = ("choose_one", "choose_one_&_remove")


def b_try(args: list[str], options: list[str] | None) -> str | None:
    """成功返回抽到的元素，失败返回 None。"""
    if len(args) != 1 or args[0] != "try":
        print("Unknown command")
        return None

    if not options:
        print("No elements to choose from (use 'read' first)")
        return None

    cfg = load_config()
    mode = cfg.get("mode", "choose_one")

    if mode not in _MODES:
        print(f"Unknown mode in config: {mode}")
        return None

    index = random.randrange(len(options))
    chosen = options[index]

    if mode == "choose_one_&_remove":
        del options[index]
        print(chosen)
        print(f"Removed from list, {len(options)} element(s) left")
    else:
        print(chosen)

    return chosen
