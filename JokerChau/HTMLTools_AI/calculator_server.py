#!/usr/bin/env python3
"""Tiny local helper for HTMLTools_AI.

Serves the HTML folder on 127.0.0.1:8765 and exposes
POST /launch-calculator, which starts Calculator.exe in this folder.

Run:
    py -3 calculator_server.py --open
or double-click start_calculator_tool.bat
"""
from __future__ import annotations

import argparse
import http.server
import json
import os
import subprocess
import sys
import threading
import webbrowser
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
CALC_EXE = BASE_DIR / "Calculator.exe"
CAL_HTML = BASE_DIR / "cal.html"
HOST = "127.0.0.1"
PORT = 8765

ALLOWED_ORIGINS = {
    "null",
    f"http://{HOST}:{PORT}",
    f"http://localhost:{PORT}",
}


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(BASE_DIR), **kwargs)

    def end_headers(self):
        # cal.html may be opened from file://, whose Origin is "null".
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        super().end_headers()

    def _json(self, status: int, payload: dict) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self):
        self.send_response(204)
        self.end_headers()

    def do_GET(self):
        if self.path.split("?", 1)[0] == "/health":
            self._json(200, {"ok": True, "exe": str(CALC_EXE), "exists": CALC_EXE.is_file()})
            return
        return super().do_GET()

    def do_POST(self):
        if self.path.split("?", 1)[0] != "/launch-calculator":
            self._json(404, {"ok": False, "message": "not found"})
            return

        origin = self.headers.get("Origin")
        if origin is not None and origin not in ALLOWED_ORIGINS:
            self._json(403, {"ok": False, "message": "origin not allowed"})
            return

        if not CALC_EXE.is_file():
            self._json(500, {"ok": False, "message": f"not found: {CALC_EXE}"})
            return

        try:
            kwargs = {"cwd": str(BASE_DIR)}
            if os.name == "nt":
                # Give the console calculator its own window so it does not
                # share this server's console.
                kwargs["creationflags"] = subprocess.CREATE_NEW_CONSOLE
            subprocess.Popen([str(CALC_EXE)], **kwargs)
        except Exception as exc:  # pragma: no cover - runtime feedback
            self._json(500, {"ok": False, "message": str(exc)})
            return

        self._json(200, {"ok": True})


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--open", action="store_true", help="open cal.html after starting")
    args = parser.parse_args()

    try:
        server = http.server.ThreadingHTTPServer((HOST, PORT), Handler)
    except OSError as exc:
        print(f"无法监听 {HOST}:{PORT}: {exc}", file=sys.stderr)
        print("可能本地服务已经启动，直接使用那个窗口即可。", file=sys.stderr)
        return 1

    print(f"本地服务已启动: http://{HOST}:{PORT}/cal.html")
    print("保持这个窗口打开。按 Ctrl+C 可停止服务。")

    if args.open:
        threading.Timer(0.6, lambda: webbrowser.open(CAL_HTML.as_uri())).start()

    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\n本地服务已停止。")
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
