package io.github.umedzhan.devtools.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.crypto.*
import io.github.umedzhan.devtools.ui.components.*
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun EncryptModes(encrypt: Boolean, onChange: (Boolean) -> Unit) =
    Modes(listOf(true, false), encrypt, onChange) { stringResource(if (it) R.string.encrypt else R.string.decrypt) }

@Composable
fun AesTool() = ToolPage {
    var byPassword by keep("byPassword") { true }
    var encrypt by keep("encrypt") { true }
    var result by keep<Outcome<String>>("result") { Outcome.Idle }
    Modes(listOf(true, false), byPassword, { byPassword = it }) { stringResource(if (it) R.string.aes_by_password else R.string.aes_by_key) }
    EncryptModes(encrypt) { encrypt = it; result = Outcome.Idle }
    if (byPassword) {
        var text by keep("text") { "" }
        var password by keep("password") { "" }
        val model = LocalAppModel.current
        val code = result.error?.code
        InputField(text, { text = it; result = Outcome.Idle }, stringResource(R.string.input), error = result.error?.takeIf { code == Err.BAD_FORMAT || code == Err.BAD_BASE64 })
        SecretField(password, { password = it; result = Outcome.Idle }, stringResource(R.string.password), error = result.error?.takeIf { code == Err.WRONG_PASSWORD || code == Err.EMPTY_PASSWORD })
        PrimaryButton(
            stringResource(if (encrypt) R.string.encrypt else R.string.decrypt), if (encrypt) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            Modifier.fillMaxWidth(), enabled = text.isNotEmpty(), busy = result == Outcome.Busy,
        ) {
            result = Outcome.Busy
            val t = text; val p = password; val e = encrypt
            model.background({ attempt { if (e) AesPassword.encrypt(t, p) else AesPassword.decrypt(t, p) } }) { r ->
                // Shu orada matn yoki parol o'zgargan bo'lsa, eski natija ko'rsatilmaydi
                if (result == Outcome.Busy) result = if (e == encrypt && t == text && p == password) r else Outcome.Idle
            }
        }
        result.value?.let { out -> Output(out, onSwap = { text = out; encrypt = !encrypt; result = Outcome.Idle }) }
        Note(stringResource(R.string.aes_password_note))
    } else {
        var mode by keep("mode") { AesMode.GCM }
        var text by keep("rawText") { "" }
        var key by keep("key") { "" }
        var iv by keep("iv") { "" }
        val r = compute(encrypt, mode, text, key, iv) { if (text.isEmpty() || key.isEmpty() || iv.isEmpty()) null else if (encrypt) AesRaw.encrypt(text, mode, key, iv) else AesRaw.decrypt(text, mode, key, iv) }
        val code = r.error?.code
        Modes(AesMode.entries, mode, { mode = it }) { it.name }
        InputField(text, { text = it }, stringResource(R.string.input), error = r.error?.takeIf { code != Err.BAD_KEY && code != Err.BAD_IV })
        InputField(key, { key = it }, stringResource(R.string.aes_key_label), minLines = 1, maxLines = 3, error = r.error?.takeIf { code == Err.BAD_KEY })
        InputField(iv, { iv = it }, stringResource(R.string.aes_iv_label), minLines = 1, maxLines = 2, error = r.error?.takeIf { code == Err.BAD_IV })
        if (encrypt) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ key = AesRaw.newKey() }) { Text(stringResource(R.string.aes_new_key)) }
            FilledTonalButton({ iv = AesRaw.newIv(mode) }) { Text(stringResource(R.string.aes_new_iv)) }
        }
        r.value?.let { out -> Output(out, onSwap = { text = out; encrypt = !encrypt }) }
        Note(stringResource(if (mode == AesMode.CBC) R.string.aes_cbc_note else R.string.aes_iv_note), warning = true)
    }
}

@Composable
fun RsaTool() = ToolPage {
    var mode by keep("mode") { 0 }
    var public by keep("public") { "" }
    var private by keep("private") { "" }
    var bits by keep("bits") { 2048 }
    var busy by keep("busy") { false }
    val model = LocalAppModel.current
    Modes(listOf(0, 1, 2), mode, { mode = it }) { stringResource(listOf(R.string.rsa_keys, R.string.encrypt, R.string.decrypt)[it]) }
    when (mode) {
        0 -> {
            Modes(listOf(2048, 3072, 4096), bits, { bits = it }) { "$it" }
            PrimaryButton(stringResource(R.string.generate), Icons.Rounded.Autorenew, Modifier.fillMaxWidth(), busy = busy) {
                busy = true
                val size = bits
                model.background({ Rsa.generate(size) }) { public = it.publicPem; private = it.privatePem; busy = false }
            }
            if (public.isNotEmpty()) Output(public, stringResource(R.string.public_key))
            if (private.isNotEmpty()) Output(private, stringResource(R.string.private_key), secret = true)
            Note(stringResource(R.string.rsa_private_note), warning = true)
        }
        else -> {
            val enc = mode == 1
            var text by keep(if (enc) "plain" else "cipher") { "" }
            val pem = if (enc) public else private
            val r = compute(text, pem, enc) { if (text.isEmpty() || pem.isEmpty()) null else if (enc) Rsa.encrypt(text, pem) else Rsa.decrypt(text, pem) }
            val badKey = r.error?.code == Err.BAD_KEY
            InputField(pem, { if (enc) public = it else private = it }, stringResource(if (enc) R.string.public_key else R.string.private_key), maxLines = 5, error = r.error?.takeIf { badKey })
            InputField(text, { text = it }, stringResource(R.string.input), error = r.error?.takeIf { !badKey })
            r.value?.let { Output(it) }
            Note(stringResource(R.string.rsa_note))
        }
    }
}

@Composable
fun HashTool() = ToolPage {
    var text by keep("text") { "" }
    val r = compute(text) { text.toByteArray().let { b -> HashAlg.entries.map { it.label to Digests.hash(it, b) } } }
    InputField(text, { text = it }, stringResource(R.string.input))
    r.value?.let { Facts(it) }
    Note(stringResource(R.string.hash_note), warning = true)
}

@Composable
fun HmacTool() = ToolPage {
    var text by keep("text") { "" }
    var key by keep("key") { "" }
    var alg by keep("alg") { HashAlg.SHA256 }
    val r = compute(text, key, alg) { if (key.isEmpty()) null else Digests.hmac(alg, key.toByteArray(), text.toByteArray()).let { listOf("Hex" to io.github.umedzhan.devtools.core.encode.Codec.hex(it), "Base64" to io.github.umedzhan.devtools.core.encode.Codec.base64(it)) } }
    Modes(HashAlg.entries, alg, { alg = it }) { it.label }
    InputField(text, { text = it }, stringResource(R.string.input))
    SecretField(key, { key = it }, stringResource(R.string.key))
    r.value?.let { Facts(it) }
    if (alg.weak) Note(stringResource(R.string.hash_note), warning = true)
}

@Composable
fun JwtTool() = ToolPage {
    var token by keep("token") { "" }
    var secret by keep("secret") { "" }
    val r = compute(token) { if (token.isBlank()) null else Jwt.decode(token) }
    val check = compute(token, secret) { if (token.isBlank() || secret.isEmpty()) null else Jwt.verify(token, secret) }
    InputField(token, { token = it }, stringResource(R.string.jwt_token), error = r.error)
    r.value?.let { jwt ->
        val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
        fun at(s: Long) = fmt.format(Date(s * 1000))
        SecretField(secret, { secret = it }, stringResource(R.string.jwt_secret), error = check.error)
        val lines = listOfNotNull(
            stringResource(when (check.value) { true -> R.string.jwt_valid; false -> R.string.jwt_invalid; null -> R.string.jwt_unchecked }),
            jwt.issuedAt?.let { stringResource(R.string.jwt_issued, at(it)) },
            jwt.expiresAt?.let { stringResource(if (it * 1000 < System.currentTimeMillis()) R.string.jwt_expired else R.string.jwt_expires, at(it)) },
        )
        val bad = check.value == false || (jwt.expiresAt ?: Long.MAX_VALUE) < System.currentTimeMillis() / 1000
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyLargeEmphasized, color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
        Output(jwt.header, stringResource(R.string.jwt_header))
        Output(jwt.payload, stringResource(R.string.jwt_payload))
    }
}

@Composable
fun PasswordTool() = ToolPage {
    val all = listOf(R.string.charset_lower to Generators.LOWER, R.string.charset_upper to Generators.UPPER, R.string.charset_digits to Generators.DIGITS, R.string.charset_symbols to Generators.SYMBOLS)
    var length by keep("length") { 20 }
    var chosen by keep("sets") { all.map { it.second }.toSet() }
    var round by keep("round") { 0 }
    val sets = all.map { it.second }.filter { it in chosen }
    // Natija xotirada: ekran burilganda parol almashib qolmasin
    var made by keep("made") { "" to "" }
    val seed = "$length/$chosen/$round"
    val error = if (sets.isEmpty()) io.github.umedzhan.devtools.core.ToolError(Err.NO_CHARSET) else null
    if (error == null && made.first != seed) made = seed to Generators.password(length, sets)
    if (error != null) ErrorCard(error) else Output(made.second, stringResource(R.string.entropy, Generators.entropyBits(length, sets)), secret = true)
    PrimaryButton(stringResource(R.string.generate), Icons.Rounded.Autorenew, Modifier.fillMaxWidth(), enabled = error == null) { round++ }
    val label = stringResource(R.string.length, length)
    Text(label, style = MaterialTheme.typography.titleMedium)
    val slider = remember { SliderState(length.toFloat(), steps = 55, trackRange = 8f..64f) }
    Slider(slider, { slider.value = it; length = it.roundToInt() }, Modifier.semantics { contentDescription = label })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { (name, set) -> Choice(set in chosen, stringResource(name)) { chosen = if (set in chosen) chosen - set else chosen + set } }
    }
}

@Composable
fun UuidTool() = ToolPage {
    var v7 by keep("v7") { false }
    var list by keep("list") { List(5) { Generators.uuid4() } }
    fun make() { list = List(5) { if (v7) Generators.uuid7() else Generators.uuid4() } }
    Modes(listOf(false, true), v7, { v7 = it; make() }) { if (it) "v7" else "v4" }
    PrimaryButton(stringResource(R.string.generate), Icons.Rounded.Autorenew, Modifier.fillMaxWidth()) { make() }
    Facts(list.mapIndexed { i, s -> "${i + 1}" to s })
}
