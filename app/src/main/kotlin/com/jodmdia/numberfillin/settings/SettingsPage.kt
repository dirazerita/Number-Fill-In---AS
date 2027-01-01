package com.jodmdia.numberfillin.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.numberfillin.BuildConfig
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.common.PageColumn
import com.jodmdia.numberfillin.data.Settings
import com.jodmdia.numberfillin.data.SettingsRepository
import com.jodmdia.numberfillin.data.ThemeChoice
import com.jodmdia.numberfillin.ui.ContentsRow
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.SectionHeading
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.jodmdia.numberfillin.data.Switch as SettingSwitch

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository, val ads: AdsManager) : ViewModel() {
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    fun set(switch: SettingSwitch, on: Boolean) {
        viewModelScope.launch { repository.set(switch, on) }
    }

    fun setTheme(theme: ThemeChoice) {
        viewModelScope.launch { repository.setTheme(theme) }
    }
}

@Composable
fun SettingsRouteScreen(onBack: () -> Unit, onLicences: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ads by viewModel.ads.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val links = LocalUriHandler.current
    SettingsScreen(
        settings = settings,
        onBack = onBack,
        onSwitch = viewModel::set,
        onTheme = viewModel::setTheme,
        onLicences = onLicences,
        onPrivacyOptions = if (ads.privacyOptionsRequired && activity != null) ({ viewModel.ads.showPrivacyOptions(activity) }) else null,
        onPrivacyPolicy = BuildConfig.PRIVACY_POLICY_URL.takeIf { it.isNotEmpty() }?.let { url -> { runCatching { links.openUri(url) } } },
    )
}

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onSwitch: (SettingSwitch, Boolean) -> Unit,
    onTheme: (ThemeChoice) -> Unit,
    onLicences: () -> Unit,
    modifier: Modifier = Modifier,
    onPrivacyOptions: (() -> Unit)? = null,
    onPrivacyPolicy: (() -> Unit)? = null,
) {
    PageColumn(stringResource(R.string.settings), onBack, modifier) {
        SectionHeading(stringResource(R.string.settings_reading))
        SwitchRow(R.string.large_print, R.string.large_print_detail, settings.largePrint) { onSwitch(SettingSwitch.LARGE_PRINT, it) }
        SwitchRow(R.string.left_handed, R.string.left_handed_detail, settings.leftHanded) { onSwitch(SettingSwitch.LEFT_HANDED, it) }
        SwitchRow(R.string.high_contrast, null, settings.highContrast) { onSwitch(SettingSwitch.HIGH_CONTRAST, it) }
        Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp))
        Column(Modifier.selectableGroup()) {
            for ((choice, label) in THEMES) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(settings.theme == choice, role = Role.RadioButton) { onTheme(choice) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(settings.theme == choice, onClick = null, Modifier.padding(end = 14.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        HorizontalDivider(color = Page.colors.rule)

        SectionHeading(stringResource(R.string.settings_playing))
        SwitchRow(R.string.mark_conflicts, R.string.mark_conflicts_detail, settings.markConflicts) { onSwitch(SettingSwitch.MARK_CONFLICTS, it) }
        SwitchRow(R.string.show_timer, null, settings.showTimer) { onSwitch(SettingSwitch.SHOW_TIMER, it) }
        SwitchRow(R.string.keep_screen_on, null, settings.keepScreenOn) { onSwitch(SettingSwitch.KEEP_SCREEN_ON, it) }
        SwitchRow(R.string.sound, null, settings.sound) { onSwitch(SettingSwitch.SOUND, it) }
        SwitchRow(R.string.vibration, null, settings.vibration) { onSwitch(SettingSwitch.VIBRATION, it) }

        SectionHeading(stringResource(R.string.settings_about))
        if (onPrivacyOptions != null) {
            ContentsRow(stringResource(R.string.privacy_options), detail = stringResource(R.string.privacy_options_detail), onClick = onPrivacyOptions)
        }
        if (onPrivacyPolicy != null) ContentsRow(stringResource(R.string.privacy_policy), onClick = onPrivacyPolicy)
        ContentsRow(stringResource(R.string.licences), onClick = onLicences)
        Text(
            stringResource(R.string.version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = Page.colors.softInk,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
}

private val THEMES = listOf(
    ThemeChoice.SYSTEM to R.string.theme_system,
    ThemeChoice.LIGHT to R.string.theme_light,
    ThemeChoice.DARK to R.string.theme_dark,
)

@Composable
private fun SwitchRow(title: Int, detail: Int?, on: Boolean, onChange: (Boolean) -> Unit) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(on, role = Role.Switch, onValueChange = onChange)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                if (detail != null) Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = Page.colors.softInk)
            }
            Switch(
                on, onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Page.colors.ink, checkedThumbColor = Page.colors.paper,
                    uncheckedTrackColor = Page.colors.paper, uncheckedThumbColor = Page.colors.softInk, uncheckedBorderColor = Page.colors.softInk,
                ),
            )
        }
        HorizontalDivider(color = Page.colors.rule)
    }
}

/** Licence texts of fonts and libraries. Legal texts stay in their original language. */
@Composable
fun LicencesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    PageColumn(stringResource(R.string.licences), onBack, modifier) {
        val text = androidx.compose.runtime.remember(resources) {
            resources.openRawResource(R.raw.licences).bufferedReader().use { it.readText() }
        }
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Preview(widthDp = 360, heightDp = 1100)
@Composable
private fun SettingsPreview() {
    FillInTheme { SettingsScreen(Settings(largePrint = true), {}, { _, _ -> }, {}, {}, onPrivacyOptions = {}, onPrivacyPolicy = {}) }
}

@Preview(widthDp = 360, heightDp = 600)
@Composable
private fun LicencesPreview() {
    FillInTheme { LicencesScreen({}) }
}
