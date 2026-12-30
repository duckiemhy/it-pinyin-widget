package com.example.itpinyinwidget.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

data class VocabItem(
    val id: String,
    val category: String,
    val pinyin: String,
    val vi: String,
    val knownCount: Int = 0,
    val hidden: Boolean = false,
    val lastShown: Long = 0L
)

class VocabRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("it_pinyin_prefs", Context.MODE_PRIVATE)

    fun loadAll(): MutableList<VocabItem> {
        val savedJson = prefs.getString("vocab_json", null)
        if (savedJson == null) {
            val initial = loadFromAssetsCsv()
            saveAll(initial)
            return initial
        }
        return parseJson(savedJson)
    }

    fun saveAll(items: List<VocabItem>) {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("category", item.category)
            obj.put("pinyin", item.pinyin)
            obj.put("vi", item.vi)
            obj.put("knownCount", item.knownCount)
            obj.put("hidden", item.hidden)
            obj.put("lastShown", item.lastShown)
            arr.put(obj)
        }
        prefs.edit().putString("vocab_json", arr.toString()).apply()
    }

    fun importCsvFromUri(uri: Uri, keepProgress: Boolean = true): Result<Int> {
        return try {
            val oldMap = if (keepProgress) loadAll().associateBy { it.id } else emptyMap()
            val input = context.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Không mở được file"))
            val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
            val lines = reader.readLines().filter { it.isNotBlank() }
            reader.close()

            if (lines.size <= 1) return Result.failure(IllegalStateException("File rỗng"))
            val delimiter = if (lines[0].contains(";")) ";" else ","
            val parsed = mutableListOf<VocabItem>()

            for (i in 1 until lines.size) {
                val cols = lines[i].split(delimiter)
                if (cols.size < 4) continue
                val id = cols[0].trim().ifEmpty { "IT${i.toString().padStart(3, '0')}" }
                val category = cols[1].trim()
                val pinyin = cols[2].trim()
                val vi = cols[3].trim()
                val hiddenCsv = cols.getOrNull(4)?.trim() == "1"
                val old = oldMap[id]
                parsed.add(
                    VocabItem(
                        id = id,
                        category = category,
                        pinyin = pinyin,
                        vi = vi,
                        knownCount = old?.knownCount ?: 0,
                        hidden = if (keepProgress && old != null) old.hidden else hiddenCsv,
                        lastShown = old?.lastShown ?: 0L
                    )
                )
            }
            if (parsed.isEmpty()) return Result.failure(IllegalStateException("Không đọc được dòng hợp lệ"))
            saveAll(parsed)
            Result.success(parsed.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun pickNextItem(currentId: String? = null): VocabItem? {
        val all = loadAll()
        val candidates = all.filter { !it.hidden }
        if (candidates.isEmpty()) return null

        val pool = if (candidates.size > 1 && currentId != null) {
            candidates.filter { it.id != currentId }
        } else {
            candidates
        }

        val chosen = pool.sortedWith(
            compareBy<VocabItem> { it.knownCount }
                .thenBy { it.lastShown }
        ).take(3).random()

        val now = System.currentTimeMillis()
        val updated = all.map {
            if (it.id == chosen.id) it.copy(lastShown = now) else it
        }
        saveAll(updated)
        prefs.edit().putString("current_id", chosen.id).apply()
        return chosen.copy(lastShown = now)
    }

    fun getCurrentItem(): VocabItem? {
        val all = loadAll()
        val currentId = prefs.getString("current_id", null)
        return all.firstOrNull { it.id == currentId && !it.hidden } ?: pickNextItem(currentId)
    }

    fun markKnownAndNext(id: String): VocabItem? {
        val all = loadAll().map {
            if (it.id == id) it.copy(knownCount = it.knownCount + 1) else it
        }
        saveAll(all)
        return pickNextItem(id)
    }

    fun hideAndNext(id: String): VocabItem? {
        val all = loadAll().map {
            if (it.id == id) it.copy(hidden = true) else it
        }
        saveAll(all)
        return pickNextItem(id)
    }

    fun restoreAllHidden() {
        val all = loadAll().map { it.copy(hidden = false) }
        saveAll(all)
    }

    fun getIntervalMinutes(): Int = prefs.getInt("interval_minutes", 60)

    fun setIntervalMinutes(minutes: Int) {
        prefs.edit().putInt("interval_minutes", minutes).apply()
    }

    private fun loadFromAssetsCsv(): MutableList<VocabItem> {
        return try {
            val lines = context.assets.open("vocab_it.csv").bufferedReader(Charsets.UTF_8)
                .readLines().filter { it.isNotBlank() }
            lines.drop(1).mapIndexedNotNull { idx, line ->
                val cols = line.split(",")
                if (cols.size < 4) return@mapIndexedNotNull null
                VocabItem(
                    id = cols[0].trim().ifEmpty { "IT${idx + 1}" },
                    category = cols[1].trim(),
                    pinyin = cols[2].trim(),
                    vi = cols[3].trim(),
                    hidden = cols.getOrNull(4)?.trim() == "1"
                )
            }.toMutableList()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun parseJson(json: String): MutableList<VocabItem> {
        val arr = JSONArray(json)
        val list = mutableListOf<VocabItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                VocabItem(
                    id = obj.optString("id"),
                    category = obj.optString("category"),
                    pinyin = obj.optString("pinyin"),
                    vi = obj.optString("vi"),
                    knownCount = obj.optInt("knownCount", 0),
                    hidden = obj.optBoolean("hidden", false),
                    lastShown = obj.optLong("lastShown", 0L)
                )
            )
        }
        return list
    }
}
