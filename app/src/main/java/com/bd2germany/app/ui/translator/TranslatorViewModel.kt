package com.bd2germany.app.ui.translator

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bd2germany.app.data.translate.TargetLanguage
import com.bd2germany.app.data.translate.TranslationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class InputMode { Type, Speak, Camera }
enum class ModelStatus { Checking, Downloading, Ready, Failed }

data class TranslatorUiState(
    val mode: InputMode = InputMode.Type,
    val target: TargetLanguage = TargetLanguage.English,
    val input: String = "",
    val output: String = "",
    val modelStatus: ModelStatus = ModelStatus.Checking,
    val translating: Boolean = false,
    val scanning: Boolean = false,
    val message: String? = null,
)

class TranslatorViewModel : ViewModel() {
    private val engine = TranslationEngine()
    private val _state = MutableStateFlow(TranslatorUiState())
    val state: StateFlow<TranslatorUiState> = _state.asStateFlow()
    private var translateJob: Job? = null

    init { prepareModel() }

    fun prepareModel() {
        val target = _state.value.target
        _state.update { it.copy(modelStatus = ModelStatus.Downloading, message = null) }
        viewModelScope.launch {
            try {
                engine.prepare(target)
                _state.update { it.copy(modelStatus = ModelStatus.Ready) }
                translate(immediate = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(modelStatus = ModelStatus.Failed, message = "Couldn't download the language pack. Connect to the internet once and try again.")
                }
            }
        }
    }

    fun setMode(mode: InputMode) = _state.update { it.copy(mode = mode, message = null) }

    fun setTarget(target: TargetLanguage) {
        if (target == _state.value.target) return
        _state.update { it.copy(target = target, output = "") }
        prepareModel()
    }

    fun onInput(text: String) {
        _state.update { it.copy(input = text) }
        translate(immediate = false)
    }

    fun clear() {
        translateJob?.cancel()
        _state.update { it.copy(input = "", output = "", translating = false) }
    }

    fun onSpeechResult(text: String?) {
        if (text.isNullOrBlank()) {
            _state.update { it.copy(message = "Didn't catch that. Try again and speak clearly in German.") }
            return
        }
        _state.update { it.copy(input = text, message = null) }
        translate(immediate = true)
    }

    fun showMessage(message: String) = _state.update { it.copy(message = message) }

    fun scanBitmap(bitmap: Bitmap, rotation: Int) = scan { engine.readText(bitmap, rotation) }
    fun scanUri(context: Context, uri: Uri) = scan { engine.readText(context, uri) }

    private fun scan(read: suspend () -> String) {
        _state.update { it.copy(scanning = true, message = null) }
        viewModelScope.launch {
            try {
                val text = read().trim()
                if (text.isEmpty()) {
                    _state.update { it.copy(scanning = false, message = "No text found. Hold the camera steady and closer to the text.") }
                } else {
                    _state.update { it.copy(scanning = false, input = text) }
                    translate(immediate = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(scanning = false, message = "Couldn't read the image. Please try again.") }
            }
        }
    }

    private fun translate(immediate: Boolean) {
        translateJob?.cancel()
        translateJob = viewModelScope.launch {
            if (!immediate) delay(350)
            val s = _state.value
            if (s.modelStatus != ModelStatus.Ready) return@launch
            if (s.input.isBlank()) {
                _state.update { it.copy(output = "", translating = false) }
                return@launch
            }
            _state.update { it.copy(translating = true) }
            try {
                val out = engine.translate(s.input, s.target)
                _state.update { it.copy(output = out, translating = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(translating = false, message = "Translation failed. Please try again.") }
            }
        }
    }

    override fun onCleared() {
        engine.close()
    }
}
