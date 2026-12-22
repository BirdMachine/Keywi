// SPDX-License-Identifier: GPL-3.0-or-later
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const test = require("node:test");
const ctx = vm.createContext({});
for (const f of ["Board.js", "Gesture.js"])
    vm.runInContext(fs.readFileSync(path.join(__dirname, "../layout", f), "utf8"), ctx);
const { cells, direction, binding } = ctx;
test("all 26 letters reachable from Android's nine cells", () => {
    const letters = new Set(cells.flatMap(c => Object.values(c.bindings))
        .filter(b => b.kind === "text" && /^[a-z]$/.test(b.text)).map(b => b.text));
    assert.equal([...letters].sort().join(""), "abcdefghijklmnopqrstuvwxyz");
});
test("eight directions and center dead zone", () => {
    for (const [x, y, slot] of [[0,-30,"top"],[30,-30,"topRight"],[30,0,"right"],
        [30,30,"bottomRight"],[0,30,"bottom"],[-30,30,"bottomLeft"],[-30,0,"left"],
        [-30,-30,"topLeft"],[3,4,"center"],[6,8,"center"]])
        assert.equal(direction(x,y,10,"EIGHT_WAY"), slot);
});
test("restricted modes reproduce Android's axis/quadrant behavior", () => {
    assert.equal(binding(cells[0], 30, 20, 10).text, "v");
    assert.equal(binding(cells[1], 30, 20, 10).text, "l");
    assert.equal(binding(cells[2], -20, 30, 10).text, "x");
    assert.equal(binding(cells[3], 20, -30, 10).text, "k");
    assert.equal(binding(cells[5], 0, -30, 10).kind, "shiftOn");
    assert.equal(binding(cells[5], 0, 30, 10).kind, "shiftOff");
    assert.equal(binding(cells[5], -30, 0, 10).text, "m");
});
test("unbound gestures fall back to center, matching Android", () => {
    assert.equal(binding(cells[0], -30, -30, 10).text, "a");
    assert.equal(binding(cells[7], -30, 0, 10).text, "e");
});
test("O's eight flick alternatives, E's punctuation", () => {
    for (const [x,y,v] of [[-30,-30,"q"],[0,-30,"u"],[30,-30,"p"],[30,0,"b"],
        [30,30,"j"],[0,30,"d"],[-30,30,"g"],[-30,0,"c"]])
        assert.equal(binding(cells[4],x,y,10).text,v);
    assert.equal(binding(cells[7],30,-30,10).text,"'");
    assert.equal(binding(cells[7],0,30,10).text,".");
});
test("Qt renderer data matches the platform-neutral v1 fixture", () => {
    const portable = JSON.parse(fs.readFileSync(path.join(__dirname, "../../../core/boards/en-messagease-main.json")));
    assert.equal(portable.schemaVersion, 1);
    assert.equal(portable.columns, 3);
    assert.equal(portable.cells.length, 9);
    assert.deepEqual(JSON.parse(JSON.stringify(cells)), portable.cells);
    const allowed = {
        EIGHT_WAY: ["center","topLeft","top","topRight","left","right","bottomLeft","bottom","bottomRight"],
        FOUR_WAY_CROSS: ["center","left","top","right","bottom"],
        FOUR_WAY_DIAGONAL: ["center","topLeft","topRight","bottomLeft","bottomRight"],
        TWO_WAY_HORIZONTAL: ["center","left","right"],
        TWO_WAY_VERTICAL: ["center","top","bottom"]
    };
    for (const cell of portable.cells) {
        assert.ok(cell.bindings.center);
        assert.ok(Object.keys(cell.bindings).every(slot => allowed[cell.mode].includes(slot)));
        assert.ok(Object.values(cell.bindings).every(b => ["text","shiftOn","shiftOff"].includes(b.kind) && b.text.length));
    }
});
