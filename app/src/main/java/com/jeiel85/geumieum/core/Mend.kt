package com.jeiel85.geumieum.core

/** One pot being mended: first the shards go back, then gold fills the cracks. [log] is an earlier [Mend.log]. */
class Mend(val vessel: Vessel, log: String = "") {
    private val turns = vessel.turns.toIntArray()
    private val placed = BooleanArray(turns.size)
    private val starts = vessel.seams.runningFold(0) { sum, s -> sum + s.points.size }
    private val gold = BooleanArray(starts.last())

    init {
        val (pieces, seams) = log.split('|').takeIf { it.size == 2 } ?: listOf("", "")
        // A log from a pot that broke differently is of no use.
        if (pieces.length == turns.size && seams.length == gold.size) {
            pieces.forEachIndexed { i, c -> if (c == 'p') { placed[i] = true; turns[i] = 0 } else c.digitToIntOrNull()?.let { turns[i] = it % 4 } }
            if (whole) seams.forEachIndexed { i, c -> gold[i] = c == '1' }
        }
    }

    val log get() = turns.indices.joinToString("") { if (placed[it]) "p" else "${turns[it]}" } + "|" + gold.joinToString("") { if (it) "1" else "0" }
    val whole get() = placed.all { it }
    val done get() = whole && gold.all { it }
    val filled get() = gold.count { it } / gold.size.toFloat()
    fun placed(i: Int) = placed[i]
    fun turn(i: Int) = turns[i]
    fun gold(seam: Int, point: Int) = gold[starts[seam] + point]

    fun rotate(i: Int) { if (!placed[i]) turns[i] = (turns[i] + 1) % 4 }

    /** Lets go of shard [i] with its middle at [at]; true when it clicks into the pot. */
    fun drop(i: Int, at: P): Boolean {
        if (placed[i] || turns[i] != 0 || at.to(vessel.shards[i].centre) > NEAR) return false
        placed[i] = true; return true
    }

    /** Puts the first loose shard back; null when there is none. */
    fun help(): Int? = placed.indexOfFirst { !it }.takeIf { it >= 0 }?.also { turns[it] = 0; placed[it] = true }

    /** Gold from a brush moved from [a] to [b]. Returns how many points it newly filled. */
    fun brush(a: P, b: P, reach: Double = BRUSH): Int {
        if (!whole) return 0
        var n = 0
        vessel.seams.forEachIndexed { s, seam -> seam.points.forEachIndexed { k, p -> val i = starts[s] + k; if (!gold[i] && distance(p, a, b) < reach) { gold[i] = true; n++ } } }
        // The last crumbs are not worth hunting for.
        if (n > 0 && filled > ENOUGH) gold.fill(true)
        return n
    }

    private fun distance(p: P, a: P, b: P): Double {
        val d = b - a; val l = d.x * d.x + d.y * d.y
        return if (l == 0.0) p.to(a) else p.to(a + d * (((p.x - a.x) * d.x + (p.y - a.y) * d.y) / l).coerceIn(0.0, 1.0))
    }

    companion object { const val NEAR = .2; const val BRUSH = .085; const val ENOUGH = .97f }
}
