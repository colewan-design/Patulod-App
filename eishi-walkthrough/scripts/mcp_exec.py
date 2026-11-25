"""
mcp_exec.py - run code in a *live* Blender session through the official Blender MCP server.

This is a tiny stdio MCP client. It launches the official `blender-mcp` server
(Blender Lab, https://projects.blender.org/lab/blender_mcp) with uvx, and the
server relays calls to the Blender add-on listening on localhost:9876.

Runs with the system Python (NOT inside Blender).

Examples
--------
  # verify the connection (prints Blender version + scene summary)
  python scripts/mcp_exec.py --check

  # run a pipeline stage inside the open Blender window (you can watch it build)
  python scripts/mcp_exec.py --stage generate_building
  python scripts/mcp_exec.py --stage all

  # run arbitrary bpy code
  python scripts/mcp_exec.py --code "import bpy; result = {'objects': len(bpy.data.objects)}"

  # save a screenshot of the Blender window
  python scripts/mcp_exec.py --screenshot output/previews/_blender_window.png
"""

from __future__ import annotations

import argparse
import base64
import json
import os
import shutil
import subprocess
import sys
import threading
import time

HERE = os.path.dirname(os.path.abspath(__file__))
PROJECT = os.path.dirname(HERE)

SERVER_SOURCE = "git+https://projects.blender.org/lab/blender_mcp.git@v1.0.3#subdirectory=mcp"
STAGES = ("generate_building", "setup_materials", "setup_lighting", "animate_camera")


def _find_uvx() -> str:
    exe = shutil.which("uvx")
    if exe:
        return exe
    fallback = os.path.expandvars(r"%LOCALAPPDATA%\Microsoft\WinGet\Links\uvx.exe")
    if os.path.exists(fallback):
        return fallback
    sys.exit("uvx not found - install uv first (winget install astral-sh.uv)")


class MCPClient:
    def __init__(self) -> None:
        self.proc = subprocess.Popen(
            [_find_uvx(), "--from", SERVER_SOURCE, "blender-mcp"],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            encoding="utf-8",
        )
        self._stderr: list[str] = []
        threading.Thread(target=lambda: self._stderr.extend(self.proc.stderr), daemon=True).start()
        self._id = 0
        self._request("initialize", {
            "protocolVersion": "2025-06-18",
            "capabilities": {},
            "clientInfo": {"name": "eishi-walkthrough", "version": "1.0"},
        })
        self._notify("notifications/initialized")

    def _notify(self, method: str, params: dict | None = None) -> None:
        msg = {"jsonrpc": "2.0", "method": method}
        if params is not None:
            msg["params"] = params
        self.proc.stdin.write(json.dumps(msg) + "\n")
        self.proc.stdin.flush()

    def _request(self, method: str, params: dict, timeout: float = 1800) -> dict:
        self._id += 1
        rid = self._id
        self.proc.stdin.write(json.dumps({"jsonrpc": "2.0", "id": rid, "method": method, "params": params}) + "\n")
        self.proc.stdin.flush()
        end = time.time() + timeout
        while time.time() < end:
            line = self.proc.stdout.readline()
            if not line:
                break
            try:
                msg = json.loads(line)
            except json.JSONDecodeError:
                continue
            if msg.get("id") == rid:
                if "error" in msg:
                    raise RuntimeError("MCP error: %s" % msg["error"])
                return msg["result"]
        raise RuntimeError("No MCP response. Server stderr:\n" + "".join(self._stderr[-20:]))

    def call(self, tool: str, arguments: dict | None = None) -> dict:
        return self._request("tools/call", {"name": tool, "arguments": arguments or {}})

    def execute(self, code: str) -> dict:
        res = self.call("execute_blender_code", {"code": code})
        payload = res.get("structuredContent")
        if payload is None:
            text = "".join(c.get("text", "") for c in res.get("content", []) if c.get("type") == "text")
            try:
                payload = json.loads(text)
            except json.JSONDecodeError:
                payload = {"status": "error" if res.get("isError") else "ok", "raw": text}
        return payload

    def close(self) -> None:
        try:
            self.proc.stdin.close()
            self.proc.wait(timeout=10)
        except Exception:
            self.proc.kill()


def stage_code(stage: str) -> str:
    """bpy code that (re)imports a pipeline module from scripts/ and runs it in the live session."""
    scripts = HERE.replace("\\", "/")
    return (
        "import sys, importlib\n"
        f"SCRIPTS = {scripts!r}\n"
        "if SCRIPTS not in sys.path:\n"
        "    sys.path.insert(0, SCRIPTS)\n"
        "import common\n"
        "importlib.reload(common)\n"
        f"import {stage} as _stage\n"
        "importlib.reload(_stage)\n"
        "result = _stage.main(live=True) or {}\n"
    )


def _print_payload(label: str, payload: dict) -> bool:
    ok = payload.get("status") == "ok"
    print(f"[{label}] status={payload.get('status')}")
    out = (payload.get("stdout") or "").strip()
    if out:
        print(out)
    if payload.get("result"):
        print(json.dumps(payload["result"], indent=2)[:4000])
    for key in ("error", "message", "traceback", "raw", "stderr"):
        if payload.get(key):
            print(f"{key}: {payload[key]}"[:6000])
    return ok


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="verify the MCP connection")
    ap.add_argument("--stage", choices=STAGES + ("all",), help="run a pipeline stage in the live Blender")
    ap.add_argument("--code", help="bpy code to execute")
    ap.add_argument("--file", help="execute the bpy code in this .py file")
    ap.add_argument("--screenshot", help="save a PNG screenshot of the Blender window")
    args = ap.parse_args()
    if args.file:
        with open(args.file, encoding="utf-8") as fh:
            args.code = fh.read()

    client = MCPClient()
    ok = True
    try:
        if args.check:
            ok &= _print_payload("check", client.execute(
                "import bpy\n"
                "result = {'blender': bpy.app.version_string, 'file': bpy.data.filepath or '<unsaved>',\n"
                "          'scenes': [s.name for s in bpy.data.scenes], 'objects': len(bpy.data.objects)}\n"))
        if args.stage:
            for stage in (STAGES if args.stage == "all" else (args.stage,)):
                t0 = time.time()
                ok &= _print_payload(stage, client.execute(stage_code(stage)))
                print(f"[{stage}] {time.time() - t0:.1f}s")
                if not ok:
                    break
        if args.code:
            ok &= _print_payload("code", client.execute(args.code))
        if args.screenshot:
            res = client.call("get_screenshot_of_window_as_image", {})
            img = next((c for c in res.get("content", []) if c.get("type") == "image"), None)
            if img is None:
                print("screenshot failed:", json.dumps(res)[:1000])
                ok = False
            else:
                path = os.path.abspath(args.screenshot)
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "wb") as fh:
                    fh.write(base64.b64decode(img["data"]))
                print("screenshot ->", path)
    finally:
        client.close()
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
