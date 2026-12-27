package dev.ottamote.protocol

/** Pairs every accepted press with exactly one release, including gesture cancellation. */
internal class KeyHoldTracker(private val send: (keyCode: Int, direction: Int) -> Boolean) {
    private val heldKeys = linkedSetOf<Int>()

    @Synchronized
    fun down(keyCode: Int) {
        if (heldKeys.add(keyCode) && !send(keyCode, AndroidTvProtocol.START_LONG)) {
            heldKeys.remove(keyCode)
        }
    }

    @Synchronized
    fun up(keyCode: Int) {
        if (heldKeys.remove(keyCode)) send(keyCode, AndroidTvProtocol.END_LONG)
    }

    @Synchronized
    fun releaseAll() {
        heldKeys.toList().forEach { keyCode ->
            heldKeys.remove(keyCode)
            send(keyCode, AndroidTvProtocol.END_LONG)
        }
    }
}
