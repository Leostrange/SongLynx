#include <jni.h>
#include <cstdint>
#include <vector>
#include "mp3/mp3enc.h"

extern "C" JNIEXPORT jlong JNICALL
Java_app_songpress_android_engine_LocalAudioFormat_mp3Create(JNIEnv*, jobject, jint rate, jint channels) {
    if ((rate != 32000 && rate != 44100 && rate != 48000) || channels < 1 || channels > 2) return 0;
    return reinterpret_cast<jlong>(mp3enc_init(rate, channels, 320));
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_app_songpress_android_engine_LocalAudioFormat_mp3Encode(JNIEnv* env, jobject, jlong handle, jfloatArray pcm, jint frames) {
    auto* encoder = reinterpret_cast<mp3enc_t*>(handle);
    if (!encoder || !pcm || frames <= 0 || frames > 65536 || env->GetArrayLength(pcm) != frames * encoder->channels) return nullptr;
    std::vector<float> samples(static_cast<size_t>(frames) * encoder->channels);
    env->GetFloatArrayRegion(pcm, 0, static_cast<jsize>(samples.size()), samples.data());
    if (env->ExceptionCheck()) return nullptr;
    int size = 0;
    const auto* encoded = mp3enc_encode(encoder, samples.data(), frames, &size);
    if (size < 0 || (!encoded && size)) return nullptr;
    jbyteArray result = env->NewByteArray(size);
    if (result && size) env->SetByteArrayRegion(result, 0, size, reinterpret_cast<const jbyte*>(encoded));
    return result;
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_app_songpress_android_engine_LocalAudioFormat_mp3Flush(JNIEnv* env, jobject, jlong handle) {
    auto* encoder = reinterpret_cast<mp3enc_t*>(handle);
    if (!encoder) return nullptr;
    int size = 0;
    const auto* encoded = mp3enc_flush(encoder, &size);
    if (size < 0 || (!encoded && size)) return nullptr;
    jbyteArray result = env->NewByteArray(size);
    if (result && size) env->SetByteArrayRegion(result, 0, size, reinterpret_cast<const jbyte*>(encoded));
    return result;
}
extern "C" JNIEXPORT void JNICALL
Java_app_songpress_android_engine_LocalAudioFormat_mp3Free(JNIEnv*, jobject, jlong handle) {
    if (handle) mp3enc_free(reinterpret_cast<mp3enc_t*>(handle));
}
