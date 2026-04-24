package com.gbyte.voicechanger.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * 实时音频波形可视化组件
 *
 * @param level      音量电平 0.0~1.0
 * @param barCount   频谱柱数量
 * @param activeColor 激活颜色
 * @param inactiveColor 非激活颜色
 * @param isActive   是否在激活（运行）状态
 */
@Composable
fun WaveformVisualizer(
    level: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 32,
    activeColor: Color = Color(0xFF6C63FF),
    inactiveColor: Color = Color(0xFF3D3D5C),
    isActive: Boolean = true
) {
    val animatedLevel by animateFloatAsState(
        targetValue = if (isActive) level else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "waveform_level"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(80.dp)
    ) {
        val canvasWidth  = size.width
        val canvasHeight = size.height
        val barWidth     = canvasWidth / (barCount * 2f)
        val centerY      = canvasHeight / 2f

        for (i in 0 until barCount) {
            // 利用正弦函数制造波浪形态
            val sinVal  = sin(i.toDouble() * Math.PI / barCount).toFloat()
            val barH    = (animatedLevel * sinVal * canvasHeight * 0.9f)
                .coerceAtLeast(4f)

            val x = i * (barWidth * 2f) + barWidth
            val color = if (isActive && level > 0.01f) activeColor else inactiveColor

            // 绘制上下对称的频谱柱
            drawLine(
                color     = color.copy(alpha = 0.3f + sinVal * 0.7f),
                start     = Offset(x, centerY - barH),
                end       = Offset(x, centerY + barH),
                strokeWidth = barWidth * 0.7f,
                cap       = StrokeCap.Round
            )
        }
    }
}
