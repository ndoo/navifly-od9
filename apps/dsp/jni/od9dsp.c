/*
 * Android audio effect library: a cascade of up to 64 second-order sections
 * with a pre-gain, set as raw coefficients by the DSP app, followed by a
 * stereo width stage and a polarity switch per channel. A change of the settings, and switching on or off,
 * is a crossfade between the old and the new cascade.
 */
#include <errno.h>
#include <pthread.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#define MAX_SECTIONS 64
#define MAX_CHANNELS 8
#define PARAM_COEFS 0
#define PARAM_VERSION 1
#define PARAM_WIDTH 2
#define PARAM_RATE 3
#define PARAM_POLARITY 4
#define LIB_VERSION 5
#define WARM_MS 40
#define FADE_MS 40
#define MAX_WIDTH 4.0

typedef struct {
    uint32_t timeLow;
    uint16_t timeMid;
    uint16_t timeHiAndVersion;
    uint16_t clockSeq;
    uint8_t node[6];
} effect_uuid_t;

typedef struct {
    effect_uuid_t type;
    effect_uuid_t uuid;
    uint32_t apiVersion;
    uint32_t flags;
    uint16_t cpuLoad;
    uint16_t memoryUsage;
    char name[64];
    char implementor[64];
} effect_descriptor_t;

typedef struct {
    size_t frameCount;
    union {
        void *raw;
        float *f32;
        int16_t *s16;
    };
} audio_buffer_t;

typedef struct {
    int32_t (*getBuffer)(void *cookie, audio_buffer_t *buffer);
    int32_t (*releaseBuffer)(void *cookie, audio_buffer_t *buffer);
    void *cookie;
} buffer_provider_t;

typedef struct {
    audio_buffer_t buffer;
    uint32_t samplingRate;
    uint32_t channels;
    buffer_provider_t bufferProvider;
    uint8_t format;
    uint8_t accessMode;
    uint16_t mask;
} buffer_config_t;

typedef struct {
    buffer_config_t inputCfg;
    buffer_config_t outputCfg;
} effect_config_t;

typedef struct {
    int32_t status;
    uint32_t psize;
    uint32_t vsize;
    char data[];
} effect_param_t;

struct effect_interface_s;
typedef struct effect_interface_s **effect_handle_t;

struct effect_interface_s {
    int32_t (*process)(effect_handle_t self, audio_buffer_t *in, audio_buffer_t *out);
    int32_t (*command)(effect_handle_t self, uint32_t cmdCode, uint32_t cmdSize,
                       void *pCmdData, uint32_t *replySize, void *pReplyData);
    int32_t (*get_descriptor)(effect_handle_t self, effect_descriptor_t *pDescriptor);
    int32_t (*process_reverse)(effect_handle_t self, audio_buffer_t *in, audio_buffer_t *out);
};

typedef struct {
    uint32_t tag;
    uint32_t version;
    const char *name;
    const char *implementor;
    int32_t (*create_effect)(const effect_uuid_t *uuid, int32_t sessionId, int32_t ioId,
                             effect_handle_t *pHandle);
    int32_t (*release_effect)(effect_handle_t handle);
    int32_t (*get_descriptor)(const effect_uuid_t *uuid, effect_descriptor_t *pDescriptor);
} audio_effect_library_t;

enum {
    EFFECT_CMD_INIT,
    EFFECT_CMD_SET_CONFIG,
    EFFECT_CMD_RESET,
    EFFECT_CMD_ENABLE,
    EFFECT_CMD_DISABLE,
    EFFECT_CMD_SET_PARAM,
    EFFECT_CMD_SET_PARAM_DEFERRED,
    EFFECT_CMD_SET_PARAM_COMMIT,
    EFFECT_CMD_GET_PARAM,
    EFFECT_CMD_SET_DEVICE,
    EFFECT_CMD_SET_VOLUME,
    EFFECT_CMD_SET_AUDIO_MODE,
    EFFECT_CMD_SET_CONFIG_REVERSE,
    EFFECT_CMD_SET_INPUT_DEVICE,
    EFFECT_CMD_GET_CONFIG,
};

#define AUDIO_FORMAT_PCM_16_BIT 1
#define AUDIO_FORMAT_PCM_FLOAT 5
#define EFFECT_BUFFER_ACCESS_ACCUMULATE 2
#define EFFECT_FLAG_INSERT_LAST (2 << 3)

static const effect_descriptor_t descriptor = {
    .type = {0x6ff80a71, 0xf149, 0x419a, 0xab62, {0xf4, 0x12, 0x22, 0x9b, 0x73, 0x9a}},
    .uuid = {0x4d759a99, 0x993b, 0x46ea, 0x8931, {0x94, 0x51, 0x15, 0x62, 0xab, 0x2b}},
    .apiVersion = 2 << 16,
    .flags = EFFECT_FLAG_INSERT_LAST,
    .cpuLoad = 100,
    .memoryUsage = 8,
    .name = "OD9 DSP biquad cascade",
    .implementor = "navifly-od9",
};

typedef struct {
    double gain;
    int32_t count;
    double c[MAX_SECTIONS][5]; /* b0 b1 b2 a1 a2 */
} coefs_t;

typedef struct {
    const struct effect_interface_s *itfe;
    effect_config_t config;
    int enabled;
    int running;
    int channels;
    pthread_mutex_t lock;
    coefs_t pending;
    double pending_width;
    uint32_t pending_pol;
    int dirty;
    coefs_t cur, old;
    double cur_width, old_width;
    uint32_t cur_pol, old_pol;
    double z[MAX_CHANNELS][MAX_SECTIONS][2];
    double zo[MAX_CHANNELS][MAX_SECTIONS][2];
    int warm_len, fade_len, fade_left;
    uint32_t rnd;
} context_t;

static int popcount32(uint32_t v)
{
    int n = 0;
    for (; v; v &= v - 1)
        n++;
    return n;
}

static int set_config(context_t *ctx, const effect_config_t *cfg)
{
    int ch = popcount32(cfg->inputCfg.channels);

    if (cfg->inputCfg.samplingRate != cfg->outputCfg.samplingRate ||
        cfg->inputCfg.channels != cfg->outputCfg.channels ||
        cfg->inputCfg.format != cfg->outputCfg.format)
        return -EINVAL;
    if (cfg->inputCfg.format != AUDIO_FORMAT_PCM_16_BIT &&
        cfg->inputCfg.format != AUDIO_FORMAT_PCM_FLOAT)
        return -EINVAL;
    if (ch < 1 || ch > MAX_CHANNELS)
        return -EINVAL;
    ctx->config = *cfg;
    ctx->channels = ch;
    ctx->fade_len = (int)(cfg->inputCfg.samplingRate / 1000 * FADE_MS);
    ctx->warm_len = (int)(cfg->inputCfg.samplingRate / 1000 * WARM_MS);
    if (ctx->fade_len < 1)
        ctx->fade_len = 1;
    ctx->fade_left = 0;
    memset(ctx->z, 0, sizeof(ctx->z));
    return 0;
}

static inline double tpdf(context_t *ctx)
{
    uint32_t a, b;

    ctx->rnd = ctx->rnd * 1664525u + 1013904223u;
    a = ctx->rnd >> 16;
    ctx->rnd = ctx->rnd * 1664525u + 1013904223u;
    b = ctx->rnd >> 16;
    return ((double)a - (double)b) / 65536.0;
}

/* Polarity alone changes no sample value beyond its sign, so it needs no dither. */
static int exact(const coefs_t *c, double width)
{
    return c->count == 0 && c->gain == 1.0 && width == 1.0;
}

/*
 * The leading sections that stay the same keep their state, scaled to the new gain. The new
 * cascade runs unheard for warm_len frames first, so that its start-up has decayed.
 */
static void start_fade(context_t *ctx, const coefs_t *next, double width, uint32_t pol)
{
    int ch, s, same = 0;
    double scale = ctx->cur.gain > 0.0 ? next->gain / ctx->cur.gain : 0.0;

    while (scale > 0.0 && same < next->count && same < ctx->cur.count &&
           memcmp(next->c[same], ctx->cur.c[same], sizeof(next->c[0])) == 0)
        same++;
    if (same == next->count && same == ctx->cur.count && scale == 1.0 &&
        width == ctx->cur_width && pol == ctx->cur_pol)
        return;
    ctx->old = ctx->cur;
    ctx->old_width = ctx->cur_width;
    ctx->old_pol = ctx->cur_pol;
    memcpy(ctx->zo, ctx->z, sizeof(ctx->z));
    ctx->cur = *next;
    ctx->cur_width = width;
    ctx->cur_pol = pol;
    for (ch = 0; ch < MAX_CHANNELS; ch++) {
        for (s = 0; s < same; s++) {
            ctx->z[ch][s][0] *= scale;
            ctx->z[ch][s][1] *= scale;
        }
        memset(ctx->z[ch] + same, 0, (MAX_SECTIONS - same) * sizeof(ctx->z[ch][0]));
    }
    ctx->fade_left = ctx->fade_len + (same == next->count ? 0 : ctx->warm_len);
}

static inline double cascade(const coefs_t *c, double (*z)[2], double x)
{
    int s;

    x *= c->gain;
    for (s = 0; s < c->count; s++) {
        const double *k = c->c[s];
        double y = k[0] * x + z[s][0];

        z[s][0] = k[1] * x - k[3] * y + z[s][1];
        z[s][1] = k[2] * x - k[4] * y;
        x = y;
    }
    return x;
}

static int32_t fx_process(effect_handle_t self, audio_buffer_t *in, audio_buffer_t *out)
{
    static const coefs_t identity = {.gain = 1.0};
    context_t *ctx = (context_t *)self;
    size_t frames, i;
    int ch, nch, is_float, accumulate;
    double xs[MAX_CHANNELS];

    if (!ctx || !in || !out || !in->raw || !out->raw || in->frameCount != out->frameCount)
        return -EINVAL;
    if (!ctx->running) {
        if (!ctx->enabled)
            return -ENODATA;
        ctx->cur = identity;
        ctx->cur_width = 1.0;
        ctx->cur_pol = 0;
        ctx->fade_left = 0;
        memset(ctx->z, 0, sizeof(ctx->z));
        ctx->running = 1;
        ctx->dirty = 1;
    }
    if (ctx->dirty && !ctx->fade_left && pthread_mutex_trylock(&ctx->lock) == 0) {
        int on = ctx->enabled;
        coefs_t next = on ? ctx->pending : identity;
        double width = on ? ctx->pending_width : 1.0;
        uint32_t pol = on ? ctx->pending_pol : 0;

        ctx->dirty = 0;
        pthread_mutex_unlock(&ctx->lock);
        start_fade(ctx, &next, width, pol);
    }
    if (!ctx->enabled && !ctx->fade_left && !ctx->dirty && exact(&ctx->cur, ctx->cur_width) &&
        !ctx->cur_pol) {
        ctx->running = 0;
        return -ENODATA;
    }

    frames = in->frameCount;
    nch = ctx->channels;
    is_float = ctx->config.inputCfg.format == AUDIO_FORMAT_PCM_FLOAT;
    accumulate = ctx->config.outputCfg.accessMode == EFFECT_BUFFER_ACCESS_ACCUMULATE;

    for (i = 0; i < frames; i++) {
        double t = 1.0, w = ctx->cur_width;
        int plain;

        if (ctx->fade_left) {
            t = 1.0 - (double)--ctx->fade_left / (double)ctx->fade_len;
            t = t < 0.0 ? 0.0 : t * t * (3.0 - 2.0 * t);
            w = ctx->old_width + (w - ctx->old_width) * t;
        }
        plain = t == 1.0 && exact(&ctx->cur, w);
        for (ch = 0; ch < nch; ch++) {
            size_t k = i * nch + ch;
            double in_x = is_float ? (double)in->f32[k] : (double)in->s16[k];
            double x = cascade(&ctx->cur, ctx->z[ch], in_x);

            if (t < 1.0) {
                double o = cascade(&ctx->old, ctx->zo[ch], in_x);

                if (o != o) {
                    memset(ctx->zo[ch], 0, sizeof(ctx->zo[ch]));
                    o = 0.0;
                }
                x = o + (x - o) * t;
            }
            if (x != x) {
                memset(ctx->z[ch], 0, sizeof(ctx->z[ch]));
                x = 0.0;
            }
            xs[ch] = x;
        }
        if (nch == 2 && w != 1.0) {
            double mid = (xs[0] + xs[1]) * 0.5, side = (xs[0] - xs[1]) * 0.5 * w;

            xs[0] = mid + side;
            xs[1] = mid - side;
        }
        if (ctx->cur_pol || (t < 1.0 && ctx->old_pol)) {
            for (ch = 0; ch < nch; ch++) {
                double to = (ctx->cur_pol >> ch) & 1 ? -1.0 : 1.0;
                double from = t < 1.0 ? ((ctx->old_pol >> ch) & 1 ? -1.0 : 1.0) : to;

                xs[ch] *= from + (to - from) * t;
            }
        }
        for (ch = 0; ch < nch; ch++) {
            size_t k = i * nch + ch;
            double x = xs[ch];

            if (is_float) {
                out->f32[k] = accumulate ? out->f32[k] + (float)x : (float)x;
            } else {
                double y = plain ? x : x + tpdf(ctx);
                int32_t v;

                if (accumulate)
                    y += (double)out->s16[k];
                if (y >= 32767.0)
                    v = 32767;
                else if (y <= -32768.0)
                    v = -32768;
                else
                    v = (int32_t)(y < 0 ? y - 0.5 : y + 0.5);
                out->s16[k] = (int16_t)v;
            }
        }
    }
    return 0;
}

static int set_coefs(context_t *ctx, const char *value, uint32_t vsize)
{
    coefs_t c;
    int32_t count;
    int s, k;

    if (vsize < 12)
        return -EINVAL;
    memcpy(&c.gain, value, 8);
    memcpy(&count, value + 8, 4);
    if (count < 0 || count > MAX_SECTIONS || vsize < 12 + (uint32_t)count * 40)
        return -EINVAL;
    if (!(c.gain >= 0.0 && c.gain <= 16.0))
        return -EINVAL;
    c.count = count;
    for (s = 0; s < count; s++) {
        for (k = 0; k < 5; k++) {
            double v;

            memcpy(&v, value + 12 + s * 40 + k * 8, 8);
            if (!(v > -64.0 && v < 64.0))
                return -EINVAL;
            c.c[s][k] = v;
        }
    }
    pthread_mutex_lock(&ctx->lock);
    ctx->pending = c;
    ctx->dirty = 1;
    pthread_mutex_unlock(&ctx->lock);
    return 0;
}

static int set_width(context_t *ctx, const char *value, uint32_t vsize)
{
    double w;

    if (vsize < 8)
        return -EINVAL;
    memcpy(&w, value, 8);
    if (!(w >= 0.0 && w <= MAX_WIDTH))
        return -EINVAL;
    pthread_mutex_lock(&ctx->lock);
    ctx->pending_width = w;
    ctx->dirty = 1;
    pthread_mutex_unlock(&ctx->lock);
    return 0;
}

static int set_polarity(context_t *ctx, const char *value, uint32_t vsize)
{
    uint32_t pol;

    if (vsize < 4)
        return -EINVAL;
    memcpy(&pol, value, 4);
    if (pol >> MAX_CHANNELS)
        return -EINVAL;
    pthread_mutex_lock(&ctx->lock);
    ctx->pending_pol = pol;
    ctx->dirty = 1;
    pthread_mutex_unlock(&ctx->lock);
    return 0;
}

static int32_t fx_command(effect_handle_t self, uint32_t cmdCode, uint32_t cmdSize,
                          void *pCmdData, uint32_t *replySize, void *pReplyData)
{
    context_t *ctx = (context_t *)self;

    if (!ctx)
        return -EINVAL;

    switch (cmdCode) {
    case EFFECT_CMD_INIT:
        if (!pReplyData || !replySize || *replySize != sizeof(int32_t))
            return -EINVAL;
        *(int32_t *)pReplyData = 0;
        return 0;
    case EFFECT_CMD_SET_CONFIG:
        if (!pCmdData || cmdSize != sizeof(effect_config_t) || !pReplyData || !replySize ||
            *replySize != sizeof(int32_t))
            return -EINVAL;
        *(int32_t *)pReplyData = set_config(ctx, (const effect_config_t *)pCmdData);
        return 0;
    case EFFECT_CMD_GET_CONFIG:
        if (!pReplyData || !replySize || *replySize != sizeof(effect_config_t))
            return -EINVAL;
        *(effect_config_t *)pReplyData = ctx->config;
        return 0;
    case EFFECT_CMD_RESET:
        memset(ctx->z, 0, sizeof(ctx->z));
        return 0;
    case EFFECT_CMD_ENABLE:
    case EFFECT_CMD_DISABLE:
        if (!pReplyData || !replySize || *replySize != sizeof(int32_t))
            return -EINVAL;
        pthread_mutex_lock(&ctx->lock);
        ctx->enabled = cmdCode == EFFECT_CMD_ENABLE;
        ctx->dirty = 1;
        pthread_mutex_unlock(&ctx->lock);
        *(int32_t *)pReplyData = 0;
        return 0;
    case EFFECT_CMD_SET_PARAM: {
        effect_param_t *p = (effect_param_t *)pCmdData;
        uint32_t voff;
        int32_t id;

        if (!p || cmdSize < sizeof(effect_param_t) + 4 || !pReplyData || !replySize ||
            *replySize != sizeof(int32_t) || p->psize != 4)
            return -EINVAL;
        voff = sizeof(effect_param_t) + 4;
        if (p->vsize > cmdSize - voff)
            return -EINVAL;
        memcpy(&id, p->data, 4);
        *(int32_t *)pReplyData =
            id == PARAM_COEFS ? set_coefs(ctx, (const char *)p + voff, p->vsize)
            : id == PARAM_WIDTH ? set_width(ctx, (const char *)p + voff, p->vsize)
            : id == PARAM_POLARITY ? set_polarity(ctx, (const char *)p + voff, p->vsize)
            : -EINVAL;
        return 0;
    }
    case EFFECT_CMD_GET_PARAM: {
        effect_param_t *p = (effect_param_t *)pCmdData;
        effect_param_t *r = (effect_param_t *)pReplyData;
        int32_t id, v = LIB_VERSION;

        if (!p || cmdSize < sizeof(effect_param_t) + 4 || p->psize != 4 || !r || !replySize ||
            *replySize < sizeof(effect_param_t) + 8)
            return -EINVAL;
        memcpy(r, p, sizeof(effect_param_t) + 4);
        memcpy(&id, p->data, 4);
        if (id == PARAM_RATE)
            v = (int32_t)ctx->config.inputCfg.samplingRate;
        else if (id != PARAM_VERSION) {
            r->status = -EINVAL;
            r->vsize = 0;
            *replySize = sizeof(effect_param_t) + 4;
            return 0;
        }
        r->status = 0;
        r->vsize = 4;
        memcpy(r->data + 4, &v, 4);
        *replySize = sizeof(effect_param_t) + 8;
        return 0;
    }
    case EFFECT_CMD_SET_DEVICE:
    case EFFECT_CMD_SET_VOLUME:
    case EFFECT_CMD_SET_AUDIO_MODE:
        return 0;
    default:
        return -EINVAL;
    }
}

static int32_t fx_get_descriptor(effect_handle_t self, effect_descriptor_t *pDescriptor)
{
    if (!self || !pDescriptor)
        return -EINVAL;
    *pDescriptor = descriptor;
    return 0;
}

static const struct effect_interface_s interface = {
    fx_process,
    fx_command,
    fx_get_descriptor,
    NULL,
};

static int32_t lib_create(const effect_uuid_t *uuid, int32_t sessionId, int32_t ioId,
                          effect_handle_t *pHandle)
{
    context_t *ctx;

    (void)sessionId;
    (void)ioId;
    if (!uuid || !pHandle)
        return -EINVAL;
    if (memcmp(uuid, &descriptor.uuid, sizeof(*uuid)) != 0)
        return -ENOENT;
    ctx = calloc(1, sizeof(*ctx));
    if (!ctx)
        return -ENOMEM;
    ctx->itfe = &interface;
    ctx->channels = 2;
    ctx->config.inputCfg.format = AUDIO_FORMAT_PCM_16_BIT;
    ctx->config.outputCfg.format = AUDIO_FORMAT_PCM_16_BIT;
    ctx->cur.gain = 1.0;
    ctx->pending.gain = 1.0;
    ctx->pending_width = 1.0;
    ctx->cur_width = 1.0;
    ctx->fade_len = 48 * FADE_MS;
    ctx->warm_len = 48 * WARM_MS;
    ctx->rnd = 0x12345678u;
    pthread_mutex_init(&ctx->lock, NULL);
    *pHandle = (effect_handle_t)ctx;
    return 0;
}

static int32_t lib_release(effect_handle_t handle)
{
    context_t *ctx = (context_t *)handle;

    if (!ctx)
        return -EINVAL;
    pthread_mutex_destroy(&ctx->lock);
    free(ctx);
    return 0;
}

static int32_t lib_get_descriptor(const effect_uuid_t *uuid, effect_descriptor_t *pDescriptor)
{
    if (!uuid || !pDescriptor)
        return -EINVAL;
    if (memcmp(uuid, &descriptor.uuid, sizeof(*uuid)) != 0)
        return -ENOENT;
    *pDescriptor = descriptor;
    return 0;
}

__attribute__((visibility("default"))) audio_effect_library_t AELI = {
    .tag = ('A' << 24) | ('E' << 16) | ('L' << 8) | 'T',
    .version = 3 << 16,
    .name = "OD9 DSP",
    .implementor = "navifly-od9",
    .create_effect = lib_create,
    .release_effect = lib_release,
    .get_descriptor = lib_get_descriptor,
};
