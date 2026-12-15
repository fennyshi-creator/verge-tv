/*
 * HDR10 Vulkan swapchain selection. No Vulkan headers: the host test and the
 * renderer share this. Numeric values are the Vulkan enums.
 *
 * HDR10 output is A2B10G10R10 or A2R10G10B10 with VK_COLOR_SPACE_HDR10_ST2084_EXT.
 * That is the Android Vulkan WSI pair that maps to BT.2020 PQ (the same target
 * colorspace mpv asks for). Linear/EDR formats are not selected.
 */
#ifndef FS_VULKAN_HDR_H
#define FS_VULKAN_HDR_H

#define FS_VK_FORMAT_R8G8B8A8_UNORM 37
#define FS_VK_FORMAT_B8G8R8A8_UNORM 44
#define FS_VK_FORMAT_A2R10G10B10_UNORM_PACK32 58
#define FS_VK_FORMAT_A2B10G10R10_UNORM_PACK32 64
#define FS_VK_COLOR_SPACE_SRGB_NONLINEAR_KHR 0
#define FS_VK_COLOR_SPACE_HDR10_ST2084_EXT 1000104008
#define FS_VK_YCBCR_MODEL_2020 4

/* Android NDK ADataSpace values. BT2020_PQ is full-range ST.2084, which is
 * what the Vulkan WSI writes for VK_COLOR_SPACE_HDR10_ST2084_EXT. */
#define FS_ADATASPACE_UNKNOWN 0
#define FS_ADATASPACE_SRGB 142671872
#define FS_ADATASPACE_BT2020_PQ 163971072
#define FS_ADATASPACE_BT2020_ITU_PQ 298188800

typedef struct FsVkSurfaceFormat {
    int format;
    int color_space;
} FsVkSurfaceFormat;

/* 1 when a 10-bit UNORM + HDR10 ST2084 pair is present. Prefers A2B10G10R10. */
int fs_vulkan_pick_hdr10(const FsVkSurfaceFormat *formats, int count, FsVkSurfaceFormat *out);

const char *fs_vulkan_format_name(int format);
const char *fs_vulkan_colorspace_name(int color_space);

/*
 * Value to push before the window is attached.
 * setOption stores vulkan-hdr-output in the player dictionary. prepare copies
 * that dictionary onto the player later, so the struct field is still 0 when
 * setSurface runs first. option_present means the dictionary still has the key;
 * that recorded value wins. After prepare consumes the key, field_value is it.
 * Only the exact string "1" requests HDR10. SDR playback stays 0.
 */
int fs_vulkan_hdr_requested(int field_value, int option_present, const char *option_value);

#endif
