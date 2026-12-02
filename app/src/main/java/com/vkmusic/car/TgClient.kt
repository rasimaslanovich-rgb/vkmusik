package com.vkmusic.car

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.exoplayer.offline.Download
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class TgAuth { START, NEED_API, WAIT_PHONE, WAIT_CODE, WAIT_PASSWORD, READY, OTHER, CLOSED }

class TgChat(val id: Long, val title: String)

class TgClient(private val app: App) {
private val prefs = app.getSharedPreferences("tg", Context.MODE_PRIVATE)
private val paths = app.getSharedPreferences("tg_paths", Context.MODE_PRIVATE)
private var client: Client? = null
private val watch = ConcurrentHashMap<Int, String>()

var apiId by mutableStateOf(prefs.getInt("api_id", 0))
private set
var apiHash by mutableStateOf(prefs.getString("api_hash", "") ?: "")
private set
var auth by mutableStateOf(TgAuth.START)
var authInfo by mutableStateOf("")

fun saveApi(id: Int, hash: String) {
prefs.edit().putInt("api_id", id).putString("api_hash", hash).apply()
apiId = id
apiHash = hash
authInfo = ""
if (client == null) start() else onAuth(TdApi.AuthorizationStateWaitTdlibParameters())
}

fun start() {
if (apiId == 0 || apiHash.isBlank()) {
auth = TgAuth.NEED_API
return
}
if (client != null) return
auth = TgAuth.START
client = Client.create({ o -> onUpdate(o) }, null, null)
}

private fun onUpdate(o: TdApi.Object) {
if (o is TdApi.UpdateAuthorizationState) {
onAuth(o.authorizationState)
} else if (o is TdApi.UpdateFile) {
val tid = watch[o.file.id] ?: return
val total = if (o.file.size > 0) o.file.size else o.file.expectedSize
if (total > 0) {
val pc = (o.file.local.downloadedSize * 100 / total).toInt().coerceIn(0, 99)
app.dl[tid] = DlState(Download.STATE_DOWNLOADING, pc)
}
}
}

private fun onAuth(s: TdApi.AuthorizationState) {
if (s is TdApi.AuthorizationStateWaitTdlibParameters) {
val p = TdApi.SetTdlibParameters()
p.apiId = apiId
p.apiHash = apiHash
p.databaseDirectory = File(app.filesDir, "tdlib").absolutePath
p.filesDirectory = File(app.filesDir, "tdfiles").absolutePath
p.databaseEncryptionKey = ByteArray(0)
p.useFileDatabase = true
p.useChatInfoDatabase = true
p.useMessageDatabase = true
p.useSecretChats = false
p.systemLanguageCode = "ru"
p.deviceModel = "Teyes CC3L"
p.systemVersion = Build.VERSION.RELEASE
p.applicationVersion = "1.1"
client?.send(p) { r ->
if (r is TdApi.Error) {
authInfo = r.message
auth = TgAuth.NEED_API
}
}
} else if (s is TdApi.AuthorizationStateWaitPhoneNumber) {
auth = TgAuth.WAIT_PHONE
} else if (s is TdApi.AuthorizationStateWaitCode) {
auth = TgAuth.WAIT_CODE
} else if (s is TdApi.AuthorizationStateWaitPassword) {
auth = TgAuth.WAIT_PASSWORD
} else if (s is TdApi.AuthorizationStateReady) {
authInfo = ""
auth = TgAuth.READY
} else if (s is TdApi.AuthorizationStateClosed) {
client = null
auth = TgAuth.START
start()
} else if (s is TdApi.AuthorizationStateClosing || s is TdApi.AuthorizationStateLoggingOut) {
auth = TgAuth.START
} else {
auth = TgAuth.OTHER
}
}

private fun sendAuth(f: TdApi.Function<*>) {
authInfo = ""
client?.send(f) { r ->
if (r is TdApi.Error) authInfo = r.message
}
}

fun sendPhone(phone: String) {
val f = TdApi.SetAuthenticationPhoneNumber()
f.phoneNumber = phone
sendAuth(f)
}

fun sendCode(code: String) {
val f = TdApi.CheckAuthenticationCode()
f.code = code
sendAuth(f)
}

fun sendPassword(pw: String) {
val f = TdApi.CheckAuthenticationPassword()
f.password = pw
sendAuth(f)
}

fun logout() {
sendAuth(TdApi.LogOut())
}

suspend fun req(f: TdApi.Function<*>): TdApi.Object = suspendCancellableCoroutine { c ->
val cl = client
if (cl == null) {
c.resumeWithException(Exception("Telegram не запущен"))
} else {
cl.send(f) { r ->
if (r is TdApi.Error) c.resumeWithException(Exception(r.message)) else c.resume(r)
}
}
}

private fun toTrack(m: TdApi.Message): Track? {
val c = m.content as? TdApi.MessageAudio ?: return null
val a = c.audio
val title = a.title.orEmpty().ifBlank { a.fileName.orEmpty().substringBeforeLast('.') }.ifBlank { "Без названия" }
val artist = a.performer.orEmpty().ifBlank { "Неизвестный исполнитель" }
return Track("${m.chatId}_${m.id}", title, artist, a.duration, "tgr:" + a.audio.remote.id, null)
}

private fun msgs(r: TdApi.Object): List<Track> {
val arr: Array<TdApi.Message> = when (r) {
is TdApi.FoundMessages -> r.messages
is TdApi.Messages -> r.messages
is TdApi.FoundChatMessages -> r.messages
else -> emptyArray()
}
return arr.mapNotNull { toTrack(it) }
}

suspend fun audioSearch(query: String): List<Track> {
val f = TdApi.SearchMessages()
f.query = query
f.offset = ""
f.limit = 50
f.filter = TdApi.SearchMessagesFilterAudio()
return msgs(req(f))
}

suspend fun chatAudio(chatId: Long): List<Track> {
val f = TdApi.SearchChatMessages()
f.chatId = chatId
f.query = ""
f.fromMessageId = 0L
f.offset = 0
f.limit = 100
f.filter = TdApi.SearchMessagesFilterAudio()
return msgs(req(f))
}

suspend fun myAudio(): List<Track> {
val me = req(TdApi.GetMe()) as TdApi.User
val cp = TdApi.CreatePrivateChat()
cp.userId = me.id
cp.force = true
val chat = req(cp) as TdApi.Chat
val saved = chatAudio(chat.id)
val all = try { audioSearch("") } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
val seen = HashSet<String>()
return (saved + all).filter { seen.add(it.id) }
}

suspend fun chats(): List<TgChat> {
val lc = TdApi.LoadChats()
lc.chatList = TdApi.ChatListMain()
lc.limit = 100
try { req(lc) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
val gc = TdApi.GetChats()
gc.chatList = TdApi.ChatListMain()
gc.limit = 100
val ids = (req(gc) as TdApi.Chats).chatIds
val out = ArrayList<TgChat>()
for (id in ids) {
try {
val g = TdApi.GetChat()
g.chatId = id
val ch = req(g) as TdApi.Chat
out.add(TgChat(ch.id, ch.title))
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
}
}
return out
}

private suspend fun remoteFile(t: Track): TdApi.File {
val g = TdApi.GetRemoteFile()
g.remoteFileId = t.url.removePrefix("tgr:")
g.fileType = TdApi.FileTypeAudio()
return req(g) as TdApi.File
}

private suspend fun fetch(fileId: Int): String {
val d = TdApi.DownloadFile()
d.fileId = fileId
d.priority = 32
d.offset = 0L
d.limit = 0L
d.synchronous = true
val f = req(d) as TdApi.File
val p = f.local.path
if (p.isNullOrEmpty() || !f.local.isDownloadingCompleted) throw Exception("Не удалось загрузить файл")
return p
}

suspend fun localPath(t: Track): String {
val saved = paths.getString(t.id, null)
if (saved != null && File(saved).exists()) return saved
val rf = remoteFile(t)
return fetch(rf.id)
}

suspend fun download(t: Track) {
app.dl[t.id] = DlState(Download.STATE_DOWNLOADING, 0)
var fid = 0
try {
val rf = remoteFile(t)
fid = rf.id
watch[fid] = t.id
val p = fetch(fid)
val dir = File(app.filesDir, "music")
dir.mkdirs()
val ext = p.substringAfterLast('.', "mp3")
val dst = File(dir, t.id.replace("-", "m") + "." + ext)
File(p).copyTo(dst, true)
paths.edit().putString(t.id, dst.absolutePath).apply()
app.store.addDownloaded(t)
app.dl[t.id] = DlState(Download.STATE_COMPLETED, 100)
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
app.dl[t.id] = DlState(Download.STATE_FAILED, 0)
} finally {
if (fid != 0) watch.remove(fid)
}
}

fun deleteLocal(t: Track) {
val p = paths.getString(t.id, null)
if (p != null) File(p).delete()
paths.edit().remove(t.id).apply()
}
}
