package io.libreware.plainfastingtimer.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object WeightStore {
    private const val TAG = "WeightStore"
    private const val FILE = "weights.json"

    private val _entries = MutableStateFlow<List<WeightEntry>>(emptyList())
    val entries: StateFlow<List<WeightEntry>> = _entries.asStateFlow()

    @Volatile private var loaded = false
    private val lock = Any()

    private fun file(context: Context): File = File(context.applicationContext.filesDir, FILE)

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            _entries.value = read(context)
            loaded = true
        }
    }

    fun all(context: Context): List<WeightEntry> {
        ensureLoaded(context)
        return _entries.value
    }

    fun upsert(context: Context, entry: WeightEntry) = mutate(context) { list ->
        val i = list.indexOfFirst { it.id == entry.id }
        if (i >= 0) list.toMutableList().also { it[i] = entry } else list + entry
    }

    fun delete(context: Context, id: String) = mutate(context) { list -> list.filterNot { it.id == id } }

    fun replaceAll(context: Context, entries: List<WeightEntry>) = mutate(context) { entries }

    private fun mutate(context: Context, block: (List<WeightEntry>) -> List<WeightEntry>) {
        ensureLoaded(context)
        synchronized(lock) {
            val next = WeightLog.sorted(block(_entries.value))
            _entries.value = next
            write(context, next)
        }
    }

    private fun read(context: Context): List<WeightEntry> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            WeightLog.sorted((0 until arr.length()).mapNotNull { i -> runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull() })
        } catch (e: Exception) {
            Log.e(TAG, "Could not read weights", e)
            emptyList()
        }
    }

    private fun write(context: Context, list: List<WeightEntry>) {
        val f = file(context)
        val tmp = File(f.parentFile, "$FILE.tmp")
        try {
            tmp.writeText(JSONArray(list.map { toJson(it) }).toString())
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not save weights", e)
        }
    }

    fun toJson(e: WeightEntry): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("time", e.time)
        put("kg", e.kg)
    }

    fun fromJson(o: JSONObject): WeightEntry = WeightEntry(o.getString("id"), o.getLong("time"), o.getDouble("kg"))
}
