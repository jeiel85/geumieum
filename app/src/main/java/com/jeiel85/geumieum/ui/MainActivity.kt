package com.jeiel85.geumieum.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.geumieum.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("pot", 1)) }
            var shelf by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val mend = remember(number) { Mend(Vessel(number), sp.getString("log", "").orEmpty()) }
            val look = if (shelf) GLAZES[4] else mend.vessel.look
            sound.on = on
            LaunchedEffect(look) { (if (look.table.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = look.ink, surface = look.table, onSurface = look.ink)) {
                Box(Modifier.fillMaxSize().background(look.table)) {
                    if (shelf) Shelf(number - 1, look) { shelf = false }
                    else key(number) {
                        Play(mend, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { shelf = true }) {
                            sp.edit { putInt("pot", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("깨진 자리가 가장 빛나요.", "천천히 붙여도 괜찮아요.", "금이 갔던 날도 무늬가 됐어요.", "다시 쓸 수 있어서 다행이에요.", "흠집까지 이 그릇의 이야기예요.")

/** What a loose shard looks like on its way to where the rules say it is. */
private class Body(var at: Offset, var turns: Int) { var speed = Offset.Zero; var size = 1f; var angle = turns * 90f; var lift = 0f }
private class Mote(var at: Offset, var speed: Offset, var life: Float, val size: Float)

@Composable
private fun Play(mend: Mend, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, shelf: () -> Unit, next: () -> Unit) {
    val v = mend.vessel; val look = v.look; val ids = v.shards.indices
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var held by remember { mutableIntStateOf(-1) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var time by remember { mutableFloatStateOf(0f) }
    var glow by remember { mutableFloatStateOf(if (mend.done) 1f else 0f) }
    var phase by remember { mutableIntStateOf(if (mend.done) 2 else if (mend.whole) 1 else 0) }
    val bodies = remember { arrayOfNulls<Body>(v.shards.size) }
    val motes = remember { ArrayList<Mote>() }
    val lines = remember(version) { lines(v, mend::gold) }
    val cracks = remember { lines(v) { _, _ -> true } }
    // The order in which the shards lie on the table, so that neighbours are not side by side.
    val order = remember { ids.shuffled(Random(v.number)) }

    fun changed() {
        version++; save(mend.log)
        val now = if (mend.done) 2 else if (mend.whole) 1 else 0
        if (now > phase) { phase = now; haptic.performHapticFeedback(HapticFeedbackType.LongPress); if (now == 2) sound.bowl() else repeat(3) { sound.gold(it * 2) } }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 18 * px
        // A split screen can be lower than the bars; the pot is then small, never of no size.
        fun fit(r: Rect) = minOf(r.width / (2 * v.half), r.height / (v.bottom - v.top), 420 * px).coerceAtLeast(12 * px)
        fun middle(r: Rect, s: Float) = r.center - Offset(0f, (v.top + v.bottom) / 2 * s)
        val spots = listOf(
            if (wide) Rect(gap, bar, w * .48f - gap, h - gap) else Rect(gap * 2, bar + gap, w - gap * 2, bar + (h - 2 * bar) * .5f),
            Rect(gap * 2, bar + gap, w - gap * 2, h - bar - gap),
            if (wide) Rect(gap, bar, w * .55f, h - gap) else Rect(gap * 2, bar + gap, w - gap * 2, h - 270 * px),
        )
        val big = spots.maxOf(::fit)
        val pic = remember(big) { Picture(v, big) }
        val tray = if (wide) Rect(w * .5f, bar, w - gap, h - bar) else Rect(gap, spots[0].bottom + gap, w - gap, h - bar)
        var s by remember(w, h) { mutableFloatStateOf(fit(spots[phase])) }
        var centre by remember(w, h) { mutableStateOf(middle(spots[phase], s)) }

        val loose = remember(version) { order.filter { !mend.placed(it) } }
        val columns = remember(loose, w, h) { if (loose.isEmpty()) 1 else (1..6).maxBy { n -> minOf(tray.width / n, tray.height / ceil(loose.size / n.toFloat())) } }
        val rows = ceil(loose.size / columns.toFloat()).toInt().coerceAtLeast(1)
        val slot = Size(tray.width / columns, minOf(tray.height / rows, tray.width / columns * 1.3f))
        fun home(i: Int): Offset {
            val k = loose.indexOf(i); val row = k / columns; val n = if (row == rows - 1) loose.size - columns * row else columns
            return Offset(tray.center.x + (k % columns - (n - 1) / 2f) * slot.width, tray.center.y + (row - (rows - 1) / 2f) * slot.height)
        }
        fun small(i: Int) = minOf(1f, minOf(slot.width, slot.height) * .47f / (v.shards[i].radius.toFloat() * s))
        fun P.shown() = on(centre, s)
        fun Offset.inPot() = P(((x - centre.x) / s).toDouble(), ((y - centre.y) / s).toDouble())
        fun dust(at: Offset, n: Int) = repeat(n) { if (motes.size < 90) motes += Mote(at + Offset(Random.nextFloat() - .5f, Random.nextFloat() - .5f) * (20 * px), Offset(Random.nextFloat() - .5f, -Random.nextFloat() - .2f) * (46 * px), 1f, (1f + Random.nextFloat() * 1.8f) * px) }
        fun settle(i: Int) { sound.clay(); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); dust(v.shards[i].centre.shown(), 8); changed() }

        // The newest layout, for the frame loop that outlives a single composition.
        val goal by rememberUpdatedState { i: Int -> home(i) to small(i) }
        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t; time += dt
                fun ease(from: Float, target: Float, rate: Float) = from + (target - from) * (dt * rate).coerceAtMost(1f)
                val to = fit(spots[phase]); val mid = middle(spots[phase], to)
                s = ease(s, to, 3.5f); centre = Offset(ease(centre.x, mid.x, 3.5f), ease(centre.y, mid.y, 3.5f))
                for (i in ids) if (!mend.placed(i)) {
                    val (rest, size) = goal(i)
                    val b = bodies[i] ?: Body(rest, mend.turn(i)).also { bodies[i] = it; it.size = size }
                    val aim = if (i == held) finger else rest
                    val stiff = if (i == held) 900f else 200f; val damp = if (i == held) 56f else 24f
                    repeat(2) { b.speed += ((aim - b.at) * stiff - b.speed * damp) * (dt / 2); b.at += b.speed * (dt / 2) }
                    b.turns += (mend.turn(i) - b.turns).mod(4)
                    b.angle = ease(b.angle, b.turns * 90f, 14f); b.size = ease(b.size, if (i == held) 1f else size, 14f); b.lift = ease(b.lift, if (i == held) 1f else 0f, 14f)
                }
                motes.removeAll { m -> m.at += m.speed * dt; m.speed *= 1 - dt; m.life -= dt * .7f; m.life <= 0 }
                if (phase == 2 && motes.size < 26 && Random.nextFloat() < dt * 12) dust(centre + Offset((Random.nextFloat() - .5f) * 2 * v.half * s, (Random.nextFloat() - .3f) * s), 1)
                glow = ease(glow, if (phase == 2) 1f else 0f, 1.6f)
            }
        }

        val told = when { version < 0 -> ""; phase == 0 -> "깨진 ${v.title}. 조각 ${ids.count { mend.placed(it) }}개를 붙였고 ${loose.size}개가 남았어요."; phase == 1 -> "금을 ${(mend.filled * 100).toInt()}퍼센트 메웠어요."; else -> "다 고친 ${v.title}" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (phase == 1) {
                    var from = down.position; var laid = 0; var rung = 0
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume(); val at = change.position
                        val n = mend.brush(from.inPot(), at.inPot(), maxOf(Mend.BRUSH, (22 * px / s).toDouble())); from = at
                        if (n > 0) {
                            version++; laid += n; dust(at, 2)
                            if (laid / 5 > rung) { rung = laid / 5; sound.gold((mend.filled * 40).toInt()); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            if (mend.done) { changed(); break }
                        }
                        if (!change.pressed) break
                    }
                    save(mend.log); return@awaitEachGesture
                }
                if (phase != 0) return@awaitEachGesture
                val i = order.filter { !mend.placed(it) }.minByOrNull { k -> bodies[k]?.let { (it.at - down.position).getDistance() } ?: Float.MAX_VALUE } ?: return@awaitEachGesture
                val b = bodies[i] ?: return@awaitEachGesture
                if ((b.at - down.position).getDistance() > maxOf(v.shards[i].radius.toFloat() * s * b.size, 30 * px)) return@awaitEachGesture
                down.consume()
                val grab = (b.at - down.position) / b.size
                var moved = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!moved && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) { moved = true; held = i; sound.clay(.15f) }
                    if (moved) finger = change.position + grab
                    change.consume()
                    if (!change.pressed) break
                }
                held = -1
                if (!moved) { mend.rotate(i); sound.clay(.22f); changed() } else if (mend.drop(i, finger.inPot())) settle(i) else sound.clay(.12f)
            }
        }) {
            time; version
            table(v, centre, s, glow)
            val k = s / pic.s
            if (phase == 0) withTransform({ translate(centre.x, centre.y); scale(k, k, Offset.Zero) }) { drawPath(pic.outline, look.ink.copy(alpha = .10f)); drawPath(pic.outline, look.ink.copy(alpha = .28f), style = Stroke(pic.s * .006f)) }
            if (phase == 0) { for (i in ids) if (mend.placed(i)) shard(pic, i, v.shards[i].centre.shown(), k, 0f, 0f) }
            else withTransform({ translate(centre.x, centre.y); scale(k, k, Offset.Zero) }) { drawImage(pic.image, Offset(-1.05f * pic.s, -1.05f * pic.s)) }
            if (phase == 1) withTransform({ translate(centre.x, centre.y); scale(s, s, Offset.Zero) }) {
                val beat = .5f + .5f * sin(time * 2.4f)
                for (l in cracks) { drawPath(l, Color(0xFF1B1410).copy(alpha = .85f), style = Stroke(.020f, cap = StrokeCap.Round)); drawPath(l, Color(0xFFFFE09A).copy(alpha = .15f + .35f * beat), style = Stroke(.007f, cap = StrokeCap.Round)) }
            }
            if (phase > 0) gold(lines, centre, s, sin(time * .5f) * .8f)
            for (i in ids.sortedBy { if (it == held) 1 else 0 }) if (!mend.placed(i)) bodies[i]?.let { b -> shard(pic, i, b.at, k * b.size, b.angle, b.lift) }
            for (m in motes) { drawCircle(Color(0xFFF6CE68).copy(alpha = .25f * m.life), m.size * 3, m.at); drawCircle(Color(0xFFFFE9AE).copy(alpha = m.life), m.size, m.at) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${v.number}번째 그릇", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = look.ink)
            Text(v.title, Modifier.weight(1f).padding(start = 10.dp), color = look.ink)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", look.ink, setSound)
            Tool(Icons.Outlined.GridView, "고친 그릇 보기", look.ink, shelf)
        }
        if (phase < 2) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when { phase == 1 -> "금이 간 자리를 손끝으로 따라가 주세요"; v.number < 3 -> "조각을 끌어다 제자리에 붙여 주세요"; v.number < 6 -> "톡 누르면 조각이 돌아가요"; else -> "" },
                Modifier.weight(1f).padding(start = 4.dp), color = look.ink,
            )
            if (phase == 0) Tool(Icons.Outlined.Lightbulb, "한 조각 붙여 주기", look.ink) { mend.help()?.let(::settle) }
        }
        AnimatedVisibility(phase == 2, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.padding(24.dp)) {
                Text("${v.title},\n다시 이어졌어요", color = look.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[v.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = look.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(look.ink, look.table)) { Text("다음 그릇으로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Shelf(done: Int, look: Glaze, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = look.ink) }
                Text(if (done == 0) "아직 고친 그릇이\n없어요" else "다시 이어진 그릇\n${done}점", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = look.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Vessel, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Vessel(i).let { it to portrait(it) } } }
            val v = card?.first
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(v?.look?.table ?: look.ink.copy(alpha = .08f))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 그릇" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text(v?.title ?: "", Modifier.padding(start = 14.dp, bottom = 12.dp), color = v?.look?.ink ?: look.ink, fontSize = 14.sp)
            }
        }
    }
}
