package com.daniellucas.dlpiano.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class RecordedNoteEvent(
    val timeMs: Long,
    val midi: Int,
    val isNoteOn: Boolean,
    val velocity: Float,
    val instrumentId: String
)

data class Recording(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val durationMs: Long,
    val instrumentName: String,
    val events: List<RecordedNoteEvent>
)

class RecordingRepository(private val context: Context) {
    private val file: File get() = File(context.filesDir, "dl_piano_recordings.json")

    fun loadAll(): List<Recording> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val evArr = obj.getJSONArray("events")
                val events = List(evArr.length()) { j ->
                    val e = evArr.getJSONObject(j)
                    RecordedNoteEvent(
                        timeMs = e.getLong("t"),
                        midi = e.getInt("m"),
                        isNoteOn = e.getBoolean("on"),
                        velocity = e.optDouble("v", 0.85).toFloat(),
                        instrumentId = e.optString("inst", "grand_piano")
                    )
                }
                Recording(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    createdAtMs = obj.getLong("createdAt"),
                    durationMs = obj.getLong("durationMs"),
                    instrumentName = obj.optString("instrumentName", "Piano de Cauda"),
                    events = events
                )
            }.sortedByDescending { it.createdAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAll(recordings: List<Recording>) {
        val arr = JSONArray()
        recordings.forEach { rec ->
            val obj = JSONObject().apply {
                put("id", rec.id)
                put("title", rec.title)
                put("createdAt", rec.createdAtMs)
                put("durationMs", rec.durationMs)
                put("instrumentName", rec.instrumentName)
                val evArr = JSONArray()
                rec.events.forEach { e ->
                    evArr.put(JSONObject().apply {
                        put("t", e.timeMs)
                        put("m", e.midi)
                        put("on", e.isNoteOn)
                        put("v", e.velocity.toDouble())
                        put("inst", e.instrumentId)
                    })
                }
                put("events", evArr)
            }
            arr.put(obj)
        }
        file.writeText(arr.toString())
    }

    fun exportDirectory(): File {
        val dir = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC), "DL_Piano")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
