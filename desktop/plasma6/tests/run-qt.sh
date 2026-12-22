#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
set -eu
here=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT HUP INT TERM
mkdir -p "$temp/layouts/en_US" "$temp/layouts/fallback"
cp "$here"/../layout/* "$temp/layouts/en_US/"
cp "$here"/../layout/* "$temp/layouts/fallback/"
export QT_VIRTUALKEYBOARD_LAYOUT_PATH="$temp/layouts"
export QT_IM_MODULE=qtvirtualkeyboard
export QT_QUICK_BACKEND=software
export LC_ALL=C.UTF-8
export QT_VIRTUALKEYBOARD_DESKTOP_DISABLE=1
runner=${QMLTESTRUNNER:-/usr/lib/qt6/bin/qmltestrunner}
"$runner" -input "$here/qml"
