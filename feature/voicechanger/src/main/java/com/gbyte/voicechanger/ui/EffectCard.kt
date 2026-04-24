package com.gbyte.voicechanger.ui



import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbyte.audio.VoiceEffect

/**
 * 变声效果选择卡片
 */
@Composable
fun EffectCard(
    effect: VoiceEffect,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected)
            Color(0xFF6C63FF)
        else
            Color(0xFF2A2A3E),
        animationSpec = tween(200),
        label = "card_bg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isSelected)
            Color(0xFF9C93FF)
        else
            Color.Transparent,
        animationSpec = tween(200),
        label = "card_border"
    )

    Box(
        modifier = modifier
            .size(width = 80.dp, height = 90.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 效果图标 Emoji
            Text(
                text     = effectEmoji(effect),
                fontSize = 28.sp
            )
            Text(
                text      = effect.displayName,
                fontSize  = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color     = if (isSelected) Color.White else Color(0xFF9999BB),
                textAlign = TextAlign.Center,
                maxLines  = 1
            )
        }
    }
}

private fun effectEmoji(effect: VoiceEffect) = when (effect) {
    VoiceEffect.ORIGINAL    -> "🎤"
    VoiceEffect.MALE_DEEP   -> "👨"
    VoiceEffect.FEMALE_HIGH -> "👩"
    VoiceEffect.CHILD       -> "👶"
    VoiceEffect.ROBOT       -> "🤖"
    VoiceEffect.MONSTER     -> "👹"
    VoiceEffect.ALIEN       -> "👽"
    VoiceEffect.ELDER       -> "🧓"
    VoiceEffect.CUSTOM      -> "🎛️"
}
