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
        WHISPER("Ghostly whisper (no words)", true),
        CHAINS("Chains and wind", true),
        DOOR("Creaking door and groan", true),
        HEARTBEAT("Heartbeat", true),
        STING("Horror sting", true),
        REVERSE("Reverse laugh", true),
        WHOOSH("Soft whoosh", false),
        WHOOSH_FIRE("Whoosh with fire crackle", false),
        CHIME("Gentle chime", false),
        BOO("Cute \"boo!\" and giggle", false),
        BOING("Cartoon boing", false),
        PIPS("Catch-me pips", false),
        PIPS_SCARY("Catch-me pips (scary)", false),
        PIPS_KIDS("Catch-me pips (kids)", false)
    }

    /**
     * 30-second suspense before Scrolly's first flight (SPEC.md §8, Arrival signal).
     * Night (7 pm – 6 am) and day sets never share a sound. Kids style only uses the gentle ones.
     */
    enum class Arrival(val label: String, val night: Boolean, val kidsOk: Boolean) {
        // night
        WOLVES("Wolves howling in the wind", true, false),
        OWL("Owl hooting in the dark", true, true),
        FROGS("Frogs croaking by a pond", true, true),
        BELL("Distant bell tolling midnight", true, false),
        FOOTSTEPS("Slow footsteps on a creaking floor", true, false),
        MUSIC_BOX("Out-of-tune music box", true, false),
        WHISPERS("Whispering voices", true, false),
        BREATHING("Heavy breathing in the dark", true, false),
        ROCKING_CHAIR("Creaking rocking chair", true, false),
        DOOR_OPEN("Old door slowly opening", true, false),
        WINDOW("Window creaking open in the wind", true, false),
        TUB_DRIP("Tap dripping into a tub", true, false),
        SNAKE("Snake crawling and rattling", true, false),
        BULB("Old bulb buzzing and cracking", true, false),
        HEARTBEAT_DRONE("Heartbeat getting faster", true, false),
        KITE_BIRD("Kite birds screeching overhead", true, false),
        BATS("Bats flying past", true, false),
        DRUMS("Old drums in the distance: dham… dham… dham", true, false),
        RIVER("River flowing in the dark", true, true),
        // day
        CRICKETS("Crickets", false, true),
        CROWS("Crows cawing", false, false),
        CLOCK("Clock ticking faster", false, true),
        CHIMES("Eerie wind chimes", false, true),
        THUNDER("Thunder and rain", false, false),
        STRINGS("Horror violins rising", false, false),
        DRIP("Water dripping in an empty room", false, false),
        RADIO("Old radio static and voices", false, false),
        FLIES("Eerie buzzing", false, false)
    }

    private var arrivalCache: Pair<Arrival, ShortArray>? = null

    @Synchronized
    fun arrivalPcm(a: Arrival): ShortArray {
        arrivalCache?.let { if (it.first == a) return it.second }
        val pcm = toPcm(crescendo(renderArrival(a)))
        arrivalCache = a to pcm
        return pcm
    }

    private val cache = HashMap<Sound, ShortArray>()

    @Synchronized
    fun pcm(sound: Sound): ShortArray = cache.getOrPut(sound) { toPcm(render(sound)) }

    private fun render(sound: Sound): FloatArray = when (sound) {
        Sound.CACKLE -> cackle()
        Sound.VILLAIN -> villain()
        Sound.WAIL -> wail()
        Sound.WHISPER -> ghostWhisper()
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
        Sound.PIPS -> ghostPips(880f, 640f, 0.2f, 0.35f)
        Sound.PIPS_SCARY -> ghostPips(420f, 300f, 0.26f, 0.5f)
        Sound.PIPS_KIDS -> ghostPips(1250f, 1500f, 0.14f, 0.25f)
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

    /** Ghostly "woo-oo" pips with an echo, for the catch-me reminder. */
    private fun ghostPips(from: Float, to: Float, noteSec: Float, gapSec: Float): FloatArray {
        val out = buf(3 * (noteSec + gapSec) + 0.2f)
        var t = 0
        repeat(3) { k ->
            val n = (noteSec * RATE).toInt()
            var phase = 0.0
            val f0 = from * (1f + 0.06f * k)
            val f1 = to * (1f + 0.06f * k)
            for (i in 0 until n) {
                val idx = t + i
                if (idx >= out.size) break
                val x = i.toFloat() / n
                val f = f0 + (f1 - f0) * x + 0.04f * f0 * sin(2 * PI * 7 * i / RATE).toFloat()
                phase += f / RATE
                val e = sin(PI * x).toFloat()
                out[idx] += (sin(2 * PI * phase).toFloat() + 0.2f * sin(4 * PI * phase).toFloat()) * e
            }
            t += ((noteSec + gapSec) * RATE).toInt()
        }
        return reverb(out, 0.12f, 0.45f)
    }

    // ---------- arrival signals (30 s) ----------

    private const val ARRIVAL_SEC = 30f

    /** Rises from quiet to full over the 30 seconds, for suspense. */
    private fun crescendo(x: FloatArray): FloatArray {
        for (i in x.indices) {
            val t = i.toFloat() / x.size
            x[i] *= 0.15f + 0.85f * t * t
        }
        return x
    }

    private fun wind(seconds: Float, k: Float = 0.015f, amp: Float = 3f): FloatArray {
        val out = buf(seconds)
        val lp = LowPass(k)
        val rate1 = 0.13 + Random.nextDouble() * 0.1
        for (i in out.indices) {
            val m = 0.55f + 0.45f * sin(2 * PI * rate1 * i / RATE).toFloat()
            out[i] = lp.run(Random.nextFloat() * 2 - 1) * amp * m
        }
        return out
    }

    private fun renderArrival(a: Arrival): FloatArray = when (a) {
        Arrival.WOLVES -> wolves()
        Arrival.OWL -> owl()
        Arrival.BELL -> bell()
        Arrival.THUNDER -> thunder()
        Arrival.CLOCK -> clock()
        Arrival.CRICKETS -> crickets()
        Arrival.CROWS -> crows()
        Arrival.FLIES -> flies()
        Arrival.FROGS -> frogs()
        Arrival.FOOTSTEPS -> footsteps()
        Arrival.MUSIC_BOX -> musicBox()
        Arrival.WHISPERS -> whispers()
        Arrival.BREATHING -> breathing()
        Arrival.ROCKING_CHAIR -> rockingChair()
        Arrival.CHIMES -> chimes()
        Arrival.STRINGS -> strings()
        Arrival.DRIP -> drip()
        Arrival.RADIO -> radio()
        Arrival.HEARTBEAT_DRONE -> heartbeatDrone()
        Arrival.DOOR_OPEN -> doorOpen()
        Arrival.WINDOW -> windowOpen()
        Arrival.TUB_DRIP -> tubDrip()
        Arrival.SNAKE -> snake()
        Arrival.BULB -> bulb()
        Arrival.KITE_BIRD -> kiteBird()
        Arrival.BATS -> bats()
        Arrival.DRUMS -> drums()
        Arrival.RIVER -> river()
    }

    private fun howl(out: FloatArray, start: Int, base: Float, gain: Float) {
        val len = (3.6f * RATE).toInt()
        val bp = BandPass(900f, 2f)
        var phase = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= out.size) break
            val t = i.toFloat() / len
            val f = when {
                t < 0.2f -> base + base * (t / 0.2f)
                t < 0.65f -> base * 2f + 12f * sin(2 * PI * 5 * i / RATE).toFloat()
                else -> base * 2f - base * 0.9f * ((t - 0.65f) / 0.35f)
            }
            phase += f / RATE
            val v = sin(2 * PI * phase).toFloat() + 0.3f * sin(4 * PI * phase).toFloat() + 0.1f * (Random.nextFloat() * 2 - 1)
            val env = when {
                t < 0.12f -> t / 0.12f
                t > 0.8f -> (1 - t) / 0.2f
                else -> 1f
            }
            out[idx] += (bp.run(v) * 2f + v * 0.4f) * env * gain
        }
    }

    private fun wolves(): FloatArray {
        val out = wind(ARRIVAL_SEC)
        val starts = listOf(2f, 9f, 11.5f, 18f, 24f)
        for ((n, s) in starts.withIndex()) howl(out, (s * RATE).toInt(), 300f + Random.nextFloat() * 80f, if (n % 2 == 0) 0.9f else 0.5f)
        return reverb(out, 0.19f, 0.5f).copyOf(out.size)
    }

    private fun owl(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 2f)
        var t = 1.5f
        while (t < ARRIVAL_SEC - 3) {
            // "hoo … hoo-hoo … hoooo"
            val notes = listOf(0f to 0.35f, 0.7f to 0.2f, 0.95f to 0.2f, 1.3f to 0.7f)
            for ((off, len) in notes) {
                val start = ((t + off) * RATE).toInt()
                val n = (len * RATE).toInt()
                for (i in 0 until n) {
                    val idx = start + i
                    if (idx >= out.size) break
                    val e = sin(PI * i / n).toFloat()
                    val f = 390f - 30f * i / n
                    out[idx] += sin(2 * PI * f * i / RATE).toFloat() * e * 0.9f
                }
            }
            t += 5.5f + Random.nextFloat() * 2f
        }
        return reverb(out, 0.15f, 0.4f).copyOf(out.size)
    }

    private fun bell(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 1.5f)
        val partials = floatArrayOf(1f, 2f, 2.4f, 3f, 4.2f, 5.4f)
        var t = 1f
        while (t < ARRIVAL_SEC - 1) {
            val start = (t * RATE).toInt()
            val n = (3.5f * RATE).toInt()
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                var v = 0f
                for ((k, p) in partials.withIndex()) v += sin(2 * PI * 196f * p * i / RATE).toFloat() * exp(-i / ((2.2f - k * 0.3f) * RATE)) / (k + 1)
                out[idx] += v
            }
            t += 3.2f
        }
        return reverb(out, 0.2f, 0.45f).copyOf(out.size)
    }

    private fun thunder(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        // rain
        val hp = BandPass(5000f, 0.7f)
        for (i in out.indices) out[i] = hp.run(Random.nextFloat() * 2 - 1) * 0.5f
        // rumbles
        for (s in listOf(3f, 12f, 20f, 26.5f)) {
            val start = (s * RATE).toInt()
            val n = (4f * RATE).toInt()
            val lp = LowPass(0.006f)
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val e = if (i < RATE / 10) i / (RATE / 10f) else exp(-(i - RATE / 10) / (1.3f * RATE))
                out[idx] += lp.run(Random.nextFloat() * 2 - 1) * 30f * e
            }
        }
        return out
    }

    private fun clock(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.6f)
        var t = 0.5f
        var interval = 1.0f
        var tick = true
        while (t < ARRIVAL_SEC) {
            val start = (t * RATE).toInt()
            val bp = BandPass(if (tick) 2600f else 1900f, 10f)
            val n = (0.06f * RATE).toInt()
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val x = if (i < 30) (Random.nextFloat() * 2 - 1) * 8f else 0f
                out[idx] += bp.run(x)
            }
            tick = !tick
            t += interval
            interval = (interval * 0.965f).coerceAtLeast(0.22f) // gets faster
        }
        return out
    }

    private fun crickets(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.5f)
        repeat(4) { c ->
            val f = 4300f + c * 350f + Random.nextFloat() * 100f
            val period = 0.55f + Random.nextFloat() * 0.35f
            var t = Random.nextFloat()
            val gain = 0.5f + 0.5f / (c + 1)
            while (t < ARRIVAL_SEC) {
                repeat(3) { p ->
                    val start = ((t + p * 0.03f) * RATE).toInt()
                    val n = (0.018f * RATE).toInt()
                    for (i in 0 until n) {
                        val idx = start + i
                        if (idx >= out.size) break
                        out[idx] += sin(2 * PI * f * i / RATE).toFloat() * sin(PI * i / n).toFloat() * gain
                    }
                }
                t += period
            }
        }
        return out
    }

    private fun crows(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 2f)
        var t = 1.5f
        while (t < ARRIVAL_SEC - 1) {
            repeat(2 + Random.nextInt(2)) { k ->
                val start = ((t + k * 0.45f) * RATE).toInt()
                syllable(out, start, (0.32f * RATE).toInt(), 640f, 520f, 1300f, 2400f, breath = 0.9f)
            }
            t += 3.5f + Random.nextFloat() * 3f
        }
        return reverb(out, 0.16f, 0.35f).copyOf(out.size)
    }

    private fun flies(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        var p1 = 0.0
        var p2 = 0.0
        val lp = LowPass(0.2f)
        for (i in out.indices) {
            val s = i.toDouble() / RATE
            val f1 = 190 + 25 * sin(2 * PI * 0.31 * s) + 8 * sin(2 * PI * 7 * s)
            val f2 = 223 + 30 * sin(2 * PI * 0.23 * s + 1)
            p1 += f1 / RATE; p2 += f2 / RATE
            val pan = (0.5 + 0.5 * sin(2 * PI * 0.17 * s)).toFloat()
            out[i] = lp.run(saw(p1) * pan + saw(p2) * (1 - pan) * 0.7f)
            // low drone underneath
            out[i] += sin(2 * PI * 55 * s).toFloat() * 0.25f
        }
        return out
    }

    // ---------- more arrival signals ----------

    private fun frogs(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.8f)
        repeat(3) { fr ->
            val bp = BandPass(450f + fr * 180f, 5f)
            var t = Random.nextFloat() * 2f
            while (t < ARRIVAL_SEC - 0.5f) {
                val start = (t * RATE).toInt()
                val n = (0.28f * RATE).toInt()
                val rate = 28 + fr * 6
                for (i in 0 until n) {
                    val idx = start + i
                    if (idx >= out.size) break
                    val pulse = if ((i * rate / RATE) % 2 == 0) 1f else 0f
                    out[idx] += bp.run(pulse * (Random.nextFloat() * 0.4f + 0.8f)) * 2.5f * sin(PI * i / n).toFloat()
                }
                t += 1.2f + Random.nextFloat() * 1.6f
            }
        }
        return out
    }

    private fun footsteps(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.7f)
        var t = 1f
        var interval = 1.25f
        var left = true
        while (t < ARRIVAL_SEC - 0.3f) {
            val start = (t * RATE).toInt()
            // heavy thud
            val lp = LowPass(0.02f)
            val n = (0.16f * RATE).toInt()
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                out[idx] += lp.run(Random.nextFloat() * 2 - 1) * 25f * exp(-i / (0.04f * RATE))
            }
            // floorboard creak after the step
            val bp = BandPass(if (left) 900f else 1150f, 6f)
            val cStart = start + (0.08f * RATE).toInt()
            val cn = (0.35f * RATE).toInt()
            var next = 0
            for (i in 0 until cn) {
                val idx = cStart + i
                if (idx >= out.size) break
                var x = 0f
                if (i >= next) { x = 1f; next = i + (RATE / (120f + 80f * sin(PI * i / cn).toFloat())).toInt() }
                out[idx] += bp.run(x) * 1.6f * sin(PI * i / cn).toFloat()
            }
            left = !left
            t += interval
            interval = (interval * 0.985f).coerceAtLeast(0.85f)
        }
        return reverb(out, 0.09f, 0.3f).copyOf(out.size)
    }

    private fun musicBox(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        // a slow minor lullaby, slightly out of tune, slowing down like a dying wind-up box
        val melody = floatArrayOf(69f, 72f, 76f, 74f, 72f, 71f, 69f, 64f, 69f, 72f, 76f, 77f, 76f, 74f, 72f, 71f)
        var t = 0.5f
        var step = 0.42f
        var k = 0
        while (t < ARRIVAL_SEC - 1.2f) {
            val midi = melody[k % melody.size] + (Random.nextFloat() - 0.5f) * 0.35f
            val f = 440f * Math.pow(2.0, ((midi - 69f) / 12f).toDouble()).toFloat()
            val start = (t * RATE).toInt()
            val n = (1.2f * RATE).toInt()
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val e = exp(-i / (0.35f * RATE))
                out[idx] += (sin(2 * PI * f * i / RATE) + 0.4 * sin(2 * PI * f * 2.76 * i / RATE) + 0.15 * sin(2 * PI * f * 5.4 * i / RATE)).toFloat() * e
            }
            k++
            t += step
            step = (step * 1.012f).coerceAtMost(0.9f)
        }
        return reverb(out, 0.15f, 0.45f).copyOf(out.size)
    }

    private fun whispers(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.6f)
        val vowels = listOf(300f to 2300f, 700f to 1200f, 400f to 800f, 500f to 1700f, 350f to 2000f)
        repeat(5) { v ->
            var t = Random.nextFloat() * 3f
            while (t < ARRIVAL_SEC - 1f) {
                val words = 3 + Random.nextInt(4)
                repeat(words) {
                    val (f1, f2) = vowels[Random.nextInt(vowels.size)]
                    val start = (t * RATE).toInt()
                    val n = ((0.12f + Random.nextFloat() * 0.12f) * RATE).toInt()
                    val b1 = BandPass(f1, 5f)
                    val b2 = BandPass(f2, 7f)
                    val hiss = BandPass(5000f, 2f)
                    for (i in 0 until n) {
                        val idx = start + i
                        if (idx >= out.size) break
                        val x = Random.nextFloat() * 2 - 1
                        val e = sin(PI * i / n).toFloat()
                        out[idx] += (b1.run(x) * 1.5f + b2.run(x) + hiss.run(x) * 0.6f) * e * (0.5f + 0.15f * v)
                    }
                    t += n.toFloat() / RATE + 0.03f
                }
                t += 1.5f + Random.nextFloat() * 3f
            }
        }
        return reverb(out, 0.13f, 0.45f).copyOf(out.size)
    }

    private fun breathing(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val rumble = LowPass(0.004f)
        var t = 0.5f
        while (t < ARRIVAL_SEC - 1f) {
            for ((len, f, up) in listOf(Triple(1.6f, 900f, true), Triple(2.2f, 520f, false))) {
                val start = (t * RATE).toInt()
                val n = (len * RATE).toInt()
                val bp = BandPass(f, 1.5f)
                for (i in 0 until n) {
                    val idx = start + i
                    if (idx >= out.size) break
                    val x = i.toFloat() / n
                    val e = if (up) sin(PI * x * 0.5).toFloat() * (1 - x * x * x) else sin(PI * x).toFloat()
                    out[idx] += bp.run(Random.nextFloat() * 2 - 1) * e * 1.6f
                }
                t += len
            }
            t += 0.5f
        }
        for (i in out.indices) out[i] += rumble.run(Random.nextFloat() * 2 - 1) * 2f
        return reverb(out, 0.07f, 0.25f).copyOf(out.size)
    }

    private fun rockingChair(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 1.2f)
        var t = 0.8f
        var back = true
        while (t < ARRIVAL_SEC - 0.6f) {
            val bp = BandPass(if (back) 750f else 980f, 7f)
            val start = (t * RATE).toInt()
            val n = (0.55f * RATE).toInt()
            var next = 0
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                var x = 0f
                if (i >= next) {
                    x = 1f
                    next = i + (RATE / (90f + 110f * sin(PI * i / n).toFloat() + Random.nextFloat() * 20f)).toInt()
                }
                out[idx] += bp.run(x) * 2.2f
            }
            back = !back
            t += 0.85f
        }
        return reverb(out, 0.1f, 0.3f).copyOf(out.size)
    }

    private fun chimes(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 1.6f)
        val notes = floatArrayOf(880f, 1046.5f, 1174.7f, 1318.5f, 1568f, 1760f) // minor pentatonic, high
        var t = 0.3f
        while (t < ARRIVAL_SEC - 1f) {
            val f = notes[Random.nextInt(notes.size)] * (1 + (Random.nextFloat() - 0.5f) * 0.01f)
            val start = (t * RATE).toInt()
            val n = (2.2f * RATE).toInt()
            val amp = 0.3f + Random.nextFloat() * 0.5f
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val e = exp(-i / (0.7f * RATE))
                out[idx] += (sin(2 * PI * f * i / RATE) + 0.3 * sin(2 * PI * f * 2.0 * i / RATE) + 0.15 * sin(2 * PI * f * 3.01 * i / RATE)).toFloat() * e * amp
            }
            t += 0.25f + Random.nextFloat() * 1.2f
        }
        return reverb(out, 0.17f, 0.4f).copyOf(out.size)
    }

    private fun strings(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        // a cluster of bowed tones that slowly slide upward, tremolo growing, ending in a screech
        val base = floatArrayOf(330f, 349f, 370f, 392f)
        val phases = DoubleArray(base.size)
        val lp = LowPass(0.25f)
        for (i in out.indices) {
            val x = i.toFloat() / out.size
            var v = 0f
            for ((k, f0) in base.withIndex()) {
                val f = f0 * (1f + 1.6f * x * x) + 6f * sin(2 * PI * (5.5 + k) * i / RATE).toFloat()
                phases[k] += f / RATE
                v += saw(phases[k])
            }
            val tremolo = 1f - (0.2f + 0.6f * x) * (0.5f + 0.5f * sin(2 * PI * (6 + 8 * x) * i / RATE).toFloat())
            out[i] = lp.run(v) * tremolo
        }
        return reverb(out, 0.11f, 0.35f).copyOf(out.size)
    }

    private fun drip(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val room = LowPass(0.01f)
        for (i in out.indices) out[i] = room.run(Random.nextFloat() * 2 - 1) * 0.6f
        var t = 0.6f
        while (t < ARRIVAL_SEC - 0.5f) {
            val start = (t * RATE).toInt()
            val n = (0.12f * RATE).toInt()
            val f0 = 700f + Random.nextFloat() * 400f
            var phase = 0.0
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val f = f0 * (1f + 1.2f * i / n)
                phase += f / RATE
                out[idx] += sin(2 * PI * phase).toFloat() * exp(-i / (0.025f * RATE))
            }
            t += 0.7f + Random.nextFloat() * 1.1f
        }
        return reverb(out, 0.23f, 0.55f).copyOf(out.size)
    }

    private fun radio(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val bp = BandPass(2200f, 0.8f)
        for (i in out.indices) {
            val crackle = if (Random.nextFloat() < 0.002f) 4f else 1f
            val fadeAm = 0.5f + 0.5f * sin(2 * PI * 0.07 * i / RATE).toFloat()
            out[i] = bp.run(Random.nextFloat() * 2 - 1) * crackle * (0.6f + 0.4f * fadeAm)
        }
        // tuning whistles
        for (s in listOf(4f, 13f, 22f)) {
            val start = (s * RATE).toInt()
            val n = (1.4f * RATE).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val f = 1800f - 1500f * i / n
                phase += f / RATE
                out[idx] += sin(2 * PI * phase).toFloat() * 0.35f * sin(PI * i / n).toFloat()
            }
        }
        // garbled voice fragments
        var t = 2f
        while (t < ARRIVAL_SEC - 2f) {
            repeat(4) { k ->
                syllable(out, ((t + k * 0.2f) * RATE).toInt(), (0.16f * RATE).toInt(), 140f, 120f, 600f + Random.nextFloat() * 300f, 1500f, breath = 0.3f)
            }
            t += 3f + Random.nextFloat() * 3f
        }
        val tinny = BandPass(1500f, 0.9f)
        for (i in out.indices) out[i] = tinny.run(out[i]) * 1.8f + out[i] * 0.3f
        return out
    }

    private fun heartbeatDrone(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val lp = LowPass(0.03f)
        var p1 = 0.0
        var p2 = 0.0
        for (i in out.indices) {
            p1 += 41.0 / RATE; p2 += 43.5 / RATE
            out[i] = lp.run(saw(p1) + saw(p2)) * 1.2f
        }
        var t = 0.8f
        var bpm = 52f
        while (t < ARRIVAL_SEC - 0.5f) {
            for ((off, f, amp) in listOf(Triple(0f, 58f, 1f), Triple(0.18f, 47f, 0.7f))) {
                val start = ((t + off) * RATE).toInt()
                val n = (0.18f * RATE).toInt()
                for (i in 0 until n) {
                    val idx = start + i
                    if (idx >= out.size) break
                    out[idx] += tanh(2.5f * sin(2 * PI * f * i / RATE).toFloat()) * exp(-i / (0.035f * RATE)) * amp * 2.2f
                }
            }
            t += 60f / bpm
            bpm = (bpm * 1.035f).coerceAtMost(130f)
        }
        return out
    }

    // ---------- night additions (4 Dec 2026) ----------

    /** Stick-slip creak: clicks at a changing rate through a wooden resonance. */
    private fun creak(out: FloatArray, start: Int, seconds: Float, fromHz: Float, toHz: Float, res: Float, gain: Float) {
        val bp = BandPass(res, 6f)
        val n = (seconds * RATE).toInt()
        var next = 0
        for (i in 0 until n) {
            val idx = start + i
            if (idx >= out.size) break
            val x = i.toFloat() / n
            var c = 0f
            if (i >= next) {
                c = 1f
                val f = fromHz + (toHz - fromHz) * x + Random.nextFloat() * 15f
                next = i + (RATE / f).toInt()
            }
            out[idx] += bp.run(c) * gain * sin(PI * x).toFloat().coerceAtLeast(0.2f)
        }
    }

    private fun doorOpen(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 1.2f)
        for (s in listOf(3f, 16f)) {
            // latch click
            val st = (s * RATE).toInt()
            for (i in 0 until 400) if (st + i < out.size) out[st + i] += (Random.nextFloat() * 2 - 1) * exp(-i / 60f) * 3f
            creak(out, st + (0.3f * RATE).toInt(), 3.2f, 45f, 190f, 850f, 3f)
        }
        return reverb(out, 0.12f, 0.4f).copyOf(out.size)
    }

    private fun windowOpen(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 1.5f)
        for (s in listOf(4f, 14f, 23f)) {
            val st = (s * RATE).toInt()
            // wooden frame sliding up
            val bp = BandPass(500f, 3f)
            val n = (1.3f * RATE).toInt()
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                val x = i.toFloat() / n
                if (i % 64 == 0) bp.set(450f + 500f * x, 3f)
                out[idx] += bp.run(Random.nextFloat() * 2 - 1) * 2.5f * sin(PI * x).toFloat()
            }
            creak(out, st, 0.8f, 120f, 70f, 1200f, 1.5f)
            // gust of wind coming in
            val lp = LowPass(0.03f)
            val g = (3f * RATE).toInt()
            for (i in 0 until g) {
                val idx = st + n + i
                if (idx >= out.size) break
                out[idx] += lp.run(Random.nextFloat() * 2 - 1) * 6f * sin(PI * i / g).toFloat()
            }
        }
        return out
    }

    private fun tubDrip(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val hiss = BandPass(6000f, 1f)
        for (i in out.indices) out[i] = hiss.run(Random.nextFloat() * 2 - 1) * 0.05f
        var t = 0.7f
        while (t < ARRIVAL_SEC - 0.5f) {
            val st = (t * RATE).toInt()
            val n = (0.09f * RATE).toInt()
            var phase = 0.0
            val f0 = 900f + Random.nextFloat() * 300f
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                val x = i.toFloat() / n
                val f = f0 * (0.8f + 1.4f * x * x) // "plop": bubble resonance rising
                phase += f / RATE
                out[idx] += sin(2 * PI * phase).toFloat() * exp(-i / (0.03f * RATE)) +
                    (if (i < 200) (Random.nextFloat() * 2 - 1) * 0.4f * exp(-i / 50f) else 0f)
            }
            t += 1.1f + Random.nextFloat() * 0.5f
        }
        return reverb(out, 0.045f, 0.55f).copyOf(out.size) // small hard bathroom
    }

    private fun snake(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val scrape = LowPass(0.05f)
        val hissBp = BandPass(6500f, 1.5f)
        for (i in out.indices) {
            val sec = i.toFloat() / RATE
            val slither = 0.5f + 0.5f * sin(2 * PI * 0.9 * sec).toFloat()
            out[i] = scrape.run(Random.nextFloat() * 2 - 1) * 1.5f * slither
        }
        // hisses
        for (s in listOf(2f, 9f, 17f, 24f)) {
            val st = (s * RATE).toInt()
            val n = (1.8f * RATE).toInt()
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                val e = sin(PI * i / n).toFloat()
                out[idx] += hissBp.run(Random.nextFloat() * 2 - 1) * 3f * e
            }
        }
        // rattles
        for (s in listOf(6f, 13f, 20.5f, 27f)) {
            val st = (s * RATE).toInt()
            val n = (1.6f * RATE).toInt()
            val bp = BandPass(4200f, 3f)
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                val click = if (i % (RATE / 55) < 90) (Random.nextFloat() * 2 - 1) * 4f else 0f
                out[idx] += bp.run(click) * sin(PI * i / n).toFloat()
            }
        }
        return out
    }

    private fun bulb(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        var on = true
        var nextToggle = (2f * RATE).toInt()
        for (i in out.indices) {
            if (i >= nextToggle) {
                on = !on
                nextToggle = i + if (on) ((0.4f + Random.nextFloat() * 2.5f) * RATE).toInt() else ((0.05f + Random.nextFloat() * 0.2f) * RATE).toInt()
            }
            val sec = i.toDouble() / RATE
            val hum = (sin(2 * PI * 100 * sec) + 0.5 * sin(2 * PI * 200 * sec) + 0.3 * sin(2 * PI * 300 * sec)).toFloat()
            val buzz = (Random.nextFloat() * 2 - 1) * 0.3f
            out[i] = if (on) (hum * 0.5f + buzz * 0.4f) else 0f
            if (Random.nextFloat() < 0.0008f) out[i] += (Random.nextFloat() * 2 - 1) * 6f // crackle
        }
        // the glass cracks ("tink") a few times
        for (s in listOf(11f, 21f, 28.5f)) {
            val st = (s * RATE).toInt()
            for (i in 0 until (0.4f * RATE).toInt()) {
                val idx = st + i
                if (idx >= out.size) break
                out[idx] += (sin(2 * PI * 3800 * i / RATE) + sin(2 * PI * 5300 * i / RATE)).toFloat() * exp(-i / (0.05f * RATE)) * 1.5f
            }
        }
        return reverb(out, 0.08f, 0.3f).copyOf(out.size)
    }

    private fun kiteBird(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 2f)
        var t = 1.5f
        while (t < ARRIVAL_SEC - 2f) {
            // long whistle then quick descending trill: "pee-ee-hi-hi-hi"
            var st = (t * RATE).toInt()
            var phase = 0.0
            val n = (0.6f * RATE).toInt()
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                val x = i.toFloat() / n
                val f = 2600f + 600f * sin(PI * x).toFloat()
                phase += f / RATE
                out[idx] += sin(2 * PI * phase).toFloat() * sin(PI * x).toFloat() * 0.8f
            }
            st += n
            repeat(4) { k ->
                val m = (0.09f * RATE).toInt()
                var ph = 0.0
                for (i in 0 until m) {
                    val idx = st + i
                    if (idx >= out.size) break
                    val f = 3200f - k * 180f - 600f * i / m
                    ph += f / RATE
                    out[idx] += sin(2 * PI * ph).toFloat() * sin(PI * i / m).toFloat() * 0.7f
                }
                st += (0.12f * RATE).toInt()
            }
            t += 4f + Random.nextFloat() * 3f
        }
        return reverb(out, 0.2f, 0.35f).copyOf(out.size)
    }

    private fun bats(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.8f)
        var t = 1f
        while (t < ARRIVAL_SEC - 2f) {
            val pass = 1.6f
            val st = (t * RATE).toInt()
            val n = (pass * RATE).toInt()
            // wing flutter passing by
            val lp = LowPass(0.08f)
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                val x = i.toFloat() / n
                val flap = 0.5f + 0.5f * sin(2 * PI * 17 * i / RATE).toFloat()
                out[idx] += lp.run(Random.nextFloat() * 2 - 1) * 4f * flap * sin(PI * x).toFloat()
            }
            // squeaks
            repeat(6) {
                val sq = st + Random.nextInt(n)
                val m = (0.03f * RATE).toInt()
                var ph = 0.0
                for (i in 0 until m) {
                    val idx = sq + i
                    if (idx >= out.size) break
                    val f = 7500f - 2500f * i / m
                    ph += f / RATE
                    out[idx] += sin(2 * PI * ph).toFloat() * sin(PI * i / m).toFloat() * 0.6f
                }
            }
            t += 3f + Random.nextFloat() * 3f
        }
        return out
    }

    private fun drums(): FloatArray {
        val out = wind(ARRIVAL_SEC, amp = 0.8f)
        var t = 1f
        var gap = 1.0f
        while (t < ARRIVAL_SEC - 1f) {
            repeat(3) { k -> // dham … dham … dham
                val st = ((t + k * gap) * RATE).toInt()
                val n = (0.9f * RATE).toInt()
                var ph = 0.0
                for (i in 0 until n) {
                    val idx = st + i
                    if (idx >= out.size) break
                    val f = 55f + 40f * exp(-i / (0.05f * RATE))
                    ph += f / RATE
                    val body = sin(2 * PI * ph).toFloat() * exp(-i / (0.25f * RATE))
                    val skin = if (i < 600) (Random.nextFloat() * 2 - 1) * exp(-i / 120f) * 0.6f else 0f
                    out[idx] += (body + skin) * (if (k == 2) 1.2f else 1f)
                }
            }
            t += gap * 3 + 1.4f
            gap = (gap * 0.9f).coerceAtLeast(0.55f)
        }
        return reverb(out, 0.25f, 0.45f).copyOf(out.size)
    }

    private fun river(): FloatArray {
        val out = buf(ARRIVAL_SEC)
        val lp = LowPass(0.06f)
        val bp = BandPass(900f, 0.6f)
        for (i in out.indices) {
            val x = Random.nextFloat() * 2 - 1
            out[i] = lp.run(x) * 2.5f + bp.run(x) * 0.5f
        }
        // little bubbles and gurgles
        repeat(260) {
            val st = Random.nextInt(out.size)
            val n = (0.04f * RATE).toInt()
            var ph = 0.0
            val f0 = 400f + Random.nextFloat() * 900f
            for (i in 0 until n) {
                val idx = st + i
                if (idx >= out.size) break
                ph += f0 * (1f + 0.8f * i / n) / RATE
                out[idx] += sin(2 * PI * ph).toFloat() * exp(-i / (0.012f * RATE)) * 0.5f
            }
        }
        return out
    }

    /** A breathy, wordless whisper for a flight (Scrolly never reads his message aloud). */
    private fun ghostWhisper(): FloatArray {
        val out = buf(1.9f)
        val vowels = listOf(300f to 2300f, 700f to 1200f, 400f to 800f, 500f to 1700f)
        var t = 0.05f
        while (t < 1.7f) {
            val (f1, f2) = vowels[Random.nextInt(vowels.size)]
            val start = (t * RATE).toInt()
            val n = ((0.1f + Random.nextFloat() * 0.12f) * RATE).toInt()
            val b1 = BandPass(f1, 5f)
            val b2 = BandPass(f2, 7f)
            val hiss = BandPass(5500f, 2f)
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= out.size) break
                val x = Random.nextFloat() * 2 - 1
                out[idx] += (b1.run(x) * 1.5f + b2.run(x) + hiss.run(x) * 0.7f) * sin(PI * i / n).toFloat()
            }
            t += n.toFloat() / RATE + 0.04f
        }
        return reverb(out, 0.12f, 0.45f)
    }
}
