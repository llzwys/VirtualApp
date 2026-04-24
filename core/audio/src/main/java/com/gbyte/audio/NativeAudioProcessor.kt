package com.nextvm.core.audio

/**
 * JNI 桥接 — 原生 DSP 音频处理器
 *
 * 调用 C++ 实现的：
 *  - Phase Vocoder 变调算法
 *  - Schroeder 混响
 *  - 环形调制（机器人效果）
 */
class NativeAudioProcessor {

    private var nativeHandle: Long = 0L

    init {
        System.loadLibrary("nextvm_audio")
        nativeHandle = nativeCreate()
    }

    /**
     * 处理一帧音频
     *
     * @param input       原始 PCM 帧 (16-bit signed)
     * @param output      处理后 PCM 帧 (同长度)
     * @param pitchFactor 变调系数：1.0=原声，0.7=男声，1.5=女声/童声
     * @param roomSize    混响房间大小 0.0~1.0
     * @param reverbWet   混响湿量 0.0~1.0
     * @param robotCarrier 机器人效果载波频率 Hz，0=关闭
     * @param sampleRate  采样率
     */
    fun process(
        input: ShortArray,
        output: ShortArray,
        pitchFactor: Float = 1.0f,
        roomSize: Float = 0.3f,
        reverbWet: Float = 0.0f,
        robotCarrier: Float = 0.0f,
        sampleRate: Float = 44100f
    ) {
        require(input.size == output.size) { "Input and output must have same size" }
        nativeProcess(
            nativeHandle, input, output, input.size,
            pitchFactor, roomSize, reverbWet, robotCarrier, sampleRate
        )
    }

    fun release() {
        if (nativeHandle != 0L) {
            nativeDestroy(nativeHandle)
            nativeHandle = 0L
        }
    }

    protected fun finalize() { release() }

    // JNI 声明
    private external fun nativeCreate(): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeProcess(
        handle: Long,
        input: ShortArray,
        output: ShortArray,
        frameSize: Int,
        pitchFactor: Float,
        roomSize: Float,
        reverbWet: Float,
        robotCarrier: Float,
        sampleRate: Float
    )
}
