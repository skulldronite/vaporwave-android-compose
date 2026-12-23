package com.vui.vaporwave.data.tagging

/** Brings the frames of an ID3v2.2 tag up to their ID3v2.3 equivalents. */
internal object Id3V22 {
    private const val PICTURE_PREFIX_BYTES = 5
    private val IDS =
        mapOf(
            "TAL" to "TALB",
            "TBP" to "TBPM",
            "TCM" to "TCOM",
            "TCO" to "TCON",
            "TCR" to "TCOP",
            "TDA" to "TDAT",
            "TEN" to "TENC",
            "TIM" to "TIME",
            "TKE" to "TKEY",
            "TLA" to "TLAN",
            "TLE" to "TLEN",
            "TMT" to "TMED",
            "TOA" to "TOPE",
            "TOT" to "TOAL",
            "TP1" to "TPE1",
            "TP2" to "TPE2",
            "TP3" to "TPE3",
            "TP4" to "TPE4",
            "TPA" to "TPOS",
            "TPB" to "TPUB",
            "TRC" to "TSRC",
            "TRK" to "TRCK",
            "TT1" to "TIT1",
            "TT2" to "TIT2",
            "TT3" to "TIT3",
            "TXT" to "TEXT",
            "TXX" to "TXXX",
            "TYE" to "TYER",
            "COM" to "COMM",
            "USL" to "USLT",
            "WAF" to "WOAF",
            "WAR" to "WOAR",
            "WAS" to "WOAS",
            "WCM" to "WCOM",
            "WCP" to "WCOP",
            "WPB" to "WPUB",
            "WXX" to "WXXX",
            "UFI" to "UFID",
            "CNT" to "PCNT",
            "POP" to "POPM",
        )

    /** The v2.3 frame for a v2.2 frame, or null if it has no equivalent worth keeping. */
    fun upgrade(
        id: String,
        body: ByteArray,
    ): RawFrame? = if (id == "PIC") upgradePicture(body) else IDS[id]?.let { RawFrame(it, body) }

    // v2.2 pictures name their format with three letters ("JPG"); v2.3 uses a MIME type.
    private fun upgradePicture(body: ByteArray): RawFrame? {
        if (body.size < PICTURE_PREFIX_BYTES) return null
        val format = String(body, 1, 3, Charsets.ISO_8859_1)
        val mime =
            when (format.uppercase()) {
                "JPG" -> "image/jpeg"
                "PNG" -> "image/png"
                else -> "image/" + format.lowercase()
            }
        val upgraded =
            byteArrayOf(body[0]) + mime.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0) +
                body.copyOfRange(4, body.size)
        return RawFrame("APIC", upgraded)
    }
}
