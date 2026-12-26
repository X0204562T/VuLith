#define VK_NO_PROTOTYPES
#include <vulkan/vulkan.h>

#include <dlfcn.h>

#include <cstdio>
#include <cstdlib>
#include <vector>

#include "vk_verify.h"

#define INSTANCE_FN(name) auto name = reinterpret_cast<PFN_##name>(gipa(instance, #name))
#define DEVICE_FN(name) auto name = reinterpret_cast<PFN_##name>(gdpa(device, #name))

namespace vulith {
namespace {

// Offscreen clear + copy back to the CPU: proves the driver can submit real GPU work.
std::string clear_and_readback(PFN_vkGetInstanceProcAddr gipa, VkInstance instance, VkPhysicalDevice gpu) {
    INSTANCE_FN(vkGetPhysicalDeviceQueueFamilyProperties);
    INSTANCE_FN(vkGetPhysicalDeviceMemoryProperties);
    INSTANCE_FN(vkCreateDevice);
    INSTANCE_FN(vkGetDeviceProcAddr);

    uint32_t families = 0;
    vkGetPhysicalDeviceQueueFamilyProperties(gpu, &families, nullptr);
    std::vector<VkQueueFamilyProperties> properties(families);
    vkGetPhysicalDeviceQueueFamilyProperties(gpu, &families, properties.data());
    uint32_t family = UINT32_MAX;
    for (uint32_t i = 0; i < families; ++i) {
        if (properties[i].queueFlags & VK_QUEUE_GRAPHICS_BIT) { family = i; break; }
    }
    if (family == UINT32_MAX) return "failed: no graphics queue";

    const float priority = 1.0f;
    VkDeviceQueueCreateInfo queue_info{VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO};
    queue_info.queueFamilyIndex = family;
    queue_info.queueCount = 1;
    queue_info.pQueuePriorities = &priority;
    VkDeviceCreateInfo device_info{VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO};
    device_info.queueCreateInfoCount = 1;
    device_info.pQueueCreateInfos = &queue_info;
    VkDevice device = VK_NULL_HANDLE;
    if (vkCreateDevice(gpu, &device_info, nullptr, &device) != VK_SUCCESS) return "failed: vkCreateDevice";
    const PFN_vkGetDeviceProcAddr gdpa = vkGetDeviceProcAddr;

    DEVICE_FN(vkGetDeviceQueue);        DEVICE_FN(vkCreateImage);          DEVICE_FN(vkGetImageMemoryRequirements);
    DEVICE_FN(vkAllocateMemory);        DEVICE_FN(vkBindImageMemory);      DEVICE_FN(vkCreateBuffer);
    DEVICE_FN(vkGetBufferMemoryRequirements);                              DEVICE_FN(vkBindBufferMemory);
    DEVICE_FN(vkCreateCommandPool);     DEVICE_FN(vkAllocateCommandBuffers); DEVICE_FN(vkBeginCommandBuffer);
    DEVICE_FN(vkCmdPipelineBarrier);    DEVICE_FN(vkCmdClearColorImage);   DEVICE_FN(vkCmdCopyImageToBuffer);
    DEVICE_FN(vkEndCommandBuffer);      DEVICE_FN(vkCreateFence);          DEVICE_FN(vkQueueSubmit);
    DEVICE_FN(vkWaitForFences);         DEVICE_FN(vkMapMemory);            DEVICE_FN(vkDestroyFence);
    DEVICE_FN(vkDestroyCommandPool);    DEVICE_FN(vkDestroyBuffer);        DEVICE_FN(vkDestroyImage);
    DEVICE_FN(vkFreeMemory);            DEVICE_FN(vkDestroyDevice);

    VkPhysicalDeviceMemoryProperties memory{};
    vkGetPhysicalDeviceMemoryProperties(gpu, &memory);
    auto memory_type = [&](uint32_t bits, VkMemoryPropertyFlags wanted) -> uint32_t {
        for (uint32_t i = 0; i < memory.memoryTypeCount; ++i) {
            if ((bits & (1u << i)) && (memory.memoryTypes[i].propertyFlags & wanted) == wanted) return i;
        }
        return UINT32_MAX;
    };

    VkImage image = VK_NULL_HANDLE;
    VkBuffer buffer = VK_NULL_HANDLE;
    VkDeviceMemory image_memory = VK_NULL_HANDLE, buffer_memory = VK_NULL_HANDLE;
    VkCommandPool pool = VK_NULL_HANDLE;
    VkFence fence = VK_NULL_HANDLE;
    std::string result;
    bool keep_device = false;

    do {
        VkImageCreateInfo image_info{VK_STRUCTURE_TYPE_IMAGE_CREATE_INFO};
        image_info.imageType = VK_IMAGE_TYPE_2D;
        image_info.format = VK_FORMAT_R8G8B8A8_UNORM;
        image_info.extent = {16, 16, 1};
        image_info.mipLevels = 1;
        image_info.arrayLayers = 1;
        image_info.samples = VK_SAMPLE_COUNT_1_BIT;
        image_info.usage = VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT |
                           VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
        if (vkCreateImage(device, &image_info, nullptr, &image) != VK_SUCCESS) { result = "failed: vkCreateImage"; break; }

        VkMemoryRequirements needs{};
        vkGetImageMemoryRequirements(device, image, &needs);
        VkMemoryAllocateInfo allocation{VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO};
        allocation.allocationSize = needs.size;
        allocation.memoryTypeIndex = memory_type(needs.memoryTypeBits, 0);
        if (vkAllocateMemory(device, &allocation, nullptr, &image_memory) != VK_SUCCESS ||
            vkBindImageMemory(device, image, image_memory, 0) != VK_SUCCESS) { result = "failed: image memory"; break; }

        VkBufferCreateInfo buffer_info{VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO};
        buffer_info.size = 16 * 16 * 4;
        buffer_info.usage = VK_BUFFER_USAGE_TRANSFER_DST_BIT;
        if (vkCreateBuffer(device, &buffer_info, nullptr, &buffer) != VK_SUCCESS) { result = "failed: vkCreateBuffer"; break; }
        vkGetBufferMemoryRequirements(device, buffer, &needs);
        allocation.allocationSize = needs.size;
        allocation.memoryTypeIndex = memory_type(
            needs.memoryTypeBits, VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
        if (vkAllocateMemory(device, &allocation, nullptr, &buffer_memory) != VK_SUCCESS ||
            vkBindBufferMemory(device, buffer, buffer_memory, 0) != VK_SUCCESS) { result = "failed: buffer memory"; break; }

        VkCommandPoolCreateInfo pool_info{VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO};
        pool_info.queueFamilyIndex = family;
        if (vkCreateCommandPool(device, &pool_info, nullptr, &pool) != VK_SUCCESS) { result = "failed: command pool"; break; }
        VkCommandBufferAllocateInfo command_info{VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO};
        command_info.commandPool = pool;
        command_info.commandBufferCount = 1;
        VkCommandBuffer commands = VK_NULL_HANDLE;
        if (vkAllocateCommandBuffers(device, &command_info, &commands) != VK_SUCCESS) { result = "failed: command buffer"; break; }
        VkCommandBufferBeginInfo begin{VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO};
        vkBeginCommandBuffer(commands, &begin);

        VkImageMemoryBarrier barrier{VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER};
        barrier.dstAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT;
        barrier.oldLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        barrier.newLayout = VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
        barrier.srcQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        barrier.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        barrier.image = image;
        barrier.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, 0,
                             0, nullptr, 0, nullptr, 1, &barrier);
        const VkClearColorValue colour{{0.25f, 0.5f, 0.75f, 1.0f}};
        vkCmdClearColorImage(commands, image, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, &colour, 1, &barrier.subresourceRange);
        barrier.srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT;
        barrier.dstAccessMask = VK_ACCESS_TRANSFER_READ_BIT;
        barrier.oldLayout = VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
        barrier.newLayout = VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL;
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, 0,
                             0, nullptr, 0, nullptr, 1, &barrier);
        VkBufferImageCopy region{};
        region.imageSubresource = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1};
        region.imageExtent = {16, 16, 1};
        vkCmdCopyImageToBuffer(commands, image, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, buffer, 1, &region);
        VkMemoryBarrier to_host{VK_STRUCTURE_TYPE_MEMORY_BARRIER};
        to_host.srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT;
        to_host.dstAccessMask = VK_ACCESS_HOST_READ_BIT;
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_HOST_BIT, 0,
                             1, &to_host, 0, nullptr, 0, nullptr);
        if (vkEndCommandBuffer(commands) != VK_SUCCESS) { result = "failed: recording"; break; }

        VkFenceCreateInfo fence_info{VK_STRUCTURE_TYPE_FENCE_CREATE_INFO};
        if (vkCreateFence(device, &fence_info, nullptr, &fence) != VK_SUCCESS) { result = "failed: fence"; break; }
        VkQueue queue = VK_NULL_HANDLE;
        vkGetDeviceQueue(device, family, 0, &queue);
        VkSubmitInfo submit{VK_STRUCTURE_TYPE_SUBMIT_INFO};
        submit.commandBufferCount = 1;
        submit.pCommandBuffers = &commands;
        if (vkQueueSubmit(queue, 1, &submit, fence) != VK_SUCCESS) { result = "failed: vkQueueSubmit"; break; }
        if (vkWaitForFences(device, 1, &fence, VK_TRUE, 5000000000ull) != VK_SUCCESS) {
            result = "failed: the GPU did not finish (hang or device lost)";
            keep_device = true;  // destroying objects still in use could crash
            break;
        }
        void* mapped = nullptr;
        if (vkMapMemory(device, buffer_memory, 0, VK_WHOLE_SIZE, 0, &mapped) != VK_SUCCESS) { result = "failed: map"; break; }
        const auto* pixel = static_cast<const uint8_t*>(mapped);
        const int expected[4] = {64, 128, 191, 255};
        result = "passed";
        for (int i = 0; i < 16 * 16 * 4; ++i) {
            if (std::abs(pixel[i] - expected[i % 4]) > 2) { result = "failed: wrong pixels came back"; break; }
        }
    } while (false);

    if (!keep_device) {
        vkDestroyFence(device, fence, nullptr);
        vkDestroyCommandPool(device, pool, nullptr);
        vkDestroyBuffer(device, buffer, nullptr);
        vkDestroyImage(device, image, nullptr);
        vkFreeMemory(device, buffer_memory, nullptr);
        vkFreeMemory(device, image_memory, nullptr);
        vkDestroyDevice(device, nullptr);
    }
    return result;
}

std::string escape(const std::string& text) {
    std::string out;
    for (const char c : text) {
        if (c == '"' || c == '\\') out += '\\';
        if (static_cast<unsigned char>(c) >= 0x20) out += c;
    }
    return out;
}

}  // namespace

bool is_vendor_driver(uint32_t id) {
    // VkDriverId: 0 unknown, 7 Imagination, 8 Qualcomm, 9 Arm, 21 Samsung (all proprietary).
    return id == 0 || id == 7 || id == 8 || id == 9 || id == 21;
}

VkReport verify(void* loader, bool render_test) {
    VkReport report;
    const auto gipa = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(loader, "vkGetInstanceProcAddr"));
    if (!gipa) { report.error = "the loader has no vkGetInstanceProcAddr"; return report; }
    const auto vkCreateInstance = reinterpret_cast<PFN_vkCreateInstance>(gipa(nullptr, "vkCreateInstance"));
    if (!vkCreateInstance) { report.error = "the loader has no vkCreateInstance"; return report; }

    VkApplicationInfo app{VK_STRUCTURE_TYPE_APPLICATION_INFO};
    app.pApplicationName = "vulith-verify";
    app.apiVersion = VK_API_VERSION_1_1;
    VkInstanceCreateInfo info{VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
    info.pApplicationInfo = &app;
    VkInstance instance = VK_NULL_HANDLE;
    const VkResult created = vkCreateInstance(&info, nullptr, &instance);
    if (created != VK_SUCCESS) { report.error = "vkCreateInstance returned " + std::to_string(created); return report; }

    INSTANCE_FN(vkDestroyInstance);
    INSTANCE_FN(vkEnumeratePhysicalDevices);
    INSTANCE_FN(vkGetPhysicalDeviceProperties2);
    uint32_t count = 1;
    VkPhysicalDevice gpu = VK_NULL_HANDLE;
    const VkResult listed = vkEnumeratePhysicalDevices(instance, &count, &gpu);
    if ((listed != VK_SUCCESS && listed != VK_INCOMPLETE) || count == 0) {
        report.error = "no physical device: the driver cannot talk to this GPU or kernel";
    } else {
        VkPhysicalDeviceDriverProperties driver{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DRIVER_PROPERTIES};
        VkPhysicalDeviceProperties2 properties{VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2, &driver};
        vkGetPhysicalDeviceProperties2(gpu, &properties);
        report.ok = true;
        report.device_name = properties.properties.deviceName;
        report.api_version = properties.properties.apiVersion;
        report.driver_id = static_cast<uint32_t>(driver.driverID);
        report.driver_name = driver.driverName;
        report.driver_info = driver.driverInfo;
        if (render_test) report.render = clear_and_readback(gipa, instance, gpu);
    }
    // After a GPU hang the instance is left alone; the probe process exits right afterwards.
    if (report.render.find("hang") == std::string::npos) vkDestroyInstance(instance, nullptr);
    return report;
}

std::string to_json(const VkReport& r) {
    return std::string("{\"ok\":") + (r.ok ? "true" : "false") + ",\"error\":\"" + escape(r.error) +
           "\",\"device\":\"" + escape(r.device_name) + "\",\"driver\":\"" + escape(r.driver_name) +
           "\",\"info\":\"" + escape(r.driver_info) + "\",\"driverId\":" + std::to_string(r.driver_id) +
           ",\"api\":\"" + std::to_string(VK_VERSION_MAJOR(r.api_version)) + "." +
           std::to_string(VK_VERSION_MINOR(r.api_version)) + "\",\"render\":\"" + escape(r.render) +
           "\",\"vendorDriver\":" + (is_vendor_driver(r.driver_id) ? "true" : "false") + "}";
}

}  // namespace vulith
