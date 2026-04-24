package com.nextvm.app

import android.app.Application
import android.os.Build
import android.os.Process
import com.nextvm.core.model.VmResult
import com.nextvm.core.virtualization.engine.VirtualEngine
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class NextVmApplication : Application() {

    @Inject
    lateinit var engine: VirtualEngine

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()

        // 1. 初始化日志
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        val processName = currentProcessName()
        Timber.i("NEXTVM Application started — pid=${Process.myPid()} process=$processName Android=${Build.VERSION.SDK_INT}")

        // 2. 所有进程（主进程 + 子进程 :p0~:p9 + :x）都必须第一时间安装 ATHook
        //    子进程 onCreate() 返回后 ActivityThread 会立即下发 EXECUTE_TRANSACTION
        //    所以这里必须同步、无条件执行
        engine.installActivityThreadHookEarly(this)

        // 3. 仅主进程执行引擎完整初始化，子进程只需要 hook 即可返回
        if (isMainProcess(processName)) {
            appScope.launch {
                Timber.i("Initializing VirtualEngine (main process)...")
                when (val result = engine.initialize()) {
                    is VmResult.Success -> {
                        Timber.i("VirtualEngine initialized successfully ✓")
                    }
                    is VmResult.Error -> {
                        Timber.e(result.exception, "VirtualEngine initialization failed: ${result.message}")
                    }
                    is VmResult.Loading -> { /* no-op */ }
                }
            }
        } else {
            Timber.d("Child process [$processName] — skipping full engine init, ATHook already installed.")
        }
    }

    // ─── 工具方法 ──────────────────────────────────────────────────────────────

    /**
     * 获取当前进程名，兼容 API 28 以下
     * 注意：方法名改为 currentProcessName() 避免与 Application.getProcessName() 冲突
     */
    private fun currentProcessName(): String {
        // API 28+ 有官方静态方法
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return Application.getProcessName()
        }
        // API 28 以下通过读取 /proc/self/cmdline 获取
        return try {
            val cmdline = java.io.File("/proc/self/cmdline").readBytes()
            String(cmdline).trimEnd('\u0000').trim()
        } catch (e: Exception) {
            packageName
        }
    }

    /**
     * 判断当前是否为主进程
     * 主进程名 == 包名（无后缀）
     */
    private fun isMainProcess(processName: String): Boolean {
        return processName == packageName
    }
}
