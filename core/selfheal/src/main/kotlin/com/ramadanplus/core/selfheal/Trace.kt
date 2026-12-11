package com.ramadanplus.core.selfheal

import java.util.UUID

/**
 * A trace is one repair's run: what was planned, what each action returned, and how it ended.
 *
 * Ported from ARTEMIS (`artemis/tracing/tracer.py` and `tracing/replay.py`). ARTEMIS wrote JSONL
 * files under `traces/`; a phone has no such directory and no reason to keep one, so a trace lives
 * in memory here and is bounded. What carries over is the shape - typed events with data - and the
 * replay rule: an action marked `replayable = false` is never re-run from a trace, it is reported
 * as skipped.
 */
class Tracer(
    private val clock: () -> Long = System::currentTimeMillis,
    private val capacity: Int = 20,
) {

    data class Event(val traceId: String, val at: Long, val type: String, val data: Map<String, String>)

    data class Summary(val traceId: String, val text: String, val status: String, val events: Int)

    private val traces = LinkedHashMap<String, MutableList<Event>>()
    private val texts = HashMap<String, String>()
    private val endings = HashMap<String, String>()

    fun start(text: String): String {
        val traceId = UUID.randomUUID().toString().replace("-", "").take(12)
        traces[traceId] = mutableListOf()
        texts[traceId] = text
        while (traces.size > capacity) {
            val oldest = traces.keys.first()
            traces.remove(oldest)
            texts.remove(oldest)
            endings.remove(oldest)
        }
        record(traceId, "trace_start", mapOf("text" to text))
        return traceId
    }

    fun record(traceId: String, type: String, data: Map<String, String> = emptyMap()) {
        val events = traces[traceId] ?: throw HealError.PlanError("unknown trace '$traceId'")
        events.add(Event(traceId, clock(), type, data))
    }

    fun end(traceId: String, status: String) {
        record(traceId, "trace_end", mapOf("status" to status))
        endings[traceId] = status
    }

    fun events(traceId: String): List<Event> = traces[traceId]?.toList() ?: emptyList()

    fun list(): List<Summary> = traces.keys.map { traceId ->
        Summary(traceId, texts[traceId] ?: "", endings[traceId] ?: "incomplete", traces[traceId]?.size ?: 0)
    }
}

object Replay {

    data class Result(val actions: List<HealAction>, val skipped: List<String>)

    /**
     * Rebuilds the actions recorded in a trace, keeping only the ones the registry marks replayable.
     * A name the registry no longer knows is reported as skipped rather than dropped silently.
     */
    fun actionsOf(events: List<Tracer.Event>, registry: HealActionRegistry): Result {
        val actions = mutableListOf<HealAction>()
        val skipped = mutableListOf<String>()
        for (event in events) {
            if (event.type != "action_start") continue
            val name = event.data["name"] ?: continue
            if (!registry.has(name)) {
                skipped.add("$name (not registered)")
                continue
            }
            if (!registry.get(name).replayable) {
                skipped.add("$name (not replayable)")
                continue
            }
            val params = event.data.filterKeys { it.startsWith("param.") }
                .mapKeys { it.key.removePrefix("param.") }
            actions.add(HealAction(name, params))
        }
        return Result(actions, skipped)
    }
}
