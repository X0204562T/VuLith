// Host test of the real GOT patcher: a RELRO library's setenv() import is redirected.
#include <dlfcn.h>

#include <cstdio>
#include <cstdlib>
#include <cstring>

#include "got_hook.h"

static int replaced_setenv(const char* name, const char*, int overwrite) {
    return setenv(name, "replaced", overwrite);
}
static bool match(const char* path) { return strstr(path, "libgot_target.so") != nullptr; }

#define CHECK(condition) \
    if (!(condition)) { fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #condition); return 1; }

int main(int argc, char** argv) {
    CHECK(argc == 2);
    void* library = dlopen(argv[1], RTLD_NOW);
    CHECK(library);
    const auto set_variable = reinterpret_cast<void (*)(const char*)>(dlsym(library, "set_variable"));
    CHECK(set_variable);
    set_variable("original");
    CHECK(strcmp(getenv("VULKAN_PTR"), "original") == 0);
    CHECK(vulith::patch_imports(match, "setenv", reinterpret_cast<void*>(&replaced_setenv)) == 1);
    set_variable("original");
    CHECK(strcmp(getenv("VULKAN_PTR"), "replaced") == 0);
    CHECK(vulith::patch_imports(match, "setenv", reinterpret_cast<void*>(&replaced_setenv)) == 0);
    puts("got_hook: ok");
    return 0;
}
