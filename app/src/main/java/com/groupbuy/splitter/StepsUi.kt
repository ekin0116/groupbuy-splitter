package com.groupbuy.splitter

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.widget.Toast

@Composable
fun PeopleStep(
    zh: Boolean,
    roster: List<Person>,
    activeBuyerIds: List<String>,
    groups: List<BuyerGroup>,
    onToggleBuyer: (String) -> Unit,
    onAddPerson: (String) -> Unit,
    onApplyGroup: (BuyerGroup) -> Unit,
    onSaveCurrentGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onNext: () -> Unit
) {
    var newPerson by remember { mutableStateOf("") }
    var newGroupLabel by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(if (zh) "常用分组" else "Usual Groupings", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        groups.forEach { group ->
                            InputChip(
                                selected = activeBuyerIds.toSet() == group.memberIds.toSet(),
                                onClick = { onApplyGroup(group) },
                                label = { Text(group.label) },
                                trailingIcon = {
                                    TextButton(
                                        contentPadding = PaddingValues(0.dp),
                                        onClick = { onDeleteGroup(group.id) }
                                    ) { Text("×") }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newGroupLabel,
                            onValueChange = { newGroupLabel = it },
                            label = { Text(if (zh) "分组名称（可选）" else "Group name (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            onSaveCurrentGroup(newGroupLabel.trim())
                            newGroupLabel = ""
                        }) { Text(if (zh) "保存分组" else "Save Group") }
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(if (zh) "选择本次参与成员" else "Select Buyers for This Trip", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roster.forEach { person ->
                            FilterChip(
                                selected = person.id in activeBuyerIds,
                                onClick = { onToggleBuyer(person.id) },
                                label = { Text(person.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newPerson,
                            onValueChange = { newPerson = it },
                            label = { Text(if (zh) "添加新成员" else "Add new person") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val trimmed = newPerson.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddPerson(trimmed)
                                newPerson = ""
                            }
                        }) { Text(if (zh) "+ 添加" else "+ Person") }
                    }
                }
            }
        }
        item {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Text(if (zh) "下一步：录入价格" else "Next: Enter Item Prices")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PricesStep(
    zh: Boolean,
    currency: String,
    presets: List<String>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>,
    onAddItem: (String, String, Boolean) -> Unit,
    onHidePreset: (String) -> Unit,
    onUpdateItem: (LineItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onAddAdjustment: (String, String, FeeSplitMode) -> Unit,
    onDeleteAdjustment: (String) -> Unit,
    onNext: () -> Unit
) {
    var itemName by remember { mutableStateOf("") }
    var itemUnit by remember { mutableStateOf("kg") }
    var savePreset by remember { mutableStateOf(true) }
    var adjLabel by remember { mutableStateOf("") }
    var adjAmount by remember { mutableStateOf("") }
    var adjMode by remember { mutableStateOf(FeeSplitMode.EVEN) }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(if (zh) "添加商品 (菜名)" else "Add Item (菜名)", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = itemName,
                            onValueChange = { itemName = it },
                            label = { Text(if (zh) "名称" else "Item name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = itemUnit,
                            onValueChange = { itemUnit = it },
                            label = { Text(if (zh) "单位" else "Unit") },
                            singleLine = true,
                            modifier = Modifier.width(72.dp)
                        )
                        Button(onClick = {
                            val trimmed = itemName.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddItem(trimmed, itemUnit.trim(), savePreset)
                                itemName = ""
                            }
                        }) { Text("+") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = savePreset, onCheckedChange = { savePreset = it })
                        Text(
                            if (zh) "保存到常用标签（长按标签可隐藏）"
                            else "Save new item as preset (long-press chip to hide)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            Surface(
                                tonalElevation = 2.dp,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.combinedClickable(
                                    onClick = { onAddItem(preset, itemUnit.trim(), false) },
                                    onLongClick = { onHidePreset(preset) }
                                )
                            ) {
                                Text(
                                    text = "+ $preset",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
        items(items, key = { it.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${item.name} (${item.unit})", fontWeight = FontWeight.Bold)
                        TextButton(onClick = { onDeleteItem(item.id) }) {
                            Text(if (zh) "删除" else "Remove")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = item.totalAmount,
                            onValueChange = { onUpdateItem(item.copy(totalAmount = it)) },
                            label = { Text(if (zh) "金额 ($currency)" else "Total ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = item.receiptQty,
                            onValueChange = { onUpdateItem(item.copy(receiptQty = it)) },
                            label = { Text(if (zh) "购买重量 (${item.unit})" else "Receipt Qty (${item.unit})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (zh) "共同费用 / 折扣（折扣填负数）" else "Shared Fees / Discounts (negative for discount)",
                        fontWeight = FontWeight.Bold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = adjLabel,
                            onValueChange = { adjLabel = it },
                            label = { Text(if (zh) "说明" else "Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = adjAmount,
                            onValueChange = { adjAmount = it },
                            label = { Text(currency) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(90.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = adjMode == FeeSplitMode.EVEN,
                            onClick = { adjMode = FeeSplitMode.EVEN },
                            label = { Text(if (zh) "均摊" else "Even") }
                        )
                        FilterChip(
                            selected = adjMode == FeeSplitMode.PROPORTIONAL,
                            onClick = { adjMode = FeeSplitMode.PROPORTIONAL },
                            label = { Text(if (zh) "按金额比例" else "Proportional") }
                        )
                        Button(onClick = {
                            if (adjAmount.toDoubleOrNull() != null) {
                                val label = adjLabel.trim().ifEmpty { if (zh) "费用/折扣" else "Fee/Discount" }
                                onAddAdjustment(label, adjAmount.trim(), adjMode)
                                adjLabel = ""
                                adjAmount = ""
                            }
                        }) { Text(if (zh) "+ 添加" else "+ Add") }
                    }
                    adjustments.forEach { adj ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${adj.label}: $currency${adj.amount} (${adj.mode.name})")
                            TextButton(onClick = { onDeleteAdjustment(adj.id) }) { Text("×") }
                        }
                    }
                }
            }
        }
        item {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Text(if (zh) "下一步：按人分摊" else "Next: Split Shares")
            }
        }
    }
}

@Composable
fun SplitStep(
    zh: Boolean,
    currency: String,
    activePeople: List<Person>,
    items: List<LineItem>,
    onUpdateItem: (LineItem) -> Unit,
    onNext: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
       if (items.isEmpty()) {
            item {
                Text(
                    text = if (zh) "请先在“价格”页添加商品" else "Add items in Prices first",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
        items(items, key = { it.id }) { item ->
            val checkedBuyers = activePeople.filter { it.id in item.selectedBuyerIds }
            val actualSum = item.actualSum(activePeople)
            val base = item.computationBase(activePeople)
            val statusNote = item.weightStatusNote(activePeople, if (zh) AppLang.ZH else AppLang.EN)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${item.name} • $currency${item.totalAmount.ifBlank { "0" }}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activePeople.forEach { person ->
                            val isSelected = person.id in item.selectedBuyerIds
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val nextSel = if (isSelected) {
                                        item.selectedBuyerIds - person.id
                                    } else {
                                        item.selectedBuyerIds + person.id
                                    }
                                    onUpdateItem(item.copy(selectedBuyerIds = nextSel))
                                },
                                label = { Text(person.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val updatedShares = item.shares.toMutableMap()
                            checkedBuyers.forEach { updatedShares[it.id] = "1" }
                            onUpdateItem(item.copy(shares = updatedShares))
                        }) { Text(if (zh) "均分 (各填1)" else "Equal split") }
                        if (item.receiptValue() != null) {
                            OutlinedButton(onClick = {
                                val target = item.receiptValue() ?: return@OutlinedButton
                                val emptyBuyers = checkedBuyers.filter {
                                    (item.shares[it.id]?.toDoubleOrNull() ?: 0.0) <= 0.0
                                }
                                if (emptyBuyers.size == 1) {
                                    val filledSum = checkedBuyers
                                        .filterNot { it.id == emptyBuyers.first().id }
                                        .sumOf { item.qtyOf(it.id) }
                                    val remaining = (target - filledSum).coerceAtLeast(0.0)
                                    val nextShares = item.shares + (emptyBuyers.first().id to fmt2(remaining))
                                    onUpdateItem(item.copy(shares = nextShares))
                                }
                            }) { Text(if (zh) "补齐余重" else "Fill remaining") }
                        }
                    }
                    checkedBuyers.forEach { person ->
                        val amt = item.amountFor(person.id, activePeople)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(person.name, modifier = Modifier.width(72.dp), fontWeight = FontWeight.Medium)
                            OutlinedTextField(
                                value = item.shares[person.id] ?: "",
                                onValueChange = { v ->
                                    onUpdateItem(item.copy(shares = item.shares + (person.id to v)))
                                },
                                label = { Text(item.unit) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Text("= $currency${fmt2(amt)}", modifier = Modifier.width(92.dp))
                        }
                    }
                    if (item.receiptValue() != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = !item.useReceiptBase,
                                onCheckedChange = { useActual ->
                                    onUpdateItem(item.copy(useReceiptBase = !useActual))
                                }
                            )
                            Text(
                                if (zh) "按实际称重总和计算 (${fmt2(actualSum)} ${item.unit})"
                                else "Use actual weighed sum (${fmt2(actualSum)} ${item.unit})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Text(
                        text = (if (zh) "计算基数: ${fmt2(base)} ${item.unit}" else "Base: ${fmt2(base)} ${item.unit}") +
                            (statusNote?.let { "  •  $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        item {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Text(if (zh) "下一步：生成账单与导出" else "Next: Reports & Export")
            }
        }
    }
}

@Composable
fun ReportsStep(
    zh: Boolean,
    currency: String,
    exportFormat: ExportFormat,
    onSelectExportFormat: (ExportFormat) -> Unit,
    tripDateTime: String,
    onDateTimeChange: (String) -> Unit,
    trackPaid: Boolean,
    onTrackPaidChange: (Boolean) -> Unit,
    paidStatus: Map<String, Boolean>,
    onTogglePaid: (String) -> Unit,
    trackFronter: Boolean,
    onTrackFronterChange: (Boolean) -> Unit,
    fronterPersonId: String?,
    onSelectFronter: (String) -> Unit,
    roster: List<Person>,
    activePeople: List<Person>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>
) {
    val context = LocalContext.current
    val lang = if (zh) AppLang.ZH else AppLang.EN
    val fronterName = roster.find { it.id == fronterPersonId }?.name
    val tripTotal = items.sumOf { it.totalAmount.toDoubleOrNull() ?: 0.0 } +
        adjustments.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
    val roundedSum = activePeople.sumOf {
        roundWholeDouble(exactTotalOf(it.id, activePeople, items, adjustments))
    }
    val gap = roundedSum - tripTotal

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = tripDateTime,
                        onValueChange = onDateTimeChange,
                        label = { Text(if (zh) "账单日期与时间" else "Trip Date & Time") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (zh) "导出格式:" else "Export format:", fontWeight = FontWeight.Medium)
                        FilterChip(selected = exportFormat == ExportFormat.PNG, onClick = { onSelectExportFormat(ExportFormat.PNG) }, label = { Text("PNG") })
                        FilterChip(selected = exportFormat == ExportFormat.PDF, onClick = { onSelectExportFormat(ExportFormat.PDF) }, label = { Text("PDF") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = trackPaid, onCheckedChange = onTrackPaidChange)
                        Text(if (zh) "记录已付 / 未付状态" else "Track Paid / Unpaid")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = trackFronter, onCheckedChange = onTrackFronterChange)
                        Text(if (zh) "记录垫付人" else "Record who fronted the cash")
                    }
                    if (trackFronter) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            roster.forEach { p ->
                                FilterChip(selected = fronterPersonId == p.id, onClick = { onSelectFronter(p.id) }, label = { Text(p.name) })
                            }
                        }
                    }
                    Text(
                        text = if (zh) "取整合计: $currency${fmtWhole(roundedSum)} / 账单总额: $currency${fmt2(tripTotal)} (差额: ${fmt2(gap)})"
                        else "Rounded sum: $currency${fmtWhole(roundedSum)} vs Trip total: $currency${fmt2(tripTotal)} (gap: ${fmt2(gap)})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val combined = buildCombinedLines(
                                activePeople, roster, items, adjustments, currency,
                                tripDateTime, lang, trackPaid, paidStatus, trackFronter, fronterPersonId
                            )
                            saveAndShareExport(context, "All", exportFormat, combined, shareAfterSave = true)
                        }) { Text(if (zh) "保存并分享总账单" else "Combined ${exportFormat.name}") }
                        OutlinedButton(onClick = {
                            val csvName = "All_${nowFileStamp()}.csv"
                            val csvBytes = buildCsvBytes(activePeople, items, adjustments, tripDateTime, lang)
                            saveBytesLocally(context, csvName, "text/csv", csvBytes, isImage = false)
                            Toast.makeText(context, "Saved $csvName", Toast.LENGTH_SHORT).show()
                        }) { Text("CSV") }
                    }
                }
            }
        }
        items(activePeople, key = { it.id }) { person ->
            val exact = exactTotalOf(person.id, activePeople, items, adjustments)
            val isPaid = paidStatus[person.id] == true
            val personLines = buildPersonLines(
                person, activePeople, items, adjustments, currency,
                tripDateTime, lang, trackPaid, isPaid, trackFronter, fronterName
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${person.name} • $currency${fmtWhole(exact)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (trackPaid) {
                                FilterChip(
                                    selected = isPaid,
                                    onClick = { onTogglePaid(person.id) },
                                    label = { Text(if (zh) (if (isPaid) "已付" else "未付") else (if (isPaid) "Paid" else "Unpaid")) }
                                )
                            }
                            Button(onClick = {
                                saveAndShareExport(context, person.name, exportFormat, personLines, shareAfterSave = true)
                            }) { Text(if (zh) "导出/分享" else exportFormat.name) }
                        }
                    }
                    items.forEach { item ->
                        val q = item.qtyOf(person.id)
                        if (q > 0.0) {
                            Text(
                                "${item.name}: ${fmt2(q)} ${item.unit} = $currency${fmt2(item.amountFor(person.id, activePeople))}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
