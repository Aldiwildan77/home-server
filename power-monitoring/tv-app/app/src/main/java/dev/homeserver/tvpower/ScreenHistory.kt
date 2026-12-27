package dev.homeserver.tvpower

const val MINUTE = 60_000L

data class ScreenEvent(val atMillis: Long, val on: Boolean)

data class Sample(val atMillis: Long, val on: Boolean)

fun stateAt(events: List<ScreenEvent>, at: Long, onNow: Boolean): Boolean =
    stateSetByPreviousEvent(events, at) ?: stateEndedByNextEvent(events, at) ?: onNow

private fun stateSetByPreviousEvent(events: List<ScreenEvent>, at: Long): Boolean? =
    events.lastOrNull { it.atMillis <= at }?.on

private fun stateEndedByNextEvent(events: List<ScreenEvent>, at: Long): Boolean? =
    events.firstOrNull { it.atMillis > at }?.on?.not()

fun minuteSamples(
    events: List<ScreenEvent>,
    fromExclusive: Long,
    toInclusive: Long,
    onNow: Boolean,
): List<Sample> =
    ((fromExclusive / MINUTE + 1) * MINUTE..toInclusive step MINUTE)
        .map { Sample(it, stateAt(events, it, onNow)) }

fun toOtlpJson(samples: List<Sample>, device: String): String {
    val attributes = """[{"key":"device","value":{"stringValue":"$device"}}]"""
    val points = samples.joinToString(",") {
        """{"timeUnixNano":"${it.atMillis}000000","asDouble":${if (it.on) 1 else 0},"attributes":$attributes}"""
    }
    val metric = """{"name":"tv_screen_on","gauge":{"dataPoints":[$points]}}"""
    val resource = """{"attributes":[{"key":"service.name","value":{"stringValue":"tv"}}]}"""
    return """{"resourceMetrics":[{"resource":$resource,"scopeMetrics":[{"metrics":[$metric]}]}]}"""
}
