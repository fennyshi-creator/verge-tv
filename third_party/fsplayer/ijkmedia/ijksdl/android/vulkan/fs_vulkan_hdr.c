#include "fs_vulkan_hdr.h"

int fs_vulkan_pick_hdr10(const FsVkSurfaceFormat *formats, int count, FsVkSurfaceFormat *out)
{
    static const int prefer[] = {
        FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32,
        FS_VK_FORMAT_A2R10G10B10_UNORM_PACK32,
    };
    int pass, i;

    if (!formats || count <= 0 || !out)
        return 0;
    for (pass = 0; pass < 2; pass++) {
        for (i = 0; i < count; i++) {
            if (formats[i].format == prefer[pass] &&
                formats[i].color_space == FS_VK_COLOR_SPACE_HDR10_ST2084_EXT) {
                *out = formats[i];
                return 1;
            }
        }
    }
    return 0;
}

const char *fs_vulkan_format_name(int format)
{
    switch (format) {
    case FS_VK_FORMAT_R8G8B8A8_UNORM: return "R8G8B8A8_UNORM";
    case FS_VK_FORMAT_B8G8R8A8_UNORM: return "B8G8R8A8_UNORM";
    case FS_VK_FORMAT_A2R10G10B10_UNORM_PACK32: return "A2R10G10B10_UNORM_PACK32";
    case FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32: return "A2B10G10R10_UNORM_PACK32";
    default: return "other";
    }
}

int fs_vulkan_hdr_requested(int field_value, int option_present, const char *option_value)
{
    if (option_present)
        return option_value && option_value[0] == '1' && option_value[1] == '\0';
    return field_value ? 1 : 0;
}

const char *fs_vulkan_colorspace_name(int color_space)
{
    switch (color_space) {
    case FS_VK_COLOR_SPACE_SRGB_NONLINEAR_KHR: return "SRGB_NONLINEAR";
    case FS_VK_COLOR_SPACE_HDR10_ST2084_EXT: return "HDR10_ST2084";
    default: return "other";
    }
}
