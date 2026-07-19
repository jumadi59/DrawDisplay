package com.lib.drawdisplay.core

interface BaseKeyboardHelper {
    var listener: KeyboardListener?

    fun open(): Boolean

    fun close()
}

enum class KeyCode(val value: Int, val char: Char? = null) {
    BUTTON_ESC(27),
    BUTTON_BACKSPACE(8),
    BUTTON_ENTER(13),
    BUTTON_0(48),
    BUTTON_1(49),
    BUTTON_2(50),
    BUTTON_3(51),
    BUTTON_4(52),
    BUTTON_5(53),
    BUTTON_6(54),
    BUTTON_7(55),
    BUTTON_8(56),
    BUTTON_9(57),
    BUTTON_ASTERISK(42),
    BUTTON_POUND(35),
    BUTTON_PLUS(43),
    BUTTON_MINUS(45),
    BUTTON_DIVIDE(47),
    BUTTON_PAGEUP(33),
    BUTTON_PAGEDOWN(34),
    BUTTON_PAGELEFT(35),
    BUTTON_PAGERIGHT(35),
    BUTTON_LEFT(37),
    BUTTON_RIGHT(39),
    BUTTON_DOWN(40),
    BUTTON_UP(38),
    BUTTON_FN(224),
    BUTTON_DOT(46),
    BUTTON_HORN(152),
    BUTTON_USER_DEFINED(153),
    BUTTON_DELETE(154),
    BUTTON_SPACE(155),
    BUTTON_MODE_TOGGLE(156),
    CHAR(180)
}

enum class KeyAction(val action: Int) {
    ACTION_DOWN(0),
    ACTION_UP(1)
}
