package com.karuhundeveloper.androidvps.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.ui.theme.Accent

private data class Guide(val intro: String, val steps: List<String>, val tip: String)

@Composable
private fun pageGuide(page: AppPage): Guide = when (page) {
    AppPage.HOME -> Guide(
        intro = stringResource(R.string.guide_line_01),
        steps = listOf(
            stringResource(R.string.guide_line_02),
            stringResource(R.string.guide_line_03),
            stringResource(R.string.guide_line_04),
            stringResource(R.string.guide_line_05),
        ),
        tip = stringResource(R.string.guide_line_06),
    )
    AppPage.SERVICES -> Guide(
        intro = stringResource(R.string.guide_line_07),
        steps = listOf(
            stringResource(R.string.guide_line_08),
            stringResource(R.string.guide_line_09),
            stringResource(R.string.guide_line_10),
            stringResource(R.string.guide_line_11),
            stringResource(R.string.guide_line_12),
            stringResource(R.string.guide_line_13),
            stringResource(R.string.guide_line_14),
        ),
        tip = stringResource(R.string.guide_line_15),
    )
    AppPage.PROJECTS -> Guide(
        intro = stringResource(R.string.guide_line_16),
        steps = listOf(
            stringResource(R.string.guide_line_17),
            stringResource(R.string.guide_line_18),
            stringResource(R.string.guide_line_19),
            stringResource(R.string.guide_line_20),
        ),
        tip = stringResource(R.string.guide_line_21),
    )
    AppPage.TERMINAL -> Guide(
        intro = stringResource(R.string.guide_line_22),
        steps = listOf(
            stringResource(R.string.guide_line_23),
            stringResource(R.string.guide_line_24),
            stringResource(R.string.guide_line_25),
            stringResource(R.string.guide_line_26),
            stringResource(R.string.guide_line_27),
        ),
        tip = stringResource(R.string.guide_line_28),
    )
    AppPage.TUNNEL -> Guide(
        intro = stringResource(R.string.guide_line_29),
        steps = listOf(
            stringResource(R.string.guide_line_30),
            stringResource(R.string.guide_line_31),
            stringResource(R.string.guide_line_32),
            stringResource(R.string.guide_line_33),
        ),
        tip = stringResource(R.string.guide_line_34),
    )
    AppPage.FILES -> Guide(
        intro = stringResource(R.string.files_read_only),
        steps = listOf(
            stringResource(R.string.files_guide_1),
            stringResource(R.string.files_guide_2),
            stringResource(R.string.files_guide_3),
        ),
        tip = stringResource(R.string.files_mount_limit),
    )
    AppPage.SETTINGS -> Guide(
        intro = stringResource(R.string.guide_line_35),
        steps = listOf(
            stringResource(R.string.guide_line_36),
            stringResource(R.string.guide_line_37),
            stringResource(R.string.guide_line_38),
            stringResource(R.string.guide_line_39),
            stringResource(R.string.guide_line_40),
        ),
        tip = stringResource(R.string.guide_line_41),
    )
}

@Composable
internal fun PageGuideDialog(page: AppPage, onDismiss: () -> Unit) {
    val guide = pageGuide(page)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.page_guide_title, stringResource(page.label))) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(guide.intro, style = MaterialTheme.typography.bodyMedium)
                guide.steps.forEachIndexed { index, step ->
                    Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                }
                Text(guide.tip, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_close), color = Accent) }
        },
    )
}
