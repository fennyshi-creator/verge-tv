#include "verge_vulkan_fallback.h"

#include <ctype.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#ifndef VERGE_VULKAN_FALLBACK_HOST
#include <sys/system_properties.h>
#endif

/*
 * Process-lifetime only. Not stored next to Dolby, sync, or HDR-SDR.
 * FAILED = later plays in this process use OpenGL.
 * SURFACE = the only reason is VK_ERROR_SURFACE_LOST_KHR. Exit drops that.
 * EXIT = setSurface(null) has started and the window is going away.
 * A real failure clears SURFACE and stays across exit.
 */
#define VERGE_VK_STATE_FAILED 1
#define VERGE_VK_STATE_SURFACE 2
#define VERGE_VK_STATE_EXIT 4

static int g_vulkan_state = 0;

static int state_cas(int *old, int next)
{
    return __atomic_compare_exchange_n(&g_vulkan_state, old, next, 0,
                                       __ATOMIC_RELEASE, __ATOMIC_RELAXED);
}

/* Chip id bounded by non-alphanumeric, so mt58915 does not match mt5891
 * and mt86965 does not match mt8696. */
static int has_bounded_ci(const char *haystack, const char *needle)
{
    size_t needle_len;
    const char *cursor;

    if (!haystack || !needle || !needle[0])
        return 0;
    needle_len = strlen(needle);
    for (cursor = haystack; *cursor; cursor++) {
        size_t index;
        for (index = 0; index < needle_len; index++) {
            unsigned char left = (unsigned char)cursor[index];
            unsigned char right = (unsigned char)needle[index];
            if (!left || tolower(left) != tolower(right))
                break;
        }
        if (index != needle_len)
            continue;
        {
            unsigned char before = cursor == haystack ? 0 : (unsigned char)cursor[-1];
            unsigned char after = (unsigned char)cursor[needle_len];
            if (!isalnum(before) && !isalnum(after))
                return 1;
        }
    }
    return 0;
}

static int text_has_old_chip(const char *value)
{
    return has_bounded_ci(value, "mt5891")
        || has_bounded_ci(value, "mt8696");
}

int verge_vulkan_fallback_failed(void)
{
    return (__atomic_load_n(&g_vulkan_state, __ATOMIC_ACQUIRE) & VERGE_VK_STATE_FAILED) ? 1 : 0;
}

void verge_vulkan_fallback_mark(void)
{
    int old = __atomic_load_n(&g_vulkan_state, __ATOMIC_RELAXED);
    for (;;) {
        int next = (old & VERGE_VK_STATE_EXIT) | VERGE_VK_STATE_FAILED;
        if (state_cas(&old, next))
            return;
    }
}

void verge_vulkan_fallback_clear(void)
{
    __atomic_store_n(&g_vulkan_state, 0, __ATOMIC_RELEASE);
}

int verge_vulkan_result_is_surface_lost(int result)
{
    return result == VERGE_VK_ERROR_SURFACE_LOST_KHR;
}

int verge_vulkan_fallback_note_surface_lost(void)
{
    int old = __atomic_load_n(&g_vulkan_state, __ATOMIC_RELAXED);
    for (;;) {
        int next;
        if (old & VERGE_VK_STATE_EXIT)
            return 0;
        if ((old & VERGE_VK_STATE_FAILED) && !(old & VERGE_VK_STATE_SURFACE))
            return 1;
        next = (old & VERGE_VK_STATE_EXIT) | VERGE_VK_STATE_FAILED | VERGE_VK_STATE_SURFACE;
        if (state_cas(&old, next))
            return 1;
    }
}

int verge_vulkan_fallback_begin_surface_exit(void)
{
    int old = __atomic_load_n(&g_vulkan_state, __ATOMIC_RELAXED);
    for (;;) {
        int cleared = 0;
        int next = old | VERGE_VK_STATE_EXIT;
        if ((old & VERGE_VK_STATE_FAILED) && (old & VERGE_VK_STATE_SURFACE)) {
            next = VERGE_VK_STATE_EXIT;
            cleared = 1;
        }
        if (state_cas(&old, next))
            return cleared;
    }
}

void verge_vulkan_fallback_end_surface_exit(void)
{
    int old = __atomic_load_n(&g_vulkan_state, __ATOMIC_RELAXED);
    for (;;) {
        int next = old & ~VERGE_VK_STATE_EXIT;
        if (state_cas(&old, next))
            return;
    }
}

int verge_vout_use_gles(int vendor_gles, int vulkan_failed, int old_platform)
{
    (void)vendor_gles;
    (void)vulkan_failed;
    (void)old_platform;
    return 1;
}

int verge_vout_gles_reason(int vendor_gles, int vulkan_failed, int old_platform)
{
    (void)vulkan_failed;
    if (vendor_gles)
        return VERGE_VOUT_GLES_VENDOR;
    if (old_platform)
        return VERGE_VOUT_GLES_OLD;
    return VERGE_VOUT_GLES_DEFAULT;
}

const char *verge_vout_gles_reason_name(int reason)
{
    if (reason == VERGE_VOUT_GLES_VENDOR)
        return "vendor-match";
    if (reason == VERGE_VOUT_GLES_OLD)
        return "old-platform";
    return "default";
}

int verge_vulkan_platform_is_old(int sdk_int, const char *hardware,
                                 const char *board_platform, const char *board,
                                 const char *device, const char *chip)
{
    if (sdk_int > 0 && sdk_int <= 25)
        return 1;
    return text_has_old_chip(hardware)
        || text_has_old_chip(board_platform)
        || text_has_old_chip(board)
        || text_has_old_chip(device)
        || text_has_old_chip(chip);
}

#ifndef VERGE_VULKAN_FALLBACK_HOST
static void read_prop(const char *key, char *out, size_t cap)
{
    if (!out || cap == 0)
        return;
    out[0] = '\0';
    __system_property_get(key, out);
    out[cap - 1] = '\0';
}

int verge_vulkan_platform_is_old_device(void)
{
    char sdk_text[PROP_VALUE_MAX];
    char hardware[PROP_VALUE_MAX];
    char platform[PROP_VALUE_MAX];
    char board[PROP_VALUE_MAX];
    char device[PROP_VALUE_MAX];
    char chip[PROP_VALUE_MAX];
    char mediatek[PROP_VALUE_MAX];
    int sdk_int;

    read_prop("ro.build.version.sdk", sdk_text, sizeof(sdk_text));
    read_prop("ro.hardware", hardware, sizeof(hardware));
    read_prop("ro.board.platform", platform, sizeof(platform));
    read_prop("ro.product.board", board, sizeof(board));
    read_prop("ro.product.device", device, sizeof(device));
    read_prop("ro.hardware.chipname", chip, sizeof(chip));
    read_prop("ro.mediatek.platform", mediatek, sizeof(mediatek));
    sdk_int = atoi(sdk_text);
    if (verge_vulkan_platform_is_old(sdk_int, hardware, platform, board, device, chip))
        return 1;
    return text_has_old_chip(mediatek);
}
#endif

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
