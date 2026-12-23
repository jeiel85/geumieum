package com.jeiel85.geumieum.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.geumieum.core.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The glaze of a pot and the table it stands on. */
class Glaze(val name: String, light: Long, base: Long, dark: Long, paint: Long, table: Long, ink: Long) {
    val light = Color(light); val base = Color(base); val dark = Color(dark); val paint = Color(paint); val table = Color(table); val ink = Color(ink)
}
val GLAZES = listOf(
    Glaze("청자", 0xFFD9EADF, 0xFFA6C8B6, 0xFF5F8A77, 0xFF3C6657, 0xFF22302E, 0xFFE6EFE8),
    Glaze("쪽빛", 0xFF7FA3C6, 0xFF34577E, 0xFF172A43, 0xFFE4ECF0, 0xFFEAE2D4, 0xFF23344A),
    Glaze("백자", 0xFFFFFFFF, 0xFFF0EDE4, 0xFFB5AC9C, 0xFF3B5E8C, 0xFF2C3747, 0xFFEFEDE6),
    Glaze("흑유", 0xFF7A6C60, 0xFF2F2925, 0xFF100D0C, 0xFFC79A5B, 0xFFDDD1BE, 0xFF332A24),
    Glaze("분청", 0xFFDDCFBA, 0xFFB7A287, 0xFF7B674F, 0xFFF8F2E6, 0xFF3A322B, 0xFFF1E8DA),
)
val Vessel.look get() = GLAZES[glaze]
val Vessel.title get() = "${look.name} ${shape.title}"
val Vessel.top get() = outline.minOf { it.y }.toFloat()
val Vessel.bottom get() = outline.maxOf { it.y }.toFloat()
val Vessel.half get() = outline.maxOf { it.x }.toFloat()

fun P.on(centre: Offset, s: Float) = Offset(centre.x + x.toFloat() * s, centre.y + y.toFloat() * s)
fun path(points: List<P>, centre: Offset = Offset.Zero, s: Float = 1f, close: Boolean = true) = Path().apply {
    points.forEachIndexed { i, p -> val o = p.on(centre, s); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
    if (close) close()
}

/** The whole unbroken pot with its glaze and painting; one unit of the pot is [s] pixels. */
fun DrawScope.pot(v: Vessel, centre: Offset, s: Float) = clipPath(path(v.outline, centre, s)) {
    val g = v.look; val plate = v.shape == Shape.PLATE; val all = Size(2.2f * s, 2.2f * s); val corner = centre - Offset(1.1f * s, 1.1f * s)
    val mid = centre + Offset(0f, (v.top + v.bottom) / 2 * s)
    drawRect(g.base, corner, all)
    if (plate) {
        drawCircle(Brush.radialGradient(0f to g.light.copy(alpha = .55f), .7f to g.base.copy(alpha = 0f), .74f to g.dark.copy(alpha = .5f), .8f to g.light.copy(alpha = .4f), 1f to g.dark.copy(alpha = .35f), center = centre, radius = .92f * s), .92f * s, centre)
    } else {
        // Round body: dark at both sides, lit from the upper left, a little glaze pooled at the foot.
        drawRect(Brush.horizontalGradient(0f to g.dark, .22f to g.dark.copy(alpha = .25f), .4f to Color.Transparent, .68f to g.dark.copy(alpha = .22f), 1f to g.dark, startX = centre.x - v.half * s * 1.04f, endX = centre.x + v.half * s * 1.04f), corner, all)
        drawRect(Brush.verticalGradient(0f to Color.Transparent, .65f to Color.Transparent, 1f to g.dark.copy(alpha = .75f), startY = centre.y + v.top * s, endY = centre.y + v.bottom * s), corner, all)
    }
    val (dy, k) = when (v.shape) {
        Shape.BOWL -> -.08f to .5f; Shape.MOON -> .02f to .72f; Shape.CUP -> -.12f to .52f; Shape.PLATE -> 0f to .62f; Shape.VASE -> -.26f to .56f; Shape.BOTTLE -> .4f to .5f
    }
    withTransform({ translate(centre.x, centre.y + dy * s); scale(k * s, k * s, Offset.Zero) }) { painting(v) }
    // Fine crackle in the glaze.
    val random = Random(v.number)
    repeat(26) {
        var p = centre + Offset(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1) * s; var a = random.nextFloat() * 6.28f
        val line = Path().apply { moveTo(p.x, p.y); repeat(5) { a += random.nextFloat() * 1.4f - .7f; p += Offset(cos(a), sin(a)) * (.09f * s); lineTo(p.x, p.y) } }
        drawPath(line, g.dark.copy(alpha = .16f), style = Stroke(.005f * s))
    }
    if (!plate) {
        val rim = v.top * s + centre.y
        drawRect(g.dark.copy(alpha = .5f), Offset(corner.x, rim), Size(all.width, .022f * s)); drawRect(g.light.copy(alpha = .5f), Offset(corner.x, rim + .022f * s), Size(all.width, .016f * s))
    }
    val shine = if (plate) centre - Offset(.42f * s, .48f * s) else mid - Offset(v.half * .42f * s, (v.bottom - v.top) * .17f * s)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .5f), Color.White.copy(alpha = 0f)), shine, .42f * s), .42f * s, shine)
}

private fun DrawScope.painting(v: Vessel) {
    val c = v.look.paint.copy(alpha = .88f); val random = Random(v.number * 31)
    fun line(width: Float, vararg p: Float) = drawPath(Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 4) quadraticTo(p[i], p[i + 1], p[i + 2], p[i + 3]) }, c, style = Stroke(width, cap = StrokeCap.Round))
    when (v.painting) {
        0 -> for ((y, w) in listOf(-.62f to .05f, -.5f to .02f, .5f to .02f, .62f to .05f)) if (v.shape == Shape.PLATE) drawCircle(c, .55f + y * .8f + .5f, Offset.Zero, style = Stroke(w)) else drawLine(c, Offset(-3f, y), Offset(3f, y), w)
        1 -> { // plum branch
            line(.075f, -1f, .75f, -.45f, .45f, -.1f, .05f, .12f, -.25f, .75f, -.62f); line(.045f, -.42f, .4f, -.5f, -.05f, -.3f, -.5f); line(.035f, .1f, -.2f, .5f, -.05f, .78f, .12f)
            for ((x, y) in listOf(.75f to -.62f, .38f to -.44f, -.3f to -.52f, -.46f to -.08f, .78f to .12f, .42f to -.02f, .02f to -.06f)) {
                val turn = random.nextFloat() * 6.28f; val r = .085f + random.nextFloat() * .03f
                repeat(5) { val a = turn + it * 2 * PI.toFloat() / 5; drawCircle(c, r, Offset(x + cos(a) * r * 1.15f, y + sin(a) * r * 1.15f)) }
                drawCircle(v.look.base, r * .5f, Offset(x, y))
            }
        }
        2 -> for ((x, y, side) in listOf(Triple(-.18f, -.3f, 1f), Triple(.2f, .35f, -1f))) withTransform({ translate(x, y); scale(side, 1f, Offset.Zero); rotate(-9f, Offset.Zero) }) { // two fish
            drawPath(Path().apply { moveTo(.62f, 0f); quadraticTo(.2f, -.34f, -.38f, -.04f); lineTo(-.72f, -.24f); quadraticTo(-.58f, .02f, -.7f, .26f); lineTo(-.38f, .06f); quadraticTo(.2f, .3f, .62f, 0f); close() }, c)
            drawCircle(v.look.base, .04f, Offset(.42f, -.05f))
            repeat(3) { drawArc(v.look.base.copy(alpha = .8f), -70f, 140f, false, Offset(-.22f + it * .16f, -.1f), Size(.14f, .2f), style = Stroke(.022f)) }
        }
        3 -> for (row in 0..5) for (col in -5..5) { // sea waves
            val at = Offset(col * .44f + (row % 2) * .22f, -.4f + row * .2f)
            drawCircle(v.look.base, .23f, at); for (r in listOf(.21f, .14f, .07f)) drawCircle(c, r, at, style = Stroke(.022f))
        }
        4 -> { // orchid
            repeat(9) { val x = -.75f + it * .19f + random.nextFloat() * .06f; val lean = (x + random.nextFloat() - .5f) * .75f; line(.05f, x * .3f, .85f, x * .4f + lean * .2f, -.1f, x * .6f + lean, -.65f + random.nextFloat() * .7f) }
            for ((x, y) in listOf(.3f to -.58f, -.36f to -.4f)) repeat(5) { val a = -2.6f + it * .55f; drawLine(c, Offset(x, y), Offset(x + cos(a) * .19f, y + sin(a) * .19f), .065f, StrokeCap.Round) }
        }
        else -> { // moon over hills
            drawCircle(c.copy(alpha = .75f), .27f, Offset(.32f, -.42f))
            for ((y, a) in listOf(.12f to .35f, .36f to .55f, .6f to .85f)) drawPath(Path().apply { moveTo(-3f, 3f); lineTo(-3f, y); var x = -3f; var up = random.nextBoolean(); while (x < 3f) { quadraticTo(x + .35f, y + if (up) -.42f else .1f, x + .7f, y); x += .7f; up = !up }; lineTo(3f, 3f); close() }, v.look.paint.copy(alpha = a))
            repeat(3) { val x = -.62f + it * .17f; drawPath(Path().apply { moveTo(x - .06f, -.36f - it * .07f); quadraticTo(x - .02f, -.44f - it * .07f, x, -.36f - it * .07f); quadraticTo(x + .02f, -.44f - it * .07f, x + .06f, -.36f - it * .07f) }, c, style = Stroke(.022f, cap = StrokeCap.Round)) }
        }
    }
}

/** The pot drawn once, so that each shard is only a cut-out of a picture. */
class Picture(val v: Vessel, val s: Float) {
    val image = ImageBitmap((2.1f * s).toInt(), (2.1f * s).toInt()).also { CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(it.width.toFloat(), it.height.toFloat())) { pot(v, Offset(1.05f * s, 1.05f * s), s) } }
    val shards = v.shards.map { path(it.edge, Offset.Zero, s) }
    val outline = path(v.outline, Offset.Zero, s)
}

/** Shard [i] with its middle at [at]; [size] is relative to the picture. */
fun DrawScope.shard(pic: Picture, i: Int, at: Offset, size: Float, angle: Float, lift: Float) {
    val c = pic.v.shards[i].centre.on(Offset.Zero, pic.s); val g = pic.v.look; val edge = pic.shards[i]
    fun put(shift: Offset, block: DrawScope.() -> Unit) = withTransform({ translate(at.x + shift.x, at.y + shift.y); scale(size, size, Offset.Zero); rotate(angle, Offset.Zero); translate(-c.x, -c.y) }, block)
    val drop = pic.s * (.018f + .05f * lift)
    put(Offset(drop * .4f, drop)) { drawPath(edge, Color.Black.copy(alpha = .22f)); drawPath(edge, Color.Black.copy(alpha = .10f), style = Stroke(drop)) }
    put(Offset.Zero) {
        clipPath(edge) { drawImage(pic.image, Offset(-1.05f * pic.s, -1.05f * pic.s)) }
        // The raw clay that shows where it broke.
        drawPath(edge, lerp(g.base, Color(0xFFE8D9C2), .7f), style = Stroke(pic.s * .014f, join = StrokeJoin.Round)); drawPath(edge, g.dark.copy(alpha = .6f), style = Stroke(pic.s * .004f))
    }
}

val GOLD = listOf(Color(0xFFB9832B), Color(0xFFF3CF6B), Color(0xFFFFF0B8), Color(0xFFDDA63A), Color(0xFFF6D777), Color(0xFFB57E28))

/** The gold already laid in the cracks. */
fun DrawScope.gold(lines: List<Path>, centre: Offset, s: Float, sheen: Float) {
    val brush = Brush.linearGradient(GOLD, Offset(-1f + sheen, -1f), Offset(1f + sheen, 1f), TileMode.Mirror)
    withTransform({ translate(centre.x, centre.y); scale(s, s, Offset.Zero) }) {
        for (l in lines) { drawPath(l, Color(0xFF5A3A10).copy(alpha = .55f), style = Stroke(.040f, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(l, brush, style = Stroke(.029f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        translate(-.004f, -.005f) { for (l in lines) drawPath(l, Color(0xFFFFFBE6).copy(alpha = .75f), style = Stroke(.006f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}

/** The filled parts of the cracks as lines in pot units; everything when [filled] is always true. */
fun lines(v: Vessel, filled: (Int, Int) -> Boolean): List<Path> = v.seams.mapIndexedNotNull { s, seam ->
    var any = false; var pen = false
    val p = Path()
    seam.points.forEachIndexed { k, at -> val o = at.on(Offset.Zero, 1f); if (filled(s, k)) { if (pen) p.lineTo(o.x, o.y) else { p.moveTo(o.x, o.y); p.lineTo(o.x + .0005f, o.y) }; pen = true; any = true } else pen = false }
    p.takeIf { any }
}

/** The pot's shadow on the table and the light around it. */
fun DrawScope.table(v: Vessel, centre: Offset, s: Float, glow: Float) {
    val g = v.look
    drawCircle(Brush.radialGradient(listOf(lerp(g.table, Color(0xFFFFE3A6), .16f + .3f * glow), lerp(g.table, Color(0xFFFFE3A6), 0f).copy(alpha = 0f)), centre, s * 1.9f), s * 1.9f, centre)
    val foot = centre + Offset(s * .05f, (if (v.shape == Shape.PLATE) .1f else v.bottom) * s); val w = (if (v.shape == Shape.PLATE) 1.02f else v.half * .95f) * s; val h = if (v.shape == Shape.PLATE) w else s * .13f
    withTransform({ translate(foot.x, foot.y); scale(w, h, Offset.Zero) }) { drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = .38f), .6f to Color.Black.copy(alpha = .26f), 1f to Color.Transparent, center = Offset.Zero, radius = 1f), 1f, Offset.Zero) }
}

/** A mended pot for the shelf. */
fun portrait(v: Vessel, side: Int = 480) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val s = side * .8f / maxOf(2 * v.half, v.bottom - v.top); val c = center - Offset(0f, (v.top + v.bottom) / 2 * s)
        table(v, c, s, .3f); pot(v, c, s); gold(lines(v) { _, _ -> true }, c, s, 0f)
    }
}
