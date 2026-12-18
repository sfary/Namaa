package com.sfary.namaa.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.sfary.namaa.R
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Shown when the encrypted database cannot be opened (e.g. its Keystore key is gone). */
@Composable
fun DatabaseErrorScreen() {
    val context = LocalContext.current
    val c = appContainer()
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(Spacing.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically)) {
        Icon(Icons.Filled.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.err_db_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.err_db_body), textAlign = TextAlign.Center)
        Button(onClick = { confirm = true }) { Text(stringResource(R.string.st_erase)) }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.st_erase), stringResource(R.string.st_erase_confirm), stringResource(R.string.st_erase), true,
        onConfirm = { scope.launch { DataEraser.eraseAll(context, c) } }, onDismiss = { confirm = false })
}
