package com.sfary.namaa.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.net.toUri
import com.sfary.namaa.R
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.theme.Spacing

/**
 * The privacy policy, shown from local resources so it is always available offline.
 * The same strings are published as the public web page (scripts/build_privacy_site.py).
 */
object PrivacyPolicy {
    /** Sections in display order: title and body string resources. */
    val sections: List<Pair<Int, Int>> = listOf(
        R.string.privacy_s1_title to R.string.privacy_s1_body,
        R.string.privacy_s2_title to R.string.privacy_s2_body,
        R.string.privacy_s3_title to R.string.privacy_s3_body,
        R.string.privacy_s4_title to R.string.privacy_s4_body,
        R.string.privacy_s5_title to R.string.privacy_s5_body,
        R.string.privacy_s6_title to R.string.privacy_s6_body,
        R.string.privacy_s7_title to R.string.privacy_s7_body,
        R.string.privacy_s8_title to R.string.privacy_s8_body,
        R.string.privacy_s9_title to R.string.privacy_s9_body,
        R.string.privacy_s10_title to R.string.privacy_s10_body,
        R.string.privacy_s11_title to R.string.privacy_s11_body,
        R.string.privacy_s12_title to R.string.privacy_s12_body,
    )
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val url = stringResource(R.string.privacy_policy_url)
    val noBrowser = stringResource(R.string.privacy_no_browser)
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.privacy_policy_title), onBack = onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg).testTag("privacy_policy"),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(stringResource(R.string.privacy_last_updated), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.privacy_intro), style = MaterialTheme.typography.bodyLarge)
            PrivacyPolicy.sections.forEach { (title, body) -> PolicySection(title, body) }
            SectionCard {
                Text(url, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("privacy_url"))
                OutlinedButton(
                    onClick = {
                        // Opens the user's browser; Namaa itself has no internet permission and makes no connection.
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, noBrowser, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("privacy_open_online"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Text(stringResource(R.string.privacy_open_online), modifier = Modifier.padding(start = Spacing.sm))
                }
            }
        }
    }
}

@Composable
private fun PolicySection(@StringRes title: Int, @StringRes body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
    }
}
