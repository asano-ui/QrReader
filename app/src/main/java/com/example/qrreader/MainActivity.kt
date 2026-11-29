package com.example.qrreader

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.qrreader.databinding.ActivityMainBinding
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PrefsManager
    private lateinit var adapter: TransactionAdapter
    private var testTts: TextToSpeech? = null
    private var isTestTtsReady = false
    private val handler = Handler(Looper.getMainLooper())

    private val paymentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshDashboard()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PrefsManager(this)
        testTts = TextToSpeech(this, this)

        setupRecyclerView()
        setupControls()
        refreshDashboard()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = testTts?.setLanguage(Locale("ms", "MY"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                testTts?.setLanguage(Locale.ENGLISH)
            }
            isTestTtsReady = true
        }
    }

    private fun setupRecyclerView() {
        adapter = TransactionAdapter(emptyList())
        binding.rvRecords.layoutManager = LinearLayoutManager(this)
        binding.rvRecords.adapter = adapter
    }

    private fun setupControls() {
        // Active Switch
        binding.switchActive.isChecked = prefs.isServiceActive
        updateActiveLabel(prefs.isServiceActive)

        binding.switchActive.setOnCheckedChangeListener { _, isChecked ->
            prefs.isServiceActive = isChecked
            updateActiveLabel(isChecked)
        }

        // Permission Banner Click
        binding.bannerPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        // Delay Slider (0s - 10s)
        val savedDelay = prefs.delaySeconds.coerceIn(0.0f, 10.0f)
        binding.sliderDelay.value = savedDelay
        binding.tvDelayValue.text = String.format(Locale.US, "%.1f SAAT", savedDelay)

        binding.sliderDelay.addOnChangeListener { _, value, _ ->
            prefs.delaySeconds = value
            binding.tvDelayValue.text = String.format(Locale.US, "%.1f SAAT", value)
        }

        // Speed Slider (0.5x - 5.0x)
        val savedSpeed = prefs.speechSpeed.coerceIn(0.5f, 5.0f)
        binding.sliderSpeed.value = savedSpeed
        binding.tvSpeedValue.text = String.format(Locale.US, "%.1fx", savedSpeed)

        binding.sliderSpeed.addOnChangeListener { _, value, _ ->
            prefs.speechSpeed = value
            binding.tvSpeedValue.text = String.format(Locale.US, "%.1fx", value)
        }

        // Uji Suara Button
        binding.btnTestVoice.setOnClickListener {
            if (!isTestTtsReady) {
                Toast.makeText(this, "Enjin suara sedang dimuatkan...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val delayMs = (prefs.delaySeconds * 1000).toLong()
            val speed = prefs.speechSpeed
            Toast.makeText(
                this,
                String.format(Locale.US, "Uji suara dalam %.1f saat (%.1fx)...", prefs.delaySeconds, speed),
                Toast.LENGTH_SHORT
            ).show()

            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({
                testTts?.setSpeechRate(speed)
                testTts?.speak(
                    PaymentNotificationService.buildMalaySpeech(45.50),
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "test_utterance"
                )
            }, delayMs)
        }

        // Export PDF Button
        binding.btnExportPdf.setOnClickListener {
            PdfExporter.exportAndShare(this, prefs.getRecords())
        }

        // Clear Records Button
        binding.btnClearRecords.setOnClickListener {
            val records = prefs.getRecords()
            if (records.isEmpty()) return@setOnClickListener

            AlertDialog.Builder(this)
                .setTitle("Padam Semua Rekod?")
                .setMessage("Semua sejarah transaksi akan dipadamkan secara kekal.")
                .setPositiveButton("Padam") { _, _ ->
                    prefs.clearRecords()
                    refreshDashboard()
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun updateActiveLabel(isActive: Boolean) {
        binding.tvStatusLabel.text = if (isActive) "AKTIF" else "MATI"
    }

    private fun refreshDashboard() {
        val records = prefs.getRecords()
        if (records.isNotEmpty()) {
            val latest = records.first()
            binding.tvLatestAmount.text = latest.formattedAmount
            binding.tvLatestSource.text = "${latest.sourceApp} • ${latest.timeText}"
            binding.tvEmptyRecords.visibility = View.GONE
            binding.rvRecords.visibility = View.VISIBLE
            adapter.updateData(records)
        } else {
            binding.tvLatestAmount.text = "RM 0.00"
            binding.tvLatestSource.text = "Menunggu transaksi..."
            binding.tvEmptyRecords.visibility = View.VISIBLE
            binding.rvRecords.visibility = View.GONE
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val cn = ComponentName(this, PaymentNotificationService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(cn.flattenToString())
    }

    override fun onResume() {
        super.onResume()
        binding.bannerPermission.visibility =
            if (isNotificationListenerEnabled()) View.GONE else View.VISIBLE
        refreshDashboard()

        val filter = IntentFilter(PaymentNotificationService.ACTION_NEW_PAYMENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(paymentReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(paymentReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(paymentReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        testTts?.stop()
        testTts?.shutdown()
        super.onDestroy()
    }
}
