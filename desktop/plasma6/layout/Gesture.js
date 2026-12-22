// SPDX-License-Identifier: GPL-3.0-or-later
// Port of swipeDirection in Android utils/Utils.kt.
function direction(dx, dy, threshold, mode) {
    if (Math.sqrt(dx * dx + dy * dy) <= threshold) return "center";
    var a = Math.atan2(dx, dy) * 180 / Math.PI;
    if (a < 0) a += 360;
    if (mode === "TWO_WAY_HORIZONTAL") return a <= 180 ? "right" : "left";
    if (mode === "TWO_WAY_VERTICAL") return a >= 90 && a <= 270 ? "top" : "bottom";
    if (mode === "FOUR_WAY_DIAGONAL") {
        if (a <= 90) return "bottomRight";
        if (a <= 180) return "topRight";
        if (a <= 270) return "topLeft";
        return "bottomLeft";
    }
    if (mode === "FOUR_WAY_CROSS") {
        if (a >= 45 && a <= 135) return "right";
        if (a >= 135 && a <= 225) return "top";
        if (a >= 225 && a <= 315) return "left";
        return "bottom";
    }
    if (a >= 22.5 && a <= 67.5) return "bottomRight";
    if (a >= 67.5 && a <= 112.5) return "right";
    if (a >= 112.5 && a <= 157.5) return "topRight";
    if (a >= 157.5 && a <= 202.5) return "top";
    if (a >= 202.5 && a <= 247.5) return "topLeft";
    if (a >= 247.5 && a <= 292.5) return "left";
    if (a >= 292.5 && a <= 337.5) return "bottomLeft";
    return "bottom";
}
function binding(cell, dx, dy, threshold) {
    var slot = direction(dx, dy, threshold, cell.mode);
    return cell.bindings[slot] || cell.bindings.center;
}
