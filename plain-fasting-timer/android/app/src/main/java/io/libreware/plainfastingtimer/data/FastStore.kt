package io.libreware.plainfastingtimer.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object FastStore {
    private const val TAG = "FastStore"
    private const val FILE = "fasts.json"

    private val _fasts = MutableStateFlow<List<Fast>>(emptyList())
    val fasts: StateFlow<List<Fast>> = _fasts.asStateFlow()

    @Volatile private var loaded = false
    private val lock = Any()

    private fun file(context: Context): File = File(context.applicationContext.filesDir, FILE)

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            _fasts.value = read(context)
            loaded = true
        }
    }

    fun all(context: Context): List<Fast> {
        ensureLoaded(context)
        return _fasts.value
    }

    fun get(context: Context, id: String): Fast? = all(context).firstOrNull { it.id == id }

    fun active(context: Context): Fast? = FastHistory.active(all(context))

    fun upsert(context: Context, fast: Fast) = mutate(context) { list ->
        val i = list.indexOfFirst { it.id == fast.id }
        if (i >= 0) list.toMutableList().also { it[i] = fast } else list + fast
    }

    fun delete(context: Context, id: String) = mutate(context) { list -> list.filterNot { it.id == id } }

    fun replaceAll(context: Context, fasts: List<Fast>) = mutate(context) { fasts }

    private fun mutate(context: Context, block: (List<Fast>) -> List<Fast>) {
        ensureLoaded(context)
        synchronized(lock) {
            val next = block(_fasts.value).sortedByDescending { it.start }
            _fasts.value = next
            write(context, next)
        }
    }

    private fun read(context: Context): List<Fast> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i -> runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull() }
                .sortedByDescending { it.start }
        } catch (e: Exception) {
            Log.e(TAG, "Could not read fasts", e)
            emptyList()
        }
    }

    private fun write(context: Context, list: List<Fast>) {
        val f = file(context)
        val tmp = File(f.parentFile, "$FILE.tmp")
        try {
            tmp.writeText(JSONArray(list.map { toJson(it) }).toString())
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not save fasts", e)
        }
    }

    fun toJson(f: Fast): JSONObject = JSONObject().apply {
        put("id", f.id)
        put("start", f.start)
        if (f.end != null) put("end", f.end)
        put("goalMinutes", f.goalMinutes)
        if (f.note.isNotEmpty()) put("note", f.note)
    }

    fun fromJson(o: JSONObject): Fast = Fast(
        id = o.getString("id"),
        start = o.getLong("start"),
        end = if (o.has("end") && !o.isNull("end")) o.getLong("end") else null,
        goalMinutes = o.optInt("goalMinutes", Plans.DEFAULT_GOAL_MINUTES),
        note = o.optString("note", ""),
    )
}
