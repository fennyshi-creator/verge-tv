#include "fs_hdr_visibility.h"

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
