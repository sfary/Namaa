package com.sfary.namaa.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppLanguage(val tag: String) { SYSTEM(""), ARABIC("ar"), ENGLISH("en") }

class SettingsViewModel(private val repo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings?> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun update(block: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(block) }
    }

    companion object {
        fun currentLanguage(): AppLanguage {
            val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            return when {
                tag.startsWith("ar") -> AppLanguage.ARABIC
                tag.startsWith("en") -> AppLanguage.ENGLISH
                else -> AppLanguage.SYSTEM
            }
        }

        /** Applies the per-app language; AppCompat recreates activities and persists the choice. */
        fun setLanguage(language: AppLanguage) {
            val locales = if (language == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(language.tag)
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}
