package com.vui.vaporwave.service.engine

/** The pointer to one native engine; 0 once it has been released. */
internal class NativeHandle(
    var value: Long,
) {
    val isOpen: Boolean get() = value != 0L

    inline fun ifOpen(block: (Long) -> Unit) {
        if (isOpen) block(value)
    }

    /** Hands the pointer to whoever destroys it, leaving this handle closed. */
    fun take(): Long = value.also { value = 0L }
}
