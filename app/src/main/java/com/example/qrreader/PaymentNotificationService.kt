package com.example.qrreader

import android.app.Notification
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

class PaymentNotificationService : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private val handler = Handler(Looper.getMainLooper())
    private var lastProcessedSignature = ""
    private var lastProcessedTime = 0L

    companion object {
        const val ACTION_NEW_PAYMENT = "com.example.qrreader.NEW_PAYMENT"

        fun buildMalaySpeech(amount: Double): String {
            val totalSen = Math.round(amount * 100)
            val ringgit = totalSen / 100
            val sen = (totalSen % 100).toInt()
            val jumlah = if (sen > 0) "$ringgit ringgit $sen sen" else "$ringgit ringgit"
            return "Diterima $jumlah. Terima kasih, jumpa lagi."
        }
    }

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val msResult = tts?.setLanguage(Locale("ms", "MY"))
            if (msResult == TextToSpeech.LANG_MISSING_DATA || msResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.ENGLISH)
            }
            isTtsReady = true
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val prefs = PrefsManager(this)
        if (!prefs.isServiceActive) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""

        val fullContent = "$title $text $bigText".trim()
        if (fullContent.isEmpty()) return

        // Elakkan notifikasi duplikat dalam masa 3 saat
        val signature = "${sbn.packageName}|$fullContent"
        val now = System.currentTimeMillis()
        if (signature == lastProcessedSignature && (now - lastProcessedTime) < 3000L) {
            return
        }

        // Kesan amaun RM (Contoh: RM 1370.00, RM1,370.00, RM 45.50)
        // Juga pastikan bukan transaksi keluar/debit jika ada perkataan "paid to" atau "transferred to"
        val lowerContent = fullContent.lowercase(Locale.getDefault())
        if (lowerContent.contains("paid to") || lowerContent.contains("debited") || lowerContent.contains("sent to")) {
            return
        }

        val amountPattern = Pattern.compile("(?i)RM\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)")
        val matcher = amountPattern.matcher(fullContent)

        if (matcher.find()) {
            val rawNum = matcher.group(1)?.replace(",", "") ?: return
            val amountValue = rawNum.toDoubleOrNull() ?: return
            if (amountValue <= 0.0) return

            lastProcessedSignature = signature
            lastProcessedTime = now

            // Ekstrak nombor rujukan jika ada (contoh: Reference No : QR60684652)
            val refPattern = Pattern.compile("(?i)(?:Ref(?:erence)?\\s*(?:No|ID)?\\s*[:\\-]?\\s*)([A-Z0-9]+)")
            val refMatcher = refPattern.matcher(fullContent)
            val refNo = if (refMatcher.find()) refMatcher.group(1) ?: "-" else "-"

            val sourceName = resolveAppName(sbn.packageName, title)
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val dateObj = Date(now)

            val formattedAmt = String.format(Locale.US, "RM %,.2f", amountValue)
            val record = TransactionRecord(
                id = now,
                amount = amountValue,
                formattedAmount = formattedAmt,
                sourceApp = sourceName,
                timeText = timeFormat.format(dateObj),
                dateText = dateFormat.format(dateObj),
                referenceNo = refNo
            )

            prefs.addRecord(record)

            // Maklumkan UI utama supaya terus dikemas kini
            sendBroadcast(Intent(ACTION_NEW_PAYMENT).setPackage(packageName))

            // Baca suara dengan delay & speed yang ditetapkan
            val delayMs = (prefs.delaySeconds * 1000).toLong()
            val speed = prefs.speechSpeed
            val spokenSentence = buildMalaySpeech(amountValue)

            handler.postDelayed({
                speakOut(spokenSentence, speed)
            }, delayMs)
        }
    }

    private fun resolveAppName(pkg: String, title: String): String {
        val lowerPkg = pkg.lowercase(Locale.getDefault())
        return when {
            lowerPkg.contains("maybank") || title.contains("QRPay", true) -> "QRPayBiz"
            lowerPkg.contains("tng") || lowerPkg.contains("touchngo") -> "TnG eWallet"
            lowerPkg.contains("cimb") -> "CIMB"
            lowerPkg.contains("rhb") -> "RHB"
            lowerPkg.contains("publicbank") || lowerPkg.contains("pbengage") -> "Public Bank"
            lowerPkg.contains("hongleong") || lowerPkg.contains("hlb") -> "HLB"
            lowerPkg.contains("ambank") -> "AmBank"
            lowerPkg.contains("bankislam") -> "Bank Islam"
            lowerPkg.contains("duitnow") -> "DuitNow"
            title.isNotBlank() && title.length <= 20 -> title
            else -> "Bayaran QR"
        }
    }

    private fun speakOut(text: String, speed: Float) {
        if (!isTtsReady) return
        tts?.setSpeechRate(speed)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "qr_payment_utterance")
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
