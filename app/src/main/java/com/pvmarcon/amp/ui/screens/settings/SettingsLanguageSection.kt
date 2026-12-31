package com.pvmarcon.amp.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.AppLanguage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@Composable
internal fun SettingsLanguageSection(
    selectedLanguage: AppLanguage,
    accentColor: Color,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    SettingsSectionCard(title = stringResource(R.string.settings_language_title)) {
        Text(
            text = stringResource(R.string.settings_language_subtitle),
            style = AmpTextStyles.Footnote,
            color = AmpColors.TextSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
            LanguageOptionRow(
                label = stringResource(R.string.settings_language_en),
                isSelected = selectedLanguage == AppLanguage.ENGLISH,
                accentColor = accentColor,
                onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                testTag = "settings_language_en"
            )
            LanguageOptionRow(
                label = stringResource(R.string.settings_language_pt_br),
                isSelected = selectedLanguage == AppLanguage.PORTUGUESE_BR,
                accentColor = accentColor,
                onClick = { onSelectLanguage(AppLanguage.PORTUGUESE_BR) },
                testTag = "settings_language_pt_br"
            )
        }
    }
}

@Composable
private fun LanguageOptionRow(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.SmallShape)
            .background(if (isSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
            .border(
                width = 1.dp,
                color = if (isSelected) accentColor.copy(alpha = 0.6f) else AmpColors.Hairline,
                shape = AmpRadii.SmallShape
            )
            .semantics(mergeDescendants = true) {
                selected = isSelected
            }
            .clickable(
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Subhead.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = AmpColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
