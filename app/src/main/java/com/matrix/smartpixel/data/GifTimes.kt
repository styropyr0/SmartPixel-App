package com.matrix.smartpixel.data

private const val DEFAULT_CENTISECONDS = 10

fun gifTimes(data: ByteArray): List<Int>? {
    fun u8(i: Int) = data[i].toInt() and 255
    try {
        if (String(data, 0, 3, Charsets.ISO_8859_1) != "GIF") return null
        fun table(flags: Int) = if (flags and 0x80 != 0) 3 shl ((flags and 7) + 1) else 0
        var i = 13 + table(u8(10))
        val times = ArrayList<Int>()
        var time = 0
        while (i < data.size) {
            when (u8(i)) {
                0x21 -> {
                    if (u8(i + 1) == 0xF9) {
                        time = u8(i + 4) or (u8(i + 5) shl 8)
                        if (time <= 1) {
                            time = DEFAULT_CENTISECONDS
                            data[i + 4] = time.toByte()
                            data[i + 5] = 0
                        }
                    }
                    i += 2
                }
                0x2C -> {
                    if (time > 0) times += time * 10
                    time = 0
                    i += 10 + table(u8(i + 9)) + 1
                }
                else -> break
            }
            while (u8(i) != 0) i += u8(i) + 1
            i++
        }
        return times.takeIf { it.isNotEmpty() }
    } catch (e: IndexOutOfBoundsException) {
        return null
    }
}
