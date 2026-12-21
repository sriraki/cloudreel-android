package com.cloudreel.mobile.ui.teleprompter

import android.content.Context
import com.google.gson.Gson
import java.io.File
import java.util.UUID

/**
 * Scripts on this phone: one JSON file per script in the app's private storage (filesDir/scripts), so they
 * never show in Files or Gallery and go away with the app. Small files, read and written whole.
 */
class ScriptStore(context: Context) {
    private val dir = File(context.filesDir, "scripts")
    private val gson = Gson()

    /** Newest first. A file that doesn't parse is skipped rather than failing the list. */
    fun list(): List<Script> =
        dir.listFiles { file -> file.extension == "json" }.orEmpty()
            .mapNotNull { file -> runCatching { gson.fromJson(file.readText(), Script::class.java) }.getOrNull() }
            .filter { it.id.isNotBlank() }
            .sortedByDescending { it.updatedAtMillis }

    fun get(id: String): Script? =
        fileFor(id).takeIf { it.exists() }?.let { file -> runCatching { gson.fromJson(file.readText(), Script::class.java) }.getOrNull() }

    /** Saves [script], giving it an id when it is new; returns what was saved. */
    fun save(script: Script): Script {
        val saved = script.copy(id = script.id.ifBlank { UUID.randomUUID().toString() }, updatedAtMillis = System.currentTimeMillis())
        dir.mkdirs()
        val target = fileFor(saved.id)
        // Write next to it, then swap, so a crash mid-write never leaves half a script.
        val temp = File(dir, "${saved.id}.tmp")
        temp.writeText(gson.toJson(saved))
        if (!temp.renameTo(target)) {
            target.writeText(gson.toJson(saved))
            temp.delete()
        }
        return saved
    }

    fun delete(id: String) {
        fileFor(id).delete()
    }

    // Ids are UUIDs we made; anything else is refused so a bad id can't reach outside the folder.
    private fun fileFor(id: String): File {
        require(id.matches(SAFE_ID)) { "Bad script id" }
        return File(dir, "$id.json")
    }

    private companion object {
        val SAFE_ID = Regex("[A-Za-z0-9-]{1,64}")
    }
}
