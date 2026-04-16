package com.spellcheck.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.spellcheck.app.databinding.ActivityMainBinding
import com.spellcheck.app.databinding.BottomSheetSuggestionsBinding
import com.spellcheck.app.model.SpellError
import com.spellcheck.app.service.SpellCheckService
import com.spellcheck.app.util.HighlightUtil
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var spellService: SpellCheckService? = null
    private var isBound = false
    private var currentErrors = listOf<SpellError>()
    private var isUpdatingFromCorrection = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val localBinder = binder as SpellCheckService.SpellCheckBinder
            spellService = localBinder.getService()
            isBound = true
            observeService()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            isBound = false
            spellService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        requestNotificationPermission()
        startAndBindService()
        setupTextWatcher()
        setupButtons()
    }

    private fun startAndBindService() {
        val intent = Intent(this, SpellCheckService::class.java)
        startForegroundService(intent)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun setupTextWatcher() {
        binding.editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isUpdatingFromCorrection) return
                val text = s?.toString() ?: return
                if (text.isBlank()) {
                    clearHighlights()
                    return
                }
                spellService?.checkWithDebounce(text)
            }
        })
    }

    private fun setupButtons() {
        // 전체 교정 버튼
        binding.btnCorrectAll.setOnClickListener {
            val text = binding.editText.text.toString()
            lifecycleScope.launch {
                val result = spellService?.checkNow(text)
                result?.let {
                    if (it.isSuccess && it.correctedText != text) {
                        applyCorrection(it.correctedText)
                    }
                }
            }
        }

        // 초기화 버튼
        binding.btnClear.setOnClickListener {
            binding.editText.setText("")
            currentErrors = emptyList()
            updateErrorCount(0)
        }

        // 오류 항목 클릭 시 BottomSheet 표시
        binding.editText.setOnClickListener {
            val pos = binding.editText.selectionStart
            val error = currentErrors.firstOrNull { pos in it.start..it.end }
            error?.let { showSuggestionSheet(it) }
        }
    }

    private fun observeService() {
        lifecycleScope.launch {
            spellService?.result?.collect { result ->
                result ?: return@collect
                currentErrors = result.errors
                updateHighlights()
                updateErrorCount(result.errors.size)
            }
        }

        lifecycleScope.launch {
            spellService?.isChecking?.collect { isChecking ->
                binding.progressBar.visibility = if (isChecking) View.VISIBLE else View.GONE
            }
        }
    }

    private fun updateHighlights() {
        val text = binding.editText.text.toString()
        val spannable = HighlightUtil.applyHighlights(this, text, currentErrors)

        isUpdatingFromCorrection = true
        val cursorPos = binding.editText.selectionStart
        binding.editText.setText(spannable)
        binding.editText.setSelection(cursorPos.coerceIn(0, text.length))
        isUpdatingFromCorrection = false
    }

    private fun clearHighlights() {
        currentErrors = emptyList()
        updateErrorCount(0)
    }

    private fun applyCorrection(corrected: String) {
        isUpdatingFromCorrection = true
        binding.editText.setText(corrected)
        binding.editText.setSelection(corrected.length)
        currentErrors = emptyList()
        updateErrorCount(0)
        isUpdatingFromCorrection = false
    }

    private fun updateErrorCount(count: Int) {
        binding.tvErrorCount.text = if (count > 0) "오류 ${count}개" else "오류 없음"
        binding.tvErrorCount.setTextColor(
            if (count > 0) getColor(android.R.color.holo_red_dark)
            else getColor(android.R.color.darker_gray)
        )
        binding.btnCorrectAll.isEnabled = count > 0
    }

    private fun showSuggestionSheet(error: SpellError) {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetSuggestionsBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        sheetBinding.tvOriginal.text = "「${error.original}」"
        sheetBinding.tvErrorType.text = when (error.errorType) {
            com.spellcheck.app.model.ErrorType.SPELLING -> "철자 오류"
            com.spellcheck.app.model.ErrorType.SPACING  -> "띄어쓰기"
            com.spellcheck.app.model.ErrorType.GRAMMAR  -> "문법 오류"
        }

        error.suggestions.firstOrNull()?.let { suggestion ->
            sheetBinding.btnApplySuggestion.text = "「${suggestion}」으로 교정"
            sheetBinding.btnApplySuggestion.setOnClickListener {
                val current = binding.editText.text.toString()
                val newText = current.replaceRange(error.start, error.end, suggestion)
                applyCorrection(newText)
                dialog.dismiss()
            }
        }

        sheetBinding.btnIgnore.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 100
            )
        }
    }

    override fun onDestroy() {
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
        super.onDestroy()
    }
}
