// QIWAM on-device VLM bridge 2.0: Gemma 4 E2B (GGUF) via llama.cpp + libmtmd behind one JNI call.
// Built out-of-tree with the Android NDK; resulting libqiwam_vlm*.so are shipped in jniLibs.
// Why manual Gemma prompt formatting: the model's own Gemma-4 chat template triggers a crash in
// llama.cpp b13435 with the mmproj audio vision path (0xC0000409); the legacy Gemma turns below
// are the tested workaround and produce clean constrained JSON with GBNF.
#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <chrono>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"
#include "mtmd.h"
#include "mtmd-helper.h"

#define TAG "QiwamVlm"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

std::mutex g_mutex;
bool g_backend_init = false;
std::string g_model_path, g_mmproj_path;
int g_image_max_tokens = 280;
llama_model * g_model = nullptr;
llama_context * g_ctx = nullptr;
const llama_vocab * g_vocab = nullptr;
mtmd_context * g_mctx = nullptr;
llama_sampler * g_grammar = nullptr;

// GBNF for the Phase 23 food schema:
// {"f":1,"d":"dish","v":[["white rice","cup",1,"cooked",0.95]],"h":[["oil",0.3]]}
// - f: 1 food / 0 non-food; d: dish name (context only, max 48 chars)
// - v: visible edible components (<= 8): [name, unit, count, method, confidence]
// - h: possible non-visible cooking ingredients (<= 4) from a closed list: [name, confidence]
static const char * k_json_grammar = R"GR(
root ::= "{" "\"f\":" bool "," "\"d\":" str "," "\"v\":" vis "," "\"h\":" hid "}"
bool ::= "0" | "1"
vis ::= "[" (vitem ("," vitem){0,7})? "]"
vitem ::= "[" vname "," unit "," num "," method "," conf "]"
hid ::= "[" (hitem ("," hitem){0,3})? "]"
hitem ::= "[" hname "," conf "]"
vname ::= "\"" [a-z] [a-z0-9 -]{1,34} "\""
hname ::= "\"oil\"" | "\"olive oil\"" | "\"butter\"" | "\"ghee\"" | "\"sugar\"" | "\"salt\"" | "\"spices\"" | "\"honey\"" | "\"flour\"" | "\"milk\"" | "\"cream\"" | "\"sesame oil\"" | "\"tomato paste\"" | "\"mayonnaise\"" | "\"sauce\"" | "\"vinegar\"" | "\"oil and spices\""
unit ::= "\"piece\"" | "\"slice\"" | "\"cup\"" | "\"bowl\"" | "\"glass\"" | "\"can\"" | "\"bottle\"" | "\"tbsp\"" | "\"tsp\""
method ::= "\"raw\"" | "\"boiled\"" | "\"steamed\"" | "\"grilled\"" | "\"fried\"" | "\"roasted\"" | "\"baked\"" | "\"toasted\"" | "\"cooked\"" | "\"unknown\""
str ::= "\"" ([a-z0-9 ,'&-] | "\\\"" | "\\\\"){0,48} "\""
num ::= "0" ("." [0-9]{1,2})? | ([1-9] [0-9]{0,1} ("." [0-9]{1,2})?)
conf ::= "0" ("." [0-9]{1,2})? | "1" ("." "0"{1,2})?
)GR";

long long now_ms();
std::string json_error(const std::string & msg);

// GBNF for text-only meal ideation (Phase 25):
// {"meals":[["foul medames","bread","tomato","cucumber"],["oats","milk","banana"]]}
// - The model may only emit names (no numbers, grams, calories or prose).
// - 2..5 components per meal, 1..8 meals. Names are resolved against nutrition_db.json later.
static const char * k_meal_ideas_grammar = R"GR(
root ::= "{" "\"meals\":" meals "}"
meals ::= "[" (meal ("," meal){0,7})? "]"
meal ::= "[" str ("," str){1,4} "]"
str ::= "\"" [^"\\\x7F\x00-\x1F]{1,40} "\""
)GR";

std::string generate_locked(const std::string & system_prompt, const std::string & user_prompt,
                            const std::string & grammar_str, int max_tokens) {
    if (!g_model || !g_ctx || !g_vocab) return json_error("model not loaded");

    // Same manual legacy Gemma turn format as the vision path (works around b13435 template crash).
    std::string prompt;
    prompt.reserve(system_prompt.size() + user_prompt.size() + 96);
    prompt += "<start_of_turn>user\n";
    prompt += system_prompt;
    prompt += "\n\n";
    prompt += user_prompt;
    prompt += "<end_of_turn>\n<start_of_turn>model\n";

    int32_t n_prompt = -llama_tokenize(g_vocab, prompt.c_str(), (int32_t) prompt.size(), nullptr, 0, true, true);
    if (n_prompt <= 0) return json_error("tokenize failed");
    std::vector<llama_token> toks((size_t) n_prompt);
    int32_t got = llama_tokenize(g_vocab, prompt.c_str(), (int32_t) prompt.size(), toks.data(), n_prompt, true, true);
    if (got < 0) return json_error("tokenize failed");
    toks.resize((size_t) got);

    const int n_ctx = 4096;
    int max_gen = max_tokens > 0 ? max_tokens : 320;
    if (max_gen > n_ctx / 2) max_gen = n_ctx / 2;
    if ((int) toks.size() + max_gen + 8 > n_ctx) {
        int keep = n_ctx - max_gen - 8;
        if (keep < 64) return json_error("prompt too long");
        toks.resize((size_t) keep);
    }

    llama_memory_clear(llama_get_memory(g_ctx), true);
    const long long t_start = now_ms();
    llama_pos n_past = 0;
    const int32_t n_batch = 512;
    for (size_t off = 0; off < toks.size(); off += (size_t) n_batch) {
        int32_t chunk = (int32_t) std::min<size_t>((size_t) n_batch, toks.size() - off);
        llama_batch batch = llama_batch_init(chunk, 0, 1);
        for (int32_t i = 0; i < chunk; i++) {
            batch.token[i] = toks[off + (size_t) i];
            batch.pos[i] = n_past + i;
            batch.n_seq_id[i] = 1;
            batch.seq_id[i][0] = 0;
            batch.logits[i] = (off + (size_t) i == toks.size() - 1) ? 1 : 0;
        }
        batch.n_tokens = chunk;
        int32_t rc = llama_decode(g_ctx, batch);
        llama_batch_free(batch);
        if (rc != 0) return json_error("prompt decode failed: " + std::to_string(rc));
        n_past += chunk;
    }
    const long long prefill_ms = now_ms() - t_start;

    llama_sampler * smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (!grammar_str.empty()) {
        llama_sampler * gs = llama_sampler_init_grammar(g_vocab, grammar_str.c_str(), "root");
        if (gs) llama_sampler_chain_add(smpl, gs);
        else LOGI("generate: grammar rejected, falling back to unconstrained decode");
    }
    llama_sampler_chain_add(smpl, llama_sampler_init_greedy());

    llama_batch batch = llama_batch_init(1, 0, 1);
    std::string out;
    out.reserve(1024);
    int produced = 0;
    bool json_started = false;
    bool in_str = false;
    bool esc = false;
    int depth = 0;
    for (int i = 0; i < max_gen; i++) {
        llama_token id = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(g_vocab, id)) break;
        char buf[256];
        int n = llama_token_to_piece(g_vocab, id, buf, (int32_t) sizeof(buf), 0, true);
        if (n > 0) {
            out.append(buf, (size_t) n);
            for (int k = 0; k < n; k++) {
                char c = buf[k];
                if (!json_started) {
                    if (c == '{') { json_started = true; depth = 1; }
                } else if (in_str) {
                    if (esc) esc = false;
                    else if (c == '\\') esc = true;
                    else if (c == '"') in_str = false;
                } else if (c == '"') {
                    in_str = true;
                } else if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                }
            }
        }
        produced++;
        if (json_started && depth <= 0 && !in_str) break;
        batch.n_tokens = 1;
        batch.token[0] = id;
        batch.pos[0] = n_past++;
        batch.n_seq_id[0] = 1;
        batch.seq_id[0][0] = 0;
        batch.logits[0] = 1;
        if (llama_decode(g_ctx, batch) != 0) break;
    }
    llama_batch_free(batch);
    llama_sampler_free(smpl);
    LOGI("generate prompt_tokens=%zu generated=%d bytes=%zu prefill_ms=%lld total_ms=%lld",
         toks.size(), produced, out.size(), prefill_ms, now_ms() - t_start);
    if (out.empty()) return json_error("empty generation");
    return out;
}

// Free-form chat generation (Phase 34): same Gemma model, sampling + clean EOG stop,
// used by the Smart Coach to answer Arabic fitness/nutrition questions.
std::string generate_free(const std::string & system_prompt, const std::string & user_prompt,
                          const std::string & grammar_str, int max_tokens,
                          float temperature, float top_p, int top_k, unsigned int seed) {
    if (!g_model || !g_ctx || !g_vocab) return json_error("model not loaded");

    std::string prompt;
    prompt.reserve(system_prompt.size() + user_prompt.size() + 96);
    prompt += "<start_of_turn>user\n";
    prompt += system_prompt;
    prompt += "\n\n";
    prompt += user_prompt;
    prompt += "<end_of_turn>\n<start_of_turn>model\n";

    int32_t n_prompt = -llama_tokenize(g_vocab, prompt.c_str(), (int32_t) prompt.size(), nullptr, 0, true, true);
    if (n_prompt <= 0) return json_error("tokenize failed");
    std::vector<llama_token> toks((size_t) n_prompt);
    int32_t got = llama_tokenize(g_vocab, prompt.c_str(), (int32_t) prompt.size(), toks.data(), n_prompt, true, true);
    if (got < 0) return json_error("tokenize failed");
    toks.resize((size_t) got);

    const int n_ctx = 4096;
    int max_gen = max_tokens > 0 ? max_tokens : 360;
    if ((int) toks.size() + max_gen + 8 > n_ctx) {
        max_gen = n_ctx - 8 - (int) toks.size();
        if (max_gen < 24) return json_error("prompt too long");
        LOGI("generate_free prompt_tokens=%zu reduced max_gen=%d", toks.size(), max_gen);
    }

    llama_memory_clear(llama_get_memory(g_ctx), true);
    const long long t_start = now_ms();
    llama_pos n_past = 0;
    const int32_t n_batch = 512;
    for (size_t off = 0; off < toks.size(); off += (size_t) n_batch) {
        int32_t chunk = (int32_t) std::min<size_t>((size_t) n_batch, toks.size() - off);
        llama_batch batch = llama_batch_init(chunk, 0, 1);
        for (int32_t i = 0; i < chunk; i++) {
            batch.token[i] = toks[off + (size_t) i];
            batch.pos[i] = n_past + i;
            batch.n_seq_id[i] = 1;
            batch.seq_id[i][0] = 0;
            batch.logits[i] = (off + (size_t) i == toks.size() - 1) ? 1 : 0;
        }
        batch.n_tokens = chunk;
        int32_t rc = llama_decode(g_ctx, batch);
        llama_batch_free(batch);
        if (rc != 0) return json_error("prompt decode failed: " + std::to_string(rc));
        n_past += chunk;
    }
    const long long prefill_ms = now_ms() - t_start;

    llama_sampler * smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (!grammar_str.empty()) {
        llama_sampler * gs = llama_sampler_init_grammar(g_vocab, grammar_str.c_str(), "root");
        if (gs) llama_sampler_chain_add(smpl, gs);
    }
    if (temperature <= 0.0f) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        if (top_k > 0) llama_sampler_chain_add(smpl, llama_sampler_init_top_k(top_k));
        if (top_p > 0.0f && top_p < 1.0f) llama_sampler_chain_add(smpl, llama_sampler_init_top_p(top_p, 1));
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist((uint32_t) seed));
    }

    llama_batch batch = llama_batch_init(1, 0, 1);
    std::string out;
    out.reserve(2048);
    int produced = 0;
    for (int i = 0; i < max_gen; i++) {
        llama_token id = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(g_vocab, id)) break;
        char buf[256];
        int n = llama_token_to_piece(g_vocab, id, buf, (int32_t) sizeof(buf), 0, true);
        if (n > 0) {
            // Do not echo control turns if the tokenizer doesn't treat them as EOG.
            std::string piece(buf, (size_t) n);
            if (piece.find("<end_of_turn>") != std::string::npos ||
                piece.find("<start_of_turn>") != std::string::npos) break;
            out.append(piece);
        }
        produced++;
        batch.n_tokens = 1;
        batch.token[0] = id;
        batch.pos[0] = n_past++;
        batch.n_seq_id[0] = 1;
        batch.seq_id[0][0] = 0;
        batch.logits[0] = 1;
        if (llama_decode(g_ctx, batch) != 0) break;
    }
    llama_batch_free(batch);
    llama_sampler_free(smpl);
    LOGI("generate_free prompt_tokens=%zu generated=%d bytes=%zu prefill_ms=%lld total_ms=%lld",
         toks.size(), produced, out.size(), prefill_ms, now_ms() - t_start);
    if (out.empty()) return json_error("empty generation");
    return out;
}

long long now_ms() {
    using namespace std::chrono;
    return duration_cast<milliseconds>(steady_clock::now().time_since_epoch()).count();
}

void free_loaded() {
    if (g_mctx) { mtmd_free(g_mctx); g_mctx = nullptr; }
    if (g_grammar) { llama_sampler_free(g_grammar); g_grammar = nullptr; }
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
    g_vocab = nullptr;
    g_model_path.clear();
    g_mmproj_path.clear();
}

std::string json_error(const std::string & msg) {
    std::string esc;
    for (char c : msg) {
        if (c == '"' || c == '\\') { esc += '\\'; esc += c; }
        else if (c == '\n') esc += "\\n";
        else if ((unsigned char) c >= 0x20) esc += c;
    }
    return "{\"error\":\"" + esc + "\"}";
}

bool ensure_loaded(const std::string & model_path, const std::string & mmproj_path, int threads, int image_max_tokens, std::string & err) {
    if (threads <= 0) threads = 4;
    if (image_max_tokens <= 0) image_max_tokens = 280;
    if (image_max_tokens < 32) image_max_tokens = 32;
    if (image_max_tokens > 560) image_max_tokens = 560;
    if (g_model && g_ctx && g_mctx && g_model_path == model_path && g_mmproj_path == mmproj_path && g_image_max_tokens == image_max_tokens) return true;
    free_loaded();
    if (!g_backend_init) { llama_backend_init(); g_backend_init = true; }

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(model_path.c_str(), mparams);
    if (!g_model) { err = "failed to load model: " + model_path; return false; }
    g_vocab = llama_model_get_vocab(g_model);

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = 4096;
    cparams.n_batch = 512;
    cparams.n_ubatch = 512;
    cparams.n_threads = threads;
    cparams.n_threads_batch = threads;
    g_ctx = llama_init_from_model(g_model, cparams);
    if (!g_ctx) { err = "failed to create llama context"; free_loaded(); return false; }

    mtmd_context_params mp = mtmd_context_params_default();
    mp.use_gpu = false;
    mp.print_timings = false;
    mp.n_threads = threads;
    mp.warmup = false;
    mp.image_max_tokens = image_max_tokens;
    g_mctx = mtmd_init_from_file(mmproj_path.c_str(), g_model, mp);
    if (!g_mctx) { err = "failed to load mmproj: " + mmproj_path; free_loaded(); return false; }

    g_grammar = llama_sampler_init_grammar(g_vocab, k_json_grammar, "root");
    if (g_grammar) llama_sampler_reset(g_grammar);
    LOGI("grammar=%s", g_grammar ? "ready" : "unavailable");

    g_model_path = model_path;
    g_mmproj_path = mmproj_path;
    g_image_max_tokens = image_max_tokens;
    LOGI("loaded model=%s mmproj=%s threads=%d image_max_tokens=%d", model_path.c_str(), mmproj_path.c_str(), threads, image_max_tokens);
    return true;
}

std::string analyze_locked(const std::string & image_path, const std::string & system_prompt,
                           const std::string & user_prompt, int max_tokens) {
    const std::string marker = mtmd_default_marker();

    // Manual legacy Gemma turn formatting (tested workaround for b13435 Gemma-4 template crash):
    // <start_of_turn>user\n{SYS}\n\n{marker}{USER}<end_of_turn>\n<start_of_turn>model\n
    std::string prompt;
    prompt.reserve(system_prompt.size() + user_prompt.size() + 96);
    prompt += "<start_of_turn>user\n";
    prompt += system_prompt;
    prompt += "\n\n";
    prompt += marker;
    prompt += user_prompt;
    prompt += "<end_of_turn>\n<start_of_turn>model\n";

    // Load the image through libmtmd (JPEG/PNG) and split the prompt around the media marker.
    mtmd_helper_init_opt iopt = mtmd_helper_init_opt_default();
    mtmd_helper_bitmap_wrapper bmp = mtmd_helper_bitmap_init_from_file(g_mctx, image_path.c_str(), false, iopt);
    if (!bmp.bitmap) return json_error("failed to decode image: " + image_path);

    std::vector<std::string> segments;
    size_t start = 0, pos;
    while ((pos = prompt.find(marker, start)) != std::string::npos) {
        segments.push_back(prompt.substr(start, pos - start));
        start = pos + marker.size();
    }
    segments.push_back(prompt.substr(start));
    if (segments.size() != 2) {
        mtmd_bitmap_free(bmp.bitmap);
        return json_error("unexpected media marker count");
    }
    std::vector<mtmd_input_text> texts(2);
    texts[0] = { segments[0].data(), segments[0].size(), false, true };
    texts[1] = { segments[1].data(), segments[1].size(), false, true };
    std::vector<mtmd_input_part> parts;
    parts.push_back({ &texts[0], nullptr });
    parts.push_back({ nullptr, bmp.bitmap });
    parts.push_back({ &texts[1], nullptr });
    std::vector<const mtmd_input_part *> parts_ptr;
    for (auto & p : parts) parts_ptr.push_back(&p);

    mtmd_input_chunks * chunks = mtmd_input_chunks_init();
    int32_t tr = mtmd_tokenize_from_parts(g_mctx, chunks, parts_ptr.data(), parts_ptr.size(), true);
    mtmd_bitmap_free(bmp.bitmap);
    if (tr != 0) {
        mtmd_input_chunks_free(chunks);
        return json_error("mtmd_tokenize_from_parts failed: " + std::to_string(tr));
    }

    const long long t_start = now_ms();
    llama_memory_clear(llama_get_memory(g_ctx), true);
    llama_pos n_past = 0;
    const int32_t n_batch = 512;
    const size_t n_chunks = mtmd_input_chunks_size(chunks);
    int32_t image_tokens = 0;
    for (size_t i = 0; i < n_chunks; i++) {
        const mtmd_input_chunk * chunk = mtmd_input_chunks_get(chunks, i);
        if (mtmd_input_chunk_get_type(chunk) == MTMD_INPUT_CHUNK_TYPE_TEXT) {
            llama_pos new_n_past = n_past;
            int32_t rc = mtmd_helper_eval_chunk_single(g_mctx, g_ctx, chunk, n_past, 0, n_batch,
                                                       i == n_chunks - 1, &new_n_past);
            if (rc != 0) {
                mtmd_input_chunks_free(chunks);
                return json_error("text chunk eval failed: " + std::to_string(rc));
            }
            n_past = new_n_past;
        } else {
            image_tokens += mtmd_input_chunk_get_n_tokens(chunk);
            mtmd_batch * mb = mtmd_batch_init(g_mctx);
            int32_t rc = mtmd_batch_add_chunk(mb, chunk);
            if (rc == 0) rc = mtmd_batch_encode(mb);
            float * embd = rc == 0 ? mtmd_batch_get_output_embd(mb, chunk) : nullptr;
            if (rc != 0 || !embd) {
                mtmd_batch_free(mb);
                mtmd_input_chunks_free(chunks);
                return json_error("image encode failed: " + std::to_string(rc));
            }
            llama_pos new_n_past = n_past;
            rc = mtmd_helper_decode_image_chunk(g_mctx, g_ctx, chunk, embd, n_past, 0, n_batch,
                                                &new_n_past, nullptr, nullptr);
            mtmd_batch_free(mb);
            if (rc != 0) {
                mtmd_input_chunks_free(chunks);
                return json_error("image chunk decode failed: " + std::to_string(rc));
            }
            n_past = new_n_past;
        }
    }
    mtmd_input_chunks_free(chunks);
    const long long prefill_ms = now_ms() - t_start;
    LOGI("prefill_ms=%lld tokens=%d image_tokens=%d", prefill_ms, (int) n_past, (int) image_tokens);

    // Greedy decoding constrained by the closed JSON grammar until the object closes / EOG / max_tokens.
    llama_sampler * smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (g_grammar) {
        llama_sampler * gs = llama_sampler_clone(g_grammar);
        if (gs) llama_sampler_chain_add(smpl, gs);
    }
    llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    llama_batch batch = llama_batch_init(1, 0, 0);
    std::string out;
    out.reserve(1024);
    int produced = 0;
    bool json_started = false;
    bool in_str = false;
    bool esc = false;
    int depth = 0;
    for (int i = 0; i < max_tokens; i++) {
        llama_token id = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(g_vocab, id)) break;
        char buf[256];
        int n = llama_token_to_piece(g_vocab, id, buf, (int32_t) sizeof(buf), 0, true);
        if (n > 0) {
            out.append(buf, (size_t) n);
            for (int k = 0; k < n; k++) {
                char c = buf[k];
                if (!json_started) {
                    if (c == '{') { json_started = true; depth = 1; }
                } else if (in_str) {
                    if (esc) esc = false;
                    else if (c == '\\') esc = true;
                    else if (c == '"') in_str = false;
                } else if (c == '"') {
                    in_str = true;
                } else if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) { break; }
                }
            }
        }
        produced++;
        if (json_started && depth == 0) break;
        batch.n_tokens = 1;
        batch.token[0] = id;
        batch.pos[0] = n_past++;
        batch.n_seq_id[0] = 1;
        batch.seq_id[0][0] = 0;
        batch.logits[0] = 1;
        if (llama_decode(g_ctx, batch) != 0) break;
    }
    llama_batch_free(batch);
    llama_sampler_free(smpl);
    const long long decode_ms = now_ms() - t_start - prefill_ms;
    LOGI("generated %d tokens (%zu bytes) decode_ms=%lld prefill_ms=%lld", produced, out.size(), decode_ms, prefill_ms);
    return out;
}

std::string jstr(JNIEnv * env, jstring s) {
    if (!s) return "";
    const char * c = env->GetStringUTFChars(s, nullptr);
    std::string out = c ? c : "";
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_VlmBridge_nativeAnalyze(
        JNIEnv * env, jclass,
        jstring j_model, jstring j_mmproj, jstring j_image,
        jstring j_system, jstring j_user, jint max_tokens, jint threads, jint image_max_tokens) {
    std::string model = jstr(env, j_model);
    std::string mmproj = jstr(env, j_mmproj);
    std::string image = jstr(env, j_image);
    std::string system = jstr(env, j_system);
    std::string user = jstr(env, j_user);

    std::lock_guard<std::mutex> lock(g_mutex);
    std::string err;
    try {
        if (!ensure_loaded(model, mmproj, threads, image_max_tokens, err)) return env->NewStringUTF(json_error(err).c_str());
        std::string result = analyze_locked(image, system, user, max_tokens > 0 ? max_tokens : 230);
        return env->NewStringUTF(result.c_str());
    } catch (const std::exception & e) {
        return env->NewStringUTF(json_error(std::string("exception: ") + e.what()).c_str());
    } catch (...) {
        return env->NewStringUTF(json_error("unknown native exception").c_str());
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_VlmBridge_nativeGenerate(
        JNIEnv * env, jclass,
        jstring j_model, jstring j_mmproj, jstring j_system, jstring j_user,
        jstring j_grammar, jint max_tokens, jint threads) {
    std::string model = jstr(env, j_model);
    std::string mmproj = jstr(env, j_mmproj);
    std::string system = jstr(env, j_system);
    std::string user = jstr(env, j_user);
    std::string grammar = jstr(env, j_grammar);

    std::lock_guard<std::mutex> lock(g_mutex);
    std::string err;
    try {
        if (!ensure_loaded(model, mmproj, threads > 0 ? threads : 4, 280, err)) {
            return env->NewStringUTF(json_error(err).c_str());
        }
        std::string result = generate_locked(system, user, grammar, max_tokens > 0 ? max_tokens : 320);
        return env->NewStringUTF(result.c_str());
    } catch (const std::exception & e) {
        return env->NewStringUTF(json_error(std::string("exception: ") + e.what()).c_str());
    } catch (...) {
        return env->NewStringUTF(json_error("unknown native exception").c_str());
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_VlmBridge_nativeGenerateSampled(
        JNIEnv * env, jclass,
        jstring j_model, jstring j_mmproj, jstring j_system, jstring j_user,
        jstring j_grammar, jint max_tokens, jint threads,
        jfloat temperature, jfloat top_p, jint top_k, jlong seed) {
    std::string model = jstr(env, j_model);
    std::string mmproj = jstr(env, j_mmproj);
    std::string system = jstr(env, j_system);
    std::string user = jstr(env, j_user);
    std::string grammar = jstr(env, j_grammar);

    std::lock_guard<std::mutex> lock(g_mutex);
    std::string err;
    try {
        if (!ensure_loaded(model, mmproj, threads > 0 ? threads : 4, 280, err)) {
            return env->NewStringUTF(json_error(err).c_str());
        }
        std::string result = generate_free(system, user, grammar, max_tokens > 0 ? max_tokens : 360,
                                           temperature, top_p, top_k, (unsigned int) (seed & 0xffffffffLL));
        return env->NewStringUTF(result.c_str());
    } catch (const std::exception & e) {
        return env->NewStringUTF(json_error(std::string("exception: ") + e.what()).c_str());
    } catch (...) {
        return env->NewStringUTF(json_error("unknown native exception").c_str());
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_VlmBridge_nativeRelease(JNIEnv * env, jclass) {
    std::lock_guard<std::mutex> lock(g_mutex);
    free_loaded();
    return env->NewStringUTF("ok");
}

extern "C" JNIEXPORT jstring JNICALL
Java_me_rn0x_qiwam_ai_VlmBridge_nativeVersion(JNIEnv * env, jclass) {
    return env->NewStringUTF("llama.cpp b13435 + mtmd / QIWAM Gemma 4 E2B bridge 2.2 (vision visible+hidden JSON + text meal ideation + sampled coach chat)");
}
