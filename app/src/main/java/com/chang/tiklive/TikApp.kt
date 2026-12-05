package com.chang.tiklive

import android.app.Application

class TikApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LiveHub.init(this)
    }
}
