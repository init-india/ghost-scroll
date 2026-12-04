package com.initindia.ghostscroll

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private var refresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Stats.ensureInstallDay(this)
        setContent {
            GhostTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen(refresh)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Permissions.allGranted(this)) GhostScrollService.start(this)
        refresh++
    }
}

@Composable
fun GhostTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(ctx)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private fun fmt(ms: Long): String {
    val totalMin = (ms / 60_000L).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "$h h ${m.toString().padStart(2, '0')} min" else "$m min"
}

@Composable
fun MainScreen(refresh: Int) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            tick++
        }
    }
    // read refresh + tick so the screen updates
    val key = refresh + tick
    val usageOk = Permissions.hasUsage(ctx)
    val overlayOk = Permissions.hasOverlay(ctx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Ghost Scroll", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        if (!usageOk || !overlayOk) {
            PermissionScreen(usageOk, overlayOk)
        } else {
            StatusCard(key)
            VoiceVolumeCard(prefs)
            TodayCard(key)
            SettingsCard(prefs)
            AppsCard(prefs)
            Text(
                "Everything stays on your phone. Ghost Scroll never blocks, freezes or slows any app.",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Version " + appVersion(ctx), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun PermissionScreen(usageOk: Boolean, overlayOk: Boolean) {
    val ctx = LocalContext.current
    Text(
        "Ghost Scroll gently shows you when you're scrolling on autopilot. It needs two permissions, and nothing else.",
        style = MaterialTheme.typography.bodyLarge
    )
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("1. Usage access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("To know which app is open, not what you do inside it. Everything stays on your phone.")
            if (usageOk) Text("✓ Allowed") else Button(onClick = {
                ctx.startActivity(Permissions.usageIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Allow usage access") }
        }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("2. Display over other apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("To show the gentle colour and Scrolly on top of social apps. Your taps always go through.")
            if (overlayOk) Text("✓ Allowed") else Button(onClick = {
                ctx.startActivity(Permissions.overlayIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Allow display over other apps") }
        }
    }
    Text(
        "Some phones (Xiaomi, Oppo, Vivo, Samsung…) stop apps in the background. If Ghost Scroll stops working, allow it to run in the background in your phone's battery settings.",
        style = MaterialTheme.typography.bodySmall
    )
}

/** [refreshKey] changes every few seconds so the card re-reads the live values. */
@Composable
fun StatusCard(refreshKey: Int) = key(refreshKey) {
    val ctx = LocalContext.current
    val alive = Live.running && System.currentTimeMillis() - Live.lastTick < 10_000
    val prefs = Prefs(ctx)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (alive) "✓ Ghost Scroll is running" else "Ghost Scroll is not running",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (!alive) {
                Text("Close and reopen Ghost Scroll. If it keeps stopping, allow it to run in the background in your phone's battery settings.")
                Button(onClick = { GhostScrollService.start(ctx) }) { Text("Start now") }
            } else {
                val sec = Live.sessionMs / 1000
                Text("Current ghost-scroll session: ${sec / 60} min", style = MaterialTheme.typography.bodyMedium)
                if (prefs.demoMode) {
                    Text(
                        "Demo mode is on: 1 second = 1 minute. Open a watched app (YouTube, Instagram, Facebook…). After ${prefs.limitMin} seconds the screen turns light orange and Scrolly flies across every 5 seconds.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun TodayCard(refreshKey: Int) = key(refreshKey) {
    val ctx = LocalContext.current
    val today = Stats.watchedMs(ctx, 0)
    val yesterday = Stats.watchedMs(ctx, 1)
    val reclaimed = (yesterday - today).coerceAtLeast(0L)
    val streak = Stats.streak(ctx)
    val thisWeek = Stats.weekMs(ctx, 0)
    val lastWeek = Stats.weekMs(ctx, 1)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Time given back to life today", style = MaterialTheme.typography.labelLarge)
            Text(fmt(reclaimed), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(
                if (yesterday == 0L) "Compared with yesterday, once there is a yesterday."
                else if (today < yesterday) "${fmt(yesterday - today)} less than yesterday so far 🎉"
                else "A bit more than yesterday. Small steps — try one break.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatRow("Ghost scrolling today", fmt(today))
            StatRow("Sessions", Stats.sessions(ctx, 0).toString())
            StatRow("Longest session", fmt(Stats.longestMs(ctx, 0)))
            StatRow("Breaks taken", Stats.breaks(ctx, 0).toString())
            val days = if (streak == 1) "1 day" else "$streak days"
            StatRow("Streak", if (streak >= 7) "🌳 $days" else if (streak >= 3) "🌿 $days" else "🌱 $days")
            if (lastWeek > 0) {
                val pct = ((lastWeek - thisWeek) * 100.0 / lastWeek).roundToInt()
                StatRow("This week vs last", if (pct >= 0) "↓ $pct%" else "↑ ${-pct}%")
            }
            HorizontalDivider()
            Text("Your body today (estimates)", fontWeight = FontWeight.Bold)
            StatRow("Eyes on close screen", fmt(today))
            StatRow("Neck load (head bent ~45–60°)", "~22–27 kg")
        }
    }
}

@Composable
fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SettingsCard(prefs: Prefs) {
    var kids by remember { mutableStateOf(prefs.kids) }
    var limit by remember { mutableStateOf(prefs.limitMin.toFloat()) }
    var black by remember { mutableStateOf(prefs.blackScrolly) }
    var scrolly by remember { mutableStateOf(prefs.scrollyOn) }
    var grey by remember { mutableStateOf(prefs.greyTint) }
    var demo by remember { mutableStateOf(prefs.demoMode) }
    var interval by remember { mutableIntStateOf(prefs.flightIntervalMin) }
    var scaryMode by remember { mutableStateOf(prefs.scaryMode) }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Text("Style", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Choice("Adult", !kids) {
                    kids = false; prefs.kids = false
                    if (prefs.customLimit == 0) limit = 30f
                }
                Choice("Kids", kids) {
                    kids = true; prefs.kids = true
                    if (prefs.customLimit == 0) limit = 20f
                }
            }

            Text("Ghost-scroll limit: ${limit.roundToInt()} min", fontWeight = FontWeight.Bold)
            Slider(
                value = limit,
                onValueChange = { limit = ((it / 5f).roundToInt() * 5).toFloat() },
                onValueChangeFinished = { prefs.customLimit = limit.roundToInt() },
                valueRange = 10f..120f,
                steps = 21
            )
            val l = limit.roundToInt()
            Text(
                "Quiet until $l min. Light orange from $l min, light red from ${2 * l} min. Every $interval min after $l min, Scrolly flies across the screen for 2 seconds. Watching something useful? Catch him! A break of ${if (kids) 10 else 15} min resets the timer.",
                style = MaterialTheme.typography.bodySmall
            )

            Text("Scrolly flies every", fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val pad = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                listOf(2, 3, 5, 10, 15).forEach { v ->
                    val m = Modifier.weight(1f)
                    val pick = { interval = v; prefs.flightIntervalMin = v }
                    if (interval == v) {
                        Button(onClick = pick, modifier = m, contentPadding = pad) { Text("$v min", maxLines = 1) }
                    } else {
                        OutlinedButton(onClick = pick, modifier = m, contentPadding = pad) { Text("$v min", maxLines = 1) }
                    }
                }
            }
            Text(
                "Halfway between flights he pips once to show he is watching you.",
                style = MaterialTheme.typography.bodySmall
            )
            if (prefs.customLimit != 0) {
                TextButton(onClick = {
                    prefs.customLimit = 0
                    limit = prefs.limitMin.toFloat()
                }) { Text("Use the style's default limit") }
            }

            if (!kids) {
                Text("Scrolly mode", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Choice("Normal", !scaryMode) { scaryMode = false; prefs.scaryMode = false }
                    Choice("Scary 👻", scaryMode) { scaryMode = true; prefs.scaryMode = true }
                }
                if (scaryMode) {
                    Text(
                        "Scary mode: a dark, frightening Scrolly with spooky messages and sounds. Adults only — never used in Kids style.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Text("Scrolly colour" + if (!kids && scaryMode) " (Normal mode; in Scary mode he is always dark)" else "", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Choice("White", !black) { black = false; prefs.blackScrolly = false }
                Choice("Black", black) { black = true; prefs.blackScrolly = true }
            }

            SoundSettings(prefs, kids, !kids && scaryMode)
            ArrivalAndCatchSettings(prefs)

            SwitchRow("Scrolly flights", "Scrolly flies across the screen every 5 min after the limit", scrolly) { scrolly = it; prefs.scrollyOn = it }
            SwitchRow("Grey tint instead of orange/red", "Same timing, calmer colour", grey) { grey = it; prefs.greyTint = it }
            SwitchRow("Demo mode", "1 second = 1 minute, to try Ghost Scroll quickly", demo) { demo = it; prefs.demoMode = it }
        }
    }
}

fun appVersion(ctx: android.content.Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
} catch (_: Exception) {
    ""
}

/** Scrolly's voice volume, near the top so it is easy to find (SPEC.md §8, Sounds). */
@Composable
fun VoiceVolumeCard(prefs: Prefs) {
    val ctx = LocalContext.current
    val player = remember { ScrollySound(ctx.applicationContext, prefs) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var on by remember { mutableStateOf(prefs.soundOn) }
    var volume by remember { mutableIntStateOf(prefs.soundVolume) }

    fun setVolume(v: Int) {
        volume = v
        prefs.soundVolume = v
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🔊 Scrolly's voice volume", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SwitchRow("Scrolly's sounds", "No sound when your phone is on silent or vibrate", on) {
                on = it
                prefs.soundOn = it
            }
            if (on) {
                Text(
                    if (volume >= 100) "100% — same as your phone's media volume"
                    else "$volume% of your phone's media volume (quieter than your phone)",
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = volume.toFloat(),
                    onValueChange = { volume = ((it / 10f).roundToInt() * 10) },
                    onValueChangeFinished = { prefs.soundVolume = volume },
                    valueRange = 10f..100f,
                    steps = 8
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Quieter", style = MaterialTheme.typography.bodySmall)
                    Text("Same as phone", style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val pad = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                    listOf(25, 50, 60, 100).forEach { v ->
                        val m = Modifier.weight(1f)
                        if (volume == v) {
                            Button(onClick = { setVolume(v) }, modifier = m, contentPadding = pad) { Text("$v%", maxLines = 1) }
                        } else {
                            OutlinedButton(onClick = { setVolume(v) }, modifier = m, contentPadding = pad) { Text("$v%", maxLines = 1) }
                        }
                    }
                }
                Button(onClick = {
                    prefs.soundVolume = volume
                    player.current()?.let { player.preview(it) }
                }) { Text("Test Scrolly's voice") }
                Text(
                    "Choose which sound Scrolly makes in Settings below. To make him louder than 100%, turn up your phone's media volume.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun ArrivalAndCatchSettings(prefs: Prefs) {
    val ctx = LocalContext.current
    val player = remember { ScrollySound(ctx.applicationContext, prefs) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var arrival by remember { mutableStateOf(prefs.arrivalOn) }
    var hint by remember { mutableStateOf(prefs.catchHint) }
    var pip by remember { mutableStateOf(prefs.pipOn) }

    Text("Before Scrolly arrives", fontWeight = FontWeight.Bold)
    SwitchRow(
        "Arrival signal",
        "30 seconds of suspense just before Scrolly's first flight, like in a horror film. At night (7 pm – 6 am): wolves, an old door opening, a tap dripping into a tub, a snake rattling, bats, old drums, a heartbeat getting faster… By day: crickets, crows, rising violins, dripping water, an old radio… A different one each time. Kids hear only gentle ones.",
        arrival
    ) { arrival = it; prefs.arrivalOn = it }
    if (arrival) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { player.playArrival(force = true) }) { Text("Play a sample") }
            TextButton(onClick = { player.stopArrival() }) { Text("Stop") }
        }
    }

    Text("Watching something useful?", fontWeight = FontWeight.Bold)
    Text(
        "Catch Scrolly: tap him while he flies, then choose \"Yes, keep watching\". The timer pauses and the colour goes away for the rest of that session.",
        style = MaterialTheme.typography.bodyMedium
    )
    SwitchRow(
        "Catch-me reminder",
        "Now and then (about 3 in 10 flights, at random) Scrolly carries a small \"Tap me!\" label. You can catch him on any flight, label or not.",
        hint
    ) { hint = it; prefs.catchHint = it }
    SwitchRow(
        "Scrolly is watching (pip)",
        "Halfway between flights, his glowing eyes appear for a moment at the edge of the screen with a ghostly pip sound.",
        pip
    ) { pip = it; prefs.pipOn = it }
}

@Composable
fun SoundSettings(prefs: Prefs, kids: Boolean, scary: Boolean) {
    val ctx = LocalContext.current
    val player = remember { ScrollySound(ctx.applicationContext, prefs) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var night by remember { mutableStateOf(prefs.quietNight) }
    var choice by remember(kids, scary) {
        mutableStateOf(if (kids) prefs.kidsSound else if (scary) prefs.scarySound else prefs.normalSound)
    }
    val options: List<Pair<String, String>> = when {
        kids -> listOf("BOO", "BOING", "WHOOSH", "CHIME").map { it to SoundSynth.Sound.valueOf(it).label }
        scary -> listOf("MIX" to "Random mix of scary sounds") +
            SoundSynth.Sound.values().filter { it.scary }.map { it.name to it.label }
        else -> listOf("WHOOSH_FIRE", "WHOOSH", "CHIME").map { it to SoundSynth.Sound.valueOf(it).label }
    } + listOf("SILENT" to "Silent")

    Text("Scrolly's sound", fontWeight = FontWeight.Bold)
    Text("Volume is set in the \"Scrolly's voice volume\" card at the top.", style = MaterialTheme.typography.bodySmall)
    run {
        options.forEach { (id, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.weight(1f)) {
                    Choice(label, choice == id) {
                        choice = id
                        when {
                            kids -> prefs.kidsSound = id
                            scary -> prefs.scarySound = id
                            else -> prefs.normalSound = id
                        }
                    }
                }
                if (id != "SILENT") {
                    TextButton(onClick = {
                        val s = if (id == "MIX") {
                            val all = SoundSynth.Sound.values().filter { it.scary }
                            all[kotlin.random.Random.nextInt(all.size)]
                        } else SoundSynth.Sound.valueOf(id)
                        player.preview(s)
                    }) { Text("Play") }
                }
            }
        }
        if (scary) {
            SwitchRow("Quiet at night", "No scary sounds from 10 pm to 6 am", night) { night = it; prefs.quietNight = it }
        }
    }
}

@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.padding(start = 6.dp))
        Text(label)
    }
}

@Composable
fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(sub, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private data class AppEntry(val pkg: String, val label: String)

@Composable
fun AppsCard(prefs: Prefs) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val apps = remember {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val list = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        list.map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.pkg }
            .filter { it.pkg != ctx.packageName }
            .sortedBy { it.label.lowercase() }
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Watched apps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Social, short video, dating apps and games are watched. Reading, learning, work and everyday apps never are. Change any app here.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = { open = !open }) { Text(if (open) "Hide apps" else "Show apps") }
            if (open) {
                if (version < 0) Text("")
                apps.forEach { app ->
                    val watched = Apps.isWatched(ctx, app.pkg, prefs)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(app.label, Modifier.weight(1f))
                        Switch(checked = watched, onCheckedChange = { on ->
                            val def = Apps.watchedByDefault(ctx, app.pkg)
                            val fw = prefs.forceWatched.toMutableSet()
                            val fu = prefs.forceUseful.toMutableSet()
                            fw.remove(app.pkg); fu.remove(app.pkg)
                            if (on && !def) fw.add(app.pkg)
                            if (!on && def) fu.add(app.pkg)
                            prefs.forceWatched = fw
                            prefs.forceUseful = fu
                            version++
                        })
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
