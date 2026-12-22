@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.librehu.dialer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.librehu.dialer.R
import org.librehu.dialer.phone.CallStatus
import org.librehu.dialer.phone.PhoneCall

/** Room left around the panels in their window, for the shadow. */
private val SHADOW = 12.dp

/**
 * Incoming call over the other apps: who calls, then decline and answer (Material's large buttons: the two main
 * actions). A touch on the caller opens the call screen.
 */
@Composable
internal fun IncomingCallCard(
    call: PhoneCall,
    name: String,
    onOpen: () -> Unit,
    onDecline: () -> Unit,
    onAnswer: () -> Unit,
) {
    val screen = LocalConfiguration.current.screenWidthDp.dp
    val narrow = screen < 600.dp
    val who = name.ifBlank { call.number.ifBlank { stringResource(R.string.call_unknown) } }
    val state = stringResource(if (call.status == CallStatus.WAITING) R.string.incoming_waiting else R.string.status_ringing)
    Surface(
        modifier = Modifier.padding(SHADOW).width(minOf(640.dp, screen - SHADOW * 2)),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(if (narrow) 16.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.largeIncreased, color = Color.Transparent) {
                // Room at the end: the rounded corner of the touch area must not cut the name.
                Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(80.dp),
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                who.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(who, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (name.isNotBlank() && call.number.isNotBlank()) "${call.number} · $state" else state,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (narrow) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            val c = MaterialTheme.colorScheme
            if (narrow) {
                CallButton(Icons.Default.Call, R.string.call_answer, answerColor(), answerSign(), Modifier.fillMaxWidth(), onAnswer)
                CallButton(Icons.Default.CallEnd, R.string.call_decline, c.error, c.onError, Modifier.fillMaxWidth(), onDecline)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    CallButton(Icons.Default.CallEnd, R.string.call_decline, c.error, c.onError, Modifier.weight(1f), onDecline)
                    CallButton(Icons.Default.Call, R.string.call_answer, answerColor(), answerSign(), Modifier.weight(1f), onAnswer)
                }
            }
        }
    }
}

@Composable
private fun CallButton(
    icon: ImageVector,
    label: Int,
    color: Color,
    sign: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val height = ButtonDefaults.LargeContainerHeight
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(height),
        modifier = modifier.heightIn(min = height),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = sign),
        contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = true),
    ) {
        Icon(icon, null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
        Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
        // Material's label of a large button is 24 sp; a long word of a language shrinks to 20 sp rather than break.
        Text(
            stringResource(label),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 24.sp),
        )
    }
}

/** Green of "answer" (Material has no such role): tone 80 at night and 40 by day, as its error role beside it. */
@Composable
private fun answerColor() = if (DialerColors.palette.dark) Color(0xFF6DD58C) else Color(0xFF146C2E)

@Composable
private fun answerSign() = if (DialerColors.palette.dark) Color(0xFF0A3818) else Color.White

/**
 * Ongoing call over the other apps: who and for how long (a touch opens the call screen), microphone, end. Material's
 * floating toolbar.
 */
@Composable
internal fun OngoingCallBar(
    call: PhoneCall,
    name: String,
    muted: Boolean,
    onOpen: () -> Unit,
    onMute: (Boolean) -> Unit,
    onEnd: () -> Unit,
) {
    HorizontalFloatingToolbar(expanded = true, modifier = Modifier.padding(SHADOW)) {
        Surface(onClick = onOpen, modifier = Modifier.weight(1f, fill = false).align(Alignment.CenterVertically), shape = CircleShape, color = Color.Transparent) {
            Column(Modifier.padding(horizontal = 20.dp).widthIn(min = 96.dp, max = 320.dp)) {
                Text(
                    name.ifBlank { call.number.ifBlank { stringResource(R.string.call_unknown) } },
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    statusText(call),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        FilledTonalIconToggleButton(
            checked = muted,
            onCheckedChange = onMute,
            shapes = IconButtonDefaults.toggleableShapes(),
            modifier = Modifier.align(Alignment.CenterVertically).minimumInteractiveComponentSize().size(IconButtonDefaults.mediumContainerSize()),
        ) {
            Icon(
                if (muted) Icons.Default.MicOff else Icons.Default.Mic,
                stringResource(R.string.call_mute),
                Modifier.size(IconButtonDefaults.mediumIconSize),
            )
        }
        FilledIconButton(
            onClick = onEnd,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.align(Alignment.CenterVertically).minimumInteractiveComponentSize().size(IconButtonDefaults.mediumContainerSize(IconButtonDefaults.IconButtonWidthOption.Wide)),
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
        ) { Icon(Icons.Default.CallEnd, stringResource(R.string.call_end), Modifier.size(IconButtonDefaults.mediumIconSize)) }
    }
}
