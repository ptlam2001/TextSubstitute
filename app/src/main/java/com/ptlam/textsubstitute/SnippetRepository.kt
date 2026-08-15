package com.ptlam.textsubstitute

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class SnippetRepository(private val context: Context) {

    private val file: File = File(context.filesDir, "snippets.json")
  private val lock = Any()

    fun loadAll(): List<Snippet> {
        synchronized(lock) {
            if (!file.exists()) return emptyList()
            return try {
                val json = JSONObject(file.readText())
                val array = json.optJSONArray("snippets") ?: JSONArray()
                buildList {
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        add(
                            Snippet(
                                id = item.optString("id", UUID.randomUUID().toString()),
                                trigger = item.optString("trigger", ""),
                                expansion = item.optString("expansion", ""),
                                enabled = item.optBoolean("enabled", true)
                            )
                        )
                    }
                }.sortedBy { it.trigger }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun saveAll(snippets: List<Snippet>) {
        synchronized(lock) {
            val array = JSONArray()
            snippets.forEach { snippet ->
                array.put(
                    JSONObject()
                        .put("id", snippet.id)
                        .put("trigger", snippet.trigger)
                        .put("expansion", snippet.expansion)
                        .put("enabled", snippet.enabled)
                )
            }
            file.writeText(JSONObject().put("snippets", array).toString())
        }
    }

    fun getEnabledTriggerMap(): Map<String, String> {
        return loadAll()
            .filter { it.enabled && it.trigger.isNotEmpty() }
            .associate { it.trigger to it.expansion }
    }

    fun add(snippet: Snippet) {
        val list = loadAll().toMutableList()
        list.add(snippet)
        saveAll(list)
    }

    fun update(snippet: Snippet) {
        val list = loadAll().map { if (it.id == snippet.id) snippet else it }
        saveAll(list)
    }

    fun delete(id: String) {
        saveAll(loadAll().filter { it.id != id })
    }

    fun findById(id: String): Snippet? = loadAll().find { it.id == id }

    fun triggerExists(trigger: String, excludeId: String? = null): Boolean {
        return loadAll().any { it.trigger == trigger && it.id != excludeId }
    }

    fun exportJson(): String {
        val array = JSONArray()
        loadAll().forEach { snippet ->
            array.put(
                JSONObject()
                    .put("trigger", snippet.trigger)
                    .put("expansion", snippet.expansion)
                    .put("enabled", snippet.enabled)
            )
        }
        return JSONObject().put("snippets", array).toString(2)
    }

    fun importJson(jsonText: String, merge: Boolean = true): Boolean {
        return try {
            val imported = JSONObject(jsonText).optJSONArray("snippets") ?: return false
            val newSnippets = buildList {
                for (i in 0 until imported.length()) {
                    val item = imported.getJSONObject(i)
                    val trigger = item.optString("trigger", "")
                    if (trigger.isEmpty()) continue
                    add(
                        Snippet(
                            id = UUID.randomUUID().toString(),
                            trigger = trigger,
                            expansion = item.optString("expansion", ""),
                            enabled = item.optBoolean("enabled", true)
                        )
                    )
                }
            }
            if (merge) {
                val existing = loadAll().toMutableList()
                val triggers = existing.map { it.trigger }.toSet()
                newSnippets.forEach { snippet ->
                    if (!triggers.contains(snippet.trigger)) {
                        existing.add(snippet)
                    }
                }
                saveAll(existing)
            } else {
                saveAll(newSnippets)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
