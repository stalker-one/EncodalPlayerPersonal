package com.example.encodalplayerpersonal

import android.app.Application
import com.example.encodalplayerpersonal.data.local.MediaDatabase
import com.example.encodalplayerpersonal.data.local.PlayerPreferences
import com.example.encodalplayerpersonal.data.repository.MediaRepository
import com.example.encodalplayerpersonal.data.repository.MediaStoreRepository

class AppContainer(application: Application) {
  private val database by lazy { MediaDatabase.getInstance(application) }
  val mediaRepository by lazy { MediaRepository(application, database.mediaDao()) }
  val mediaStoreRepository by lazy { MediaStoreRepository(application) }
  val playerPreferences by lazy { PlayerPreferences(application) }
}

class EncodalApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { t, e ->
      runCatching {
        java.io.File(filesDir, "last_crash.txt").writeText(android.util.Log.getStackTraceString(e).take(4000))
        getSharedPreferences("startup", MODE_PRIVATE).edit().putBoolean("skip_intro", true).commit()
      }
      previous?.uncaughtException(t, e)
    }
    container = AppContainer(this)
  }
}
