#ifndef VERGE_VULKAN_FALLBACK_H
#define VERGE_VULKAN_FALLBACK_H

/*
 * In-process memory that Vulkan could not be used for video on this process.
 * It is not a playback setting and it is not the Dune/Realtek allowlist.
 * verge_vulkan_fallback_clear() drops it. Process exit drops it.
 * Nothing here is written to SharedPreferences.
 *
 * VK_ERROR_SURFACE_LOST_KHR while the window is being torn down is not this
 * memory. Leaving playback calls setSurface(null), the surface goes away, and
 * the next play has a new window. That loss must not force a route.
 * The next player also clears a device-lost or creation failure, and
 * OpenGL is the default either way.
 */

int verge_vulkan_fallback_failed(void);
void verge_vulkan_fallback_mark(void);
void verge_vulkan_fallback_clear(void);

/* VK_ERROR_SURFACE_LOST_KHR. The window is gone. Not device lost. */
#define VERGE_VK_ERROR_SURFACE_LOST_KHR (-1000000000)
int verge_vulkan_result_is_surface_lost(int result);

/*
 * Record a surface-lost for later plays. Returns 1 when later plays should
 * use OpenGL. Returns 0 when playback exit is already in progress: the loss
 * is not stored. A real failure already stored stays stored.
 */
int verge_vulkan_fallback_note_surface_lost(void);

/*
 * Call before the native window is released on setSurface(null).
 * Returns 1 when a surface-lost memory was dropped. A real failure stays.
 */
int verge_vulkan_fallback_begin_surface_exit(void);

/* Call when a new window is attached, so a later in-play loss can be stored. */
void verge_vulkan_fallback_end_surface_exit(void);

/*
 * Present backend only. OpenGL is the default, including SDR, on every
 * device that is not already covered by the two named reasons.
 * vendor_gles is the unchanged Dune/Realtek allowlist.
 * old_platform is Android 7 and older, MT5891, or MT8696.
 * vulkan_failed is ignored: a previous play must not rename the next
 * title's route. The next player clears that memory. None of this
 * rewrites the allowlist.
 */
int verge_vout_use_gles(int vendor_gles, int vulkan_failed, int old_platform);

#define VERGE_VOUT_GLES_VENDOR 1
#define VERGE_VOUT_GLES_OLD 2
#define VERGE_VOUT_GLES_DEFAULT 3

/* Reason for the OpenGL request. vulkan_failed does not change it. */
int verge_vout_gles_reason(int vendor_gles, int vulkan_failed, int old_platform);
const char *verge_vout_gles_reason_name(int reason);

/*
 * 1 when this device is an old platform and the log reason is old-platform.
 * Android 7 is API 24-25; API 23 is older and has no platform Vulkan.
 * API 26 and newer are not old unless a listed SoC id is present.
 * Old or not, video output still opens OpenGL. This flag only names the reason.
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
 * Other negative Vulkan results fail this present or swapchain.
 * Surface lost is fatal for that frame. It poisons the process only when
 * playback is not already leaving the window. See note_surface_lost.
 */
int verge_vulkan_result_is_fatal(int result);

/* Consecutive swapchain rebuild failures before the OpenGL path is used. */
#define VERGE_VULKAN_REBUILD_LIMIT 5

#endif
