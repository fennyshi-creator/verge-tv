#include "fs_audio_plan.h"

#include <stdio.h>
#include <string.h>

static int g_failed;

static void expect_int(const char *name, int got, int want)
{
    if (got != want) {
        fprintf(stderr, "FAIL %s: got %d want %d\n", name, got, want);
        g_failed++;
    }
}

int main(void)
{
    expect_int("compat 6 to 2", fs_downmix_open_channels(6, 1), 2);
    expect_int("compat 8 to 2", fs_downmix_open_channels(8, 1), 2);
    expect_int("compat stereo stays", fs_downmix_open_channels(2, 1), 2);
    expect_int("pcm keeps 6", fs_downmix_open_channels(6, 0), 6);
    expect_int("pcm keeps 2", fs_downmix_open_channels(2, 0), 2);

    expect_int("pcm seek does not flush", fs_seek_flushes_track(0), 0);
    expect_int("encoded seek does not flush while playing", fs_seek_flushes_track(1), 0);
    expect_int("encoded seek pause-flush-play after write", fs_seek_encoded_pause_flush_play(1, 0), 1);
    expect_int("encoded seek waits out the write", fs_seek_encoded_pause_flush_play(1, 1), 0);
    expect_int("pcm seek does not pause-flush-play", fs_seek_encoded_pause_flush_play(0, 0), 0);
    expect_int("playing seek may resume", fs_seek_resumes_after_flush(0), 1);
    expect_int("paused seek stays paused", fs_seek_resumes_after_flush(1), 0);
    expect_int("user pause names user", strcmp(fs_pause_reason_name(1), "user") == 0, 1);
    expect_int("seek pause names seek", strcmp(fs_pause_reason_name(2), "seek") == 0, 1);
    expect_int("buffer names buffering", strcmp(fs_pause_reason_name(3), "buffering") == 0, 1);
    expect_int("seek does not rebuild", fs_stall_reopens(1, 1, 1), 0);
    expect_int("buffering does not rebuild", fs_stall_reopens(1, 1, 1), 0);
    expect_int("a real stall may rebuild once", fs_stall_reopens(0, 1, 1), 1);
    expect_int("retries spent do not rebuild", fs_stall_reopens(0, 1, 0), 0);
    expect_int("pcm underrun buffers", fs_underrun_starts_buffering(0, 0), 1);
    expect_int("iec underrun does not enter buffering", fs_underrun_starts_buffering(1, 0), 0);
    expect_int("aac-ac3 empty queue enters buffering", fs_underrun_starts_buffering(0, 1), 1);
    expect_int("aac buffering holds the device", fs_pause_holds_device(0, 1, 0), 1);
    expect_int("iec buffering still holds the device", fs_pause_holds_device(0, 1, 1), 1);
    expect_int("user pause holds the device", fs_pause_holds_device(1, 1, 0), 1);
    expect_int("pcm buffering does not hold the device", fs_pause_holds_device(0, 0, 0), 0);
    expect_int("seek buffering does not wait for the picture", fs_seek_buffering_waits_for_picture(1, 1), 0);
    expect_int("picture already queued still does not gate buffering", fs_seek_buffering_waits_for_picture(0, 1), 0);
    expect_int("audio only does not wait for a picture", fs_seek_buffering_waits_for_picture(1, 0), 0);
    expect_int("aac seek holds until the picture", fs_seek_quiet_holds(1, 1, 0), 1);
    expect_int("iec seek is not held by the picture wait", fs_seek_quiet_holds(1, 1, 1), 0);
    expect_int("pcm seek is not held by the picture wait", fs_seek_quiet_holds(1, 0, 0), 0);
    expect_int("quiet off does not hold", fs_seek_quiet_holds(0, 1, 0), 0);
    expect_int("audio clock waits for the picture", fs_seek_audio_clock_runs(0, 0), 0);
    expect_int("audio clock runs once the picture is out", fs_seek_audio_clock_runs(1, 0), 1);
    expect_int("user pause keeps the clock stopped", fs_seek_audio_clock_runs(1, 1), 0);
    expect_int("aac parks both clocks", fs_seek_parks_both_clocks(0, 1), 1);
    expect_int("iec parks both clocks", fs_seek_parks_both_clocks(1, 0), 1);
    expect_int("pcm does not park clocks", fs_seek_parks_both_clocks(0, 0), 0);
    expect_int("audio clock stays on the seek target",
               (int)(fs_clock_until_picture(836861.0, 900000.0, 0, 0)), 836861);
    expect_int("video clock uses the same target",
               (int)(fs_clock_until_picture(836861.0, 659816.0, 0, 0)), 836861);
    expect_int("audio clock follows once the picture is out",
               (int)(fs_clock_until_picture(836861.0, 837000.0, 1, 0)), 837000);
    expect_int("paused clock stays on the target",
               (int)(fs_clock_until_picture(836861.0, 900000.0, 1, 1)), 836861);
    expect_int("close wait is at least a second", fs_close_wait_ms() >= 1000, 1);
    expect_int("close wait stays under two seconds", fs_close_wait_ms() <= 2000, 1);
    expect_int("stuck write unsticks on close", fs_close_unstick(1, 1), 1);
    expect_int("idle close does not unstick", fs_close_unstick(1, 0), 0);
    expect_int("seek does not unstick", fs_close_unstick(0, 1), 0);
    expect_int("abandoned thread keeps the player", fs_destroy_waits_for_audio(1, 0), 1);
    expect_int("finished thread can be freed", fs_destroy_waits_for_audio(1, 1), 0);
    expect_int("joined close frees immediately", fs_destroy_waits_for_audio(0, 1), 0);
    expect_int("paused seek stays paused", fs_seek_keeps_user_pause(1), 1);
    expect_int("playing seek may resume", fs_seek_keeps_user_pause(0), 0);

    {
        FsSeekCoalesce slot;
        int64_t pos = 0;
        int id = 0;
        slot.req = 0;
        slot.id = 0;
        slot.pos = 0;
        fs_seek_coalesce_put(&slot, 1000);
        fs_seek_coalesce_put(&slot, 9000);
        expect_int("second seek still pending", slot.req, 1);
        expect_int("take latest", fs_seek_coalesce_take(&slot, &pos, &id), 1);
        expect_int("latest position", (int) pos, 9000);
        expect_int("two puts", id, 2);
        expect_int("taken clears", slot.req, 0);
        expect_int("empty take", fs_seek_coalesce_take(&slot, &pos, &id), 0);
        fs_seek_coalesce_put(&slot, 4000);
        expect_int("seek during previous", slot.req, 1);
        expect_int("take the one that arrived late", fs_seek_coalesce_take(&slot, &pos, &id), 1);
        expect_int("late position", (int) pos, 4000);
        expect_int("backward id", id, 3);
    }

    if (g_failed) {
        fprintf(stderr, "%d assertion(s) failed\n", g_failed);
        return 1;
    }
    printf("fs_audio_plan_test ok\n");
    return 0;
}
