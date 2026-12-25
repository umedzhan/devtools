package io.github.umedzhan.devtools

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.encode.*
import io.github.umedzhan.devtools.core.net.*
import io.github.umedzhan.devtools.core.text.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ToolsTest {
    @Test fun codecs() {
        assertEquals("Zm9vYmE=", Codec.base64("fooba".toByteArray()))
        assertEquals("fooba", Codec.utf8(Codec.unbase64(" Zm9v\nYmE ")))
        assertEquals("-_8", Codec.base64(byteArrayOf(-5, -1), true))
        assertArrayEquals(byteArrayOf(-5, -1), Codec.unbase64("-_8"))
        failsWith(Err.BAD_BASE64) { Codec.unbase64("a*b") }
        failsWith(Err.NOT_TEXT) { Codec.utf8(byteArrayOf(-1)) }
        assertEquals("00ff", Codec.hex(Codec.unhex("0x00 FF")))
        failsWith(Err.BAD_HEX) { Codec.unhex("abc") }
        assertEquals("a%20b%2B%D3%A3~", Codec.urlEncode("a b+ӣ~"))
        assertEquals("a b+", Codec.urlDecode("a+b%2B"))
        failsWith(Err.BAD_URL_ENCODING) { Codec.urlDecode("%zz") }
        assertEquals("&lt;a href=&#39;x&#39;&gt;&amp;", Codec.htmlEncode("<a href='x'>&"))
        assertEquals("<é😀&foo;", Codec.htmlDecode("&lt;&#233;&#x1F600;&foo;"))
    }

    @Test fun json() {
        assertEquals("""{"a":12345678901234567890,"b":[1.10,null]}""", JsonTool.minify("""{ "a": 12345678901234567890, "b": [1.10, null] }"""))
        assertEquals("{\n  \"a\": 1\n}", JsonTool.pretty("""{"a":1}"""))
        for (bad in listOf("", "{", "{\"a\":abc}", "[1,]", "[01]", "{a:1}", "[1] x")) failsWith(Err.BAD_JSON) { JsonTool.parse(bad) }
    }

    @Test fun yaml() {
        val j = """{"n":1,"d":1.5,"s":"yes","t":"2024-01-01","l":[true,null,{"x":"ӣ"}],"e":{}}"""
        assertEquals(j, JsonTool.minify(YamlTool.toJson(YamlTool.toYaml(j))))
        assertEquals("""{"d":"2024-01-01"}""", JsonTool.minify(YamlTool.toJson("d: 2024-01-01")))
        failsWith(Err.BAD_YAML) { YamlTool.toJson("a: [1") }
        failsWith(Err.BAD_YAML) { YamlTool.toJson("!!javax.script.ScriptEngineManager []") }
    }

    @Test fun csv() {
        assertEquals("a,b,c\n1,\"x,\"\"y\"\"\",\n,,z", CsvTool.toCsv("""[{"a":1,"b":"x,\"y\""},{"c":"z"}]"""))
        assertEquals("""[{"id":"007","t":"a\nb"}]""", JsonTool.minify(CsvTool.toJson("id,t\r\n007,\"a\nb\"\r\n")))
        failsWith(Err.CSV_NEEDS_ARRAY) { CsvTool.toCsv("{}") }
        failsWith(Err.BAD_CSV) { CsvTool.toJson("a\n\"x") }
    }

    @Test fun numbers() {
        assertEquals("255", NumberBase.parse("0xFF", 16).toString())
        assertEquals("-5", NumberBase.parse("-0b101", 2).toString())
        failsWith(Err.BAD_NUMBER) { NumberBase.parse("9", 8) }
        failsWith(Err.BAD_NUMBER) { NumberBase.parse("--1", 10) }
    }

    @Test fun time() {
        val z = ZoneId.of("Asia/Dushanbe")
        assertEquals("2023-11-14T22:13:20Z", UnixTime.parse("1700000000", z).toString())
        assertEquals(UnixTime.parse("1700000000", z), UnixTime.parse("1700000000000", z))
        assertEquals("2024-01-01T07:00:00Z", UnixTime.parse("2024-01-01 12:00", z).toString())
        assertEquals("2024-01-01T12:00:00Z", UnixTime.parse("2024-01-01T12:00:00Z", z).toString())
        failsWith(Err.BAD_DATE) { UnixTime.parse("2024-13-01", z) }
    }

    @Test fun colors() {
        val c = ColorTool.parse("#ff8000")
        assertEquals("rgb(255, 128, 0)", c.rgb()); assertEquals("hsl(30, 100%, 50%)", c.hsl())
        assertEquals("#336699", ColorTool.parse("hsl(210, 50%, 40%)").hex())
        assertEquals("#FF000080", ColorTool.parse("rgba(255 0 0 / 50%)").hex())
        assertEquals(21.0, ColorTool.parse("#fff").contrast(ColorTool.parse("#000")), 0.001)
        failsWith(Err.BAD_COLOR) { ColorTool.parse("#12345") }
    }

    @Test fun regex() {
        val m = RegexTool.find("(\\w)(\\d)?", "a1 b", 0)
        assertEquals(listOf("a1", "b"), m.map { it.value }); assertNull(m[1].groups[1])
        failsWith(Err.BAD_REGEX) { RegexTool.find("(", "x", 0) }
        failsWith(Err.REGEX_TIMEOUT) { RegexTool.find("(x+x+)+\\1y", "x".repeat(40), 0, 100) }
    }

    @Test fun diff() {
        val d = DiffTool.diff("a\nb\nc", "a\nx\nc\nd").map { it.kind.name.first() + it.text }
        assertEquals(listOf("Sa", "Rb", "Ax", "Sc", "Ad"), d)
        assertEquals(listOf(DiffTool.Line(DiffTool.Kind.REMOVED, "a")), DiffTool.diff("a", ""))
    }

    @Test fun cases() {
        assertEquals("parseHttpUrl2", TextCase.convert("parse HTTP-url_2", Case.CAMEL))
        assertEquals("xml_http_request", TextCase.convert("XMLHttpRequest", Case.SNAKE))
        assertEquals("салом-дунё", TextCase.convert("СаломДунё", Case.KEBAB))
        assertEquals(TextCase.Stats(3, 2, 1, 6), TextCase.stats("a 😀"))
    }

    @Test fun markdown() {
        val b = Markdown.blocks("# T\n\na\nb\n- [x] i\n```\nx = 1\n```\n---")
        assertEquals(listOf(Markdown.Heading(1, "T"), Markdown.Paragraph("a b"), Markdown.Item(0, "☑", "i"), Markdown.Code("x = 1"), Markdown.Rule), b)
        assertEquals(listOf("a ", "b", " snake_case_x"), Markdown.spans("a **b** snake_case_x").map { it.text })
        assertEquals("https://x.tj", Markdown.spans("[l](https://x.tj)").single().url)
    }

    @Test fun cron() {
        val t = ZonedDateTime.parse("2024-02-28T10:07:30Z[UTC]")
        fun n(s: String, c: Int = 1) = Cron.parse(s).next(t, c).map { it.toLocalDateTime().toString() }
        assertEquals(listOf("2024-02-28T10:15", "2024-02-28T10:30"), n("*/15 * * * *", 2))
        assertEquals(listOf("2024-02-29T00:00"), n("0 0 29 2 *"))
        assertEquals(listOf("2024-03-01T09:00", "2024-03-04T09:00"), n("0 9 1 * MON", 2)) // kun YOKI hafta kuni
        assertEquals(listOf(0, 5, 6), Cron.parse("0 0 * * 5-7").fields[4].values)
        failsWith(Err.CRON_NEVER) { n("0 0 31 2 *") }
        for (bad in listOf("* * * *", "60 * * * *", "*/0 * * * *", "5-1 * * * *", "a * * * *")) failsWith(Err.BAD_CRON) { Cron.parse(bad) }
    }

    @Test fun net() {
        val s = Subnet.parse("192.168.1.130/26")
        assertEquals(listOf("192.168.1.128", "192.168.1.191", "255.255.255.192", "192.168.1.129", "192.168.1.190"), listOf(s.network, s.broadcast, s.mask, s.first, s.last))
        assertEquals(62L, s.hosts); assertEquals(2L, Subnet.parse("10.0.0.0/31").hosts); assertEquals(1L, Subnet.parse("10.0.0.1").hosts)
        assertEquals(24, Subnet.parse("10.0.0.0/255.255.255.0").prefix); assertEquals(4294967294L, Subnet.parse("0.0.0.0/0").hosts)
        failsWith(Err.BAD_CIDR) { Subnet.parse("10.0.0.256/8") }
        val u = UrlTool.parse("https://u:p@x.tj:8080/a%20b?q=1+2&e#f")
        assertEquals(listOf("x.tj", 8080, "/a b", "f"), listOf(u.host, u.port, u.path, u.fragment))
        assertEquals(listOf("q" to "1 2", "e" to ""), u.query)
        failsWith(Err.BAD_URL) { UrlTool.parse("salom") }
        val m = QrTool.matrix("Салом")
        assertEquals("Салом", com.google.zxing.qrcode.QRCodeReader().decode(scaled(m)).text)
        assertEquals(62, HttpStatus.all.size); assertEquals("I'm a teapot", HttpStatus.name(418))
    }

    private fun scaled(m: com.google.zxing.common.BitMatrix): com.google.zxing.BinaryBitmap {
        val k = 4; val w = m.width * k
        val px = IntArray(w * w) { if (m[it % w / k, it / w / k]) 0 else 0xffffff }
        return com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.RGBLuminanceSource(w, w, px)))
    }
}
