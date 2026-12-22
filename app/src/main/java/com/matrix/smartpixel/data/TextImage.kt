package com.matrix.smartpixel.data

class TextImage(val width: Int, val height: Int, val scale: Int, val bits: ByteArray) {
    private val stride = (height + 7) / 8

    operator fun get(x: Int, y: Int) =
        x in 0 until width && y in 0 until height && bits[x * stride + (y shr 3)].toInt() shr (y and 7) and 1 != 0

    fun picture(w: Int, h: Int, color: Int, background: Int): IntArray {
        val left = ((w - width * scale) / 2).coerceAtLeast(0)
        val top = Math.floorDiv(h - height * scale, 2)
        return IntArray(w * h) {
            val on = this[Math.floorDiv(it % w - left, scale), Math.floorDiv(it / w - top, scale)]
            if (on) color else background
        }
    }

    companion object {
        fun of(width: Int, height: Int, scale: Int = 1, lit: (x: Int, y: Int) -> Boolean): TextImage {
            val stride = (height + 7) / 8
            val bits = ByteArray(width * stride)
            for (x in 0 until width) for (y in 0 until height) if (lit(x, y)) {
                val at = x * stride + (y shr 3)
                bits[at] = (bits[at].toInt() or (1 shl (y and 7))).toByte()
            }
            return TextImage(width, height, scale, bits)
        }

        fun classic(text: String, size: Int): TextImage = of((text.length * 6 - 1).coerceAtLeast(1), 7, size) { x, y ->
            val c = text.getOrNull(x / 6)
            if (c == null || x % 6 == 5) false else {
                val at = ((if (c in ' '..'~') c else '?') - ' ') * 5 + x % 6
                CLASSIC.substring(at * 2, at * 2 + 2).toInt(16) shr y and 1 != 0
            }
        }
    }
}

private const val CLASSIC = "000000000000005F00000007000700147F147F14242A7F2A12231308646236495620500005030000001C2241000041221C00" +
    "14083E081408083E080800503000000808080808006060000020100804023E5149453E00427F400042615149462141454B31" +
    "1814127F1027454545393C4A49493001710905033649494936064949291E0036360000005636000008142241001414141414" +
    "00412214080201510906324979413E7E1111117E7F494949363E414141227F4141221C7F494949417F090909013E4149497A" +
    "7F0808087F00417F41002040413F017F081422417F404040407F020C027F7F0408107F3E4141413E7F090909063E4151215E" +
    "7F09192946464949493101017F01013F4040403F1F2040201F3F4038403F631408146307087008076151494543007F414100" +
    "02040810200041417F0004020102044040404040000102040020545454787F484444383844444420384444487F3854545418" +
    "087E0901020C5252523E7F0804047800447D40002040443D007F1028440000417F40007C041804787C080404783844444438" +
    "7C14141408081414187C7C080404084854545420043F4440203C4040207C1C2040201C3C4030403C44281028440C5050503C" +
    "4464544C44000836410000007F000000413608001008081008"
