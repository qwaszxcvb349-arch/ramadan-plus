package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.AssistantAnswer
import com.ramadanplus.data.model.AssistantHistoryItem
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.net.ApiClient

/** The contract's assistant endpoints (section 10). */
class HttpAssistantApi(private val client: ApiClient) : AssistantApi {

    override suspend fun ask(question: String, screen: String?, locale: String): DataResult<AssistantAnswer> {
        val text = question.trim()
        if (text.isEmpty()) return DataResult.Failure(DataError.Validation("a question is required"))
        return client.post(
            "/assistant/ask",
            jsonObject(
                "question" to jsonString(text),
                "locale" to jsonString(locale),
                "context" to screen?.let { jsonObject("screen" to jsonString(it)) },
            ),
        ) { json -> AssistantAnswer.read(json) }
    }

    override suspend fun history(cursor: String?): DataResult<Page<AssistantHistoryItem>> =
        client.get("/assistant/history", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { AssistantHistoryItem.read(it) }
        }
}
