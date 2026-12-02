package com.vkmusic.car

import android.app.Application
import androidx.compose.runtime.mutableStateMapOf
import androidx.media3.exoplayer.offline.Download
import androidx.media3.session.MediaSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DlState(val state: Int, val percent: Int)

class App : Application() {
lateinit var store: Store
lateinit var tg: TgClient
lateinit var player: PlayerController
val dl = mutableStateMapOf<String, DlState>()
val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

override fun onCreate() {
super.onCreate()
store = Store(this)
tg = TgClient(this)
store.downloaded.forEach { dl[it.id] = DlState(Download.STATE_COMPLETED, 100) }
player = PlayerController(this)
MediaSession.Builder(this, player.player).build()
if (Keys.API_ID != 0 && Keys.API_HASH.isNotBlank() && (tg.apiId != Keys.API_ID || tg.apiHash != Keys.API_HASH)) {
tg.saveApi(Keys.API_ID, Keys.API_HASH)
} else {
tg.start()
}
}

fun download(t: Track) {
scope.launch { tg.download(t) }
}

fun removeDownload(id: String) {
store.downloadedTrack(id)?.let { tg.deleteLocal(it) }
store.removeDownloaded(id)
dl.remove(id)
}

fun isDownloaded(id: String): Boolean = dl[id]?.state == Download.STATE_COMPLETED
}
