#ifndef FS_HDR_VISIBILITY_H
#define FS_HDR_VISIBILITY_H

#include <stddef.h>

/*
 * Hardware-only path for one GLES failure: width at least 3840, height at
 * least 2072, PQ, HEVC chroma location type 2 (top-left), and no HDR10
 * static metadata. 2160 still matches. A cropped 2072 picture matches, and
 * so does a padded coded height above 2072. The window surface stays black
 * on an SDR display. MediaCodec into the OES texture can still show a
 * picture; the color may be gray. Every other title stays on its current path.
 *
 * pq and chroma_top_left are 0/1. content_light values are MaxCLL and MaxFALL;
 * 0,0 is not static metadata.
 */
int fs_hdr_gles_hardware_oes(int width, int height, int pq, int chroma_top_left,
                             int has_mastering_display, int content_light_max_cll,
                             int content_light_max_fall);

/*
 * Names of the conditions that fail, comma-separated, or "none".
 * Returns the same pass/fail as fs_hdr_gles_hardware_oes. Does not change it.
 * Names: pq, chroma-top-left, width, height, mastering-display, max-cll, max-fall.
 */
int fs_hdr_gles_hardware_oes_reasons(char *out, size_t cap, int width, int height,
                                     int pq, int chroma_top_left,
                                     int has_mastering_display,
                                     int content_light_max_cll,
                                     int content_light_max_fall);

#endif
