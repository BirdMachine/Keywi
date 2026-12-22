// SPDX-License-Identifier: GPL-3.0-or-later
import QtQuick
import QtTest
import QtQuick.VirtualKeyboard
import QtQuick.VirtualKeyboard.Settings

Item {
    width: 760
    height: 680
    TextInput {
        id: editor
        width: parent.width
        height: 100
        inputMethodHints: Qt.ImhNoAutoUppercase | Qt.ImhNoPredictiveText
        focus: true
        font.pixelSize: 24
    }
    InputPanel {
        id: panel
        width: parent.width
        anchors.bottom: parent.bottom
    }
    TestCase {
        name: "KeywiQtInputPanel"
        when: windowShown
        function initTestCase() {
            VirtualKeyboardSettings.locale = "en_US";
            editor.forceActiveFocus();
            Qt.inputMethod.show();
            tryVerify(function() { return panel.active && findChild(panel, "keywi-o"); }, 8000);
        }
        function init() {
            editor.text = "";
            editor.forceActiveFocus();
        }
        function key(name) {
            let result = findChild(panel, "keywi-" + name);
            verify(result !== null, "Key not loaded: " + name);
            return result;
        }
        function tap(name) {
            let k = key(name);
            mouseClick(k, k.width / 2, k.height / 2, Qt.LeftButton);
        }
        function flick(name, dx, dy) {
            let k = key(name);
            let distance = Math.min(k.width,k.height) * 0.38;
            mouseDrag(k, k.width / 2, k.height / 2, dx * distance, dy * distance, Qt.LeftButton);
        }
        function test_tap_space_delete() {
            tap("a"); tap("n"); tap("space"); tap("i");
            tryCompare(editor, "text", "an i");
            tap("backspace");
            tryCompare(editor, "text", "an ");
            verify(editor.activeFocus);
        }
        function test_eightDirections() {
            flick("o", -1, -1); flick("o", 0, -1); flick("o", 1, -1);
            flick("o", 1, 0); flick("o", 1, 1); flick("o", 0, 1);
            flick("o", -1, 1); flick("o", -1, 0);
            tryCompare(editor, "text", "qupbjdgc");
            verify(editor.activeFocus);
        }
        function test_shiftGestures() {
            flick("r", 0, -1);
            tap("a");
            tryCompare(editor, "text", "A");
            flick("r", 0, -1);
            flick("r", 0, 1);
            tap("n");
            tryCompare(editor, "text", "An");
        }
        function test_restrictedDirections() {
            flick("a", 1, 1); flick("i", -1, 1); flick("h", 1, 0);
            tryCompare(editor, "text", "vxk");
        }
    }
}
