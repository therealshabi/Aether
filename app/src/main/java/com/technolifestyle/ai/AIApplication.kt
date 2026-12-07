package com.technolifestyle.ai

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.initialize

class AIApplication : Application() {
	override fun onCreate() {
		super.onCreate()
		rememberAppContext(this)
		Firebase.initialize(this)
		AppCheckInitializer.install()
	}
}
