package com.initindia.ghostscroll

import java.util.Calendar
import kotlin.random.Random

data class Msg(val id: String, val section: String, val text: String, val tags: Set<String>)

/** Picks Scrolly's next message following SPEC.md §9 "Message selection". */
object Messages {
    private val MAIN_SECTIONS = setOf("gentle", "real", "stop", "eye", "ear", "neck")
    private val recent = ArrayDeque<String>()

    fun stageTag(sessionMin: Double, limitMin: Int): String = when {
        sessionMin < 1.5 * limitMin -> "S2"
        sessionMin < 2.0 * limitMin -> "S3"
        else -> "S4"
    }

    fun pick(sessionMin: Double, limitMin: Int, kids: Boolean, isGame: Boolean): String {
        val stage = stageTag(sessionMin, limitMin)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val all = MessageData.ALL

        fun kidsOk(m: Msg) = !kids || "K" in m.tags

        var pool: List<Msg> = emptyList()
        if (isGame && Random.nextInt(2) == 0) {
            pool = all.filter { it.section == "game" && kidsOk(it) }
        }
        if (pool.isEmpty() && (hour >= 22 || hour < 5) && Random.nextInt(2) == 0) {
            pool = all.filter { it.section == "night" && kidsOk(it) }
        }
        if (pool.isEmpty() && hour in 5..9 && Random.nextInt(3) == 0) {
            pool = all.filter { it.section == "morning" && kidsOk(it) }
        }
        if (pool.isEmpty()) {
            pool = all.filter { it.section in MAIN_SECTIONS && stage in it.tags && kidsOk(it) }
        }
        if (pool.isEmpty()) {
            pool = all.filter { it.section in MAIN_SECTIONS && kidsOk(it) }
        }
        val fresh = pool.filter { it.id !in recent }.ifEmpty { pool }
        val chosen = fresh[Random.nextInt(fresh.size)]
        recent.addLast(chosen.id)
        while (recent.size > 20) recent.removeFirst()
        return fill(chosen.text, sessionMin)
    }

    private fun isNight(hour: Int) = hour >= 22 || hour < 6

    /**
     * Line for Scrolly's fire trail (docs/messages.md §13–§15):
     * Kids style → kids set; Adult → scary set in Scary mode, otherwise the normal adult set.
     * Lines tagged N are only used at night.
     */
    fun pickFlight(sessionMin: Double, limitMin: Int, kids: Boolean, scary: Boolean): String {
        val stage = stageTag(sessionMin, limitMin)
        val section = when {
            kids -> "fk"
            scary -> "fs"
            else -> "fa"
        }
        val night = isNight(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
        val set = MessageData.ALL.filter { it.section == section && (night || "N" !in it.tags) }
        var pool = set.filter { stage in it.tags }
        if (night) {
            val nightOnly = pool.filter { "N" in it.tags }
            if (nightOnly.isNotEmpty() && Random.nextInt(3) == 0) pool = nightOnly
        }
        if (pool.isEmpty()) pool = set
        if (pool.isEmpty()) return "You're ghost scrolling 👻"
        val fresh = pool.filter { it.id !in recent }.ifEmpty { pool }
        val chosen = fresh[Random.nextInt(fresh.size)]
        recent.addLast(chosen.id)
        while (recent.size > 8) recent.removeFirst()
        return fill(chosen.text, sessionMin)
    }

    fun tryLine(): String {
        val pool = MessageData.ALL.filter { it.section == "try" }
        return if (pool.isEmpty()) "" else pool[Random.nextInt(pool.size)].text
    }

    fun fill(text: String, sessionMin: Double): String {
        val minutes = sessionMin.toInt()
        return text
            .replace("{minutes}", minutes.toString())
            .replace("{videos}", (minutes * 4).toString())
            .replace("{neck_kg}", "27")
    }
}
