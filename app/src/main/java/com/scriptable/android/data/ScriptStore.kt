package com.scriptable.android.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ScriptItem(
    val id: String,
    var name: String,
    var code: String,
    var updatedAt: Long
)

object ScriptStore {
    private const val FILE_NAME = "scripts.json"
    private const val PREFS = "scriptable_settings"
    private const val KEY_SEEDED = "seeded"

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun all(context: Context): MutableList<ScriptItem> {
        val target = file(context)
        if (!target.exists()) return mutableListOf()
        return try {
            val array = JSONArray(target.readText())
            val list = mutableListOf<ScriptItem>()
            for (i in 0 until array.length()) {
                val objectJson = array.optJSONObject(i) ?: continue
                list.add(
                    ScriptItem(
                        id = objectJson.optString("id"),
                        name = objectJson.optString("name", "Скрипт"),
                        code = objectJson.optString("code", ""),
                        updatedAt = objectJson.optLong("updatedAt", 0L)
                    )
                )
            }
            list
        } catch (e: Throwable) {
            mutableListOf()
        }
    }

    @Synchronized
    fun saveAll(context: Context, scripts: List<ScriptItem>) {
        val array = JSONArray()
        for (script in scripts) {
            array.put(
                JSONObject()
                    .put("id", script.id)
                    .put("name", script.name)
                    .put("code", script.code)
                    .put("updatedAt", script.updatedAt)
            )
        }
        val target = file(context)
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        temp.writeText(array.toString())
        if (target.exists()) target.delete()
        temp.renameTo(target)
    }

    fun get(context: Context, id: String): ScriptItem? = all(context).firstOrNull { it.id == id }

    fun create(context: Context, name: String, code: String): ScriptItem {
        val scripts = all(context)
        val item = ScriptItem(
            id = UUID.randomUUID().toString(),
            name = uniqueName(scripts.map { it.name }, name),
            code = code,
            updatedAt = System.currentTimeMillis()
        )
        scripts.add(0, item)
        saveAll(context, scripts)
        return item
    }

    fun update(context: Context, item: ScriptItem) {
        val scripts = all(context)
        val index = scripts.indexOfFirst { it.id == item.id }
        if (index >= 0) {
            item.updatedAt = System.currentTimeMillis()
            scripts[index] = item
            saveAll(context, scripts)
        }
    }

    fun rename(context: Context, id: String, name: String) {
        val scripts = all(context)
        val index = scripts.indexOfFirst { it.id == id }
        if (index >= 0) {
            scripts[index].name = name
            scripts[index].updatedAt = System.currentTimeMillis()
            saveAll(context, scripts)
        }
    }

    fun duplicate(context: Context, id: String): ScriptItem? {
        val scripts = all(context)
        val source = scripts.firstOrNull { it.id == id } ?: return null
        val copy = ScriptItem(
            id = UUID.randomUUID().toString(),
            name = uniqueName(scripts.map { it.name }, "${source.name} копия"),
            code = source.code,
            updatedAt = System.currentTimeMillis()
        )
        scripts.add(0, copy)
        saveAll(context, scripts)
        return copy
    }

    fun delete(context: Context, id: String) {
        val scripts = all(context)
        scripts.removeAll { it.id == id }
        saveAll(context, scripts)
    }

    private fun uniqueName(existing: List<String>, requested: String): String {
        var name = requested
        var counter = 2
        while (existing.contains(name)) {
            name = "$requested $counter"
            counter++
        }
        return name
    }

    fun seed(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SEEDED, true)
            .apply()
    }

    fun template(context: Context): String = readAsset(context, "template_script.js")

    private fun readAsset(context: Context, name: String): String {
        return try {
            context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Throwable) {
            ""
        }
    }
}
