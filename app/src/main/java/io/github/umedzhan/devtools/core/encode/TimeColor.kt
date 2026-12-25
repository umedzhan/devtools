package io.github.umedzhan.devtools.core.encode

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object UnixTime {
    /** Son: soniya, 12+ xonali bo'lsa millisekund. Aks holda ISO sana; zonasiz sana [zone] bo'yicha o'qiladi. */
    fun parse(s: String, zone: ZoneId): Instant {
        val t = s.trim()
        try {
            if (Regex("-?\\d{1,18}").matches(t)) {
                val n = t.toLong()
                return if (t.trimStart('-').length >= 12) Instant.ofEpochMilli(n) else Instant.ofEpochSecond(n)
            }
            val iso = t.replaceFirst(Regex("(?<=\\d) (?=\\d)"), "T")
            runCatching { return OffsetDateTime.parse(iso).toInstant() }
            runCatching { return LocalDateTime.parse(iso).atZone(zone).toInstant() }
            runCatching { return LocalDate.parse(iso).atStartOfDay(zone).toInstant() }
        } catch (_: DateTimeException) {
        }
        fail(Err.BAD_DATE)
    }
}

data class Rgb(val r: Int, val g: Int, val b: Int, val a: Double = 1.0) {
    val argb: Int get() = ((a * 255).roundToInt() shl 24) or (r shl 16) or (g shl 8) or b

    fun hex(): String = "#%02X%02X%02X".format(r, g, b) + if (a < 1) "%02X".format((a * 255).roundToInt()) else ""
    fun rgb(): String = if (a < 1) "rgba($r, $g, $b, ${alpha()})" else "rgb($r, $g, $b)"

    fun hsl(): String {
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf)); val d = mx - mn
        val l = (mx + mn) / 2
        val s = if (d == 0.0) 0.0 else d / (1 - abs(2 * l - 1))
        val h = when { d == 0.0 -> 0.0; mx == rf -> 60 * (((gf - bf) / d).mod(6.0)); mx == gf -> 60 * ((bf - rf) / d + 2); else -> 60 * ((rf - gf) / d + 4) }
        val body = "${h.roundToInt() % 360}, ${(s * 100).roundToInt()}%, ${(l * 100).roundToInt()}%"
        return if (a < 1) "hsla($body, ${alpha()})" else "hsl($body)"
    }

    /** WCAG kontrasti; shaffoflik hisobga olinmaydi. */
    fun contrast(o: Rgb): Double {
        val x = luminance(); val y = o.luminance()
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    private fun alpha() = ((a * 100).roundToInt() / 100.0).toString()
    private fun luminance(): Double {
        fun f(c: Int): Double { val v = c / 255.0; return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)
    }
}

object ColorTool {
    fun parse(input: String): Rgb {
        val s = input.trim().lowercase()
        val h = s.removePrefix("#")
        if (Regex("[0-9a-f]+").matches(h) && h.length in listOf(3, 4, 6, 8)) {
            val f = if (h.length <= 4) h.map { "$it$it" }.joinToString("") else h
            fun v(i: Int) = f.substring(i * 2, i * 2 + 2).toInt(16)
            return Rgb(v(0), v(1), v(2), if (f.length == 8) v(3) / 255.0 else 1.0)
        }
        val m = Regex("(rgb|hsl)a?\\((.*)\\)").matchEntire(s) ?: fail(Err.BAD_COLOR)
        val p = m.groupValues[2].split(Regex("[\\s,/]+")).filter { it.isNotEmpty() }
        if (p.size !in 3..4) fail(Err.BAD_COLOR)
        fun num(x: String) = x.removeSuffix("%").removeSuffix("deg").toDoubleOrNull()?.takeIf { it.isFinite() } ?: fail(Err.BAD_COLOR)
        val a = p.getOrNull(3)?.let { if (it.endsWith("%")) num(it) / 100 else num(it) }?.coerceIn(0.0, 1.0) ?: 1.0
        if (m.groupValues[1] == "rgb") {
            val c = p.take(3).map { (if (it.endsWith("%")) num(it) * 2.55 else num(it)).roundToInt().coerceIn(0, 255) }
            return Rgb(c[0], c[1], c[2], a)
        }
        val hue = num(p[0]).mod(360.0); val sat = (num(p[1]) / 100).coerceIn(0.0, 1.0); val l = (num(p[2]) / 100).coerceIn(0.0, 1.0)
        fun f(n: Int): Int { val k = (n + hue / 30) % 12; return ((l - sat * min(l, 1 - l) * max(-1.0, min(k - 3, min(9 - k, 1.0)))) * 255).roundToInt() }
        return Rgb(f(0), f(8), f(4), a)
    }
}
