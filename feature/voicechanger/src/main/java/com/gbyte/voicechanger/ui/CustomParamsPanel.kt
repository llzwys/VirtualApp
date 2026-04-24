package com.gbyte.voicechanger.ui


import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nextvm.core.audio.CustomVoiceParams

/**
 * 自定义变声参数调节面板
 *
 * 包含：
 * - 音调 (Pitch)        0.5x ~ 2.0x
 * - 混响湿量 (Reverb)   0% ~ 100%
 * - 房间大小 (Room)     0% ~ 100%
 * - 机器人载波 (Robot)  0Hz ~ 200Hz
 * - 增益 (Gain)        -12dB ~ +12dB
 */
@Composable
fun CustomParamsPanel(
    params: CustomVoiceParams,
    visible: Boolean,
    onPitchChanged: (Float) -> Unit,
    onReverbChanged: (wet: Float, roomSize: Float) -> Unit,
    onRobotChanged: (Float) -> Unit,
    onGainChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter   = expandVertically(),
        exit    = shrinkVertically()
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    color = Color(0xFF1E1E2E),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text       = "自定义参数",
                fontSize   = 14.sp,
                fontWeight = FontWeight.Bold,
                color      = Color(0xFF9C93FF)
            )

            // ── 音调滑块 ──────────────────────────────────────────────────────
            ParamSlider(
                label     = "音调",
                value     = params.pitchFactor,
                valueRange = 0.5f..2.0f,
                displayValue = String.format("%.2fx", params.pitchFactor),
                accentColor  = Color(0xFF6C63FF),
                onValueChange = onPitchChanged
            )

            // ── 混响湿量滑块 ──────────────────────────────────────────────────
            ParamSlider(
                label     = "混响",
                value     = params.reverbWet,
                valueRange = 0f..1f,
                displayValue = "${(params.reverbWet * 100).toInt()}%",
                accentColor  = Color(0xFF63B3FF),
                onValueChange = { wet ->
                    onReverbChanged(wet, params.roomSize)
                }
            )

            // ── 房间大小滑块 ──────────────────────────────────────────────────
            ParamSlider(
                label     = "房间",
                value     = params.roomSize,
                valueRange = 0f..1f,
                displayValue = "${(params.roomSize * 100).toInt()}%",
                accentColor  = Color(0xFF63FFB3),
                onValueChange = { room ->
                    onReverbChanged(params.reverbWet, room)
                }
            )

            // ── 机器人载波滑块 ────────────────────────────────────────────────
            ParamSlider(
                label     = "机器人",
                value     = params.robotCarrier,
                valueRange = 0f..200f,
                displayValue = if (params.robotCarrier < 1f) "关闭"
                else "${params.robotCarrier.toInt()}Hz",
                accentColor  = Color(0xFFFF6363),
                onValueChange = onRobotChanged
            )

            // ── 增益滑块 ──────────────────────────────────────────────────────
            ParamSlider(
                label     = "增益",
                value     = params.gainDb,
                valueRange = -12f..12f,
                displayValue = String.format("%+.1fdB", params.gainDb),
                accentColor  = Color(0xFFFFD263),
                onValueChange = onGainChanged
            )
        }
    }
}

// ─── 通用参数滑块组件 ──────────────────────────────────────────────────────────

@Composable
private fun ParamSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text     = label,
                fontSize = 12.sp,
                color    = Color(0xFF9999BB)
            )
            Text(
                text       = displayValue,
                fontSize   = 12.sp,
                fontWeight = FontWeight.Medium,
                color      = accentColor
            )
        }
        Slider(
            value         = value,
            onValueChange = onValueChange,
            valueRange    = valueRange,
            colors        = SliderDefaults.colors(
                thumbColor          = accentColor,
                activeTrackColor    = accentColor,
                inactiveTrackColor  = Color(0xFF3D3D5C)
            )
        )
    }
}
