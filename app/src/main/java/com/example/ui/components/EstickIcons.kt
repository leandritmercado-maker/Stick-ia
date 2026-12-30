package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.Blue600
import com.example.ui.theme.Sky400
import com.example.ui.theme.Sky400Border
import com.example.ui.theme.Sky500

/**
 * Header brand icon badge matching the gradient sky-to-blue square sparkle tile.
 */
@Composable
fun EstickLogoBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = Sky500,
                spotColor = Sky500
            )
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Sky500, Blue600)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = stringResource(R.string.cd_app_logo),
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Circular avatar featuring the custom blue Stickman vector matching the web app.
 */
@Composable
fun StickmanAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val description = stringResource(R.string.cd_stickman_avatar)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Sky500.copy(alpha = 0.22f),
                        Blue600.copy(alpha = 0.34f)
                    )
                )
            )
            .border(1.dp, Sky400Border, CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val sx = this.size.width / 24f
            val sy = this.size.height / 24f
            val stroke = Stroke(
                width = 2.3f * sx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            // Head
            drawCircle(
                color = Sky400,
                radius = 2.6f * sx,
                center = Offset(12f * sx, 5.5f * sy),
                style = stroke
            )
            // Torso
            drawLine(
                color = Sky400,
                start = Offset(12f * sx, 8.2f * sy),
                end = Offset(12f * sx, 15f * sy),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            // Arms
            val armsPath = Path().apply {
                moveTo(8.3f * sx, 11.2f * sy)
                lineTo(12f * sx, 9.5f * sy)
                lineTo(15.7f * sx, 11.2f * sy)
            }
            drawPath(armsPath, color = Sky400, style = stroke)
            // Legs
            val legsPath = Path().apply {
                moveTo(9.3f * sx, 20.2f * sy)
                lineTo(12f * sx, 15f * sy)
                lineTo(14.7f * sx, 20.2f * sy)
            }
            drawPath(legsPath, color = Sky400, style = stroke)
        }
    }
}

/**
 * Crossed pencil (/) + screwdriver (\) X icon matching the original estick ia SVG button.
 */
@Composable
fun CrossedPencilScrewdriverIcon(
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val description = stringResource(R.string.cd_custom_words_icon)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description }
    ) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val strokeThin = Stroke(
            width = 1.9f * sx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        // Pencil diagonal (/)
        val pencilPath = Path().apply {
            moveTo(5f * sx, 19f * sy)
            lineTo(6.2f * sx, 14.8f * sy)
            lineTo(16.5f * sx, 4.5f * sy)
            quadraticTo(18.2f * sx, 3.3f * sy, 19.5f * sx, 4.5f * sy)
            quadraticTo(20.7f * sx, 5.8f * sy, 19f * sx, 7f * sy)
            lineTo(8.7f * sx, 17.3f * sy)
            close()
        }
        drawPath(pencilPath, color = tint, style = strokeThin)
        drawLine(
            color = tint,
            start = Offset(14.5f * sx, 6.5f * sy),
            end = Offset(17.5f * sx, 9.5f * sy),
            strokeWidth = 1.9f * sx,
            cap = StrokeCap.Round
        )

        // Screwdriver diagonal (\) forming an X
        drawLine(
            color = tint,
            start = Offset(5.5f * sx, 5.5f * sy),
            end = Offset(16.5f * sx, 16.5f * sy),
            strokeWidth = 1.9f * sx,
            cap = StrokeCap.Round
        )
        // Handle
        drawLine(
            color = tint,
            start = Offset(3.5f * sx, 3.5f * sy),
            end = Offset(6.3f * sx, 6.3f * sy),
            strokeWidth = 3.2f * sx,
            cap = StrokeCap.Round
        )
        // Tip
        drawLine(
            color = tint,
            start = Offset(16.5f * sx, 16.5f * sy),
            end = Offset(20f * sx, 20f * sy),
            strokeWidth = 1.9f * sx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(18.5f * sx, 20.5f * sy),
            end = Offset(20.5f * sx, 18.5f * sy),
            strokeWidth = 1.9f * sx,
            cap = StrokeCap.Round
        )
    }
}
