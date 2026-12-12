# B_deal_json.py
#
# config.json 的读写。上层模块（C_modes、C_types……）都通过这里操作配置文件，
# 保证 JSON 处理只有一份实现。

import json
from pathlib import Path

CONFIG_PATH = Path(__file__).parent / "config.json"


def load_config() -> dict:
    """读配置，永远返回 dict。读不到或格式不对时返回空 dict 并提示。"""
    try:
        with open(CONFIG_PATH, encoding="utf-8") as f:
            data = json.load(f)
    except FileNotFoundError:
        print(f"Config file {CONFIG_PATH.name} not found, using defaults")
        return {}
    except json.JSONDecodeError as e:
        print(f"Config file is not valid JSON: {e}")
        return {}

    if not isinstance(data, dict):
        print(f"Config file {CONFIG_PATH.name} must contain a JSON object, using defaults")
        return {}

    return data


def save_config(cfg: dict) -> None:
    """整体重写配置文件。写失败抛 OSError，由调用方决定怎么提示。"""
    with open(CONFIG_PATH, "w", encoding="utf-8") as f:
        json.dump(cfg, f, ensure_ascii=False, indent=2)
