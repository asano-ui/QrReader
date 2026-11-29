package com.example.qrreader

import android.app.Application
import android.content.Intent
import android.os.Process
import java.io.PrintWriter
import java.io.StringWriter

class QrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val intent = Intent(this, CrashActivity::class.java)
                intent.putExtra("trace", sw.toString().take(8000))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                startActivity(intent)
            } catch (_: Throwable) {
                old?.uncaughtException(t, e)
            }
            Process.killProcess(Process.myPid())
            System.exit(10)
        }
    }
}
