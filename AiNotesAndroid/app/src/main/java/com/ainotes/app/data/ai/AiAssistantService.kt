package com.ainotes.app.data.ai

import com.ainotes.app.data.local.AiSettingsStore
import com.ainotes.app.data.local.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AiAssistantService(
    private val settingsStore: AiSettingsStore
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun answerQuestionFromNotes(
        question: String,
        notes: List<NoteEntity>
    ): Result<String> {
        if (notes.isEmpty()) {
            return Result.failure(IllegalStateException("当前还没有任何笔记，请先创建笔记后再向 AI 提问。"))
        }

        val notesContext = formatNotesForPrompt(notes)
        val systemPrompt = """
            你是一个严谨、高效的个人笔记 AI 助手。
            请严格根据用户提供的【笔记内容】来回答问题，并在回答中标注参考的笔记标题。
            如果笔记中没有足够信息，请明确说明“当前笔记中未找到相关记录”，不要编造事实。
        """.trimIndent()

        val userPrompt = """
            【笔记内容】
            $notesContext

            【用户问题】
            $question
        """.trimIndent()

        return sendChatCompletion(systemPrompt, userPrompt)
    }

    suspend fun extractKeyPoints(notes: List<NoteEntity>): Result<String> {
        if (notes.isEmpty()) {
            return Result.failure(IllegalStateException("没有可提取要点的笔记内容。"))
        }

        val notesContext = formatNotesForPrompt(notes)
        val systemPrompt = """
            你是一个专业的笔记分析与知识提炼助手。
            请从用户提供的笔记中提取核心要点，输出清晰的结构化内容，包括：
            1. 核心结论/主题摘要
            2. 关键要点列表（分条列出，简明扼要）
            3. 待办事项或行动建议（如有）
        """.trimIndent()

        val userPrompt = """
            请为以下笔记提取要点：

            $notesContext
        """.trimIndent()

        return sendChatCompletion(systemPrompt, userPrompt)
    }

    suspend fun organizeNote(title: String, content: String): Result<String> {
        if (content.isBlank()) {
            return Result.failure(IllegalStateException("笔记正文为空，无法整理。"))
        }

        val systemPrompt = """
            你是一个专业的笔记整理助手。
            请在保留全部原始信息、不丢失任何细节的前提下，将用户的笔记重新排版整理为结构清晰的 Markdown 文档：
            - 合理划分一级/二级标题
            - 将零散叙述整理为分点列表或步骤
            - 在末尾附上一句“建议分类：<分类名>”
            直接输出整理后的正文，不要额外寒暄。
        """.trimIndent()

        val userPrompt = """
            原标题：${title.ifBlank { "未命名笔记" }}

            原正文：
            $content
        """.trimIndent()

        return sendChatCompletion(systemPrompt, userPrompt)
    }

    suspend fun recognizeHandwritingFromImage(imageBase64: String): Result<String> {
        if (imageBase64.isBlank()) {
            return Result.failure(IllegalStateException("图片数据为空，无法识别。"))
        }

        val systemPrompt = """
            你是一个高精度的手写笔记识别与整理助手。
            请准确识别图片中的全部手写文字（包括中文、英文、数字、公式或符号），并按以下规则输出：
            1. 尽量保留原笔记的层级结构（标题、分点列表、编号、段落）。
            2. 若有涂改或字迹模糊无法辨认的词，请标注 [模糊]，不要凭空编造。
            3. 直接输出识别后的 Markdown 文本，不要额外寒暄。
        """.trimIndent()

        val userContent = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "text")
                put("text", "请识别这张手写笔记图片中的全部文字内容并整理为清晰的文本。")
            })
            put(JSONObject().apply {
                put("type", "image_url")
                put("image_url", JSONObject().apply {
                    put("url", "data:image/jpeg;base64,$imageBase64")
                })
            })
        }

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", userContent)
            })
        }

        return executeChatRequest(messages)
    }

    private fun formatNotesForPrompt(notes: List<NoteEntity>): String {
        return notes.mapIndexed { index, note ->
            val title = note.title.ifBlank { "无标题笔记 #${note.id}" }
            val category = if (note.category.isNotBlank()) " [分类: ${note.category}]" else ""
            "--- 笔记 ${index + 1}: $title$category ---\n${note.content}"
        }.joinToString("\n\n")
    }

    private suspend fun sendChatCompletion(
        systemPrompt: String,
        userPrompt: String
    ): Result<String> {
        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }
        return executeChatRequest(messages)
    }

    private suspend fun executeChatRequest(
        messages: JSONArray
    ): Result<String> = withContext(Dispatchers.IO) {
        val config = settingsStore.loadConfig()
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("请先在设置中配置 API Base URL、API Key 和模型名称。")
            )
        }

        try {
            val endpoint = "${config.baseUrl.trimEnd('/')}/chat/completions"
            val payload = JSONObject().apply {
                put("model", config.model)
                put("messages", messages)
                put("temperature", 0.3)
            }

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = parseErrorMessage(rawBody).ifBlank { "HTTP ${response.code}" }
                    return@withContext Result.failure(
                        IllegalStateException("AI 请求失败：$errorDetail")
                    )
                }

                val json = JSONObject(rawBody)
                val choices = json.optJSONArray("choices")
                val firstChoice = choices?.optJSONObject(0)
                val message = firstChoice?.optJSONObject("message")
                val content = message?.optString("content")?.trim().orEmpty()

                if (content.isEmpty()) {
                    Result.failure(IllegalStateException("AI 返回内容为空。"))
                } else {
                    Result.success(content)
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("网络或解析异常：${e.localizedMessage ?: e.javaClass.simpleName}"))
        }
    }

    private fun parseErrorMessage(rawBody: String): String {
        return try {
            val json = JSONObject(rawBody)
            json.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            rawBody.take(200)
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
