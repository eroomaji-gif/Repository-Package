package com.chang.tiklive

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { AppTheme { Root() } }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme())
        darkColorScheme(
            primary = Color(0xFF5CC8F5), onPrimary = Color(0xFF04202F),
            background = Color(0xFF0C1520), surface = Color(0xFF142130),
            onBackground = Color(0xFFE6F1FB), onSurface = Color(0xFFE6F1FB)
        )
    else
        lightColorScheme(
            primary = Color(0xFF0B7FB8), onPrimary = Color.White,
            background = Color(0xFFF3F6FA), surface = Color.White,
            onBackground = Color(0xFF14263A), onSurface = Color(0xFF14263A)
        )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun Root() {
    var tab by remember { mutableIntStateOf(0) }
    val titles = listOf("เชื่อมต่อ", "เสียงอ่าน", "เสียงเอฟเฟกต์", "ข้อความ")
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Text(
                "ตัวอ่านแชตไลฟ์ TikTok",
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                titles.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            when (tab) {
                0 -> ConnectPage()
                1 -> VoicePage()
                2 -> SoundPage()
                else -> LogPage()
            }
        }
    }
}

/* ---------- ชิ้นส่วนที่ใช้ซ้ำ ---------- */

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun SliderRow(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    fmt: (Float) -> String, onChange: (Float) -> Unit
) {
    Column {
        Text("$label  ${fmt(value)}", fontSize = 13.sp)
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range)
    }
}

/* ---------- แท็บเชื่อมต่อ ---------- */

@Composable
fun ConnectPage() {
    val s by LiveHub.settings.collectAsState()
    val st by LiveHub.status.collectAsState()
    val run by LiveHub.running.collectAsState()
    Page {
        Section("เชื่อมต่อไลฟ์") {
            SwitchRow("ใช้เซิร์ฟเวอร์ในแอป (ไม่ต้องมีโฮสต์)", s.builtIn) { v -> LiveHub.update { it.copy(builtIn = v) } }
            if (!s.builtIn) {
                OutlinedTextField(
                    value = s.serverUrl,
                    onValueChange = { v -> LiveHub.update { it.copy(serverUrl = v) } },
                    label = { Text("ที่อยู่เซิร์ฟเวอร์ภายนอก (server.mjs)") },
                    supportingText = { Text("เช่น 192.168.1.20:3000 หรือ https://ชื่อ.onrender.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = s.user,
                onValueChange = { v -> LiveHub.update { it.copy(user = v) } },
                label = { Text("ชื่อผู้ใช้ TikTok ที่กำลังไลฟ์ (ไม่ต้องใส่ @)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = s.signKey,
                onValueChange = { v -> LiveHub.update { it.copy(signKey = v) } },
                label = { Text("Sign API key (ไม่บังคับ)") },
                supportingText = { Text("ใส่เมื่อเชื่อมต่อไม่ได้ ขอคีย์ฟรีตามเอกสารของ tiktok-live-connector") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { LiveHub.connect() }) { Text(if (run) "เชื่อมต่อใหม่" else "เชื่อมต่อ") }
                OutlinedButton(onClick = { LiveHub.disconnect() }) { Text("ตัดการเชื่อมต่อ") }
            }
            Text(st, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
        }
        Section("ทดสอบโดยไม่ต้องไลฟ์") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("chat" to "คอมเมนต์", "gift" to "ของขวัญ", "follow" to "ติดตาม", "join" to "เข้าห้อง")
                    .forEach { (t, l) -> OutlinedButton(onClick = { LiveHub.test(t) }) { Text(l) } }
            }
        }
        Text(
            "การดึงไลฟ์จาก TikTok ทำโดย server.mjs เดิมที่รันอยู่ในแอปนี้เอง (Node.js ฝังในแอป) " +
                "จึงไม่ต้องมีโฮสต์ ต้องต่ออินเทอร์เน็ตบนมือถือเท่านั้น",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )
    }
}

/* ---------- แท็บเสียงอ่าน ---------- */

@Composable
fun VoicePage() {
    val s by LiveHub.settings.collectAsState()
    val hint by LiveHub.speaker.hint.collectAsState()
    Page {
        Section("อ่านออกเสียงเมื่อ") {
            SwitchRow("มีคอมเมนต์", s.ttsChat) { v -> LiveHub.update { it.copy(ttsChat = v) } }
            SwitchRow("มีคนส่งของขวัญ", s.ttsGift) { v -> LiveHub.update { it.copy(ttsGift = v) } }
            SwitchRow("มีคนกดติดตาม", s.ttsFollow) { v -> LiveHub.update { it.copy(ttsFollow = v) } }
            SwitchRow("มีคนเข้ามาในไลฟ์", s.ttsJoin) { v -> LiveHub.update { it.copy(ttsJoin = v) } }
            SwitchRow("อ่านชื่อคนพูดด้วย", s.readName) { v -> LiveHub.update { it.copy(readName = v) } }
        }
        Section("เสียง") {
            VoicePicker(s.voice) { v -> LiveHub.update { it.copy(voice = v) } }
            if (hint.isNotEmpty()) Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            SliderRow("ความเร็ว", s.rate, 0.6f..1.8f, { "%.2f".format(it) }) { v -> LiveHub.update { it.copy(rate = v) } }
            SliderRow("ระดับเสียง", s.pitch, 0.5f..1.8f, { "%.2f".format(it) }) { v -> LiveHub.update { it.copy(pitch = v) } }
            SliderRow("ความดัง", s.volume, 0f..1f, { "%.2f".format(it) }) { v -> LiveHub.update { it.copy(volume = v) } }
            SliderRow("อ่านไม่เกินกี่ตัวอักษร", s.maxLen.toFloat(), 20f..250f, { it.roundToInt().toString() }) { v ->
                LiveHub.update { it.copy(maxLen = v.roundToInt()) }
            }
            SliderRow("คิวค้างสูงสุด (เกินแล้วทิ้งข้อความเก่า)", s.queueMax.toFloat(), 1f..20f, { it.roundToInt().toString() }) { v ->
                LiveHub.update { it.copy(queueMax = v.roundToInt()) }
            }
            OutlinedTextField(
                value = s.block,
                onValueChange = { v -> LiveHub.update { it.copy(block = v) } },
                label = { Text("คำที่ไม่อ่าน (คั่นด้วยจุลภาค)") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun VoicePicker(current: String, onPick: (String) -> Unit) {
    val voices by LiveHub.speaker.voices.collectAsState()
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(current.ifEmpty { "อัตโนมัติ (ไทย)" }) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("อัตโนมัติ (ไทย)") }, onClick = { onPick(""); open = false })
            voices.forEach { n ->
                DropdownMenuItem(text = { Text(n) }, onClick = { onPick(n); open = false })
            }
        }
    }
}

/* ---------- แท็บเสียงเอฟเฟกต์ ---------- */

private val SOUND_TYPES = listOf(
    "gift" to "มีของขวัญ (ใส่ชื่อของขวัญ เว้นว่าง = ทุกชิ้น)",
    "chat" to "คอมเมนต์มีคำว่า",
    "cmd" to "คอมเมนต์ขึ้นต้นด้วยคำสั่ง เช่น !เสียง1",
    "follow" to "มีคนติดตาม",
    "join" to "มีคนเข้าห้อง"
)

@Composable
fun SoundPage() {
    val rules by LiveHub.board.rules.collectAsState()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var type by remember { mutableStateOf("gift") }
    var value by remember { mutableStateOf("") }
    var vol by remember { mutableStateOf(1f) }
    var cd by remember { mutableStateOf("3") }
    var msg by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) uri = u
    }
    Page {
        Section("เพิ่มเสียงเอฟเฟกต์ / เสียงมีม") {
            OutlinedButton(onClick = { pick.launch(arrayOf("audio/*")) }) {
                Text(if (uri == null) "เลือกไฟล์เสียง (mp3, wav, ogg)" else "เลือกไฟล์แล้ว ✓ (แตะเพื่อเปลี่ยน)")
            }
            Text("ให้ดังเมื่อ", fontSize = 13.sp)
            SOUND_TYPES.forEach { (k, l) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = type == k, onClick = { type = k })
                    Text(l, fontSize = 13.sp)
                }
            }
            OutlinedTextField(
                value = value, onValueChange = { value = it },
                label = { Text("ชื่อของขวัญ / คำ / คำสั่ง") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            SliderRow("ความดัง", vol, 0f..1f, { "%.2f".format(it) }) { vol = it }
            OutlinedTextField(
                value = cd, onValueChange = { cd = it },
                label = { Text("เว้นระหว่างการเล่นซ้ำ (วินาที)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                val u = uri
                when {
                    u == null -> msg = "เลือกไฟล์เสียงก่อน"
                    (type == "chat" || type == "cmd") && value.isBlank() -> msg = "ใส่คำหรือคำสั่งที่จะให้เสียงดัง"
                    else -> LiveHub.board.add(u, type, value.trim(), vol, cd.toFloatOrNull() ?: 0f) { ok ->
                        msg = if (ok) "เพิ่มเสียงแล้ว" else "บันทึกเสียงไม่ได้"
                        if (ok) { uri = null; value = "" }
                    }
                }
            }) { Text("เพิ่มเสียง") }
            if (msg.isNotEmpty()) Text(msg, fontSize = 13.sp)
        }
        Section("เสียงที่ตั้งไว้") {
            if (rules.isEmpty()) Text("ยังไม่มีเสียง", fontSize = 13.sp)
            rules.forEach { r ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        val label = SOUND_TYPES.firstOrNull { it.first == r.type }?.second?.substringBefore(" (") ?: r.type
                        Text(
                            label + (if (r.value.isNotEmpty()) ": ${r.value}" else "") + " · เว้น ${r.cd} วิ",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                        )
                    }
                    OutlinedButton(onClick = { LiveHub.board.play(r, ignoreCooldown = true) }) { Text("ลอง") }
                    Box(Modifier.padding(start = 6.dp)) {
                        OutlinedButton(onClick = { LiveHub.board.remove(r.id) }) { Text("ลบ") }
                    }
                }
            }
        }
    }
}

/* ---------- แท็บข้อความ ---------- */

@Composable
fun LogPage() {
    val log by LiveHub.log.collectAsState()
    Page {
        Section("ข้อความล่าสุด") {
            if (log.isEmpty()) Text("ยังไม่มีข้อความ", fontSize = 13.sp)
            log.forEach { Text(it, fontSize = 13.sp) }
        }
    }
}
