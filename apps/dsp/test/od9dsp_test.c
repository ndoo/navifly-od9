/* Host checks of the effect library's processing; run by test/run.sh. */
#include "../jni/od9dsp.c"

#include <math.h>
#include <stdio.h>

static int failed;

static void check(const char *what, int ok)
{
    printf("%s  %s\n", ok ? "ok    " : "FAIL  ", what);
    failed += !ok;
}

static int32_t command(effect_handle_t h, uint32_t code, uint32_t size, void *data)
{
    int32_t reply = -1;
    uint32_t rs = sizeof(reply);
    int32_t r = (*h)->command(h, code, size, data, &rs, &reply);

    return r ? r : reply;
}

static int32_t set_param(effect_handle_t h, int32_t id, const void *value, uint32_t vsize)
{
    char buf[sizeof(effect_param_t) + 4 + 12 + 40 * (MAX_SECTIONS + 1)];
    effect_param_t *p = (effect_param_t *)buf;

    p->status = 0;
    p->psize = 4;
    p->vsize = vsize;
    memcpy(p->data, &id, 4);
    memcpy(p->data + 4, value, vsize);
    return command(h, EFFECT_CMD_SET_PARAM, sizeof(effect_param_t) + 4 + vsize, buf);
}

static int32_t set_coefs_param(effect_handle_t h, double gain, int32_t count, const double *c)
{
    char v[12 + 40 * (MAX_SECTIONS + 1)];

    memcpy(v, &gain, 8);
    memcpy(v + 8, &count, 4);
    memcpy(v + 12, c, (size_t)count * 40);
    return set_param(h, PARAM_COEFS, v, 12 + (uint32_t)count * 40);
}

static void peak(double f, double db, double q, double fs, double *c)
{
    double a = pow(10, db / 40), w = 2 * M_PI * f / fs, alpha = sin(w) / (2 * q);
    double d0 = 1 + alpha / a;

    c[0] = (1 + alpha * a) / d0;
    c[1] = -2 * cos(w) / d0;
    c[2] = (1 - alpha * a) / d0;
    c[3] = -2 * cos(w) / d0;
    c[4] = (1 - alpha / a) / d0;
}

#define FRAMES 4800

static int32_t run(effect_handle_t h, int16_t *buf)
{
    audio_buffer_t b;

    b.frameCount = FRAMES;
    b.s16 = buf;
    return (*h)->process(h, &b, &b);
}

static long phase;

static void tone(int16_t *buf, double f)
{
    int i;

    for (i = 0; i < FRAMES; i++, phase++)
        buf[2 * i] = buf[2 * i + 1] = (int16_t)lrint(8000 * sin(2 * M_PI * f * phase / 48000.0));
}

/* Largest distance of a buffer from the sine of its own level and phase, as a part of 8000. */
static double off_sine(const int16_t *buf, double f, double amp, double ph)
{
    double worst = 0;
    int i;

    for (i = 0; i < FRAMES; i++) {
        double want = amp * sin(2 * M_PI * f * (phase - FRAMES + i) / 48000.0 + ph);

        worst = fmax(worst, fabs(buf[2 * i] - want));
    }
    return worst / 8000;
}

int main(void)
{
    static int16_t buf[FRAMES * 2];
    effect_handle_t h;
    effect_config_t cfg;
    static double c[5 * (MAX_SECTIONS + 1)];
    double sum, want;
    int i, mono;

    check("create", lib_create(&descriptor.uuid, 0, 0, &h) == 0);
    memset(&cfg, 0, sizeof(cfg));
    cfg.inputCfg.samplingRate = cfg.outputCfg.samplingRate = 48000;
    cfg.inputCfg.channels = cfg.outputCfg.channels = 3;
    cfg.inputCfg.format = cfg.outputCfg.format = AUDIO_FORMAT_PCM_16_BIT;
    check("configure", command(h, EFFECT_CMD_SET_CONFIG, sizeof(cfg), &cfg) == 0);

    check("gain alone is accepted", set_coefs_param(h, 0.5, 0, c) == 0);
    check("enable", command(h, EFFECT_CMD_ENABLE, 0, NULL) == 0);
    for (i = 0; i < FRAMES * 2; i++)
        buf[i] = 10000;
    run(h, buf);
    check("the first frame after enable is the input", abs(buf[0] - 10000) <= 2);
    for (mono = 1, i = 2; i < FRAMES * 2; i += 2)
        mono &= buf[i] <= buf[i - 2] + 2;
    check("the level falls to the set gain without a step back", mono);
    check("the last frame is at the set gain", abs(buf[FRAMES * 2 - 1] - 5000) <= 2);

    check("disable", command(h, EFFECT_CMD_DISABLE, 0, NULL) == 0);
    for (i = 0; i < FRAMES * 2; i++)
        buf[i] = 10000;
    check("the effect runs on after disable", run(h, buf) == 0);
    check("and ends at the input, unchanged", buf[FRAMES * 2 - 1] == 10000);
    check("then reports that it has stopped", run(h, buf) == -ENODATA);

    check("a larger gain is accepted", set_coefs_param(h, 4.0, 0, c) == 0);
    command(h, EFFECT_CMD_ENABLE, 0, NULL);
    for (i = 0; i < FRAMES * 2; i++)
        buf[i] = i % 2 ? -30000 : 30000;
    run(h, buf);
    check("output clamps at full scale",
          buf[FRAMES * 2 - 2] == 32767 && buf[FRAMES * 2 - 1] == -32768);

    peak(1000, 6, 1.4, 48000, c);
    check("one section is accepted", set_coefs_param(h, 1.0, 1, c) == 0);
    tone(buf, 1000);
    run(h, buf);
    tone(buf, 1000);
    run(h, buf);
    for (sum = 0, i = 0; i < FRAMES; i++)
        sum += (double)buf[2 * i] * buf[2 * i];
    want = 8000 * pow(10, 6 / 20.0) / sqrt(2);
    printf("        1 kHz level through a +6 dB peak: %.0f (want %.0f)\n", sqrt(sum / FRAMES), want);
    check("a +6 dB peak raises a tone at its centre by 6 dB", fabs(sqrt(sum / FRAMES) / want - 1) < 0.01);

    /* the same response with the sections in another order: the output must not jump */
    peak(60, 6, 2, 48000, c);
    peak(1000, -3, 1.4, 48000, c + 5);
    peak(200, 4, 4, 48000, c + 10);
    set_coefs_param(h, 0.5, 3, c);
    for (i = 0; i < 4; i++) {
        tone(buf, 60);
        run(h, buf);
    }
    {
        double re = 0, im = 0, amp, ph, before, during, after;

        for (i = 0; i < FRAMES; i++) {
            double a = 2 * M_PI * 60 * (phase - FRAMES + i) / 48000.0;

            re += buf[2 * i] * sin(a);
            im += buf[2 * i] * cos(a);
        }
        amp = 2 * hypot(re, im) / FRAMES;
        ph = atan2(im, re);
        before = off_sine(buf, 60, amp, ph);
        peak(200, 4, 4, 48000, c);
        peak(60, 6, 2, 48000, c + 5);
        peak(1000, -3, 1.4, 48000, c + 10);
        set_coefs_param(h, 0.5, 3, c);
        tone(buf, 60);
        run(h, buf);
        during = off_sine(buf, 60, amp, ph);
        tone(buf, 60);
        run(h, buf);
        after = off_sine(buf, 60, amp, ph);
        printf("        60 Hz tone, distance from its steady sine: %.4f before, %.4f during, "
               "%.4f after a reorder\n", before, during, after);
        check("reordering the sections leaves a tone within 1 % of its steady output",
              during < 0.01 && after < 0.002);
    }

    {
        uint32_t pol = 1;
        int exact = 1;

        set_coefs_param(h, 1.0, 0, c);
        check("a polarity mask is accepted", set_param(h, PARAM_POLARITY, &pol, 4) == 0);
        for (i = 0; i < 2; i++) {
            tone(buf, 1000);
            run(h, buf);
        }
        tone(buf, 1000);
        buf[14] = buf[15] = -32768;
        {
            static int16_t in[FRAMES * 2];

            memcpy(in, buf, sizeof(in));
            run(h, buf);
            for (i = 0; i < FRAMES; i++)
                exact &= buf[2 * i] == (in[2 * i] == -32768 ? 32767 : -in[2 * i]) &&
                         buf[2 * i + 1] == in[2 * i + 1];
        }
        check("polarity inverts the left channel alone, sample for sample", exact);
        command(h, EFFECT_CMD_DISABLE, 0, NULL);
        tone(buf, 1000);
        run(h, buf);
        check("and ends when the effect is disabled", run(h, buf) == -ENODATA);
        command(h, EFFECT_CMD_ENABLE, 0, NULL);
        pol = 1u << MAX_CHANNELS;
        check("a mask beyond the channels is refused", set_param(h, PARAM_POLARITY, &pol, 4) != 0);
        pol = 0;
        set_param(h, PARAM_POLARITY, &pol, 4);
    }

    c[0] = 100;
    check("a coefficient out of range is refused", set_coefs_param(h, 1.0, 1, c) != 0);
    check("too many sections are refused", set_coefs_param(h, 1.0, MAX_SECTIONS + 1, c) != 0);
    lib_release(h);
    printf("%s\n", failed ? "failed" : "all passed");
    return failed != 0;
}
