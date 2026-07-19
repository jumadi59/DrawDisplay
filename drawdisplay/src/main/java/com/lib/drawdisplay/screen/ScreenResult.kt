package com.lib.drawdisplay.screen


sealed class ScreenResult {
    /** tidak ada transisi screen; bila true berarti perlu render ulang */
    data class Stay(val dirty: Boolean = true) : ScreenResult()
    /** ganti ke screen lain */
    data class Switch(val next: Screen, val isReplace: Boolean = false) : ScreenResult()
    /** minta keluar/finish UI loop */
    object Exit : ScreenResult()
}