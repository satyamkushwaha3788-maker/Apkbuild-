package com.example.data.ai

import android.util.Log
import com.example.data.local.ProjectFileEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiCodeEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("""\b(?:429|503|504)\b""")
private val NON_TRANSIENT_HTTP_REGEX = Regex("""\b(?:400|401|403)\b""")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedFileSpec(
    val path: String,
    val content: String,
    val action: String // CREATE, UPDATE
)

data class GeneratedProjectPlan(
    val projectName: String,
    val summary: String,
    val projectType: String,
    val primaryLanguage: String,
    val files: List<GeneratedFileSpec>
)

data class ErrorFixProposal(
    val title: String,
    val rootCause: String,
    val filePath: String,
    val line: Int,
    val explanation: String,
    val updatedContent: String
)

class GeminiCodeEngine {

    private val projectSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string(description = "Short descriptive name of the app/project"),
            "summary" to Schema.string(description = "Concise architecture & feature summary in user language"),
            "projectType" to Schema.enumeration(
                values = listOf("WEB", "ANDROID_KOTLIN", "ANDROID_JAVA", "FLUTTER", "PYTHON", "CPP", "NODE", "OTHER"),
                description = "Detected project framework type"
            ),
            "primaryLanguage" to Schema.string(description = "Primary coding language"),
            "files" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path e.g. index.html or app/MainActivity.kt"),
                        "action" to Schema.enumeration(values = listOf("CREATE", "UPDATE")),
                        "content" to Schema.string(description = "Complete working source code for this file")
                    )
                ),
                description = "Complete list of created or modified project files"
            )
        )
    )

    private val errorFixSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short error title"),
            "rootCause" to Schema.string(description = "Clear explanation of the root cause"),
            "filePath" to Schema.string(description = "Relative path of the affected file"),
            "line" to Schema.integer(description = "Approximate 1-indexed line number"),
            "explanation" to Schema.string(description = "What the fix changes safely"),
            "updatedContent" to Schema.string(description = "Complete corrected content for the file")
        )
    )

    private fun systemPrompt(appLanguage: String): String {
        val langHint = when (appLanguage) {
            "HI" -> "Respond with summaries and explanations in clear Hindi (Devanagari). Keep code identifiers and syntax in standard programming language."
            "HINGLISH" -> "Respond with summaries and explanations in friendly Hinglish (Roman Hindi + English). Keep code identifiers and syntax standard."
            else -> "Respond in clear, concise English (or match Hindi/Hinglish if the user writes in Hindi/Hinglish)."
        }
        return """
            You are App Build's principal software architect and coding engine.
            You understand English, Hindi, and Hinglish instructions fluently.
            $langHint
            When building web apps, produce self-contained, polished, responsive HTML/CSS/JS (dark sleek UI with clean interactive logic, zero broken external CDN images).
            When modifying an existing project, ONLY update the files needed plus any new files — preserve working code.
            Never embed secrets or API keys.
        """.trimIndent()
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel, appLanguage: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPrompt(appLanguage)) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        appLanguage: String,
        maxTokens: Int = 8192
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt(appLanguage)) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateOrModifyProject(
        userPrompt: String,
        targetType: String,
        existingFiles: List<ProjectFileEntity>,
        appLanguage: String,
        onStatus: (String) -> Unit
    ): GeneratedProjectPlan {
        val primary = createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, projectSchema, appLanguage, 8192)
        val fallback = createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, projectSchema, appLanguage, 8192)

        val instruction = buildString {
            if (existingFiles.isEmpty()) {
                appendLine("Create a complete, working software project for the request below.")
                if (targetType != "AUTO") appendLine("Target platform/type: $targetType.")
                appendLine("Prefer polished, self-contained HTML + CSS + JS (index.html, styles.css, app.js) when user asks for a website, web app, or previewable UI.")
                appendLine("For Android Kotlin/Java, Flutter, or Python targets, create clean complete starter files with gradle/pubspec/manifest files as appropriate.")
                appendLine("Limit to 3–7 focused, complete files with zero placeholders or TODOs.")
            } else {
                appendLine("Modify the existing project to satisfy the user's request.")
                appendLine("IMPORTANT: Only include files you CREATE or UPDATE. Do not unnecessarily rewrite untouched files.")
                appendLine("Existing project files:")
                existingFiles.take(12).forEach { file ->
                    appendLine("--- FILE: ${file.path} ---")
                    appendLine(file.content.take(4000))
                }
            }
            appendLine()
            appendLine("USER REQUEST:")
            appendLine(userPrompt)
        }

        onStatus("Planning architecture with Gemini...")
        val jsonText = runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            var receivedAny = false
            model.generateContentStream(instruction).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!receivedAny) {
                        receivedAny = true
                        onStatus("Generating source files...")
                    }
                    buf.append(delta)
                }
            }
            buf.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty project response. Please retry.")
        }
        onStatus("Validating generated structure...")
        val obj = JSONObject(jsonText)
        val filesArr = obj.getJSONArray("files")
        val specs = mutableListOf<GeneratedFileSpec>()
        for (i in 0 until filesArr.length()) {
            val f = filesArr.getJSONObject(i)
            val path = f.getString("path").trim().removePrefix("/")
            val content = f.getString("content")
            val action = f.optString("action", "CREATE")
            if (path.isNotBlank() && !path.contains("..")) {
                specs += GeneratedFileSpec(path = path, content = content, action = action)
            }
        }
        if (specs.isEmpty()) {
            throw IllegalStateException("AI did not return any valid files.")
        }
        return GeneratedProjectPlan(
            projectName = obj.optString("projectName", "Generated App").ifBlank { "Generated App" },
            summary = obj.optString("summary", "Generated project files."),
            projectType = obj.optString("projectType", "WEB"),
            primaryLanguage = obj.optString("primaryLanguage", "HTML/CSS/JS"),
            files = specs
        )
    }

    suspend fun streamChat(
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        projectContext: List<ProjectFileEntity>,
        appLanguage: String,
        onChunk: (String) -> Unit
    ): String {
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, appLanguage)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, appLanguage)

        val history: List<Content> = historyPairs.takeLast(10).map { (role, text) ->
            content(role) { text(text) }
        }
        val contextualPrompt = if (projectContext.isNotEmpty()) {
            buildString {
                appendLine("Current project files (for context):")
                projectContext.take(6).forEach { file ->
                    appendLine("[${file.path}]")
                    appendLine(file.content.take(2200))
                }
                appendLine()
                appendLine("User message: $userMessage")
            }
        } else userMessage

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buf = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onChunk(buf.toString())
                }
            }
            buf.toString()
        }
    }

    suspend fun runEditorAction(
        action: String,
        filePath: String,
        code: String,
        appLanguage: String,
        onChunk: (String) -> Unit
    ): String {
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, appLanguage)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, appLanguage)
        val prompt = """
            Task: $action
            File: $filePath
            Code:
            ```
            ${code.take(10000)}
            ```
            If returning modified code, put the complete updated file inside a single fenced code block.
        """.trimIndent()

        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onChunk(buf.toString())
                }
            }
            buf.toString()
        }
    }

    suspend fun proposeErrorFix(
        errorTitle: String,
        errorDetail: String,
        buildLogs: String,
        file: ProjectFileEntity,
        appLanguage: String
    ): ErrorFixProposal {
        val primary = createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, errorFixSchema, appLanguage, 8192)
        val fallback = createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, errorFixSchema, appLanguage, 8192)

        val prompt = """
            Diagnose and fix this real project error safely. Return the FULL corrected file content.
            Error title: $errorTitle
            Details: $errorDetail
            Build/Validation logs:
            ${buildLogs.take(2500)}
            Affected file: ${file.path}
            Current file content:
            ${file.content.take(9000)}
        """.trimIndent()

        val jsonText = runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        val obj = JSONObject(jsonText)
        return ErrorFixProposal(
            title = obj.optString("title", errorTitle),
            rootCause = obj.optString("rootCause", errorDetail),
            filePath = obj.optString("filePath", file.path).ifBlank { file.path },
            line = obj.optInt("line", 1),
            explanation = obj.optString("explanation", "Applied targeted correction."),
            updatedContent = obj.getString("updatedContent")
        )
    }

    fun extractFirstCodeBlock(text: String): String? {
        val regex = Regex("""```[a-zA-Z0-9_+-]*\n([\s\S]*?)```""")
        return regex.find(text)?.groupValues?.get(1)?.trimEnd()
    }
}
