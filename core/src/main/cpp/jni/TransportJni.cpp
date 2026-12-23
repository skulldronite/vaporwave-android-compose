#include "jni/NativeHandle.h"

// The bridge for NativeTransport.kt: the calls that steer a running engine.

#define VW_JNI(returnType, name) \
  extern "C" JNIEXPORT returnType JNICALL Java_com_vui_vaporwave_service_engine_NativeTransport_##name

VW_JNI(void, nativePlay)(JNIEnv* /*env*/, jobject /*self*/, jlong handle) {
  Native* native = From(handle);
  native->engine.play();
  native->output.ensureRunning();
}

VW_JNI(void, nativePause)(JNIEnv* /*env*/, jobject /*self*/, jlong handle) { From(handle)->engine.pause(); }

VW_JNI(void, nativeSeek)(JNIEnv* /*env*/, jobject /*self*/, jlong handle, jdouble seconds) {
  From(handle)->engine.seek(seconds);
}

VW_JNI(void, nativeSetSpeed)(JNIEnv* /*env*/, jobject /*self*/, jlong handle, jfloat speed) {
  From(handle)->engine.setSpeed(speed);
}

VW_JNI(void, nativeSetPitch)(JNIEnv* /*env*/, jobject /*self*/, jlong handle, jfloat pitch) {
  From(handle)->engine.setPitch(pitch);
}

VW_JNI(void, nativeSetDucked)(JNIEnv* /*env*/, jobject /*self*/, jlong handle, jboolean ducked) {
  From(handle)->output.setDucked(ducked == JNI_TRUE);
}
