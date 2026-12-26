// The only code Zygisk maps into app processes. Deliberately tiny and free of static constructors:
// for anything that is not Zalith Launcher 2 it unloads itself before the app starts.
#include <android/log.h>
#include <dlfcn.h>
#include <jni.h>

#include <cstdio>
#include <cstring>
#include <string>

#include "zygisk.hpp"

namespace {

constexpr const char* kTargets[] = {"com.movtery.zalithlauncher.v2", "com.movtery.zalithlauncher.v2.debug"};

using Rescan = void (*)();
Rescan g_rescan = nullptr;
jstring (*g_native_load)(JNIEnv*, jclass, jstring, jobject, jclass) = nullptr;

// Runtime.nativeLoad backs System.loadLibrary: newly loaded launcher libraries get hooked too.
jstring hooked_native_load(JNIEnv* env, jclass clazz, jstring file, jobject loader, jclass caller) {
    jstring error = g_native_load(env, clazz, file, loader, caller);
    if (g_rescan) g_rescan();
    return error;
}

bool is_target(const std::string& process) {
    for (const char* target : kTargets) {
        const size_t length = strlen(target);
        if (process.compare(0, length, target) == 0 &&
            (process.size() == length || process[length] == ':')) {
            return true;
        }
    }
    return false;
}

bool config_enabled(const std::string& dir) {
    FILE* file = fopen((dir + "config").c_str(), "re");
    if (!file) return false;
    char line[256];
    bool enabled = false;
    while (fgets(line, sizeof line, file)) {
        if (strncmp(line, "enabled=1", 9) == 0) enabled = true;
    }
    fclose(file);
    return enabled;
}

class VulithModule : public zygisk::ModuleBase {
public:
    void onLoad(zygisk::Api* api, JNIEnv* env) override {
        api_ = api;
        env_ = env;
    }

    void preAppSpecialize(zygisk::AppSpecializeArgs* args) override {
        process_ = text(args->nice_name);
        if (!is_target(process_)) {
            api_->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
            return;
        }
        target_ = true;
        data_dir_ = text(args->app_data_dir);
        JNINativeMethod method = {
            "nativeLoad", "(Ljava/lang/String;Ljava/lang/ClassLoader;Ljava/lang/Class;)Ljava/lang/String;",
            reinterpret_cast<void*>(hooked_native_load)};
        api_->hookJniNativeMethods(env_, "java/lang/Runtime", &method, 1);
        g_native_load = reinterpret_cast<decltype(g_native_load)>(method.fnPtr);
    }

    // The process now runs as the launcher itself and can only read the launcher's own files.
    void postAppSpecialize(const zygisk::AppSpecializeArgs*) override {
        if (!target_ || data_dir_.empty()) return;
        const std::string dir = data_dir_ + "/files/vulith/";
        if (!config_enabled(dir)) return;
        void* helper = dlopen((dir + "libvulith_loader.so").c_str(), RTLD_NOW | RTLD_LOCAL);
        if (!helper) {
            __android_log_print(ANDROID_LOG_ERROR, "VULITH", "helper not loaded: %s", dlerror());
            return;
        }
        const auto start = reinterpret_cast<void (*)(const char*, const char*)>(dlsym(helper, "vulith_start"));
        const auto rescan = reinterpret_cast<Rescan>(dlsym(helper, "vulith_rescan"));
        if (start && rescan) {
            start(dir.c_str(), process_.c_str());
            g_rescan = rescan;
        }
    }

    void preServerSpecialize(zygisk::ServerSpecializeArgs*) override {
        api_->setOption(zygisk::Option::DLCLOSE_MODULE_LIBRARY);
    }

private:
    std::string text(jstring value) {
        if (!value) return {};
        const char* chars = env_->GetStringUTFChars(value, nullptr);
        std::string out = chars ? chars : "";
        if (chars) env_->ReleaseStringUTFChars(value, chars);
        return out;
    }

    zygisk::Api* api_ = nullptr;
    JNIEnv* env_ = nullptr;
    std::string process_, data_dir_;
    bool target_ = false;
};

}  // namespace

REGISTER_ZYGISK_MODULE(VulithModule)
