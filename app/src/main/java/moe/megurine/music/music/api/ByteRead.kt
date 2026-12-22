package moe.megurine.music.music.api

internal object ByteRead {
    fun beInt(b: ByteArray, off: Int, len: Int): Int {
        var v = 0
        for (i in 0 until len) v = (v shl 8) or (b[off + i].toInt() and 0xFF)
        return v
    }

    fun leInt(b: ByteArray, off: Int): Int {
        if (off + 4 > b.size) return 0
        return (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
    }

    fun synchsafe(b: ByteArray, off: Int): Int {
        var v = 0
        for (i in 0 until 4) v = (v shl 7) or (b[off + i].toInt() and 0x7F)
        return v
    }

    fun indexOfZero(b: ByteArray, start: Int, end: Int): Int? {
        var i = start
        while (i < end) {
            if (b[i] == 0.toByte()) return i
            i++
        }
        return null
    }
}
