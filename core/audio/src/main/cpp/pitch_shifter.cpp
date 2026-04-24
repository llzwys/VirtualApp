#include <cmath>
#include <vector>
#include <complex>
#include <android/log.h>

#define TAG "PitchShifter"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

// FFT 实现 (Cooley-Tukey)
void fft(std::vector<std::complex<float>>& buf, bool inverse) {
    int n = buf.size();
    if (n <= 1) return;

    std::vector<std::complex<float>> even(n / 2), odd(n / 2);
    for (int i = 0; i < n / 2; i++) {
        even[i] = buf[2 * i];
        odd[i]  = buf[2 * i + 1];
    }
    fft(even, inverse);
    fft(odd, inverse);

    float ang = 2 * M_PI / n * (inverse ? -1 : 1);
    std::complex<float> w(1), wn(cosf(ang), sinf(ang));
    for (int i = 0; i < n / 2; i++) {
        buf[i]         = even[i] + w * odd[i];
        buf[i + n / 2] = even[i] - w * odd[i];
        if (inverse) {
            buf[i]         /= 2;
            buf[i + n / 2] /= 2;
        }
        w *= wn;
    }
}

// 变调核心：频域相位声码器
extern "C" void pitch_shift_process(
    float* input,
    float* output,
    int frame_size,
    float pitch_factor,   // >1.0 变高, <1.0 变低
    float* phase_buf,     // 持久化相位缓冲区 [frame_size]
    float* last_phase     // 上一帧相位 [frame_size]
) {
    int fft_size = frame_size * 2;
    std::vector<std::complex<float>> spec(fft_size, 0);

    // 汉宁窗 + 填充
    for (int i = 0; i < frame_size; i++) {
        float window = 0.5f * (1.0f - cosf(2 * M_PI * i / (frame_size - 1)));
        spec[i] = std::complex<float>(input[i] * window, 0);
    }

    fft(spec, false);

    // 相位声码器变调
    std::vector<std::complex<float>> output_spec(fft_size, 0);
    for (int i = 0; i < fft_size / 2; i++) {
        int new_bin = (int)(i * pitch_factor);
        if (new_bin >= fft_size / 2) continue;

        float mag   = std::abs(spec[i]);
        float phase = std::arg(spec[i]);

        // 相位推进
        float phase_diff = phase - last_phase[i];
        last_phase[i] = phase;

        // 归一化相位差
        while (phase_diff >  M_PI) phase_diff -= 2 * M_PI;
        while (phase_diff < -M_PI) phase_diff += 2 * M_PI;

        phase_buf[new_bin] += phase_diff * pitch_factor;
        output_spec[new_bin] = std::polar(mag, phase_buf[new_bin]);
    }

    fft(output_spec, true);

    // 输出 + 汉宁窗
    for (int i = 0; i < frame_size; i++) {
        float window = 0.5f * (1.0f - cosf(2 * M_PI * i / (frame_size - 1)));
        output[i] = output_spec[i].real() * window;
    }
}

// 混响效果 (Schroeder混响)
extern "C" void apply_reverb(
    float* buf,
    int size,
    float* delay_buf,  // 延迟线缓冲 [8192]
    int*   delay_pos,  // 当前写入位置
    float  room_size,  // 0.0~1.0
    float  wet
) {
    const int DELAY_LEN = 8192;
    const float feedback = 0.5f + room_size * 0.4f;

    for (int i = 0; i < size; i++) {
        float delayed = delay_buf[*delay_pos];
        float out     = buf[i] + delayed * feedback;
        delay_buf[*delay_pos] = out;
        *delay_pos = (*delay_pos + 1) % DELAY_LEN;
        buf[i] = buf[i] * (1.0f - wet) + out * wet;
    }
}

// 机器人效果 (环形调制)
extern "C" void apply_robot_effect(
    float* buf,
    int size,
    float* phase,
    float carrier_freq,   // 调制频率 Hz
    float sample_rate
) {
    float phase_inc = 2.0f * M_PI * carrier_freq / sample_rate;
    for (int i = 0; i < size; i++) {
        buf[i] *= cosf(*phase);
        *phase += phase_inc;
        if (*phase > 2 * M_PI) *phase -= 2 * M_PI;
    }
}
