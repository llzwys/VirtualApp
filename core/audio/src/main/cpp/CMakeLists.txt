cmake_minimum_required(VERSION 3.22.1)
project("nextvm_audio")

# ─── 编译选项 ──────────────────────────────────────────────────────────────────
# O2 优化 + 快速浮点 + 禁用异常/RTTI（减小 .so 体积，音频处理性能更好）
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O2 -ffast-math -fno-exceptions -fno-rtti")
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# ─── 构建共享库 ────────────────────────────────────────────────────────────────
add_library(
    nextvm_audio
    SHARED
    voice_processor.cpp   # JNI 入口 + ProcessorState 管理
    pitch_shifter.cpp     # Phase Vocoder 变调 / 混响 / 机器人效果
    # audio_effects.cpp   # 已移除：功能已合并到 pitch_shifter.cpp
)

# ─── 查找系统库 ────────────────────────────────────────────────────────────────
find_library(log-lib     log)
find_library(android-lib android)

# ─── 链接库 ────────────────────────────────────────────────────────────────────
# 移除 OpenSLES：当前实现在 Kotlin 层使用 AudioRecord/AudioTrack
# 如后续需要原生音频 I/O 再加回来
target_link_libraries(
    nextvm_audio
    ${log-lib}
    ${android-lib}
)

# ─── 包含目录（如有头文件）────────────────────────────────────────────────────
# target_include_directories(nextvm_audio PRIVATE ${CMAKE_SOURCE_DIR}/include)
