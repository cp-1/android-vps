package com.karuhundeveloper.androidvps.core

import android.net.TrafficStats
import android.os.StatFs
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

internal const val METRIC_WINDOW_MS = 60_000L

data class MetricFrame(
    val atMs: Long,
    val cpuPercent: Float?,
    val memoryPercent: Float?,
    val storagePercent: Float?,
    val rxRate: Long?,
    val txRate: Long?,
)

data class Metrics(
    val cpuPercent: Float = 0f,
    val history: List<MetricFrame> = emptyList(),
    val cores: Int = 1,
    val processCount: Int = 0,
    val memUsed: Long = 0,
    val memTotal: Long = 0,
    val swapUsed: Long = 0,
    val swapTotal: Long = 0,
    val diskUsed: Long = 0,
    val diskTotal: Long = 0,
    val rxRate: Long = 0,
    val txRate: Long = 0,
    val rxTotal: Long = 0,
    val txTotal: Long = 0,
    val uptimeSeconds: Long = 0,
)

/**
 * Android 10+ denies apps access to /proc/stat, /proc/loadavg and /proc/net/dev.
 * Per-process /proc/<pid>/stat is still readable for our own uid, so CPU is the
 * server's own usage. Network comes from TrafficStats, which needs no permission.
 */
class MetricsSampler(
    private val paths: Paths,
    private val rootPids: () -> List<Int>,
) {

    private val _state = MutableStateFlow(Metrics(cores = Runtime.getRuntime().availableProcessors()))
    val state: StateFlow<Metrics> = _state.asStateFlow()

    private val ticksPerSecond = runCatching { Os.sysconf(OsConstants._SC_CLK_TCK) }
        .getOrNull()?.takeIf { it > 0 }
    private var lastTicks: Map<Int, Long>? = null
    private var lastNet: NetTimes? = null
    private var lastAt: Long? = null
    private val history = ArrayDeque<MetricFrame>()

    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching { sample() }
                delay(1000)
            }
        }
    }

    private fun sample() {
        val now = SystemClock.elapsedRealtime()
        val elapsed = lastAt?.let { (now - it) / 1000.0 }?.takeIf { it > 0 && it <= METRIC_WINDOW_MS / 1000.0 }

        val pids = Proc.trees(rootPids())
        val stats = pids.mapNotNull { pid -> Proc.statTicks(pid)?.let { pid to it } }.toMap()
        // Only compare the same process in adjacent samples; a new PID's lifetime is not usage in this interval.
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cpuPercent = elapsed?.let { seconds ->
            when {
                pids.isEmpty() -> 0f
                else -> lastTicks?.let { before ->
                    val deltas = stats.mapNotNull { (pid, ticks) ->
                        before[pid]?.let { ticks - it }?.takeIf { it >= 0 }
                    }
                    val clock = ticksPerSecond
                    if (deltas.isEmpty() || clock == null) null
                    else (100.0 * deltas.sum() / (seconds * cores * clock)).toFloat().coerceIn(0f, 100f)
                }
            }
        }

        val mem = readMem()
        val memTotal = mem?.total ?: 0L
        val memUsed = (memTotal - (mem?.available ?: 0L)).coerceIn(0L, memTotal)
        val net = readNet()
        val rxRate = bytesPerSecond(net?.rx, lastNet?.rx, elapsed)
        val txRate = bytesPerSecond(net?.tx, lastNet?.tx, elapsed)

        val storage = runCatching { StatFs(paths.files.path) }.getOrNull()
        val total = storage?.totalBytes ?: 0L
        val available = storage?.availableBytes ?: 0L
        val diskUsed = (total - available).coerceIn(0L, total)
        lastTicks = stats
        lastNet = net
        lastAt = now

        history.addLast(MetricFrame(now, cpuPercent, percent(memUsed, memTotal),
            percent(diskUsed, total), rxRate, txRate))
        val cutoff = now - METRIC_WINDOW_MS
        while (history.size > 61 || (history.firstOrNull()?.atMs ?: now) < cutoff) history.removeFirst()

        _state.value = Metrics(
            cpuPercent = cpuPercent ?: 0f,
            history = history.toList(),
            cores = cores,
            processCount = pids.size,
            memUsed = memUsed,
            memTotal = memTotal,
            swapUsed = (mem?.swapTotal ?: 0L) - (mem?.swapFree ?: 0L),
            swapTotal = mem?.swapTotal ?: 0L,
            diskUsed = diskUsed,
            diskTotal = total,
            rxRate = rxRate ?: 0L,
            txRate = txRate ?: 0L,
            rxTotal = net?.rx ?: 0L,
            txTotal = net?.tx ?: 0L,
            uptimeSeconds = SystemClock.elapsedRealtime() / 1000,
        )
    }

    private fun percent(used: Long, total: Long): Float? =
        if (total <= 0) null else (100.0 * used / total).toFloat().coerceIn(0f, 100f)

    private fun bytesPerSecond(current: Long?, previous: Long?, seconds: Double?): Long? {
        if (current == null || previous == null || seconds == null || current < previous) return null
        return ((current - previous) / seconds).toLong()
    }

    private data class MemInfo(val total: Long, val available: Long, val swapTotal: Long, val swapFree: Long)

    private fun readMem(): MemInfo? = runCatching {
        val values = HashMap<String, Long>()
        File("/proc/meminfo").forEachLine { line ->
            val parts = line.split(':')
            if (parts.size == 2) {
                val value = parts[1].trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull()
                if (value != null) values[parts[0]] = value * 1024
            }
        }
        val total = values["MemTotal"]?.takeIf { it > 0 } ?: return@runCatching null
        val available = values["MemAvailable"]?.takeIf { it in 0L..total } ?: return@runCatching null
        MemInfo(
            total = total,
            available = available,
            swapTotal = values["SwapTotal"] ?: 0L,
            swapFree = values["SwapFree"] ?: 0L,
        )
    }.getOrNull()

    private data class NetTimes(val rx: Long, val tx: Long)

    private fun readNet(): NetTimes? {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (rx < 0 || tx < 0) return null
        return NetTimes(rx, tx)
    }
}
