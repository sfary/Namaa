package com.sfary.namaa.testing

import android.os.Looper
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/**
 * Room delivers query results on a background thread and Robolectric's main looper only runs
 * when asked, so UI tests wait for database-backed content explicitly instead of racing it.
 */
fun ComposeTestRule.waitForNode(matcher: SemanticsMatcher, timeoutMs: Long = 15_000) {
    waitUntil(timeoutMs) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
}

fun ComposeTestRule.waitForText(text: String, timeoutMs: Long = 15_000) = waitForNode(hasText(text, substring = true), timeoutMs)
fun ComposeTestRule.waitForTag(tag: String, timeoutMs: Long = 15_000) = waitForNode(hasTestTag(tag), timeoutMs)

fun ComposeTestRule.waitGone(text: String, timeoutMs: Long = 15_000) {
    waitUntil(timeoutMs) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
    }
}
