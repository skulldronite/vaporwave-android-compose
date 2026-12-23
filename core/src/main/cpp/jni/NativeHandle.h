#pragma once

#include "engine/AudioEngine.h"
#include "output/OboeOutput.h"

#include <jni.h>

// What the Kotlin side's handle points at, shared by the JNI files.
struct Native {
  Native() : output(engine) {}
  vw::AudioEngine engine;
  vw::OboeOutput output;
};

inline Native* From(jlong handle) { return reinterpret_cast<Native*>(handle); }
