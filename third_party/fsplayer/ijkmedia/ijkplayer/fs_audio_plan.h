/*
 * Decisions shared by the player and the host test.
 * The mutex around a seek slot stays in the caller.
 */
#ifndef FS_AUDIO_PLAN_H
#define FS_AUDIO_PLAN_H

#include <stdint.h>

/* Compatible decode asks for a real 2-channel PCM open. Other modes keep
 * the source channel count, including 6. */
static inline int fs_downmix_open_channels(int source_channels, int downmix_stereo)
{
    if (source_channels < 1)
        return source_channels;
    if (downmix_stereo && source_channels > 2)
        return 2;
    return source_channels;
}

/* Neither path flushes while the track is still playing. A playing
 * AudioTrack.flush wedges the HDMI HAL. PCM never flushes at all. */
static inline int fs_seek_flushes_track(int encoded)
{
    (void) encoded;
    return 0;
}

/* Encoded / passthrough seek, after the in-flight write has returned:
 * pause, then flush, then play. Not while a write is in progress, and
 * never for PCM. Close unstick is a different path. */
static inline int fs_seek_encoded_pause_flush_play(int encoded, int write_in_progress)
{
    return encoded && !write_in_progress;
}

/* After that flush, play again only when the user was not paused. */
static inline int fs_seek_resumes_after_flush(int pause_req)
{
    return pause_req ? 0 : 1;
}

/* 1 user, 2 seek, 3 buffering. Anything else is lifecycle. */
static inline const char *fs_pause_reason_name(int origin)
{
    switch (origin) {
    case 1: return "user";
    case 2: return "seek";
    case 3: return "buffering";
    default: return "lifecycle";
    }
}

/* A frozen clock during seek or buffering is not a dead player. */
static inline int fs_stall_reopens(int waiting_for_data, int stalled, int retries_left)
{
    if (waiting_for_data)
        return 0;
    return stalled && retries_left;
}

/* Empty buffer-indicator queue. PCM and AAC-to-AC-3 enter the existing
 * buffering state (picture pauses, the upper layer is told). IEC does
 * not: its track must keep running. The aac flag is part of the call so
 * the decision stays next to the output that used to skip buffering. */
static inline int fs_underrun_starts_buffering(int passthrough, int aac_ac3)
{
    (void) aac_ac3;
    return passthrough ? 0 : 1;
}

/* 1.0.33: any encoded output, including AAC-to-AC-3, holds the device
 * while paused or buffering. PCM holds it only for a user pause. */
static inline int fs_pause_holds_device(int device_pause, int encoded, int iec)
{
    (void) iec;
    return device_pause || encoded;
}

/* 1.0.33 ends seek buffering on the packet water mark. It does not wait
 * for the new picture. */
static inline int fs_seek_buffering_waits_for_picture(int after_seek_frame, int has_video)
{
    (void) after_seek_frame;
    (void) has_video;
    return 0;
}

/* After an AAC-to-AC-3 seek, hold that device until the new picture is
 * displayed. IEC and PCM are not held by this. */
static inline int fs_seek_quiet_holds(int quiet, int encoded, int iec)
{
    return quiet && encoded && !iec;
}

/* 1 = the audio clock may leave the seek target. It stays parked until
 * the new picture has been displayed, and while the user is paused. */
static inline int fs_seek_audio_clock_runs(int picture_shown, int user_paused)
{
    if (user_paused)
        return 0;
    return picture_shown ? 1 : 0;
}

/* 1 while an AAC-to-AC-3 seek is waiting for its new picture. */
int fs_aac_seek_quiet(void *player);

/* IEC and AAC-to-AC-3 park both clocks on the seek target. PCM leaves
 * them for the next decoded sample, which is the normal ffplay path. */
static inline int fs_seek_parks_both_clocks(int passthrough, int aac_ac3)
{
    return passthrough || aac_ac3;
}

/* Before the picture, or while the user is paused, the clock stays on
 * the parked target. It does not follow the running output clock. */
static inline double fs_clock_until_picture(double parked, double running,
                                            int picture_ready, int user_paused)
{
    if (!fs_seek_audio_clock_runs(picture_ready, user_paused))
        return parked;
    return running;
}

/* How long close waits for the audio thread after abort, before a
 * last-resort stop/release. Shorter than the 12s Java gate. */
static inline int fs_close_wait_ms(void)
{
    return 1500;
}

/* Close may stop and release a track that is still inside a write.
 * A seek must not: closing is 0 while the user is only seeking. */
static inline int fs_close_unstick(int closing, int write_in_progress)
{
    return closing && write_in_progress;
}

/* The audio thread was left inside a write. Keep the player object until
 * that thread has returned, so its callback is not use-after-free. */
static inline int fs_destroy_waits_for_audio(int abandoned, int thread_done)
{
    return abandoned && !thread_done;
}

/* A user pause already in effect survives a seek. */
static inline int fs_seek_keeps_user_pause(int pause_req)
{
    return pause_req ? 1 : 0;
}

typedef struct FsSeekCoalesce {
    int req;
    int id;
    int64_t pos;
} FsSeekCoalesce;

/* Latest target wins, including a seek that arrives before the previous
 * one has been taken. */
static inline void fs_seek_coalesce_put(FsSeekCoalesce *slot, int64_t pos)
{
    slot->pos = pos;
    slot->id += 1;
    if (slot->id <= 0)
        slot->id = 1;
    slot->req = 1;
}

static inline int fs_seek_coalesce_take(FsSeekCoalesce *slot, int64_t *pos, int *id)
{
    if (!slot->req)
        return 0;
    *pos = slot->pos;
    *id = slot->id;
    slot->req = 0;
    return 1;
}

#endif
