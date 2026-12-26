package com.dessalines.thumbkey.updates

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dessalines.thumbkey.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.random.Random

private const val PREFS = "keywi_release_led"
private const val CHECK_INTERVAL = 6 * 60 * 60 * 1000L
private const val RETRY_INTERVAL = 15 * 60 * 1000L
private const val GITHUB_RELEASES = "https://github.com/BirdMachine/Keywi/releases/latest"
private const val GITHUB_API = "https://api.github.com/repos/BirdMachine/Keywi/releases/latest"

internal data class LedSettings(
    val enabled: Boolean = false,
    val source: ReleaseSource = ReleaseSource.GITHUB,
    val color: String = "49DB86",
    val dismissedVersion: Int = -1,
)

internal fun releaseLedPrefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

internal fun loadLedSettings(context: Context): LedSettings {
    val prefs = releaseLedPrefs(context)
    val source = runCatching { ReleaseSource.valueOf(prefs.getString("source", "GITHUB")!!) }
        .getOrDefault(ReleaseSource.GITHUB)
    return LedSettings(
        enabled = prefs.getBoolean("enabled", false),
        source = source,
        color = prefs.getString("color", "49DB86") ?: "49DB86",
        dismissedVersion = prefs.getInt("dismissed_${source.name}", -1),
    )
}

@Composable
internal fun rememberLedSettings(context: Context): LedSettings {
    var settings by remember(context) { mutableStateOf(loadLedSettings(context)) }
    DisposableEffect(context) {
        val prefs = releaseLedPrefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            settings = loadLedSettings(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return settings
}

private object ReleaseChecks {
    private data class Checked(val status: ReleaseStatus, val time: Long)
    private val checked = mutableMapOf<ReleaseSource, Checked>()
    private val checkMutex = Mutex()

    fun cached(source: ReleaseSource): ReleaseStatus? = checked[source]?.let {
        val age = SystemClock.elapsedRealtime() - it.time
        val ttl = if (it.status == ReleaseStatus.Unknown) RETRY_INTERVAL else CHECK_INTERVAL
        it.status.takeIf { age in 0 until ttl }
    }

    suspend fun refresh(context: Context, source: ReleaseSource): ReleaseStatus = checkMutex.withLock {
        cached(source)?.let { return@withLock it }
        val status = when (source) {
            ReleaseSource.GITHUB -> withContext(Dispatchers.IO) { checkGithub() }
            ReleaseSource.PLAY -> checkPlay(context.applicationContext)
        }
        checked[source] = Checked(status, SystemClock.elapsedRealtime())
        status
    }

    private fun checkGithub(): ReleaseStatus = runCatching {
        val connection = URL(GITHUB_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Keywi release checker")
            if (connection.responseCode != 200) return ReleaseStatus.Unknown
            val payload = connection.inputStream.bufferedReader().use { reader ->
                val result = StringBuilder()
                val chars = CharArray(4096)
                while (true) {
                    val n = reader.read(chars)
                    if (n < 0) break
                    if (result.length + n > 512_000) return ReleaseStatus.Unknown
                    result.append(chars, 0, n)
                }
                result.toString()
            }
            githubReleaseStatus(payload, BuildConfig.VERSION_CODE)
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(ReleaseStatus.Unknown)

    @Suppress("DEPRECATION")
    private suspend fun checkPlay(context: Context): ReleaseStatus {
        val installer = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()
        if (installer != "com.android.vending") return ReleaseStatus.Unknown
        return withTimeoutOrNull(8000L) {
            suspendCancellableCoroutine { continuation ->
                try {
                    AppUpdateManagerFactory.create(context).appUpdateInfo
                        .addOnSuccessListener { info ->
                            val status = when (info.updateAvailability()) {
                                UpdateAvailability.UPDATE_NOT_AVAILABLE -> ReleaseStatus.Current
                                UpdateAvailability.UPDATE_AVAILABLE,
                                UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                                    val code = info.availableVersionCode()
                                    if (code > BuildConfig.VERSION_CODE) ReleaseStatus.Available(code) else ReleaseStatus.Unknown
                                }
                                else -> ReleaseStatus.Unknown
                            }
                            if (continuation.isActive) continuation.resume(status)
                        }
                        .addOnFailureListener {
                            if (continuation.isActive) continuation.resume(ReleaseStatus.Unknown)
                        }
                        .addOnCanceledListener {
                            if (continuation.isActive) continuation.resume(ReleaseStatus.Unknown)
                        }
                } catch (_: Exception) {
                    if (continuation.isActive) continuation.resume(ReleaseStatus.Unknown)
                }
            }
        } ?: ReleaseStatus.Unknown
    }
}

private fun openRelease(context: Context, source: ReleaseSource) {
    fun open(url: String): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    when (source) {
        ReleaseSource.GITHUB -> open(GITHUB_RELEASES)
        ReleaseSource.PLAY -> if (!open("market://details?id=${context.packageName}")) {
            open("https://play.google.com/store/apps/details?id=${context.packageName}")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ReleaseLed(inHeader: Boolean = false) {
    val context = LocalContext.current
    val settings = rememberLedSettings(context)
    if (!settings.enabled) return
    var status by remember(settings.source) { mutableStateOf(ReleaseChecks.cached(settings.source) ?: ReleaseStatus.Unknown) }
    var armed by remember(settings.source, status, settings.dismissedVersion) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val tooltip = rememberTooltipState()
    LaunchedEffect(settings.source) {
        while (true) {
            status = ReleaseChecks.refresh(context, settings.source)
            delay(if (status == ReleaseStatus.Unknown) RETRY_INTERVAL else CHECK_INTERVAL)
        }
    }
    LaunchedEffect(armed) {
        if (armed) {
            delay(8000)
            armed = false
        }
    }
    val active = status.visible(settings.dismissedVersion)
    val color = remember(settings.color, status) {
        if (settings.color == "random") {
            Color.hsv(Random(status.hashCode() xor settings.source.hashCode()).nextFloat() * 360f, .72f, 1f)
        } else {
            runCatching { Color(android.graphics.Color.parseColor("#${settings.color}")) }.getOrDefault(Color(0xFF49DB86))
        }
    }
    val caption = status.caption(settings.dismissedVersion)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(caption) } },
        state = tooltip,
        focusable = false,
        enableUserInput = false,
    ) {
        Box(
            modifier = Modifier.width(if (inHeader) 48.dp else 34.dp).size(height = if (inHeader) 36.dp else 34.dp, width = if (inHeader) 48.dp else 34.dp)
                .testTag("release_led")
                .semantics { contentDescription = caption }
                .combinedClickable(
                    onClick = {
                        if (active && armed) {
                            armed = false
                            openRelease(context, settings.source)
                        } else {
                            armed = active
                            scope.launch { tooltip.show() }
                        }
                    },
                    onLongClick = {
                        val current = status as? ReleaseStatus.Available
                        if (active && current != null) {
                            releaseLedPrefs(context).edit().putInt("dismissed_${settings.source.name}", current.versionCode).apply()
                            armed = false
                        }
                        scope.launch { tooltip.show() }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val seam = MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(if (inHeader) 20.dp else 16.dp)) {
                val r = size.minDimension / 2f
                if (active) {
                    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .48f), color.copy(alpha = 0f)), center, r))
                }
                drawCircle(
                    Brush.linearGradient(listOf(seam.copy(alpha = .48f), Color(0xFF17141C), seam.copy(alpha = .25f))),
                    radius = r * .62f,
                )
                drawCircle(
                    Color(0xFF101016),
                    radius = r * .51f,
                )
                drawCircle(
                    Brush.radialGradient(
                        if (active) listOf(Color.White.copy(alpha = .92f), color, color.copy(alpha = .35f))
                        else listOf(seam.copy(alpha = .34f), Color(0xFF302B37), Color(0xFF15121A)),
                        center = center - Offset(r * .12f, r * .16f),
                        radius = r * .64f,
                    ),
                    radius = r * .43f,
                )
                drawOval(
                    Color.White.copy(alpha = if (active) .8f else .32f),
                    topLeft = center - Offset(r * .29f, r * .28f),
                    size = androidx.compose.ui.geometry.Size(r * .35f, r * .15f),
                )
            }
        }
    }
}
