package com.parksh.budgetmanage.data

import com.parksh.budgetmanage.parser.Money
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val transactions: List<TransactionEntity>,
    val learnedCategories: List<MerchantCategoryEntity>,
    val trustedPackages: Set<String>,
    val paymentMethods: List<PaymentMethodEntity> = emptyList(),
)

/** 백업 파일(JSON)과 엑셀용 CSV 변환. 인터넷 없이 폰 안 파일로만 주고받는다. */
object BackupCodec {

    private const val FORMAT = "budgetmanage-backup"
    private const val VERSION = 1

    fun toJson(data: BackupData): String {
        val txs = JSONArray()
        data.transactions.forEach { t ->
            txs.put(
                JSONObject()
                    .put("amount", t.amount)
                    .put("currency", t.currency)
                    .put("type", t.type)
                    .put("merchant", t.merchant)
                    .put("category", t.category)
                    .put("cardName", t.cardName ?: JSONObject.NULL)
                    .put("sourcePackage", t.sourcePackage ?: JSONObject.NULL)
                    .put("sourceName", t.sourceName ?: JSONObject.NULL)
                    .put("occurredAt", t.occurredAt)
                    .put("memo", t.memo)
                    .put("isAuto", t.isAuto)
                    .put("createdAt", t.createdAt)
                    .put("cardType", t.cardType ?: JSONObject.NULL)
            )
        }
        val learned = JSONArray()
        data.learnedCategories.forEach {
            learned.put(
                JSONObject().put("merchantKey", it.merchantKey).put("category", it.category)
                    .put("displayName", it.displayName ?: JSONObject.NULL)
            )
        }
        val methods = JSONArray()
        data.paymentMethods.forEach { methods.put(JSONObject().put("cardName", it.cardName).put("cardType", it.cardType ?: JSONObject.NULL)) }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("transactions", txs)
            .put("learnedCategories", learned)
            .put("trustedPackages", JSONArray(data.trustedPackages.toList()))
            .put("paymentMethods", methods)
            .toString(2)
    }

    /** 형식이 맞지 않으면 IllegalArgumentException */
    fun fromJson(text: String): BackupData {
        val root = JSONObject(text)
        require(root.optString("format") == FORMAT) { "결제 가계부 백업 파일이 아니에요" }
        val txs = root.getJSONArray("transactions")
        val transactions = (0 until txs.length()).map { i ->
            val o = txs.getJSONObject(i)
            TransactionEntity(
                amount = o.getLong("amount"),
                currency = o.optString("currency", Money.KRW),
                type = o.getString("type"),
                merchant = o.getString("merchant"),
                category = o.getString("category"),
                cardName = o.optStringOrNull("cardName"),
                sourcePackage = o.optStringOrNull("sourcePackage"),
                sourceName = o.optStringOrNull("sourceName"),
                occurredAt = o.getLong("occurredAt"),
                memo = o.optString("memo", ""),
                isAuto = o.optBoolean("isAuto", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                cardType = o.optStringOrNull("cardType"),
            )
        }
        val learnedArr = root.optJSONArray("learnedCategories") ?: JSONArray()
        val learned = (0 until learnedArr.length()).map { i ->
            val o = learnedArr.getJSONObject(i)
            MerchantCategoryEntity(o.getString("merchantKey"), o.getString("category"), o.optStringOrNull("displayName"))
        }
        val trustedArr = root.optJSONArray("trustedPackages") ?: JSONArray()
        val trusted = (0 until trustedArr.length()).map { trustedArr.getString(it) }.toSet()
        val methodsArr = root.optJSONArray("paymentMethods") ?: JSONArray()
        val methods = (0 until methodsArr.length()).map { i ->
            val o = methodsArr.getJSONObject(i)
            PaymentMethodEntity(o.getString("cardName"), o.optStringOrNull("cardType"))
        }
        return BackupData(transactions, learned, trusted, methods)
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key) || !has(key)) null else getString(key)

    fun toCsv(transactions: List<TransactionEntity>, formatDateTime: (Long) -> String): String {
        val header = listOf("날짜", "구분", "금액", "통화", "가맹점", "카테고리", "결제수단", "체크/신용", "메모", "자동기록")
        val rows = transactions.sortedBy { it.occurredAt }.map { t ->
            listOf(
                formatDateTime(t.occurredAt),
                when (t.type) {
                    TxType.EXPENSE -> "지출"
                    TxType.REFUND -> "환불"
                    TxType.INCOME -> "수입"
                    TxType.WITHDRAWAL -> "출금"
                    else -> t.type
                },
                Money.toPlain(t.amount, t.currency),
                t.currency,
                t.merchant,
                t.category,
                t.cardName.orEmpty(),
                when (t.cardType) {
                    "CHECK" -> "체크"
                    "CREDIT" -> "신용"
                    else -> ""
                },
                t.memo,
                if (t.isAuto) "Y" else "N",
            )
        }
        // 엑셀에서 한글이 깨지지 않도록 BOM 을 붙인다.
        return "﻿" + (listOf(header) + rows).joinToString("\r\n") { row -> row.joinToString(",") { csvCell(it) } }
    }

    private fun csvCell(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
}
