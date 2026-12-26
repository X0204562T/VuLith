#include <adrenotools/driver.h>
#include <dlfcn.h>
#include <jni.h>

#include <string>

#include "vk_verify.h"

namespace {
std::string text(JNIEnv* env, jstring value) {
    const char* chars = env->GetStringUTFChars(value, nullptr);
    std::string out = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return out;
}
jstring failure(JNIEnv* env, const std::string& what) {
    vulith::VkReport report;
    const char* reason = dlerror();
    report.error = what + (reason ? std::string(": ") + reason : std::string());
    return env->NewStringUTF(vulith::to_json(report).c_str());
}
}  // namespace

// The selected package, loaded the same way the injected helper loads it.
extern "C" JNIEXPORT jstring JNICALL Java_dev_vulith_manager_NativeProbe_custom(
    JNIEnv* env, jobject, jstring hookDir, jstring driverDir, jstring driverName) {
    const std::string hooks = text(env, hookDir), dir = text(env, driverDir), name = text(env, driverName);
    void* loader = adrenotools_open_libvulkan(RTLD_NOW | RTLD_LOCAL, ADRENOTOOLS_DRIVER_CUSTOM, nullptr,
                                              hooks.c_str(), dir.c_str(), name.c_str(), nullptr, nullptr);
    if (!loader) return failure(env, "could not open a private Vulkan loader");
    return env->NewStringUTF(vulith::to_json(vulith::verify(loader, true)).c_str());
}

// The phone's stock driver, for comparison.
extern "C" JNIEXPORT jstring JNICALL Java_dev_vulith_manager_NativeProbe_system(JNIEnv* env, jobject) {
    void* loader = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (!loader) return failure(env, "could not open the system loader");
    return env->NewStringUTF(vulith::to_json(vulith::verify(loader, false)).c_str());
}
