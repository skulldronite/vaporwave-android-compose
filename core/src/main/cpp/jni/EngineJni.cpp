#include "decode/DecoderFactory.h"
#include "jni/NativeHandle.h"

#include <jni.h>

#include <memory>
#include <string>

// The bridge between NativeBridge.kt and the engine. Every call is a thin pass-through: the engine itself
// is thread-safe for these calls, and nothing here ever calls back into Kotlin.

namespace {

// Bumped whenever the Kotlin side and the native side must be rebuilt together.
constexpr jint kNativeApiVersion = 5;
constexpr uint32_t kEngineRate = 48000;

constexpr jdouble kFlagPlaying = 1;
constexpr jdouble kFlagHasTrack = 2;
constexpr jdouble kFlagLoading = 4;
constexpr jdouble kEventEnded = 1;
constexpr jdouble kEventLoadFailed = 2;

std::string ToString(JNIEnv* env, jstring text) {
  if (text == nullptr) return {};
  const char* chars = env->GetStringUTFChars(text, nullptr);
  if (chars == nullptr) return {};
  std::string result(chars);
  env->ReleaseStringUTFChars(text, chars);
  return result;
}

}  // namespace

#define VW_JNI(returnType, name) \
  extern "C" JNIEXPORT returnType JNICALL Java_com_vui_vaporwave_service_engine_NativeBridge_##name

VW_JNI(jint, nativeApiVersion)(JNIEnv* /*env*/, jobject /*self*/) { return kNativeApiVersion; }

VW_JNI(jlong, nativeCreate)(JNIEnv* /*env*/, jobject /*self*/) {
  auto native = std::make_unique<Native>();
  native->engine.setDecoderOpener(vw::OpenDecoder);
  if (!native->engine.init(kEngineRate)) return 0;
  return reinterpret_cast<jlong>(native.release());
}

VW_JNI(void, nativeDestroy)(JNIEnv* /*env*/, jobject /*self*/, jlong handle) {
  std::unique_ptr<Native> native(From(handle));
  if (!native) return;
  native->output.close();
  native->engine.shutdown();
}

VW_JNI(jboolean, nativeEnsureOutput)(JNIEnv* /*env*/, jobject /*self*/, jlong handle) {
  return From(handle)->output.ensureRunning() ? JNI_TRUE : JNI_FALSE;
}

VW_JNI(void, nativeLoad)(JNIEnv* env, jobject /*self*/, jlong handle, jint fd, jlong offset, jlong length,
                         jstring mime, jstring name, jdouble hintSec, jdouble startSec, jboolean autoplay) {
  vw::TrackSource source;
  source.fd = vw::FdHandle(fd);
  source.offset = offset;
  source.length = length;
  source.mime = ToString(env, mime);
  source.name = ToString(env, name);
  Native* native = From(handle);
  native->engine.load(std::move(source), hintSec, startSec, autoplay == JNI_TRUE);
  if (autoplay == JNI_TRUE) native->output.ensureRunning();
}

VW_JNI(void, nativeClear)(JNIEnv* /*env*/, jobject /*self*/, jlong handle) { From(handle)->engine.clear(); }

VW_JNI(jdouble, nativePosition)(JNIEnv* /*env*/, jobject /*self*/, jlong handle) {
  return From(handle)->engine.position();
}

// out: [0] position s, [1] duration s, [2] flags, [3] underruns, [4] audio session id, [5] events (consumed)
VW_JNI(void, nativeSnapshot)(JNIEnv* env, jobject /*self*/, jlong handle, jdoubleArray out) {
  if (out == nullptr || env->GetArrayLength(out) < 6) return;
  Native* native = From(handle);
  vw::AudioEngine& engine = native->engine;
  jdouble flags = 0;
  if (engine.playing()) flags += kFlagPlaying;
  if (engine.hasTrack()) flags += kFlagHasTrack;
  if (engine.loading()) flags += kFlagLoading;
  jdouble events = 0;
  if (engine.consumeTrackEnded()) events += kEventEnded;
  if (engine.consumeLoadFailed()) events += kEventLoadFailed;
  const jdouble values[6] = {engine.position(),
                             engine.duration(),
                             flags,
                             static_cast<jdouble>(engine.underruns()),
                             static_cast<jdouble>(native->output.sessionId()),
                             events};
  env->SetDoubleArrayRegion(out, 0, 6, values);
}

// Headless rendering for instrumented tests: pulls `frames` stereo frames as the device would.
VW_JNI(void, nativeRender)(JNIEnv* env, jobject /*self*/, jlong handle, jfloatArray out, jint frames) {
  if (out == nullptr || frames < 0 || frames > env->GetArrayLength(out) / 2) return;
  jfloat* data = env->GetFloatArrayElements(out, nullptr);
  if (data == nullptr) return;
  From(handle)->engine.render(data, static_cast<uint32_t>(frames));
  env->ReleaseFloatArrayElements(out, data, 0);
}
