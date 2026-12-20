package com.nova.keyboard

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import android.os.Build

class VoiceInputActivity : Activity() {
    private var recognizer: SpeechRecognizer? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41); return
        }
        begin()
    }
    private fun begin() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { Toast.makeText(this,"Распознавание речи недоступно на устройстве",Toast.LENGTH_LONG).show(); finish(); return }
        recognizer=SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object: RecognitionListener {
            override fun onReadyForSpeech(params:Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB:Float) {}
            override fun onBufferReceived(buffer:ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error:Int) { finish() }
            override fun onResults(results:Bundle?) {
                val words=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!words.isNullOrEmpty()) NovaInputMethodService.insertVoiceText(words[0])
                finish()
            }
            override fun onPartialResults(partialResults:Bundle?) {}
            override fun onEvent(eventType:Int,params:Bundle?) {}
        })
        val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (NovaInputMethodService.currentLanguage=="ru") "ru-RU" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT,"Говорите…")
        }
        recognizer?.startListening(intent)
    }
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if (requestCode==41 && grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED) begin() else finish()
    }
    override fun onDestroy() { recognizer?.destroy(); super.onDestroy() }
}
