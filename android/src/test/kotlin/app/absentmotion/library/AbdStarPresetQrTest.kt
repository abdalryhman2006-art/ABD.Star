// Modified for ABD.Star on 2026-12-28: test the bounded metadata-only preset QR codec.
package app.absentmotion.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AbdStarPresetQrTest {
    private val sample = AbdStarPresetMetadata(
        title = "Shake",
        layerKind = "shape",
        effects = mapOf("amount" to "0.5"),
        transform = mapOf("rotation" to "12"),
        keyframes = listOf(AbdStarPresetKeyframe(0f, "0"), AbdStarPresetKeyframe(500f, "1")),
        color = "#ff336699",
        settings = mapOf("duration" to "500"),
    )

    @Test fun exactRoundTrip() {
        val encoded = (encodeAbdStarPresetQr(sample) as AbdStarPresetQrEncodeResult.Success).payload
        val decoded = (decodeAbdStarPresetQr(encoded) as AbdStarPresetQrDecodeResult.Success).metadata
        assertEquals(sample, decoded)
        assertTrue(encoded.startsWith(ABD_STAR_PRESET_QR_PREFIX))
    }

    @Test fun corruptedAndInvalidPrefixesAreRejected() {
        assertTrue(decodeAbdStarPresetQr("not-a-qr").let { it is AbdStarPresetQrDecodeResult.Failure && it.error is AbdStarPresetQrError.InvalidPrefix })
        val encoded = (encodeAbdStarPresetQr(sample) as AbdStarPresetQrEncodeResult.Success).payload
        val at = encoded.length / 2
        val corrupt = encoded.substring(0, at) + (if (encoded[at] == 'A') 'B' else 'A') + encoded.substring(at + 1)
        assertTrue(decodeAbdStarPresetQr(corrupt) is AbdStarPresetQrDecodeResult.Failure)
    }

    @Test fun oversizedMetadataReturnsFallbackInsteadOfFailingSilently() {
        val random = java.util.Random(42)
        val noise = String(CharArray(6_000) { (33 + random.nextInt(90)).toChar() })
        val large = sample.copy(settings = mapOf("large" to noise))
        val result = encodeAbdStarPresetQr(large)
        assertTrue(result is AbdStarPresetQrEncodeResult.Oversized)
        result as AbdStarPresetQrEncodeResult.Oversized
        assertTrue(result.fileName.endsWith(".abdpreset"))
        assertTrue(result.fallbackJson.contains("\"app\":\"ABD.Star\""))
    }

    @Test fun schemaMismatchIsTyped() {
        val encoded = (encodeAbdStarPresetQr(sample) as AbdStarPresetQrEncodeResult.Success).payload
        val payload = encoded.removePrefix(ABD_STAR_PRESET_QR_PREFIX)
        val bytes = java.util.Base64.getUrlDecoder().decode(payload)
        val inflater = java.util.zip.Inflater().apply { setInput(bytes) }
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(256)
        while (!inflater.finished()) out.write(buf, 0, inflater.inflate(buf))
        inflater.end()
        val json = org.json.JSONObject(out.toString(Charsets.UTF_8.name())).put("schemaVersion", 99)
        val deflater = java.util.zip.Deflater().apply { setInput(json.toString().toByteArray()); finish() }
        val compressed = java.io.ByteArrayOutputStream(); while (!deflater.finished()) compressed.write(buf, 0, deflater.deflate(buf)); deflater.end()
        val changed = ABD_STAR_PRESET_QR_PREFIX + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(compressed.toByteArray())
        assertTrue(decodeAbdStarPresetQr(changed).let { it is AbdStarPresetQrDecodeResult.Failure && it.error is AbdStarPresetQrError.UnsupportedSchema })
    }

    @Test fun aForeignCodeIsRejectedWithoutThrowing() {
        for (text in listOf("https://alight.link/abc", "hello", "ABDSTAR:v2:AAAA", "", "\u0000\u0001")) {
            val result = decodeAbdStarPresetQr(text)
            assertTrue(result is AbdStarPresetQrDecodeResult.Failure)
        }
    }

    @Test fun aTruncatedOrCorruptPayloadIsRejectedWithoutThrowing() {
        val encoded = (encodeAbdStarPresetQr(sample) as AbdStarPresetQrEncodeResult.Success).payload
        for (cut in listOf(1, 3, 8)) {
            val short = encoded.dropLast(cut)
            assertTrue(decodeAbdStarPresetQr(short) is AbdStarPresetQrDecodeResult.Failure)
        }
        assertTrue(decodeAbdStarPresetQr(ABD_STAR_PRESET_QR_PREFIX + "!!!!not-base64!!!!") is AbdStarPresetQrDecodeResult.Failure)
    }

    @Test fun aDecompressionBombIsStoppedByTheOutputBound() {
        val zeros = ByteArray(200_000)
        val deflater = java.util.zip.Deflater().apply { setInput(zeros); finish() }
        val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(256)
        while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
        deflater.end()
        val bomb = ABD_STAR_PRESET_QR_PREFIX + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
        val result = decodeAbdStarPresetQr(bomb)
        assertTrue(result is AbdStarPresetQrDecodeResult.Failure && result.error is AbdStarPresetQrError.DecompressedLimit)
    }

    @Test fun mediaUriAndRawMediaAreRejected() {
        assertTrue(encodeAbdStarPresetQr(sample.copy(settings = mapOf("mediaUri" to "content://clip"))) is AbdStarPresetQrEncodeResult.Rejected)
        assertTrue(encodeAbdStarPresetQr(sample.copy(effects = mapOf("rawBytes" to "AQID"))) is AbdStarPresetQrEncodeResult.Rejected)
    }
}
