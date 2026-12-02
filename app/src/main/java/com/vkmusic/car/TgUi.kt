package com.vkmusic.car

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val TgBlue = Color(0xFF229ED9)

@Composable
fun TgRoot(app: App) {
val m = LocalContext.current.resources.displayMetrics
val s = minOf(m.widthPixels / 1280f, m.heightPixels / 720f)
CompositionLocalProvider(LocalDensity provides Density(s, 1f)) {
MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Color.Black, surface = Color(0xFF1E1E26))) {
CompositionLocalProvider(LocalContentColor provides Color.White) {
Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
Box(Modifier.requiredSize(1280.dp, 720.dp)) {
if (app.tg.auth == TgAuth.READY) TgShell(app) else TgLogin(app)
}
}
}
}
}
}

@Composable
fun TgField(value: String, onChange: (String) -> Unit, label: String, pw: Boolean = false, kt: KeyboardType = KeyboardType.Text) {
OutlinedTextField(
value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
visualTransformation = if (pw) PasswordVisualTransformation() else VisualTransformation.None,
keyboardOptions = KeyboardOptions(keyboardType = kt),
modifier = Modifier.fillMaxWidth()
)
}

@Composable
fun TgButton(text: String, onClick: () -> Unit) {
Button(
onClick = onClick,
modifier = Modifier.fillMaxWidth().height(68.dp),
colors = ButtonDefaults.buttonColors(containerColor = TgBlue, contentColor = Color.White)
) { Text(text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun TgLogin(app: App) {
val tg = app.tg
var apiId by remember { mutableStateOf(if (tg.apiId != 0) tg.apiId.toString() else "") }
var apiHash by remember { mutableStateOf(tg.apiHash) }
var phone by remember { mutableStateOf("") }
var code by remember { mutableStateOf("") }
var pw by remember { mutableStateOf("") }
Box(Modifier.fillMaxSize().appBg()) {
Column(
Modifier.align(Alignment.Center).width(640.dp).clip(RoundedCornerShape(32.dp)).background(Panel).padding(36.dp).verticalScroll(rememberScrollState()),
horizontalAlignment = Alignment.CenterHorizontally,
verticalArrangement = Arrangement.spacedBy(14.dp)
) {
Box(Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).background(TgBlue), Alignment.Center) {
Text("TG", fontSize = 34.sp, fontWeight = FontWeight.Bold)
}
Text("Telegram Музыка", fontSize = 36.sp, fontWeight = FontWeight.Bold)
when (tg.auth) {
TgAuth.NEED_API -> {
Text("Получите api_id и api_hash на сайте my.telegram.org (раздел API development tools) и введите их здесь. Данные хранятся только на устройстве.", fontSize = 19.sp, color = Muted)
TgField(apiId, { apiId = it }, "api_id", kt = KeyboardType.Number)
TgField(apiHash, { apiHash = it }, "api_hash")
TgButton("Продолжить") {
val id = apiId.trim().toIntOrNull()
if (id != null && apiHash.isNotBlank()) tg.saveApi(id, apiHash.trim())
}
}
TgAuth.WAIT_PHONE -> {
Text("Введите номер телефона, привязанный к Telegram", fontSize = 19.sp, color = Muted)
TgField(phone, { phone = it }, "Номер телефона, например +79991234567", kt = KeyboardType.Phone)
TgButton("Получить код") { tg.sendPhone(phone.trim()) }
}
TgAuth.WAIT_CODE -> {
Text("Код отправлен в приложение Telegram на другом вашем устройстве", fontSize = 19.sp, color = Muted)
TgField(code, { code = it }, "Код из Telegram", kt = KeyboardType.Number)
TgButton("Войти") { tg.sendCode(code.trim()) }
}
TgAuth.WAIT_PASSWORD -> {
Text("Включена двухэтапная проверка. Введите облачный пароль Telegram", fontSize = 19.sp, color = Muted)
TgField(pw, { pw = it }, "Пароль", pw = true)
TgButton("Войти") { tg.sendPassword(pw) }
}
TgAuth.START -> Text("Подключение к Telegram…", fontSize = 22.sp, color = Muted)
else -> Text("Нужен другой способ входа (" + tg.auth.name + ")", fontSize = 20.sp, color = Muted)
}
if (tg.authInfo.isNotBlank()) Text(tg.authInfo, fontSize = 19.sp, color = Accent)
}
}
}

@Composable
fun TgTopBar(modifier: Modifier) {
val time by produceState("") {
while (true) {
value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
delay(10_000)
}
}
Row(
modifier.fillMaxWidth().height(80.dp).padding(horizontal = 40.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(28.dp)
) {
Icon(Icons.Default.Home, null, Modifier.size(38.dp), tint = Color.White)
Text(time, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(TgBlue), Alignment.Center) {
Text("TG", fontSize = 20.sp, fontWeight = FontWeight.Bold)
}
Text("Telegram Музыка", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.offset((-14).dp, 0.dp))
}
}

@Composable
fun TgShell(app: App) {
var screen by remember { mutableStateOf(Screen.NOW) }
val c = app.player
LaunchedEffect(Unit) { while (true) { c.tick(); delay(500) } }
val go = { screen = Screen.NOW }
Box(Modifier.fillMaxSize().appBg()) {
TgTopBar(Modifier.align(Alignment.TopStart))
Sidebar(screen, { screen = it }, Modifier.align(Alignment.TopStart).offset(12.dp, 98.dp))
Box(Modifier.fillMaxSize().padding(start = 247.dp, top = 92.dp, end = 24.dp, bottom = 122.dp)) {
when (screen) {
Screen.NOW -> NowPlaying(app)
Screen.SEARCH -> TgSearch(app, go)
Screen.MY -> TgMusic(app, false, go)
Screen.DOWNLOADS -> TgMusic(app, true, go)
Screen.FAV -> TgSaved(app, "Избранное", app.store.favorites, go)
Screen.RECENT -> TgSaved(app, "Недавно прослушанные", app.store.recent, go)
Screen.PLAYLISTS -> TgChats(app, go)
Screen.SETTINGS -> TgSettings(app)
}
}
BottomBar(screen, { screen = it }, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
}
}

@Composable
fun TgMusic(app: App, startDl: Boolean, openNow: () -> Unit) {
var onlyDl by remember { mutableStateOf(startDl) }
var items by remember { mutableStateOf<List<Track>?>(null) }
var err by remember { mutableStateOf<String?>(null) }
LaunchedEffect(Unit) {
try {
items = app.tg.myAudio()
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
err = e.message ?: "Нет связи с Telegram"
}
}
val done = app.store.downloaded.filter { app.isDownloaded(it.id) }
val shown = if (onlyDl) done else (items ?: emptyList())
Column(Modifier.fillMaxSize()) {
Header(if (onlyDl) "Скачанное" else "Моя музыка") {
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Chip("Все", !onlyDl) { onlyDl = false }
Chip("Скачанные", onlyDl) { onlyDl = true }
}
}
if (!onlyDl && items == null && err == null) Msg("Загрузка…")
if (!onlyDl && err != null) Msg("Не удалось загрузить: " + err + ". Скачанные треки доступны без интернета.")
if (!onlyDl && items?.isEmpty() == true) Msg("Аудио в Избранном Telegram не найдено. Перешлите музыку себе в Избранное или откройте чаты и каналы во вкладке Плейлисты.")
if (onlyDl && done.isEmpty()) Msg("Пока ничего не скачано. Нажмите на иконку скачивания у трека.")
TrackRows(app, shown, Modifier.weight(1f)) { i -> app.player.play(shown, i); openNow() }
}
}

@Composable
fun TgSaved(app: App, title: String, list: List<Track>, openNow: () -> Unit) {
Column(Modifier.fillMaxSize()) {
Header(title)
if (list.isEmpty()) Msg("Пока пусто")
TrackRows(app, list, Modifier.weight(1f)) { i -> app.player.play(list, i); openNow() }
}
}

@Composable
fun TgSearch(app: App, openNow: () -> Unit) {
var q by remember { mutableStateOf("") }
var res by remember { mutableStateOf<List<Track>>(emptyList()) }
var msg by remember { mutableStateOf("") }
val scope = rememberCoroutineScope()
val kb = LocalSoftwareKeyboardController.current
fun run() {
if (q.isBlank()) return
scope.launch {
msg = "Поиск…"
try {
res = app.tg.audioSearch(q.trim())
msg = if (res.isEmpty()) "Ничего не найдено" else ""
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
msg = e.message ?: "Ошибка поиска"
}
}
}
Column(Modifier.fillMaxSize()) {
OutlinedTextField(
value = q, onValueChange = { q = it }, singleLine = true,
label = { Text("Поиск музыки в ваших чатах и каналах") },
keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
keyboardActions = KeyboardActions(onSearch = { kb?.hide(); run() }),
modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
)
if (msg.isNotEmpty()) Msg(msg)
TrackRows(app, res, Modifier.weight(1f)) { i -> app.player.play(res, i); openNow() }
}
}

@Composable
fun TgChats(app: App, openNow: () -> Unit) {
var chats by remember { mutableStateOf<List<TgChat>?>(null) }
var err by remember { mutableStateOf<String?>(null) }
var open by remember { mutableStateOf<TgChat?>(null) }
var tracks by remember { mutableStateOf<List<Track>?>(null) }
LaunchedEffect(Unit) {
try {
chats = app.tg.chats()
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
err = e.message ?: "Ошибка"
}
}
LaunchedEffect(open) {
val p = open
tracks = null
if (p != null) {
try {
tracks = app.tg.chatAudio(p.id)
} catch (e: CancellationException) {
throw e
} catch (e: Exception) {
err = e.message ?: "Ошибка"
}
}
}
val p = open
Column(Modifier.fillMaxSize()) {
if (p == null) {
Header("Чаты и каналы")
if (chats == null && err == null) Msg("Загрузка…")
err?.let { Msg("Не удалось загрузить: " + it) }
LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
itemsIndexed(chats ?: emptyList()) { _, ch ->
Row(
Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(16.dp)).clickable { open = ch }.padding(horizontal = 18.dp),
verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)
) {
Cover(null, Modifier.size(50.dp), 10)
Text(ch.title, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
}
}
}
} else {
Header(p.title) { Chip("← Назад", false) { open = null } }
val tr = tracks
if (tr == null) Msg("Загрузка…")
else if (tr.isEmpty()) Msg("В этом чате нет аудиофайлов")
else TrackRows(app, tr, Modifier.weight(1f)) { i -> app.player.play(tr, i); openNow() }
}
}
}

@Composable
fun TgSettings(app: App) {
val ctx = LocalContext.current
val scope = rememberCoroutineScope()
var info by remember { mutableStateOf<UpdateInfo?>(null) }
var status by remember { mutableStateOf("") }
var prog by remember { mutableStateOf(-1) }
val btn = ButtonDefaults.buttonColors(containerColor = Color(0x1FFFFFFF), contentColor = Color.White)
Column(Modifier.fillMaxSize()) {
Header("Настройки")
Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
SettingsCard(Modifier.fillMaxWidth(), "Аккаунт") {
Text("Вход в Telegram выполнен", fontSize = 21.sp, color = Ink)
Button(onClick = { app.player.stop(); app.tg.logout() }, colors = btn) { Text("Выйти", fontSize = 21.sp) }
}
SettingsCard(Modifier.fillMaxWidth(), "Загрузки") {
Text("Скачано треков: " + app.store.downloaded.count { app.isDownloaded(it.id) }, fontSize = 21.sp, color = Ink)
Button(onClick = { app.store.downloaded.toList().forEach { app.removeDownload(it.id) } }, colors = btn) {
Text("Удалить все загрузки", fontSize = 21.sp)
}
}
}
SettingsCard(Modifier.weight(1f).fillMaxSize(), "Обновление приложения") {
Text("Установлена версия: " + Updater.installedName(ctx), fontSize = 21.sp, color = Ink)
OutlinedTextField(
value = app.store.updateUrl, onValueChange = { app.store.saveUpdateUrl(it) },
label = { Text("Ссылка на version.json в облаке") }, singleLine = true, modifier = Modifier.fillMaxWidth()
)
Button(onClick = {
scope.launch {
status = "Проверка…"
try {
val i = Updater.check(app.store.updateUrl.trim())
info = i
status = if (i.code > Updater.installedCode(ctx)) "Доступна " + i.name + ". " + i.changes else "Установлена последняя версия"
} catch (e: Exception) { status = "Ошибка: " + e.message }
}
}, colors = btn) { Text("Проверить обновления", fontSize = 21.sp) }
if (status.isNotEmpty()) Text(status, fontSize = 19.sp, color = Muted)
val i = info
if (i != null && i.code > Updater.installedCode(ctx)) {
Button(onClick = {
scope.launch {
try {
prog = 0
val f = Updater.download(ctx, i) { prog = it }
prog = -1
Updater.install(ctx, f)
} catch (e: Exception) { prog = -1; status = "Ошибка загрузки: " + e.message }
}
}, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)) {
Text("Скачать и установить", fontSize = 21.sp)
}
}
if (prog >= 0) Text("Скачивание… " + prog + "%", fontSize = 19.sp, color = Accent)
}
}
}
}
