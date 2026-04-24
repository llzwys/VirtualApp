package com.nextvm.core.audio

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 变声引擎核心
 *
 * 整合：
 * - AudioCaptureSession  麦克风采集
 * - NativeAudioProcessor DSP变声处理
 * - AudioPlaybackSession 音频输出
 * - BluetoothScoManager  蓝牙SCO路由
 *
 * 数据流：
 * 麦克风 → CaptureSession → NativeProcessor → PlaybackSession → 系统通话
 */
@Singleton
class VoiceChangerEngine @Inject constructor(
    private val captureSession: AudioCaptureSession,
    private val playbackSession: AudioPlaybackSession,
    private val bluetoothScoManager: BluetoothScoManager
) {

    companion object {
        private const val TAG = "VoiceChangerEngine"
    }

    private val engineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // 原生处理器（懒加载）
    private var nativeProcessor: NativeAudioProcessor? = null

    // 当前效果
    private var currentEffect: VoiceEffect = VoiceEffect.ORIGINAL
    private var customParams: CustomVoiceParams = CustomVoiceParams()

    // 引擎状态
    sealed class EngineState {
        object Idle : EngineState()
        object Starting : EngineState()
        object Running : EngineState()
        data class Error(val message: String) : EngineState()
    }

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    val state: StateFlow<EngineState> = _state.asStateFlow()

    // 实时音量电平（用于UI波形显示）
    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private val _outputLevel = MutableStateFlow(0f)
    val outputLevel: StateFlow<Float> = _outputLevel.asStateFlow()

    /**
     * 启动变声引擎
     *
     * @param context   应用上下文
     * @param effect    初始效果
     */
    fun start(context: Context, effect: VoiceEffect = VoiceEffect.ORIGINAL): Boolean {
        if (_state.value is EngineState.Running) {
            Timber.tag(TAG).w("引擎已在运行")
            return true
        }

        _state.value = EngineState.Starting
        currentEffect = effect

        // 初始化原生处理器
        nativeProcessor = NativeAudioProcessor()

        // 激活蓝牙SCO路由
        bluetoothScoManager.activate(context)
        bluetoothScoManager.onScoStateChanged = { connected ->
            if (connected) {
                startAudioPipeline()
            } else {
                if (_state.value is EngineState.Running) {
                    Timber.tag(TAG).w("SCO断开，变声中断")
                    _state.value = EngineState.Error("音频路由断开，请重试")
                }
            }
        }

        // 如果SCO已激活直接启动（退回模式）
        if (bluetoothScoManager.isActive) {
            startAudioPipeline()
        }

        return true
    }

    /**
     * 启动音频处理管线
     */
    private fun startAudioPipeline() {
        engineScope.launch {
            // 启动回放
            val playbackOk = playbackSession.start(AudioCaptureSession.SAMPLE_RATE)
            if (!playbackOk) {
                _state.value = EngineState.Error("音频输出初始化失败")
                return@launch
            }

            // 设置帧处理回调
            captureSession.onFrameCaptured = { inputFrame ->
                processFrame(inputFrame)
            }

            captureSession.onError = { error ->
                _state.value = EngineState.Error(error)
                Timber.tag(TAG).e("采集错误: $error")
            }

            // 启动采集
            val captureOk = captureSession.start()
            if (!captureOk) {
                _state.value = EngineState.Error("麦克风启动失败")
                return@launch
            }

            _state.value = EngineState.Running
            Timber.tag(TAG).i("变声引擎已启动，效果: ${currentEffect.displayName}")
        }
    }

    /**
     * 处理单帧音频数据
     * 在采集线程中高频调用，必须低延迟
     */
    private fun processFrame(inputFrame: ShortArray) {
        val processor = nativeProcessor ?: return
        val outputFrame = ShortArray(inputFrame.size)

        // 获取当前效果参数
        val params = when (currentEffect) {
            VoiceEffect.CUSTOM -> customParams
            else -> CustomVoiceParams(
                pitchFactor  = currentEffect.pitchFactor,
                reverbWet    = currentEffect.reverbWet,
                roomSize     = currentEffect.roomSize,
                robotCarrier = currentEffect.robotCarrier,
                gainDb       = currentEffect.gainDb
            )
        }

        // DSP处理
        processor.process(
            input        = inputFrame,
            output       = outputFrame,
            pitchFactor  = params.pitchFactor,
            roomSize     = params.roomSize,
            reverbWet    = params.reverbWet,
            robotCarrier = params.robotCarrier,
            sampleRate   = AudioCaptureSession.SAMPLE_RATE.toFloat()
        )

        // 应用线性增益
        if (params.gainLinear != 1.0f) {
            for (i in outputFrame.indices) {
                val v = outputFrame[i] * params.gainLinear
                outputFrame[i] = v.coerceIn(-32768f, 32767f).toInt().toShort()
            }
        }

        // 写入回放
        playbackSession.write(outputFrame)

        // 更新音量电平（异步，不阻塞音频线程）
        engineScope.launch {
            _inputLevel.value  = calculateLevel(inputFrame)
            _outputLevel.value = calculateLevel(outputFrame)
        }
    }

    /**
     * 切换变声效果（运行时热切换，无需重启）
     */
    fun setEffect(effect: VoiceEffect) {
        currentEffect = effect
        Timber.tag(TAG).d("效果切换: ${effect.displayName}")
    }

    /**
     * 设置自定义变声参数（CUSTOM模式）
     */
    fun setCustomParams(params: CustomVoiceParams) {
        customParams = params
        if (currentEffect != VoiceEffect.CUSTOM) {
            currentEffect = VoiceEffect.CUSTOM
        }
    }

    /**
     * 停止变声引擎
     */
    fun stop(context: Context) {
        captureSession.stop()
        playbackSession.stop()
        bluetoothScoManager.deactivate(context)
        nativeProcessor?.release()
        nativeProcessor = null
        _state.value = EngineState.Idle
        _inputLevel.value  = 0f
        _outputLevel.value = 0f
        Timber.tag(TAG).i("变声引擎已停止")
    }

    /**
     * 完全释放引擎资源
     */
    fun release(context: Context) {
        stop(context)
        engineScope.cancel()
    }

    /**
     * 计算 RMS 音量电平 0.0~1.0
     */
    private fun calculateLevel(samples: ShortArray): Float {
        if (samples.isEmpty()) return 0f
        var sum = 0.0
        for (s in samples) sum += (s * s).toDouble()
        val rms = Math.sqrt(sum / samples.size)
        return (rms / 32768.0).toFloat().coerceIn(0f, 1f)
    }
}
