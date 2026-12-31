package app.antidoomscrolling.ui.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.application.engine.Snapshot
import app.antidoomscrolling.ui.JournalEntry
import app.antidoomscrolling.ui.R

@Composable
fun JournalScreen(
    snapshot: Snapshot? = null,
    journalEntries: List<JournalEntry> = emptyList(),
    appLabels: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.journal_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (snapshot != null) {
            val modeLabel = formatMode(snapshot.enforcementMode.toString())
            val timeLabel = formatTimeStatus(snapshot.timeStatus.toString())
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.journal_day_format, snapshot.dayId.value),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.journal_processed_format, snapshot.processedEvents),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.journal_mode_format, modeLabel),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.journal_time_status_format, timeLabel),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (journalEntries.isEmpty()) {
            Text(
                text = stringResource(R.string.journal_empty),
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = journalEntries, key = { it.id }) { entry ->
                    val (title, detail) = formatJournalEntry(entry, appLabels)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (detail.isNotBlank()) {
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatMode(raw: String): String = when {
    raw.contains("FULL", ignoreCase = true) -> stringResource(R.string.journal_mode_full)
    raw.contains("DEGRADED", ignoreCase = true) -> stringResource(R.string.journal_mode_degraded)
    raw.contains("FAIL", ignoreCase = true) -> stringResource(R.string.journal_mode_failsafe)
    else -> raw
}

@Composable
private fun formatTimeStatus(raw: String): String = when {
    raw.contains("Untrusted", ignoreCase = true) -> stringResource(R.string.journal_time_untrusted)
    raw.contains("Trusted", ignoreCase = true) -> stringResource(R.string.journal_time_trusted)
    else -> raw
}

@Composable
private fun formatJournalEntry(
    entry: JournalEntry,
    appLabels: Map<String, String>,
): Pair<String, String> {
    val payload = entry.payloadSummary
    return when (entry.eventType) {
        "LimitReached" -> stringResource(R.string.journal_ev_limit_reached) to ""
        "LimitWarning5m" -> stringResource(R.string.journal_ev_limit_warning_5m) to ""
        "LimitWarning1m" -> stringResource(R.string.journal_ev_limit_warning_1m) to ""
        "DayRolled" -> {
            val prev = extractJsonString(payload, "previousDay")
            val next = extractJsonString(payload, "newDay")
            val detail = if (!prev.isNullOrBlank() && !next.isNullOrBlank()) {
                stringResource(R.string.journal_ev_day_rolled_detail, prev, next)
            } else {
                ""
            }
            stringResource(R.string.journal_ev_day_rolled) to detail
        }
        "GuardDegraded" -> {
            val reasons = formatReasons(payload)
            stringResource(R.string.journal_ev_guard_degraded) to reasons
        }
        "GuardRecovered" -> stringResource(R.string.journal_ev_guard_recovered) to ""
        "UnlockRequested" -> stringResource(R.string.journal_ev_unlock_started) to ""
        "UnlockReady" -> stringResource(R.string.journal_ev_unlock_ready) to ""
        "UnlockCancelled" -> stringResource(R.string.journal_ev_unlock_cancelled) to ""
        "UnlockExpired" -> stringResource(R.string.journal_ev_unlock_expired) to ""
        "UnlockRejected" -> {
            val reason = formatRejectReason(extractJsonString(payload, "reason").orEmpty())
            stringResource(R.string.journal_ev_unlock_rejected) to reason
        }
        "WindowOpenedTimer" -> stringResource(R.string.journal_ev_window_opened_timer) to ""
        "WindowOpenedPartner" -> stringResource(R.string.journal_ev_window_opened_partner) to ""
        "WindowClosed" -> stringResource(R.string.journal_ev_window_closed) to ""
        "PartnerKeyBound" -> stringResource(R.string.journal_ev_partner_bound) to ""
        "OnboardingCompleted" -> stringResource(R.string.journal_ev_onboarding_completed) to ""
        "TimeJumpIgnored" -> {
            val dir = extractJsonString(payload, "direction").orEmpty()
            val detail = when (dir) {
                "FORWARD" -> stringResource(R.string.journal_ev_time_jump_forward)
                "BACKWARD" -> stringResource(R.string.journal_ev_time_jump_backward)
                else -> ""
            }
            stringResource(R.string.journal_ev_time_jump_ignored) to detail
        }
        "AnomalyLongSession" -> {
            val durationMs = extractJsonValue(payload, "durationMs")?.toLongOrNull()
            val detail = if (durationMs != null && durationMs > 0L) {
                stringResource(R.string.journal_ev_anomaly_long_session_detail, (durationMs / 60_000L).toInt())
            } else {
                ""
            }
            stringResource(R.string.journal_ev_anomaly_long_session) to detail
        }
        "EngineFault" -> {
            val kind = extractJsonString(payload, "kind").orEmpty()
            val detail = when (kind) {
                "REDUCER_EXCEPTION" -> stringResource(R.string.journal_ev_engine_fault_reducer)
                "COMMIT_FAILED" -> stringResource(R.string.journal_ev_engine_fault_commit)
                else -> ""
            }
            stringResource(R.string.journal_ev_engine_fault) to detail
        }
        "StoreRecovered" -> stringResource(R.string.journal_ev_store_recovered) to ""
        "pool_app_updated" -> {
            val pkg = extractJsonString(payload, "package").orEmpty()
            val pooled = extractJsonBoolean(payload, "pooled")
            val title = when (pooled) {
                true -> stringResource(R.string.journal_ev_pool_added)
                false -> stringResource(R.string.journal_ev_pool_removed)
                null -> stringResource(R.string.journal_ev_pool_updated)
            }
            title to (appLabels[pkg] ?: pkg)
        }
        "pool_app_auto_added" -> {
            val pkg = extractJsonString(payload, "package").orEmpty()
            stringResource(R.string.journal_ev_pool_auto_added) to (appLabels[pkg] ?: pkg)
        }
        "settings_tamper_attempt" -> {
            val kind = formatKind(extractJsonString(payload, "kind").orEmpty())
            stringResource(R.string.journal_ev_tamper) to kind
        }
        "apps_blocked" -> {
            val reasons = formatReasons(payload)
            stringResource(R.string.journal_ev_apps_blocked) to reasons
        }
        "apps_unblocked" -> stringResource(R.string.journal_ev_apps_unblocked) to ""
        "ConfigChanged" -> {
            val kind = formatKind(extractJsonString(payload, "kind").orEmpty())
            stringResource(R.string.journal_ev_config_changed) to kind
        }
        "limit_increase_blocked" -> {
            val from = extractJsonValue(payload, "currentMinutes") ?: "?"
            val to = extractJsonValue(payload, "requestedMinutes") ?: "?"
            stringResource(R.string.journal_ev_limit_increase_blocked) to
                stringResource(R.string.journal_ev_limit_increase_detail, from, to)
        }
        "partner_bound" -> stringResource(R.string.journal_ev_partner_bound) to ""
        "partner_req_received" -> stringResource(R.string.journal_ev_partner_req_received) to ""
        "partner_ack_signed" -> stringResource(R.string.journal_ev_partner_ack_signed) to ""
        "partner_ack_rejected" -> {
            val reason = formatRejectReason(extractJsonString(payload, "reason").orEmpty())
            stringResource(R.string.journal_ev_partner_ack_rejected) to reason
        }
        "access_window_opened" -> {
            val sourceRaw = extractJsonString(payload, "source").orEmpty()
            val sourceLabel = when (sourceRaw) {
                "TIMER" -> stringResource(R.string.unlock_source_timer)
                "PARTNER" -> stringResource(R.string.unlock_source_partner)
                else -> sourceRaw
            }
            stringResource(R.string.journal_ev_window_opened) to
                if (sourceLabel.isNotBlank()) {
                    stringResource(R.string.journal_ev_window_opened_detail, sourceLabel)
                } else {
                    ""
                }
        }
        "unlock_request_started" -> stringResource(R.string.journal_ev_unlock_started) to ""
        "unlock_request_cancelled" -> stringResource(R.string.journal_ev_unlock_cancelled) to ""
        "package_added" -> {
            val pkg = extractJsonString(payload, "package").orEmpty()
            stringResource(R.string.journal_ev_package_added) to (appLabels[pkg] ?: pkg)
        }
        "onboarding_completed" -> stringResource(R.string.journal_ev_onboarding_completed) to ""
        else -> {
            val cleanTitle = entry.eventType.replace('_', ' ')
            cleanTitle to ""
        }
    }
}

@Composable
private fun formatKind(kind: String): String = when (kind) {
    "ACCESSIBILITY_SETTINGS" -> stringResource(R.string.journal_kind_accessibility)
    "DEVICE_ADMIN" -> stringResource(R.string.journal_kind_device_admin)
    "APP_INFO" -> stringResource(R.string.journal_kind_app_info)
    "LIMIT_DECREASED" -> stringResource(R.string.journal_kind_limit_decreased)
    "LIMIT_INCREASED" -> stringResource(R.string.journal_kind_limit_increased)
    "APP_ADDED" -> stringResource(R.string.journal_kind_app_added)
    "APP_ADDED_AUTO_ALIAS" -> stringResource(R.string.journal_kind_app_added_auto)
    "APP_REMOVED" -> stringResource(R.string.journal_kind_app_removed)
    "PARTNER_KEY_CHANGED" -> stringResource(R.string.journal_kind_partner_key_changed)
    else -> kind.replace('_', ' ')
}

@Composable
private fun formatRejectReason(reason: String): String = when (reason) {
    "FORMAT" -> stringResource(R.string.journal_reject_format)
    "NO_ACTIVE_CHALLENGE" -> stringResource(R.string.journal_reject_no_challenge)
    "EXPIRED" -> stringResource(R.string.journal_reject_expired)
    "REPLAY" -> stringResource(R.string.journal_reject_replay)
    "SIGNATURE" -> stringResource(R.string.journal_reject_signature)
    else -> reason.replace('_', ' ')
}

@Composable
private fun formatReasons(payload: String): String {
    val items = mutableListOf<String>()
    if (payload.contains("USAGE_STATS_REVOKED")) items.add(stringResource(R.string.journal_reason_usage_stats))
    if (payload.contains("ACCESSIBILITY_OFF")) items.add(stringResource(R.string.journal_reason_accessibility))
    if (payload.contains("OVERLAY_REVOKED")) items.add(stringResource(R.string.journal_reason_overlay))
    if (payload.contains("DEVICE_ADMIN_OFF")) items.add(stringResource(R.string.journal_reason_device_admin))
    if (payload.contains("BATTERY_OPTIMIZATION_ON")) items.add(stringResource(R.string.journal_reason_battery))
    if (payload.contains("LIMIT_REACHED", ignoreCase = true) || payload.contains("DailyLimitReached")) {
        items.add(stringResource(R.string.journal_reason_limit_reached))
    }
    if (payload.contains("TimeUntrusted")) items.add(stringResource(R.string.journal_reason_time_untrusted))
    if (payload.contains("Tamper")) items.add(stringResource(R.string.journal_reason_tamper))
    return items.joinToString(", ")
}

private fun extractJsonString(json: String, key: String): String? {
    val regex = Regex(""""$key"\s*:\s*"([^"]*)"""")
    return regex.find(json)?.groupValues?.getOrNull(1)
}

private fun extractJsonBoolean(json: String, key: String): Boolean? {
    val regex = Regex(""""$key"\s*:\s*(true|false)""")
    return regex.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()
}

private fun extractJsonValue(json: String, key: String): String? {
    val regex = Regex(""""$key"\s*:\s*([0-9]+)""")
    return regex.find(json)?.groupValues?.getOrNull(1)
}
