package com.nextvm.core.audio


import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nextvm.core.audio.VoiceEffect          // ← 修复
import com.gbyte.voicechanger.ui.CustomParamsPanel // ← 修复
import com.gbyte.voicechanger.ui.EffectCard        // ← 修复
import com.gbyte.voicechanger.ui.WaveformVisualizer
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceChangerScreen(
    onNavigateToSettings: () -> Unit = {},
    viewModel: VoiceChangerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // ── 麦克风权限申请 ────────────────────────────────────────────────────────
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.onPermissionGranted()
        else viewModel.onPermissionDenied()
    }

    // ── 监听单次事件 ──────────────────────────────────────────────────────────
    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is VoiceChangerEvent.RequestMicPermission -> {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                is VoiceChangerEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is VoiceChangerEvent.NavigateToSettings -> {
                    onNavigateToSettings()
                }
                else -> Unit
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text       = "变声器",
                        fontWeight = FontWeight.Bold,
                        color      = Color.White
                    )
                },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "设置",
                            tint = Color(0xFF9999BB)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF12121F)
                )
            )
        },
        containerColor = Color(0xFF12121F),
        floatingActionButton = {
            EngineToggleFab(
                isRunning = uiState.isRunning,
                onClick   = { viewModel.toggleEngine() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // ── 波形可视化区域 ─────────────────────────────────────────────────
            WaveformSection(
                inputLevel  = uiState.inputLevel,
                outputLevel = uiState.outputLevel,
                isRunning   = uiState.isRunning
            )

            // ── 状态指示 ───────────────────────────────────────────────────────
            StatusIndicator(
                isRunning     = uiState.isRunning,
                selectedEffect = uiState.selectedEffect,
                errorMessage  = uiState.engineError
            )

            // ── 效果选择网格 ───────────────────────────────────────────────────
            EffectGrid(
                selectedEffect = uiState.selectedEffect,
                onEffectSelected = { viewModel.selectEffect(it) }
            )

            // ── 自定义参数面板 ─────────────────────────────────────────────────
            CustomParamsPanel(
                params   = uiState.customParams,
                visible  = uiState.showCustomPanel,
                onPitchChanged  = { viewModel.updatePitch(it) },
                onReverbChanged = { wet, room -> viewModel.updateReverb(wet, room) },
                onRobotChanged  = { viewModel.updateRobot(it) },
                onGainChanged   = { viewModel.updateGain(it) }
            )

            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

// ─── 波形显示区域 ──────────────────────────────────────────────────────────────

@Composable
private fun WaveformSection(
    inputLevel: Float,
    outputLevel: Float,
    isRunning: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1E1E2E))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LevelLabel("输入", inputLevel, Color(0xFF6C63FF))
            LevelLabel("输出", outputLevel, Color(0xFF63FFB3))
        }

        WaveformVisualizer(
            level       = inputLevel,
            activeColor = Color(0xFF6C63FF),
            isActive    = isRunning
        )

        WaveformVisualizer(
            level       = outputLevel,
            activeColor = Color(0xFF63FFB3),
            isActive    = isRunning
        )
    }
}

@Composable
private fun LevelLabel(
    text: String,
    level: Float,
    color: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.3f + level * 0.7f))
        )
        Text(
            text     = "$text ${(level * 100).toInt()}%",
            fontSize = 11.sp,
            color    = color
        )
    }
}

// ─── 状态指示器 ────────────────────────────────────────────────────────────────

@Composable
private fun StatusIndicator(
    isRunning: Boolean,
    selectedEffect: VoiceEffect,
    errorMessage: String?
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            errorMessage != null -> Color(0xFF3E1E1E)
            isRunning            -> Color(0xFF1E3E2E)
            else                 -> Color(0xFF1E1E2E)
        },
        animationSpec = tween(300),
        label = "status_bg"
    )

    val dotColor by animateColorAsState(
        targetValue = when {
            errorMessage != null -> Color(0xFFFF6363)
            isRunning            -> Color(0xFF63FFB3)
            else                 -> Color(0xFF9999BB)
        },
        animationSpec = tween(300),
        label = "status_dot"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = when {
                    errorMessage != null -> "错误: $errorMessage"
                    isRunning            -> "变声运行中"
                    else                 -> "已停止"
                },
                fontSize = 13.sp,
                color    = Color(0xFFCCCCDD)
            )
        }

        if (isRunning) {
            Text(
                text       = selectedEffect.displayName,
                fontSize   = 12.sp,
                fontWeight = FontWeight.Bold,
                color      = Color(0xFF9C93FF)
            )
        }
    }
}

// ─── 效果选择网格 ──────────────────────────────────────────────────────────────

@Composable
private fun EffectGrid(
    selectedEffect: VoiceEffect,
    onEffectSelected: (VoiceEffect) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text       = "选择效果",
            fontSize   = 14.sp,
            fontWeight = FontWeight.Bold,
            color      = Color(0xFF9999BB)
        )

        LazyVerticalGrid(
            columns          = GridCells.Fixed(4),
            contentPadding   = PaddingValues(0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement   = Arrangement.spacedBy(8.dp),
            // 固定高度，禁止内部滚动
            modifier = Modifier.height(208.dp)
        ) {
            items(VoiceEffect.values()) { effect ->
                EffectCard(
                    effect     = effect,
                    isSelected = selectedEffect == effect,
                    onClick    = { onEffectSelected(effect) }
                )
            }
        }
    }
}

// ─── 启动/停止 FAB ─────────────────────────────────────────────────────────────

@Composable
private fun EngineToggleFab(
    isRunning: Boolean,
    onClick: () -> Unit
) {
    val fabColor by animateColorAsState(
        targetValue = if (isRunning) Color(0xFFFF6363) else Color(0xFF6C63FF),
        animationSpec = tween(300),
        label = "fab_color"
    )

    FloatingActionButton(
        onClick          = onClick,
        containerColor   = fabColor,
        contentColor     = Color.White,
        shape            = CircleShape,
        modifier         = Modifier.size(64.dp)
    ) {
        Icon(
            imageVector        = if (isRunning) Icons.Default.MicOff else Icons.Default.Mic,
            contentDescription = if (isRunning) "停止变声" else "开始变声",
            modifier           = Modifier.size(28.dp)
        )
    }
}

