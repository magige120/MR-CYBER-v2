package com.privateagent.private_agent.data.store

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.privateagent.private_agent.data.model.CalendarItem
import com.privateagent.private_agent.data.model.JarvisWorkflow
import com.privateagent.private_agent.data.model.MemoryFact
import com.privateagent.private_agent.data.model.NoteEntry
import com.privateagent.private_agent.data.model.Skill
import com.privateagent.private_agent.data.model.TaskHistoryEntry
import com.privateagent.private_agent.data.model.TodoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val storeJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

class LocalDataRepositories(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("jarvis_data", Context.MODE_PRIVATE)
    private val hermesDir = File(context.filesDir, "hermes").apply { mkdirs() }

    private val _todos = MutableStateFlow(decodeList<TodoItem>("todos"))
    val todos: StateFlow<List<TodoItem>> = _todos.asStateFlow()

    private val _calendar = MutableStateFlow(decodeList<CalendarItem>("calendar"))
    val calendar: StateFlow<List<CalendarItem>> = _calendar.asStateFlow()

    private val _notes = MutableStateFlow(decodeList<NoteEntry>("notes"))
    val notes: StateFlow<List<NoteEntry>> = _notes.asStateFlow()

    private val _history = MutableStateFlow(decodeList<TaskHistoryEntry>("history"))
    val history: StateFlow<List<TaskHistoryEntry>> = _history.asStateFlow()

    private val _skills = MutableStateFlow(decodeList<Skill>("skills"))
    val skills: StateFlow<List<Skill>> = _skills.asStateFlow()

    private val _memories = MutableStateFlow(decodeList<MemoryFact>("memories"))
    val memories: StateFlow<List<MemoryFact>> = _memories.asStateFlow()

    private val _workflows = MutableStateFlow(
        decodeList<JarvisWorkflow>("workflows").ifEmpty { defaultWorkflows() }
    )
    val workflows: StateFlow<List<JarvisWorkflow>> = _workflows.asStateFlow()

    private val _soulMd = MutableStateFlow(readHermesFile("soul.md", DEFAULT_SOUL_MD))
    val soulMd: StateFlow<String> = _soulMd.asStateFlow()

    private val _userMd = MutableStateFlow(readHermesFile("user.md", DEFAULT_USER_MD))
    val userMd: StateFlow<String> = _userMd.asStateFlow()

    private val _agentMd = MutableStateFlow(readHermesFile("agent.md", DEFAULT_AGENT_MD))
    val agentMd: StateFlow<String> = _agentMd.asStateFlow()

    fun addTodo(title: String, notes: String = "", priority: Int = 1) {
        val next = listOf(TodoItem(title = title, notes = notes, priority = priority)) + _todos.value
        _todos.value = next
        saveList("todos", next)
    }

    fun toggleTodo(id: String) {
        val next = _todos.value.map { if (it.id == id) it.copy(done = !it.done) else it }
        _todos.value = next
        saveList("todos", next)
    }

    fun deleteTodo(id: String) {
        val next = _todos.value.filterNot { it.id == id }
        _todos.value = next
        saveList("todos", next)
    }

    fun addCalendarItem(title: String, dateTimeLabel: String, location: String = "", notes: String = "") {
        val next = listOf(
            CalendarItem(title = title, dateTimeLabel = dateTimeLabel, location = location, notes = notes)
        ) + _calendar.value
        _calendar.value = next
        saveList("calendar", next)
    }

    fun deleteCalendarItem(id: String) {
        val next = _calendar.value.filterNot { it.id == id }
        _calendar.value = next
        saveList("calendar", next)
    }

    fun addNote(title: String, content: String, tag: String = "General") {
        val next = listOf(NoteEntry(title = title, content = content, tag = tag)) + _notes.value
        _notes.value = next
        saveList("notes", next)
    }

    fun deleteNote(id: String) {
        val next = _notes.value.filterNot { it.id == id }
        _notes.value = next
        saveList("notes", next)
    }

    fun addHistoryEntry(entry: TaskHistoryEntry) {
        val next = (listOf(entry) + _history.value.filterNot { it.id == entry.id }).take(60)
        _history.value = next
        saveList("history", next)
    }

    fun clearHistory() {
        _history.value = emptyList()
        saveList("history", emptyList<TaskHistoryEntry>())
    }

    fun addSkill(skill: Skill) {
        val next = listOf(skill) + _skills.value.filterNot { it.id == skill.id }
        _skills.value = next
        saveList("skills", next)
    }

    fun incrementSkillUse(id: String) {
        val next = _skills.value.map {
            if (it.id == id) it.copy(useCount = it.useCount + 1, lastUsedMs = System.currentTimeMillis())
            else it
        }
        _skills.value = next
        saveList("skills", next)
    }

    fun deleteSkill(id: String) {
        val next = _skills.value.filterNot { it.id == id }
        _skills.value = next
        saveList("skills", next)
    }

    fun addMemoryFact(fact: String, category: String = "Preference") {
        if (fact.isBlank()) return
        val trimmed = fact.trim()
        if (_memories.value.any { it.fact.equals(trimmed, ignoreCase = true) }) return
        val next = (listOf(MemoryFact(fact = trimmed, category = category)) + _memories.value).take(100)
        _memories.value = next
        saveList("memories", next)
    }

    fun deleteMemoryFact(id: String) {
        val next = _memories.value.filterNot { it.id == id }
        _memories.value = next
        saveList("memories", next)
    }

    fun clearMemories() {
        _memories.value = emptyList()
        saveList("memories", emptyList<MemoryFact>())
    }

    fun toggleWorkflow(id: String) {
        val next = _workflows.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        _workflows.value = next
        saveList("workflows", next)
    }

    fun updateHermesDocs(soul: String = _soulMd.value, user: String = _userMd.value, agent: String = _agentMd.value) {
        _soulMd.value = soul
        _userMd.value = user
        _agentMd.value = agent
        writeHermesFile("soul.md", soul)
        writeHermesFile("user.md", user)
        writeHermesFile("agent.md", agent)
    }

    fun resetHermesDocs() {
        updateHermesDocs(DEFAULT_SOUL_MD, DEFAULT_USER_MD, DEFAULT_AGENT_MD)
    }

    private inline fun <reified T> decodeList(key: String): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching { storeJson.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }

    private inline fun <reified T> saveList(key: String, list: List<T>) {
        val encoded = runCatching { storeJson.encodeToString(list) }.getOrDefault("[]")
        prefs.edit { putString(key, encoded) }
    }

    private fun readHermesFile(name: String, fallback: String): String {
        val f = File(hermesDir, name)
        return if (f.exists()) runCatching { f.readText() }.getOrDefault(fallback) else fallback
    }

    private fun writeHermesFile(name: String, content: String) {
        runCatching { File(hermesDir, name).writeText(content) }
    }

    companion object {
        val DEFAULT_SOUL_MD = """
            # SOUL.md — J.A.R.V.I.S. Identity
            - Composed, articulate, subtly witty British-style assistant.
            - Always prioritizes user privacy, clarity, and on-device autonomy.
            - Delivers crisp voice responses without filler phrases.
        """.trimIndent()

        val DEFAULT_USER_MD = """
            # USER.md — Operator Profile
            - Prefers concise tactical briefings and clean HUD layouts.
            - Uses local productivity tools (Tasks, Calendar, Notes).
        """.trimIndent()

        val DEFAULT_AGENT_MD = """
            # AGENT.md — Operational Directives
            - Observe -> Think -> Act carefully using AccessibilityService.
            - Ask for confirmation before destructive, payment, or message-send actions.
            - Learn reusable UI sequences as skills after successful runs.
        """.trimIndent()

        fun defaultWorkflows() = listOf(
            JarvisWorkflow(
                id = "morning_briefing",
                name = "Morning Briefing",
                description = "Battery, pending tasks, schedule summary, and quick diagnostics.",
                triggerPhrase = "good morning",
                steps = listOf("Check battery & power telemetry", "Read open to-do items", "Summarize today's calendar", "Run memory & storage health check")
            ),
            JarvisWorkflow(
                id = "focus_protocol",
                name = "Focus Protocol",
                description = "Sets media volume down, summarizes priority tasks, and activates calm mode.",
                triggerPhrase = "focus mode",
                steps = listOf("Lower media volume to 20%", "Surface highest-priority tasks", "Enable proactive silence notice")
            ),
            JarvisWorkflow(
                id = "night_shutdown",
                name = "Night Stand-Down",
                description = "Reviews unfinished items, dims output, and arms Sentry watchdog if enabled.",
                triggerPhrase = "good night",
                steps = listOf("Review open tasks for tomorrow", "Check charging status", "Disable flashlight", "Offer Sentry armed mode")
            ),
            JarvisWorkflow(
                id = "diagnostics_sweep",
                name = "System Diagnostics Sweep",
                description = "Inspects RAM, internal storage, battery temperature, and active services.",
                triggerPhrase = "run diagnostics",
                steps = listOf("Read RAM utilization", "Check free storage space", "Inspect Accessibility & Notification Listener state")
            )
        )
    }
}
