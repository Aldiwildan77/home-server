package dev.homeserver.tvpower

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

class PushJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        thread { jobFinished(params, !pushedOrNothingToRetry()) }
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    private fun pushedOrNothingToRetry(): Boolean = synchronized(LOCK) {
        val settings = Settings(this)
        val problem = when {
            settings.url.isEmpty() -> "Server belum diatur"
            !hasUsageAccess(this) -> "Izin baca riwayat pemakaian belum diberikan"
            else -> null
        }
        if (problem != null) {
            settings.lastError = problem
            return true
        }

        val now = System.currentTimeMillis()
        val events = readScreenEvents(this, now)
        val oldestKnownTime = events.firstOrNull()?.atMillis ?: (now - MINUTE)
        val start = if (settings.sentUntil > 0) settings.sentUntil else oldestKnownTime
        val samples = minuteSamples(events, maxOf(start, now - HISTORY), now, isScreenOn(this))
        if (samples.isEmpty()) return true

        try {
            post(settings, toOtlpJson(samples, settings.device))
        } catch (e: IOException) {
            settings.lastError = "Gagal mengirim: ${e.message ?: e.javaClass.simpleName}"
            return false
        }
        settings.sentUntil = samples.last().atMillis
        settings.lastError = null
        return true
    }

    private fun post(settings: Settings, body: String) {
        val connection = URL(settings.url + "/api/v1/otlp/v1/metrics").openConnection() as HttpsURLConnection
        try {
            connection.sslSocketFactory = ClientTls.socketFactory(settings.ca)
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode !in 200..299) throw IOException("server menjawab ${connection.responseCode}")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val EVERY_15_MINUTES = 1
        private const val NOW = 2
        private val LOCK = Any()

        private fun job(context: Context, id: Int) =
            JobInfo.Builder(id, ComponentName(context, PushJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(EVERY_15_MINUTES) == null) {
                scheduler.schedule(job(context, EVERY_15_MINUTES).setPeriodic(15 * MINUTE).setPersisted(true).build())
            }
        }

        fun runNow(context: Context) {
            context.getSystemService(JobScheduler::class.java).schedule(job(context, NOW).build())
        }
    }
}
