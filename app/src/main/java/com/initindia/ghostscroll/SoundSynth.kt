package com.initindia.ghostscroll

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * All of Scrolly's sounds are generated here, in code. No recordings or sound files are
 * used, so there are no royalties or third-party licences: the sounds are part of
 * Ghost Scroll itself (GPL-3.0-or-later).
 */
object SoundSynth {
    const val RATE = 22050

    enum class Sound(val label: String, val scary: Boolean) {
        CACKLE("Evil cackle", true),
        VILLAIN("Deep villain laugh", true),
        WAIL("Ghostly wail", true),
        WHISPER("Whisper (phone's voice)", true),
        CHAINS("Chains and wind", true),
        DOOR("Creaking door and groan", true),
        HEARTBEAT("Heartbeat", true),
        STING("Horror sting", true),
        REVERSE("Reverse laugh", true),
        WHOOSH("Soft whoosh", false),
        WHOOSH_FIRE("Whoosh with fire crackle", false),
        CHIME("Gentle chime", false),
        BOO("Cute \"boo!\" and giggle", false),
        BOING("Cartoon boing", false)
    }

    private val cache = HashMap<Sound, ShortArray>()

    @Synchronized
    fun pcm(sound: Sound): ShortArray = cache.getOrPut(sound) { toPcm(render(sound)) }

    private fun render(sound: Sound): FloatArray = when (sound) {
        Sound.CACKLE -> cackle()
        Sound.VILLAIN -> villain()
        Sound.WAIL -> wail()
        Sound.WHISPER -> wail() // only used if the phone has no voice; see ScrollySound
        Sound.CHAINS -> chains()
        Sound.DOOR -> door()
        Sound.HEARTBEAT -> heartbeat()
        Sound.STING -> sting()
        Sound.REVERSE -> reverb(villain().reversedArray(), 0.12f, 0.45f)
        Sound.WHOOSH -> whoosh(1.3f)
        Sound.WHOOSH_FIRE -> mix(whoosh(1.4f), crackle(1.4f), 1f, 0.55f)
        Sound.CHIME -> chime()
        Sound.BOO -> boo()
        Sound.BOING -> boing()
    }

    // ---------- building blocks ----------

    private fun buf(seconds: Float) = FloatArray((seconds * RATE).toInt())

    /** Two-pole resonant band-pass filter (biquad). */
    private class BandPass(freq: Float, q: Float) {
        private var b0 = 0f; private var b2 = 0f; private var a1 = 0f; private var a2 = 0f
        private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
        init { set(freq, q) }
        fun set(freq: Float, q: Float) {
            val w = 2.0 * PI * freq / RATE
            val alpha = sin(w) / (2 * q)
            val a0 = 1 + alpha
            b0 = (alpha / a0).toFloat(); b2 = (-alpha / a0).toFloat()
            a1 = (-2 * kotlin.math.cos(w) / a0).toFloat(); a2 = ((1 - alpha) / a0).toFloat()
        }
        fun run(x: Float): Float {
            val y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
    }

    private class LowPass(private val k: Float) {
        private var y = 0f
        fun run(x: Float): Float { y += k * (x - y); return y }
    }

    private fun saw(phase: Double): Float = (2.0 * (phase - kotlin.math.floor(phase + 0.5))).toFloat()

    /** A voiced syllable: sawtooth through two vowel formants, with an envelope. */
    private fun syllable(out: FloatArray, start: Int, len: Int, f0From: Float, f0To: Float,
                         f1: Float, f2: Float, breath: Float = 0.15f, vibrato: Float = 0f) {
        val bp1 = BandPass(f1, 6f)
        val bp2 = BandPass(f2, 8f)
        var phase = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= out.size) break
            val t = i.toFloat() / len
            val f0 = f0From + (f0To - f0From) * t + vibrato * sin(2 * PI * 6 * i / RATE).toFloat()
            phase += f0 / RATE
            val src = saw(phase) + breath * (Random.nextFloat() * 2 - 1)
            val env = when {
                t < 0.08f -> t / 0.08f
                t > 0.6f -> (1 - t) / 0.4f
                else -> 1f
            }
            out[idx] += (bp1.run(src) * 1.2f + bp2.run(src) * 0.8f) * env
        }
    }

    private fun reverb(x: FloatArray, delaySec: Float, feedback: Float): FloatArray {
        val d = (delaySec * RATE).toInt()
        val tail = (d * 6)
        val y = FloatArray(x.size + tail)
        for (i in y.indices) {
            val dry = if (i < x.size) x[i] else 0f
            y[i] = dry + if (i >= d) y[i - d] * feedback else 0f
        }
        return y
    }

    private fun mix(a: FloatArray, b: FloatArray, ga: Float, gb: Float): FloatArray {
        val y = FloatArray(maxOf(a.size, b.size))
        for (i in y.indices) {
            y[i] = (if (i < a.size) a[i] * ga else 0f) + (if (i < b.size) b[i] * gb else 0f)
        }
        return y
    }

    private fun toPcm(x: FloatArray): ShortArray {
        var peak = 1e-6f
        for (v in x) peak = maxOf(peak, abs(v))
        val g = 0.9f / peak
        // short fade in/out to avoid clicks
        val fade = RATE / 100
        return ShortArray(x.size) { i ->
            var v = x[i] * g
            if (i < fade) v *= i.toFloat() / fade
            if (i > x.size - fade) v *= (x.size - i).toFloat() / fade
            (v.coerceIn(-1f, 1f) * 32767).toInt().toShort()
        }
    }

    // ---------- scary sounds ----------

    private fun cackle(): FloatArray {
        val out = buf(1.6f)
        var t = 0
        val syl = (0.085f * RATE).toInt()
        val gap = (0.045f * RATE).toInt()
        for (k in 0 until 9) {
            val f = 950f - k * 45f
            syllable(out, t, syl, f, f * 0.9f, 900f, 2600f, breath = 0.5f)
            t += syl + gap
        }
        return reverb(out, 0.07f, 0.3f)
    }

    private fun villain(): FloatArray {
        val out = buf(1.9f)
        var t = 0
        val syl = (0.24f * RATE).toInt()
        val gap = (0.09f * RATE).toInt()
        for (k in 0 until 5) {
            val f = 118f - k * 6f
            syllable(out, t, syl, f, f * 0.85f, 700f, 1150f, breath = 0.2f, vibrato = 3f)
            t += syl + gap
        }
        // add a sub-octave for a big, deep voice
        val deep = FloatArray(out.size)
        val lp = LowPass(0.05f)
        for (i in out.indices) deep[i] = lp.run(out[i])
        return reverb(mix(out, deep, 1f, 1.5f), 0.11f, 0.4f)
    }

    private fun wail(): FloatArray {
        val out = buf(1.9f)
        var phase = 0.0
        val lp = LowPass(0.08f)
        for (i in out.indices) {
            val t = i.toFloat() / out.size
            val f = when {
                t < 0.45f -> 300f + 330f * (t / 0.45f)
                else -> 630f - 380f * ((t - 0.45f) / 0.55f)
            } + 18f * sin(2 * PI * 5.5 * i / RATE).toFloat()
            phase += f / RATE
            val tone = sin(2 * PI * phase).toFloat() + 0.35f * sin(4 * PI * phase).toFloat()
            val air = lp.run(Random.nextFloat() * 2 - 1) * 0.6f
            val env = sin(PI * t).toFloat()
            out[i] = (tone * 0.8f + air) * env
        }
        return reverb(out, 0.13f, 0.45f)
    }

    private fun chains(): FloatArray {
        val out = buf(1.8f)
        // wind
        val lp = LowPass(0.02f)
        for (i in out.indices) {
            val m = 0.5f + 0.5f * sin(2 * PI * 0.8 * i / RATE).toFloat()
            out[i] = lp.run(Random.nextFloat() * 2 - 1) * 3f * m
        }
        // metal clinks: inharmonic partials with fast decay
        val partials = floatArrayOf(2100f, 3720f, 5310f, 6880f)
        repeat(14) {
            val start = Random.nextInt((out.size * 0.9f).toInt())
            val len = (0.12f * RATE).toInt()
            val amp = 0.4f + Random.nextFloat() * 0.6f
            for (i in 0 until len) {
                val idx = start + i
                if (idx >= out.size) break
                val e = exp(-i / (0.025f * RATE))
                var v = 0f
                for ((n, p) in partials.withIndex()) v += sin(2 * PI * p * (1 + Random.nextFloat() * 0.002f) * i / RATE).toFloat() / (n + 1)
                out[idx] += v * e * amp
            }
        }
        return out
    }

    private fun door(): FloatArray {
        val creakLen = (1.1f * RATE).toInt()
        val out = buf(1.9f)
        // creak: irregular clicks (stick-slip friction) through a resonance
        val bp = BandPass(1100f, 4f)
        var next = 0
        for (i in 0 until creakLen) {
            var x = 0f
            if (i >= next) {
                x = 1f
                val t = i.toFloat() / creakLen
                val f = 70f + 140f * sin(PI * t).toFloat() + Random.nextFloat() * 25f
                next = i + (RATE / f).toInt()
            }
            out[i] = bp.run(x) * 3f
        }
        // groan
        syllable(out, creakLen, (0.75f * RATE).toInt(), 85f, 62f, 500f, 900f, breath = 0.3f, vibrato = 2f)
        return reverb(out, 0.09f, 0.35f)
    }

    private fun heartbeat(): FloatArray {
        val out = buf(1.9f)
        fun thump(start: Int, f: Float, len: Float, amp: Float) {
            val n = (len * RATE).toInt()
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val e = exp(-i / (0.035f * RATE))
                out[idx] += tanh(2.5f * sin(2 * PI * f * i / RATE).toFloat()) * e * amp
            }
        }
        var t = 0
        repeat(3) {
            thump(t, 58f, 0.18f, 1f)
            thump(t + (0.19f * RATE).toInt(), 48f, 0.16f, 0.75f)
            t += (0.6f * RATE).toInt()
        }
        return out
    }

    private fun sting(): FloatArray {
        val out = buf(1.9f)
        val droneEnd = (1.25f * RATE).toInt()
        val lp = LowPass(0.04f)
        var p1 = 0.0; var p2 = 0.0
        for (i in 0 until droneEnd) {
            p1 += 55.0 / RATE; p2 += 58.3 / RATE
            val v = saw(p1) + saw(p2)
            out[i] = lp.run(v) * (i.toFloat() / droneEnd) * 2.2f
        }
        val hit = floatArrayOf(440f, 466f, 622f, 932f)
        for (i in droneEnd until out.size) {
            val k = i - droneEnd
            val e = exp(-k / (0.25f * RATE))
            var v = (Random.nextFloat() * 2 - 1) * exp(-k / (0.03f * RATE))
            for (f in hit) v += 0.5f * saw(f.toDouble() * k / RATE)
            out[i] = v * e
        }
        return reverb(out, 0.1f, 0.4f)
    }

    // ---------- friendly sounds ----------

    private fun whoosh(seconds: Float): FloatArray {
        val out = buf(seconds)
        val bp = BandPass(500f, 1.2f)
        for (i in out.indices) {
            val t = i.toFloat() / out.size
            val f = 400f + 1700f * sin(PI * t).toFloat()
            if (i % 64 == 0) bp.set(f, 1.2f)
            out[i] = bp.run(Random.nextFloat() * 2 - 1) * sin(PI * t).toFloat()
        }
        return out
    }

    private fun crackle(seconds: Float): FloatArray {
        val out = buf(seconds)
        val bp = BandPass(3000f, 1.5f)
        for (i in out.indices) {
            val x = if (Random.nextFloat() < 0.004f) (Random.nextFloat() * 2 - 1) * 6f else 0f
            val rumble = (Random.nextFloat() * 2 - 1) * 0.05f
            out[i] = bp.run(x) + rumble * sin(PI * i / out.size).toFloat()
        }
        return out
    }

    private fun chime(): FloatArray {
        val out = buf(1.4f)
        val freqs = floatArrayOf(880f, 1320f, 1760f)
        for (i in out.indices) {
            var v = 0f
            for ((n, f) in freqs.withIndex()) v += sin(2 * PI * f * i / RATE).toFloat() * exp(-i / ((0.45f - n * 0.1f) * RATE)) / (n + 1)
            out[i] = v
        }
        return out
    }

    private fun boo(): FloatArray {
        val out = buf(1.3f)
        syllable(out, 0, (0.45f * RATE).toInt(), 260f, 200f, 320f, 850f, breath = 0.1f, vibrato = 4f)
        var t = (0.55f * RATE).toInt()
        repeat(4) {
            syllable(out, t, (0.07f * RATE).toInt(), 620f, 560f, 900f, 2400f, breath = 0.4f)
            t += (0.11f * RATE).toInt()
        }
        return out
    }

    private fun boing(): FloatArray {
        val out = buf(0.8f)
        var phase = 0.0
        for (i in out.indices) {
            val e = exp(-i / (0.25f * RATE))
            val f = 180f + 120f * sin(2 * PI * 9 * i / RATE).toFloat() * e
            phase += f / RATE
            out[i] = sin(2 * PI * phase).toFloat() * e
        }
        return out
    }
}
