package com.sfary.namaa.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.MainActivity
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
import com.sfary.namaa.testing.waitForText
import com.sfary.namaa.testing.waitGone
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.NamaaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import android.os.Looper
import java.time.Duration

/** AT-003 through the UI, including automatic saving without pressing any save button. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class NotesUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private lateinit var nav: NavHostController

    private fun start(route: String) {
        rule.setContent { NamaaTheme { nav = rememberNavController(); NamaaRoot(nav) } }
        rule.runOnIdle { nav.navigate(route) }
        rule.waitForIdle()
    }

    private fun notes() = runBlocking { container.notesRepository.observeList(NoteQuery()).first() }

    @Test fun typingCreatesAndAutosavesNote() {
        start(Routes.NOTES)
        rule.onNodeWithTag("new_note").performClick()
        rule.onNodeWithTag("note_title").performTextInput("Meeting notes")
        rule.onNodeWithTag("note_body").performTextInput("Discuss the **budget**")
        rule.mainClock.advanceTimeBy(1000)
        // The 400 ms autosave debounce runs on the main looper, whose clock Robolectric only moves on request.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        rule.waitUntil(5000) { notes().size == 1 }
        val saved = runBlocking { container.notesRepository.get(notes().single().id)!! }
        assertEquals("Meeting notes", saved.title)
        assertEquals("Discuss the **budget**", saved.body)
    }

    @Test fun listShowsSearchesAndOpensNotes() {
        runBlocking {
            container.notesRepository.create("Car plan", "Save monthly")
            container.notesRepository.create("Groceries", "milk")
        }
        start(Routes.NOTES)
        rule.waitForText("Car plan")
        rule.onNodeWithText("Car plan").assertIsDisplayed()
        rule.onNodeWithText("Groceries").assertIsDisplayed()
        rule.onNodeWithTag("notes_search_toggle").performClick()
        rule.onNodeWithTag("notes_search").performTextInput("milk")
        rule.mainClock.advanceTimeBy(500)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        rule.waitGone("Car plan")
        rule.onNodeWithText("Groceries").performClick()
        rule.waitForTag("note_menu")
        rule.onNodeWithTag("note_menu").assertIsDisplayed()
    }

    @Test fun moveToTrashFromEditor() {
        val id = runBlocking { container.notesRepository.create("Old idea", "x") }
        start(Routes.noteEditor(id))
        rule.waitForTag("note_menu")
        rule.onNodeWithTag("note_menu").performClick()
        rule.waitForTag("menu_trash")
        rule.onNodeWithTag("menu_trash").performClick()
        rule.waitUntil(5000) { notes().isEmpty() }
        assertEquals(true, runBlocking { container.notesRepository.get(id)!!.deletedAt != null })
    }
}
