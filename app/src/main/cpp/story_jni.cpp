#include <jni.h>
#include "story_engine.h"
using namespace story_engine;
namespace {
std::string bytes(JNIEnv *env, jbyteArray value) {
    const jsize n = env->GetArrayLength(value);
    std::string result(n, '\0');
    env->GetByteArrayRegion(value, 0, n, reinterpret_cast<jbyte *>(result.data()));
    return result;
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_confluxdata_storyshelf_NativeStory_resetCancellation(JNIEnv *env, jobject) {
    try { reset(); }
    catch (const std::exception &e) { env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what()); }
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_confluxdata_storyshelf_NativeStory_progress(JNIEnv *env, jobject) {
    const jint values[] = {phase.load(), generated_tokens.load()};
    jintArray result = env->NewIntArray(2);
    if (result) env->SetIntArrayRegion(result, 0, 2, values);
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_com_confluxdata_storyshelf_NativeStory_cancel(JNIEnv *, jobject) {
    cancelled.store(true);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_confluxdata_storyshelf_NativeStory_generate(
        JNIEnv *env, jobject, jbyteArray path_bytes, jbyteArray system_bytes, jbyteArray idea_bytes, jint max_tokens) {
    try {
        const auto result = generate(bytes(env, path_bytes), bytes(env, system_bytes), bytes(env, idea_bytes), max_tokens);
        jbyteArray answer = env->NewByteArray(result.size());
        if (answer) env->SetByteArrayRegion(answer, 0, result.size(), reinterpret_cast<const jbyte *>(result.data()));
        return answer;
    } catch (const std::exception &e) {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
        return nullptr;
    } catch (...) {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "Local generation failed.");
        return nullptr;
    }
}
