package com.nextvm.core.audio


import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import timber.log.Timber
import javax.inject.Inject

/**
 * 麦克风音频捕获会话
 *
 * 功能：
 * - 从麦克风采集 PCM 16bit 数据
 * - 自动启用 AEC（回声消除）
 * - 自动启用 NS（噪声抑制）
 * - 自动启用 AGC（自动增益控制）
 * - 提供逐帧回调
 */
class AudioCaptureSession @Inject constructor() {

    companion object {
        private const val TAG = "AudioCapture"
        const val SAMPLE_RATE    = 44100
        const val CHANNEL_IN     = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING       = AudioFormat.ENCODING_PCM_16BIT
        const val FRAME_SIZE     = 1024   // 每帧样本数
    }

    private var audioRecord: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private var isCapturing = false
    private var captureThread: Thread? = null

    /** 每帧原始 PCM 数据回调 */
    var onFrameCaptured: ((ShortArray) -> Unit)? = null

    /** 错误回调 */
    var onError: ((String) -> Unit)? = null

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (isCapturing) return true

        val minBufSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, CHANNEL_IN, ENCODING
        )
        if (minBufSize == AudioRecord.ERROR_BAD_VALUE) {
            onError?.invoke("不支持的音频格式")
            return false
        }

        val bufSize = maxOf(minBufSize, FRAME_SIZE * 4)

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, // 电话专用音源
                SAMPLE_RATE,
                CHANNEL_IN,
                ENCODING,
                bufSize
            )
        } catch (e: IllegalArgumentException) {
            onError?.invoke("AudioRecord 初始化失败: ${e.message}")
            return false
        }

        val sessionId = audioRecord!!.audioSessionId

        // 启用回声消除（AEC）
        if (AcousticEchoCanceler.isAvailable()) {
            aec = AcousticEchoCanceler.create(sessionId)
            aec?.enabled = true
            Timber.tag(TAG).d("AEC 已启用")
        }

        // 启用噪声抑制（NS）
        if (NoiseSuppressor.isAvailable()) {
            ns = NoiseSuppressor.create(sessionId)
            ns?.enabled = true
            Timber.tag(TAG).d("NS 已启用")
        }

        // 启用自动增益（AGC）
        if (AutomaticGainControl.isAvailable()) {
            agc = AutomaticGainControl.create(sessionId)
            agc?.enabled = true
            Timber.tag(TAG).d("AGC 已启用")
        }

        audioRecord!!.startRecording()
        isCapturing = true

        captureThread = Thread({
            val buffer = ShortArray(FRAME_SIZE)
            while (isCapturing) {
                val read = audioRecord!!.read(buffer, 0, FRAME_SIZE)
                if (read > 0) {
                    onFrameCaptured?.invoke(buffer.copyOf(read))
                } else if (read == AudioRecord.ERROR_INVALID_OPERATION) {
                    onError?.invoke("录音读取错误")
                    break
                }
            }
        }, "AudioCapture-Thread").also {
            it.priority = Thread.MAX_PRIORITY
            it.start()
        }

        Timber.tag(TAG).i("音频捕获已启动 (sampleRate=$SAMPLE_RATE, frameSize=$FRAME_SIZE)")
        return true
    }

    fun stop() {
        isCapturing = false
        captureThread?.join(1000)
        captureThread = null

        aec?.release()
        ns?.release()
        agc?.release()
        aec = null; ns = null; agc = null

        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null

        Timber.tag(TAG).i("音频捕获已停止")
    }

    val isRunning: Boolean get() = isCapturing
}
