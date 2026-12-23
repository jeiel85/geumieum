package com.jeiel85.geumieum.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Glassy notes for the gold, a tap of fired clay and a singing bowl, made here instead of shipped as files. */
class Sound(context: Context) {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir

    @Volatile private var notes = emptyList<Int?>()
    @Volatile private var clay: Int? = null
    @Volatile private var bowl: Int? = null

    init {
        // Making the waves takes seconds on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            notes = SCALE.mapIndexed { i, semis -> val w = 2 * PI * 392 * 2.0.pow(semis / 12.0); load("glass-v1-$i", 1.1) { t -> (sin(w * t) * exp(-4 * t) + .3 * sin(2.76 * w * t) * exp(-9 * t) + .1 * sin(5.4 * w * t) * exp(-18 * t)) * (t / .008).coerceAtMost(1.0) * .5 } }
            clay = Random(1).let { r -> load("clay-v1", .3) { t -> (sin(2 * PI * 740 * t) * exp(-38 * t) + .6 * sin(2 * PI * 1730 * t) * exp(-60 * t) + .35 * r.nextDouble(-1.0, 1.0) * exp(-190 * t)) * (t / .001).coerceAtMost(1.0) * .6 } }
            // Two nearly equal tones beat against each other, which makes a bowl sing.
            bowl = load("bowl-v1", 5.0) { t -> listOf(196.0 to .5, 197.1 to .4, 529.0 to .22, 531.3 to .16, 1010.0 to .07).withIndex().sumOf { (i, p) -> p.second * sin(2 * PI * p.first * t) * exp(-(.7 + i * .25) * t) } * (t / .02).coerceAtMost(1.0) * .7 }
        }
    }

    /** [step] climbs the scale and turns back at the top, so a long crack keeps singing. */
    fun gold(step: Int) { val n = SCALE.size - 1; val k = step.mod(2 * n); play(notes.getOrNull(if (k > n) 2 * n - k else k), .28f) }
    fun clay(volume: Float = .5f) = play(clay, volume)
    fun bowl() = play(bowl, .8f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) { val part = File(dir, "$name.part"); DataOutputStream(part.outputStream().buffered()).use { o ->
            fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
            o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
            for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 2000.0).coerceAtMost(1.0) * 32000).toInt(), 2)
        }; if (!part.renameTo(file)) throw IOException("cannot rename $part") }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Geumieum", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050; val SCALE = listOf(0, 2, 4, 7, 9, 12, 14, 16, 19) }
}
