package app.lootchime.data.local

import android.content.Context
import app.lootchime.data.model.Reminder
import org.json.JSONArray
import org.json.JSONObject

/** Simple JSON-in-SharedPreferences store. */
class ReminderStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun all(): List<Reminder> {
        val raw = prefs.getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Reminder(
                id = o.getInt("id"),
                title = o.getString("title"),
                note = o.optString("note", ""),
                timeMillis = o.getLong("time"),
                done = o.optBoolean("done", false),
                url = o.optString("url").takeIf { it.isNotBlank() },
            )
        }.sortedWith(compareBy<Reminder> { it.done }.thenBy { it.timeMillis })
    }

    fun get(id: Int): Reminder? = all().firstOrNull { it.id == id }

    fun add(title: String, note: String, timeMillis: Long, url: String? = null): Reminder {
        val nextId = prefs.getInt(KEY_NEXT_ID, 1)
        val r = Reminder(nextId, title, note, timeMillis, url = url)
        prefs.edit().putInt(KEY_NEXT_ID, nextId + 1).apply()
        save(all() + r)
        return r
    }

    fun update(reminder: Reminder) = save(all().map { if (it.id == reminder.id) reminder else it })

    /** Puts back a reminder that was deleted (for Undo). */
    fun restore(reminder: Reminder) = save(all().filterNot { it.id == reminder.id } + reminder)

    fun delete(id: Int) = save(all().filterNot { it.id == id })

    private fun save(list: List<Reminder>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("note", it.note)
                    .put("time", it.timeMillis)
                    .put("done", it.done)
                    .put("url", it.url ?: "")
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private companion object {
        const val KEY = "items"
        const val KEY_NEXT_ID = "next_id"
    }
}
