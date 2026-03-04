package com.example.voicewhatsappassistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppAccessibilityService : AccessibilityService() {

    private var messageToSend: String? = null

    companion object {
        const val TAG = "WhatsAppAccessibility"
        const val WHATSAPP_CLIENT_PACKAGE = "com.whatsapp"
    }

    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val message = intent?.getStringExtra("MESSAGE")
            if (!message.isNullOrEmpty()) {
                Log.d(TAG, "Received message to send: $message")
                messageToSend = message
                processWhatsAppUI()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter("com.example.SEND_WHATSAPP_MESSAGE")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(commandReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(commandReceiver, filter)
        }
        
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.flags = AccessibilityServiceInfo.DEFAULT or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        info.packageNames = arrayOf(WHATSAPP_CLIENT_PACKAGE)
        this.serviceInfo = info
        Log.d(TAG, "Accessibility Service Connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (messageToSend != null && event?.packageName == WHATSAPP_CLIENT_PACKAGE) {
            processWhatsAppUI()
        }
    }

    private fun processWhatsAppUI() {
        if (messageToSend == null) return
        
        val rootNode = rootInActiveWindow ?: return
        
        // Find input field for message
        val edtNodes = rootNode.findAccessibilityNodeInfosByViewId("com.whatsapp:id/entry")
        if (edtNodes != null && edtNodes.isNotEmpty()) {
            val inputNode = edtNodes[0]
            val arguments = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, messageToSend)
            }
            val success = inputNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
            Log.d(TAG, "Set text success: $success")

            if (success) {
                // Find and click send button
                val sendNodes = rootNode.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")
                if (sendNodes != null && sendNodes.isNotEmpty()) {
                    val sendNode = sendNodes[0]
                    val clicked = sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    Log.d(TAG, "Click send success: $clicked")
                    if (clicked) {
                        messageToSend = null // Reset after sending
                    }
                } else {
                    Log.w(TAG, "Send button not found.")
                }
            }
        } else {
             Log.w(TAG, "Input field not found.")
        }
    }

    override fun onInterrupt() {
        Log.e(TAG, "Service Interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(commandReceiver)
    }
}
