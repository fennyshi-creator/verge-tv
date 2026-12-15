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

/*
 * FFmpeg color enum values. The host test does not link libavutil.
 * PQ is AVCOL_TRC_SMPTE2084, HLG is AVCOL_TRC_ARIB_STD_B67,
 * BT.2020 primaries are AVCOL_PRI_BT2020, and the two BT.2020 matrices
 * are AVCOL_SPC_BT2020_NCL and AVCOL_SPC_BT2020_CL.
 */
#define FS_HDR_TRC_PQ 16
#define FS_HDR_TRC_HLG 18
#define FS_HDR_PRI_BT2020 9
#define FS_HDR_SPC_BT2020_NCL 9
#define FS_HDR_SPC_BT2020_CL 10

/*
 * 1 when a decoded frame's own color is HDR. Open-time metadata is not
 * an input: unspecified container tags stay 0 until the frame says PQ,
 * HLG, or BT.2020.
 */
int fs_hdr_frame_is_hdr(int trc, int primaries, int colorspace);

/*
 * Direct-to-window is only for an HDR source, a confirmed HDR display,
 * and the HDR-to-SDR switch off. An SDR, unknown, or mapping-on display
 * stays on the redraw path that can still show a picture.
 */
int fs_hdr_direct_window(int source_hdr, int display_hdr, int map_on);

/*
 * 1 when a confirmed HDR display already chose the window and this device
 * is not on the Dune/Realtek allowlist. The 4K OES exception must not
 * clear that window. Vendor devices keep the exception.
 */
int fs_hdr_keep_direct_window(int window_output, int display_hdr, int vendor_gles);

#endif
