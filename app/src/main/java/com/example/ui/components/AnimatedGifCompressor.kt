package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Pure-Kotlin animated GIF89a compressor & encoder.
 *
 * Keeps device/keyboard GIFs under Firestore's ~185 KB raw budget while preserving smooth looping
 * animation, eliminating "GIF is too large" failures when sending GIFs from phone storage or IMEs.
 */
object AnimatedGifCompressor {

    private val bayer2x2 = intArrayOf(
        0, 2,
        3, 1
    )

    private data class CompressionTier(
        val maxDimension: Int,
        val maxFrames: Int,
        val use64Colors: Boolean
    )

    private val compressionTiers = listOf(
        CompressionTier(maxDimension = 220, maxFrames = 14, use64Colors = true),
        CompressionTier(maxDimension = 176, maxFrames = 11, use64Colors = true),
        CompressionTier(maxDimension = 140, maxFrames = 9, use64Colors = true),
        CompressionTier(maxDimension = 112, maxFrames = 7, use64Colors = true)
    )

    /**
     * Returns [rawBytes] unchanged if it is already an animated GIF <= [maxOutputBytes].
     * Otherwise decodes animation frames with Android's [Movie] and re-encodes into a compact
     * looping GIF89a <= [maxOutputBytes]. Returns null if the source cannot be decoded as a GIF.
     */
    @Suppress("DEPRECATION")
    fun compressGifBytesToAnimatedTarget(
        rawBytes: ByteArray,
        maxOutputBytes: Int = 185_000
    ): ByteArray? {
        if (rawBytes.isEmpty()) return null
        if (rawBytes.size <= maxOutputBytes && KeyboardMediaResolver.isGifBytes(rawBytes)) {
            return rawBytes
        }
        val movie = try {
            Movie.decodeByteArray(rawBytes, 0, rawBytes.size)
        } catch (_: Throwable) {
            null
        } ?: return null

        val srcWidth = movie.width()
        val srcHeight = movie.height()
        if (srcWidth <= 0 || srcHeight <= 0) return null

        val rawDurationMs = movie.duration()
        val durationMs = if (rawDurationMs in 100..60_000) rawDurationMs else 1600

        for (tier in compressionTiers) {
            val scale = minOf(1f, tier.maxDimension.toFloat() / maxOf(srcWidth, srcHeight).coerceAtLeast(1))
            val outW = (srcWidth * scale).roundToInt().coerceIn(32, tier.maxDimension)
            val outH = (srcHeight * scale).roundToInt().coerceIn(32, tier.maxDimension)

            val desiredFrameCount = (durationMs / 110).coerceIn(4, tier.maxFrames)
            val frameStepMs = (durationMs.toFloat() / desiredFrameCount).coerceAtLeast(60f)
            val delayCs = (frameStepMs / 10f).roundToInt().coerceIn(6, 40)

            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val frames = ArrayList<IntArray>(desiredFrameCount)
            try {
                for (i in 0 until desiredFrameCount) {
                    val sampleTimeMs = ((i * frameStepMs).roundToInt()).coerceIn(0, (durationMs - 1).coerceAtLeast(0))
                    movie.setTime(sampleTimeMs)
                    canvas.drawColor(Color.BLACK)
                    canvas.save()
                    canvas.scale(outW.toFloat() / srcWidth.toFloat(), outH.toFloat() / srcHeight.toFloat())
                    movie.draw(canvas, 0f, 0f)
                    canvas.restore()

                    val pixels = IntArray(outW * outH)
                    bitmap.getPixels(pixels, 0, outW, 0, 0, outW, outH)
                    frames.add(pixels)
                }
            } finally {
                bitmap.recycle()
            }

            if (frames.isEmpty()) continue
            val encoded = encodeAnimatedGif(
                width = outW,
                height = outH,
                framesArgb = frames,
                delayCs = delayCs,
                use64Colors = tier.use64Colors
            )
            if (encoded.size <= maxOutputBytes) {
                return encoded
            }
        }
        return null
    }

    /**
     * Pure-JVM spec-compliant GIF89a animated encoder with ordered 2x2 Bayer dithering
     * and standard variable-length LZW compression.
     */
    fun encodeAnimatedGif(
        width: Int,
        height: Int,
        framesArgb: List<IntArray>,
        delayCs: Int = 10,
        use64Colors: Boolean = true
    ): ByteArray {
        require(width > 0 && height > 0) { "GIF dimensions must be positive" }
        require(framesArgb.isNotEmpty()) { "At least one frame is required" }

        val out = ByteArrayOutputStream(maxOf(4096, width * height))
        val colorBits = if (use64Colors) 6 else 7
        val paletteSize = 1 shl colorBits // 64 or 128

        // 1. Header: GIF89a
        out.write('G'.code)
        out.write('I'.code)
        out.write('F'.code)
        out.write('8'.code)
        out.write('9'.code)
        out.write('a'.code)

        // 2. Logical Screen Descriptor
        writeLe16(out, width)
        writeLe16(out, height)
        // GCT flag (0x80) | 8-bit color resolution (0x70) | GCT size (colorBits - 1)
        out.write(0x80 or 0x70 or (colorBits - 1))
        out.write(0) // background color index
        out.write(0) // pixel aspect ratio

        // 3. Global Color Table (uniform 4x4x4 for 64 colors, or 4x8x4 for 128 colors)
        if (use64Colors) {
            for (r in 0..3) {
                val rv = r * 85
                for (g in 0..3) {
                    val gv = g * 85
                    for (b in 0..3) {
                        out.write(rv)
                        out.write(gv)
                        out.write(b * 85)
                    }
                }
            }
        } else {
            for (r in 0..3) {
                val rv = r * 85
                for (g in 0..7) {
                    val gv = (g * 255) / 7
                    for (b in 0..3) {
                        out.write(rv)
                        out.write(gv)
                        out.write(b * 85)
                    }
                }
            }
        }

        // 4. NETSCAPE2.0 infinite loop application extension
        if (framesArgb.size > 1) {
            out.write(0x21)
            out.write(0xFF)
            out.write(0x0B)
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(0x03)
            out.write(0x01)
            writeLe16(out, 0) // 0 = loop forever
            out.write(0x00)
        }

        val clampedDelayCs = delayCs.coerceIn(2, 500)
        val indexed = ByteArray(width * height)

        // 5. Encode each frame
        for (argb in framesArgb) {
            require(argb.size >= width * height) { "Frame pixel buffer smaller than width*height" }
            quantizeFrame(argb, width, height, use64Colors, indexed)

            // Graphic Control Extension
            out.write(0x21)
            out.write(0xF9)
            out.write(0x04)
            out.write(0x04) // disposal = 1 (do not dispose), no transparency
            writeLe16(out, clampedDelayCs)
            out.write(0x00) // transparent index (unused)
            out.write(0x00) // block terminator

            // Image Descriptor
            out.write(0x2C)
            writeLe16(out, 0) // left
            writeLe16(out, 0) // top
            writeLe16(out, width)
            writeLe16(out, height)
            out.write(0x00) // no LCT, not interlaced

            // LZW Image Data
            writeLzwData(out, indexed, minCodeSize = colorBits.coerceAtLeast(2), maxPalette = paletteSize)
        }

        // 6. GIF Trailer
        out.write(0x3B)
        return out.toByteArray()
    }

    private fun quantizeFrame(
        argb: IntArray,
        width: Int,
        height: Int,
        use64Colors: Boolean,
        dest: ByteArray
    ) {
        var idx = 0
        for (y in 0 until height) {
            val rowOffset = (y and 1) shl 1
            for (x in 0 until width) {
                val pixel = argb[idx]
                val dither = bayer2x2[rowOffset or (x and 1)] - 1 // -1..2
                val r = (((pixel ushr 16) and 0xFF) + dither * 14).coerceIn(0, 255)
                val g = (((pixel ushr 8) and 0xFF) + dither * (if (use64Colors) 14 else 7)).coerceIn(0, 255)
                val b = ((pixel and 0xFF) + dither * 14).coerceIn(0, 255)

                val colorIndex = if (use64Colors) {
                    val ri = (r * 3 + 127) / 255
                    val gi = (g * 3 + 127) / 255
                    val bi = (b * 3 + 127) / 255
                    (ri shl 4) or (gi shl 2) or bi
                } else {
                    val ri = (r * 3 + 127) / 255
                    val gi = (g * 7 + 127) / 255
                    val bi = (b * 3 + 127) / 255
                    (ri shl 5) or (gi shl 2) or bi
                }
                dest[idx] = colorIndex.toByte()
                idx++
            }
        }
    }

    private fun writeLzwData(
        out: ByteArrayOutputStream,
        pixels: ByteArray,
        minCodeSize: Int,
        maxPalette: Int
    ) {
        out.write(minCodeSize)

        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1
        var nextCode = eoiCode + 1
        var codeSize = minCodeSize + 1

        val hashSize = 5003
        val hashKeys = IntArray(hashSize) { -1 }
        val hashVals = IntArray(hashSize)

        val subBlock = ByteArray(255)
        var subBlockLen = 0
        var bitBuf = 0
        var bitCount = 0

        fun flushSubBlock() {
            if (subBlockLen > 0) {
                out.write(subBlockLen)
                out.write(subBlock, 0, subBlockLen)
                subBlockLen = 0
            }
        }

        fun emitCode(code: Int, bits: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += bits
            while (bitCount >= 8) {
                subBlock[subBlockLen++] = (bitBuf and 0xFF).toByte()
                if (subBlockLen == 255) {
                    flushSubBlock()
                }
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        fun clearTable() {
            hashKeys.fill(-1)
            nextCode = eoiCode + 1
            codeSize = minCodeSize + 1
        }

        emitCode(clearCode, codeSize)

        if (pixels.isNotEmpty()) {
            var prefix = (pixels[0].toInt() and 0xFF) % maxPalette
            for (i in 1 until pixels.size) {
                val k = (pixels[i].toInt() and 0xFF) % maxPalette
                val key = (prefix shl 8) or k
                var slot = (key * 2654435761L).toInt().ushr(1) % hashSize
                var found = -1
                while (true) {
                    val existingKey = hashKeys[slot]
                    if (existingKey == -1) break
                    if (existingKey == key) {
                        found = hashVals[slot]
                        break
                    }
                    slot++
                    if (slot == hashSize) slot = 0
                }

                if (found != -1) {
                    prefix = found
                } else {
                    emitCode(prefix, codeSize)
                    if (nextCode < 4096) {
                        hashKeys[slot] = key
                        hashVals[slot] = nextCode
                        nextCode++
                        if (nextCode > (1 shl codeSize) && codeSize < 12) {
                            codeSize++
                        }
                    } else {
                        emitCode(clearCode, codeSize)
                        clearTable()
                    }
                    prefix = k
                }
            }
            emitCode(prefix, codeSize)
        }

        emitCode(eoiCode, codeSize)
        if (bitCount > 0) {
            subBlock[subBlockLen++] = (bitBuf and 0xFF).toByte()
        }
        flushSubBlock()
        out.write(0x00) // sub-block terminator
    }

    private fun writeLe16(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
