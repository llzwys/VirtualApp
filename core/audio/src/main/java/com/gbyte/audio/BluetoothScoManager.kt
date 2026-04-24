package com.nextvm.core.audio


import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import timber.log.Timber
import javax.inject.Inject

/**
 * 蓝牙SCO模拟管理器
 *
 * 原理：
 * Android 系统将蓝牙耳机通话音频通过 SCO (Synchronous Connection-Oriented)
 * 链路路由。本管理器通过 AudioManager.startBluetoothSco() 激活这个路由，
 * 即使没有真实蓝牙设备，系统也会将语音通话音频流路由到
 * VOICE_COMMUNICATION 音频流，使我们的 AudioRecord/AudioTrack 能够
 * 拦截并替换通话音频。
 *
 * 对于不支持蓝牙SCO的设备，退回到 MODE_IN_COMMUNICATION 模式。
 */
class BluetoothScoManager @Inject constructor() {

    companion object {
        private const val TAG = "BtScoManager"
    }

    private var audioManager: AudioManager? = null
    private var scoReceiver: BroadcastReceiver? = null
    private var isScoActive = false

    var onScoStateChanged: ((Boolean) -> Unit)? = null

    /**
     * 激活蓝牙SCO音频路由
     *
     * @param context 应用上下文
     * @return true 表示正在尝试激活
     */
    fun activate(context: Context): Boolean {
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // 注册 SCO 状态广播接收器
        scoReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val state = intent.getIntExtra(
                    AudioManager.EXTRA_SCO_AUDIO_STATE, -1
                )
                when (state) {
                    AudioManager.SCO_AUDIO_STATE_CONNECTED -> {
                        isScoActive = true
                        Timber.tag(TAG).i("蓝牙SCO已连接 — 变声路由激活")
                        onScoStateChanged?.invoke(true)
                    }
                    AudioManager.SCO_AUDIO_STATE_DISCONNECTED -> {
                        isScoActive = false
                        Timber.tag(TAG).i("蓝牙SCO已断开")
                        onScoStateChanged?.invoke(false)
                    }
                    AudioManager.SCO_AUDIO_STATE_ERROR -> {
                        Timber.tag(TAG).w("蓝牙SCO错误，退回通话模式")
                        fallbackToCommunicationMode()
                        onScoStateChanged?.invoke(false)
                    }
                }
            }
        }

        context.registerReceiver(
            scoReceiver,
            IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        )

        // 设置音频模式为通话模式
        audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION

        // 启动蓝牙SCO
        try {
            audioManager?.startBluetoothSco()
            audioManager?.isBluetoothScoOn = true
            Timber.tag(TAG).i("正在启动蓝牙SCO...")
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "蓝牙SCO启动失败，使用通话模式退回")
            fallbackToCommunicationMode()
        }

        return true
    }

    /**
     * 退回到普通通话音频模式
     * 当设备不支持蓝牙SCO时使用
     */
    private fun fallbackToCommunicationMode() {
        audioManager?.apply {
            mode = AudioManager.MODE_IN_COMMUNICATION
            isSpeakerphoneOn = false
            Timber.tag(TAG).i("已切换到 MODE_IN_COMMUNICATION 退回模式")
        }
        // 退回模式下仍然可以通过 VOICE_COMMUNICATION 音频流工作
        isScoActive = true
        onScoStateChanged?.invoke(true)
    }

    /**
     * 停用蓝牙SCO，恢复正常音频模式
     */
    fun deactivate(context: Context) {
        try {
            audioManager?.stopBluetoothSco()
            audioManager?.isBluetoothScoOn = false
            audioManager?.mode = AudioManager.MODE_NORMAL
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "停用SCO失败")
        }

        try {
            scoReceiver?.let { context.unregisterReceiver(it) }
        } catch (e: Exception) {
            Timber.tag(TAG).w("SCO接收器未注册")
        }

        scoReceiver = null
        audioManager = null
        isScoActive = false
        Timber.tag(TAG).i("蓝牙SCO已完全停用")
    }

    val isActive: Boolean get() = isScoActive
}

