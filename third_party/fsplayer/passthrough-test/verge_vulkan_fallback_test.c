#include "verge_vendor.h"
#include "verge_vulkan_fallback.h"

#include <stdio.h>
#include <string.h>

static int expect(int actual, int wanted, const char *label)
{
    if (actual == wanted)
        return 0;
    fprintf(stderr, "FAIL %s actual=%d wanted=%d\n", label, actual, wanted);
    return 1;
}

int main(void)
{
    int failed = 0;

    /* Sony-class strings stay off the allowlist. Fallback must not change that. */
    failed += expect(verge_vendor_wants_gles("mt5891", "mt5891", "Sony", "BRAVIA"), 0, "sony hardware");
    failed += expect(verge_vendor_wants_gles("qcom", "msm8998", "Sony", "Pixel"), 0, "sony unrelated");
    failed += expect(verge_vendor_wants_gles("amlogic", "g12a", "Dune HD", NULL), 1, "dune still matches");
    failed += expect(verge_vendor_wants_gles(NULL, NULL, "Realtek", NULL), 1, "realtek still matches");

    verge_vulkan_fallback_clear();
    failed += expect(verge_vulkan_fallback_failed(), 0, "cleared");
    failed += expect(verge_vout_use_gles(0, 0, 0), 1, "opengl is the default");
    failed += expect(verge_vout_use_gles(1, 0, 0), 1, "allowlist still selects opengl");
    failed += expect(verge_vout_use_gles(0, verge_vulkan_fallback_failed(), 0), 1, "no memory yet");
    failed += expect(verge_vout_gles_reason(0, 0, 0), VERGE_VOUT_GLES_DEFAULT, "default reason");
    failed += expect(strcmp(verge_vout_gles_reason_name(VERGE_VOUT_GLES_DEFAULT), "default") == 0, 1, "default name");

    verge_vulkan_fallback_mark();
    failed += expect(verge_vulkan_fallback_failed(), 1, "remembered");
    failed += expect(verge_vout_use_gles(0, verge_vulkan_fallback_failed(), 0), 1, "opengl stays the default");
    failed += expect(verge_vout_gles_reason(0, 1, 0), VERGE_VOUT_GLES_DEFAULT, "failure does not rename the route");
    failed += expect(verge_vout_gles_reason(1, 1, 1), VERGE_VOUT_GLES_VENDOR, "vendor reason wins");
    failed += expect(verge_vout_gles_reason(0, 1, 1), VERGE_VOUT_GLES_OLD, "old platform reason");
    failed += expect(verge_vout_use_gles(1, 1, 0), 1, "allowlist plus memory");
    /* Remembering a failure does not rewrite the allowlist result. */
    failed += expect(verge_vendor_wants_gles("mt5891", "mt5891", "Sony", "BRAVIA"), 0, "sony still not vendor");

    verge_vulkan_fallback_clear();
    failed += expect(verge_vulkan_fallback_failed(), 0, "clear drops the memory");
    failed += expect(verge_vout_use_gles(0, verge_vulkan_fallback_failed(), 0), 1, "next title is still opengl");

    /* Preselection is not the allowlist. Sony and MT5891 stay vendor=0. */
    failed += expect(verge_vulkan_platform_is_old(24, "qcom", "msm8998", "sony", "bravia", NULL), 1, "android 7.0");
    failed += expect(verge_vulkan_platform_is_old(25, NULL, NULL, NULL, NULL, NULL), 1, "android 7.1");
    failed += expect(verge_vulkan_platform_is_old(23, "mt8167", "mt8167", "tablet", "device", NULL), 1, "older than android 7");
    failed += expect(verge_vulkan_platform_is_old(26, "qcom", "msm8998", "Sony", "BRAVIA", NULL), 0, "android 8 sony stays vulkan");
    failed += expect(verge_vulkan_platform_is_old(28, "amlogic", "g12a", "ohm", "odroid", NULL), 0, "android 9 not blanket");
    failed += expect(verge_vulkan_platform_is_old(33, "mt5895", "mt5895", "mt5895", "tcl", "mt5895"), 0, "newer mediatek");
    failed += expect(verge_vulkan_platform_is_old(0, "exynos", "exynos", "board", "device", NULL), 0, "unknown sdk is not old");
    failed += expect(verge_vulkan_platform_is_old(28, "mt5891", "mt5891", "BRAVIA", "BRAVIA_ATV2", "MT5891"), 1, "mt5891 on a newer android");
    failed += expect(verge_vulkan_platform_is_old(26, NULL, NULL, NULL, NULL, "mt5891"), 1, "chip prop only");
    failed += expect(verge_vulkan_platform_is_old(30, "board-MT5891", "exynos", "x", "y", NULL), 1, "bounded chip in hardware");
    failed += expect(verge_vulkan_platform_is_old(30, "mt58915", "msm", "board", "device", NULL), 0, "longer chip id is not mt5891");
    failed += expect(verge_vulkan_platform_is_old(30, "mediatek", "mt5890", "sony", "BRAVIA", NULL), 0, "sony and mediatek are not enough");
    failed += expect(verge_vendor_wants_gles("mt5891", "mt5891", "Sony", "BRAVIA"), 0, "mt5891 is not dune or realtek");
    failed += expect(verge_vout_use_gles(0, 0, 1), 1, "old platform selects opengl");
    failed += expect(verge_vout_use_gles(
                         verge_vendor_wants_gles("mt5891", "mt5891", "Sony", "BRAVIA"),
                         0,
                         verge_vulkan_platform_is_old(28, "mt5891", "mt5891", "BRAVIA", "BRAVIA_ATV2", NULL)),
                     1, "opengl without becoming vendor");

    /* Google TV Streamer (kirkwood): hardware and board platform are mt8696.
     * Present backend only. Not the Dune/Realtek allowlist. */
    failed += expect(verge_vulkan_platform_is_old(34, "mt8696", "mt8696", "kirkwood", "kirkwood", "mt8696"), 1, "mt8696 on android 14");
    failed += expect(verge_vulkan_platform_is_old(34, "mt8696", "mt8696", "Google", "kirkwood", NULL), 1, "mt8696 hardware and platform");
    failed += expect(verge_vulkan_platform_is_old(34, NULL, NULL, NULL, NULL, "MT8696"), 1, "mt8696 chip prop only");
    failed += expect(verge_vulkan_platform_is_old(34, "board-MT8696", "exynos", "x", "y", NULL), 1, "bounded mt8696 in hardware");
    failed += expect(verge_vulkan_platform_is_old(34, "mt86965", "msm", "board", "device", NULL), 0, "longer chip id is not mt8696");
    failed += expect(verge_vulkan_platform_is_old(34, "mt86960", "mt86960", "x", "y", "mt86960"), 0, "mt86960 is not mt8696");
    failed += expect(verge_vulkan_platform_is_old(34, "xmt8696", "msm", "board", "device", NULL), 0, "chip id needs a boundary");
    failed += expect(verge_vulkan_platform_is_old(34, "mediatek", "mt8695", "google", "kirkwood", NULL), 0, "nearby mediatek is not mt8696");
    failed += expect(verge_vulkan_platform_is_old(28, "mt5891", "mt5891", "BRAVIA", "BRAVIA_ATV2", "MT5891"), 1, "mt5891 still selects old platform");
    failed += expect(verge_vendor_wants_gles("mt8696", "mt8696", "Google", "Google TV Streamer"), 0, "mt8696 is not dune or realtek");
    failed += expect(verge_vout_use_gles(
                         verge_vendor_wants_gles("mt8696", "mt8696", "Google", "kirkwood"),
                         0,
                         verge_vulkan_platform_is_old(34, "mt8696", "mt8696", "kirkwood", "kirkwood", NULL)),
                     1, "mt8696 opengl without becoming vendor");

    failed += expect(verge_vulkan_result_is_fatal(0), 0, "success");
    failed += expect(verge_vulkan_result_is_fatal(1000001003), 0, "suboptimal rebuilds");
    failed += expect(verge_vulkan_result_is_fatal(-1000001004), 0, "out of date rebuilds");
    failed += expect(verge_vulkan_result_is_fatal(-4), 1, "device lost");
    failed += expect(verge_vulkan_result_is_fatal(-1000000000), 1, "surface lost");
    failed += expect(verge_vulkan_result_is_surface_lost(-1000000000), 1, "surface lost code");
    failed += expect(verge_vulkan_result_is_surface_lost(-4), 0, "device lost is not surface lost");
    failed += expect(verge_vulkan_result_is_fatal(-3), 1, "init failed");
    failed += expect(verge_vulkan_result_is_fatal(1), 0, "non-negative is not fatal");
    failed += expect(VERGE_VULKAN_REBUILD_LIMIT >= 2, 1, "rebuilds get more than one try");

    /*
     * A surface lost while the picture is up is remembered until the window
     * is torn down. setSurface(null) drops that memory. The next player
     * also clears a real failure, and the route name stays default.
     */
    verge_vulkan_fallback_clear();
    failed += expect(verge_vulkan_fallback_note_surface_lost(), 1, "in-play surface lost is remembered");
    failed += expect(verge_vulkan_fallback_failed(), 1, "in-play surface lost selects opengl until exit");
    failed += expect(verge_vulkan_fallback_begin_surface_exit(), 1, "exit drops surface lost");
    failed += expect(verge_vulkan_fallback_failed(), 0, "exit surface lost is clear");
    failed += expect(verge_vulkan_fallback_note_surface_lost(), 0, "surface lost during exit is ignored");
    failed += expect(verge_vulkan_fallback_failed(), 0, "exit surface lost stays clear");
    verge_vulkan_fallback_end_surface_exit();
    failed += expect(verge_vulkan_fallback_failed(), 0, "ending exit does not invent a failure");
    failed += expect(verge_vulkan_fallback_note_surface_lost(), 1, "after the next window a surface lost counts");
    verge_vulkan_fallback_clear();

    verge_vulkan_fallback_mark();
    failed += expect(verge_vulkan_fallback_begin_surface_exit(), 0, "exit keeps a real failure");
    failed += expect(verge_vulkan_fallback_failed(), 1, "device or create failure remains");
    failed += expect(verge_vulkan_fallback_note_surface_lost(), 0, "exit does not downgrade a real failure");
    verge_vulkan_fallback_end_surface_exit();
    failed += expect(verge_vulkan_fallback_failed(), 1, "ending exit does not clear a real failure");
    verge_vulkan_fallback_clear();

    return failed ? 1 : 0;
}
