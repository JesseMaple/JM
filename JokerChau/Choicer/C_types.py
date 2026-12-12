# C_types.py
#
# 处理 type 命令，改动配置文件里的 type 字段。
# 对应 help 里的定义：type <line/csv/...>
# 后面加新类型时，只改 _VALID_TYPES 这一行。

from B_deal_json import load_config, save_config

_VALID_TYPES = ("line", "csv")


def b_type(args: list[str]) -> None:
    if len(args) != 2 or args[0] != "type" or args[1] not in _VALID_TYPES:
        print("Unknown command")
        return

    chosen_type = args[1]
    cfg = load_config()

    if cfg.get("type") == chosen_type:
        print(f"Type is already {chosen_type}")
        return

    cfg["type"] = chosen_type
    try:
        save_config(cfg)
    except OSError as e:
        print(f"Failed to save config: {e}")
        return

    print(f"Type set to {chosen_type}")
