package com.example.tvremote

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val KeyBg = Color(0xFF2A3037)
private val KeyDown = Color(0xFF414C58)
private val Accent = Color(0xFF7FD6C2)
private val Dim = Color(0xFF8B97A3)

class MainActivity : ComponentActivity() {
    private lateinit var tv: TvClient
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tv = TvHolder.get(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, onPrimary = Color(0xFF0D2A24),
                background = Color(0xFF1B1F24), surface = Color(0xFF1B1F24))) {
                Surface(Modifier.fillMaxSize()) { App(tv) }
            }
        }
    }
    override fun onStart() {
        super.onStart()
        if (tv.ip.isNotBlank() && !tv.connected) tv.connect()
    }
}

// ---------- Drawn icons (no font or icon-library dependency) ----------

enum class Ic { Power, Up, Down, Left, Right, Play, Pause, Stop, Rew, FF, Plus, Minus, Mute, Home, Back, Menu, Source, RemoteTab, AppsTab, ConsoleTab, SetupTab }

@Composable
fun Glyph(ic: Ic, color: Color = Color.White, sizeDp: Dp = 26.dp) {
    Canvas(Modifier.size(sizeDp)) {
        val w = this.size.width
        val sw = w * 0.09f
        val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * w, y * w)
        fun line(a: Offset, b: Offset) = drawLine(color, a, b, sw, StrokeCap.Round)
        fun poly(fill: Boolean, vararg points: Any) {
            val pts = points.map { it as Offset }
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                if (fill) close()
            }
            drawPath(path, color, style = if (fill) Fill else st)
        }
        when (ic) {
            Ic.Power -> {
                drawArc(color, -60f, 300f, false, topLeft = p(0.2f, 0.22f), size = Size(w * 0.6f, w * 0.6f), style = st)
                line(p(0.5f, 0.08f), p(0.5f, 0.5f))
            }
            Ic.Up -> poly(false, p(0.22f, 0.62f), p(0.5f, 0.36f), p(0.78f, 0.62f))
            Ic.Down -> poly(false, p(0.22f, 0.38f), p(0.5f, 0.64f), p(0.78f, 0.38f))
            Ic.Left -> poly(false, p(0.62f, 0.22f), p(0.36f, 0.5f), p(0.62f, 0.78f))
            Ic.Right -> poly(false, p(0.38f, 0.22f), p(0.64f, 0.5f), p(0.38f, 0.78f))
            Ic.Play -> poly(true, p(0.3f, 0.2f), p(0.3f, 0.8f), p(0.8f, 0.5f))
            Ic.Pause -> {
                drawRect(color, p(0.25f, 0.2f), Size(w * 0.18f, w * 0.6f))
                drawRect(color, p(0.57f, 0.2f), Size(w * 0.18f, w * 0.6f))
            }
            Ic.Stop -> drawRoundRect(color, p(0.25f, 0.25f), Size(w * 0.5f, w * 0.5f), CornerRadius(w * 0.06f))
            Ic.Rew -> {
                poly(true, p(0.5f, 0.5f), p(0.88f, 0.22f), p(0.88f, 0.78f))
                poly(true, p(0.12f, 0.5f), p(0.5f, 0.22f), p(0.5f, 0.78f))
            }
            Ic.FF -> {
                poly(true, p(0.5f, 0.5f), p(0.12f, 0.22f), p(0.12f, 0.78f))
                poly(true, p(0.88f, 0.5f), p(0.5f, 0.22f), p(0.5f, 0.78f))
            }
            Ic.Plus -> { line(p(0.2f, 0.5f), p(0.8f, 0.5f)); line(p(0.5f, 0.2f), p(0.5f, 0.8f)) }
            Ic.Minus -> line(p(0.2f, 0.5f), p(0.8f, 0.5f))
            Ic.Mute -> {
                poly(true, p(0.1f, 0.4f), p(0.28f, 0.4f), p(0.5f, 0.2f), p(0.5f, 0.8f), p(0.28f, 0.6f), p(0.1f, 0.6f))
                line(p(0.64f, 0.38f), p(0.88f, 0.62f)); line(p(0.88f, 0.38f), p(0.64f, 0.62f))
            }
            Ic.Home -> {
                poly(false, p(0.14f, 0.5f), p(0.5f, 0.18f), p(0.86f, 0.5f))
                poly(false, p(0.24f, 0.44f), p(0.24f, 0.82f), p(0.76f, 0.82f), p(0.76f, 0.44f))
            }
            Ic.Back -> { line(p(0.82f, 0.5f), p(0.2f, 0.5f)); poly(false, p(0.44f, 0.26f), p(0.2f, 0.5f), p(0.44f, 0.74f)) }
            Ic.Menu -> { line(p(0.2f, 0.28f), p(0.8f, 0.28f)); line(p(0.2f, 0.5f), p(0.8f, 0.5f)); line(p(0.2f, 0.72f), p(0.8f, 0.72f)) }
            Ic.Source -> {
                drawRoundRect(color, p(0.12f, 0.22f), Size(w * 0.76f, w * 0.56f), CornerRadius(w * 0.08f), style = st)
                line(p(0.3f, 0.5f), p(0.66f, 0.5f)); poly(false, p(0.52f, 0.36f), p(0.68f, 0.5f), p(0.52f, 0.64f))
            }
            Ic.RemoteTab -> {
                drawRoundRect(color, p(0.3f, 0.1f), Size(w * 0.4f, w * 0.8f), CornerRadius(w * 0.1f), style = st)
                drawCircle(color, w * 0.07f, p(0.5f, 0.35f)); line(p(0.42f, 0.62f), p(0.58f, 0.62f))
            }
            Ic.AppsTab -> for (x in listOf(0.18f, 0.54f)) for (y in listOf(0.18f, 0.54f))
                drawRoundRect(color, p(x, y), Size(w * 0.28f, w * 0.28f), CornerRadius(w * 0.05f))
            Ic.ConsoleTab -> { poly(false, p(0.2f, 0.3f), p(0.45f, 0.5f), p(0.2f, 0.7f)); line(p(0.52f, 0.72f), p(0.8f, 0.72f)) }
            Ic.SetupTab -> {
                line(p(0.15f, 0.3f), p(0.85f, 0.3f)); line(p(0.15f, 0.5f), p(0.85f, 0.5f)); line(p(0.15f, 0.7f), p(0.85f, 0.7f))
                drawCircle(color, w * 0.08f, p(0.35f, 0.3f)); drawCircle(color, w * 0.08f, p(0.65f, 0.5f)); drawCircle(color, w * 0.08f, p(0.4f, 0.7f))
            }
        }
    }
}

// ---------- App shell ----------

@Composable
fun App(tv: TvClient) {
    var tab by remember { mutableIntStateOf(if (tv.ip.isBlank()) 3 else 0) }
    val tabs = listOf("Remote" to Ic.RemoteTab, "Apps" to Ic.AppsTab, "Console" to Ic.ConsoleTab, "Setup" to Ic.SetupTab)
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, (label, ic) ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i },
                    icon = { Glyph(ic, if (tab == i) Accent else Dim, 24.dp) }, label = { Text(label) })
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (tv.connected) Accent else Color(0xFFE5675B)))
                Spacer(Modifier.width(10.dp))
                Text(tv.status, Modifier.weight(1f), fontSize = 13.sp, color = Dim, maxLines = 1)
                TextButton(onClick = { if (tv.connected) tv.disconnect() else tv.connect() }) { Text(if (tv.connected) "Disconnect" else "Connect") }
            }
            when (tab) {
                0 -> RemoteTab(tv)
                1 -> AppsTab(tv)
                2 -> ConsoleTab(tv)
                else -> SetupTab(tv)
            }
        }
    }
}

// ---------- Remote ----------

@Composable
fun PressBox(key: String, tv: TvClient, modifier: Modifier = Modifier, hold: Boolean = false,
             shape: Shape = RoundedCornerShape(18.dp), bg: Color = KeyBg, down: Color = KeyDown,
             content: @Composable BoxScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier.clip(shape).background(if (pressed) down else bg).pointerInput(key) {
            detectTapGestures(onPress = {
                pressed = true
                tv.sendKey(key)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val job = if (hold) scope.launch { delay(400); while (true) { tv.sendKey(key); delay(130) } } else null
                tryAwaitRelease()
                job?.cancel(); pressed = false
            })
        },
        contentAlignment = Alignment.Center, content = content
    )
}

@Composable
fun Rocker(label: String, up: String, down: String, tv: TvClient, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(40.dp)).background(KeyBg)) {
        PressBox(up, tv, Modifier.weight(1f).fillMaxWidth(), true, RectangleShape, Color.Transparent) { Glyph(Ic.Plus, sizeDp = 28.dp) }
        Text(label, Modifier.align(Alignment.CenterHorizontally), fontSize = 11.sp, color = Dim, fontWeight = FontWeight.SemiBold)
        PressBox(down, tv, Modifier.weight(1f).fillMaxWidth(), true, RectangleShape, Color.Transparent) { Glyph(Ic.Minus, sizeDp = 28.dp) }
    }
}

@Composable
fun DPad(tv: TvClient, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(KeyBg)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                PressBox("KEY_UP", tv, Modifier.weight(1f).fillMaxHeight(), true, RectangleShape, Color.Transparent) { Glyph(Ic.Up, sizeDp = 38.dp) }
                Spacer(Modifier.weight(1f))
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                PressBox("KEY_LEFT", tv, Modifier.weight(1f).fillMaxHeight(), true, RectangleShape, Color.Transparent) { Glyph(Ic.Left, sizeDp = 38.dp) }
                PressBox("KEY_ENTER", tv, Modifier.weight(1f).fillMaxHeight().padding(8.dp), false, CircleShape, Accent, Color(0xFFA6E8D9)) {
                    Text("OK", color = Color(0xFF0D2A24), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                PressBox("KEY_RIGHT", tv, Modifier.weight(1f).fillMaxHeight(), true, RectangleShape, Color.Transparent) { Glyph(Ic.Right, sizeDp = 38.dp) }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                PressBox("KEY_DOWN", tv, Modifier.weight(1f).fillMaxHeight(), true, RectangleShape, Color.Transparent) { Glyph(Ic.Down, sizeDp = 38.dp) }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun RemoteTab(tv: TvClient) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dpad = minOf(maxWidth * 0.82f, maxHeight - 300.dp).coerceAtLeast(190.dp)
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PressBox("KEY_POWER", tv, Modifier.size(52.dp), false, CircleShape, Color(0xFF4A2A28), Color(0xFF6A3A36)) { Glyph(Ic.Power, Color(0xFFFFB4AB)) }
                PressBox("KEY_SOURCE", tv, Modifier.weight(1f).height(52.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Glyph(Ic.Source, sizeDp = 22.dp); Text("Source", color = Color.White) }
                }
                PressBox("KEY_MUTE", tv, Modifier.weight(1f).height(52.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Glyph(Ic.Mute, sizeDp = 22.dp); Text("Mute", color = Color.White) }
                }
            }
            Row(Modifier.fillMaxWidth().height(156.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Rocker("VOL", "KEY_VOLUP", "KEY_VOLDOWN", tv, Modifier.width(78.dp).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PressBox("KEY_HOME", tv, Modifier.weight(1f).fillMaxWidth()) { Glyph(Ic.Home) }
                    PressBox("KEY_RETURN", tv, Modifier.weight(1f).fillMaxWidth()) { Glyph(Ic.Back) }
                    PressBox("KEY_MENU", tv, Modifier.weight(1f).fillMaxWidth()) { Glyph(Ic.Menu) }
                }
                Rocker("CH", "KEY_CHUP", "KEY_CHDOWN", tv, Modifier.width(78.dp).fillMaxHeight())
            }
            Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Ic.Rew to "KEY_REWIND", Ic.Play to "KEY_PLAY", Ic.Pause to "KEY_PAUSE", Ic.Stop to "KEY_STOP", Ic.FF to "KEY_FF").forEach { (ic, k) ->
                    PressBox(k, tv, Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(14.dp)) { Glyph(ic, sizeDp = 22.dp) }
                }
            }
            Spacer(Modifier.weight(1f))
            DPad(tv, Modifier.size(dpad))
        }
    }
}

// ---------- Apps ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(a: TvApp, tv: TvClient, modifier: Modifier) {
    Column(modifier.height(92.dp).clip(RoundedCornerShape(18.dp)).background(KeyBg)
        .combinedClickable(onClick = { tv.launch(a.id) }, onLongClick = { tv.removeApp(a) }).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(KeyDown), contentAlignment = Alignment.Center) {
            Text(a.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = Accent, fontSize = 18.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(a.name, textAlign = TextAlign.Center, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun AppsTab(tv: TvClient) {
    var n by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Rarely used controls at the top, apps anchored at the bottom within thumb reach
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(n, { n = it }, Modifier.weight(1f), label = { Text("Name") }, singleLine = true)
            OutlinedTextField(id, { id = it }, Modifier.weight(1f), label = { Text("App ID") }, singleLine = true)
            Button(onClick = { if (n.isNotBlank() && id.isNotBlank()) { tv.addApp(TvApp(n.trim(), id.trim())); n = ""; id = "" } }) { Text("Add") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { tv.getApps() }) { Text("Load from TV") }
            OutlinedButton(onClick = { tv.resetApps() }) { Text("Reset list") }
            Text("Tap: launch\nHold: remove", fontSize = 11.sp, color = Dim, lineHeight = 14.sp)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().verticalScroll(rememberScrollState(), reverseScrolling = true),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // First apps sit in the bottom row, nearest the thumb
                tv.apps.toList().chunked(3).reversed().forEach { rowApps ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowApps.forEach { AppTile(it, tv, Modifier.weight(1f)) }
                        repeat(3 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

// ---------- Console ----------

@Composable
fun ConsoleTab(tv: TvClient) {
    var input by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(tv.log.size) { if (tv.log.isNotEmpty()) list.scrollToItem(tv.log.lastIndex) }
    val presets = listOf(
        "Installed apps" to """{"method":"ms.channel.emit","params":{"event":"ed.installedApp.get","to":"host"}}""",
        "Launch Netflix" to """{"method":"ms.channel.emit","params":{"event":"ed.apps.launch","to":"host","data":{"action_type":"DEEP_LINK","appId":"11101200001"}}}""",
        "Volume up" to """{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"KEY_VOLUP","Option":"false","TypeOfRemote":"SendRemoteKey"}}""",
        "TV info" to "info",
        "YouTube known?" to "status 111299001912",
        "help" to "help"
    )
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F1215)).padding(8.dp), state = list) {
            items(tv.log.toList()) { line ->
                Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp,
                    color = when { line.startsWith("->") -> Accent; line.startsWith("!") || line.startsWith("error") -> Color(0xFFE5675B); else -> Color(0xFF9FB0BF) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (label, cmd) -> AssistChip(onClick = { input = cmd }, label = { Text(label) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                input, { input = it }, Modifier.weight(1f), singleLine = true,
                placeholder = { Text("{\"method\":...} or help") },
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                keyboardOptions = KeyboardOptions(autoCorrect = false, capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { tv.runCommand(input) })
            )
            Button(onClick = { tv.runCommand(input) }) { Text("Send") }
        }
    }
}

// ---------- Setup ----------

@Composable
fun SetupTab(tv: TvClient) {
    val ctx = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(tv.ip, { tv.ip = it }, Modifier.fillMaxWidth(), label = { Text("TV IP address") }, singleLine = true)
        OutlinedTextField(tv.name, { tv.name = it }, Modifier.fillMaxWidth(), label = { Text("Remote name shown on the TV") }, singleLine = true)
        OutlinedTextField(tv.mac, { tv.mac = it }, Modifier.fillMaxWidth(), label = { Text("TV MAC address (for Wake-on-LAN)") }, placeholder = { Text("AA:BB:CC:DD:EE:FF") }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Secure connection (port 8002)", Modifier.weight(1f)); Switch(tv.secure, { tv.secure = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Launch apps with DEEP_LINK", Modifier.weight(1f)); Switch(tv.deepLink, { tv.deepLink = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Launch apps over HTTP (port 8001)", Modifier.weight(1f)); Switch(tv.restLaunch, { tv.restLaunch = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Floating wheel over other apps")
                Text("Arrows + OK. Drag the top bar to move, the corner grip to resize.", fontSize = 11.sp, color = Dim)
            }
            Switch(OverlayService.running, { on ->
                if (!on) {
                    ctx.stopService(Intent(ctx, OverlayService::class.java))
                } else if (!Settings.canDrawOverlays(ctx)) {
                    Toast.makeText(ctx, "Allow \"Display over other apps\", then come back and switch this on again", Toast.LENGTH_LONG).show()
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    tv.saveSettings()
                    ctx.startForegroundService(Intent(ctx, OverlayService::class.java))
                }
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { tv.saveSettings(); tv.connect() }) { Text("Save & connect") }
            OutlinedButton(onClick = { tv.saveSettings(); tv.wake() }) { Text("Wake TV") }
            OutlinedButton(onClick = { tv.forgetToken() }) { Text("Forget token") }
        }
        Text("The first time you connect, the TV shows an Allow prompt. The token is saved on this phone afterwards. " +
            "If DEEP_LINK doesn't open an app, switch it off to use NATIVE_LAUNCH. An app \"ID\" starting with KEY_ is run as a key macro, e.g. KEY_HOME,800,KEY_RIGHT,KEY_ENTER.",
            fontSize = 12.sp, color = Dim)
    }
}
