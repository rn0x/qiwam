// QIWAM JNI wrapper around whisper.cpp (v1.9.6) — محلي بالكامل، بلا إنترنت.
// يدعم اللغة العربية: يحوّل PCM float 16kHz mono إلى نص.
#include <jni.h>
#include <android/log.h>
#include <string>
#include <vector>
#include "whisper.h"

#define LOG_TAG "QiwamWhisper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::string jstr(JNIEnv * env, jstring s) {
    if (s == nullptr) return std::string();
    const char * c = env->GetStringUTFChars(s, nullptr);
    if (c == nullptr) return std::string();
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

void qiwam_whisper_log(ggml_log_level level, const char * text, void * /*user_data*/) {
    if (text == nullptr) return;
    int prio = ANDROID_LOG_INFO;
    if (level == GGML_LOG_LEVEL_ERROR) prio = ANDROID_LOG_ERROR;
    else if (level == GGML_LOG_LEVEL_WARN) prio = ANDROID_LOG_WARN;
    else if (level == GGML_LOG_LEVEL_DEBUG) prio = ANDROID_LOG_DEBUG;
    __android_log_write(prio, "QiwamWhisperNative", text);
}

} // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_me_rn0x_qiwam_ai_WhisperBridge_nativeInit(JNIEnv * env, jobject /*thiz*/, jstring modelPath) {
    if (modelPath == nullptr) return 0;
    const std::string path = jstr(env, modelPath);
    whisper_log_set(qiwam_whisper_log, nullptr);
    whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    cparams.flash_attn = false;
    whisper_context * ctx = whisper_init_from_file_with_params(path.c_str(), cparams);
    if (ctx == nullptr) {
        LOGE("whisper_init_from_file_with_params failed: %s", path.c_str());
        return 0;
    }
    LOGI("whisper context ready: %s", path.c_str());
    return reinterpret_cast<jlong>(ctx);
}

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_WhisperBridge_nativeTranscribe(
        JNIEnv * env, jobject /*thiz*/, jlong handle, jfloatArray pcm, jstring language,
        jstring prompt, jint threads, jint maxTokens) {
    auto * ctx = reinterpret_cast<whisper_context *>(handle);
    if (ctx == nullptr || pcm == nullptr) return env->NewStringUTF("");

    const jsize n = env->GetArrayLength(pcm);
    std::vector<float> samples(static_cast<size_t>(n));
    env->GetFloatArrayRegion(pcm, 0, n, samples.data());

    const std::string lang = jstr(env, language);
    const std::string initPrompt = jstr(env, prompt);

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.n_threads = threads > 0 ? threads : 4;
    params.translate = false;
    params.no_context = true;
    params.no_timestamps = true;
    params.single_segment = true;
    params.print_special = false;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.suppress_blank = true;
    params.suppress_nst = true;
    params.temperature = 0.0f;
    params.temperature_inc = 0.0f;
    params.max_tokens = maxTokens > 0 ? maxTokens : 128;
    if (!lang.empty()) params.language = lang.c_str();
    if (!initPrompt.empty()) {
        params.initial_prompt = initPrompt.c_str();
        params.carry_initial_prompt = true;
    }

    const int rc = whisper_full(ctx, params, samples.data(), n);
    whisper_print_timings(ctx);
    if (rc != 0) {
        LOGE("whisper_full failed rc=%d", rc);
        return env->NewStringUTF("");
    }
    std::string text;
    const int segs = whisper_full_n_segments(ctx);
    for (int i = 0; i < segs; ++i) {
        const char * t = whisper_full_get_segment_text(ctx, i);
        if (t == nullptr) continue;
        if (!text.empty()) text += " ";
        text += t;
    }
    // trim
    size_t b = 0, e = text.size();
    while (b < e && (text[b] == ' ' || text[b] == '\n' || text[b] == '\r' || text[b] == '\t')) b++;
    while (e > b && (text[e - 1] == ' ' || text[e - 1] == '\n' || text[e - 1] == '\r' || text[e - 1] == '\t')) e--;
    const std::string out = text.substr(b, e - b);
    LOGI("transcribe ok: %d samples -> %zu chars", n, out.size());
    return env->NewStringUTF(out.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_me_rn0x_qiwam_ai_WhisperBridge_nativeRelease(JNIEnv * /*env*/, jobject /*thiz*/, jlong handle) {
    auto * ctx = reinterpret_cast<whisper_context *>(handle);
    if (ctx != nullptr) whisper_free(ctx);
}

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_WhisperBridge_nativeVersion(JNIEnv * env, jobject /*thiz*/) {
    return env->NewStringUTF("1.9.6");
}
