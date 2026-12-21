#include <jni.h>
#include "llama.h"
#include "generation_guard.h"
#include <algorithm>
#include <atomic>
#include <chrono>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <thread>
#include <vector>

namespace {
std::atomic<bool> cancelled{false};
std::atomic<int> phase{1};
std::atomic<int> generated_tokens{0};
std::once_flag initialized;
std::mutex inference_mutex;
using Clock = std::chrono::steady_clock;
struct Deadline { Clock::time_point end; };
bool should_abort(void *data) {
    return cancelled.load() || Clock::now() > static_cast<Deadline *>(data)->end;
}
bool load_progress(float, void *data) { return !should_abort(data); }
void discard_log(ggml_log_level, const char *, void *) {}

std::string bytes(JNIEnv *env, jbyteArray value) {
    const jsize n = env->GetArrayLength(value);
    std::string result(n, '\0');
    env->GetByteArrayRegion(value, 0, n, reinterpret_cast<jbyte *>(result.data()));
    return result;
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_confluxdata_storyshelf_NativeStory_resetCancellation(JNIEnv *env, jobject) {
    std::unique_lock<std::mutex> lock(inference_mutex, std::try_to_lock);
    if (!lock.owns_lock()) {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "Previous generation is still stopping. Retry shortly.");
        return;
    }
    cancelled.store(false);
    phase.store(1);
    generated_tokens.store(0);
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
        if (max_tokens != 4096 && max_tokens != 20480 && max_tokens != 40960) {
            throw std::runtime_error("Choose Small, Medium or Large in Settings.");
        }
        std::unique_lock<std::mutex> lock(inference_mutex, std::try_to_lock);
        if (!lock.owns_lock()) throw std::runtime_error("Another generation is running. Retry shortly.");
        std::call_once(initialized, [] {
            llama_log_set(discard_log, nullptr);
            llama_backend_init();
        });
        Deadline deadline{Clock::now() + std::chrono::minutes(3)};
        if (should_abort(&deadline)) throw std::runtime_error("Generation cancelled.");
        const auto path = bytes(env, path_bytes);
        const auto system = bytes(env, system_bytes);
        const auto idea = bytes(env, idea_bytes);
        auto mp = llama_model_default_params();
        mp.n_gpu_layers = 0;
        mp.progress_callback = load_progress;
        mp.progress_callback_user_data = &deadline;
        std::unique_ptr<llama_model, decltype(&llama_model_free)> model(
            llama_model_load_from_file(path.c_str(), mp), llama_model_free);
        if (!model) throw std::runtime_error("Model could not load, or generation was cancelled. Close other apps and retry.");
        const llama_vocab *vocab = llama_model_get_vocab(model.get());
        const char *tmpl = llama_model_chat_template(model.get(), nullptr);
        if (!tmpl) throw std::runtime_error("The model has no supported chat template.");
        const llama_chat_message messages[] = {{"system", system.c_str()}, {"user", idea.c_str()}};
        std::vector<char> formatted(8192);
        int size = llama_chat_apply_template(tmpl, messages, 2, true, formatted.data(), formatted.size());
        if (size <= 0 || size >= static_cast<int>(formatted.size())) {
            throw std::runtime_error("Unsupported or oversized model prompt.");
        }
        const int count = -llama_tokenize(vocab, formatted.data(), size, nullptr, 0, true, true);
        if (count <= 0 || count > 768) throw std::runtime_error("Please use a shorter story idea.");
        std::vector<llama_token> tokens(count);
        if (llama_tokenize(vocab, formatted.data(), size, tokens.data(), count, true, true) != count) {
            throw std::runtime_error("The story idea could not be tokenized.");
        }
        auto cp = llama_context_default_params();
        cp.n_ctx = 4096;
        cp.n_batch = 768;
        cp.n_ubatch = 128;
        cp.n_threads = cp.n_threads_batch = std::max(1u, std::min(4u, std::thread::hardware_concurrency()));
        cp.abort_callback = should_abort;
        cp.abort_callback_data = &deadline;
        std::unique_ptr<llama_context, decltype(&llama_free)> context(
            llama_init_from_model(model.get(), cp), llama_free);
        if (!context) throw std::runtime_error("Not enough memory for the story context. Close other apps and retry.");
        std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(
            llama_sampler_chain_init(llama_sampler_chain_default_params()), llama_sampler_free);
        if (!sampler) throw std::runtime_error("Could not initialize generation.");
        // Apply before truncating the candidate distribution. sample() accepts each
        // chosen token once, so the penalty history is updated without double-accepting.
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_penalties(256, 1.12f, 0.05f, 0.0f));
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_top_k(40));
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_top_p(0.9f, 1));
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_temp(0.7f));
        llama_sampler_chain_add(sampler.get(), llama_sampler_init_dist(42));
        auto batch = llama_batch_get_one(tokens.data(), tokens.size());
        phase.store(2);
        std::string output;
        bool complete = false;
        llama_token next = 0;
        int position = 0;
        GenerationGuard guard;
        const auto repetition_error = [] {
            return std::runtime_error("The model started repeating the same passage. Generation stopped after " +
                std::to_string(generated_tokens.load()) + " tokens. No draft was saved. Try another story idea.");
        };
        for (int i = 0; i < max_tokens; ++i) {
            if (should_abort(&deadline)) throw std::runtime_error("Cancelled or timed out after three minutes. Try a shorter idea.");
            // Keep the original instructions and a rolling recent window, rather than
            // allocating a 40K-token KV cache when a larger output ceiling is selected.
            if (position + batch.n_tokens > static_cast<int>(llama_n_ctx(context.get()))) {
                const int discard = (position - count) / 2;
                if (discard <= 0 || !llama_kv_self_can_shift(context.get()) ||
                    !llama_kv_self_seq_rm(context.get(), 0, count, count + discard)) {
                    throw std::runtime_error("The runtime could not extend the story context.");
                }
                llama_kv_self_seq_add(context.get(), 0, count + discard, position, -discard);
                position -= discard;
            }
            const int decode_result = llama_decode(context.get(), batch);
            if (decode_result != 0) {
                const auto details = " (decode " + std::to_string(decode_result) + ", " +
                    std::to_string(generated_tokens.load()) + " tokens generated).";
                if (Clock::now() >= deadline.end) {
                    throw std::runtime_error("Generation exceeded the three-minute time limit" + details);
                }
                if (cancelled.load()) throw std::runtime_error("Generation was asked to stop" + details);
                if (decode_result == -2) throw std::runtime_error("Runtime could not allocate working memory" + details);
                if (decode_result == 1) throw std::runtime_error("The model context has no free token slots" + details);
                if (decode_result == 2) throw std::runtime_error("Native computation was aborted" + details);
                throw std::runtime_error("Native computation failed" + details);
            }
            position += batch.n_tokens;
            next = llama_sampler_sample(sampler.get(), context.get(), -1);
            if (llama_vocab_is_eog(vocab, next)) {
                const auto ending = guard.finish();
                if (ending == GuardDecision::repetition) throw repetition_error();
                if (ending == GuardDecision::complete) output = GenerationGuard::strip_ending(output);
                complete = true;
                break;
            }
            char piece[512];
            int n = llama_token_to_piece(vocab, next, piece, sizeof(piece), 0, false);
            if (n < 0) throw std::runtime_error("Invalid model output token.");
            output.append(piece, n);
            phase.store(3);
            generated_tokens.store(i + 1);
            const auto decision = guard.accept(std::string(piece, n));
            if (decision == GuardDecision::repetition) throw repetition_error();
            if (decision == GuardDecision::complete) {
                output = GenerationGuard::strip_ending(output);
                complete = true;
                break;
            }
            batch = llama_batch_get_one(&next, 1);
        }
        const auto ending = guard.finish();
        if (ending == GuardDecision::repetition) throw repetition_error();
        if (ending == GuardDecision::complete) {
            output = GenerationGuard::strip_ending(output);
            complete = true;
        }
        if (should_abort(&deadline)) throw std::runtime_error("Generation cancelled or timed out.");
        phase.store(4);
        // Byte 0 is completion status; the remaining bytes use standard UTF-8.
        std::string result(1, complete ? '\0' : '\1');
        result += output;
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
