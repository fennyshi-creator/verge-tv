#include "verge_vendor.h"
#include "verge_vulkan_fallback.h"

#include <stdio.h>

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
    failed += expect(verge_vout_use_gles(0, 0), 0, "healthy device stays on vulkan");
    failed += expect(verge_vout_use_gles(1, 0), 1, "allowlist still selects opengl");
    failed += expect(verge_vout_use_gles(0, verge_vulkan_fallback_failed()), 0, "no memory yet");

    verge_vulkan_fallback_mark();
    failed += expect(verge_vulkan_fallback_failed(), 1, "remembered");
    failed += expect(verge_vout_use_gles(0, verge_vulkan_fallback_failed()), 1, "later play skips vulkan");
    failed += expect(verge_vout_use_gles(1, 1), 1, "allowlist plus memory");
    /* Remembering a failure does not rewrite the allowlist result. */
    failed += expect(verge_vendor_wants_gles("mt5891", "mt5891", "Sony", "BRAVIA"), 0, "sony still not vendor");

    verge_vulkan_fallback_clear();
    failed += expect(verge_vulkan_fallback_failed(), 0, "clear drops the memory");
    failed += expect(verge_vout_use_gles(0, verge_vulkan_fallback_failed()), 0, "vulkan allowed again");

    failed += expect(verge_vulkan_result_is_fatal(0), 0, "success");
    failed += expect(verge_vulkan_result_is_fatal(1000001003), 0, "suboptimal rebuilds");
    failed += expect(verge_vulkan_result_is_fatal(-1000001004), 0, "out of date rebuilds");
    failed += expect(verge_vulkan_result_is_fatal(-4), 1, "device lost");
    failed += expect(verge_vulkan_result_is_fatal(-1000000000), 1, "surface lost");
    failed += expect(verge_vulkan_result_is_fatal(-3), 1, "init failed");
    failed += expect(verge_vulkan_result_is_fatal(1), 0, "non-negative is not fatal");
    failed += expect(VERGE_VULKAN_REBUILD_LIMIT >= 2, 1, "rebuilds get more than one try");

    return failed ? 1 : 0;
}
