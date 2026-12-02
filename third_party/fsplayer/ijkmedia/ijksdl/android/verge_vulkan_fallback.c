#include "verge_vulkan_fallback.h"

/*
 * Process-lifetime only. Not stored next to Dolby, sync, or HDR-SDR.
 * 0 = Vulkan may still be tried. 1 = later plays in this process use OpenGL.
 */
static int g_vulkan_failed = 0;

int verge_vulkan_fallback_failed(void)
{
    return __atomic_load_n(&g_vulkan_failed, __ATOMIC_ACQUIRE) ? 1 : 0;
}

void verge_vulkan_fallback_mark(void)
{
    __atomic_store_n(&g_vulkan_failed, 1, __ATOMIC_RELEASE);
}

void verge_vulkan_fallback_clear(void)
{
    __atomic_store_n(&g_vulkan_failed, 0, __ATOMIC_RELEASE);
}

int verge_vout_use_gles(int vendor_gles, int vulkan_failed)
{
    return vendor_gles || vulkan_failed ? 1 : 0;
}

int verge_vulkan_result_is_fatal(int result)
{
    if (result == 0)
        return 0; /* VK_SUCCESS */
    if (result == 1000001003)
        return 0; /* VK_SUBOPTIMAL_KHR */
    if (result == -1000001004)
        return 0; /* VK_ERROR_OUT_OF_DATE_KHR */
    return result < 0 ? 1 : 0;
}
