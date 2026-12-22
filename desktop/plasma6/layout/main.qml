// SPDX-License-Identifier: GPL-3.0-or-later
import QtQuick
import QtQuick.VirtualKeyboard
import QtQuick.VirtualKeyboard.Components
import "Board.js" as Board

KeyboardLayout {
    Component.onCompleted: console.info("Keywi: ME-like layout loaded")
    inputMode: InputEngine.InputMode.Latin
    keyWeight: 100
    KeyboardRow {
        KeywiFlickKey { objectName: "keywi-a"; cell: Board.cells[0] }
        KeywiFlickKey { objectName: "keywi-n"; cell: Board.cells[1] }
        KeywiFlickKey { objectName: "keywi-i"; cell: Board.cells[2] }
        ShiftKey { weight: 70 }
    }
    KeyboardRow {
        KeywiFlickKey { objectName: "keywi-h"; cell: Board.cells[3] }
        KeywiFlickKey { objectName: "keywi-o"; cell: Board.cells[4] }
        KeywiFlickKey { objectName: "keywi-r"; cell: Board.cells[5] }
        SymbolModeKey { weight: 70 }
    }
    KeyboardRow {
        KeywiFlickKey { objectName: "keywi-t"; cell: Board.cells[6] }
        KeywiFlickKey { objectName: "keywi-e"; cell: Board.cells[7] }
        KeywiFlickKey { objectName: "keywi-s"; cell: Board.cells[8] }
        BackspaceKey { objectName: "keywi-backspace"; weight: 70 }
    }
    KeyboardRow {
        ChangeLanguageKey { weight: 70 }
        SpaceKey { objectName: "keywi-space"; weight: 200 }
        HideKeyboardKey { weight: 70 }
        EnterKey { objectName: "keywi-enter"; weight: 100 }
    }
}
