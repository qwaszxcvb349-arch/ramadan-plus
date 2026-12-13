package com.ramadanplus.ui.invite

/**
 * A QR code made from a string, with no library behind it.
 *
 * §37 Q3 draws «الرمز بتاعي»: the person's own code, for another phone's camera to read. Drawing it
 * needs an encoder, and the app has no QR dependency - `app/build.gradle.kts` carries none, and a
 * scanner library is a large thing to add for one screen. So the encoder is here: byte mode, error
 * correction level M (about 15% recoverable, the level the reference's own codes use), versions 1 to
 * 10, which is 213 bytes at the largest - far more than a code or a short link needs.
 *
 * It is a plain Kotlin object with no Android or Compose type in it, so the same code that draws the
 * screen is the code a JVM test can check against a known matrix.
 *
 * The tables below are the standard ones from ISO/IEC 18004 (versions 1-10, level M), and the
 * algorithm is the reference one: mode and length header, the data, Reed-Solomon blocks, the
 * interleaved codewords, the eight masks scored by the four penalty rules, and the best one kept.
 */
class QrCode private constructor(
    /** 1 to 10. */
    val version: Int,
    /** Which of the eight masks was chosen. */
    val mask: Int,
    /** `dark[row][column]`, true where a module is black. Quiet zone is not included. */
    private val dark: Array<BooleanArray>,
) {
    /** Modules per side: 21 for version 1, four more for every version after it. */
    val size: Int = dark.size

    fun isDark(row: Int, column: Int): Boolean = dark[row][column]

    companion object {

        /** The largest version this encoder draws. */
        const val MAX_VERSION = 10

        /** Bytes of payload at level M, per version, header included. Used to pick the version. */
        private val DATA_CODEWORDS = intArrayOf(0, 16, 28, 44, 64, 86, 108, 124, 154, 182, 216)

        /** Error-correction codewords per block, per version, level M. */
        private val ECC_PER_BLOCK = intArrayOf(0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26)

        /** First block group: how many blocks, and how many data codewords in each. */
        private val GROUP1_BLOCKS = intArrayOf(0, 1, 1, 1, 2, 2, 4, 4, 2, 3, 4)
        private val GROUP1_DATA = intArrayOf(0, 16, 28, 44, 32, 43, 27, 31, 38, 36, 43)

        /** Second block group, for the versions that split unevenly; zero blocks otherwise. */
        private val GROUP2_BLOCKS = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 2, 2, 1)
        private val GROUP2_DATA = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 39, 37, 44)

        /** Where the alignment patterns sit, per version; version 1 has none. */
        private val ALIGN = arrayOf(
            intArrayOf(),
            intArrayOf(),
            intArrayOf(6, 18),
            intArrayOf(6, 22),
            intArrayOf(6, 26),
            intArrayOf(6, 30),
            intArrayOf(6, 34),
            intArrayOf(6, 22, 38),
            intArrayOf(6, 24, 42),
            intArrayOf(6, 26, 46),
            intArrayOf(6, 28, 50),
        )

        /**
         * The code for [text], or null when the text is longer than version 10 at level M holds.
         *
         * Null rather than a truncated code: a QR that carries half a link is worse than a screen
         * that says it could not draw one.
         */
        fun encode(text: String): QrCode? {
            val bytes = text.toByteArray(Charsets.UTF_8)
            val version = (1..MAX_VERSION).firstOrNull { fits(it, bytes.size) } ?: return null
            val data = dataCodewords(version, bytes)
            val all = withEcc(version, data)
            val size = 17 + version * 4
            val modules = Array(size) { BooleanArray(size) }
            val isFunction = Array(size) { BooleanArray(size) }
            drawFunctionPatterns(version, modules, isFunction)
            drawCodewords(all, modules, isFunction)

            var bestMask = 0
            var bestPenalty = Int.MAX_VALUE
            for (mask in 0 until 8) {
                applyMask(mask, modules, isFunction)
                drawFormatBits(mask, modules, isFunction)
                val penalty = penalty(modules)
                if (penalty < bestPenalty) {
                    bestPenalty = penalty
                    bestMask = mask
                }
                // The mask is its own inverse, so the same call puts the modules back as they were.
                applyMask(mask, modules, isFunction)
            }
            applyMask(bestMask, modules, isFunction)
            drawFormatBits(bestMask, modules, isFunction)
            return QrCode(version = version, mask = bestMask, dark = modules)
        }

        /** Whether [length] bytes fit in [version] at level M, counting the header bits. */
        fun fits(version: Int, length: Int): Boolean {
            val headerBits = 4 + if (version <= 9) 8 else 16
            return headerBits + length * 8 <= DATA_CODEWORDS[version] * 8
        }

        /** The version this text would take, or null when it does not fit. */
        fun versionFor(text: String): Int? {
            val length = text.toByteArray(Charsets.UTF_8).size
            return (1..MAX_VERSION).firstOrNull { fits(it, length) }
        }

        // ---- the data -----------------------------------------------------------------------

        private class BitBuffer {
            private val bits = ArrayList<Boolean>(256)

            fun append(value: Int, length: Int) {
                for (i in length - 1 downTo 0) bits.add(((value ushr i) and 1) != 0)
            }

            val size: Int get() = bits.size

            fun toCodewords(): IntArray {
                val out = IntArray((bits.size + 7) / 8)
                for (index in bits.indices) {
                    if (bits[index]) out[index ushr 3] = out[index ushr 3] or (1 shl (7 - (index and 7)))
                }
                return out
            }
        }

        private fun dataCodewords(version: Int, bytes: ByteArray): IntArray {
            val capacityBits = DATA_CODEWORDS[version] * 8
            val buffer = BitBuffer()
            buffer.append(0b0100, 4) // byte mode
            buffer.append(bytes.size, if (version <= 9) 8 else 16)
            for (byte in bytes) buffer.append(byte.toInt() and 0xFF, 8)
            // The terminator, then zeros to the next codeword edge, then the two pad codewords.
            buffer.append(0, minOf(4, capacityBits - buffer.size))
            buffer.append(0, (8 - buffer.size % 8) % 8)
            var pad = 0xEC
            while (buffer.size < capacityBits) {
                buffer.append(pad, 8)
                pad = if (pad == 0xEC) 0x11 else 0xEC
            }
            return buffer.toCodewords()
        }

        // ---- Reed-Solomon --------------------------------------------------------------------

        private val EXP = IntArray(512)
        private val LOG = IntArray(256)

        init {
            var x = 1
            for (i in 0 until 255) {
                EXP[i] = x
                LOG[x] = i
                x = x shl 1
                if (x and 0x100 != 0) x = x xor 0x11D
            }
            for (i in 255 until 512) EXP[i] = EXP[i - 255]
        }

        private fun multiply(a: Int, b: Int): Int =
            if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

        private fun divisor(degree: Int): IntArray {
            val result = IntArray(degree)
            result[degree - 1] = 1
            var root = 1
            for (i in 0 until degree) {
                for (j in 0 until degree) {
                    result[j] = multiply(result[j], root)
                    if (j + 1 < degree) result[j] = result[j] xor result[j + 1]
                }
                root = multiply(root, 0x02)
            }
            return result
        }

        private fun remainder(data: IntArray, divisor: IntArray): IntArray {
            val result = IntArray(divisor.size)
            for (byte in data) {
                val factor = (byte xor result[0]) and 0xFF
                System.arraycopy(result, 1, result, 0, result.size - 1)
                result[result.size - 1] = 0
                for (i in result.indices) result[i] = result[i] xor multiply(divisor[i], factor)
            }
            return result
        }

        /** The data codewords, split into blocks, with each block's own error-correction tail. */
        private fun withEcc(version: Int, data: IntArray): IntArray {
            val eccLength = ECC_PER_BLOCK[version]
            val blocks = ArrayList<IntArray>()
            var offset = 0
            repeat(GROUP1_BLOCKS[version]) {
                blocks.add(data.copyOfRange(offset, offset + GROUP1_DATA[version]))
                offset += GROUP1_DATA[version]
            }
            repeat(GROUP2_BLOCKS[version]) {
                blocks.add(data.copyOfRange(offset, offset + GROUP2_DATA[version]))
                offset += GROUP2_DATA[version]
            }
            val generator = divisor(eccLength)
            val ecc = blocks.map { remainder(it, generator) }
            val out = IntArray(data.size + blocks.size * eccLength)
            var at = 0
            val longest = blocks.maxOf { it.size }
            for (i in 0 until longest) {
                for (block in blocks) if (i < block.size) out[at++] = block[i]
            }
            for (i in 0 until eccLength) {
                for (block in ecc) out[at++] = block[i]
            }
            return out
        }

        // ---- the drawing ---------------------------------------------------------------------

        private fun setFunction(
            modules: Array<BooleanArray>,
            isFunction: Array<BooleanArray>,
            column: Int,
            row: Int,
            dark: Boolean,
        ) {
            modules[row][column] = dark
            isFunction[row][column] = true
        }

        private fun drawFunctionPatterns(
            version: Int,
            modules: Array<BooleanArray>,
            isFunction: Array<BooleanArray>,
        ) {
            val size = modules.size
            // The timing lines: one module of each colour, alternating, through the middle.
            for (i in 0 until size) {
                setFunction(modules, isFunction, 6, i, i % 2 == 0)
                setFunction(modules, isFunction, i, 6, i % 2 == 0)
            }
            // The three finder squares, each with its separator.
            drawFinder(modules, isFunction, 3, 3)
            drawFinder(modules, isFunction, size - 4, 3)
            drawFinder(modules, isFunction, 3, size - 4)
            // The alignment squares, all of them except the three that would sit on a finder.
            val positions = ALIGN[version]
            val count = positions.size
            for (i in 0 until count) {
                for (j in 0 until count) {
                    if ((i == 0 && j == 0) || (i == 0 && j == count - 1) || (i == count - 1 && j == 0)) {
                        continue
                    }
                    drawAlignment(modules, isFunction, positions[i], positions[j])
                }
            }
            // The format area is reserved before the data goes in, so no codeword lands in it. The
            // real bits are written once a mask is chosen.
            drawFormatBits(0, modules, isFunction)
            if (version >= 7) drawVersion(version, modules, isFunction)
        }

        private fun drawFinder(
            modules: Array<BooleanArray>,
            isFunction: Array<BooleanArray>,
            centerColumn: Int,
            centerRow: Int,
        ) {
            val size = modules.size
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val column = centerColumn + dx
                    val row = centerRow + dy
                    if (column !in 0 until size || row !in 0 until size) continue
                    val ring = maxOf(Math.abs(dx), Math.abs(dy))
                    setFunction(modules, isFunction, column, row, ring != 2 && ring != 4)
                }
            }
        }

        private fun drawAlignment(
            modules: Array<BooleanArray>,
            isFunction: Array<BooleanArray>,
            centerColumn: Int,
            centerRow: Int,
        ) {
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val ring = maxOf(Math.abs(dx), Math.abs(dy))
                    setFunction(modules, isFunction, centerColumn + dx, centerRow + dy, ring != 1)
                }
            }
        }

        /** The 15 format bits: two bits of level, three of mask, ten of BCH, XORed with 0x5412. */
        private fun drawFormatBits(mask: Int, modules: Array<BooleanArray>, isFunction: Array<BooleanArray>) {
            val size = modules.size
            // Level M is 00 in the format field.
            val data = mask
            var rem = data
            for (i in 0 until 10) rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
            val bits = ((data shl 10) or rem) xor 0x5412
            fun bit(index: Int): Boolean = ((bits ushr index) and 1) != 0

            // The copy that wraps the top-left finder.
            for (i in 0..5) setFunction(modules, isFunction, 8, i, bit(i))
            setFunction(modules, isFunction, 8, 7, bit(6))
            setFunction(modules, isFunction, 8, 8, bit(7))
            setFunction(modules, isFunction, 7, 8, bit(8))
            for (i in 9..14) setFunction(modules, isFunction, 14 - i, 8, bit(i))

            // The copy split between the top-right and the bottom-left: bits 0 to 7 along row 8
            // from the far edge, bits 8 to 14 down column 8 from the far edge.
            for (i in 0..7) setFunction(modules, isFunction, size - 1 - i, 8, bit(i))
            for (i in 8..14) setFunction(modules, isFunction, 8, size - 15 + i, bit(i))
            setFunction(modules, isFunction, 8, size - 8, true) // always dark
        }

        /** Versions 7 and up carry their number twice, as 18 BCH bits. */
        private fun drawVersion(version: Int, modules: Array<BooleanArray>, isFunction: Array<BooleanArray>) {
            val size = modules.size
            var rem = version
            for (i in 0 until 12) rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            val bits = (version shl 12) or rem
            for (i in 0 until 18) {
                val dark = ((bits ushr i) and 1) != 0
                val a = size - 11 + i % 3
                val b = i / 3
                setFunction(modules, isFunction, a, b, dark)
                setFunction(modules, isFunction, b, a, dark)
            }
        }

        /** The codewords, two columns at a time, upward then downward, skipping the fixed modules. */
        private fun drawCodewords(
            data: IntArray,
            modules: Array<BooleanArray>,
            isFunction: Array<BooleanArray>,
        ) {
            val size = modules.size
            var i = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5 // the vertical timing line is not a data column
                for (vertical in 0 until size) {
                    for (j in 0..1) {
                        val column = right - j
                        val upward = ((right + 1) and 2) == 0
                        val row = if (upward) size - 1 - vertical else vertical
                        if (!isFunction[row][column] && i < data.size * 8) {
                            modules[row][column] = ((data[i ushr 3] ushr (7 - (i and 7))) and 1) != 0
                            i++
                        }
                    }
                }
                right -= 2
            }
        }

        private fun applyMask(mask: Int, modules: Array<BooleanArray>, isFunction: Array<BooleanArray>) {
            val size = modules.size
            for (row in 0 until size) {
                for (column in 0 until size) {
                    if (isFunction[row][column]) continue
                    val invert = when (mask) {
                        0 -> (row + column) % 2 == 0
                        1 -> row % 2 == 0
                        2 -> column % 3 == 0
                        3 -> (row + column) % 3 == 0
                        4 -> (row / 2 + column / 3) % 2 == 0
                        5 -> (row * column) % 2 + (row * column) % 3 == 0
                        6 -> ((row * column) % 2 + (row * column) % 3) % 2 == 0
                        else -> ((row + column) % 2 + (row * column) % 3) % 2 == 0
                    }
                    if (invert) modules[row][column] = !modules[row][column]
                }
            }
        }

        /**
         * The four penalty rules of the spec, added up. The mask with the smallest total is the one
         * the code uses: it is the one least likely to be mistaken for a finder pattern or to come
         * out half dark.
         */
        private fun penalty(modules: Array<BooleanArray>): Int {
            val size = modules.size
            var result = 0

            // 1: five or more of one colour in a line.
            for (row in 0 until size) {
                var run = 1
                for (column in 1 until size) {
                    if (modules[row][column] == modules[row][column - 1]) {
                        run++
                        if (run == 5) result += 3 else if (run > 5) result += 1
                    } else {
                        run = 1
                    }
                }
            }
            for (column in 0 until size) {
                var run = 1
                for (row in 1 until size) {
                    if (modules[row][column] == modules[row - 1][column]) {
                        run++
                        if (run == 5) result += 3 else if (run > 5) result += 1
                    } else {
                        run = 1
                    }
                }
            }

            // 2: a block of four of one colour.
            for (row in 0 until size - 1) {
                for (column in 0 until size - 1) {
                    val colour = modules[row][column]
                    if (colour == modules[row][column + 1] &&
                        colour == modules[row + 1][column] &&
                        colour == modules[row + 1][column + 1]
                    ) {
                        result += 3
                    }
                }
            }

            // 3: the finder-like 1:1:3:1:1 run, with four light modules on either side of it.
            for (row in 0 until size) {
                for (column in 0..size - 11) {
                    if (looksLikeFinder(modules, row, column, horizontal = true)) result += 40
                }
            }
            for (column in 0 until size) {
                for (row in 0..size - 11) {
                    if (looksLikeFinder(modules, row, column, horizontal = false)) result += 40
                }
            }

            // 4: how far the dark half is from half.
            var dark = 0
            for (row in modules) for (module in row) if (module) dark++
            val total = size * size
            val percent = dark * 100 / total
            result += Math.abs(percent - 50) / 5 * 10
            return result
        }

        /**
         * The third penalty rule, read the way the spec states it: inside an eleven-module window,
         * either `dark light dark dark dark light dark light light light light` or the same
         * sequence reversed - the finder's own 1:1:3:1:1 shape with four light modules beside it.
         *
         * The window is what is checked, not the whole line, so a pattern that runs off the edge of
         * the code is not counted twice.
         */
        private fun looksLikeFinder(
            modules: Array<BooleanArray>,
            row: Int,
            column: Int,
            horizontal: Boolean,
        ): Boolean {
            fun at(index: Int): Boolean =
                if (horizontal) modules[row][column + index] else modules[row + index][column]

            val leading = booleanArrayOf(true, false, true, true, true, false, true, false, false, false, false)
            val trailing = booleanArrayOf(false, false, false, false, true, false, true, true, true, false, true)
            var matchesLeading = true
            var matchesTrailing = true
            for (i in 0 until 11) {
                if (at(i) != leading[i]) matchesLeading = false
                if (at(i) != trailing[i]) matchesTrailing = false
            }
            return matchesLeading || matchesTrailing
        }
    }
}
