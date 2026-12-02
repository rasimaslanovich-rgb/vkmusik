package com.vkmusic.car

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class PlayerController(private val app: App) {
val player: ExoPlayer = ExoPlayer.Builder(app)
.setAudioAttributes(
AudioAttributes.Builder()
.setUsage(C.USAGE_MEDIA)
.setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
.build(), true
)
.setHandleAudioBecomingNoisy(true)
.setWakeMode(C.WAKE_MODE_LOCAL)
.build()

var queue by mutableStateOf<List<Track>>(emptyList())
private set
var current by mutableStateOf<Track?>(null)
private set
var playing by mutableStateOf(false)
private set
var position by mutableLongStateOf(0L)
private set
var duration by mutableLongStateOf(0L)
private set
var shuffle by mutableStateOf(false)
private set
var repeat by mutableStateOf(false)
private set
var error by mutableStateOf<String?>(null)

private var idx = 0
private var job: Job? = null

init {
player.addListener(object : Player.Listener {
override fun onIsPlayingChanged(isPlaying: Boolean) {
playing = isPlaying
}

override fun onPlaybackStateChanged(playbackState: Int) {
if (player.duration > 0) duration = player.duration
if (playbackState == Player.STATE_ENDED) autoNext()
}

override fun onPlayerError(e: PlaybackException) {
error = "Ошибка воспроизведения: " + e.errorCodeName
}
})
}

fun play(list: List<Track>, index: Int) {
if (list.isEmpty()) return
queue = list
idx = index.coerceIn(0, list.size - 1)
startCurrent()
}

private fun startCurrent() {
val t = queue.getOrNull(idx) ?: return
current = t
error = "Загрузка трека…"
position = 0L
duration = 0L
app.store.addRecent(t)
job?.cancel()
job = app.scope.launch {
try {
val path = app.tg.localPath(t)
val mi = MediaItem.Builder()
.setMediaId(t.id)
.setUri(Uri.fromFile(File(path)))
.setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).build())
.build()
player.setMediaItem(mi)
player.prepare()
player.playWhenReady = true
error = null
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
error = "Не удалось загрузить трек: " + (e.message ?: "")
}
}
}

private fun autoNext() {
if (queue.isEmpty()) return
if (repeat || shuffle || idx < queue.size - 1) next()
}

fun toggle() {
if (player.isPlaying) player.pause() else player.play()
}

fun next() {
if (queue.isEmpty()) return
idx = if (shuffle && queue.size > 1) {
var n = idx
while (n == idx) n = queue.indices.random()
n
} else {
(idx + 1) % queue.size
}
startCurrent()
}

fun prev() {
if (queue.isEmpty()) return
if (position > 3000L) {
player.seekTo(0L)
return
}
idx = (idx - 1 + queue.size) % queue.size
startCurrent()
}

fun seek(ms: Long) = player.seekTo(ms)

fun toggleShuffle() {
shuffle = !shuffle
}

fun toggleRepeat() {
repeat = !repeat
}

fun stop() {
job?.cancel()
player.stop()
player.clearMediaItems()
current = null
queue = emptyList()
error = null
}

fun tick() {
position = player.currentPosition
if (player.duration > 0) duration = player.duration
}
}
