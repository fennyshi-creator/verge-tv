/*
 * ijkplayer_android.c
 *
 * Copyright (c) 2013 Bilibili
 * Copyright (c) 2013 Zhang Rui <bbcallen@gmail.com>
 *
 * This file is part of ijkPlayer.
 *
 * ijkPlayer is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 2.1 of the License, or (at your option) any later version.
 *
 * ijkPlayer is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with ijkPlayer; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA
 */

#include "ijkplayer_android.h"

#include <assert.h>
#include <stdio.h>
#include "ijksdl/android/ijksdl_android.h"
#include "../ff_fferror.h"
#include "../ff_ffplay.h"
#include "../ijkplayer_internal.h"
#include "../pipeline/ffpipeline_ffplay.h"
#include "pipeline/ffpipeline_android.h"
#include "ijksdl/android/android_audiotrack.h"
#include "ijksdl/android/verge_vendor.h"
#include "ijksdl/android/verge_vulkan_fallback.h"
#include "ijksdl/android/vulkan/fs_vulkan_hdr.h"

IjkMediaPlayer *ijkmp_android_create(int(*msg_loop)(void*))
{
    IjkMediaPlayer *mp = ijkmp_create(msg_loop);
    if (!mp)
        goto fail;

    {
        char detail[512];
        char line[640];
        int gles = verge_vendor_wants_gles_device(detail, sizeof(detail));
        int old_platform = verge_vulkan_platform_is_old_device();
        snprintf(line, sizeof(line), "video-output props %s gles=%d old_platform=%d",
                 detail, gles, old_platform);
        fs_passthrough_log_line(line);
        if (gles) {
            ALOGI("vendor match: OpenGL ES 3 video output, Vulkan instance is not created\n");
            fs_passthrough_log_line("video-output request backend=gles3 reason=vendor-match stage=native-setup");
            mp->ffplayer->vout = SDL_VoutAndroid_CreateForOpenGLES3();
        } else if (old_platform) {
            /*
             * Present backend only. This does not set the Dune/Realtek
             * allowlist, so the direct HDR window stays off.
             */
            ALOGI("old platform: OpenGL ES 3 video output, Vulkan instance is not created\n");
            fs_passthrough_log_line("video-output request backend=gles3 reason=old-platform stage=native-setup");
            mp->ffplayer->vout = SDL_VoutAndroid_CreateForOpenGLES3();
        } else if (verge_vulkan_fallback_failed()) {
            ALOGI("vulkan failed earlier in this process: OpenGL ES 3 video output\n");
            fs_passthrough_log_line("video-output request backend=gles3 reason=vulkan-unusable stage=native-setup");
            mp->ffplayer->vout = SDL_VoutAndroid_CreateForOpenGLES3();
        } else {
            mp->ffplayer->vout = SDL_VoutAndroid_CreateForVulkan();
            if (mp->ffplayer->vout) {
                fs_passthrough_log_line("video-output request backend=vulkan result=created stage=native-setup");
            } else {
                fs_passthrough_log_line("video-output request backend=vulkan result=create-failed stage=native-setup");
                verge_vulkan_fallback_mark();
                fs_passthrough_log_line("video-output request backend=gles3 reason=vulkan-create-failed stage=native-setup");
                mp->ffplayer->vout = SDL_VoutAndroid_CreateForOpenGLES3();
            }
        }
    }
    if (!mp->ffplayer->vout)
        goto fail;

    /*
     * 字幕纹理层（SDL_GPU）：和 vout 的 Vulkan 渲染器共用 device/queue，
     * 对应 iOS 在 ijkmp_ios_set_glview_l 里调 SDL_CreateGPU_WithContext。
     * 所有权归 ffplayer，由 ffp_destroy 里的 SDL_GPUFreeP 释放。
     */
    mp->ffplayer->gpu = SDL_VoutAndroid_GetGPU(mp->ffplayer->vout);
    SDL_VoutAndroid_BindPlayerGPU(mp->ffplayer->vout, &mp->ffplayer->gpu);
    if (mp->ffplayer->gpu) {
        ALOGI("subtitle gpu ready\n");
    } else {
        mp->ffplayer->subtitle_mix = 0;
        ALOGE("video rendering not provide gpu context,subtile feature will be disabled");
    }

    /* 缩放模式（等比完整显示/铺满/拉伸），之后可通过 setPropertyInt64 改 */
    SDL_VoutAndroid_SetScalingMode(mp->ffplayer->vout, mp->ffplayer->video_scaling_mode);
    /* 旋转属性可能是在 vout 存在之前设置的（配置播放器 → setDisplay → prepare 的顺序很常见），
       这里把存下的值补推一次，否则那次设置会丢。 */
    SDL_VoutAndroid_SetRotateDegrees(mp->ffplayer->vout,
                                     mp->ffplayer->x_rotate_degrees,
                                     mp->ffplayer->y_rotate_degrees,
                                     mp->ffplayer->z_rotate_degrees);

    mp->ffplayer->pipeline = ffpipeline_create_from_android(mp->ffplayer);
    if (!mp->ffplayer->pipeline)
        goto fail;

    ffpipeline_set_vout(mp->ffplayer->pipeline, mp->ffplayer->vout);

    return mp;

fail:
    ijkmp_dec_ref_p(&mp);
    return NULL;
}

/*
 * setOption only writes the player dictionary. prepare copies it onto
 * vulkan_hdr_output. setSurface runs before prepare, so read the dictionary
 * here and store the field before the renderer creates the swapchain.
 */
static void ijkmp_apply_recorded_vulkan_hdr(FFPlayer *ffp)
{
    AVDictionaryEntry *entry;
    int requested;
    char line[128];
    if (!ffp)
        return;
    entry = av_dict_get(ffp->player_opts, "vulkan-hdr-output", NULL, 0);
    requested = fs_vulkan_hdr_requested(ffp->vulkan_hdr_output,
                                        entry != NULL,
                                        entry ? entry->value : NULL);
    ffp->vulkan_hdr_output = requested;
    snprintf(line, sizeof(line),
             "hdr-output vulkan field=%d source=%s",
             requested, entry ? "option" : "player");
    fs_passthrough_log_line(line);
}

void ijkmp_android_push_vulkan_hdr_output(FFPlayer *ffp)
{
    if (!ffp || !ffp->vout)
        return;
    SDL_VoutAndroid_SetVulkanHdrOutput(ffp->vout, ffp->vulkan_hdr_output ? 1 : 0);
}

void ijkmp_android_set_surface_l(JNIEnv *env, IjkMediaPlayer *mp, jobject android_surface)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return;

    ijkmp_apply_recorded_vulkan_hdr(mp->ffplayer);
    SDL_VoutAndroid_SetHdrWindowOutput(mp->ffplayer->vout, mp->ffplayer->hdr_window_output);
    SDL_VoutAndroid_SetVulkanHdrOutput(mp->ffplayer->vout, mp->ffplayer->vulkan_hdr_output);
    SDL_VoutAndroid_SetAndroidSurface(env, mp->ffplayer->vout, android_surface);
    ffpipeline_set_surface(env, mp->ffplayer->pipeline, android_surface);
}

int ijkmp_android_set_background_image(IjkMediaPlayer *mp, const void *pixels, int width, int height)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return -1;

    SDL_VoutAndroid_SetBackgroundImage(mp->ffplayer->vout, pixels, width, height);
    return 0;
}

int ijkmp_android_set_background_blur(IjkMediaPlayer *mp, int iterations, float sigma)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return -1;

    SDL_VoutAndroid_SetBackgroundBlur(mp->ffplayer->vout, iterations, sigma);
    return 0;
}

int ijkmp_android_set_color_adjust(IjkMediaPlayer *mp, float brightness, float saturation, float contrast)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return -1;

    SDL_VoutAndroid_SetColorAdjust(mp->ffplayer->vout, brightness, saturation, contrast);
    return 0;
}

int ijkmp_android_set_background_color(IjkMediaPlayer *mp, int red, int green, int blue)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return -1;

    SDL_VoutAndroid_SetBackgroundColor(mp->ffplayer->vout, red, green, blue);
    return 0;
}

int ijkmp_android_set_allow_hdr_direct_display(IjkMediaPlayer *mp, int allow)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return -1;

    SDL_VoutAndroid_SetAllowHDRDirectDisplay(mp->ffplayer->vout, allow);
    return 0;
}

int ijkmp_android_is_direct_display_hdr_supported(IjkMediaPlayer *mp)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return 0;

    return SDL_VoutAndroid_IsDirectDisplayHDRSupported(mp->ffplayer->vout);
}

int ijkmp_android_is_hdr_content(IjkMediaPlayer *mp)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return 0;

    return SDL_VoutAndroid_IsHDRContent(mp->ffplayer->vout);
}

int ijkmp_android_take_snapshot(IjkMediaPlayer *mp, int type,
                                int *out_w, int *out_h, void **out_pixels)
{
    if (!mp || !mp->ffplayer || !mp->ffplayer->vout)
        return -1;

    /*
     * 静止时视频线程没有新帧可画，先请求一次强制刷新让它把当前帧重新显示一遍
     * （和 refreshPicture 用的是同一个开关）。
     *
     * 限制：MediaCodec 零拷贝通路下，上一帧的 AImage 在显示后已经还给 ImageReader，
     * 暂停时重画会 acquire 失败（日志 "acquire latest image failed"），此时快照返回 -1。
     * 要做到 iOS 那样暂停也能截，需要在渲染器里留住最后一帧（拷贝成自己的 image，
     * 或者把 AImage 的持有权延到下一帧），见 TODO。
     */
    ffp_refresh_picture(mp->ffplayer);

    return SDL_VoutAndroid_TakeSnapshot(mp->ffplayer->vout, type,
                                        out_w, out_h, out_pixels);
}

void ijkmp_android_set_surface(JNIEnv *env, IjkMediaPlayer *mp, jobject android_surface)
{
    if (!mp)
        return;

    MPTRACE("ijkmp_set_android_surface(surface=%p)", (void*)android_surface);
    pthread_mutex_lock(&mp->mutex);
    ijkmp_android_set_surface_l(env, mp, android_surface);
    pthread_mutex_unlock(&mp->mutex);
    MPTRACE("ijkmp_set_android_surface(surface=%p)=void", (void*)android_surface);
}

void ijkmp_android_set_volume(JNIEnv *env, IjkMediaPlayer *mp, float left, float right)
{
    if (!mp)
        return;

    MPTRACE("ijkmp_android_set_volume(%f, %f)", left, right);
    pthread_mutex_lock(&mp->mutex);

    if (mp && mp->ffplayer && mp->ffplayer->pipeline) {
        ffpipeline_set_volume(mp->ffplayer->pipeline, left, right);
    }

    pthread_mutex_unlock(&mp->mutex);
    MPTRACE("ijkmp_android_set_volume(%f, %f)=void", left, right);
}

int ijkmp_android_get_audio_session_id(JNIEnv *env, IjkMediaPlayer *mp)
{
    int audio_session_id = 0;
    if (!mp)
        return audio_session_id;

    MPTRACE("%s()", __func__);
    pthread_mutex_lock(&mp->mutex);

    if (mp && mp->ffplayer && mp->ffplayer->aout) {
        audio_session_id = SDL_AoutGetAudioSessionId(mp->ffplayer->aout);
    }

    pthread_mutex_unlock(&mp->mutex);
    MPTRACE("%s()=%d", __func__, audio_session_id);

    return audio_session_id;
}

void ijkmp_android_set_mediacodec_select_callback(IjkMediaPlayer *mp, bool (*callback)(void *opaque, ijkmp_mediacodecinfo_context *mcc), void *opaque)
{
    if (!mp)
        return;

    MPTRACE("ijkmp_android_set_mediacodec_select_callback()");
    pthread_mutex_lock(&mp->mutex);

    if (mp && mp->ffplayer && mp->ffplayer->pipeline) {
        ffpipeline_set_mediacodec_select_callback(mp->ffplayer->pipeline, callback, opaque);
    }

    pthread_mutex_unlock(&mp->mutex);
    MPTRACE("ijkmp_android_set_mediacodec_select_callback()=void");
}
