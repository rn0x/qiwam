package me.rn0x.qiwam.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import me.rn0x.qiwam.ui.theme.QiwamColors

/** رابط أصل التطبيق للصور المضمّنة في assets (تعمل دون إنترنت). */
fun trainingAssetModel(path: String): String = "file:///android_asset/$path"

fun parseHexColor(hex: String, fallback: Color = Color(0xFF0E8F72)): Color = runCatching {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLong(16)
    when (clean.length) {
        6 -> Color(0xFF000000 or value)
        8 -> Color(value)
        else -> fallback
    }
}.getOrDefault(fallback)

/** صورة تدريب مضمّنة (تمرين/عضلة/معدّة) مع خلفية ناعمة وزوايا مستديرة. */
@Composable
fun TrainingImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 18.dp,
    contentScale: ContentScale = ContentScale.Crop,
    background: Color = QiwamColors.extra.softSurface
) {
    val shape = RoundedCornerShape(corner)
    Box(modifier = modifier.clip(shape).background(background), contentAlignment = Alignment.Center) {
        if (path.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(trainingAssetModel(path))
                    .crossfade(220)
                    .build(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), modifier = Modifier.size(32.dp))
        }
    }
}

/**
 * صورة تمرين متحركة: تتناوب بين إطاري البداية والنهاية (صورتان حقيقيتان من المصدر)
 * بتلاشٍ ناعم مع نقاط مؤشرة صغيرة. ثابتة إذا كانت الصورة واحدة.
 */
@Composable
fun AnimatedExerciseImage(
    images: List<String>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
    aspectRatio: Float = 1.35f,
    background: Color = QiwamColors.extra.softSurface,
    showDots: Boolean = true
) {
    val list = remember(images) { images.filter { it.isNotBlank() } }
    var frame by remember(list) { mutableIntStateOf(0) }
    LaunchedEffect(list) {
        if (list.size > 1) {
            while (true) {
                delay(1150)
                frame = (frame + 1) % list.size
            }
        }
    }
    val shape = RoundedCornerShape(corner)
    Box(modifier = modifier.clip(shape).aspectRatio(aspectRatio).background(background)) {
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.FitnessCenter, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), modifier = Modifier.size(36.dp))
            }
        } else {
            Crossfade(targetState = frame.coerceIn(0, list.lastIndex), animationSpec = tween(450), label = "exerciseFrame") { f ->
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(trainingAssetModel(list[f.coerceIn(0, list.lastIndex)]))
                        .crossfade(160)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (showDots && list.size > 1) {
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                list.indices.forEach { i ->
                    Box(
                        Modifier.size(width = if (i == frame) 16.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(if (i == frame) QiwamColors.extra.lime else Color.White.copy(alpha = 0.75f))
                    )
                }
            }
        }
    }
}

/** شارة صغيرة ملوّنة (نص + أيقونة) للاستخدام فوق الصور أو داخل البطاقات. */
@Composable
fun AccentBadge(
    text: String,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, style = MaterialTheme.typography.labelSmall, color = contentColor,
            fontWeight = FontWeight.Bold, maxLines = maxLines, overflow = TextOverflow.Ellipsis
        )
    }
}

/** خلفية متدرجة للبطاقات المميزة. */
fun heroBrush(start: Color, end: Color): Brush = Brush.linearGradient(listOf(start, end))

/** شريط علوي ملوّن صغير (Hero) مع محتوى. */
@Composable
fun TrainingHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val extra = QiwamColors.extra
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(heroBrush(extra.heroStart, extra.heroEnd))
    ) { content() }
}

/** فواصل صغيرة للتفريق بين مجموعات البطاقات. */
@Composable
fun TrainingSpacer(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = 2.dp))
}
