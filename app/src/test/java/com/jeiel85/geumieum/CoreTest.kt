package com.jeiel85.geumieum

import com.jeiel85.geumieum.core.*
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    private val pots = (1..240).map { Vessel(it) }

    @Test fun `the shards make up the whole pot and none is a sliver`() = pots.forEach { v ->
        val whole = area(v.outline)
        assertEquals("pot ${v.number}", whole, v.shards.sumOf { it.area }, 1e-6)
        assertTrue("pot ${v.number}", v.shards.all { it.area > whole / v.shards.size * .22 })
    }

    @Test fun `a pot breaks the same way every time and later pots break into more`() {
        for (n in listOf(1, 7, 40)) { val a = Vessel(n); val b = Vessel(n); assertEquals(a.shards.map { it.edge }, b.shards.map { it.edge }); assertEquals(a.turns, b.turns) }
        assertEquals(4, pots[0].shards.size); 
        val late = pots.filter { it.number > 60 }.groupBy({ it.shape }, { it.shards.size })
        println("shards in late pots: ${late.mapValues { it.value.average() }}")
        assertEquals(Vessel.MOST, late.values.maxOf { it.max() }); assertTrue(late.values.all { it.min() >= 7 })
    }

    @Test fun `every shard touches a crack and cracks lie on two shards`() = pots.take(60).forEach { v ->
        for (s in v.seams) for (end in listOf(s.points.first(), s.points.last()))
            assertTrue("pot ${v.number}", v.shards.count { shard -> shard.edge.any { it.to(end) < 1e-6 } } >= 2)
        assertTrue(v.shards.all { shard -> v.seams.any { s -> shard.edge.any { it.to(s.points.first()) < 1e-6 } } })
    }

    @Test fun `a shard clicks in only the right way up and near its place`() {
        val v = pots.first { it.turns[0] == 1 }; val m = Mend(v); val home = v.shards[0].centre
        assertFalse(m.drop(0, home)); repeat(3) { m.rotate(0) }
        assertFalse(m.drop(0, home + P(.5, .0))); assertTrue(m.drop(0, home + P(.1, .1)))
        m.rotate(0); assertEquals(0, m.turn(0)); assertTrue(m.placed(0))
    }

    @Test fun `gold waits for the last shard and then a brush along the cracks finishes the pot`() = pots.take(30).forEach { v ->
        val m = Mend(v); val far = P(-2.0, -2.0); val to = P(2.0, 2.0)
        assertEquals(0, m.brush(far, to)); while (m.help() != null) assertFalse(m.done)
        assertTrue(m.whole); assertFalse(m.done)
        for (s in v.seams) s.points.zipWithNext { a, b -> m.brush(a, b) }
        assertTrue("pot ${v.number}", m.done); assertEquals(1f, m.filled, 0f)
    }

    @Test fun `play goes on from the log and a useless log is ignored`() {
        val v = Vessel(9); val m = Mend(v); m.help(); m.rotate(3)
        val again = Mend(v, m.log); assertEquals(m.log, again.log); assertTrue(again.placed(0)); assertEquals(m.turn(3), again.turn(3))
        while (m.help() != null) Unit
        m.brush(v.seams[0].points[0], v.seams[0].points.last()); assertTrue(m.filled > 0); assertEquals(m.log, Mend(v, m.log).log)
        for (bad in listOf("", "x", "pp|1", "|", "${m.log}|")) assertEquals(Mend(v).log, Mend(v, bad).log)
    }

    @Test fun `the next pot never has the same glaze, shape or painting`() {
        pots.zipWithNext { a, b -> assertTrue("pot ${b.number}", a.glaze != b.glaze && a.shape != b.shape && a.painting != b.painting) }
        assertEquals("every mix of shape and glaze within 30 pots", 30, pots.take(30).map { it.shape to it.glaze }.toSet().size)
    }
}
