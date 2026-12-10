package com.daniellucas.dlpiano.data

enum class SongDifficulty(val label: String) {
    EASY("Fácil"),
    MEDIUM("Médio"),
    HARD("Avançado")
}

enum class SongCategory(val label: String) {
    MY_MIDIS("Meus MIDIs"),
    EASY("Fáceis"),
    CLASSICS("Clássicos & Hinos"),
    GAMES("Video Game & Retro"),
    ROCK_BALLADS("Baladas Rock"),
    HARD_ROCK("Hard Rock & Riffs")
}

data class SongNote(
    val midi: Int,
    val startBeat: Float,
    val durationBeats: Float,
    val hand: Int = 0 // 0 = right hand, 1 = left hand
)

data class SongTrack(
    val name: String,
    val instrumentId: String,
    val notes: List<SongNote>
)

data class LearnSong(
    val id: String,
    val title: String,
    val composer: String,
    val category: SongCategory,
    val bpm: Int,
    val difficulty: SongDifficulty,
    val recommendedInstrumentId: String,
    val startWhiteKeyIndex: Int,
    val notes: List<SongNote>,
    val tracks: List<SongTrack> = emptyList()
) {
    val totalBeats: Float = (notes.maxOfOrNull { it.startBeat + it.durationBeats } ?: 16f) + 2f
}

object SongLibrary {
    private const val R = 0 // Rest
    private const val G3 = 55; private const val Gs3 = 56; private const val A3 = 57; private const val Bb3 = 58; private const val B3 = 59
    private const val C4 = 60; private const val Cs4 = 61; private const val D4 = 62; private const val Ds4 = 63
    private const val E4 = 64; private const val F4 = 65; private const val Fs4 = 66; private const val G4 = 67
    private const val Gs4 = 68; private const val A4 = 69; private const val Bb4 = 70; private const val B4 = 71
    private const val C5 = 72; private const val Cs5 = 73; private const val D5 = 74; private const val Ds5 = 75
    private const val E5 = 76; private const val F5 = 77; private const val Fs5 = 78; private const val G5 = 79
    private const val Gs5 = 80; private const val A5 = 81

    private fun seq(vararg pairs: Pair<Int, Float>, start: Float = 0f, hand: Int = 0): List<SongNote> {
        var t = start
        val out = ArrayList<SongNote>(pairs.size)
        for ((midi, dur) in pairs) {
            if (midi > 0) {
                out.add(SongNote(midi, t, dur * 0.90f, hand))
            }
            t += dur
        }
        return out
    }

    val songs: List<LearnSong> = listOf(
        // ============================================================
        // 1. CLÁSSICOS & HINOS (12 músicas)
        // ============================================================
        LearnSong(
            id = "hino_nacional_br",
            title = "Hino Nacional Brasileiro",
            composer = "Francisco Manuel da Silva",
            category = SongCategory.CLASSICS,
            bpm = 116,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 21,
            notes = seq(
                // "Ouviram do Ipiranga as margens plácidas..." (em Dó maior)
                C4 to 0.5f, F4 to 0.75f, E4 to 0.25f, F4 to 0.75f, G4 to 0.25f, A4 to 0.75f, G4 to 0.25f, A4 to 0.75f, Bb4 to 0.25f,
                B4 to 0.5f, C5 to 1.0f, A4 to 0.5f, F4 to 1.5f, R to 0.5f,
                // "De um povo heroico o brado retumbante..."
                C4 to 0.5f, F4 to 0.75f, E4 to 0.25f, G4 to 0.75f, F4 to 0.25f, A4 to 0.75f, G4 to 0.25f, Bb4 to 0.75f, A4 to 0.25f,
                Fs4 to 0.5f, G4 to 2.0f, R to 0.5f,
                // "E o sol da liberdade em raios fúlgidos..."
                C4 to 0.5f, G4 to 0.75f, Fs4 to 0.25f, G4 to 0.75f, A4 to 0.25f, Bb4 to 0.75f, A4 to 0.25f, Bb4 to 0.75f, C5 to 0.25f,
                Cs5 to 0.5f, D5 to 1.0f, Bb4 to 0.5f, G4 to 1.5f, R to 0.5f,
                // "Brilhou no céu da pátria nesse instante!"
                G4 to 0.5f, C5 to 0.75f, B4 to 0.25f, D5 to 0.75f, C5 to 0.25f, Bb4 to 0.75f, A4 to 0.25f, G4 to 0.75f, F4 to 0.25f,
                E4 to 0.5f, F4 to 2.5f
            )
        ),
        LearnSong(
            id = "ode_to_joy",
            title = "Ode à Alegria",
            composer = "Ludwig van Beethoven",
            category = SongCategory.CLASSICS,
            bpm = 114,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                E4 to 1f, E4 to 1f, F4 to 1f, G4 to 1f, G4 to 1f, F4 to 1f, E4 to 1f, D4 to 1f,
                C4 to 1f, C4 to 1f, D4 to 1f, E4 to 1f, E4 to 1.5f, D4 to 0.5f, D4 to 2f,
                E4 to 1f, E4 to 1f, F4 to 1f, G4 to 1f, G4 to 1f, F4 to 1f, E4 to 1f, D4 to 1f,
                C4 to 1f, C4 to 1f, D4 to 1f, E4 to 1f, D4 to 1.5f, C4 to 0.5f, C4 to 2f
            )
        ),
        LearnSong(
            id = "fur_elise",
            title = "Für Elise",
            composer = "Ludwig van Beethoven",
            category = SongCategory.CLASSICS,
            bpm = 116,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                E5 to 0.5f, Ds5 to 0.5f, E5 to 0.5f, Ds5 to 0.5f, E5 to 0.5f, B4 to 0.5f, D5 to 0.5f, C5 to 0.5f, A4 to 1.5f,
                C4 to 0.5f, E4 to 0.5f, A4 to 0.5f, B4 to 1.5f,
                E4 to 0.5f, Gs4 to 0.5f, B4 to 0.5f, C5 to 1.5f,
                E4 to 0.5f, E5 to 0.5f, Ds5 to 0.5f, E5 to 0.5f, Ds5 to 0.5f, E5 to 0.5f, B4 to 0.5f, D5 to 0.5f, C5 to 0.5f, A4 to 1.5f,
                C4 to 0.5f, E4 to 0.5f, A4 to 0.5f, B4 to 1.5f,
                E4 to 0.5f, C5 to 0.5f, B4 to 0.5f, A4 to 2f
            )
        ),
        LearnSong(
            id = "moonlight_sonata",
            title = "Sonata ao Luar",
            composer = "Ludwig van Beethoven",
            category = SongCategory.CLASSICS,
            bpm = 74,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 22,
            notes = seq(
                Gs4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f, Gs4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f,
                Gs4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f, Gs4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f,
                A4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f, A4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f,
                A4 to 0.5f, D5 to 0.5f, Fs5 to 0.5f, A4 to 0.5f, D5 to 0.5f, Fs5 to 0.5f,
                Gs4 to 0.5f, C5 to 0.5f, Fs5 to 0.5f, Gs4 to 0.5f, Cs5 to 0.5f, E5 to 0.5f,
                Gs4 to 0.5f, Cs5 to 0.5f, Ds5 to 0.5f, Fs4 to 0.5f, C5 to 0.5f, Ds5 to 0.5f,
                Gs4 to 2f
            )
        ),
        LearnSong(
            id = "canon_in_d",
            title = "Canon em Ré",
            composer = "Johann Pachelbel",
            category = SongCategory.CLASSICS,
            bpm = 88,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "harp",
            startWhiteKeyIndex = 23,
            notes = seq(
                Fs5 to 2f, E5 to 2f, D5 to 2f, Cs5 to 2f,
                B4 to 2f, A4 to 2f, B4 to 2f, Cs5 to 2f,
                D5 to 1f, Fs5 to 1f, G5 to 1f, Fs5 to 1f, E5 to 1f, D5 to 1f, E5 to 1f, Cs5 to 1f,
                D5 to 1f, B4 to 1f, A4 to 1f, G4 to 1f, A4 to 1f, B4 to 1f, Cs5 to 1f, D5 to 2f
            )
        ),
        LearnSong(
            id = "turkish_march",
            title = "Marcha Turca",
            composer = "Wolfgang A. Mozart",
            category = SongCategory.CLASSICS,
            bpm = 132,
            difficulty = SongDifficulty.HARD,
            recommendedInstrumentId = "bright_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                B4 to 0.5f, A4 to 0.5f, Gs4 to 0.5f, A4 to 0.5f, C5 to 1.5f, R to 0.5f,
                D5 to 0.5f, C5 to 0.5f, B4 to 0.5f, C5 to 0.5f, E5 to 1.5f, R to 0.5f,
                F5 to 0.5f, E5 to 0.5f, Ds5 to 0.5f, E5 to 0.5f,
                B4 to 0.5f, A4 to 0.5f, Gs4 to 0.5f, A4 to 0.5f, B4 to 0.5f, A4 to 0.5f, Gs4 to 0.5f, A4 to 0.5f,
                C5 to 1.5f, A4 to 0.5f, C5 to 0.5f, G4 to 0.5f, A4 to 0.5f, B4 to 1f, A4 to 1f
            )
        ),
        LearnSong(
            id = "eine_kleine",
            title = "Pequena Serenata Noturna",
            composer = "Wolfgang A. Mozart",
            category = SongCategory.CLASSICS,
            bpm = 128,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "violin",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 1.5f, D4 to 0.5f, G4 to 1.5f, D4 to 0.5f, G4 to 0.5f, D4 to 0.5f, G4 to 0.5f, B4 to 0.5f, D5 to 1.5f, R to 0.5f,
                C5 to 1.5f, A4 to 0.5f, C5 to 1.5f, A4 to 0.5f, C5 to 0.5f, A4 to 0.5f, Fs4 to 0.5f, A4 to 0.5f, D4 to 1.5f, R to 0.5f,
                G4 to 1f, G4 to 1f, B4 to 0.5f, A4 to 0.5f, G4 to 0.5f, Fs4 to 0.5f, G4 to 2f
            )
        ),
        LearnSong(
            id = "swan_lake",
            title = "Lago dos Cisnes",
            composer = "P. I. Tchaikovsky",
            category = SongCategory.CLASSICS,
            bpm = 96,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "violin",
            startWhiteKeyIndex = 23,
            notes = seq(
                E5 to 2f, A4 to 0.5f, B4 to 0.5f, C5 to 0.5f, D5 to 0.5f,
                E5 to 1.5f, C5 to 0.5f, E5 to 1.5f, C5 to 0.5f, E5 to 1.5f, C5 to 0.5f,
                A4 to 0.5f, C5 to 0.5f, A4 to 0.5f, F4 to 0.5f, C5 to 1f, A4 to 2f,
                D5 to 0.5f, C5 to 0.5f, B4 to 1f, E5 to 2f
            )
        ),
        LearnSong(
            id = "spring_vivaldi",
            title = "Primavera (Quatro Estações)",
            composer = "Antonio Vivaldi",
            category = SongCategory.CLASSICS,
            bpm = 122,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "violin",
            startWhiteKeyIndex = 23,
            notes = seq(
                E4 to 0.5f, Gs4 to 1f, Gs4 to 1f, Gs4 to 1f, Fs4 to 0.5f, E4 to 0.5f, B4 to 2f,
                B4 to 0.5f, A4 to 0.5f, Gs4 to 1f, Gs4 to 1f, Gs4 to 1f, Fs4 to 0.5f, E4 to 0.5f, B4 to 2f,
                B4 to 0.5f, A4 to 0.5f, Gs4 to 0.5f, A4 to 0.5f, B4 to 1f, A4 to 1f, Gs4 to 1f, Fs4 to 1f, E4 to 2f
            )
        ),
        LearnSong(
            id = "blue_danube",
            title = "Danúbio Azul",
            composer = "Johann Strauss II",
            category = SongCategory.CLASSICS,
            bpm = 136,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                C4 to 1f, C4 to 1f, E4 to 1f, G4 to 1f, G4 to 1f, R to 1f,
                G5 to 1f, G5 to 1f, R to 1f, E5 to 1f, E5 to 1f, R to 1f,
                C4 to 1f, C4 to 1f, E4 to 1f, G4 to 1f, G4 to 1f, R to 1f,
                G5 to 1f, G5 to 1f, R to 1f, F5 to 1f, F5 to 1f, R to 1f,
                D4 to 1f, F4 to 1f, A4 to 1f, G4 to 2f
            )
        ),
        LearnSong(
            id = "silent_night",
            title = "Noite Feliz",
            composer = "Franz Xaver Gruber",
            category = SongCategory.CLASSICS,
            bpm = 84,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "music_box",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 1.5f, A4 to 0.5f, G4 to 1f, E4 to 3f,
                G4 to 1.5f, A4 to 0.5f, G4 to 1f, E4 to 3f,
                D5 to 2f, D5 to 1f, B4 to 3f,
                C5 to 2f, C5 to 1f, G4 to 3f,
                A4 to 2f, A4 to 1f, C5 to 1.5f, B4 to 0.5f, A4 to 1f, G4 to 1.5f, A4 to 0.5f, G4 to 1f, E4 to 3f
            )
        ),
        LearnSong(
            id = "asa_branca",
            title = "Asa Branca",
            composer = "Luiz Gonzaga",
            category = SongCategory.CLASSICS,
            bpm = 104,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "acoustic_guitar",
            startWhiteKeyIndex = 23,
            notes = seq(
                C4 to 0.5f, D4 to 0.5f, E4 to 1f, G4 to 1f, G4 to 1f, E4 to 1f, F4 to 1f, F4 to 2f,
                C4 to 0.5f, D4 to 0.5f, E4 to 1f, G4 to 1f, G4 to 1f, F4 to 1f, E4 to 3f,
                C4 to 0.5f, C4 to 0.5f, D4 to 1f, E4 to 1f, G4 to 1f, G4 to 0.5f, F4 to 0.5f, E4 to 1f, C4 to 1f, F4 to 1f,
                E4 to 0.5f, E4 to 0.5f, D4 to 1f, D4 to 0.5f, E4 to 0.5f, D4 to 1f, D4 to 0.5f, C4 to 0.5f, C4 to 3f
            )
        ),

        // ============================================================
        // 2. FÁCEIS DE APRENDER (8 músicas)
        // ============================================================
        LearnSong(
            id = "twinkle",
            title = "Brilha Brilha Estrelinha",
            composer = "Tradicional",
            category = SongCategory.EASY,
            bpm = 104,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                C4 to 1f, C4 to 1f, G4 to 1f, G4 to 1f, A4 to 1f, A4 to 1f, G4 to 2f,
                F4 to 1f, F4 to 1f, E4 to 1f, E4 to 1f, D4 to 1f, D4 to 1f, C4 to 2f,
                G4 to 1f, G4 to 1f, F4 to 1f, F4 to 1f, E4 to 1f, E4 to 1f, D4 to 2f,
                C4 to 1f, C4 to 1f, G4 to 1f, G4 to 1f, A4 to 1f, A4 to 1f, G4 to 2f,
                F4 to 1f, F4 to 1f, E4 to 1f, E4 to 1f, D4 to 1f, D4 to 1f, C4 to 2f
            )
        ),
        LearnSong(
            id = "happy_birthday",
            title = "Parabéns pra Você",
            composer = "Tradicional",
            category = SongCategory.EASY,
            bpm = 108,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                C4 to 0.75f, C4 to 0.25f, D4 to 1f, C4 to 1f, F4 to 1f, E4 to 2f,
                C4 to 0.75f, C4 to 0.25f, D4 to 1f, C4 to 1f, G4 to 1f, F4 to 2f,
                C4 to 0.75f, C4 to 0.25f, C5 to 1f, A4 to 1f, F4 to 1f, E4 to 1f, D4 to 2f,
                Bb4 to 0.75f, Bb4 to 0.25f, A4 to 1f, F4 to 1f, G4 to 1f, F4 to 2f
            )
        ),
        LearnSong(
            id = "jingle_bells",
            title = "Jingle Bells",
            composer = "James Lord Pierpont",
            category = SongCategory.EASY,
            bpm = 124,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "music_box",
            startWhiteKeyIndex = 23,
            notes = seq(
                E4 to 1f, E4 to 1f, E4 to 2f,
                E4 to 1f, E4 to 1f, E4 to 2f,
                E4 to 1f, G4 to 1f, C4 to 1.5f, D4 to 0.5f, E4 to 4f,
                F4 to 1f, F4 to 1f, F4 to 1.5f, F4 to 0.5f,
                F4 to 1f, E4 to 1f, E4 to 1f, E4 to 0.5f, E4 to 0.5f,
                E4 to 1f, D4 to 1f, D4 to 1f, E4 to 1f, D4 to 2f, G4 to 2f
            )
        ),
        LearnSong(
            id = "doremi_scale",
            title = "Escala Dó Ré Mi (Iniciante)",
            composer = "Exercício Básico",
            category = SongCategory.EASY,
            bpm = 96,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                C4 to 1f, D4 to 1f, E4 to 1f, F4 to 1f, G4 to 1f, A4 to 1f, B4 to 1f, C5 to 2f,
                C5 to 1f, B4 to 1f, A4 to 1f, G4 to 1f, F4 to 1f, E4 to 1f, D4 to 1f, C4 to 2f,
                C4 to 1f, E4 to 1f, G4 to 1f, C5 to 2f, G4 to 1f, E4 to 1f, C4 to 2f
            )
        ),
        LearnSong(
            id = "ciranda",
            title = "Ciranda Cirandinha",
            composer = "Folclore Brasileiro",
            category = SongCategory.EASY,
            bpm = 112,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "marimba",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 0.5f, G4 to 0.5f, G4 to 1f, E4 to 1f, C5 to 1f, A4 to 1f, G4 to 2f,
                F4 to 0.5f, F4 to 0.5f, F4 to 1f, D4 to 1f, B4 to 1f, G4 to 1f, E4 to 2f,
                C4 to 1f, E4 to 1f, G4 to 1f, C5 to 1f, A4 to 1f, F4 to 1f, D4 to 1f, G4 to 1f, C4 to 2f
            )
        ),
        LearnSong(
            id = "cai_cai_balao",
            title = "Cai Cai Balão",
            composer = "Folclore Brasileiro",
            category = SongCategory.EASY,
            bpm = 116,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "bright_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 1f, G4 to 1f, F4 to 1f, E4 to 1f, G4 to 1f, G4 to 1f, F4 to 1f, E4 to 1f,
                G4 to 1f, A4 to 1f, G4 to 1f, F4 to 1f, E4 to 1f, D4 to 2f, R to 1f,
                D4 to 1f, E4 to 1f, F4 to 1f, D4 to 1f, E4 to 1f, F4 to 1f, G4 to 1f, E4 to 1f,
                F4 to 1f, G4 to 1f, A4 to 1f, F4 to 1f, G4 to 1f, E4 to 1f, C4 to 2f
            )
        ),
        LearnSong(
            id = "greensleeves",
            title = "Greensleeves",
            composer = "Tradicional Inglesa",
            category = SongCategory.EASY,
            bpm = 92,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "harp",
            startWhiteKeyIndex = 22,
            notes = seq(
                A4 to 1f, C5 to 2f, D5 to 1f, E5 to 1.5f, F5 to 0.5f, E5 to 1f, D5 to 2f, B4 to 1f,
                G4 to 1.5f, A4 to 0.5f, B4 to 1f, C5 to 2f, A4 to 1f, A4 to 1.5f, Gs4 to 0.5f, A4 to 1f, B4 to 2f, Gs4 to 1f, E4 to 2f
            )
        ),
        LearnSong(
            id = "amazing_grace",
            title = "Amazing Grace",
            composer = "Hino Tradicional",
            category = SongCategory.EASY,
            bpm = 84,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "pipe_organ",
            startWhiteKeyIndex = 21,
            notes = seq(
                G4 to 1f, C5 to 2f, E5 to 0.5f, C5 to 0.5f, E5 to 2f, D5 to 1f, C5 to 2f, A4 to 1f, G4 to 2f,
                G4 to 1f, C5 to 2f, E5 to 0.5f, C5 to 0.5f, E5 to 2f, D5 to 1f, G5 to 3f,
                E5 to 1f, G5 to 1.5f, E5 to 0.5f, C5 to 1f, G4 to 2f, A4 to 1f, C5 to 2f
            )
        ),

        // ============================================================
        // 3. VIDEO GAME & CULTURA RETRO (10 faixas)
        // ============================================================
        LearnSong(
            id = "korobeiniki_tetris",
            title = "Korobeiniki (Blocos 8-Bit)",
            composer = "Tradicional Russa / Retro",
            category = SongCategory.GAMES,
            bpm = 144,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "synth_lead",
            startWhiteKeyIndex = 23,
            notes = seq(
                E5 to 1f, B4 to 0.5f, C5 to 0.5f, D5 to 1f, C5 to 0.5f, B4 to 0.5f,
                A4 to 1f, A4 to 0.5f, C5 to 0.5f, E5 to 1f, D5 to 0.5f, C5 to 0.5f,
                B4 to 1.5f, C5 to 0.5f, D5 to 1f, E5 to 1f, C5 to 1f, A4 to 1f, A4 to 2f,
                R to 0.5f, D5 to 1f, F5 to 0.5f, A5 to 1f, G5 to 0.5f, F5 to 0.5f,
                E5 to 1.5f, C5 to 0.5f, E5 to 1f, D5 to 0.5f, C5 to 0.5f,
                B4 to 1f, B4 to 0.5f, C5 to 0.5f, D5 to 1f, E5 to 1f, C5 to 1f, A4 to 1f, A4 to 2f
            )
        ),
        LearnSong(
            id = "plumber_adventure",
            title = "Aventura Plataforma (Estilo Mario)",
            composer = "Tema Retro 8-Bit",
            category = SongCategory.GAMES,
            bpm = 152,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "marimba",
            startWhiteKeyIndex = 23,
            notes = seq(
                E5 to 0.5f, E5 to 0.5f, R to 0.5f, E5 to 0.5f, R to 0.5f, C5 to 0.5f, E5 to 1f,
                G5 to 1.5f, R to 0.5f, G4 to 1.5f, R to 0.5f,
                C5 to 1f, R to 0.5f, G4 to 1f, R to 0.5f, E4 to 1f,
                A4 to 0.75f, B4 to 0.75f, Bb4 to 0.5f, A4 to 1f,
                G4 to 0.65f, E5 to 0.65f, G5 to 0.7f, A5 to 1f, F5 to 0.5f, G5 to 0.5f,
                R to 0.5f, E5 to 1f, C5 to 0.5f, D5 to 0.5f, B4 to 1.5f
            )
        ),
        LearnSong(
            id = "retro_castle",
            title = "Castelo Sombrio 8-Bit",
            composer = "Tema Retro Arcade",
            category = SongCategory.GAMES,
            bpm = 136,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "harpsichord",
            startWhiteKeyIndex = 23,
            notes = seq(
                D4 to 0.5f, F4 to 0.5f, A4 to 0.5f, D5 to 0.5f, Cs5 to 1f, A4 to 1f,
                D4 to 0.5f, F4 to 0.5f, A4 to 0.5f, Bb4 to 0.5f, A4 to 1f, G4 to 1f,
                F4 to 0.5f, A4 to 0.5f, D5 to 0.5f, F5 to 0.5f, E5 to 1f, Cs5 to 1f,
                D5 to 0.5f, C5 to 0.5f, Bb4 to 0.5f, A4 to 0.5f, G4 to 0.5f, F4 to 0.5f, E4 to 1f, D4 to 2f
            )
        ),
        LearnSong(
            id = "rpg_overworld",
            title = "Floresta da Espada (RPG)",
            composer = "Tema Aventura",
            category = SongCategory.GAMES,
            bpm = 124,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "trumpet",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 1.5f, D4 to 0.5f, G4 to 1f, G4 to 0.5f, A4 to 0.5f, B4 to 0.5f, C5 to 0.5f, D5 to 2.5f,
                R to 0.5f, D5 to 0.5f, E5 to 0.5f, F5 to 1f, G5 to 2f,
                F5 to 0.5f, E5 to 0.5f, D5 to 1f, C5 to 1f, B4 to 1f, A4 to 1f, G4 to 2f
            )
        ),
        LearnSong(
            id = "turbo_race",
            title = "Corrida Turbo 16-Bit",
            composer = "Tema Racing Arcade",
            category = SongCategory.GAMES,
            bpm = 148,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "synth_lead",
            startWhiteKeyIndex = 23,
            notes = seq(
                C5 to 0.5f, G4 to 0.5f, C5 to 0.5f, D5 to 0.5f, E5 to 1f, D5 to 0.5f, C5 to 0.5f,
                A4 to 0.5f, C5 to 0.5f, F5 to 1f, E5 to 0.5f, D5 to 0.5f, C5 to 1f,
                G4 to 0.5f, B4 to 0.5f, D5 to 0.5f, G5 to 0.5f, F5 to 0.5f, E5 to 0.5f, D5 to 1f, C5 to 2f
            )
        ),
        LearnSong(
            id = "rpg_boss",
            title = "Batalha Final RPG",
            composer = "Tema Épico",
            category = SongCategory.GAMES,
            bpm = 146,
            difficulty = SongDifficulty.HARD,
            recommendedInstrumentId = "pipe_organ",
            startWhiteKeyIndex = 23,
            notes = seq(
                E4 to 0.5f, G4 to 0.5f, B4 to 0.5f, E5 to 0.5f, Ds5 to 0.5f, B4 to 0.5f, G4 to 0.5f, B4 to 0.5f,
                C5 to 0.5f, G4 to 0.5f, E4 to 0.5f, G4 to 0.5f, B4 to 0.5f, Fs4 to 0.5f, Ds4 to 0.5f, Fs4 to 0.5f,
                E5 to 0.5f, G5 to 0.5f, Fs5 to 0.5f, E5 to 0.5f, Ds5 to 1f, B4 to 1f, E5 to 2f
            )
        ),
        LearnSong(
            id = "rpg_village",
            title = "Vila Tranquila (RPG)",
            composer = "Tema Fantasia",
            category = SongCategory.GAMES,
            bpm = 96,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "flute",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 1f, A4 to 1f, B4 to 1.5f, D5 to 0.5f, C5 to 1f, B4 to 1f, A4 to 2f,
                G4 to 1f, A4 to 1f, B4 to 1.5f, G4 to 0.5f, A4 to 1f, Fs4 to 1f, G4 to 2f,
                D5 to 1f, C5 to 1f, B4 to 1f, A4 to 1f, G4 to 2f
            )
        ),
        LearnSong(
            id = "cave_groove",
            title = "Fase Subterrânea 8-Bit",
            composer = "Tema Retro",
            category = SongCategory.GAMES,
            bpm = 132,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "electric_bass",
            startWhiteKeyIndex = 21,
            notes = seq(
                C4 to 0.5f, C5 to 0.5f, A3 to 0.5f, A4 to 0.5f, Bb3 to 0.5f, Bb4 to 0.5f, R to 1f,
                C4 to 0.5f, C5 to 0.5f, A3 to 0.5f, A4 to 0.5f, Bb3 to 0.5f, Bb4 to 0.5f, R to 1f,
                F4 to 0.5f, F5 to 0.5f, D4 to 0.5f, D5 to 0.5f, Ds4 to 0.5f, Ds5 to 0.5f, R to 1f,
                E4 to 0.5f, D4 to 0.5f, C4 to 2f
            )
        ),
        LearnSong(
            id = "stage_victory",
            title = "Vitória da Fase!",
            composer = "Fanfarra 8-Bit",
            category = SongCategory.GAMES,
            bpm = 140,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "trumpet",
            startWhiteKeyIndex = 23,
            notes = seq(
                C4 to 0.35f, E4 to 0.35f, G4 to 0.35f, C5 to 0.7f, E5 to 0.35f, G5 to 1.0f, E5 to 1.0f,
                Gs4 to 0.35f, C5 to 0.35f, Ds5 to 0.35f, Gs5 to 1.0f, G5 to 0.5f, F5 to 0.5f, G5 to 2f
            )
        ),
        LearnSong(
            id = "cosmic_stars",
            title = "Estrelas do Espaço (Sci-Fi)",
            composer = "Tema Synthwave",
            category = SongCategory.GAMES,
            bpm = 108,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "choir_pad",
            startWhiteKeyIndex = 23,
            notes = seq(
                A4 to 1.5f, E5 to 0.5f, D5 to 1f, C5 to 1f, B4 to 1.5f, G4 to 0.5f, A4 to 2f,
                C5 to 1.5f, G5 to 0.5f, F5 to 1f, E5 to 1f, D5 to 1.5f, B4 to 0.5f, C5 to 2f
            )
        ),

        // ============================================================
        // 4. BALADAS ROCK ANOS 80–90 (Estilo Hard Rock Melódico — 6 faixas)
        // ============================================================
        LearnSong(
            id = "rock_ballad_whistle",
            title = "Vento da Mudança (Balada Assovio)",
            composer = "Estilo Balada Rock 90s",
            category = SongCategory.ROCK_BALLADS,
            bpm = 78,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "flute",
            startWhiteKeyIndex = 23,
            notes = seq(
                // Melodia assoviada em Dó maior / Fá / Ré m / Sol
                E5 to 1f, D5 to 0.5f, C5 to 0.5f, D5 to 1f, E5 to 1f, G4 to 2f,
                A4 to 0.5f, C5 to 0.5f, D5 to 1f, C5 to 0.5f, A4 to 0.5f, G4 to 2f,
                E5 to 1f, D5 to 0.5f, C5 to 0.5f, D5 to 1f, E5 to 1f, G5 to 1.5f, E5 to 0.5f,
                D5 to 1f, C5 to 1f, B4 to 1f, C5 to 2.5f
            )
        ),
        LearnSong(
            id = "rock_ballad_loving",
            title = "Ainda Te Amo (Balada em Sol m)",
            composer = "Estilo Power Ballad 80s",
            category = SongCategory.ROCK_BALLADS,
            bpm = 104,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "acoustic_guitar",
            startWhiteKeyIndex = 22,
            notes = seq(
                G4 to 0.5f, Bb4 to 0.5f, D5 to 0.5f, G5 to 0.5f, F5 to 1f, D5 to 1f,
                C5 to 0.5f, Eb5(Ds5) to 0.5f, G5 to 0.5f, F5 to 0.5f, D5 to 1f, Bb4 to 1f,
                A4 to 0.5f, C5 to 0.5f, Fs4 to 0.5f, A4 to 0.5f, D5 to 1.5f, C5 to 0.5f,
                Bb4 to 1f, A4 to 1f, G4 to 2.5f
            )
        ),
        LearnSong(
            id = "rock_ballad_angel",
            title = "Envie-me um Anjo (Arpejo Em)",
            composer = "Estilo Balada Acústica",
            category = SongCategory.ROCK_BALLADS,
            bpm = 86,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "acoustic_guitar",
            startWhiteKeyIndex = 23,
            notes = seq(
                E4 to 0.5f, B4 to 0.5f, G4 to 0.5f, E5 to 0.5f, D5 to 0.5f, B4 to 0.5f, G4 to 0.5f, B4 to 0.5f,
                D4 to 0.5f, A4 to 0.5f, Fs4 to 0.5f, D5 to 0.5f, C5 to 0.5f, A4 to 0.5f, Fs4 to 0.5f, A4 to 0.5f,
                C4 to 0.5f, G4 to 0.5f, E4 to 0.5f, C5 to 0.5f, B4 to 0.5f, G4 to 0.5f, E4 to 0.5f, G4 to 0.5f,
                B4 to 1f, A4 to 1f, G4 to 1f, E4 to 2f
            )
        ),
        LearnSong(
            id = "rock_ballad_am",
            title = "Noite em Berlim (Balada Am)",
            composer = "Estilo Hard Rock Melódico",
            category = SongCategory.ROCK_BALLADS,
            bpm = 82,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                A4 to 1f, C5 to 1f, E5 to 1.5f, D5 to 0.5f, C5 to 1f, B4 to 1f, A4 to 2f,
                F4 to 1f, A4 to 1f, C5 to 1.5f, B4 to 0.5f, A4 to 1f, G4 to 1f, E4 to 2f,
                A4 to 1f, B4 to 1f, C5 to 1f, D5 to 1f, E5 to 2f, A4 to 2f
            )
        ),
        LearnSong(
            id = "rock_ballad_storm",
            title = "Tempestade de Verão (Power Ballad)",
            composer = "Estilo Rock Clássico 80s",
            category = SongCategory.ROCK_BALLADS,
            bpm = 94,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "electric_guitar",
            startWhiteKeyIndex = 23,
            notes = seq(
                E5 to 1.5f, D5 to 0.5f, C5 to 1f, B4 to 1f, A4 to 1.5f, G4 to 0.5f, E4 to 2f,
                G4 to 0.5f, A4 to 0.5f, B4 to 1f, C5 to 1f, D5 to 1f, E5 to 2f, G5 to 2f,
                Fs5 to 1f, E5 to 1f, D5 to 1f, B4 to 1f, E5 to 2.5f
            )
        ),
        LearnSong(
            id = "rock_ballad_horizon",
            title = "Horizonte Dourado (Balada 80s)",
            composer = "Estilo Arena Ballad",
            category = SongCategory.ROCK_BALLADS,
            bpm = 88,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "electric_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                C5 to 1f, G4 to 0.5f, A4 to 0.5f, B4 to 1f, C5 to 1f, D5 to 2f,
                E5 to 1f, D5 to 0.5f, C5 to 0.5f, B4 to 1f, A4 to 1f, G4 to 2f,
                A4 to 1f, C5 to 1f, E5 to 1f, D5 to 1f, C5 to 3f
            )
        ),

        // ============================================================
        // 5. HARD ROCK & RIFFS DE ARENA (Estilo Guitarra/Piano — 6 faixas)
        // ============================================================
        LearnSong(
            id = "arena_sweet_riff",
            title = "Doce Arpejo (Riff em Ré)",
            composer = "Estilo Hard Rock 80s",
            category = SongCategory.HARD_ROCK,
            bpm = 122,
            difficulty = SongDifficulty.HARD,
            recommendedInstrumentId = "electric_guitar",
            startWhiteKeyIndex = 23,
            notes = seq(
                D4 to 0.5f, D5 to 0.5f, A4 to 0.5f, G4 to 0.5f, G5 to 0.5f, A4 to 0.5f, Fs5 to 0.5f, A4 to 0.5f,
                D4 to 0.5f, D5 to 0.5f, A4 to 0.5f, G4 to 0.5f, G5 to 0.5f, A4 to 0.5f, Fs5 to 0.5f, A4 to 0.5f,
                E4 to 0.5f, D5 to 0.5f, A4 to 0.5f, G4 to 0.5f, G5 to 0.5f, A4 to 0.5f, Fs5 to 0.5f, A4 to 0.5f,
                G4 to 0.5f, D5 to 0.5f, A4 to 0.5f, G4 to 0.5f, G5 to 0.5f, A4 to 0.5f, Fs5 to 0.5f, D5 to 1.5f
            )
        ),
        LearnSong(
            id = "arena_november_piano",
            title = "Chuva de Novembro (Balada Piano)",
            composer = "Estilo Rock Sinfônico",
            category = SongCategory.HARD_ROCK,
            bpm = 80,
            difficulty = SongDifficulty.MEDIUM,
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = 23,
            notes = seq(
                E4 to 1f, G4 to 1f, C5 to 1.5f, B4 to 0.5f, A4 to 1f, G4 to 1f, F4 to 2f,
                F4 to 1f, A4 to 1f, D5 to 1.5f, C5 to 0.5f, B4 to 1f, A4 to 1f, G4 to 2f,
                E5 to 1f, D5 to 1f, C5 to 1f, B4 to 1f, A4 to 1f, G4 to 1f, C5 to 3f
            )
        ),
        LearnSong(
            id = "arena_paradise",
            title = "Cidade do Paraíso (Hino Rock)",
            composer = "Estilo Arena Rock",
            category = SongCategory.HARD_ROCK,
            bpm = 104,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "synth_lead",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 0.5f, B4 to 0.5f, D5 to 1f, C5 to 0.5f, B4 to 0.5f, A4 to 1f, G4 to 2f,
                C5 to 0.5f, E5 to 0.5f, G5 to 1f, F5 to 0.5f, E5 to 0.5f, D5 to 1f, C5 to 2f,
                D5 to 1f, C5 to 1f, B4 to 1f, A4 to 1f, G4 to 2.5f
            )
        ),
        LearnSong(
            id = "arena_dont_cry",
            title = "Não Chore (Balada Am)",
            composer = "Estilo Balada Rock 90s",
            category = SongCategory.HARD_ROCK,
            bpm = 76,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "acoustic_guitar",
            startWhiteKeyIndex = 23,
            notes = seq(
                A4 to 0.5f, E5 to 0.5f, C5 to 0.5f, A4 to 0.5f, D5 to 0.5f, F5 to 0.5f, A4 to 0.5f, D5 to 0.5f,
                G4 to 0.5f, B4 to 0.5f, D5 to 0.5f, G5 to 0.5f, C5 to 0.5f, E5 to 0.5f, G4 to 0.5f, C5 to 0.5f,
                E5 to 1.5f, D5 to 0.5f, C5 to 1f, B4 to 1f, A4 to 2.5f
            )
        ),
        LearnSong(
            id = "arena_jungle_riff",
            title = "Selva Elétrica (Riff Hard Rock)",
            composer = "Estilo Hard Rock",
            category = SongCategory.HARD_ROCK,
            bpm = 128,
            difficulty = SongDifficulty.HARD,
            recommendedInstrumentId = "electric_guitar",
            startWhiteKeyIndex = 22,
            notes = seq(
                B4 to 0.5f, E4 to 0.5f, G4 to 0.5f, A4 to 0.5f, B4 to 0.5f, E4 to 0.5f, A4 to 0.5f, G4 to 0.5f,
                Fs4 to 0.5f, E4 to 0.5f, G4 to 0.5f, A4 to 0.5f, B4 to 1f, D5 to 1f,
                E5 to 0.5f, D5 to 0.5f, B4 to 0.5f, A4 to 0.5f, G4 to 0.5f, Fs4 to 0.5f, E4 to 2f
            )
        ),
        LearnSong(
            id = "arena_patience",
            title = "Paciência (Folk-Rock Acústico)",
            composer = "Estilo Balada Violão",
            category = SongCategory.HARD_ROCK,
            bpm = 82,
            difficulty = SongDifficulty.EASY,
            recommendedInstrumentId = "acoustic_guitar",
            startWhiteKeyIndex = 23,
            notes = seq(
                G4 to 1f, B4 to 1f, D5 to 1.5f, C5 to 0.5f, B4 to 1f, A4 to 1f, G4 to 2f,
                C5 to 1f, E5 to 1f, G5 to 1.5f, E5 to 0.5f, D5 to 1f, C5 to 1f, B4 to 2f,
                A4 to 1f, B4 to 1f, C5 to 1f, D5 to 1f, G4 to 3f
            )
        )
    )

    private fun Eb5(midi: Int) = midi
}
