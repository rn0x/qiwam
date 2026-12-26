package me.rn0x.qiwam.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rn0x.qiwam.ai.CoachAgent
import me.rn0x.qiwam.domain.model.ChatMessage
import me.rn0x.qiwam.ui.QiwamViewModel
import me.rn0x.qiwam.ui.components.IconBadge
import me.rn0x.qiwam.ui.components.PillChip
import me.rn0x.qiwam.ui.components.QiwamCard
import me.rn0x.qiwam.ui.components.QiwamTextField
import me.rn0x.qiwam.ui.components.QiwamTopBar
import me.rn0x.qiwam.ui.theme.QiwamColors

private val quickSuggestions = listOf(
    "لخّص يومي", "اقترح وجبة", "برنامج 4 أيام", "تمارين الصدر",
    "كم بروتين أحتاج؟", "كم سعرة في كبسة؟", "تمرين منزلي بدون أدوات",
    "أول يوم في النادي", "وش يعني RPE؟", "كم أشرب ماء؟", "حفّزني", "نصائح للنوم"
)

private fun agentIcon(agent: CoachAgent): ImageVector = when (agent) {
    CoachAgent.NUTRITION -> Icons.Rounded.Restaurant
    CoachAgent.WORKOUT -> Icons.Rounded.FitnessCenter
    CoachAgent.WELLNESS -> Icons.Rounded.Spa
    CoachAgent.GENERAL -> Icons.Rounded.Psychology
}

@Composable
private fun agentColor(agent: CoachAgent): Color {
    val extra = QiwamColors.extra
    return when (agent) {
        CoachAgent.NUTRITION -> extra.protein
        CoachAgent.WORKOUT -> extra.calorie
        CoachAgent.WELLNESS -> extra.water
        CoachAgent.GENERAL -> extra.fat
    }
}

private fun parseAgent(name: String): CoachAgent = CoachAgent.entries.firstOrNull { it.name == name } ?: CoachAgent.GENERAL

@Composable
fun CoachScreen(vm: QiwamViewModel, onBack: () -> Unit, onOpenSetup: () -> Unit = {}) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val typing by vm.coachTyping.collectAsStateWithLifecycle()
    val stage by vm.coachStage.collectAsStateWithLifecycle()
    val deep by vm.coachDeepThinking.collectAsStateWithLifecycle()
    val gemmaReady by vm.coachGemmaReady.collectAsStateWithLifecycle()
    val extra = QiwamColors.extra
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.refreshCoachStatus() }

    LaunchedEffect(chat.size, typing) {
        val target = chat.size + if (typing) 1 else 0
        if (target > 0) runCatching { listState.animateScrollToItem(target) }
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || typing) return
        vm.sendCoachMessage(clean)
        input = ""
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        QiwamTopBar(
            title = "المدرب الذكي",
            subtitle = if (gemmaReady) "Gemma 4 E2B محلي • بياناتك • دون إنترنت" else "وكلاء محليون • دون إنترنت",
            onBack = onBack,
            actions = {
                IconButton(onClick = { vm.clearCoachChat() }) {
                    Icon(Icons.Rounded.Refresh, "محادثة جديدة", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                QiwamCard(Modifier.fillMaxWidth(), containerColor = extra.softSurface, border = false, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconBadge(Icons.Rounded.Psychology, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface, size = 40.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("وكلاء قِوام المحليون", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (gemmaReady) "أجوبة أعمق مع Gemma 4 E2B + بياناتك الكاملة على جهازك فقط، بلا إنترنت."
                                    else "يقرأون بياناتك على جهازك فقط — بلا إنترنت وبلا إرسال لأي خادم.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        // حالة النموذج + وضع التفكير العميق
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val readyTint = Color(0xFF0E8F72)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = (if (gemmaReady) readyTint else extra.calorie).copy(alpha = 0.13f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (gemmaReady) readyTint else extra.calorie))
                                    Text(
                                        if (gemmaReady) "Gemma 4 E2B جاهز على جهازك" else "وضع الخبير المحلي",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (gemmaReady) readyTint else extra.calorie,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (deep && gemmaReady) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                onClick = { if (gemmaReady) vm.setCoachDeepThinking(!deep) },
                                enabled = gemmaReady
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        Icons.Rounded.Psychology, null, modifier = Modifier.size(13.dp),
                                        tint = if (deep && gemmaReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        if (deep) "تفكير عميق" else "رد سريع",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (deep && gemmaReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (!gemmaReady) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "لتفعيل الردود الأذكى والأعمق حمّل نموذج Gemma من إعداد الذكاء المحلي.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenSetup) { Text("فتح الإعداد", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CoachAgent.entries.forEach { agent ->
                                Surface(shape = RoundedCornerShape(50), color = agentColor(agent).copy(alpha = 0.13f)) {
                                    Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(agentIcon(agent), null, tint = agentColor(agent), modifier = Modifier.size(13.dp))
                                        Text(agent.label, style = MaterialTheme.typography.labelSmall, color = agentColor(agent), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            items(chat.size, key = { chat[it].id }) { index ->
                ChatBubble(chat[index])
            }
            if (typing) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extra.cardBorder)) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(stage.ifBlank { "المدرب يحلّل سؤالك…" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (gemmaReady) {
                                        Text("Gemma 4 E2B يعمل محلياً على جهازك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // اقتراحات سريعة
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickSuggestions.forEach { suggestion ->
                PillChip(suggestion, false, { send(suggestion) })
            }
        }

        // حقل الإدخال
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 74.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QiwamTextField(
                value = input, onValueChange = { input = it.take(500) },
                label = "اسأل عن تمرين، عضلة، وجبة، سعرة، برنامج…",
                modifier = Modifier.weight(1f), singleLine = false, minLines = 1
            )
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, onClick = { send(input) }, enabled = input.isNotBlank() && !typing) {
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    val extra = QiwamColors.extra
    val agent = parseAgent(message.agent)
    val accent = agentColor(agent)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
        if (isUser) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(max = 300.dp)
            ) {
                SelectionContainer {
                    Text(message.text, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        } else {
            Column(Modifier.widthIn(max = 330.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 4.dp)) {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(agentIcon(agent), null, tint = accent, modifier = Modifier.size(13.dp))
                    }
                    Text(agent.label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                }
                Surface(
                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                    color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extra.cardBorder)
                ) {
                    SelectionContainer {
                        Text(message.text, modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
