#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Export the nine character cells of Keywi's ENMessagEase main board.
Fail loudly on unexpected Kotlin structure; Android remains the source of truth.
"""
import argparse
import json
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parents[3]
SOURCE = ROOT / "app/src/main/java/com/dessalines/thumbkey/keyboards/ENMessagEase.kt"
OUT = ROOT / "desktop/plasma6/layout/Board.js"
PORTABLE = ROOT / "core/boards/en-messagease-main.json"
SLOTS = ["center", "topLeft", "top", "topRight", "left", "right",
         "bottomLeft", "bottom", "bottomRight"]

def export(source):
    main = source.split("val KB_EN_MESSAGEASE_MAIN =", 1)[1].split("val KB_EN_MESSAGEASE_SHIFTED =", 1)[0]
    cells = []
    # KeyItemC declarations are at a fixed nesting level in this source.
    blocks = re.findall(r'(?ms)^                KeyItemC\(\n(.*?)^                \),', main)
    if len(blocks) != 9:
        raise ValueError(f"Expected nine cells, got {len(blocks)}")
    for block in blocks:
        match = re.search(r"swipeType = (\w+)", block)
        mode = match.group(1) if match else "EIGHT_WAY"
        bindings = {}
        for slot in SLOTS:
            char = re.search(rf'(?m)^                    {slot} = KeyC\(("(?:[^"\\]|\\.)*")', block)
            if char:
                bindings[slot] = {"kind": "text", "text": json.loads(char.group(1))}
            elif re.search(rf"(?m)^                    {slot} =", block):
                # R's two shift actions are intentional and verified against the Kotlin.
                if slot == "top" and "action = ToggleShiftMode(true)" in block:
                    bindings[slot] = {"kind": "shiftOn", "text": "⇧"}
                elif slot == "bottom" and "ToggleShiftMode(false)" in block:
                    bindings[slot] = {"kind": "shiftOff", "text": "⇩"}
                else:
                    raise ValueError(f"Unsupported action in {slot}: {block}")
        if "center" not in bindings:
            raise ValueError(f"Missing center: {block}")
        cells.append({"mode": mode, "bindings": bindings})
    if "".join(c["bindings"]["center"]["text"] for c in cells) != "anihortes":
        raise ValueError("Board center order changed; review export")
    return {"schemaVersion": 1, "id": "en-messagease-main", "columns": 3, "cells": cells}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=pathlib.Path, default=SOURCE)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    board = export(args.source.read_text())
    output = "// SPDX-License-Identifier: GPL-3.0-or-later\n// Generated from Android ENMessagEase.kt. Do not edit by hand.\nvar cells = " + json.dumps(board["cells"], ensure_ascii=False, indent=2) + ";\n"
    artifacts = {OUT: output, PORTABLE: json.dumps(board, ensure_ascii=False, indent=2) + "\n"}
    for path, content in artifacts.items():
        if args.check:
            if path.read_text() != content:
                raise SystemExit(f"{path} is stale; rerun export-layout.py")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content)

if __name__ == "__main__":
    main()
