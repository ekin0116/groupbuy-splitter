package com.groupbuy.splitter

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var themeSettings by remember { mutableStateOf(loadThemeSettings(this@MainActivity)) }
            GroupBuyTheme(settings = themeSettings) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GroupBuyApp(
                        themeSettings = themeSettings,
                        onUpdateTheme = { next ->
                            themeSettings = next
                            saveThemeSettings(this@MainActivity, next)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun GroupBuyApp(
    themeSettings: ThemeSettings = ThemeSettings(),
    onUpdateTheme: (ThemeSettings) -> Unit = {}
) {

    val context = LocalContext.current
    val store = remember { AppStore(context) }

    var lang by remember { mutableStateOf(store.loadLang()) }
    var currency by remember { mutableStateOf(store.loadCurrency()) }
    var exportFormat by remember { mutableStateOf(store.loadExportFormat()) }
    var roster by remember { mutableStateOf(store.loadRoster()) }
    var groups by remember { mutableStateOf(store.loadGroups()) }
    var customPresets by remember { mutableStateOf(store.loadStringList("custom_presets")) }
    var hiddenPresets by remember { mutableStateOf(store.loadStringList("hidden_presets").toSet()) }
    var savedTrips by remember { mutableStateOf(store.loadTrips()) }

    var activeBuyerIds by remember {
        mutableStateOf(
            groups.firstOrNull()?.memberIds?.filter { id -> roster.any { it.id == id } }
                ?.ifEmpty { roster.take(3).map { it.id } }
                ?: roster.take(3).map { it.id }
        )
    }
    val activePeople = remember(roster, activeBuyerIds) { roster.filter { it.id in activeBuyerIds } }

    var items by remember { mutableStateOf<List<LineItem>>(emptyList()) }
    var adjustments by remember { mutableStateOf<List<TripAdjustment>>(emptyList()) }
    var tripDateTime by remember { mutableStateOf(todayDateStamp()) }

    var trackPaid by remember { mutableStateOf(store.loadTrackPaid()) }
    var paidStatus by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var trackFronter by remember { mutableStateOf(store.loadTrackFronter()) }
    var fronterPersonId by remember { mutableStateOf<String?>(activeBuyerIds.firstOrNull()) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewTripDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val zh = lang == AppLang.ZH
    var showThemeDialog by remember { mutableStateOf(false) }
    if (showThemeDialog) {
        ThemePickerDialog(
            zh = zh,
            settings = themeSettings,
            onUpdate = onUpdateTheme,
            onDismiss = { showThemeDialog = false }
        )
    }
    var tabStyle by remember { mutableStateOf(loadTabStyle(context)) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    if (showSettingsDialog) {
        SettingsDialog(
            zh = zh,
            currency = currency,
            onSelectCurrency = { sym ->
                currency = sym
                store.saveCurrency(sym)
            },
            themeSettings = themeSettings,
            onToggleLang = {
                val next = if (lang == AppLang.EN) AppLang.ZH else AppLang.EN
                lang = next
                store.saveLang(next)
            },
            onOpenTheme = {
                showSettingsDialog = false
                showThemeDialog = true
            },
            tabStyle = tabStyle,
            onSelectTabStyle = { style ->
                tabStyle = style
                saveTabStyle(context, style)
            },
            onDismiss = { showSettingsDialog = false }
        )
    }
    val wordTabLabels = if (zh) listOf("成员", "价格", "分摊", "账单")
    else listOf("People", "Prices", "Split", "Reports")
    val iconTabLabels = listOf("👥", "🏷", "÷", "🧾")
    val visiblePresets = remember(customPresets, hiddenPresets) {
        (DEFAULT_ITEM_PRESETS + customPresets).distinct().filterNot { it in hiddenPresets }
    }
    val tripGrandTotal = items.sumOf { it.totalAmount.toDoubleOrNull() ?: 0.0 } +
        adjustments.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }

    if (showNewTripDialog) {
        AlertDialog(
            onDismissRequest = { showNewTripDialog = false },
            title = { Text(if (zh) "开始新拼单？" else "Start a new trip?") },
            text = {
                Text(
                    if (zh) "将清空当前商品、分摊和费用，但保留常用成员、分组和设置。"
                    else "Clears current items, shares, and fees while keeping your roster, usual groupings, and settings."
                )
            },
            confirmButton = {
                Button(onClick = {
                    items = emptyList()
                    adjustments = emptyList()
                    paidStatus = emptyMap()
                    tripDateTime = todayDateStamp()
                    selectedTab = 0
                    showNewTripDialog = false
                }) { Text(if (zh) "确认重置" else "Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showNewTripDialog = false }) { Text(if (zh) "取消" else "Cancel") }
            }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text(if (zh) "历史拼单记录" else "Saved Trips") },
            text = {
                if (savedTrips.isEmpty()) {
                    Text(if (zh) "暂无已保存记录" else "No saved trips yet.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedTrips, key = { it.id }) { trip ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(normalizeDateOnly(trip.dateTime), fontWeight = FontWeight.Bold)
                                        Text("${trip.items.size} items • ${trip.activeBuyerIds.size} buyers", style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(onClick = {
                                        tripDateTime = normalizeDateOnly(trip.dateTime)
                                        currency = trip.currency
                                        store.saveCurrency(trip.currency)
                                        activeBuyerIds = trip.activeBuyerIds
                                        items = trip.items
                                        adjustments = trip.adjustments
                                        trackPaid = trip.trackPaid
                                        paidStatus = trip.paidStatus
                                        trackFronter = trip.trackFronter
                                        fronterPersonId = trip.fronterPersonId
                                        selectedTab = 3
                                        showHistoryDialog = false
                                    }) { Text(if (zh) "打开" else "Load") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text(if (zh) "关闭" else "Close") }
            }
        )
    }

    val renderStep: @Composable (Int) -> Unit = { step ->
        when (step) {
            0 -> PeopleStep(
                zh = zh, roster = roster, activeBuyerIds = activeBuyerIds, groups = groups,
                onToggleBuyer = { id ->
                    activeBuyerIds = if (id in activeBuyerIds) {
                        if (activeBuyerIds.size > 1) activeBuyerIds - id else activeBuyerIds
                    } else activeBuyerIds + id
                },
                onAddPerson = { name ->
                    val p = Person(name = name)
                    roster = roster + p
                    activeBuyerIds = activeBuyerIds + p.id
                    store.saveRoster(roster)
                },
                onApplyGroup = { g ->
                    val valid = g.memberIds.filter { id -> roster.any { it.id == id } }
                    if (valid.isNotEmpty()) activeBuyerIds = valid
                },
                onSaveCurrentGroup = { label ->
                    val title = label.ifBlank { activePeople.joinToString(" + ") { it.name } }
                    groups = groups + BuyerGroup(label = title, memberIds = activeBuyerIds)
                    store.saveGroups(groups)
                },
                onDeleteGroup = { id -> groups = groups.filterNot { it.id == id }; store.saveGroups(groups) },
                onNext = { selectedTab = 1 }
            )
            1 -> PricesStep(
                zh = zh, currency = currency, presets = visiblePresets, items = items, adjustments = adjustments,
                onAddItem = { name, unit, savePreset ->
                    items = items + LineItem(name = name, unit = unit.ifBlank { "kg" }, selectedBuyerIds = activeBuyerIds.toSet())
                    if (savePreset && name !in DEFAULT_ITEM_PRESETS && name !in customPresets) {
                        customPresets = customPresets + name
                        store.saveStringList("custom_presets", customPresets)
                    }
                    if (name in hiddenPresets) {
                        hiddenPresets = hiddenPresets - name
                        store.saveStringList("hidden_presets", hiddenPresets.toList())
                    }
                },
                onHidePreset = { p ->
                    hiddenPresets = hiddenPresets + p
                    store.saveStringList("hidden_presets", hiddenPresets.toList())
                },
                onUpdateItem = { u -> items = items.map { if (it.id == u.id) u else it } },
                onDeleteItem = { id -> items = items.filterNot { it.id == id } },
                onAddAdjustment = { lbl, amt, mode -> adjustments = adjustments + TripAdjustment(label = lbl, amount = amt, mode = mode) },
                onDeleteAdjustment = { id -> adjustments = adjustments.filterNot { it.id == id } },
                onNext = { selectedTab = 2 }
            )
            2 -> SplitStep(
                zh = zh, currency = currency, activePeople = activePeople, items = items,
                onUpdateItem = { u -> items = items.map { if (it.id == u.id) u else it } },
                onNext = { selectedTab = 3 }
            )
            else -> ReportsStep(
                zh = zh, currency = currency, exportFormat = exportFormat,
                onSelectExportFormat = { exportFormat = it; store.saveExportFormat(it) },
                tripDateTime = tripDateTime, onDateTimeChange = { tripDateTime = normalizeDateOnly(it) },
                trackPaid = trackPaid, onTrackPaidChange = { trackPaid = it; store.saveTrackPaid(it) },
                paidStatus = paidStatus, onTogglePaid = { id -> paidStatus = paidStatus + (id to !(paidStatus[id] ?: false)) },
                trackFronter = trackFronter, onTrackFronterChange = { trackFronter = it; store.saveTrackFronter(it) },
                fronterPersonId = fronterPersonId, onSelectFronter = { fronterPersonId = it },
                roster = roster, activePeople = activePeople, items = items, adjustments = adjustments
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (zh) "拼单分账助手" else "Group Buy Splitter", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("$currency${fmt2(tripGrandTotal)} • ${activePeople.size} ${if (zh) "人" else "people"} • ${items.size} ${if (zh) "项" else "items"}", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    onClick = { showSettingsDialog = true }
                ) { Text(if (zh) "设置" else "Settings") }
            }
        }
        
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                onClick = {
                    showTripDatePicker(context, tripDateTime) { picked ->
                        tripDateTime = picked
                    }
                }
            ) { Text(tripDateTime, maxLines = 1) }
            TextButton(onClick = { showHistoryDialog = true }) {
                Text(if (zh) "历史 (${savedTrips.size})" else "History (${savedTrips.size})", maxLines = 1)
            }
            TextButton(onClick = {
                val cleanDate = normalizeDateOnly(tripDateTime)
                tripDateTime = cleanDate
                val snap = SavedTrip(
                    dateTime = cleanDate,
                    currency = currency,
                    activeBuyerIds = activeBuyerIds,
                    items = items,
                    adjustments = adjustments,
                    trackPaid = trackPaid,
                    paidStatus = paidStatus,
                    trackFronter = trackFronter,
                    fronterPersonId = fronterPersonId
                )
                savedTrips = listOf(snap) + savedTrips
                store.saveTrips(savedTrips)
                Toast.makeText(context, if (zh) "已保存本次拼单" else "Trip saved to history", Toast.LENGTH_SHORT).show()
            }) { Text(if (zh) "保存拼单" else "Save Trip", maxLines = 1) }
            TextButton(onClick = { showNewTripDialog = true }) {
                Text(if (zh) "新拼单" else "New Trip", maxLines = 1)
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isFolded = maxWidth < 600.dp
            val useIcons = when (tabStyle) {
                AppTabStyle.AUTO -> isFolded
                AppTabStyle.ICONS -> true
                AppTabStyle.WORDS -> false
            }
            val activeTabLabels = if (useIcons) iconTabLabels else wordTabLabels

            if (isFolded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabRow(selectedTabIndex = selectedTab) {
                        activeTabLabels.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx }
                            ) {
                                Text(
                                    text = title,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    renderStep(selectedTab)
                }
            } else {
                val editTab = selectedTab.coerceAtMost(2)
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TabRow(selectedTabIndex = editTab) {
                            activeTabLabels.take(3).forEachIndexed { idx, title ->
                                Tab(
                                    selected = editTab == idx,
                                    onClick = { selectedTab = idx }
                                ) {
                                    Text(
                                        text = title,
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 2.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        renderStep(editTab)
                    }
                    Box(modifier = Modifier.weight(0.9f).fillMaxHeight()) {
                        renderStep(3)
                    }
                }
            }
        }
    }
}

