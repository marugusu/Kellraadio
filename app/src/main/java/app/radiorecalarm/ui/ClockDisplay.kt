package app.radiorecalarm.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.radiorecalarm.AppConfig
import app.radiorecalarm.ui.theme.KellraadioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ClockDisplayState(
    val timeText: String,
    val dateText: String
)

enum class MainClockSizeTier {
    COMPACT,
    MEDIUM,
    TV
}

object ClockFormatter {
    const val MILLIS_PER_MINUTE = 60_000L
    const val DATE_SKELETON = "EEEdMMM"

    fun millisUntilNextMinute(nowEpochMillis: Long): Long {
        return MILLIS_PER_MINUTE - Math.floorMod(nowEpochMillis, MILLIS_PER_MINUTE)
    }

    fun formatTime(
        dateTime: ZonedDateTime,
        is24Hour: Boolean,
        locale: Locale
    ): String {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        val formatted = DateTimeFormatter.ofPattern(pattern, locale).format(dateTime)
        return formatted
            .replace('\u202F', ' ')
            .replace('\u00A0', ' ')
    }

    fun formatDate(
        dateTime: ZonedDateTime,
        locale: Locale,
        androidDatePattern: String? = null
    ): String {
        val fallbackPattern = resolveFallbackDatePattern(locale)
        val formatted = if (!androidDatePattern.isNullOrBlank()) {
            runCatching {
                DateTimeFormatter.ofPattern(androidDatePattern, locale).format(dateTime)
            }.getOrElse {
                DateTimeFormatter.ofPattern(fallbackPattern, locale).format(dateTime)
            }
        } else {
            DateTimeFormatter.ofPattern(fallbackPattern, locale).format(dateTime)
        }
        return formatted
            .replace('\u202F', ' ')
            .replace('\u00A0', ' ')
    }

    fun format(
        epochMillis: Long,
        zoneId: ZoneId,
        is24Hour: Boolean,
        locale: Locale,
        androidDatePattern: String? = null
    ): ClockDisplayState {
        val dateTime = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return ClockDisplayState(
            timeText = formatTime(dateTime, is24Hour = is24Hour, locale = locale),
            dateText = formatDate(dateTime, locale = locale, androidDatePattern = androidDatePattern)
        )
    }

    internal fun resolveFallbackDatePattern(locale: Locale): String {
        return when (locale.language) {
            "et" -> "EEE, d. MMM"
            "ko" -> "M월 d일 (EEE)"
            "en" -> if (locale.country.equals("US", ignoreCase = true)) "EEE, MMM d" else "EEE, d MMM"
            else -> "EEE, d MMM"
        }
    }
}

fun resolveMainClockSizeTier(
    isTvDevice: Boolean,
    isLandscape: Boolean,
    screenWidthDp: Int,
    screenHeightDp: Int
): MainClockSizeTier {
    return when {
        isTvDevice -> {
            if (screenHeightDp >= AppConfig.UI.Layout.HEIGHT_THRESHOLD_LARGE_LANDSCAPE_DP) {
                MainClockSizeTier.TV
            } else {
                MainClockSizeTier.MEDIUM
            }
        }
        isLandscape && screenHeightDp < AppConfig.UI.Layout.HEIGHT_THRESHOLD_LARGE_LANDSCAPE_DP -> {
            MainClockSizeTier.COMPACT
        }
        minOf(screenWidthDp, screenHeightDp) >= 600 -> MainClockSizeTier.MEDIUM
        else -> MainClockSizeTier.COMPACT
    }
}

fun mainClockBottomSpacing(tier: MainClockSizeTier): Dp {
    return when (tier) {
        MainClockSizeTier.COMPACT -> 8.dp
        MainClockSizeTier.MEDIUM,
        MainClockSizeTier.TV -> 10.dp
    }
}

@Composable
fun rememberClockDisplayState(enabled: Boolean = true): ClockDisplayState {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInspection = LocalInspectionMode.current
    val locale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    var syncGeneration by remember { mutableIntStateOf(0) }
    var clockState by remember(locale) {
        mutableStateOf(
            if (isInspection) {
                ClockFormatter.format(
                    epochMillis = 1767083400000L, // 2025-12-30 08:30 UTC
                    zoneId = ZoneId.of("Europe/Tallinn"),
                    is24Hour = true,
                    locale = locale
                )
            } else {
                readCurrentClockState(context, locale)
            }
        )
    }

    if (!isInspection && enabled && isResumed) {
        DisposableEffect(context, enabled, isResumed, locale) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(recvContext: Context, intent: Intent) {
                    clockState = readCurrentClockState(context, locale)
                    when (intent.action) {
                        Intent.ACTION_TIME_CHANGED,
                        Intent.ACTION_TIMEZONE_CHANGED,
                        Intent.ACTION_DATE_CHANGED -> {
                            syncGeneration++
                        }
                    }
                }
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }

        LaunchedEffect(enabled, isResumed, locale, syncGeneration) {
            while (isActive) {
                clockState = readCurrentClockState(context, locale)
                val waitMs = ClockFormatter.millisUntilNextMinute(System.currentTimeMillis()) + 50L
                delay(waitMs)
            }
        }
    }

    return clockState
}

private fun readCurrentClockState(
    context: Context,
    locale: Locale
): ClockDisplayState {
    val is24Hour = runCatching { DateFormat.is24HourFormat(context) }.getOrDefault(true)
    val androidPattern = runCatching {
        DateFormat.getBestDateTimePattern(locale, ClockFormatter.DATE_SKELETON)
    }.getOrNull()
    return ClockFormatter.format(
        epochMillis = System.currentTimeMillis(),
        zoneId = ZoneId.systemDefault(),
        is24Hour = is24Hour,
        locale = locale,
        androidDatePattern = androidPattern
    )
}

/**
 * Purely informational, non-clickable, non-focusable single-line titanium clock card
 * displayed directly above the Player Info Card in the main view.
 */
@Composable
fun MainClockCard(
    clockState: ClockDisplayState,
    sizeTier: MainClockSizeTier,
    modifier: Modifier = Modifier
) {
    val horizontalPadding = when (sizeTier) {
        MainClockSizeTier.COMPACT -> 12.dp
        MainClockSizeTier.MEDIUM -> 14.dp
        MainClockSizeTier.TV -> 16.dp
    }
    val verticalPadding = when (sizeTier) {
        MainClockSizeTier.COMPACT -> 6.dp
        MainClockSizeTier.MEDIUM -> 8.dp
        MainClockSizeTier.TV -> 10.dp
    }
    val timeFontSize = when (sizeTier) {
        MainClockSizeTier.COMPACT -> 20.sp
        MainClockSizeTier.MEDIUM -> 24.sp
        MainClockSizeTier.TV -> 30.sp
    }
    val timeLineHeight = when (sizeTier) {
        MainClockSizeTier.COMPACT -> 24.sp
        MainClockSizeTier.MEDIUM -> 28.sp
        MainClockSizeTier.TV -> 34.sp
    }
    val timeFontWeight = when (sizeTier) {
        MainClockSizeTier.COMPACT,
        MainClockSizeTier.MEDIUM -> FontWeight.SemiBold
        MainClockSizeTier.TV -> FontWeight.Bold
    }
    val dateFontSize = when (sizeTier) {
        MainClockSizeTier.COMPACT -> 13.sp
        MainClockSizeTier.MEDIUM -> 15.sp
        MainClockSizeTier.TV -> 17.sp
    }
    val dateLineHeight = when (sizeTier) {
        MainClockSizeTier.COMPACT -> 16.sp
        MainClockSizeTier.MEDIUM -> 20.sp
        MainClockSizeTier.TV -> 22.sp
    }

    val cardShape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .semantics(mergeDescendants = true) {}
            .clip(cardShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, cardShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        Color(0xFF0C0E14)
                    )
                )
            )
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = clockState.timeText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = timeFontSize,
                    lineHeight = timeLineHeight,
                    fontWeight = timeFontWeight,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = clockState.dateText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = dateFontSize,
                    lineHeight = dateLineHeight,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(name = "MainClockCard - Compact 24h (ET)", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0C10)
@Composable
private fun MainClockCardCompact24hPreview() {
    KellraadioTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            MainClockCard(
                clockState = ClockDisplayState(timeText = "09:42", dateText = "K, 30. dets"),
                sizeTier = MainClockSizeTier.COMPACT
            )
        }
    }
}

@Preview(name = "MainClockCard - Compact 12h (EN)", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0C10)
@Composable
private fun MainClockCardCompact12hPreview() {
    KellraadioTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            MainClockCard(
                clockState = ClockDisplayState(timeText = "9:42 AM", dateText = "Wed, Dec 30"),
                sizeTier = MainClockSizeTier.COMPACT
            )
        }
    }
}

@Preview(name = "MainClockCard - Medium (Tablet)", widthDp = 420, showBackground = true, backgroundColor = 0xFF0A0C10)
@Composable
private fun MainClockCardMediumPreview() {
    KellraadioTheme {
        Box(modifier = Modifier.padding(12.dp)) {
            MainClockCard(
                clockState = ClockDisplayState(timeText = "14:05", dateText = "K, 30. dets"),
                sizeTier = MainClockSizeTier.MEDIUM
            )
        }
    }
}

@Preview(name = "MainClockCard - TV", widthDp = 460, showBackground = true, backgroundColor = 0xFF0A0C10)
@Composable
private fun MainClockCardTvPreview() {
    KellraadioTheme {
        Box(modifier = Modifier.padding(12.dp)) {
            MainClockCard(
                clockState = ClockDisplayState(timeText = "21:38", dateText = "K, 30. dets"),
                sizeTier = MainClockSizeTier.TV
            )
        }
    }
}
