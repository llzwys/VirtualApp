package com.nextvm.core.audio


import androidx.annotation.StringRes

/**
 * 变声效果枚举
 * pitchFactor: 变调系数
 * reverbWet:   混响湿量
 * roomSize:    混响房间大小
 * robotCarrier:机器人载波频率(Hz), 0=关闭
 * formantShift:共振峰偏移(音色)
 */
enum class VoiceEffect(
    val displayName: String,
    val pitchFactor: Float,
    val reverbWet: Float,
    val roomSize: Float,
    val robotCarrier: Float,
    val gainDb: Float
) {
    ORIGINAL(
        displayName    = "原声",
        pitchFactor    = 1.0f,
        reverbWet      = 0.0f,
        roomSize       = 0.0f,
        robotCarrier   = 0.0f,
        gainDb         = 0.0f
    ),
    MALE_DEEP(
        displayName    = "低沉男声",
        pitchFactor    = 0.72f,
        reverbWet      = 0.15f,
        roomSize       = 0.4f,
        robotCarrier   = 0.0f,
        gainDb         = 2.0f
    ),
    FEMALE_HIGH(
        displayName    = "清甜女声",
        pitchFactor    = 1.45f,
        reverbWet      = 0.1f,
        roomSize       = 0.2f,
        robotCarrier   = 0.0f,
        gainDb         = 0.0f
    ),
    CHILD(
        displayName    = "童声",
        pitchFactor    = 1.75f,
        reverbWet      = 0.05f,
        roomSize       = 0.1f,
        robotCarrier   = 0.0f,
        gainDb         = -1.0f
    ),
    ROBOT(
        displayName    = "机器人",
        pitchFactor    = 1.0f,
        reverbWet      = 0.3f,
        roomSize       = 0.6f,
        robotCarrier   = 80.0f,
        gainDb         = 0.0f
    ),
    MONSTER(
        displayName    = "怪兽",
        pitchFactor    = 0.55f,
        reverbWet      = 0.4f,
        roomSize       = 0.8f,
        robotCarrier   = 40.0f,
        gainDb         = 3.0f
    ),
    ALIEN(
        displayName    = "外星人",
        pitchFactor    = 1.3f,
        reverbWet      = 0.5f,
        roomSize       = 0.9f,
        robotCarrier   = 120.0f,
        gainDb         = 0.0f
    ),
    ELDER(
        displayName    = "老人",
        pitchFactor    = 0.85f,
        reverbWet      = 0.2f,
        roomSize       = 0.3f,
        robotCarrier   = 0.0f,
        gainDb         = -2.0f
    ),
    CUSTOM(
        displayName    = "自定义",
        pitchFactor    = 1.0f,
        reverbWet      = 0.0f,
        roomSize       = 0.0f,
        robotCarrier   = 0.0f,
        gainDb         = 0.0f
    )
}

/**
 * 自定义变声参数（用于 CUSTOM 效果）
 */
data class CustomVoiceParams(
    val pitchFactor: Float  = 1.0f,   // 0.5 ~ 2.0
    val reverbWet: Float    = 0.0f,   // 0.0 ~ 1.0
    val roomSize: Float     = 0.3f,   // 0.0 ~ 1.0
    val robotCarrier: Float = 0.0f,   // 0 ~ 200 Hz
    val gainDb: Float       = 0.0f    // -12 ~ +12 dB
) {
    /** 将 gainDb 转换为线性增益系数 */
    val gainLinear: Float get() = Math.pow(10.0, gainDb / 20.0).toFloat()
}
