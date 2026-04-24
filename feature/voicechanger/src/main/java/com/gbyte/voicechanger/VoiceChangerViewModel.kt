package com.nextvm.core.audio


import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gbyte.audio.CustomVoiceParams
import com.gbyte.audio.VoiceChangerEngine
import com.gbyte.audio.VoiceEffect
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ─── UI 状态 ───────────────────────────────────────────────────────────────────

data class VoiceChangerUiState(
    val isRunning: Boolean          = false,
    val selectedEffect: VoiceEffect = VoiceEffect.ORIGINAL,
    val customParams: CustomVoiceParams = CustomVoiceParams(),
    val inputLevel: Float           = 0f,
    val outputLevel: Float          = 0f,
    val engineError: String?        = null,
    val permissionGranted: Boolean  = false,
    val showCustomPanel: Boolean    = false
)

// ─── 单次事件 ──────────────────────────────────────────────────────────────────

sealed class VoiceChangerEvent {
    object RequestMicPermission : VoiceChangerEvent()
    object RequestNotificationPermission : VoiceChangerEvent()
    data class ShowSnackbar(val message: String) : VoiceChangerEvent()
    object NavigateToSettings : VoiceChangerEvent()
}

// ─── ViewModel ────────────────────────────────────────────────────────────────

@HiltViewModel
class VoiceChangerViewModel @Inject constructor(
    application: Application,
    private val engine: VoiceChangerEngine
) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>().applicationContext

    private val _uiState = MutableStateFlow(VoiceChangerUiState())
    val uiState: StateFlow<VoiceChangerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<VoiceChangerEvent>()
    val events = _events.asSharedFlow()

    init {
        // 监听引擎状态
        viewModelScope.launch {
            engine.state.collect { engineState ->
                when (engineState) {
                    is VoiceChangerEngine.EngineState.Running -> {
                        _uiState.update { it.copy(isRunning = true, engineError = null) }
                    }
                    is VoiceChangerEngine.EngineState.Idle -> {
                        _uiState.update { it.copy(isRunning = false) }
                    }
                    is VoiceChangerEngine.EngineState.Starting -> {
                        _uiState.update { it.copy(engineError = null) }
                    }
                    is VoiceChangerEngine.EngineState.Error -> {
                        _uiState.update {
                            it.copy(isRunning = false, engineError = engineState.message)
                        }
                        _events.emit(VoiceChangerEvent.ShowSnackbar(engineState.message))
                    }
                }
            }
        }

        // 监听音量电平
        viewModelScope.launch {
            engine.inputLevel.collect { level ->
                _uiState.update { it.copy(inputLevel = level) }
            }
        }
        viewModelScope.launch {
            engine.outputLevel.collect { level ->
                _uiState.update { it.copy(outputLevel = level) }
            }
        }
    }

    // ─── 用户操作处理 ─────────────────────────────────────────────────────────

    /**
     * 切换变声开关
     */
    fun toggleEngine() {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.isRunning) {
                stopEngine()
            } else {
                if (!state.permissionGranted) {
                    _events.emit(VoiceChangerEvent.RequestMicPermission)
                    return@launch
                }
                startEngine()
            }
        }
    }

    /**
     * 启动变声引擎
     */
    fun startEngine() {
        viewModelScope.launch {
            val ok = engine.start(context, _uiState.value.selectedEffect)
            if (!ok) {
                _events.emit(VoiceChangerEvent.ShowSnackbar("变声引擎启动失败"))
            }
        }
    }

    /**
     * 停止变声引擎
     */
    fun stopEngine() {
        engine.stop(context)
    }

    /**
     * 切换变声效果（支持运行时热切换）
     */
    fun selectEffect(effect: VoiceEffect) {
        _uiState.update { it.copy(selectedEffect = effect) }
        engine.setEffect(effect)

        // 自定义效果展开面板
        if (effect == VoiceEffect.CUSTOM) {
            _uiState.update { it.copy(showCustomPanel = true) }
        }
    }

    /**
     * 更新自定义变声参数
     */
    fun updateCustomParams(params: CustomVoiceParams) {
        _uiState.update { it.copy(customParams = params) }
        engine.setCustomParams(params)
    }

    /**
     * 更新单项自定义参数（pitch）
     */
    fun updatePitch(value: Float) {
        val newParams = _uiState.value.customParams.copy(pitchFactor = value)
        updateCustomParams(newParams)
    }

    /**
     * 更新单项自定义参数（reverb）
     */
    fun updateReverb(wet: Float, roomSize: Float) {
        val newParams = _uiState.value.customParams.copy(
            reverbWet = wet,
            roomSize  = roomSize
        )
        updateCustomParams(newParams)
    }

    /**
     * 更新单项自定义参数（robot）
     */
    fun updateRobot(carrier: Float) {
        val newParams = _uiState.value.customParams.copy(robotCarrier = carrier)
        updateCustomParams(newParams)
    }

    /**
     * 更新增益
     */
    fun updateGain(gainDb: Float) {
        val newParams = _uiState.value.customParams.copy(gainDb = gainDb)
        updateCustomParams(newParams)
    }

    /**
     * 通知权限已授予
     */
    fun onPermissionGranted() {
        _uiState.update { it.copy(permissionGranted = true) }
        startEngine()
    }

    /**
     * 通知权限被拒绝
     */
    fun onPermissionDenied() {
        viewModelScope.launch {
            _events.emit(VoiceChangerEvent.ShowSnackbar("需要麦克风权限才能使用变声功能"))
        }
    }

    /**
     * 切换自定义面板显示
     */
    fun toggleCustomPanel() {
        _uiState.update { it.copy(showCustomPanel = !it.showCustomPanel) }
    }

    /**
     * 清除错误状态
     */
    fun clearError() {
        _uiState.update { it.copy(engineError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        engine.release(context)
    }
}
