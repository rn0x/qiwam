package me.rn0x.qiwam.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dining
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import me.rn0x.qiwam.core.brand.QiwamMarkRenderer
import me.rn0x.qiwam.core.util.Fmt
import me.rn0x.qiwam.core.util.ShareUtils
import me.rn0x.qiwam.ui.theme.QiwamColors
import java.io.File
import kotlin.math.max

// ================= الأيقونات =================
fun qiwamIcon(key: String): ImageVector = when (key) {
    "restaurant" -> Icons.Rounded.Restaurant
    "restaurant_menu" -> Icons.Rounded.RestaurantMenu
    "dining" -> Icons.Rounded.Dining
    "water_drop" -> Icons.Rounded.WaterDrop
    "local_drink" -> Icons.Rounded.LocalDrink
    "directions_walk" -> Icons.Rounded.DirectionsWalk
    "hiking" -> Icons.Rounded.Hiking
    "fitness_center" -> Icons.Rounded.FitnessCenter
    "sports_gymnastics" -> Icons.Rounded.SportsGymnastics
    "monitor_weight" -> Icons.Rounded.MonitorWeight
    "straighten" -> Icons.Rounded.Straighten
    "local_fire_department" -> Icons.Rounded.LocalFireDepartment
    "whatshot" -> Icons.Rounded.Whatshot
    "auto_awesome" -> Icons.Rounded.RestaurantMenu
    "psychology" -> Icons.Rounded.Psychology
    "photo_camera" -> Icons.Rounded.PhotoCamera
    "description" -> Icons.Rounded.Description
    else -> Icons.Rounded.RestaurantMenu
}

// ================= الشعار =================
/**
 * شعار «قِوام» 3.0 — بلاطة زمردية متدرجة بلمسات قطرية ناعمة، تتوسّطها علامة بيضاء
 * انسيابية بروح «ق» العربية (حلقة مفتوحة وذيل منساب) مع نقطتين ليمونيتين متدرجتين
 * وورقة ليمونية بعرق داكن (نمو وحيوية).
 * جميع الإحداثيات على شبكة 1024×1024 مطابقة لـ docs/brand/logo.svg،
 * والرسم يتم عبر QiwamMarkRenderer (المسار نفسه المستخدم في PDF وبطاقات المشاركة).
 */
@Composable
fun QiwamLogo(modifier: Modifier = Modifier, size: Dp = 64.dp, withBackground: Boolean = true) {
    Canvas(modifier = modifier.size(size)) {
        val side = this.size.minDimension
        drawIntoCanvas { canvas ->
            QiwamMarkRenderer.draw(canvas.nativeCanvas, 0f, 0f, side, withBackground)
        }
    }
}

@Composable
fun QiwamWordmark(modifier: Modifier = Modifier, logoSize: Dp = 44.dp, textColor: Color = MaterialTheme.colorScheme.onBackground, subtitle: Boolean = true) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QiwamLogo(size = logoSize)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("قِوام", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = textColor)
            if (subtitle) Text("QIWAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ================= البطاقات =================
@Composable
fun QiwamCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    border: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit
) {
    val base = modifier
        .clip(shape)
        .background(containerColor)
        .then(if (border) Modifier.border(1.dp, QiwamColors.extra.cardBorder, shape) else Modifier)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    Box(base) {
        Box(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionText != null && onAction != null) {
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f), onClick = onAction) {
                Text(actionText, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, background: Color, modifier: Modifier = Modifier, size: Dp = 44.dp, iconSize: Dp = 23.dp) {
    Box(modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

// ================= الأزرار =================
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false,
    container: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 54.dp),
        enabled = enabled && !loading,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = contentColor, disabledContainerColor = container.copy(alpha = 0.35f), disabledContentColor = contentColor.copy(alpha = 0.7f)),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = contentColor, strokeWidth = 2.5.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, contentColor: Color = MaterialTheme.colorScheme.primary) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, contentColor.copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PillChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: ImageVector? = null) {
    val primary = MaterialTheme.colorScheme.primary
    val bg = if (selected) primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier, shape = RoundedCornerShape(50), color = bg, onClick = onClick,
        border = BorderStroke(1.dp, if (selected) primary else QiwamColors.extra.cardBorder)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (leading != null) Icon(leading, null, tint = fg, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        }
    }
}

// ================= الحقول =================
@Composable
fun QiwamTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    suffix: String? = null,
    enabled: Boolean = true,
    minLines: Int = 1,
    leadingIcon: ImageVector? = null
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = modifier, enabled = enabled,
        singleLine = singleLine, minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        suffix = suffix?.let { { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        leadingIcon = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), modifier = Modifier.size(20.dp)) } },
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = QiwamColors.extra.cardBorder,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

// ================= الأشرطة والرسوم =================
@Composable
fun RingProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.16f),
    strokeWidth: Dp = 12.dp,
    content: @Composable () -> Unit = {}
) {
    val animated by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), animationSpec = tween(700), label = "ring")
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (animated > 0.002f) {
                drawArc(color, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

@Composable
fun MacroBar(label: String, value: Double, target: Int, color: Color, unit: String = "غ", modifier: Modifier = Modifier) {
    val progress = if (target <= 0) 0f else (value / target).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${value.toInt()} / $target $unit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))) {
            Box(Modifier.fillMaxWidth(progress.coerceAtLeast(if (value > 0) 0.03f else 0f)).height(8.dp).clip(RoundedCornerShape(50)).background(color))
        }
    }
}

@Composable
fun MiniLineChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    target: Float? = null,
    showDots: Boolean = true
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val all = if (target != null) values + target else values
        val minV = (all.minOrNull() ?: 0f) - 1f
        val maxV = (all.maxOrNull() ?: 1f) + 1f
        val span = (maxV - minV).coerceAtLeast(0.1f)
        val w = size.width
        val h = size.height
        fun yOf(v: Float) = h - ((v - minV) / span * h)
        if (target != null) {
            val ty = yOf(target)
            drawLine(color.copy(alpha = 0.35f), Offset(0f, ty), Offset(w, ty), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        }
        if (values.size == 1) {
            drawCircle(color, radius = 6.dp.toPx(), center = Offset(w / 2f, yOf(values[0])))
            return@Canvas
        }
        val stepX = w / (values.size - 1)
        val pts = values.mapIndexed { i, v -> Offset(i * stepX, yOf(v)) }
        val fill = Path().apply {
            moveTo(pts.first().x, h)
            pts.forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, h)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.02f))))
        val path = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
        if (showDots) {
            pts.forEach { p ->
                drawCircle(Color.White, radius = 5.dp.toPx(), center = p)
                drawCircle(color, radius = 3.2.dp.toPx(), center = p)
            }
        }
    }
}

@Composable
fun MiniBarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    target: Float? = null
) {
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            if (values.isEmpty()) return@Canvas
            val maxV = max(values.maxOrNull() ?: 1f, target ?: 0f).coerceAtLeast(1f) * 1.15f
            val w = size.width
            val h = size.height
            val labelSpace = 4.dp.toPx()
            val chartH = h - labelSpace
            // خطوط إرشادية
            for (i in 1..3) {
                val y = chartH * (1f - i / 3f)
                drawLine(textColor.copy(alpha = 0.12f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            if (target != null) {
                val ty = chartH * (1f - target / maxV)
                drawLine(color.copy(alpha = 0.55f), Offset(0f, ty), Offset(w, ty), strokeWidth = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
            val n = values.size
            val slot = w / n
            val barW = (slot * 0.46f).coerceAtMost(30.dp.toPx())
            values.forEachIndexed { i, v ->
                val cx = w - slot * i - slot / 2f
                val bh = (v / maxV * chartH).coerceAtLeast(if (v > 0f) 4.dp.toPx() else 2.dp.toPx())
                drawRoundRect(
                    color = if (v <= 0f) color.copy(alpha = 0.15f) else color,
                    topLeft = Offset(cx - barW / 2f, chartH - bh), size = Size(barW, bh),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            // نعرض التسميات من اليمين لليسار (RTL) لتطابق ترتيب الأعمدة
            labels.forEach { label ->
                Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = textColor, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

// ================= عناصر مساعدة =================
@Composable
fun QiwamTopBar(title: String, modifier: Modifier = Modifier, subtitle: String? = null, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = MaterialTheme.colorScheme.onBackground) }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), size = 68.dp, iconSize = 32.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(actionLabel, onAction)
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) IconBadge(icon, iconTint, iconTint.copy(alpha = 0.13f), size = 40.dp, iconSize = 21.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) trailing()
        Switch(
            checked = checked, onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary, checkedThumbColor = Color.White, uncheckedThumbColor = MaterialTheme.colorScheme.outline)
        )
    }
}

@Composable
fun InfoBanner(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.Info, container: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(container).padding(14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = contentColor, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = contentColor, modifier = Modifier.weight(1f))
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = MaterialTheme.colorScheme.primary, sub: String? = null) {
    QiwamCard(modifier = modifier, contentPadding = PaddingValues(14.dp), shape = RoundedCornerShape(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun LoadingScreen(text: String = "جارٍ التحميل…") {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SharePreviewDialog(file: File, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val mime = if (file.extension.equals("jpg", true) || file.extension.equals("jpeg", true)) "image/jpeg" else "image/png"
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        QiwamCard(modifier = Modifier.fillMaxWidth(0.94f), containerColor = MaterialTheme.colorScheme.surface, contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "إغلاق") }
                }
                AsyncImage(
                    model = file, contentDescription = "صورة المشاركة", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 430.dp).clip(RoundedCornerShape(20.dp))
                )
                Text(
                    "المعاينة مصغّرة — الصورة التي ستُشارك بكامل دقتها.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("إغلاق", onDismiss, Modifier.weight(1f))
                    PrimaryButton("مشاركة", { ShareUtils.shareFile(context, file, mime, "شارك من قِوام") }, Modifier.weight(1f), icon = Icons.Rounded.Share)
                }
            }
        }
    }
}

/** قيم افتراضية لبطاقات الإحصاء الصغيرة */
val CompactCardPadding = PaddingValues(14.dp)

/** الحشوة السفلية الموحّدة لكل القوائم: تُبقي آخر عنصر واضحاً فوق شريط التنقل الثابت (68dp) مع هامش مريح وأزرار النظام. */
@Composable
fun BottomNavPadding(): Dp = 92.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
