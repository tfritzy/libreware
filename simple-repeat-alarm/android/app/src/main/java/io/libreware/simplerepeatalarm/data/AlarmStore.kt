package io.libreware.simplerepeatalarm.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File

/**
 * Alarms persisted as a small JSON file in device-protected storage, so alarms can be
 * rescheduled (and ring) right after a reboot, before the user unlocks the phone.
 */
object AlarmStore {
    private const val TAG = "AlarmStore"
    private const val FILE = "alarms.json"

    private val _alarms = MutableStateFlow<List<Alarm>>(emptyList())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

    @Volatile private var loaded = false
    private val lock = Any()

    private fun file(context: Context): File =
        File(context.applicationContext.createDeviceProtectedStorageContext().filesDir, FILE)

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            _alarms.value = read(context)
            loaded = true
        }
    }

    fun all(context: Context): List<Alarm> {
        ensureLoaded(context)
        return _alarms.value
    }

    fun get(context: Context, id: String): Alarm? = all(context).firstOrNull { it.id == id }

    fun upsert(context: Context, alarm: Alarm) = mutate(context) { list ->
        val i = list.indexOfFirst { it.id == alarm.id }
        if (i >= 0) list.toMutableList().also { it[i] = alarm } else list + alarm
    }

    fun delete(context: Context, id: String) = mutate(context) { list -> list.filterNot { it.id == id } }

    fun update(context: Context, id: String, transform: (Alarm) -> Alarm) = mutate(context) { list ->
        list.map { if (it.id == id) transform(it) else it }
    }

    private fun mutate(context: Context, block: (List<Alarm>) -> List<Alarm>) {
        ensureLoaded(context)
        synchronized(lock) {
            val next = block(_alarms.value).sortedWith(compareBy({ it.hour }, { it.minute }, { it.createdAt }))
            _alarms.value = next
            write(context, next)
        }
    }

    private fun read(context: Context): List<Alarm> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i ->
                runCatching { Alarm.fromJson(arr.getJSONObject(i)) }.getOrNull()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not read alarms", e)
            emptyList()
        }
    }

    private fun write(context: Context, list: List<Alarm>) {
        val f = file(context)
        val tmp = File(f.parentFile, "$FILE.tmp")
        try {
            tmp.writeText(JSONArray(list.map { it.toJson() }).toString())
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not save alarms", e)
        }
    }
}
