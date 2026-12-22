#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
set -eu
# KDE's v6.6 host normally overrides the Qt layout path. This setting prevents that.
base=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
export PLASMA_KEYBOARD_USE_QT_LAYOUTS=1
export QT_VIRTUALKEYBOARD_LAYOUT_PATH="$base/layouts"
test -f "$QT_VIRTUALKEYBOARD_LAYOUT_PATH/en_US/main.qml"
exec plasma-keyboard "$@"
