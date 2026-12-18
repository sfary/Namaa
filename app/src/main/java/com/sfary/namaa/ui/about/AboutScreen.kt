package com.sfary.namaa.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sfary.namaa.BuildConfig
import com.sfary.namaa.R
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.theme.Spacing

/** Values shown on the About screen. Version and build come from the Gradle build configuration. */
object AppIdentity {
    val versionName: String get() = BuildConfig.VERSION_NAME
    val buildNumber: Int get() = BuildConfig.VERSION_CODE
}

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenPrivacyPolicy: () -> Unit = {}) {
    val f = LocalFormatters.current
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.module_about), onBack = onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Image(painterResource(R.drawable.ic_namaa_logo), contentDescription = stringResource(R.string.app_name), modifier = Modifier.size(96.dp))
            Text(
                stringResource(R.string.app_name_full),
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary, modifier = Modifier.testTag("about_name"),
            )
            Text(stringResource(R.string.app_subtitle), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center, modifier = Modifier.testTag("about_tagline"),
            )
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    stringResource(R.string.about_offline_badge), style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
            SectionCard {
                LabeledValue(stringResource(R.string.about_version), AppIdentity.versionName, Modifier.testTag("about_version"))
                ThinDivider()
                LabeledValue(stringResource(R.string.about_build), f.number(AppIdentity.buildNumber.toLong()), Modifier.testTag("about_build"))
                ThinDivider()
                LabeledValue(stringResource(R.string.about_first_release), stringResource(R.string.identity_first_release), Modifier.testTag("about_first_release"))
                ThinDivider()
                LabeledValue(stringResource(R.string.about_developer), stringResource(R.string.identity_developer), Modifier.testTag("about_developer"))
                ThinDivider()
                LabeledValue(stringResource(R.string.about_company), stringResource(R.string.identity_company), Modifier.testTag("about_company"))
                ThinDivider()
                LabeledValue(
                    stringResource(R.string.about_privacy_policy), stringResource(R.string.privacy_view),
                    Modifier.clickable(onClick = onOpenPrivacyPolicy).testTag("about_privacy"), valueColor = MaterialTheme.colorScheme.primary,
                )
            }
            SectionCard {
                Text(stringResource(R.string.about_description), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(Spacing.sm))
            Text(
                stringResource(R.string.about_copyright, stringResource(R.string.identity_first_release)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag("about_copyright"),
            )
        }
    }
}
