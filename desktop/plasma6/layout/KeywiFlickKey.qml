// SPDX-License-Identifier: GPL-3.0-or-later
import QtQuick
import QtQuick.VirtualKeyboard
import QtQuick.VirtualKeyboard.Components
import "Gesture.js" as Gesture

// Qt 6's keyboardInputArea calls press/update on FlickKey-type keys.
// We supply eight-way (and restricted) classification through that same API.
Key {
    id: root
    required property var cell
    property var selected: cell.bindings.center
    property point origin: Qt.point(0, 0)
    readonly property real threshold: Math.max(8, Math.min(width, height) * 0.24)
    keyType: QtVirtualKeyboard.KeyType.FlickKey
    text: selected.kind === "text" ? selected.text : ""
    key: text.length ? text.toUpperCase().charCodeAt(0) : Qt.Key_unknown
    displayText: selected.text
    showPreview: false
    readonly property string flickLeft: hint("left")
    readonly property string flickTop: hint("top")
    readonly property string flickRight: hint("right")
    readonly property string flickBottom: hint("bottom")

    function hint(slot) {
        let action = cell.bindings[slot];
        if (!action) return "";
        return uppercased && action.kind === "text" ? action.text.toUpperCase() : action.text;
    }
    function press(x, y) {
        origin = Qt.point(x, y);
        selected = cell.bindings.center;
    }
    function update(x, y) {
        selected = Gesture.binding(cell, x - origin.x, y - origin.y, threshold);
    }
    onActiveChanged: if (!active) selected = cell.bindings.center
    onClicked: {
        // Qt's shift handler is also used by its stock ShiftKey.
        // Explicit actions are idempotent, unlike toggleShift's double-tap caps lock.
        let shift = InputContext.priv.shiftHandler;
        if (!shift.toggleShiftEnabled) return;
        if (selected.kind === "shiftOn") {
            shift.clearToggleShiftTimer();
            shift.shiftActive = true;
        } else if (selected.kind === "shiftOff") {
            shift.clearToggleShiftTimer();
            shift.capsLockActive = false;
            shift.shiftActive = false;
        }
    }

    keyPanelDelegate: Component {
        Rectangle {
            property var control
            property url soundEffect: ""
            anchors.fill: parent
            anchors.margins: 2
            radius: Math.min(width, height) * 0.12
            color: control && control.pressed ? "#4b754d" : "#263b35"
            border.color: "#8bbd76"
            border.width: 1
            Repeater {
                model: ["topLeft", "top", "topRight", "left", "center",
                        "right", "bottomLeft", "bottom", "bottomRight"]
                delegate: Text {
                    required property int index
                    required property string modelData
                    x: (index % 3) * parent.width / 3
                    y: Math.floor(index / 3) * parent.height / 3
                    width: parent.width / 3
                    height: parent.height / 3
                    text: root.hint(modelData)
                    color: modelData === "center" ? "#f6ffe9" : "#b9dac4"
                    font.pixelSize: Math.max(8, Math.min(width, height) * (modelData === "center" ? 0.83 : 0.56))
                    font.bold: modelData === "center"
                    horizontalAlignment: Text.AlignHCenter
                    verticalAlignment: Text.AlignVCenter
                }
            }
        }
    }
}
