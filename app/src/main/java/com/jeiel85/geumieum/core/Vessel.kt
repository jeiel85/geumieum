package com.jeiel85.geumieum.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class P(val x: Double, val y: Double) {
    operator fun plus(o: P) = P(x + o.x, y + o.y)
    operator fun minus(o: P) = P(x - o.x, y - o.y)
    operator fun times(k: Double) = P(x * k, y * k)
    fun to(o: P) = hypot(x - o.x, y - o.y)
}

/** Half the width of a pot at each height, top to bottom. An empty profile is a plate seen from above. */
enum class Shape(val title: String, val profile: List<P>) {
    BOWL("사발", listOf(P(.98, -.46), P(.90, -.12), P(.60, .26), P(.36, .44), P(.35, .56))),
    MOON("달항아리", listOf(P(.36, -.84), P(.38, -.74), P(.82, -.38), P(.93, .0), P(.80, .40), P(.42, .76), P(.40, .84))),
    CUP("찻잔", listOf(P(.72, -.62), P(.71, -.20), P(.60, .28), P(.36, .52), P(.36, .64))),
    PLATE("접시", emptyList()),
    VASE("매병", listOf(P(.24, -1.0), P(.21, -.91), P(.36, -.80), P(.66, -.48), P(.58, .02), P(.38, .58), P(.40, .98))),
    BOTTLE("술병", listOf(P(.24, -1.0), P(.17, -.86), P(.19, -.46), P(.44, -.06), P(.67, .40), P(.56, .78), P(.42, .92)));

    /** The outline, clockwise on screen. */
    fun outline(): List<P> {
        if (profile.isEmpty()) return List(72) { val a = 2 * PI * it / 72; P(.92 * cos(a), .92 * sin(a)) }
        val side = ArrayList<P>()
        // A Hermite curve through the points, with slopes taken from the neighbours.
        fun slope(i: Int): Double { val a = profile[maxOf(i - 1, 0)]; val b = profile[minOf(i + 1, profile.lastIndex)]; return (b.x - a.x) / (b.y - a.y) }
        for (i in 0 until profile.lastIndex) {
            val a = profile[i]; val b = profile[i + 1]; val h = b.y - a.y
            for (k in 0 until STEPS) {
                val t = k / STEPS.toDouble(); val t2 = t * t; val t3 = t2 * t
                side += P((2 * t3 - 3 * t2 + 1) * a.x + (t3 - 2 * t2 + t) * h * slope(i) + (-2 * t3 + 3 * t2) * b.x + (t3 - t2) * h * slope(i + 1), a.y + h * t)
            }
        }
        side += profile.last()
        return side + side.reversed().map { P(-it.x, it.y) }
    }
    private companion object { const val STEPS = 7 }
}

/** A piece of the pot. [edge] is where it belongs in the whole; [centre] is what it turns around. */
class Shard(val edge: List<P>) {
    val area = area(edge)
    val centre = centroid(edge)
    val radius = edge.maxOf { it.to(centre) }
}

/** The crack between two shards, as points a finger can follow. */
class Seam(val points: List<P>)

/** Pot [number] and how it broke. The number seeds everything, so a pot is the same for everyone. */
class Vessel(val number: Int) {
    val shape = Shape.entries[(number - 1) % Shape.entries.size]
    val glaze = (number * 2 + 3 + (number - 1) / 30) % GLAZES
    val painting = (number * 7 + number / 5) % PAINTINGS
    val outline = shape.outline()
    val shards: List<Shard>
    val seams: List<Seam>
    val turns: List<Int>

    init {
        val random = Random(number * 7919L + 17)
        val count = (3 + (number + 1) / 2).coerceAtMost(MOST)
        // A narrow neck seldom breaks into many good pieces, so after enough tries it breaks into one fewer.
        val cells = (count downTo 2).firstNotNullOf { n -> (1..TRIES).firstNotNullOfOrNull { crack(outline, n, random) } }
        val cracks = HashMap<Pair<Int, Int>, List<P>>()
        // The lower-numbered shard draws the shared line; the other one walks it backwards, so they fit exactly.
        cells.forEachIndexed { i, cell -> cell.forEachIndexed { k, v -> if (v.next > i) cracks[i to v.next] = rough(v.at, cell[(k + 1) % cell.size].at, random) } }
        shards = cells.mapIndexed { i, cell ->
            Shard(cell.flatMap { v ->
                when {
                    v.next < 0 -> listOf(v.at)
                    v.next > i -> cracks.getValue(i to v.next).dropLast(1)
                    else -> cracks.getValue(v.next to i).reversed().dropLast(1)
                }
            })
        }
        seams = cracks.toSortedMap(compareBy({ it.first }, { it.second })).values.map { Seam(even(it)) }
        turns = shards.map { if (number < 3) 0 else random.nextInt(4) }
    }

    companion object { const val GLAZES = 5; const val PAINTINGS = 6; const val MOST = 15; private const val TRIES = 120 }
}

/** A corner of a cell and which neighbour lies across the side that starts here (-1: outside the pot). */
private class Corner(val at: P, val next: Int)

/** Voronoi cells inside [outline], or null when these seeds give a sliver or a cell in two parts. */
private fun crack(outline: List<P>, count: Int, random: Random): List<List<Corner>>? {
    val seeds = ArrayList<P>()
    while (seeds.size < count) {
        val candidates = List(4) { inside(outline, random) }
        seeds += if (seeds.isEmpty()) candidates[0] else candidates.maxBy { c -> seeds.minOf { it.to(c) } }
    }
    val least = area(outline) / count * .32
    return seeds.mapIndexed { i, s ->
        var cell = outline.map { Corner(it, -1) }
        for (j in seeds.indices.filter { it != i }.sortedBy { seeds[it].to(s) }) cell = cut(cell, s, seeds[j], j) ?: return null
        if (area(cell.map { it.at }) < least) return null
        cell
    }
}

private fun inside(outline: List<P>, random: Random): P {
    while (true) {
        val p = P(random.nextDouble(-1.0, 1.0), random.nextDouble(-1.0, 1.0))
        var odd = false
        outline.indices.forEach { i -> val a = outline[i]; val b = outline[(i + 1) % outline.size]; if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) odd = !odd }
        if (odd) return p
    }
}

/** Keeps the part of [cell] nearer to [mine] than to [other]; null when the line would split it in two. */
private fun cut(cell: List<Corner>, mine: P, other: P, label: Int): List<Corner>? {
    val n = other - mine; val mid = (mine + other) * .5
    val side = cell.map { (it.at.x - mid.x) * n.x + (it.at.y - mid.y) * n.y }
    if (cell.indices.count { (side[it] <= 0) != (side[(it + 1) % cell.size] <= 0) } > 2) return null
    val out = ArrayList<Corner>()
    for (k in cell.indices) {
        val a = cell[k]; val b = cell[(k + 1) % cell.size]; val sa = side[k]; val sb = side[(k + 1) % cell.size]
        if (sa <= 0) out += a
        if ((sa <= 0) != (sb <= 0)) out += Corner(a.at + (b.at - a.at) * (sa / (sa - sb)), if (sa <= 0) label else a.next)
    }
    return out
}

/** A straight break made to look like one in fired clay: a slight bow and small teeth. */
private fun rough(a: P, b: P, random: Random): List<P> {
    val length = a.to(b); if (length < .05) return listOf(a, b)
    val across = P(-(b.y - a.y) / length, (b.x - a.x) / length)
    val n = (length / .055).toInt().coerceAtLeast(2); val bow = random.nextDouble(-.07, .07) * length
    return List(n + 1) { k ->
        val t = k / n.toDouble()
        if (k == 0) a else if (k == n) b else a + (b - a) * t + across * (bow * sin(PI * t) + random.nextDouble(-1.0, 1.0) * minOf(.013, length * .05))
    }
}

/** The same line with points at even steps, both ends kept. */
private fun even(line: List<P>): List<P> {
    val total = line.zipWithNext { a, b -> a.to(b) }.sum(); val n = (total / STEP).toInt().coerceAtLeast(1)
    var i = 0; var before = 0.0
    return List(n + 1) { k ->
        val want = total * k / n
        while (i < line.size - 2 && before + line[i].to(line[i + 1]) < want) { before += line[i].to(line[i + 1]); i++ }
        val part = line[i].to(line[i + 1])
        line[i] + (line[i + 1] - line[i]) * (if (part == 0.0) 0.0 else ((want - before) / part).coerceIn(0.0, 1.0))
    }
}
private const val STEP = .028

private fun signed(p: List<P>) = p.indices.sumOf { val a = p[it]; val b = p[(it + 1) % p.size]; a.x * b.y - b.x * a.y } / 2
fun area(p: List<P>) = abs(signed(p))
private fun centroid(p: List<P>): P {
    var x = 0.0; var y = 0.0
    for (i in p.indices) { val a = p[i]; val b = p[(i + 1) % p.size]; val c = a.x * b.y - b.x * a.y; x += (a.x + b.x) * c; y += (a.y + b.y) * c }
    return P(x, y) * (1 / (6 * signed(p)))
}
