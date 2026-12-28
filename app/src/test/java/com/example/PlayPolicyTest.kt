package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.components.CallReportSheet
import com.example.ui.components.MessageOptionsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SupportEmail
import com.example.ui.theme.VdaaTalkTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Things Google Play asks for that are easy to lose in a redesign. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp")
class PlayPolicyTest {
    @get:Rule
    val compose = createComposeRule()
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "DESIGN.md").exists() }

    @Test
    fun `people see the age limit and the terms before they sign in`() {
        compose.setContent { VdaaTalkTheme { AuthScreen(onAuthSuccess = {}) } }
        compose.onNodeWithTag("sign_in_terms").assertIsDisplayed()
        compose.onNodeWithText("18 or older", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a message from someone else can be reported`() {
        var reason = ""
        compose.setContent {
            VdaaTalkTheme {
                MessageOptionsSheet(
                    mine = false, canEdit = false, canDelete = false,
                    onEdit = {}, onDelete = {}, onReport = { reason = it }, onDismiss = {}
                )
            }
        }
        compose.onNodeWithText("Report this message").performClick()
        compose.onNodeWithText("Send report").performClick()
        assertEquals("Abusive language", reason)
    }

    @Test
    fun `a caller can be reported`() {
        var reason = ""
        compose.setContent { VdaaTalkTheme { CallReportSheet(onSubmit = { reason = it }, onDismiss = {}) } }
        compose.onNodeWithText("Sexual or unsafe content").performClick()
        compose.onNodeWithText("Send report").performClick()
        assertEquals("Sexual or unsafe content", reason)
    }

    @Test
    fun `the web pages Google Play links to exist and show the same address`() {
        listOf("privacy.html", "terms.html", "child-safety.html", "delete-account.html").forEach { page ->
            assertTrue("$page has no contact address", SupportEmail in File(root, "public/$page").readText())
        }
        assertEquals("support@voktalk.in", SupportEmail)
        assertTrue("18 and over" in File(root, "public/privacy.html").readText())
    }

    @Test
    fun `the shared browser does not come back`() {
        val code = File(root, "app/src/main/java").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        listOf("InboxSharedTvBrowser", "ShareablePrivateBrowserOverlay", "coBrowseActive = true").forEach {
            assertTrue("$it is back. Friends could open any website with it.", it !in code)
        }
    }

    @Test
    fun `old project files are not put online with the web pages`() {
        assertTrue("assets/aistudio/**" in File(root, "firebase.json").readText())
    }
}
