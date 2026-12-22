# SPDX-License-Identifier: GPL-3.0-or-later
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
class InstallerTest(unittest.TestCase):
    def test_install_launch_uninstall(self):
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            source = root / "stock"
            (source / "fallback").mkdir(parents=True)
            (source / "fallback/main.qml").write_text("stock fallback")
            (source / "en_US").mkdir()
            (source / "en_US/main.fallback").touch()
            (source / "en_US/symbols.fallback").touch()
            binpath = root / "bin"
            binpath.mkdir()
            fake = binpath / "plasma-keyboard"
            fake.write_text('#!/bin/sh\nprintf "%s\\n" "$PLASMA_KEYBOARD_USE_QT_LAYOUTS" "$QT_VIRTUALKEYBOARD_LAYOUT_PATH" "$1"\n')
            fake.chmod(0o755)
            data = root / "test data"
            env = dict(os.environ, XDG_DATA_HOME=str(data), PATH=str(binpath)+":"+os.environ["PATH"])
            install = [sys.executable, str(ROOT / "install.py")]
            for _ in range(2):
                subprocess.run(install+["--source",str(source)], env=env, check=True)
            dest = data / "org.birdmachine.keywi.plasma6"
            entry = data / "applications/org.birdmachine.keywi.plasma6.desktop"
            self.assertTrue((dest / "layouts/en_US/main.qml").is_file())
            self.assertFalse((dest / "layouts/en_US/main.fallback").exists())
            self.assertTrue((dest / "layouts/en_US/symbols.fallback").exists())
            self.assertTrue((dest / "layouts/en_GB/main.qml").is_file())
            self.assertTrue((source / "en_US/main.fallback").exists())
            self.assertIn("X-KDE-Wayland-VirtualKeyboard=true", entry.read_text())
            if subprocess.call(["sh","-c","command -v desktop-file-validate >/dev/null"]) == 0:
                subprocess.run(["desktop-file-validate",str(entry)],check=True)
            out = subprocess.check_output([str(dest / "launch.sh"),"argument"],env=env,text=True)
            self.assertEqual(out.splitlines(),["1",str(dest/"layouts"),"argument"])
            subprocess.run(install+["--uninstall"],env=env,check=True)
            self.assertFalse(entry.exists())
            self.assertFalse(dest.exists())
            self.assertTrue(source.exists())
if __name__ == "__main__":
    unittest.main()
