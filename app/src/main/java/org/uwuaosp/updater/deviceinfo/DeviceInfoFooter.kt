/*
 * SPDX-FileCopyrightText: The uwuAOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.uwuaosp.updater.deviceinfo

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Date
import org.uwuaosp.compose.widget.preference.SettingsPreferenceGroup
import org.uwuaosp.compose.widget.preference.CustomPreferenceRow
import org.uwuaosp.updater.R

@Composable
fun DeviceInfoFooter(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val deviceName = DeviceInfoUtils.deviceName(context)
    val timestamp = DeviceInfoUtils.buildDateTimestamp
    val buildTime = if (timestamp in 1..Long.MAX_VALUE / 1000) {
        val date = Date(timestamp * 1000)
        "${DateFormat.getMediumDateFormat(context).format(date)} " +
            DateFormat.getTimeFormat(context).format(date)
    } else ""
    SettingsPreferenceGroup(modifier) {
        item(visible = deviceName.isNotBlank()) {
            DeviceInfoFooterRow(
                text = deviceName,
                label = stringResource(R.string.device_info_name),
                icon = DeviceNameIcon,
            )
        }
        item(visible = DeviceInfoUtils.buildVersion.isNotBlank()) {
            DeviceInfoFooterRow(
                text = stringResource(R.string.status_version, DeviceInfoUtils.buildVersion),
                label = stringResource(R.string.device_info_version),
                icon = Icons.Outlined.Android,
            )
        }
        item(visible = buildTime.isNotBlank()) {
            DeviceInfoFooterRow(
                text = buildTime,
                label = stringResource(R.string.build_date),
                icon = Icons.Outlined.Schedule,
            )
        }
        item(visible = DeviceInfoUtils.maintainer.isNotBlank()) {
            DeviceInfoFooterRow(
                text = DeviceInfoUtils.maintainer,
                label = stringResource(R.string.device_info_maintainer),
                icon = Icons.Outlined.Person,
            )
        }
    }
}

@Composable
private fun DeviceInfoFooterRow(text: String, label: String, icon: ImageVector) {
    if (text.isBlank()) return
    CustomPreferenceRow(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "$label: $text"
        },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(20.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

// Material Symbols Outlined crop_2_3, FILL 0 / wght 400 / GRAD 0 / opsz 24.
// Path from google/material-design-icons (Apache-2.0); tint follows the SDK footer.
private val DeviceNameIcon by lazy {
    ImageVector.Builder(
        name = "Crop23", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 960f, viewportHeight = 960f,
    ).addPath(
        pathData = addPathNodes(
            "M320,880Q287,880 263.5,856.5Q240,833 240,800L240,160Q240,127 " +
                "263.5,103.5Q287,80 320,80L640,80Q673,80 696.5,103.5Q720,127 " +
                "720,160L720,800Q720,833 696.5,856.5Q673,880 640,880L320,880Z" +
                "M320,800L640,800Q640,800 640,800Q640,800 640,800L640,160Q640,160 " +
                "640,160Q640,160 640,160L320,160Q320,160 320,160Q320,160 320,160" +
                "L320,800Q320,800 320,800Q320,800 320,800ZM320,800L320,800Q320,800 " +
                "320,800Q320,800 320,800L320,160Q320,160 320,160Q320,160 320,160" +
                "L320,160Q320,160 320,160Q320,160 320,160L320,800Q320,800 320,800" +
                "Q320,800 320,800Z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}
