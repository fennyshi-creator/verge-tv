#ifndef VERGE_VULKAN_FALLBACK_H
#define VERGE_VULKAN_FALLBACK_H

/*
 * In-process memory that Vulkan could not be used for video on this process.
 * It is not a playback setting and it is not the Dune/Realtek allowlist.
 * verge_vulkan_fallback_clear() drops it. Process exit drops it.
 * Nothing here is written to SharedPreferences.
 */

int verge_vulkan_fallback_failed(void);
void verge_vulkan_fallback_mark(void);
void verge_vulkan_fallback_clear(void);

/*
 * Present backend only. vendor_gles is the unchanged Dune/Realtek allowlist.
 * old_platform is a separate preselection (Android 7 and older, MT5891, or MT8696).
 * A remembered Vulkan failure also selects OpenGL. None of these rewrite
 * the allowlist, and a failure never sends the process back to Vulkan.
 */
int verge_vout_use_gles(int vendor_gles, int vulkan_failed, int old_platform);

/*
 * 1 when this device should open OpenGL and never create Vulkan.
 * Android 7 is API 24-25; API 23 is older and has no platform Vulkan.
 * API 26 and newer stay on Vulkan unless a listed old SoC id is present.
 * MT5891 and MT8696 are matched as their own ids, not as "Sony", "BRAVIA",
 * "Google", or "MediaTek". A longer id such as mt86965 is not MT8696.
 * This does not mean the device is on the Dune/Realtek allowlist.
 */
int verge_vulkan_platform_is_old(int sdk_int, const char *hardware,
                                 const char *board_platform, const char *board,
                                 const char *device, const char *chip);

#ifndef VERGE_VULKAN_FALLBACK_HOST
int verge_vulkan_platform_is_old_device(void);
#endif

/*
 * VK_SUCCESS (0), VK_SUBOPTIMAL_KHR, and VK_ERROR_OUT_OF_DATE_KHR are not
 * fatal. Out-of-date and suboptimal already rebuild the swapchain.
 * Other negative Vulkan results are a failed present or swapchain.
 */
int verge_vulkan_result_is_fatal(int result);

/* Consecutive swapchain rebuild failures before the OpenGL path is used. */
#define VERGE_VULKAN_REBUILD_LIMIT 5

#endif
