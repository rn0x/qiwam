package me.rn0x.qiwam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.StarRate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** نصوص نافذة تأكيد الخروج وزر التقييم — مصدر واحد للواجهة والاختبارات. */
object ExitDialogCopy {
    const val TITLE = "هل تريد الخروج؟"
    const val TAGLINE = "رأيك يهمّنا… تقييمك يساعدنا على جعل التطبيق أفضل"
    const val RATE = "تقييم التطبيق"
    const val EXIT = "خروج"
    const val RATE_FAILED = "تعذّر فتح متجر جوجل بلاي — تحقّق من وجود المتجر على جهازك"
}

/**
 * نافذة «هل تريد الخروج؟» — تظهر عند آخر زر رجوع (جذر التطبيق) قبل الخروج:
 * شعار قِوام + عبارة تحفيزية للتقييم + زر «تقييم التطبيق» (يفتح صفحة التطبيق في متجر Play)
 * + زر «خروج». الإغلاق باللمس خارج البطاقة أو بزر الرجوع يلغي الخروج ويُبقي التطبيق مفتوحاً.
 */
@Composable
fun ExitConfirmDialog(
    onDismiss: () -> Unit,
    onRate: () -> Unit,
    onExit: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        QiwamCard(
            modifier = Modifier.fillMaxWidth(0.86f),
            containerColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 24.dp),
            shape = RoundedCornerShape(30.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(96.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    QiwamLogo(size = 78.dp)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    ExitDialogCopy.TITLE,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    ExitDialogCopy.TAGLINE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    ExitDialogCopy.RATE,
                    onClick = onRate,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.StarRate
                )
                SecondaryButton(
                    ExitDialogCopy.EXIT,
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.AutoMirrored.Rounded.Logout
                )
            }
        }
    }
}
