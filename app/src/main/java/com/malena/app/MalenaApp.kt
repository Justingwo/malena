package com.malena.app

import android.app.Application
import com.malena.app.data.DownloadManager
import com.malena.app.data.ServerRepository

class MalenaApp : Application() {

    lateinit var serverRepository: ServerRepository
        private set

    lateinit var downloadManager: DownloadManager
        private set

    override fun onCreate() {
        super.onCreate()
        serverRepository = ServerRepository(this)
        downloadManager = DownloadManager.get(this)
    }
}
