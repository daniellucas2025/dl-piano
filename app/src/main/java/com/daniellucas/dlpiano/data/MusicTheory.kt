package com.daniellucas.dlpiano.data

enum class KeyLabelMode(val label: String) {
    SOLFEGE("Dó Ré Mi"),
    LETTER("C4 D4 E4"),
    OFF("Sem Rótulo")
}

enum class KeyboardLayoutMode(val label: String) {
    SINGLE("1 Fileira"),
    DUAL("2 Fileiras"),
    DUET("2 Jogadores"),
    CHORDS("Acordes")
}

object MusicTheory {
    const val MIN_MIDI = 21  // A0
    const val MAX_MIDI = 108 // C8

    private val SOLFEGE_NAMES = arrayOf("Dó", "Dó#", "Ré", "Ré#", "Mi", "Fá", "Fá#", "Sol", "Sol#", "Lá", "Lá#", "Si")
    private val LETTER_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val BLACK_SEMITONES = setOf(1, 3, 6, 8, 10)

    val allWhiteKeys: List<Int> = (MIN_MIDI..MAX_MIDI).filter { !isBlackKey(it) }

    fun isBlackKey(midi: Int): Boolean = (midi % 12) in BLACK_SEMITONES

    fun octaveOf(midi: Int): Int = (midi / 12) - 1

    fun noteLabel(midi: Int, mode: KeyLabelMode): String = when (mode) {
        KeyLabelMode.OFF -> ""
        KeyLabelMode.SOLFEGE -> "${SOLFEGE_NAMES[midi % 12]}${octaveOf(midi)}"
        KeyLabelMode.LETTER -> "${LETTER_NAMES[midi % 12]}${octaveOf(midi)}"
    }

    fun shortNoteName(midi: Int): String = SOLFEGE_NAMES[midi % 12]

    fun whiteKeyIndexOf(midi: Int): Int {
        val idx = allWhiteKeys.indexOf(midi)
        if (idx >= 0) return idx
        return allWhiteKeys.indexOfLast { it < midi }.coerceAtLeast(0)
    }

    data class ChordPreset(
        val name: String,
        val subtitle: String,
        val notes: List<Int>
    )

    /** Common diatonic accompaniment chords for any major key root (e.g. 48=C, 50=D, 52=E, 53=F, 55=G, 57=A, 59=B) */
    fun chordsForKey(rootMidi: Int = 48): List<ChordPreset> {
        val r = rootMidi
        fun degName(semiOffset: Int, suffix: String = ""): Pair<String, String> {
            val m = (r + semiOffset) % 12
            return "${SOLFEGE_NAMES[m]}$suffix" to "${LETTER_NAMES[m]}$suffix"
        }
        val (n1, s1) = degName(0)
        val (n2, s2) = degName(2, "m")
        val (n3, s3) = degName(4, "m")
        val (n4, s4) = degName(5)
        val (n5, s5) = degName(7)
        val (n57, s57) = degName(7, "7")
        val (n6, s6) = degName(9, "m")
        val (n7, s7) = degName(11, "°")
        return listOf(
            ChordPreset(n1, s1, listOf(r, r + 4, r + 7)),
            ChordPreset(n2, s2, listOf(r + 2, r + 5, r + 9)),
            ChordPreset(n3, s3, listOf(r + 4, r + 7, r + 11)),
            ChordPreset(n4, s4, listOf(r + 5, r + 9, r + 12)),
            ChordPreset(n5, s5, listOf(r + 7, r + 11, r + 14)),
            ChordPreset(n57, s57, listOf(r + 7, r + 11, r + 14, r + 17)),
            ChordPreset(n6, s6, listOf(r + 9, r + 12, r + 16)),
            ChordPreset(n7, s7, listOf(r + 11, r + 14, r + 17))
        )
    }
}
