#pragma once
#include <cstdint>
#include <string>

namespace vulith {

struct VkReport {
    bool ok = false;  // an instance was created and a physical device enumerated
    std::string error;
    std::string device_name, driver_name, driver_info;
    uint32_t driver_id = 0, api_version = 0;
    std::string render = "not tested";  // "passed" or "failed: ..."
};

/// True when the driver that answered is the phone's own (or cannot be identified).
bool is_vendor_driver(uint32_t driver_id);

/// Asks an already opened Vulkan loader which driver is really behind it.
VkReport verify(void* loader, bool render_test);
std::string to_json(const VkReport& report);

}  // namespace vulith
