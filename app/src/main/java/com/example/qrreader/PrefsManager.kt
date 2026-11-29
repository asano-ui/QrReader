package com.example.qrreader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class PrefsManager(context: Context) {

    private val prefs = context.getSharedPreferences("qr_reader_prefs", Context.MODE_PRIVATE)

    var isServiceActive: Boolean
        get() = prefs.getBoolean("is_active", true)
        set(value) = prefs.edit().putBoolean("is_active", value).apply()

    var delaySeconds: Float
        get() = prefs.getFloat("delay_seconds", 2.0f)
        set(value) = prefs.edit().putFloat("delay_seconds", value).apply()

    var speechSpeed: Float
        get() = prefs.getFloat("speech_speed", 1.0f)
        set(value) = prefs.edit().putFloat("speech_speed", value).apply()

    fun addRecord(record: TransactionRecord) {
        val currentList = getRecords().toMutableList()
        currentList.add(0, record)
        // Simpan sehingga 500 rekod terkini
        val trimmed = if (currentList.size > 500) currentList.take(500) else currentList
        saveRecords(trimmed)
    }

    fun getRecords(): List<TransactionRecord> {
        val jsonStr = prefs.getString("records_json", "[]") ?: "[]"
        val list = mutableListOf<TransactionRecord>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val amt = obj.optDouble("amount", 0.0)
                list.add(
                    TransactionRecord(
                        id = obj.optLong("id", System.currentTimeMillis()),
                        amount = amt,
                        formattedAmount = obj.optString("formattedAmount", String.format(Locale.US, "RM %,.2f", amt)),
                        sourceApp = obj.optString("sourceApp", "QRPayBiz"),
                        timeText = obj.optString("timeText", ""),
                        dateText = obj.optString("dateText", ""),
                        referenceNo = obj.optString("referenceNo", "-")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun clearRecords() {
        prefs.edit().putString("records_json", "[]").apply()
    }

    private fun saveRecords(records: List<TransactionRecord>) {
        val array = JSONArray()
        for (r in records) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("amount", r.amount)
                put("formattedAmount", r.formattedAmount)
                put("sourceApp", r.sourceApp)
                put("timeText", r.timeText)
                put("dateText", r.dateText)
                put("referenceNo", r.referenceNo)
            }
            array.put(obj)
        }
        prefs.edit().putString("records_json", array.toString()).apply()
    }
}
