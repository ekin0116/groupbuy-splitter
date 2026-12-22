package com.groupbuy.splitter

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

enum class AppLang { EN, ZH }
enum class ExportFormat { PNG, PDF }
enum class FeeSplitMode { EVEN, PROPORTIONAL }

data class Person(
    val id: String = UUID.randomUUID().toString(),
    val name: String
)

data class BuyerGroup(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val memberIds: List<String>
)

data class TripAdjustment(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val amount: String = "",
    val mode: FeeSplitMode = FeeSplitMode.EVEN
)

data class LineItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val unit: String = "kg",
    val totalAmount: String = "",
    val receiptQty: String = "",
    val useReceiptBase: Boolean = false,
    val selectedBuyerIds: Set<String> = emptySet(),
    val shares: Map<String, String> = emptyMap()
) {
    fun qtyOf(personId: String): Double {
        if (personId !in selectedBuyerIds) return 0.0
        return shares[personId]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }

    fun actualSum(activePeople: List<Person>): Double =
        activePeople.sumOf { qtyOf(it.id) }

    fun receiptValue(): Double? =
        receiptQty.toDoubleOrNull()?.takeIf { it > 0.0 }

    fun computationBase(activePeople: List<Person>): Double {
        val rec = receiptValue()
        return if (useReceiptBase && rec != null) rec else actualSum(activePeople)
    }

    fun amountFor(personId: String, activePeople: List<Person>): Double {
        if (personId !in selectedBuyerIds) return 0.0
        val price = totalAmount.toDoubleOrNull() ?: return 0.0
        val base = computationBase(activePeople)
        if (base <= 0.0) return 0.0
        return price * (qtyOf(personId) / base)
    }

    fun weightStatusNote(activePeople: List<Person>, lang: AppLang): String? {
        val rec = receiptValue() ?: return null
        val diff = actualSum(activePeople) - rec
        return when {
            abs(diff) < 1e-6 -> {
                if (lang == AppLang.ZH) "足秤（${fmt2(rec)} $unit）"
                else "Exact weight (${fmt2(rec)} $unit)"
            }
            diff < 0.0 -> {
                val missing = fmt2(abs(diff))
                if (lang == AppLang.ZH) "缺秤 $missing $unit（卖家少给）"
                else "Short by $missing $unit (seller gave less)"
            }
            else -> {
                val extra = fmt2(diff)
                if (lang == AppLang.ZH) "多秤 $extra $unit（卖家多给）"
                else "Over by $extra $unit (seller gave extra)"
            }
        }
    }
}

data class SavedTrip(
    val id: String = UUID.randomUUID().toString(),
    val dateTime: String,
    val currency: String,
    val activeBuyerIds: List<String>,
    val items: List<LineItem>,
    val adjustments: List<TripAdjustment>,
    val trackPaid: Boolean,
    val paidStatus: Map<String, Boolean>,
    val trackFronter: Boolean,
    val fronterPersonId: String?
)

val DEFAULT_ITEM_PRESETS = listOf(
    "苹果", "桔子", "白菜", "胡萝卜", "包菜", "小黄瓜", "菜豆",
    "土豆", "豆芽", "豆腐", "葱", "梨子", "李子", "橙子",
    "西蓝花", "金针菇", "蓝莓", "萝卜", "西葫芦", "丝瓜",
    "Sayote", "小白菜", "葡萄", "佛手瓜"
)

fun fmt2(value: Double): String =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

fun fmtWhole(value: Double): String =
    BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).toPlainString()

fun roundWholeDouble(value: Double): Double =
    BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).toDouble()

fun nowDisplayStamp(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

fun nowFileStamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

fun sanitizeFileName(raw: String): String =
    raw.trim().replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").ifEmpty { "Buyer" }

fun itemSpendOf(personId: String, activePeople: List<Person>, items: List<LineItem>): Double =
    items.sumOf { it.amountFor(personId, activePeople) }

fun adjustmentShareOf(
    personId: String,
    activePeople: List<Person>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>
): Double {
    if (activePeople.isEmpty()) return 0.0
    val totalSpend = activePeople.sumOf { itemSpendOf(it.id, activePeople, items) }
    val mySpend = itemSpendOf(personId, activePeople, items)
    return adjustments.sumOf { adj ->
        val amt = adj.amount.toDoubleOrNull() ?: 0.0
        if (adj.mode == FeeSplitMode.PROPORTIONAL && totalSpend > 0.0) {
            amt * (mySpend / totalSpend)
        } else {
            amt / activePeople.size
        }
    }
}

fun exactTotalOf(
    personId: String,
    activePeople: List<Person>,
    items: List<LineItem>,
    adjustments: List<TripAdjustment>
): Double = itemSpendOf(personId, activePeople, items) +
    adjustmentShareOf(personId, activePeople, items, adjustments)

class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("groupbuy_splitter_v2", Context.MODE_PRIVATE)

    fun loadLang(): AppLang =
        runCatching { AppLang.valueOf(prefs.getString("lang", "EN") ?: "EN") }.getOrDefault(AppLang.EN)

    fun saveLang(lang: AppLang) = prefs.edit().putString("lang", lang.name).apply()
    fun loadCurrency(): String = prefs.getString("currency", "₱") ?: "₱"
    fun saveCurrency(currency: String) = prefs.edit().putString("currency", currency).apply()

    fun loadExportFormat(): ExportFormat =
        runCatching { ExportFormat.valueOf(prefs.getString("export_format", "PNG") ?: "PNG") }
            .getOrDefault(ExportFormat.PNG)

    fun saveExportFormat(format: ExportFormat) =
        prefs.edit().putString("export_format", format.name).apply()

    fun loadTrackPaid(): Boolean = prefs.getBoolean("track_paid", false)
    fun saveTrackPaid(enabled: Boolean) = prefs.edit().putBoolean("track_paid", enabled).apply()
    fun loadTrackFronter(): Boolean = prefs.getBoolean("track_fronter", false)
    fun saveTrackFronter(enabled: Boolean) = prefs.edit().putBoolean("track_fronter", enabled).apply()

    fun loadRoster(): List<Person> {
        val raw = prefs.getString("roster", null) ?: return listOf(
            Person(id = "p_1", name = "Buyer 1"),
            Person(id = "p_2", name = "Buyer 2"),
            Person(id = "p_3", name = "Buyer 3"),
            Person(id = "p_4", name = "Buyer 4")
        )
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                Person(obj.getString("id"), obj.getString("name"))
            }
        }.getOrDefault(emptyList())
    }

    fun saveRoster(roster: List<Person>) {
        val arr = JSONArray()
        roster.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs.edit().putString("roster", arr.toString()).apply()
    }

    fun loadGroups(): List<BuyerGroup> {
        val raw = prefs.getString("groups", null) ?: return listOf(
            BuyerGroup("g_trio", "Buyer 1 + Buyer 2 + Buyer 3", listOf("p_1", "p_2", "p_3")),
            BuyerGroup("g_four", "Buyer 1–4", listOf("p_1", "p_2", "p_3", "p_4"))
        )
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val members = obj.getJSONArray("memberIds")
                BuyerGroup(
                    obj.getString("id"),
                    obj.getString("label"),
                    (0 until members.length()).map { members.getString(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveGroups(groups: List<BuyerGroup>) {
        val arr = JSONArray()
        groups.forEach { g ->
            val members = JSONArray().apply { g.memberIds.forEach { put(it) } }
            arr.put(JSONObject().put("id", g.id).put("label", g.label).put("memberIds", members))
        }
        prefs.edit().putString("groups", arr.toString()).apply()
    }

    fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun saveStringList(key: String, values: List<String>) {
        val arr = JSONArray().apply { values.forEach { put(it) } }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun loadTrips(): List<SavedTrip> {
        val raw = prefs.getString("saved_trips", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { decodeTrip(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun saveTrips(trips: List<SavedTrip>) {
        val arr = JSONArray().apply { trips.forEach { put(encodeTrip(it)) } }
        prefs.edit().putString("saved_trips", arr.toString()).apply()
    }

    private fun encodeTrip(t: SavedTrip): JSONObject = JSONObject()
        .put("id", t.id)
        .put("dateTime", t.dateTime)
        .put("currency", t.currency)
        .put("activeBuyerIds", JSONArray(t.activeBuyerIds))
        .put("trackPaid", t.trackPaid)
        .put("paidStatus", JSONObject(t.paidStatus))
        .put("trackFronter", t.trackFronter)
        .put("fronterPersonId", t.fronterPersonId ?: "")
        .put("items", JSONArray().apply {
            t.items.forEach { item ->
                put(
                    JSONObject()
                        .put("id", item.id)
                        .put("name", item.name)
                        .put("unit", item.unit)
                        .put("totalAmount", item.totalAmount)
                        .put("receiptQty", item.receiptQty)
                        .put("useReceiptBase", item.useReceiptBase)
                        .put("selectedBuyerIds", JSONArray(item.selectedBuyerIds.toList()))
                        .put("shares", JSONObject(item.shares))
                )
            }
        })
        .put("adjustments", JSONArray().apply {
            t.adjustments.forEach { adj ->
                put(
                    JSONObject()
                        .put("id", adj.id)
                        .put("label", adj.label)
                        .put("amount", adj.amount)
                        .put("mode", adj.mode.name)
                )
            }
        })

    private fun decodeTrip(obj: JSONObject): SavedTrip {
        val buyers = obj.getJSONArray("activeBuyerIds")
        val itemsArr = obj.getJSONArray("items")
        val adjArr = obj.getJSONArray("adjustments")
        val paidObj = obj.getJSONObject("paidStatus")
        val paidMap = buildMap<String, Boolean> {
            paidObj.keys().forEach { k -> put(k, paidObj.getBoolean(k)) }
        }
        val items = (0 until itemsArr.length()).map { i ->
            val itObj = itemsArr.getJSONObject(i)
            val sel = itObj.getJSONArray("selectedBuyerIds")
            val shObj = itObj.getJSONObject("shares")
            LineItem(
                id = itObj.getString("id"),
                name = itObj.getString("name"),
                unit = itObj.getString("unit"),
                totalAmount = itObj.getString("totalAmount"),
                receiptQty = itObj.getString("receiptQty"),
                useReceiptBase = itObj.getBoolean("useReceiptBase"),
                selectedBuyerIds = (0 until sel.length()).map { sel.getString(it) }.toSet(),
                shares = buildMap<String, String> {
                    shObj.keys().forEach { k -> put(k, shObj.getString(k)) }
                }
            )
        }
        val adjs = (0 until adjArr.length()).map { i ->
            val aObj = adjArr.getJSONObject(i)
            TripAdjustment(
                id = aObj.getString("id"),
                label = aObj.getString("label"),
                amount = aObj.getString("amount"),
                mode = runCatching { FeeSplitMode.valueOf(aObj.getString("mode")) }
                    .getOrDefault(FeeSplitMode.EVEN)
            )
        }
        return SavedTrip(
            id = obj.getString("id"),
            dateTime = obj.getString("dateTime"),
            currency = obj.getString("currency"),
            activeBuyerIds = (0 until buyers.length()).map { buyers.getString(it) },
            items = items,
            adjustments = adjs,
            trackPaid = obj.getBoolean("trackPaid"),
            paidStatus = paidMap,
            trackFronter = obj.getBoolean("trackFronter"),
            fronterPersonId = obj.optString("fronterPersonId", "").ifEmpty { null }
        )
    }
}
