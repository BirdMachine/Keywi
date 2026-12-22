#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Run only in a disposable account/container, inside a private dbus-run-session.
# Never use the user's live compositor or configuration.
set -eu
here=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
temp=$(mktemp -d)
pid=
cleanup() {
    if [ -n "$pid" ]; then kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; fi
    rm -rf "$temp"
}
trap cleanup EXIT
trap 'exit 130' HUP INT TERM
export XDG_RUNTIME_DIR="$temp/runtime"
export XDG_DATA_HOME="$temp/data"
export XDG_CONFIG_HOME="$temp/config"
export XDG_CACHE_HOME="$temp/cache"
export XDG_SESSION_TYPE=wayland
export KWIN_IM_SHOW_ALWAYS=1
export KWIN_IM_WAYLAND_DEBUG=1
export LIBGL_ALWAYS_SOFTWARE=1
export LC_ALL=C.UTF-8
unset WAYLAND_DISPLAY WAYLAND_SOCKET DISPLAY QT_IM_MODULE
mkdir -m 700 "$XDG_RUNTIME_DIR" "$XDG_CONFIG_HOME"
python3 "$here/../install.py"
launcher="$XDG_DATA_HOME/org.birdmachine.keywi.plasma6/launch.sh"
printf '[Wayland]\nVirtualKeyboardEnabled=true\n' > "$XDG_CONFIG_HOME/kwinrc"
# The compositor creates a privileged input-method connection for this command.
"${KEYWI_KWIN_BINARY:-kwin_wayland}" --virtual --no-lockscreen --socket keywi-ci --inputmethod "$launcher" >"$temp/kwin.log" 2>&1 &
pid=$!
# Observe the actual host's private Wayland handshake and QML load. No input injection.
for i in $(seq 1 60); do
    if ! kill -0 "$pid" 2>/dev/null; then break; fi
    if grep -Eq 'bind\(.*"zwp_input_method_v1"' "$temp/kwin.log" &&
       grep -Eq 'zwp_input_panel_v1[^ ]*\.get_input_panel_surface' "$temp/kwin.log" &&
       grep -Fq 'Keywi: ME-like layout loaded' "$temp/kwin.log"; then
        echo "PASS: KWin input-method binding, native panel creation, and Keywi layout load"
        exit 0
    fi
    sleep 1
done
cat "$temp/kwin.log"
echo "FAIL: did not observe the complete KWin/Keywi handshake" >&2
exit 1
