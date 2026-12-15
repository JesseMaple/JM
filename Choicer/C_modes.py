# C_modes.py
#
# 处理 mode 命令，改动配置文件里的 mode 字段。
# 对应 help 里的定义：mode <choose_one/choose_one_&_remove/...>

from B_deal_json import load_config, save_config

_VALID_MODES = ("choose_one", "choose_one_&_remove")


def b_mode(args: list[str]) -> None:
    if len(args) != 2 or args[0] != "mode" or args[1] not in _VALID_MODES:
        print("Unknown command")
        return

    chosen_mode = args[1]
    cfg = load_config()

    if cfg.get("mode") == chosen_mode:
        print(f"Mode is already {chosen_mode}")
        return

    cfg["mode"] = chosen_mode
    try:
        save_config(cfg)
    except OSError as e:
        print(f"Failed to save config: {e}")
        return

    print(f"Mode set to {chosen_mode}")
