#include <cstdlib>
extern "C" void set_variable(const char* value) { setenv("VULKAN_PTR", value, 1); }
