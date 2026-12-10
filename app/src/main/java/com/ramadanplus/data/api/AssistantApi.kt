package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.AssistantAnswer
import com.ramadanplus.data.model.AssistantHistoryItem
import com.ramadanplus.data.model.Page

/**
 * The AI assistant. Contract: section 10 of `API_SPECIFICATION.md`.
 *
 * The server owns the system prompt and the model key; the app only carries a question and shows
 * the answer with its sources, its confidence and its Arabic disclaimer. Rate limit is 30 a day,
 * and `assistant_unavailable` (503) is safe to retry once, not in a loop.
 */
interface AssistantApi {

    /** `POST /assistant/ask`. [screen] is a hint such as "quran" so the answer fits the context. */
    suspend fun ask(question: String, screen: String? = null, locale: String = "ar"): DataResult<AssistantAnswer>

    /** `GET /assistant/history`: the user's own past questions. */
    suspend fun history(cursor: String? = null): DataResult<Page<AssistantHistoryItem>>
}
