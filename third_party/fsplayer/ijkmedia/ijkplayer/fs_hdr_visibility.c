#include "fs_hdr_visibility.h"

#include <stdio.h>
#include <string.h>

int fs_hdr_gles_hardware_oes(int width, int height, int pq, int chroma_top_left,
                             int has_mastering_display, int content_light_max_cll,
                             int content_light_max_fall)
{
    if (!pq || !chroma_top_left)
        return 0;
    /* Cropped 4K (2072) and the padded coded height above it. 2071 stays out. */
    if (width < 3840 || height < 2072)
        return 0;
    if (has_mastering_display)
        return 0;
    if (content_light_max_cll > 0 || content_light_max_fall > 0)
        return 0;
    return 1;
}

static void append_reason(char *out, size_t cap, const char *name)
{
    size_t used;

    if (!out || cap == 0 || !name || !name[0])
        return;
    used = strlen(out);
    if (used >= cap - 1)
        return;
    if (used > 0) {
        out[used++] = ',';
        out[used] = '\0';
        if (used >= cap - 1)
            return;
    }
    strncat(out, name, cap - used - 1);
}

int fs_hdr_gles_hardware_oes_reasons(char *out, size_t cap, int width, int height,
                                     int pq, int chroma_top_left,
                                     int has_mastering_display,
                                     int content_light_max_cll,
                                     int content_light_max_fall)
{
    if (out && cap > 0)
        out[0] = '\0';
    if (!pq)
        append_reason(out, cap, "pq");
    if (!chroma_top_left)
        append_reason(out, cap, "chroma-top-left");
    if (width < 3840)
        append_reason(out, cap, "width");
    if (height < 2072)
        append_reason(out, cap, "height");
    if (has_mastering_display)
        append_reason(out, cap, "mastering-display");
    if (content_light_max_cll > 0)
        append_reason(out, cap, "max-cll");
    if (content_light_max_fall > 0)
        append_reason(out, cap, "max-fall");
    if (out && cap > 0 && out[0] == '\0')
        snprintf(out, cap, "none");
    return fs_hdr_gles_hardware_oes(width, height, pq, chroma_top_left,
                                    has_mastering_display, content_light_max_cll,
                                    content_light_max_fall);
}

int fs_hdr_frame_is_hdr(int trc, int primaries, int colorspace)
{
    if (trc == FS_HDR_TRC_PQ || trc == FS_HDR_TRC_HLG)
        return 1;
    if (primaries == FS_HDR_PRI_BT2020)
        return 1;
    if (colorspace == FS_HDR_SPC_BT2020_NCL || colorspace == FS_HDR_SPC_BT2020_CL)
        return 1;
    return 0;
}

int fs_hdr_direct_window(int source_hdr, int display_hdr, int map_on)
{
    return source_hdr && display_hdr && !map_on;
}

int fs_hdr_keep_direct_window(int window_output, int display_hdr, int vendor_gles)
{
    return window_output && display_hdr && !vendor_gles;
}
