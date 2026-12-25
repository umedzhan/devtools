package io.github.umedzhan.devtools

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.umedzhan.devtools.ui.tools.tools
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Haqiqiy ekranlar JVM'da; skrinshotlar build/screenshots ga tushadi. */
abstract class Screens {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    fun shot(name: String) {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screenshots").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun waitText(s: String, ms: Long = 20_000) = ui.waitUntil(ms) { ui.onAllNodesWithText(s, substring = true).fetchSemanticsNodes().isNotEmpty() }
    fun s(id: Int) = ui.activity.getString(id)
    fun start() = waitText(s(R.string.search_tools))
    fun openTool(id: String) {
        val title = s(tools.first { it.id == id }.title)
        ui.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(title) and hasClickAction())
        ui.onAllNodes(hasText(title) and hasClickAction())[0].performClick()
    }
    fun field(label: Int) = ui.onNode(hasSetTextAction() and hasText(s(label)))
    fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class FlowUiTest : Screens() {
    @Test fun aesRoundTrip() {
        start(); openTool("aes")
        field(R.string.input).performTextInput("салом")
        field(R.string.password).performTextInput("p1")
        shot("aes-1")
        ui.onNode(hasText("Encrypt") and !isToggleable()).performScrollTo().performClick()
        waitText("DT1."); shot("aes-2")
        ui.onNodeWithContentDescription("Use result as input").performScrollTo().performClick()
        field(R.string.password).performTextReplacement("bad")
        ui.onNode(hasText("Decrypt") and !isToggleable()).performScrollTo().performClick()
        waitText("Wrong password"); shot("aes-3")
        field(R.string.password).performTextReplacement("p1")
        ui.onNode(hasText("Decrypt") and !isToggleable()).performScrollTo().performClick()
        waitText("салом"); shot("aes-4")
    }

    @Test fun apiRequest() {
        val server = MockWebServer().apply { start() }
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body("""{"ok":true,"items":[{"id":1,"name":"ӣӯқ"},{"id":2,"name":"b"}]}""").build())
        server.enqueue(MockResponse.Builder().code(404).body("no").build())
        start(); ui.onNodeWithText("API").performClick()
        waitText("Send"); shot("api-1")
        field(R.string.api_url).performTextInput(server.url("/users").toString())
        shot("api-2")
        ui.onNodeWithText("Send").performScrollTo().performClick()
        waitText("200"); shot("api-3")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("\"items\"", substring = true)); shot("api-4")
        ui.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
        ui.onNodeWithText("Send").performScrollTo().performClick()
        waitText("404"); shot("api-5")
        ui.onNodeWithContentDescription("Library").performClick()
        ui.onNodeWithText("History").performClick()
        waitText("GET · 404"); shot("api-6")
        ui.onNodeWithText("Environments").performClick()
        ui.onNodeWithText("New environment").performClick()
        waitText("Environment name"); shot("api-7")
        back(); back(); waitText("Send")
        server.close()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ToolsUiTest : Screens() {
    /** Logo: rangli va mavzuga moslashgan ko'rinishi. Do'kon rasmi ham shundan olinadi. */
    @Test fun icon() {
        val icon = ui.activity.getDrawable(R.mipmap.ic_launcher) as android.graphics.drawable.AdaptiveIconDrawable
        fun save(name: String, draw: (Canvas) -> Unit) {
            val b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888); draw(Canvas(b))
            File("build/screenshots").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // Qatlamlar 108dp, ko'rinadigan qismi o'rtadagi 72dp
        fun layer(d: android.graphics.drawable.Drawable, c: Canvas) { d.setBounds(-128, -128, 640, 640); d.draw(c) }
        save("icon") { layer(icon.background, it); layer(icon.foreground, it) }
        save("icon-mono") { it.drawColor(0xFFD9E2FF.toInt()); layer(icon.monochrome!!.mutate().apply { setTint(0xFF1B2F6B.toInt()) }, it) }
    }

    /** Har bir tool ochiladi va qulamaydi. */
    @Test fun everyToolOpens() {
        start(); shot("home")
        tools.forEach { t -> openTool(t.id); ui.mainClock.advanceTimeBy(400); shot("tool-${t.id}"); back() }
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ResultsUiTest : Screens() {
    private fun check(id: String, expect: String, vararg inputs: kotlin.Pair<Int, String>) {
        openTool(id)
        inputs.forEach { (label, text) -> field(label).performScrollTo().performTextReplacement(text) }
        waitText(expect); shot("result-$id"); back()
    }

    @Test fun toolsShowResults() {
        start()
        check("hash", "2cf24dba", R.string.input to "hello")
        check("jwt", "John Doe", R.string.jwt_token to "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c")
        check("base64", "aGVsbG8=", R.string.input to "hello")
        check("yaml", "a: 1", R.string.input to "{\"a\":1}")
        check("regex", "Matches: 2", R.string.regex_pattern to "(\\d)(x)?", R.string.text to "a1 b2x")
        check("diff", "Added: 1. Removed: 1.", R.string.diff_before to "a\nb", R.string.diff_after to "a\nc != d")
        check("case", "helloWorld", R.string.text to "hello world")
    }

    @Test fun qrMarkdownFavoriteSearch() {
        start(); openTool("qr")
        field(R.string.qr_input).performTextInput("https://example.com")
        ui.waitUntil(20_000) { ui.onAllNodesWithContentDescription(s(R.string.qr_description)).fetchSemanticsNodes().isNotEmpty() }
        shot("result-qr")
        ui.onNodeWithContentDescription(s(R.string.add_favorite)).performClick()
        ui.waitUntil(20_000) { ui.onAllNodesWithContentDescription(s(R.string.remove_favorite)).fetchSemanticsNodes().isNotEmpty() }
        back(); ui.onAllNodes(hasScrollToNodeAction())[0].performScrollToIndex(0); waitText(s(R.string.favorites)); shot("favorites"); openTool("markdown")
        ui.onNode(hasSetTextAction()).performTextInput("# Title\n\nText with **bold**, `code` and [link](https://x.tj)\n\n- [x] done\n- item\n\n> quote\n\n```\nval x = 1\n```")
        ui.onNodeWithText("Preview").performClick(); waitText("quote"); shot("result-markdown"); back()
        ui.onAllNodes(hasScrollToNodeAction())[0].performScrollToIndex(0); ui.onNode(hasSetTextAction()).performTextInput("zzz"); waitText(s(R.string.nothing_found)); shot("search-empty")
        ui.onNode(hasSetTextAction()).performTextReplacement("json"); waitText("JSON ↔ YAML"); shot("search-json")
    }

    /** Yozilgan matn ekran qayta yaratilganda ham qoladi. */
    @Test fun inputSurvivesRecreation() {
        start(); openTool("hash"); field(R.string.input).performTextInput("keep me")
        ui.activityRule.scenario.recreate()
        waitText("keep me")
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayoutUiTest : Screens() {
    private fun tour(name: String) {
        start(); shot("$name-home")
        openTool("cron"); Thread.sleep(400); shot("$name-cron")
        if (ui.onAllNodesWithContentDescription(s(R.string.back)).fetchSemanticsNodes().isNotEmpty()) back()
        ui.onNodeWithText(s(R.string.nav_settings)).performClick(); shot("$name-settings")
        ui.onNodeWithText(s(R.string.nav_api)).performClick(); waitText(s(R.string.api_send)); shot("$name-api")
    }
    @Test @Config(sdk = [36], qualifiers = "tg-w411dp-h891dp-night-xhdpi") fun tajikDark() = tour("tg-dark")
    @Test @Config(sdk = [36], qualifiers = "w1100dp-h800dp-mdpi") fun wide() = tour("wide")
    @Test @Config(sdk = [36], qualifiers = "tg-w360dp-h740dp-xhdpi", fontScale = 1.8f) fun largeText() = tour("large")
}
