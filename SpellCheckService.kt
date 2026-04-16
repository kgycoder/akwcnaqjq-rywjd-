package com.spellcheck.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.spellcheck.app.R
import com.spellcheck.app.api.NaverSpellCheckClient
import com.spellcheck.app.model.CheckResult
import com.spellcheck.app.ui.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SpellCheckService : Service() {

    private val binder = SpellCheckBinder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = NaverSpellCheckClient()

    private val _result = MutableStateFlow<CheckResult?>(null)
    val result: StateFlow<CheckResult?> = _result

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking

    private var debounceJob: Job? = null

    inner class SpellCheckBinder : Binder() {
        fun getService(): SpellCheckService = this@SpellCheckService
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // 디바운스 방식으로 500ms 후 검사 (타이핑 중 불필요한 요청 방지)
    fun checkWithDebounce(text: String, delayMs: Long = 500L) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(delayMs)
            if (text.length >= 2) checkNow(text)
        }
    }

    suspend fun checkNow(text: String): CheckResult {
        _isChecking.value = true
        return try {
            val result = client.check(text)
            _result.value = result
            result
        } finally {
            _isChecking.value = false
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "맞춤법 검사",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "백그라운드 맞춤법 검사 서비스"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("맞춤법 검사기 실행 중")
        .setContentText("텍스트 입력 시 자동으로 검사합니다")
        .setSmallIcon(R.drawable.ic_spellcheck)
        .setOngoing(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    companion object {
        const val CHANNEL_ID = "spell_check_channel"
        const val NOTIFICATION_ID = 1001
    }
}
