package io.github.umedzhan.devtools.ui.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.ui.components.Badge

enum class Group(val title: Int, val badge: Badge) {
    CRYPTO(R.string.group_crypto, Badge.CRYPTO),
    ENCODE(R.string.group_encode, Badge.ENCODE),
    TEXT(R.string.group_text, Badge.TEXT),
    NET(R.string.group_net, Badge.NET),
}

/** [keywords] qidiruv uchun, tilga bog'liq emas. */
class Tool(val id: String, val group: Group, val title: Int, val description: Int, val icon: ImageVector, val keywords: String, val content: @Composable () -> Unit)

/** Yangi tool qo'shish uchun shu ro'yxatga bitta yozuv yetadi. */
val tools: List<Tool> = listOf(
    Tool("aes", Group.CRYPTO, R.string.t_aes, R.string.d_aes, Icons.Rounded.Lock, "aes gcm cbc cipher encrypt decrypt shifr рамз") { AesTool() },
    Tool("rsa", Group.CRYPTO, R.string.t_rsa, R.string.d_rsa, Icons.Rounded.VpnKey, "rsa oaep pem key encrypt decrypt shifr") { RsaTool() },
    Tool("hash", Group.CRYPTO, R.string.t_hash, R.string.d_hash, Icons.Rounded.Fingerprint, "hash md5 sha1 sha256 sha512 checksum digest") { HashTool() },
    Tool("hmac", Group.CRYPTO, R.string.t_hmac, R.string.d_hmac, Icons.Rounded.Draw, "hmac sign signature sha") { HmacTool() },
    Tool("jwt", Group.CRYPTO, R.string.t_jwt, R.string.d_jwt, Icons.Rounded.Badge, "jwt token bearer oauth hs256") { JwtTool() },
    Tool("password", Group.CRYPTO, R.string.t_password, R.string.d_password, Icons.Rounded.Password, "password random secret parol") { PasswordTool() },
    Tool("uuid", Group.CRYPTO, R.string.t_uuid, R.string.d_uuid, Icons.Rounded.Tag, "uuid guid v4 v7 id") { UuidTool() },
    Tool("base64", Group.ENCODE, R.string.t_base64, R.string.d_base64, Icons.Rounded.DataObject, "base64 encode decode") { Base64Tool() },
    Tool("url", Group.ENCODE, R.string.t_url, R.string.d_url, Icons.Rounded.Percent, "url percent encode decode uri") { UrlEncodeTool() },
    Tool("html", Group.ENCODE, R.string.t_html, R.string.d_html, Icons.Rounded.Code, "html entity escape xml") { HtmlTool() },
    Tool("hex", Group.ENCODE, R.string.t_hex, R.string.d_hex, Icons.Rounded.Numbers, "hex bytes hexadecimal") { HexTool() },
    Tool("yaml", Group.ENCODE, R.string.t_yaml, R.string.d_yaml, Icons.Rounded.SwapHoriz, "json yaml yml convert") { YamlToolScreen() },
    Tool("csv", Group.ENCODE, R.string.t_csv, R.string.d_csv, Icons.Rounded.TableChart, "json csv excel table convert") { CsvToolScreen() },
    Tool("base", Group.ENCODE, R.string.t_base, R.string.d_base, Icons.Rounded.Calculate, "binary octal decimal hex radix number") { BaseTool() },
    Tool("time", Group.ENCODE, R.string.t_time, R.string.d_time, Icons.Rounded.Schedule, "unix epoch timestamp date time iso") { TimeTool() },
    Tool("color", Group.ENCODE, R.string.t_color, R.string.d_color, Icons.Rounded.Palette, "color hex rgb hsl contrast wcag") { ColorToolScreen() },
    Tool("json", Group.TEXT, R.string.t_json, R.string.d_json, Icons.Rounded.DataArray, "json format pretty minify validate lint") { JsonToolScreen() },
    Tool("regex", Group.TEXT, R.string.t_regex, R.string.d_regex, Icons.Rounded.ManageSearch, "regex regexp pattern match") { RegexToolScreen() },
    Tool("diff", Group.TEXT, R.string.t_diff, R.string.d_diff, Icons.Rounded.Difference, "diff compare") { DiffToolScreen() },
    Tool("markdown", Group.TEXT, R.string.t_markdown, R.string.d_markdown, Icons.Rounded.Article, "markdown md readme preview") { MarkdownTool() },
    Tool("case", Group.TEXT, R.string.t_case, R.string.d_case, Icons.Rounded.TextFields, "camel snake kebab pascal upper lower count words") { CaseTool() },
    Tool("qr", Group.NET, R.string.t_qr, R.string.d_qr, Icons.Rounded.QrCode2, "qr code barcode") { QrToolScreen() },
    Tool("cron", Group.NET, R.string.t_cron, R.string.d_cron, Icons.Rounded.EventRepeat, "cron crontab schedule") { CronTool() },
    Tool("status", Group.NET, R.string.t_status, R.string.d_status, Icons.Rounded.Http, "http status 404 500 code") { StatusTool() },
    Tool("urlparse", Group.NET, R.string.t_urlparse, R.string.d_urlparse, Icons.Rounded.Link, "url uri query host parse") { UrlParseTool() },
    Tool("subnet", Group.NET, R.string.t_subnet, R.string.d_subnet, Icons.Rounded.Lan, "ip subnet cidr mask network") { SubnetTool() },
)
