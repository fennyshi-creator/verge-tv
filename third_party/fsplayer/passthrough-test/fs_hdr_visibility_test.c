#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "fs_hdr_visibility.h"

static int failures = 0;

static void expect_int(const char *name, int got, int want)
{
    if (got == want)
        return;
    fprintf(stderr, "FAIL %s: got %d want %d\n", name, got, want);
    failures++;
}

int main(void)
{
    expect_int("odyssey hardware oes",
               fs_hdr_gles_hardware_oes(3840, 2160, 1, 1, 0, 0, 0), 1);
    expect_int("interstellar same family",
               fs_hdr_gles_hardware_oes(3840, 2160, 1, 1, 0, 0, 0), 1);
    expect_int("trial clip is 1608",
               fs_hdr_gles_hardware_oes(3840, 1608, 1, 0, 0, 0, 0), 0);
    expect_int("trial clip even if tagged topleft",
               fs_hdr_gles_hardware_oes(3840, 1608, 1, 1, 0, 0, 0), 0);
    expect_int("type 0 2160 stays off this path",
               fs_hdr_gles_hardware_oes(3840, 2160, 1, 0, 0, 0, 0), 0);
    expect_int("sdr dune 2",
               fs_hdr_gles_hardware_oes(3840, 1600, 0, 1, 0, 0, 0), 0);
    expect_int("1080p",
               fs_hdr_gles_hardware_oes(1920, 1080, 1, 1, 0, 0, 0), 0);
    expect_int("mastering display stays on the window path",
               fs_hdr_gles_hardware_oes(3840, 2160, 1, 1, 1, 0, 0), 0);
    expect_int("nonzero cll stays on the window path",
               fs_hdr_gles_hardware_oes(3840, 2160, 1, 1, 0, 1000, 400), 0);
    expect_int("zero cll is not metadata",
               fs_hdr_gles_hardware_oes(3840, 2160, 1, 1, 0, 0, 0), 1);
    expect_int("cropped 2072 pq topleft",
               fs_hdr_gles_hardware_oes(3840, 2072, 1, 1, 0, 0, 0), 1);
    expect_int("padded 2080 still included",
               fs_hdr_gles_hardware_oes(3840, 2080, 1, 1, 0, 0, 0), 1);
    expect_int("2071 stays off",
               fs_hdr_gles_hardware_oes(3840, 2071, 1, 1, 0, 0, 0), 0);
    expect_int("2072 without pq stays off",
               fs_hdr_gles_hardware_oes(3840, 2072, 0, 1, 0, 0, 0), 0);
    expect_int("2072 without topleft stays off",
               fs_hdr_gles_hardware_oes(3840, 2072, 1, 0, 0, 0, 0), 0);
    expect_int("2072 with mastering stays off",
               fs_hdr_gles_hardware_oes(3840, 2072, 1, 1, 1, 0, 0), 0);
    expect_int("2072 with cll stays off",
               fs_hdr_gles_hardware_oes(3840, 2072, 1, 1, 0, 1000, 400), 0);
    {
        char failed[128];
        int pass = fs_hdr_gles_hardware_oes_reasons(failed, sizeof(failed), 3840, 2072, 1, 0, 0, 0, 0);
        expect_int("reasons match the decision", pass, fs_hdr_gles_hardware_oes(3840, 2072, 1, 0, 0, 0, 0));
        expect_int("missing topleft is named", strcmp(failed, "chroma-top-left") == 0, 1);
        pass = fs_hdr_gles_hardware_oes_reasons(failed, sizeof(failed), 3840, 2072, 1, 1, 0, 0, 0);
        expect_int("2072 pass stays pass", pass, 1);
        expect_int("pass names none", strcmp(failed, "none") == 0, 1);
        pass = fs_hdr_gles_hardware_oes_reasons(failed, sizeof(failed), 1920, 1080, 0, 0, 1, 1000, 400);
        expect_int("many failures still fail", pass, 0);
        expect_int("each failed condition is named",
                   strcmp(failed, "pq,chroma-top-left,width,height,mastering-display,max-cll,max-fall") == 0, 1);
    }
    if (failures) {
        fprintf(stderr, "%d failed\n", failures);
        return 1;
    }
    return 0;
}
