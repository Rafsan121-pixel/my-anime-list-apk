package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.WatchStatus
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VoidBlack

@Composable
fun CoverArtPoster(
  title: String,
  tintHex: Long,
  styleIndex: Int,
  posterUri: String = "",
  modifier: Modifier = Modifier,
) {
  val baseTint = Color(tintHex)
  val initials =
    title
      .trim()
      .split(" ")
      .filter { it.isNotEmpty() }
      .take(2)
      .joinToString("") { it.first().uppercase() }
      .ifEmpty { "AN" }

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .background(
          Brush.linearGradient(
            colors = listOf(baseTint.copy(alpha = 0.85f), Color(0xFF140B24), VoidBlack)
          )
        )
        .border(1.dp, baseTint.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val accent = SoftLavender.copy(alpha = 0.25f)
      val bright = Color.White.copy(alpha = 0.14f)

      when (styleIndex % 6) {
        0 -> {
          drawCircle(
            color = accent,
            radius = w * 0.45f,
            center = Offset(w * 0.8f, h * 0.2f),
            style = Stroke(width = 2.5f),
          )
          drawCircle(
            color = bright,
            radius = w * 0.24f,
            center = Offset(w * 0.2f, h * 0.82f),
          )
        }
        1 -> {
          drawLine(
            color = accent,
            start = Offset(0f, h * 0.85f),
            end = Offset(w, h * 0.15f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = bright,
            start = Offset(w * 0.15f, h),
            end = Offset(w, h * 0.35f),
            strokeWidth = 1.5f,
          )
        }
        2 -> {
          for (i in 1..3) {
            drawCircle(
              color = accent.copy(alpha = 0.28f / i),
              radius = w * (0.18f * i),
              center = Offset(w * 0.5f, h * 0.5f),
              style = Stroke(width = 2f),
            )
          }
        }
        3 -> {
          val path =
            Path().apply {
              moveTo(w * 0.15f, h * 0.85f)
              lineTo(w * 0.5f, h * 0.12f)
              lineTo(w * 0.85f, h * 0.85f)
              close()
            }
          drawPath(path = path, color = accent, style = Stroke(width = 2.2f))
        }
        4 -> {
          drawLine(
            color = accent,
            start = Offset(w * 0.2f, 0f),
            end = Offset(w * 0.2f, h),
            strokeWidth = 2f,
          )
          drawLine(
            color = bright,
            start = Offset(0f, h * 0.65f),
            end = Offset(w, h * 0.65f),
            strokeWidth = 2f,
          )
        }
        else -> {
          drawRect(
            color = accent,
            topLeft = Offset(w * 0.18f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.64f),
            style = Stroke(width = 2f),
          )
        }
      }
    }

    Text(
      text = initials,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = FrostWhite,
    )

    if (posterUri.isNotBlank()) {
      val context = LocalContext.current
      AsyncImage(
        model =
          ImageRequest.Builder(context)
            .data(posterUri)
            .crossfade(true)
            .build(),
        contentDescription = "$title official poster",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
      )
    }
  }
}

@Composable
fun GlowingProgressBar(
  progressFraction: Float,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = progressFraction.coerceIn(0f, 1f),
      animationSpec = spring(stiffness = 380f),
      label = "progress_bar",
    )

  Box(
    modifier =
      modifier
        .height(7.dp)
        .clip(RoundedCornerShape(99.dp))
        .background(VoidBlack.copy(alpha = 0.7f))
        .border(0.6.dp, PlumBorder.copy(alpha = 0.6f), RoundedCornerShape(99.dp))
  ) {
    if (animatedProgress > 0f) {
      Box(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth(animatedProgress)
            .clip(RoundedCornerShape(99.dp))
            .background(
              Brush.horizontalGradient(
                colors = listOf(accentColor.copy(alpha = 0.75f), accentColor, SoftLavender)
              )
            )
      )
    }
  }
}

@Composable
fun StatusPill(
  status: WatchStatus,
  label: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(99.dp),
    color = status.accentColor.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, status.accentColor.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier.size(6.dp).clip(CircleShape).background(status.accentColor)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = status.accentColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun RatingChip(
  ratingText: String,
  isRated: Boolean,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = if (isRated) accentColor.copy(alpha = 0.16f) else PlumSurfaceElevated,
    border =
      BorderStroke(
        1.dp,
        if (isRated) accentColor.copy(alpha = 0.55f) else PlumBorder.copy(alpha = 0.5f),
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Star,
        contentDescription = null,
        tint = if (isRated) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = ratingText,
        style = MaterialTheme.typography.labelMedium,
        color = if (isRated) FrostWhite else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
