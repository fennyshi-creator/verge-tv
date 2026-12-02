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
 * vendor_gles is the unchanged allowlist result. A remembered Vulkan failure
 * also selects the existing OpenGL path. It does not change vendor_gles.
 */
int verge_vout_use_gles(int vendor_gles, int vulkan_failed);

/*
 * VK_SUCCESS (0), VK_SUBOPTIMAL_KHR, and VK_ERROR_OUT_OF_DATE_KHR are not
 * fatal. Out-of-date and suboptimal already rebuild the swapchain.
 * Other negative Vulkan results are a failed present or swapchain.
 */
int verge_vulkan_result_is_fatal(int result);

/* Consecutive swapchain rebuild failures before the OpenGL path is used. */
#define VERGE_VULKAN_REBUILD_LIMIT 5

#endif
