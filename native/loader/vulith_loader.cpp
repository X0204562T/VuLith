// Loaded ONLY inside Zalith Launcher 2 processes, from the launcher's own data folder.
// It never touches system files: it swaps the Vulkan loader handle the launcher passes around in
// VULKAN_PTR for a private loader copy whose HAL driver is PanVK (libadrenotools).
#include <adrenotools/driver.h>
#include <android/log.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>
#include <vulkan/vulkan.h>

#include <cerrno>
#include <cinttypes>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <mutex>
#include <string>

#include "got_hook.h"
#include "vk_verify.h"

namespace {

std::string g_dir;      // /data/user/0/<package>/files/vulith/
std::string g_driver;   // driver library file name inside g_dir
std::string g_process;  // Android process name
std::once_flag g_once;
void* g_loader = nullptr;

void record(const char* code, const char* format, ...) {
    char message[512];
    va_list arguments;
    va_start(arguments, format);
    vsnprintf(message, sizeof message, format, arguments);
    va_end(arguments);
    __android_log_print(ANDROID_LOG_INFO, "VULITH", "%s %s", code, message);

    const std::string path = g_dir + "status.log";
    struct stat info{};
    if (stat(path.c_str(), &info) == 0 && info.st_size > 64 * 1024) truncate(path.c_str(), 0);
    if (FILE* file = fopen(path.c_str(), "ae")) {
        fprintf(file, "%ld %s %s[%d] %s\n", static_cast<long>(time(nullptr)), code, g_process.c_str(),
                getpid(), message);
        fclose(file);
    }
}

void load_driver() {
    // A marker left behind means the previous attempt killed the process: do not try again.
    const std::string marker = g_dir + "loading";
    if (access(marker.c_str(), F_OK) == 0) {
        record("SKIPPED", "the last load crashed this process; clear the crash flag in VULITH");
        return;
    }
    const int fd = open(marker.c_str(), O_CREAT | O_WRONLY | O_CLOEXEC, 0600);
    if (fd >= 0) close(fd);

    void* loader = adrenotools_open_libvulkan(RTLD_NOW | RTLD_LOCAL, ADRENOTOOLS_DRIVER_CUSTOM, nullptr,
                                              g_dir.c_str(), g_dir.c_str(), g_driver.c_str(), nullptr, nullptr);
    if (!loader) {
        const char* reason = dlerror();
        record("FAILED", "could not open a private Vulkan loader: %s", reason ? reason : "unknown error");
    } else {
        record("OPENED", "private Vulkan loader opened for %s", g_driver.c_str());
        const vulith::VkReport report = vulith::verify(loader, false);
        if (!report.ok) {
            record("FAILED", "Vulkan did not initialise: %s", report.error.c_str());
        } else if (vulith::is_vendor_driver(report.driver_id)) {
            record("FALLBACK", "the phone's own driver answered (%s), leaving the launcher alone",
                   report.device_name.c_str());
        } else {
            g_loader = loader;
            record("VERIFIED", "%s %s on %s, Vulkan %u.%u", report.driver_name.c_str(), report.driver_info.c_str(),
                   report.device_name.c_str(), VK_VERSION_MAJOR(report.api_version),
                   VK_VERSION_MINOR(report.api_version));
        }
    }
    unlink(marker.c_str());
}

int hooked_setenv(const char* name, const char* value, int overwrite);

bool is_launcher_library(const char* path) {
    return strstr(path, "/data/app/") && strstr(path, "com.movtery.zalithlauncher");
}

bool is_libjavacore(const char* path) {  // implements android.system.Os.setenv
    const size_t length = strlen(path);
    const char* suffix = "/libjavacore.so";
    const size_t suffix_length = strlen(suffix);
    return length >= suffix_length && strcmp(path + length - suffix_length, suffix) == 0;
}

void hook_launcher_libraries() {
    vulith::patch_imports(is_launcher_library, "setenv", reinterpret_cast<void*>(&hooked_setenv));
}

int hooked_setenv(const char* name, const char* value, int overwrite) {
    if (name && strcmp(name, "VULKAN_PTR") == 0) {
        std::call_once(g_once, load_driver);
        if (g_loader) {
            char address[2 * sizeof(void*) + 1];  // the launcher family reads it as bare hex
            snprintf(address, sizeof address, "%" PRIxPTR, reinterpret_cast<uintptr_t>(g_loader));
            record("SUBSTITUTED", "handed the verified loader to the launcher");
            return setenv(name, address, 1);
        }
    }
    const int result = setenv(name, value, overwrite);
    const int saved = errno;
    hook_launcher_libraries();  // launcher libraries can appear between calls
    errno = saved;
    return result;
}

}  // namespace

extern "C" __attribute__((visibility("default"))) void vulith_start(const char* dir, const char* process) {
    g_dir = dir;
    g_process = process;
    if (FILE* file = fopen((g_dir + "config").c_str(), "re")) {
        char line[256];
        while (fgets(line, sizeof line, file)) {
            if (strncmp(line, "driver=", 7) == 0) g_driver.assign(line + 7, strcspn(line + 7, "\r\n"));
        }
        fclose(file);
    }
    if (g_driver.empty() || g_driver.find('/') != std::string::npos) {
        g_driver.clear();
        record("FAILED", "the config names no usable driver");
        return;
    }
    if (vulith::patch_imports(is_libjavacore, "setenv", reinterpret_cast<void*>(&hooked_setenv)) == 0) {
        record("WARNING", "could not watch Os.setenv");
    }
    hook_launcher_libraries();
    record("HOOKED", "watching for the launcher's Vulkan setup");
}

extern "C" __attribute__((visibility("default"))) void vulith_rescan() {
    if (!g_driver.empty()) hook_launcher_libraries();
}
