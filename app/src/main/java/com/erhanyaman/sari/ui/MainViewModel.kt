package com.erhanyaman.sari.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.erhanyaman.sari.SariApp

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val app = application as SariApp
}
