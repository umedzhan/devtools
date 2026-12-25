package io.github.umedzhan.devtools.core.net

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Standart 5 maydonli cron. Kun va hafta kuni ikkalasi berilsa, birortasi mos kelsa yetadi (Vixie cron kabi). */
class Cron private constructor(val fields: List<Field>) {
    enum class Unit(val range: IntRange) { MINUTE(0..59), HOUR(0..23), DAY(1..31), MONTH(1..12), WEEKDAY(0..6) }
    data class Field(val unit: Unit, val source: String, val values: List<Int>) {
        val every: Boolean get() = values.size == unit.range.count()
        internal val star get() = source.startsWith("*") || source == "?"
    }

    fun next(from: ZonedDateTime, count: Int): List<ZonedDateTime> {
        val (minute, hour, day, month, week) = fields
        val out = mutableListOf<ZonedDateTime>()
        var t = from.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
        val limit = from.plusYears(9)
        while (out.size < count && t < limit) {
            val dom = t.dayOfMonth in day.values
            val dow = t.dayOfWeek.value % 7 in week.values
            t = when {
                t.monthValue !in month.values -> t.withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS).plusMonths(1)
                !(if (day.star || week.star) dom && dow else dom || dow) -> t.truncatedTo(ChronoUnit.DAYS).plusDays(1)
                t.hour !in hour.values -> t.truncatedTo(ChronoUnit.HOURS).plusHours(1)
                t.minute !in minute.values -> t.plusMinutes(1)
                else -> { out += t; t.plusMinutes(1) }
            }
        }
        if (out.isEmpty()) fail(Err.CRON_NEVER)
        return out
    }

    companion object {
        private val macros = mapOf("@yearly" to "0 0 1 1 *", "@annually" to "0 0 1 1 *", "@monthly" to "0 0 1 * *", "@weekly" to "0 0 * * 0", "@daily" to "0 0 * * *", "@midnight" to "0 0 * * *", "@hourly" to "0 * * * *")
        private val months = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        private val days = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")

        fun parse(s: String): Cron {
            val p = (macros[s.trim().lowercase()] ?: s.trim()).split(Regex("\\s+"))
            if (p.size != 5) fail(Err.BAD_CRON, s.trim().take(40))
            return Cron(Unit.entries.mapIndexed { i, u -> Field(u, p[i], values(p[i], u)) })
        }

        private fun values(src: String, u: Unit): List<Int> = src.split(',').flatMap { part ->
            fun bad(): Nothing = fail(Err.BAD_CRON, src)
            val max = if (u == Unit.WEEKDAY) 7 else u.range.last
            fun one(x: String): Int {
                val named = when (u) { Unit.MONTH -> months.indexOf(x.uppercase()).let { if (it >= 0) it + 1 else -1 }; Unit.WEEKDAY -> days.indexOf(x.uppercase()); else -> -1 }
                return (if (named >= 0) named else x.toIntOrNull() ?: bad()).also { if (it !in u.range.first..max) bad() }
            }
            val bits = part.split('/')
            if (bits.size > 2) bad()
            val step = if (bits.size == 2) bits[1].toIntOrNull()?.takeIf { it > 0 } ?: bad() else 1
            val r = bits[0]
            val range = when {
                r == "*" || (r == "?" && (u == Unit.DAY || u == Unit.WEEKDAY)) -> u.range
                '-' in r -> r.split('-').let { if (it.size != 2) bad(); one(it[0])..one(it[1]) }
                bits.size == 2 -> one(r)..u.range.last
                else -> one(r).let { it..it }
            }
            if (range.isEmpty()) bad()
            (range step step).map { if (u == Unit.WEEKDAY) it % 7 else it }
        }.distinct().sorted()
    }
}
