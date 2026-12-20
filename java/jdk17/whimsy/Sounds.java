package jdk17.whimsy;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.SoundPool;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;
import java.util.Random;

/**
 * Tiny synthesized UI sounds (no assets, no network): a pop for taps, a
 * chime for likes, filtered noise whoosh for swipes. Each play renders a
 * short PCM buffer and streams it on a throwaway thread; callers throttle.
 */
final class Sounds {

    private static final int RATE = 44100;

    // Synthesized buffers are rendered once and reused: re-rendering the
    // exp/sin loops on the UI thread for every tap/ding/swipe was wasteful.
    private static float[] synthPop;
    private static float[] synthDing;
    private static float[] synthWhoosh;
    private static float[] synthThunder;

    private static synchronized float[] synthSamples(int kind) {
        float[] cached = kind == 0 ? synthPop : kind == 1 ? synthDing
                : kind == 2 ? synthWhoosh : synthThunder;
        if (cached != null) return cached;
        float[] built = kind == 0 ? buildPop() : kind == 1 ? buildDing()
                : kind == 2 ? buildWhoosh() : buildThunder();
        if (kind == 0) synthPop = built;
        else if (kind == 1) synthDing = built;
        else if (kind == 2) synthWhoosh = built;
        else synthThunder = built;
        return built;
    }

    // Unity-gain PCM16 conversions, also rendered once: the float->short
    // loop used to run on the calling (UI) thread for EVERY play.
    // Volume is applied per play via AudioTrack.setVolume instead.
    private static short[] synthPcmPop;
    private static short[] synthPcmDing;
    private static short[] synthPcmWhoosh;
    private static short[] synthPcmThunder;

    private static synchronized short[] synthPcm(int kind) {
        short[] cached = kind == 0 ? synthPcmPop
                : kind == 1 ? synthPcmDing
                : kind == 2 ? synthPcmWhoosh : synthPcmThunder;
        if (cached != null) return cached;
        float[] samples = synthSamples(kind);
        short[] pcm = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            float s = samples[i] * 0.85f;
            if (s > 1f) s = 1f;
            if (s < -1f) s = -1f;
            pcm[i] = (short) (s * 32767f);
        }
        if (kind == 0) synthPcmPop = pcm;
        else if (kind == 1) synthPcmDing = pcm;
        else if (kind == 2) synthPcmWhoosh = pcm;
        else synthPcmThunder = pcm;
        return pcm;
    }

    private Sounds() {
    }

    // Runtime sounds downloaded by URL (choices after the SoundBank ones).
    private static final ArrayList<String> runtimeNames = new ArrayList<String>();
    private static final ArrayList<File> runtimeFiles = new ArrayList<File>();
    private static boolean poolDirty;

    static int runtimeCount() {
        synchronized (Sounds.class) {
            return runtimeNames.size();
        }
    }

    static List<String> runtimeNames() {
        synchronized (Sounds.class) {
            return new ArrayList<String>(runtimeNames);
        }
    }

    static void setRuntime(List<String> names, List<File> files) {
        synchronized (Sounds.class) {
            runtimeNames.clear();
            runtimeFiles.clear();
            if (names != null && files != null) {
                int n = Math.min(names.size(), files.size());
                for (int i = 0; i < n; i++) {
                    runtimeNames.add(names.get(i));
                    runtimeFiles.add(files.get(i));
                }
            }
            poolDirty = true;
        }
    }

    static void addRuntime(String name, File file) {
        synchronized (Sounds.class) {
            runtimeNames.add(name);
            runtimeFiles.add(file);
            poolDirty = true;
        }
    }

    /** Choice index: 0=Pop, 1=Ding, 2=Whoosh (synthesized), 3+ = SoundBank files, then URL sounds. */
    static void playChoice(Context ctx, int choice, float volume) {
        try {
            if (choice == 0) {
                playPop(volume);
            } else if (choice == 1) {
                playDing(volume);
            } else if (choice == 2) {
                playWhoosh(volume);
            } else {
                playCustom(ctx, choice - 3, volume);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Play a SoundBank file by name (e.g. the pet's meow), regardless of order. */
    static void playBankByName(Context ctx, String name, float volume) {
        try {
            for (int i = 0; i < SoundBank.NAMES.length; i++) {
                if (name.equals(SoundBank.NAMES[i])) {
                    playCustom(ctx, i, volume);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Pet action choice: 0 = off, else playChoice(choice - 1). */
    static void playPetChoice(Context ctx, int petChoice, float volume) {
        if (petChoice <= 0) return;
        playChoice(ctx, petChoice - 1, volume);
    }

    private static SoundPool pool;
    private static int[] soundIds;
    private static boolean[] soundReady;
    private static float[] pendingVolume;
    private static boolean[] materializing;
    private static int poolGen;

    private static void playCustom(Context ctx, int index, float volume) {
        int bank = SoundBank.NAMES.length;
        int total = bank + runtimeCount();
        if (ctx == null || index < 0 || index >= total) return;
        float v = volume < 0f ? 0f : volume > 1f ? 1f : volume;
        if (v <= 0f) return;
        synchronized (Sounds.class) {
            if (poolDirty && pool != null) {
                try {
                    pool.release();
                } catch (Throwable ignored) {
                }
                pool = null;
                soundIds = null;
                soundReady = null;
                pendingVolume = null;
                materializing = null;
                poolGen++;
            }
            poolDirty = false;
            if (pool == null) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build();
                soundIds = new int[total];
                soundReady = new boolean[total];
                pendingVolume = new float[total];
                materializing = new boolean[total];
                pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                    @Override
                    public void onLoadComplete(SoundPool p, int soundID, int status) {
                        for (int i = 0; i < soundIds.length; i++) {
                            if (soundIds[i] == soundID) {
                                soundReady[i] = status == 0;
                                float vol = pendingVolume[i];
                                pendingVolume[i] = 0f;
                                if (status == 0 && vol > 0f) {
                                    p.play(soundID, vol, vol, 1, 0, 1f);
                                }
                                break;
                            }
                        }
                    }
                });
            }
            if (soundIds[index] == 0) {
                File file;
                if (index < bank) {
                    file = bankFileIfReady(ctx, index);
                    if (file == null) {
                        // Decode+write off the calling (UI) thread; the
                        // load completes in materializeAsync below.
                        pendingVolume[index] = v;
                        materializeAsync(ctx, index);
                        return;
                    }
                } else {
                    file = runtimeFile(index - bank);
                    if (file == null) return;
                }
                pendingVolume[index] = v;
                soundIds[index] = pool.load(file.getAbsolutePath(), 1);
                if (soundIds[index] == 0) pendingVolume[index] = 0f;
            } else if (soundReady[index]) {
                pool.play(soundIds[index], v, v, 1, 0, 1f);
            } else {
                pendingVolume[index] = v;
            }
        }
    }

    private static File runtimeFile(int index) {
        synchronized (Sounds.class) {
            if (index < 0 || index >= runtimeFiles.size()) return null;
            File file = runtimeFiles.get(index);
            return file != null && file.exists() ? file : null;
        }
    }

    private static int expectedDecodedLength(String b64) {
        int pad = 0;
        for (int i = b64.length() - 1; i >= 0 && b64.charAt(i) == '='; i--) pad++;
        return b64.length() * 3 / 4 - pad;
    }

    private static File bankFile(Context ctx, int index) {
        return new File(new File(ctx.getCacheDir(), "whimsy_sounds"),
                SoundBank.NAMES[index]);
    }

    private static File bankFileIfReady(Context ctx, int index) {
        try {
            File file = bankFile(ctx, index);
            return file.exists()
                    && file.length() == expectedDecodedLength(SoundBank.B64[index])
                    ? file : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final AtomicInteger TMP_SEQ = new AtomicInteger();

    // Atomic cache write (0.8.55, borrowed from GiftBubbles' store):
    // write to a uniquely named tmp file in the SAME directory, then
    // rename over the target — a process death mid-write can never
    // leave a truncated cache file behind (bankFileIfReady would
    // then serve corrupt bytes forever). Stale tmp files from a
    // previous crash are cleaned up opportunistically here.
    static File writeAtomic(File dir, String name, byte[] data) throws IOException {
        if (!dir.exists()) dir.mkdirs();
        cleanupStaleTmp(dir);
        File tmp = new File(dir, name + ".tmp." + System.nanoTime()
                + "." + TMP_SEQ.incrementAndGet());
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            out.write(data);
        } finally {
            out.close();
        }
        File dst = new File(dir, name);
        if (!tmp.renameTo(dst)) {
            tmp.delete();
            throw new IOException("rename failed: " + name);
        }
        return dst;
    }

    private static void cleanupStaleTmp(File dir) {
        try {
            File[] fs = dir.listFiles();
            if (fs == null) return;
            for (File f : fs) {
                if (f.getName().contains(".tmp.")) f.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private static File writeBankFile(Context ctx, int index) {
        try {
            File ready = bankFileIfReady(ctx, index);
            if (ready != null) return ready;
            byte[] data = Base64.decode(SoundBank.B64[index], Base64.DEFAULT);
            File dir = new File(ctx.getCacheDir(), "whimsy_sounds");
            return writeAtomic(dir, SoundBank.NAMES[index], data);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // Caller holds the Sounds.class lock. pendingVolume[index] was set by
    // playCustom, so OnLoadComplete plays it as soon as the pool loads.
    private static void materializeAsync(final Context ctx, final int index) {
        if (materializing == null || index < 0
                || index >= materializing.length || materializing[index]) return;
        materializing[index] = true;
        final int gen = poolGen;
        final Context app;
        try {
            app = ctx.getApplicationContext();
        } catch (Throwable ignored) {
            materializing[index] = false;
            return;
        }
        try {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    File file = writeBankFile(app, index);
                    synchronized (Sounds.class) {
                        if (materializing != null && index < materializing.length) {
                            materializing[index] = false;
                        }
                        if (file != null && gen == poolGen && pool != null
                                && !poolDirty && soundIds != null
                                && index < soundIds.length && soundIds[index] == 0) {
                            int id = pool.load(file.getAbsolutePath(), 1);
                            soundIds[index] = id;
                            if (id == 0 && index < pendingVolume.length) {
                                pendingVolume[index] = 0f;
                            }
                        }
                    }
                }
            }).start();
        } catch (Throwable ignored) {
            if (materializing != null && index < materializing.length) {
                materializing[index] = false;
            }
        }
    }

    static void playPop(float volume) {
        playPcm(synthPcm(0), volume);
    }

    private static float[] buildPop() {
        int n = (int) (RATE * 0.08f);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float f = (float) (900.0 * Math.pow(300.0 / 900.0, (double) i / n));
            phase += 2 * Math.PI * f / RATE;
            float env = (1f - (float) i / n) * (1f - (float) i / n);
            out[i] = (float) Math.sin(phase) * env;
        }
        return out;
    }

    static void playDing(float volume) {
        playPcm(synthPcm(1), volume);
    }

    private static float[] buildDing() {
        int n = (int) (RATE * 0.4f);
        float[] out = new float[n];
        double f0 = 1318.5;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double env = Math.exp(-4.0 * t / 0.4);
            out[i] = (float) (env * (Math.sin(2 * Math.PI * f0 * t)
                    + 0.4 * Math.sin(2 * Math.PI * f0 * 2.76 * t)
                    + 0.15 * Math.sin(2 * Math.PI * f0 * 5.4 * t)) / 1.55);
        }
        return out;
    }

    static void playWhoosh(float volume) {
        playPcm(synthPcm(2), volume);
    }

    private static float[] buildWhoosh() {
        int n = (int) (RATE * 0.25f);
        float[] out = new float[n];
        Random rnd = new Random();
        float lp = 0f;
        for (int i = 0; i < n; i++) {
            float p = (float) i / n;
            float env = (float) Math.pow(Math.sin(Math.PI * p), 1.5);
            float a = 0.05f + 0.25f * (float) Math.sin(Math.PI * p);
            lp += a * ((rnd.nextFloat() * 2f - 1f) - lp);
            out[i] = lp * env * 2.2f;
        }
        return out;
    }

    static void playThunder(float volume) {
        playPcm(synthPcm(3), volume);
    }

    private static float[] buildThunder() {
        int n = (int) (RATE * 1.4f);
        float[] out = new float[n];
        Random rnd = new Random(12345L);
        float lp = 0f;
        float lp2 = 0f;
        for (int i = 0; i < n; i++) {
            float p = (float) i / n;
            float noise = rnd.nextFloat() * 2f - 1f;
            // Slow-varying lowpass coefficient: a deep rumble that
            // darkens as it decays, plus a short bright crack up front.
            float a = 0.10f - 0.07f * p;
            lp += a * (noise - lp);
            lp2 += 0.5f * (noise - lp2);
            float env = (float) Math.exp(-3.2 * p);
            float crack = p < 0.03f ? (1f - p / 0.03f) * lp2 * 0.7f : 0f;
            out[i] = (lp * 2.4f + crack) * env;
        }
        return out;
    }

    private static void playPcm(final short[] pcm, final float volume) {
        if (pcm == null || pcm.length == 0) return;
        final float v = volume < 0f ? 0f : volume > 1f ? 1f : volume;
        if (v <= 0f) return;
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                AudioTrack track = null;
                try {
                    track = new AudioTrack(AudioManager.STREAM_MUSIC, RATE,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            pcm.length * 2, AudioTrack.MODE_STREAM);
                    if (track.getState() != AudioTrack.STATE_INITIALIZED) return;
                    track.setVolume(v);
                    track.write(pcm, 0, pcm.length);
                    track.play();
                    try {
                        Thread.sleep(pcm.length * 1000L / RATE + 80L);
                    } catch (InterruptedException ignored) {
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (track != null) {
                        try {
                            track.stop();
                        } catch (Throwable ignored) {
                        }
                        try {
                            track.release();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        });
        thread.start();
    }
}
