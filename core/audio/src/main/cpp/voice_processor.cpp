#include <jni.h>
#include <cstring>
#include <cmath>
#include <vector>
#include <android/log.h>

#define TAG "VoiceProcessor"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

// 前向声明
extern "C" void pitch_shift_process(float*, float*, int, float, float*, float*);
extern "C" void apply_reverb(float*, int, float*, int*, float, float);
extern "C" void apply_robot_effect(float*, int, float*, float, float);

// 原生状态存储（通过 jlong handle 传递给 Kotlin）
struct ProcessorState {
    float phase_buf[4096]  = {};
    float last_phase[4096] = {};
    float delay_buf[8192]  = {};
    int   delay_pos        = 0;
    float robot_phase      = 0.0f;
};

extern "C" JNIEXPORT jlong JNICALL
Java_com_nextvm_core_audio_NativeAudioProcessor_nativeCreate(JNIEnv*, jobject) {
    auto* state = new ProcessorState();
    return reinterpret_cast<jlong>(state);
}

extern "C" JNIEXPORT void JNICALL
Java_com_nextvm_core_audio_NativeAudioProcessor_nativeDestroy(
        JNIEnv*, jobject, jlong handle
) {
    delete reinterpret_cast<ProcessorState*>(handle);
}

extern "C" JNIEXPORT void JNICALL
Java_com_nextvm_core_audio_NativeAudioProcessor_nativeProcess(
        JNIEnv* env,
        jobject,
        jlong        handle,
        jshortArray  input_samples,
        jshortArray  output_samples,
        jint         frame_size,
        jfloat       pitch_factor,
        jfloat       room_size,
        jfloat       reverb_wet,
        jfloat       robot_carrier,
        jfloat       sample_rate
) {
    // ── 空指针保护 ─────────────────────────────────────────────────────────────
    if (handle == 0L) {
        LOGE("nativeProcess: null handle");
        return;
    }
    if (input_samples == nullptr || output_samples == nullptr) {
        LOGE("nativeProcess: null sample arrays");
        return;
    }
    if (frame_size <= 0) {
        LOGE("nativeProcess: invalid frame_size=%d", frame_size);
        return;
    }

    auto* state = reinterpret_cast<ProcessorState*>(handle);

    // ── 获取 JNI 数组指针 ──────────────────────────────────────────────────────
    jboolean is_copy_in  = JNI_FALSE;
    jboolean is_copy_out = JNI_FALSE;
    jshort* in_data  = env->GetShortArrayElements(input_samples,  &is_copy_in);
    jshort* out_data = env->GetShortArrayElements(output_samples, &is_copy_out);

    if (in_data == nullptr || out_data == nullptr) {
        LOGE("nativeProcess: GetShortArrayElements failed");
        if (in_data)  env->ReleaseShortArrayElements(input_samples,  in_data,  JNI_ABORT);
        if (out_data) env->ReleaseShortArrayElements(output_samples, out_data, JNI_ABORT);
        return;
    }

    // ── short → float (-1.0 ~ 1.0) ────────────────────────────────────────────
    std::vector<float> fbuf(frame_size);
    for (int i = 0; i < frame_size; i++) {
        fbuf[i] = in_data[i] / 32768.0f;
    }

    // ── 1. 变调 ────────────────────────────────────────────────────────────────
    std::vector<float> pitched(frame_size, 0.0f);
    if (fabsf(pitch_factor - 1.0f) > 0.01f) {
        pitch_shift_process(
                fbuf.data(), pitched.data(), frame_size,
                pitch_factor, state->phase_buf, state->last_phase
        );
    } else {
        memcpy(pitched.data(), fbuf.data(), frame_size * sizeof(float));
    }

    // ── 2. 混响 ────────────────────────────────────────────────────────────────
    if (reverb_wet > 0.01f) {
        apply_reverb(
                pitched.data(), frame_size,
                state->delay_buf, &state->delay_pos,
                room_size, reverb_wet
        );
    }

    // ── 3. 机器人效果 ──────────────────────────────────────────────────────────
    if (robot_carrier > 0.1f) {
        apply_robot_effect(
                pitched.data(), frame_size,
                &state->robot_phase, robot_carrier, sample_rate
        );
    }

    // ── float → short，硬限幅防止削波 ─────────────────────────────────────────
    for (int i = 0; i < frame_size; i++) {
        float val = pitched[i] * 32768.0f;
        if      (val >  32767.0f) val =  32767.0f;
        else if (val < -32768.0f) val = -32768.0f;
        out_data[i] = static_cast<jshort>(val);
    }

    // ── 释放 JNI 数组 ──────────────────────────────────────────────────────────
    // input:  JNI_ABORT — 不回写，原始数据不需要修改
    // output: 0        — 回写处理结果到 Java 数组
    env->ReleaseShortArrayElements(input_samples,  in_data,  JNI_ABORT);
    env->ReleaseShortArrayElements(output_samples, out_data, 0);
}
