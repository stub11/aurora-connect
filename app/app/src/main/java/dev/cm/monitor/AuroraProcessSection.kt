package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val processSurface = Color(AuroraPalette.surface)
private val processOutline = Color(AuroraPalette.outline)
private val processSecondary = Color(AuroraPalette.secondary)
private val processAccent = Color(0xFF34DDF5)

/**
 * Экран процессов роутера: список, сортировка и агрегаты по группам.
 *
 * Данные приходят отдельным запросом к агенту, поэтому экран честно различает
 * «ещё не загружено», «загружается», «ошибка» и «транспорт не умеет».
 */
@Composable
internal fun AuroraProcessSection(
    state: ProcessScreenState,
    onLoad: () -> Unit
) {
    val config = LocalConfiguration.current
    val compact = ProcessScreenSpec.compactRow(config.screenWidthDp, config.fontScale)
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(true) }
    var expanded by rememberSaveable { mutableStateOf(false) }

    val sortKey = ProcessSortKey.values().getOrElse(sortIndex) { ProcessSortKey.CPU }
    val direction = if (descending) ProcessSortDirection.DESC else ProcessSortDirection.ASC
    val sorted = ProcessList.sort(state.entries, sortKey, direction)
    val collapsedRows = ProcessScreenSpec.collapsedRows(compact)
    val visibleRows = if (expanded) sorted.size else minOf(sorted.size, collapsedRows)

    val totalRssKb = ProcessAggregates.totalRssKb(state.entries)
    val memoryShare = ProcessAggregates.memorySharePercent(totalRssKb, state.totalRamKb)
    val d2k = ProcessAggregates.byPrefix(state.entries, state.cpuPercents, "d2k")
    val doq = ProcessAggregates.byPrefix(state.entries, state.cpuPercents, "doq")

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = processSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, processOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraNavIcon(2, true, Modifier.size(20.dp))
                Text("Процессы", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = state.statusLabel(),
                    color = when {
                        state.error != null -> Color(0xFFFF929D)
                        state.hasEntries -> Color(0xFF4DE6A1)
                        else -> processSecondary
                    },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }

            Text(
                text = when {
                    state.fetchedAt != null -> "Замер ${state.fetchedAt} · всего процессов: ${state.entries.size}"
                    else -> "Отдельный запрос к агенту, роутер не нагружается постоянно"
                },
                color = processSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis)

            if (state.hasEntries) {
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProcessSortKey.values().forEachIndexed { index, key ->
                        FilterChip(
                            selected = sortIndex == index,
                            onClick = { sortIndex = index },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription =
                                        "Сортировать по: ${ProcessDisplay.sortLabel(key, false)}"
                                },
                            label = {
                                Text(ProcessDisplay.sortLabel(key, compact),
                                    maxLines = 1, softWrap = false,
                                    style = MaterialTheme.typography.labelSmall)
                            })
                    }
                }
                OutlinedButton(
                    onClick = { descending = !descending },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = "Изменить направление сортировки" },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(ProcessDisplay.directionLabel(direction, compact),
                        maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                HorizontalDivider(color = processOutline)
                Text(
                    "Память процессов: ${ProcessDisplay.rss(totalRssKb)} · " +
                        "доля от RAM: ${ProcessDisplay.share(memoryShare)}",
                    color = Color.White, style = MaterialTheme.typography.bodySmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (d2k.count > 0) {
                    Text(
                        "D2K · ${d2k.count} проц. · ${ProcessDisplay.rss(d2k.rssKb)} · " +
                            "CPU ${ProcessDisplay.cpu(d2k.cpuPercent)}",
                        color = processSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (doq.count > 0) {
                    Text(
                        "DoQ · ${doq.count} проц. · ${ProcessDisplay.rss(doq.rssKb)} · " +
                            "CPU ${ProcessDisplay.cpu(doq.cpuPercent)}",
                        color = processSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = processOutline)
                if (state.needsSecondSample) {
                    Text("Проценты CPU появятся после второго замера.",
                        color = processSecondary,
                        style = MaterialTheme.typography.labelSmall)
                }
                for (entry in sorted.take(visibleRows)) {
                    ProcessRow(entry = entry,
                        percent = state.cpuPercents[entry.pid],
                        compact = compact)
                }
                if (sorted.size > collapsedRows) {
                    TextButton(onClick = { expanded = !expanded },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (expanded) "Свернуть список"
                            else "Показать все (${sorted.size})",
                            maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            when {
                state.error != null -> Text(state.error,
                    color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
                !state.available -> Text(
                    "Процессы отдаёт только агент. Локальный SSH их не читает: " +
                        "подключитесь в режиме «Агент (удалённо)».",
                    color = processSecondary,
                    style = MaterialTheme.typography.bodySmall)
                !state.hasEntries && !state.loading -> Text(
                    "Нет данных: список процессов ещё не запрашивался.",
                    color = processSecondary,
                    style = MaterialTheme.typography.bodySmall)
            }

            if (state.available) {
                OutlinedButton(
                    onClick = onLoad,
                    enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = "Запросить список процессов у агента" },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        when {
                            state.loading -> "Замер…"
                            state.hasEntries -> "Обновить замер"
                            else -> "Загрузить процессы"
                        },
                        maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
            Text("Только чтение: приложение не завершает и не перезапускает процессы.",
                color = processSecondary,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ProcessRow(entry: ProcessEntry, percent: Double?, compact: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(entry.name, color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (compact) "PID ${entry.pid} · ${ProcessDisplay.rss(entry.rssKb)}"
                else "PID ${entry.pid}",
                color = processSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(ProcessDisplay.cpu(percent), color = processAccent,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (!compact) {
                Text(ProcessDisplay.rss(entry.rssKb), color = processSecondary,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}
