package com.example.voicewhatsappassistant

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat

class VoiceListeningService : Service() {

    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerIntent: Intent? = null
    private var isListening = false
    private var isManuallyStopped = false

    companion object {
        const val CHANNEL_ID = "VoiceAssistantServiceChannel"
        const val TAG = "VoiceListeningService"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initSpeechRecognizer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Voice WhatsApp Assistant")
            .setContentText("Listening for commands...")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(1, notification)
        
        isManuallyStopped = false
        startListening()
        return START_STICKY
    }

    private fun initSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000)
        }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                updateStatus("Listening...")
            }

            override fun onBeginningOfSpeech() {
                updateStatus("Hearing...")
            }

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                updateStatus("Processing...")
            }

            override fun onError(error: Int) {
                Log.e(TAG, "Speech Recognizer Error: $error")
                if (!isManuallyStopped) {
                    restartListening()
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val spokenText = matches[0].lowercase()
                    Log.d(TAG, "Recognized: $spokenText")
                    processCommand(spokenText)
                }
                if (!isManuallyStopped && isListening) {
                    restartListening()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun processCommand(text: String) {
        when {
            text.contains("stop listening") -> {
                isListening = false
                updateStatus("Paused Listening")
                Log.d(TAG, "Command: Stop Listening")
            }
            text.contains("start listening") -> {
                isListening = true
                updateStatus("Listening...")
                Log.d(TAG, "Command: Start Listening")
            }
            text.startsWith("send ") && isListening -> {
                val message = text.substringAfter("send ").trim()
                if (message.isNotEmpty()) {
                    updateStatus("Sending: $message")
                    Log.d(TAG, "Command: Send Message - $message")
                    sendToAccessibility(message)
                }
            }
        }
    }

    private fun sendToAccessibility(message: String) {
        val intent = Intent("com.example.SEND_WHATSAPP_MESSAGE")
        intent.putExtra("MESSAGE", message)
        sendBroadcast(intent)
    }

    private fun startListening() {
        if (!isManuallyStopped) {
            isListening = true
            speechRecognizer?.startListening(recognizerIntent)
        }
    }

    private fun restartListening() {
        speechRecognizer?.stopListening()
        speechRecognizer?.startListening(recognizerIntent)
    }

    private fun updateStatus(status: String) {
        val intent = Intent("com.example.UPDATE_STATUS")
        intent.putExtra("STATUS", status)
        sendBroadcast(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Voice Assistant Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isManuallyStopped = true
        speechRecognizer?.destroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
