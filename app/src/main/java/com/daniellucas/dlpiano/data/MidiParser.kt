package com.daniellucas.dlpiano.data

import android.content.Context
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure-Kotlin Standard MIDI File (.mid) parser & bundled assets loader.
 * Reads track names (Meta 0x03), GM program changes (0xC0), tempo changes (Meta 0x51),
 * and exposes every individual instrument track so users can isolate guitar solos,
 * piano parts, vocals, etc. inside Learn Mode!
 */
object MidiParser {

    fun loadBundledAssets(context: Context): List<LearnSong> {
        val results = ArrayList<LearnSong>()
        fun scanDir(assetPath: String) {
            val entries = try {
                context.assets.list(assetPath) ?: emptyArray()
            } catch (_: Exception) {
                emptyArray()
            }
            for (entry in entries.sorted()) {
                val fullPath = "$assetPath/$entry"
                if (entry.endsWith(".mid", ignoreCase = true) || entry.endsWith(".midi", ignoreCase = true)) {
                    try {
                        context.assets.open(fullPath).use { stream ->
                            parse(stream, entry, SongCategory.MY_MIDIS)?.let { results.add(it) }
                        }
                    } catch (_: Exception) {
                    }
                } else if (!entry.contains(".")) {
                    scanDir(fullPath)
                }
            }
        }
        scanDir("midi")
        return results
    }

    private fun gmProgramToInstrumentId(program: Int): String = when (program) {
        in 0..1 -> "grand_piano"
        in 2..3 -> "bright_piano"
        in 4..5 -> "electric_piano"
        6 -> "harpsichord"
        in 8..15 -> "music_box"
        in 16..18 -> "jazz_organ"
        in 19..23 -> "pipe_organ"
        in 24..27 -> "acoustic_guitar"
        in 28..31 -> "electric_guitar"
        in 32..39 -> "electric_bass"
        40, 41 -> "violin"
        42, 43 -> "cello"
        46 -> "harp"
        in 48..55 -> "choir_pad"
        in 56..63 -> "trumpet"
        in 64..71 -> "saxophone"
        in 72..79 -> "flute"
        in 80..95 -> "synth_lead"
        else -> "grand_piano"
    }

    private fun gmProgramLabel(program: Int): String = when (program) {
        in 0..3 -> "Piano"
        in 4..5 -> "Piano Elétrico"
        6 -> "Cravo"
        in 16..23 -> "Órgão"
        in 24..25 -> "Violão"
        in 26..28 -> "Guitarra Limpa"
        in 29..31 -> "Guitarra Solo / Rock"
        in 32..39 -> "Baixo"
        in 40..43 -> "Cordas / Violino"
        46 -> "Harpa"
        in 48..55 -> "Orquestra / Coral"
        in 56..63 -> "Metais / Trompete"
        in 64..71 -> "Saxofone"
        in 72..79 -> "Flauta"
        in 80..95 -> "Sintetizador"
        else -> "Melodia"
    }

    private data class RawTrack(
        val rawName: String,
        val program: Int,
        val notes: List<SongNote>
    )

    fun parse(
        inputStream: InputStream,
        fileName: String,
        category: SongCategory = SongCategory.MY_MIDIS
    ): LearnSong? {
        val bytes = try {
            inputStream.readBytes()
        } catch (_: Exception) {
            return null
        }
        if (bytes.size < 14) return null
        if (bytes[0].toInt() != 'M'.code || bytes[1].toInt() != 'T'.code ||
            bytes[2].toInt() != 'h'.code || bytes[3].toInt() != 'd'.code
        ) {
            return null
        }

        fun u16(pos: Int): Int = ((bytes[pos].toInt() and 0xFF) shl 8) or (bytes[pos + 1].toInt() and 0xFF)
        fun u32(pos: Int): Int = ((bytes[pos].toInt() and 0xFF) shl 24) or
            ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
            ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
            (bytes[pos + 3].toInt() and 0xFF)

        val headerLen = u32(4)
        val numTracks = u16(10)
        val division = u16(12)
        val ticksPerQuarter = if ((division and 0x8000) == 0) max(1, division) else 480

        var pos = 8 + headerLen
        var bpm = 110
        val rawTracks = ArrayList<RawTrack>()

        for (trackIdx in 0 until numTracks) {
            if (pos + 8 > bytes.size) break
            if (bytes[pos].toInt() != 'M'.code || bytes[pos + 1].toInt() != 'T'.code ||
                bytes[pos + 2].toInt() != 'r'.code || bytes[pos + 3].toInt() != 'k'.code
            ) {
                break
            }
            val trackLen = u32(pos + 4)
            pos += 8
            val trackEnd = (pos + trackLen).coerceAtMost(bytes.size)

            var tick = 0L
            var runningStatus = 0
            var trackName = ""
            var program = 0
            val activeNotes = HashMap<Int, Long>()
            val thisTrackNotes = ArrayList<SongNote>()

            while (pos < trackEnd) {
                var delta = 0L
                while (pos < trackEnd) {
                    val b = bytes[pos++].toInt() and 0xFF
                    delta = (delta shl 7) or (b and 0x7F).toLong()
                    if ((b and 0x80) == 0) break
                }
                tick += delta
                if (pos >= trackEnd) break

                var status = bytes[pos].toInt() and 0xFF
                if (status < 0x80) {
                    status = runningStatus
                } else {
                    pos++
                    if (status < 0xF0) runningStatus = status
                }

                when {
                    status == 0xFF -> {
                        if (pos >= trackEnd) break
                        val metaType = bytes[pos++].toInt() and 0xFF
                        var len = 0
                        while (pos < trackEnd) {
                            val b = bytes[pos++].toInt() and 0xFF
                            len = (len shl 7) or (b and 0x7F)
                            if ((b and 0x80) == 0) break
                        }
                        if (metaType == 0x51 && len == 3 && pos + 3 <= trackEnd) {
                            val usPerQuarter = ((bytes[pos].toInt() and 0xFF) shl 16) or
                                ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
                                (bytes[pos + 2].toInt() and 0xFF)
                            if (usPerQuarter > 0) {
                                bpm = (60_000_000 / usPerQuarter).coerceIn(55, 200)
                            }
                        } else if ((metaType == 0x03 || metaType == 0x04) && len > 0 && pos + len <= trackEnd && trackName.isBlank()) {
                            val txt = String(bytes, pos, len, Charsets.ISO_8859_1)
                                .replace(Regex("[^\\x20-\\x7E\\u00C0-\\u00FF]"), "")
                                .trim()
                            if (txt.isNotBlank()) trackName = txt.take(28)
                        }
                        pos = (pos + len).coerceAtMost(trackEnd)
                    }

                    status == 0xF0 || status == 0xF7 -> {
                        var len = 0
                        while (pos < trackEnd) {
                            val b = bytes[pos++].toInt() and 0xFF
                            len = (len shl 7) or (b and 0x7F)
                            if ((b and 0x80) == 0) break
                        }
                        pos = (pos + len).coerceAtMost(trackEnd)
                    }

                    (status and 0xF0) == 0x90 -> {
                        if (pos + 2 > trackEnd) break
                        val channel = status and 0x0F
                        val note = bytes[pos++].toInt() and 0x7F
                        val vel = bytes[pos++].toInt() and 0x7F
                        if (channel != 9 && note in MusicTheory.MIN_MIDI..MusicTheory.MAX_MIDI) {
                            val key = (channel shl 8) or note
                            if (vel > 0) {
                                activeNotes[key] = tick
                            } else {
                                val startTick = activeNotes.remove(key)
                                if (startTick != null) {
                                    val startBeat = startTick.toFloat() / ticksPerQuarter
                                    val durBeat = ((tick - startTick).toFloat() / ticksPerQuarter).coerceIn(0.2f, 8f)
                                    thisTrackNotes.add(SongNote(note, startBeat, durBeat, hand = if (note < 60) 1 else 0))
                                }
                            }
                        }
                    }

                    (status and 0xF0) == 0x80 -> {
                        if (pos + 2 > trackEnd) break
                        val channel = status and 0x0F
                        val note = bytes[pos++].toInt() and 0x7F
                        pos++
                        val key = (channel shl 8) or note
                        val startTick = activeNotes.remove(key)
                        if (startTick != null && channel != 9 && note in MusicTheory.MIN_MIDI..MusicTheory.MAX_MIDI) {
                            val startBeat = startTick.toFloat() / ticksPerQuarter
                            val durBeat = ((tick - startTick).toFloat() / ticksPerQuarter).coerceIn(0.2f, 8f)
                            thisTrackNotes.add(SongNote(note, startBeat, durBeat, hand = if (note < 60) 1 else 0))
                        }
                    }

                    (status and 0xF0) == 0xC0 -> {
                        if (pos < trackEnd) {
                            val ch = status and 0x0F
                            val prog = bytes[pos++].toInt() and 0x7F
                            if (ch != 9) program = prog
                        }
                    }

                    (status and 0xF0) == 0xD0 -> {
                        pos = (pos + 1).coerceAtMost(trackEnd)
                    }

                    else -> {
                        pos = (pos + 2).coerceAtMost(trackEnd)
                    }
                }
            }

            if (thisTrackNotes.size >= 8) {
                rawTracks.add(RawTrack(trackName, program, thisTrackNotes))
            }
            pos = trackEnd
        }

        if (rawTracks.isEmpty()) return null

        val globalFirstBeat = rawTracks.minOf { tr -> tr.notes.minOf { it.startBeat } }

        fun cleanNotes(src: List<SongNote>): List<SongNote> {
            val seen = HashSet<Long>()
            return src.sortedBy { it.startBeat }.mapNotNull { n ->
                val normBeat = (n.startBeat - globalFirstBeat).coerceAtLeast(0f)
                val quantBeat = (normBeat * 16f).roundToInt().toLong()
                val key = (quantBeat shl 8) or (n.midi.toLong() and 0xFF)
                if (seen.add(key)) n.copy(startBeat = normBeat) else null
            }.take(4500)
        }

        // Build selectable individual tracks with clean labels
        val individualTracks = rawTracks.mapIndexed { idx, rt ->
            val instId = gmProgramToInstrumentId(rt.program)
            val label = if (rt.rawName.isNotBlank()) {
                rt.rawName
            } else {
                "${gmProgramLabel(rt.program)} #${idx + 1}"
            }
            SongTrack(
                name = label,
                instrumentId = instId,
                notes = cleanNotes(rt.notes)
            )
        }.filter { it.notes.isNotEmpty() }

        // Smart default combined melody (top 2 melody-range tracks)
        val ranked = rawTracks.sortedByDescending { rt ->
            val avgPitch = rt.notes.map { it.midi }.average()
            val inMelodyRange = if (avgPitch in 55.0..84.0) 1.5 else 0.7
            rt.notes.size * inMelodyRange
        }
        val defaultNotes = cleanNotes(ranked.take(2).flatMap { it.notes })
        if (defaultNotes.isEmpty()) return null

        val allTracks = if (individualTracks.size > 1) {
            listOf(
                SongTrack(
                    name = "Melodia Principal (Auto)",
                    instrumentId = individualTracks.first().instrumentId,
                    notes = defaultNotes
                )
            ) + individualTracks
        } else {
            individualTracks
        }

        val sortedPitches = defaultNotes.map { it.midi }.sorted()
        val medianMidi = sortedPitches[sortedPitches.size / 2]
        val startWhite = (MusicTheory.whiteKeyIndexOf(medianMidi) - 5)
            .coerceIn(0, (MusicTheory.allWhiteKeys.size - 12).coerceAtLeast(0))

        val baseName = fileName.substringBeforeLast(".").trim().ifBlank { "Música MIDI" }
        val parts = baseName.split(" - ", limit = 2)
        val composer = if (parts.size == 2) parts[0].trim() else "MIDI Embutido"

        return LearnSong(
            id = "midi_${baseName.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
            title = baseName,
            composer = composer,
            category = category,
            bpm = bpm,
            difficulty = when {
                defaultNotes.size < 140 -> SongDifficulty.EASY
                defaultNotes.size < 400 -> SongDifficulty.MEDIUM
                else -> SongDifficulty.HARD
            },
            recommendedInstrumentId = "grand_piano",
            startWhiteKeyIndex = startWhite,
            notes = defaultNotes,
            tracks = allTracks
        )
    }
}
