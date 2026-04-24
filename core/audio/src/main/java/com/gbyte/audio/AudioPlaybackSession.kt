package com.nextvm.core.audio


import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import timber.log.Timber
import javax.inject.Inject

/**
 * 音频回放会话
 *
 * 将处理后的 PCM 数据通过 AudioTrack 输出，
 * 使用 VOICE_COMMUNICATION 流保证电话兼容性
 */
class AudioPlaybackSession @Inject constructor() {

    companion object {
        private const val TAG = "AudioPlayback"
    }

    private var audioTrack: AudioTrack? = null

    fun start(sampleRate: Int = AudioCaptureSession.SAMPLE_RATE): Boolean {
        val minBufSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        try {
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufSize * 4)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack!!.play()
            Timber.tag(TAG).i("音频回放已启动")
            return true
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "AudioTrack 初始化失败")
            return false
        }
    }

    /**
     * 写入一帧处理后的 PCM 数据
     */
    fun write(samples: ShortArray, size: Int = samples.size) {
        audioTrack?.write(samples, 0, size)
    }

    fun stop() {
        audioTrack?.pause()
        audioTrack?.flush()
        audioTrack?.release()
        audioTrack = null
        Timber.tag(TAG).i("音频回放已停止")
    }

    /** 设置输出音量 0.0~1.0 */
    fun setVolume(vol: Float) {
        audioTrack?.setVolume(vol.coerceIn(0f, 1f))
    }

    val isRunning: Boolean get() = audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING
}
