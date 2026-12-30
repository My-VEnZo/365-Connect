package dev.cluvex.zedsecure.core

/** Tracks whether the app UI is visible so the tunnel service can lower its polling rate in the background. */
object AppForeground {
    @Volatile
    var visible: Boolean = false
        private set

    @Volatile
    var listener: (() -> Unit)? = null

    fun setVisible(value: Boolean) {
        if (visible == value) return
        visible = value
        runCatching { listener?.invoke() }
    }
}
