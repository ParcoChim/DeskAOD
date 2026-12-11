package com.deskaod.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("desk_aod_prefs", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val loaded = json.decodeFromString<AppSettings>(raw)
            // Always guarantee 3 transit slots
            val slots = loaded.transitSlots.take(3).toMutableList()
            while (slots.size < 3) {
                slots.add(DEFAULT_TRANSIT_SLOTS[slots.size])
            }
            loaded.copy(transitSlots = slots)
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        val raw = json.encodeToString(settings)
        prefs.edit().putString(KEY_SETTINGS, raw).apply()
    }

    fun loadTodos(): List<TodoItem> {
        val raw = prefs.getString(KEY_TODOS, null)
        if (raw == null) {
            return listOf(
                TodoItem(id = UUID.randomUUID().toString(), title = "出門前睇實巴士／小巴時間", timeLabel = "08:30", isDone = false),
                TodoItem(id = UUID.randomUUID().toString(), title = "點擊右上方「+」加入今日行程", timeLabel = "今日", isDone = false)
            )
        }
        return runCatching {
            json.decodeFromString<List<TodoItem>>(raw)
        }.getOrDefault(emptyList())
    }

    fun saveTodos(todos: List<TodoItem>) {
        val raw = json.encodeToString(todos)
        prefs.edit().putString(KEY_TODOS, raw).apply()
    }

    companion object {
        private const val KEY_SETTINGS = "app_settings_v1"
        private const val KEY_TODOS = "todo_items_v1"
    }
}
