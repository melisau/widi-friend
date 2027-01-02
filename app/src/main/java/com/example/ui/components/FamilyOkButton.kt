package com.example.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.family.OkState
import com.example.model.dayNumber
import com.example.ui.theme.MintDeep

/** Large and always in the same place and color, for somebody who uses nothing else of the app. */
@Composable
fun FamilyOkButton(state: OkState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now by rememberNow()
    Button(
        onClick = onClick,
        enabled = state.step != OkState.Step.SENDING,
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(
            containerColor = MintDeep, contentColor = Color.White,
            disabledContainerColor = MintDeep, disabledContentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .testTag("family_ok_button")
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(40.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(stringResource(R.string.family_ok), style = MaterialTheme.typography.headlineMedium)
            Text(
                text = when {
                    state.step == OkState.Step.SENDING -> stringResource(R.string.family_ok_sending)
                    state.step == OkState.Step.FAILED -> stringResource(R.string.family_ok_failed)
                    state.okAt != null -> stringResource(R.string.family_ok_told, okTime(context, state.okAt, now))
                    else -> stringResource(R.string.family_ok_hint)
                },
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                modifier = Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("family_ok_status")
            )
        }
    }
}

/** "today 09:15", "yesterday 21:40" or the date. */
internal fun okTime(context: Context, at: Long, now: Long): String {
    val time = DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_TIME)
    return when (dayNumber(now) - dayNumber(at)) {
        0L -> context.getString(R.string.family_today, time)
        1L -> context.getString(R.string.family_yesterday, time)
        else -> DateUtils.formatDateTime(
            context, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME
        )
    }
}
