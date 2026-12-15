package com.erhanyaman.sari.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.erhanyaman.sari.SariApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val app = application as SariApp
    val messages = app.db.dao().messagesFlow()
    val phoneStatus = MutableStateFlow("")

    fun refreshStatus() {
        viewModelScope.launch { phoneStatus.value = app.phone.shortStatus() }
    }

    fun send(text: String, fromVoice: Boolean = false) {
        if (text.isNotBlank()) app.assistant.submit(text, fromVoice)
    }

    fun clearChat() = viewModelScope.launch { app.db.dao().clearMessages() }
}
