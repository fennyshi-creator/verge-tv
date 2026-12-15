#include <stdio.h>
#include <string.h>

#include "fs_vulkan_hdr.h"

static int failures = 0;

static void expect_int(const char *name, int got, int want)
{
    if (got == want)
        return;
    fprintf(stderr, "FAIL %s: got %d want %d\n", name, got, want);
    failures++;
}

int main(void)
{
    FsVkSurfaceFormat out;
    FsVkSurfaceFormat only_sdr[] = {
        { FS_VK_FORMAT_R8G8B8A8_UNORM, FS_VK_COLOR_SPACE_SRGB_NONLINEAR_KHR },
        { FS_VK_FORMAT_B8G8R8A8_UNORM, FS_VK_COLOR_SPACE_SRGB_NONLINEAR_KHR },
    };
    FsVkSurfaceFormat hdr_second[] = {
        { FS_VK_FORMAT_R8G8B8A8_UNORM, FS_VK_COLOR_SPACE_SRGB_NONLINEAR_KHR },
        { FS_VK_FORMAT_A2R10G10B10_UNORM_PACK32, FS_VK_COLOR_SPACE_HDR10_ST2084_EXT },
        { FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32, FS_VK_COLOR_SPACE_SRGB_NONLINEAR_KHR },
    };
    FsVkSurfaceFormat prefer_bgr[] = {
        { FS_VK_FORMAT_A2R10G10B10_UNORM_PACK32, FS_VK_COLOR_SPACE_HDR10_ST2084_EXT },
        { FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32, FS_VK_COLOR_SPACE_HDR10_ST2084_EXT },
    };
    FsVkSurfaceFormat linear_only[] = {
        { FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32, 1000104007 },
    };

    expect_int("sdr list is not hdr10", fs_vulkan_pick_hdr10(only_sdr, 2, &out), 0);
    expect_int("empty list", fs_vulkan_pick_hdr10(only_sdr, 0, &out), 0);
    expect_int("null list", fs_vulkan_pick_hdr10(NULL, 1, &out), 0);
    expect_int("10-bit srgb is not hdr10", fs_vulkan_pick_hdr10(hdr_second, 3, &out), 1);
    expect_int("picks the st2084 pair", out.color_space, FS_VK_COLOR_SPACE_HDR10_ST2084_EXT);
    expect_int("10-bit argb st2084 is acceptable", out.format, FS_VK_FORMAT_A2R10G10B10_UNORM_PACK32);
    expect_int("prefers abgr over argb", fs_vulkan_pick_hdr10(prefer_bgr, 2, &out), 1);
    expect_int("abgr format", out.format, FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32);
    expect_int("linear 10-bit is not the edr path we want", fs_vulkan_pick_hdr10(linear_only, 1, &out), 0);
    expect_int("name hdr10", strcmp(fs_vulkan_colorspace_name(FS_VK_COLOR_SPACE_HDR10_ST2084_EXT), "HDR10_ST2084") == 0, 1);
    expect_int("name format", strcmp(fs_vulkan_format_name(FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32), "A2B10G10R10_UNORM_PACK32") == 0, 1);

    /* configure writes the dictionary. setSurface runs before prepare copies it. */
    expect_int("recorded 1 wins over an unset field", fs_vulkan_hdr_requested(0, 1, "1"), 1);
    expect_int("recorded 0 stays SDR", fs_vulkan_hdr_requested(1, 1, "0"), 0);
    expect_int("missing option text is SDR", fs_vulkan_hdr_requested(1, 1, NULL), 0);
    expect_int("empty option text is SDR", fs_vulkan_hdr_requested(1, 1, ""), 0);
    expect_int("after prepare the field is the request", fs_vulkan_hdr_requested(1, 0, NULL), 1);
    expect_int("after prepare SDR stays off", fs_vulkan_hdr_requested(0, 0, "1"), 0);

    if (failures) {
        fprintf(stderr, "%d failed\n", failures);
        return 1;
    }
    return 0;
}
