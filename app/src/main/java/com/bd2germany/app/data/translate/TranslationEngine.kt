package com.bd2germany.app.data.translate

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

enum class TargetLanguage(val label: String, val mlKitCode: String, val localeTag: String) {
    English("English", TranslateLanguage.ENGLISH, "en"),
    Bangla("বাংলা", TranslateLanguage.BENGALI, "bn-BD"),
}

/**
 * Free, on-device German translation and text recognition with Google ML Kit.
 * Language packs (~30 MB each) download once, then everything works offline.
 */
class TranslationEngine {
    private val translators = mutableMapOf<TargetLanguage, Translator>()
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private fun translator(target: TargetLanguage): Translator = translators.getOrPut(target) {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.GERMAN)
                .setTargetLanguage(target.mlKitCode)
                .build(),
        )
    }

    suspend fun prepare(target: TargetLanguage) {
        translator(target).downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
    }

    suspend fun translate(text: String, target: TargetLanguage): String =
        if (text.isBlank()) "" else translator(target).translate(text).await()

    suspend fun readText(bitmap: Bitmap, rotationDegrees: Int): String =
        recognizer.process(InputImage.fromBitmap(bitmap, rotationDegrees)).await().text

    suspend fun readText(context: Context, uri: Uri): String =
        recognizer.process(InputImage.fromFilePath(context, uri)).await().text

    fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
        recognizer.close()
    }
}
