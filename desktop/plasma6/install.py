#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Per-user installer for the Plasma 6.6 Qt Virtual Keyboard experiment."""
import argparse
import os
import pathlib
import shutil
import tempfile

HERE = pathlib.Path(__file__).resolve().parent
DATA = pathlib.Path(os.environ.get("XDG_DATA_HOME") or pathlib.Path.home() / ".local/share")
NAME = "org.birdmachine.keywi.plasma6"
DEST = DATA / NAME
ENTRY = DATA / "applications" / (NAME + ".desktop")

def desktop_exec(path):
    # Desktop Entry Exec quoting has two escape passes.
    arg = str(path).replace("%", "%%")
    arg = "".join("\\" + c if c in '\\"$\x60' else c for c in arg)
    return '"' + arg.replace("\\", "\\\\") + '"'

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=pathlib.Path,
                        help="existing Plasma Qt layout directory")
    parser.add_argument("--uninstall", action="store_true")
    args = parser.parse_args()
    if args.uninstall:
        ENTRY.unlink(missing_ok=True)
        if DEST.exists():
            shutil.rmtree(DEST)
        print("Removed Keywi files. Select Plasma Keyboard in System Settings again.")
        return
    if not shutil.which("plasma-keyboard"):
        parser.error("plasma-keyboard executable is required")
    candidates = [pathlib.Path(p) / "plasma/keyboard/layouts" for p in
                  [str(DATA)] + os.environ.get("XDG_DATA_DIRS", "/usr/local/share:/usr/share").split(":")]
    source = args.source or next((p for p in candidates if (p / "fallback/main.qml").is_file()), None)
    if not source or not (source / "fallback/main.qml").is_file():
        parser.error("Plasma Qt layout directory not found (requires Qt-based Plasma Keyboard). Use --source.")
    DATA.mkdir(parents=True, exist_ok=True)
    # Prepare fully before replacing our own previous installation.
    with tempfile.TemporaryDirectory(prefix=".keywi-", dir=DATA) as temp:
        staged = pathlib.Path(temp) / "install"
        staged.mkdir()
        layouts = staged / "layouts"
        shutil.copytree(source, layouts)
        for locale in ("en_US", "en_GB"):
            target = layouts / locale
            target.mkdir(exist_ok=True)
            (target / "main.fallback").unlink(missing_ok=True)
            for file in (HERE / "layout").iterdir():
                shutil.copy2(file, target / file.name)
        shutil.copy2(HERE / "launch.sh", staged / "launch.sh")
        (staged / "launch.sh").chmod(0o755)
        if DEST.exists():
            shutil.rmtree(DEST)
        staged.rename(DEST)
    ENTRY.parent.mkdir(parents=True, exist_ok=True)
    ENTRY.write_text("[Desktop Entry]\nName=Keywi (Experimental)\nType=Application\n"
                     "NoDisplay=true\nX-KDE-Wayland-VirtualKeyboard=true\n"
                     "Icon=input-keyboard-virtual\nExec=" + desktop_exec(DEST / "launch.sh") + "\n")
    print("Installed Keywi. Select it in Plasma System Settings > Keyboard > Virtual Keyboard.")
    print("Choose English (US or UK) in the Plasma keyboard language settings.")

if __name__ == "__main__":
    main()
