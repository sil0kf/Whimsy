package jdk17.whimsy;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Matrix;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.RectF;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.PowerManager;
import android.os.Vibrator;
import android.os.SystemClock;
import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.EditText;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

/**
 * The layer itself: physics, drawing, and the taps it listens to without
 * ever taking one.
 */
final class SnowView extends View {

    private static final int MAX = 240;
    private static final int SPRITE = 64;
    private static final float SR = 27f;
    private static final int KINDS = 11;
    private static final int EMOJI_KIND = 11;
    private static final int BUBBLE_KIND = 7;
    private static final int CONFETTI_KIND = 12;
    private final int[] emojiIdx = new int[MAX];
    private final int[] bemojiIdx = new int[BURST];
    private static final int BURST = 260;

    private static Bitmap[] sprites;

    private final Config cfg;
    private final Runnable loader;
    private final WeakReference<Activity> host;
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private PorterDuffColorFilter tint;
    private int tinted = Integer.MIN_VALUE;
    private PorterDuffColorFilter burstTint;
    private int burstTinted = Integer.MIN_VALUE;

    private int[] filterKeys = new int[16];
    private PorterDuffColorFilter[] filterVals = new PorterDuffColorFilter[16];
    private int filterCount;
    private int[] rainbowCache;

    private final float[] x = new float[MAX];
    private final float[] y = new float[MAX];
    private final float[] rad = new float[MAX];
    private final float[] vy = new float[MAX];
    private final float[] amp = new float[MAX];
    private final float[] freq = new float[MAX];
    private final float[] ph = new float[MAX];
    private final float[] rot = new float[MAX];
    private final float[] vr = new float[MAX];
    private final float[] len = new float[MAX];
    private final float[] tilt = new float[MAX];
    private final float[] fade = new float[MAX];
    private final int[] kind = new int[MAX];
    private final int[] tintIdx = new int[MAX];
    private final int[] twIdx = new int[MAX];
    private final float[] twSmooth = new float[MAX];
    // Finger-push springs (touchPush): per-particle offsets from the base
    // path. The finger accelerates them away, a spring pulls them home.
    private final float[] pushOX = new float[MAX];
    private final float[] pushOY = new float[MAX];
    private final float[] pushOVX = new float[MAX];
    private final float[] pushOVY = new float[MAX];
    private float prevDragX;
    private float prevDragY;
    private boolean prevDragValid;
    private boolean avatarMarkMissLogged;
    private boolean avatarViewMissLogged;
    private boolean avatarReplacedLogged;
    private boolean avatarIconMissLogged;
    private boolean wasOwnProfile;

    private final float[] bx = new float[BURST];
    private final float[] by = new float[BURST];
    private final float[] bvx = new float[BURST];
    private final float[] bvy = new float[BURST];
    private final float[] blife = new float[BURST];
    private final float[] bfull = new float[BURST];
    private final float[] brad = new float[BURST];
    private final float[] brot = new float[BURST];
    private final float[] bvr = new float[BURST];
    private final int[] bkind = new int[BURST];
    private final boolean[] btyping = new boolean[BURST]; // spawned by Typing (0.8.52 fps split)
    private final int[] btint = new int[BURST];
    private final int[] bchoice = new int[BURST];
    private int spawnColourChoice = -1;
    private int spawnShapeChoice = -1;

    private int spawnColour() {
        return spawnColourChoice >= 0 ? spawnColourChoice : cfg.burstColour;
    }
    private int bursts;

    private static final int BOLTS = 28;
    private static final int BOLT_POINTS = 6;
    private final float[] boltOx = new float[BOLTS];
    private final float[] boltOy = new float[BOLTS];
    private final float[] boltLife = new float[BOLTS];
    private final float[] boltFull = new float[BOLTS];
    private final float[][] boltPts = new float[BOLTS][BOLT_POINTS * 2];
    private final int[] boltTint = new int[BOLTS];
    private final int[] boltChoice = new int[BOLTS];
    private int boltCursor;

    private static final int FOGS = 80;
    private final float[] fogX = new float[FOGS];
    private final float[] fogY = new float[FOGS];
    private final float[] fogR = new float[FOGS];
    private final float[] fogLife = new float[FOGS];
    private final float[] fogFull = new float[FOGS];
    private final int[] fogTint = new int[FOGS];
    private final int[] fogChoice = new int[FOGS];
    private int fogCursor;

    private int count;
    private int seenShape = -1;
    private int seenMode = -1;
    private int seenDensity = -1;
    private int seenRainShape = -1;
    private int seenMainSize = -1;
    private int seenWeatherSpeed = -1;

    private static final int STORM_BOLTS = 6;
    private static final int STORM_POINTS = 7;
    private final float[] stormOx = new float[STORM_BOLTS];
    private final float[] stormOy = new float[STORM_BOLTS];
    private final float[] stormLife = new float[STORM_BOLTS];
    private final float[] stormFull = new float[STORM_BOLTS];
    private final float[][] stormPts = new float[STORM_BOLTS][STORM_POINTS * 2];
    private final int[] stormTint = new int[STORM_BOLTS];
    private int stormCursor;
    private float stormTimer = 1.2f;
    private float flashLife;

    private final HashMap<TextView, String> renamedOriginals = new HashMap<TextView, String>();
    private final ArrayList<View> hiddenBadges = new ArrayList<View>();
    private View cachedInboxTab;
    private final ArrayList<View> hiddenTopTabs = new ArrayList<View>();
    private final ArrayList<View> hiddenFriends = new ArrayList<View>();
    private final ArrayList<View> hiddenPanelLabels = new ArrayList<View>();
    private final ArrayList<View> panelIcons = new ArrayList<View>();
    private View createBtnView;
    private boolean tweaksEverActed;
    private View searchIconView;
    private View eyeView;
    private float[] snowBoxCache;
    private long snowBoxAt;
    private long lastEyeSearchAt;
    private boolean snowFeedOk;
    private boolean snowCommentsOpen;
    private long snowPressStart;
    private boolean snowPressConsuming;
    private int snowNonFeedStreak;
    private final HashMap<View, View> profileLabelIcons = new HashMap<View, View>();
    private final ArrayList<Float> panelIconBaseY = new ArrayList<Float>();
    private final ArrayList<View> myAvatarIcons = new ArrayList<View>();
    private final ArrayList<android.graphics.drawable.Drawable> myAvatarDrawables =
            new ArrayList<android.graphics.drawable.Drawable>();
    private final ArrayList<android.widget.ImageView.ScaleType> myAvatarScales =
            new ArrayList<android.widget.ImageView.ScaleType>();

    // tab names live in L10n.TABNAMES (index 0..5, see Config.tabNames)

    private static final int SHARDS = 140;
    private final float[] shX = new float[SHARDS];
    private final float[] shY = new float[SHARDS];
    private final float[] shVX = new float[SHARDS];
    private final float[] shVY = new float[SHARDS];
    private final float[] shRot = new float[SHARDS];
    private final float[] shVR = new float[SHARDS];
    private final float[] shLife = new float[SHARDS];
    private final float[] shFull = new float[SHARDS];
    private final float[] shSize = new float[SHARDS];
    private int shardCursor;
    private static final int CRACKS = 24;
    private final float[] crX = new float[CRACKS];
    private final float[] crY = new float[CRACKS];
    private final float[] crLife = new float[CRACKS];
    private final float[] crFull = new float[CRACKS];
    private final float[][][] crRays = new float[CRACKS][][];
    private final float[][] crRayLen = new float[CRACKS][];
    private int crackCursor;
    private final Path glassPath = new Path();

    private static final int SPLASHES = 36;
    private final float[] splashX = new float[SPLASHES];
    private final float[] splashY = new float[SPLASHES];
    private final float[] splashLife = new float[SPLASHES];
    private final float[] splashFull = new float[SPLASHES];
    private int splashCursor;

    private static final int WEATHER_FOGS = 26;
    private final float[] wFogX = new float[WEATHER_FOGS];
    private final float[] wFogY = new float[WEATHER_FOGS];
    private final float[] wFogR = new float[WEATHER_FOGS];
    private final float[] wFogSpeed = new float[WEATHER_FOGS];
    private final float[] wFogOX = new float[WEATHER_FOGS];
    private final float[] wFogOY = new float[WEATHER_FOGS];
    private final float[] wFogOVX = new float[WEATHER_FOGS];
    private final float[] wFogOVY = new float[WEATHER_FOGS];
    private boolean weatherFogInit;

    private static final int DRONES = 7;
    private final float[] droneX = new float[DRONES];
    private final float[] droneY = new float[DRONES];
    private final float[] droneScale = new float[DRONES];
    private final float[] droneSpeed = new float[DRONES];
    private final float[] dronePhase = new float[DRONES];
    private final int[] droneDir = new int[DRONES];
    private final int[] droneState = new int[DRONES]; // 0 flying, 1 falling shot down, 2 waiting to respawn
    private final float[] droneFallV = new float[DRONES];
    private final float[] droneRot = new float[DRONES];
    private final float[] droneRespawnT = new float[DRONES];
    private boolean dronesInit;
    private final Paint dronePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF droneRect = new RectF();
    private final Path dronePath = new Path();
    private final Path clipHolePath = new Path();
    private final Path auroraPath = new Path();

    private static final int RINGS = 28;
    private final float[] ringX = new float[RINGS];
    private final float[] ringY = new float[RINGS];
    private final float[] ringLife = new float[RINGS];
    private final float[] ringFull = new float[RINGS];
    private final float[] ringMax = new float[RINGS];
    private final int[] ringTint = new int[RINGS];
    private final int[] ringChoice = new int[RINGS];
    private int ringCursor;

    private static final int EXPLOSIONS = 20;
    private final float[] expX = new float[EXPLOSIONS];
    private final float[] expY = new float[EXPLOSIONS];
    private final float[] expLife = new float[EXPLOSIONS];
    private final float[] expFull = new float[EXPLOSIONS];
    private final float[] expMax = new float[EXPLOSIONS];
    private final float[] expDelay = new float[EXPLOSIONS];
    private final float[] expSpeed = new float[EXPLOSIONS];
    private final int[] expEmbers = new int[EXPLOSIONS];
    private int expCursor;

    private static final int EMBERS = 180;
    private final float[] emX = new float[EMBERS];
    private final float[] emY = new float[EMBERS];
    private final float[] emVX = new float[EMBERS];
    private final float[] emVY = new float[EMBERS];
    private final float[] emLife = new float[EMBERS];
    private final float[] emFull = new float[EMBERS];
    private final float[] emSize = new float[EMBERS];
    private final int[] emShade = new int[EMBERS];
    private int emCursor;

    private long last;
    private long reread;
    private String lastLoaderError;
    private long lastLoaderErrorAt;
    private float t;
    private long lastTypeCheck;
    private View lastTypeView;
    private int lastTypeLen;
    private int frameNo;
    // Burst/typing own frame cadence (0.8.52): separate counters
    // and last-step stamps so Tap particles and Typing particles
    // (same pool, flagged by btyping) can run at their own FPS.
    private int burstFrameNo;
    private int typingFrameNo;
    private long burstLast;
    private long typingLast;

    // Tweaks run from OnPreDraw (before the frame is drawn, so renamed tabs and
    // hidden buttons never flash for one frame), driven by a dirty flag from
    // OnGlobalLayout: passes run only after a layout change (tab switches,
    // panel opens), never on a timer. Error budget: after 8 failed passes in
    // a row the passes mute themselves until the next refresh.
    private boolean tweaksDirty = true;
    private int tweaksErrors;
    private boolean tweaksMuted;
    private ViewTreeObserver.OnPreDrawListener preDrawListener;
    private ViewTreeObserver.OnGlobalLayoutListener layoutListener;
    private View preDrawDecor;

    // Battery saver freeze: while the saver is on, the last drawn frame stays.
    private long saverCheckedAt;
    private boolean saverOn;
    private final long[] frameStamps = new long[120];
    private long frameCount;

    private boolean idleWakePosted;
    private final Runnable idleWake = new Runnable() {
        @Override
        public void run() {
            idleWakePosted = false;
            try {
                invalidate();
            } catch (Throwable ignored) {
            }
        }
    };

    private boolean thunderPending;
    private final Runnable thunderRun = new Runnable() {
        @Override
        public void run() {
            thunderPending = false;
            try {
                Sounds.playThunder(cfg.thunderVolume / 100f);
            } catch (Throwable ignored) {
            }
        }
    };

    private void scheduleThunder() {
        if (!cfg.thunderSound || thunderPending) return;
        thunderPending = true;
        try {
            postDelayed(thunderRun, 250L + rnd.nextInt(650));
        } catch (Throwable ignored) {
            thunderPending = false;
        }
    }

    private boolean saverWakePosted;
    private final Runnable saverWake = new Runnable() {
        @Override
        public void run() {
            saverWakePosted = false;
            try {
                invalidate();
            } catch (Throwable ignored) {
            }
        }
    };

    private boolean hasPicture;
    private boolean pictureClamped;
    private long pictureGoodAt;
    private final float[] picture = new float[4];
    private float[] lastPlayerBox;
    private float dbgRelaxedAlpha = -1f; // alpha of last relaxed-tier player (0.8.34 diag)
    private long dbgMaxPicGap; // max zone age (ms) seen at draw time (0.8.35 diag)
    // Draw-path counters + ring of last drawn weather particles
    // (0.8.36 diag): how many the loop actually draws per frame,
    // and which indices (the stars dump reports over=0 for the
    // rest, so a mismatch localises a suppression bypass).
    private int dbgDrawsFrame;
    private int dbgDrawsMax;
    private int dbgClampFrames; // frames drawn while clamped (0.8.37 diag)
    // Per-edge envelope timestamps (0.8.38): each zone edge keeps
    // its most extreme recent value for 2.5 s before relaxing to
    // the current box, so a detection gap can no longer swap in a
    // mid-animation shifted rect and uncover an edge strip.
    private final long[] picEnvAt = new long[4];
    private final long[] pbEnvAt = new long[4];
    private long pbGoodAt; // last player-box detection (0.8.51)
    private long frameNowMs; // per-frame clock cache for overPicture (0.8.51)
    private boolean zoneLookDone; // first look() attempt happened
    private int dbgUnionResets; // unionPictureRect fresh-replace count
    private int dbgFrames;
    private final int[] dbgDrawnIdx = new int[16];
    private int dbgDrawnPos;
    private float dbgTrailX = -1f, dbgTrailY = -1f; // last trail spawn coords (0.8.49 diag)
    private float[] lastAdaptedBox;
    private long lastAdaptedAt; // lastAdaptedBox freshness (0.8.42)
    private long lookedAt;

    /** Per-pointer touch state (multi-touch bursts/trails): each
     *  finger has its own down/drag/trail/dot-line state, so trails
     *  never teleport between fingers when one lifts. */
    private static final class Pt {
        float downX, downY, dragX, dragY, trailX, trailY, boomLastX, boomLastY;
        boolean hasTrail, dragPending, boomHas, swipeSnd;
    }

    private final java.util.LinkedHashMap<Integer, Pt> pointers =
            new java.util.LinkedHashMap<Integer, Pt>();

    private boolean pointerDown;
    private boolean dragPending;
    private float downX;
    private float downY;
    private long lastDownAt;
    private float lastDownX;
    private float lastDownY;
    private boolean swipeSoundPlayed;
    private long lastTapSoundAt;
    private long lastLikeSoundAt;
    private float dragX;
    private float dragY;
    private float trailX;
    private float trailY;
    private boolean hasTrail;

    private Window.Callback windowCallback;
    private Window.Callback windowOriginal;

    private SensorManager sensorManager;
    private Sensor gyroSensor;
    private boolean gyroListening;
    private boolean hasGyro;
    private float gyroFallX;
    private float gyroFallY = 1f;
    private float rawGx;
    private float rawGy;

    private final SensorEventListener gyroListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            float ax = event.values[0];
            float ay = event.values[1];
            rawGx += 0.18f * (ax - rawGx);
            rawGy += 0.18f * (ay - rawGy);
            float fx;
            float fy;
            int rotation = Surface.ROTATION_0;
            try {
                Activity a = host.get();
                if (a != null) {
                    rotation = a.getWindowManager().getDefaultDisplay().getRotation();
                }
            } catch (Throwable ignored) {
            }
            if (rotation == Surface.ROTATION_90) {
                fx = rawGy;
                fy = rawGx;
            } else if (rotation == Surface.ROTATION_180) {
                fx = rawGx;
                fy = -rawGy;
            } else if (rotation == Surface.ROTATION_270) {
                fx = -rawGy;
                fy = -rawGx;
            } else {
                fx = -rawGx;
                fy = rawGy;
            }
            float magnitude = (float) Math.sqrt(fx * fx + fy * fy);
            if (magnitude > 1.0f) {
                gyroFallX = fx / magnitude;
                gyroFallY = fy / magnitude;
                hasGyro = true;
            } else {
                hasGyro = false;
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    // Shake-to-shatter: a deliberate shake (two accel spikes within 1.2 s)
    // toggles MargyT's own Rubble ("shatter the interface") via reflection.
    private Sensor shakeSensor;
    private boolean shakeListening;
    private long shakeFirstAt;
    private long lastShakeSpikeAt;
    private long lastRubbleToggleAt;

    private final SensorEventListener shakeListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            try {
                float x = event.values[0];
                float y = event.values[1];
                float z = event.values[2];
                float g = (float) Math.sqrt(x * x + y * y + z * z);
                if (g < cfg.shakeForce * 0.0981f) return;
                long now = SystemClock.uptimeMillis();
                if (now - lastShakeSpikeAt < 150) return;
                lastShakeSpikeAt = now;
                if (shakeFirstAt != 0 && now - shakeFirstAt < 1200) {
                    shakeFirstAt = 0;
                    if (now - lastRubbleToggleAt > 2000) {
                        lastRubbleToggleAt = now;
                        toggleRubble();
                    }
                } else {
                    shakeFirstAt = now;
                }
            } catch (Throwable ignored) {
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    private void ensureShake(boolean want) {
        try {
            if (want && !shakeListening) {
                if (sensorManager == null) {
                    sensorManager = (SensorManager) getContext()
                            .getSystemService(Context.SENSOR_SERVICE);
                }
                if (sensorManager != null && shakeSensor == null) {
                    shakeSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                }
                if (sensorManager != null && shakeSensor != null
                        && sensorManager.registerListener(
                                shakeListener, shakeSensor, SensorManager.SENSOR_DELAY_GAME)) {
                    shakeListening = true;
                }
            } else if (!want && shakeListening) {
                if (sensorManager != null) sensorManager.unregisterListener(shakeListener);
                shakeListening = false;
            }
        } catch (Throwable ignored) {
        }
    }

    /** Toggle the host's Rubble by reflection (same process, package-private API). */
    boolean toggleRubble() {
        try {
            Activity a = host.get();
            if (a == null || a.isFinishing()) return false;
            if (a.getClass().getName().startsWith("cat.narezany.margyt.")) return false;
            Class<?> rubble = Class.forName("cat.narezany.margyt.Rubble");
            java.lang.reflect.Method on = rubble.getDeclaredMethod("on");
            on.setAccessible(true);
            boolean isOn = Boolean.TRUE.equals(on.invoke(null));
            if (isOn) {
                java.lang.reflect.Method stop = rubble.getDeclaredMethod("stop");
                stop.setAccessible(true);
                stop.invoke(null);
            } else {
                java.lang.reflect.Field armed = rubble.getDeclaredField("armed");
                armed.setAccessible(true);
                armed.setBoolean(null, true);
                java.lang.reflect.Method resumed =
                        rubble.getDeclaredMethod("resumed", Activity.class);
                resumed.setAccessible(true);
                resumed.invoke(null, a);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    SnowView(Activity activity, Config config, Runnable loader) {
        super(activity);
        cfg = config;
        this.loader = loader;
        host = new WeakReference<Activity>(activity);
        setClickable(false);
        setFocusable(false);
        setWillNotDraw(false);
    }

    // mainSize is baked into rad/len at spawn; without this the live
    // particles keep their old size until they respawn (snow takes
    // tens of seconds to cycle), so the size slider felt broken.
    // Star modes lock Particle size, Density is adjustable
    // (owner requests over time): Star rain (mode 10) size was
    // fixed at 120 in 0.8.31, unlocked in 0.8.43, and fixed at
    // 240 in 0.8.44; Rainbow stars (mode 9) fixed at 86 in
    // 0.8.32, unlocked in 0.8.43, fixed at 100 in 0.8.44.
    // Density was locked at 150 (hidden) in 0.8.31-0.8.43 and
    // unlocked again in 0.8.44. Stored slider values are left
    // untouched; only the effective values used here override.
    private int effectiveMainSize() {
        if (cfg.activeMode == 10) return 240;
        if (cfg.activeMode == 9) return 100;
        return cfg.mainSize;
    }

    private int effectiveDensity() {
        return cfg.density;
    }

    private void rescaleForMainSize() {
        if (seenMainSize <= 0) {
            seenMainSize = effectiveMainSize();
            return;
        }
        int eff = effectiveMainSize();
        if (eff == seenMainSize) return;
        float r = (float) eff / (float) seenMainSize;
        for (int i = 0; i < count; i++) {
            rad[i] *= r;
            len[i] *= r;
        }
        seenMainSize = eff;
    }

    // Same live-rescale trick for fall speed (vy baked at spawn).
    private void rescaleForWeatherSpeed() {
        if (seenWeatherSpeed <= 0) {
            seenWeatherSpeed = cfg.weatherSpeed;
            return;
        }
        if (cfg.weatherSpeed == seenWeatherSpeed) return;
        float r = (float) cfg.weatherSpeed / (float) seenWeatherSpeed;
        for (int i = 0; i < count; i++) {
            vy[i] *= r;
        }
        seenWeatherSpeed = cfg.weatherSpeed;
    }

    void refresh() {
        tweaksErrors = 0;
        tweaksMuted = false;
        tweaksDirty = true;
        if (cfg.shape != seenShape || cfg.activeMode != seenMode
                || effectiveDensity() != seenDensity
                || cfg.rainShape != seenRainShape) {
            reset();
        } else {
            rescaleForMainSize();
            rescaleForWeatherSpeed();
        }
        invalidate();
    }

    private void reset() {
        int w = getWidth();
        int h = getHeight();
        int want = wantedCount();
        count = w > 0 && h > 0 ? want : 0;
        for (int i = 0; i < count; i++) {
            spawn(i, w, h, true);
            kind[i] = kindForShape();
            emojiIdx[i] = rnd.nextInt(emojiParts().length);
        }
        seenShape = cfg.shape;
        seenMode = cfg.activeMode;
        seenDensity = effectiveDensity();
        seenRainShape = cfg.rainShape;
        seenMainSize = effectiveMainSize();
        seenWeatherSpeed = cfg.weatherSpeed;
        last = 0;
        postInvalidateOnAnimation();
    }

    private int kindForShape() {
        return kindForShape(cfg.shape);
    }

    private int kindForShape(int shape) {
        if (shape == 12) return EMOJI_KIND;
        if (shape == 5) return rnd.nextInt(KINDS);
        if (shape > 5) {
            int k = shape - 1;
            return k < KINDS ? k : rnd.nextInt(KINDS);
        }
        return shape < KINDS ? shape : rnd.nextInt(KINDS);
    }

    private int assignTint(int choice) {
        if (choice == 6) return rnd.nextInt(6);
        if (choice == 7) return rnd.nextInt(12);
        if (choice == 8) return rnd.nextInt(6);
        return 0;
    }

    private int tintColour(int choice, int index) {
        if (choice == 7) return rainbow(index);
        if (choice == 8) return cfg.accentVariant(index);
        return cfg.paletteValue(index);
    }

    /** Tumble through the keyframe angles 0/90/180/270 with smoothstep easing per segment. */
    private static float keyframeAngle(float deg) {
        float a = deg % 360f;
        if (a < 0f) a += 360f;
        float seg = a / 90f;
        int i = (int) seg;
        float fr = seg - i;
        float e = fr * fr * (3f - 2f * fr);
        return i * 90f + e * 90f;
    }

    private int rainbow(int index) {
        if (rainbowCache == null) {
            rainbowCache = new int[12];
            for (int i = 0; i < 12; i++) {
                rainbowCache[i] = Color.HSVToColor(new float[]{i * 30f, 0.65f, 1f});
            }
        }
        return rainbowCache[index];
    }

    private final float[] hsvScratch = new float[]{0f, 0.45f, 1f};

    // Continuous pastel hue (degrees): stars change colour smoothly
    // with screen height instead of stepping between discrete bands.
    private int pastelHue(float hueDeg) {
        float h = hueDeg % 360f;
        if (h < 0f) h += 360f;
        hsvScratch[0] = h;
        return Color.HSVToColor(255, hsvScratch);
    }

    private final float[] neonScratch = new float[]{0f, 0.92f, 1f};

    // Saturated neon hue (degrees) for Star rain: the reference
    // effect cycles every star through the rainbow (~300deg/s).
    // Callers quantize the hue so the filter cache stays bounded.
    private int neonHue(float hueDeg) {
        float h = hueDeg % 360f;
        if (h < 0f) h += 360f;
        neonScratch[0] = h;
        return Color.HSVToColor(255, neonScratch);
    }

    // Particle count for the current mode: Star rain's reference
    // is denser than the density slider maximum, so it gets 1.6x
    // the slider count (capped at MAX); other modes use it as-is.
    private int wantedCount() {
        int base = effectiveDensity();
        if (cfg.activeMode == 10) base = base * 16 / 10;
        return Math.max(5, Math.min(MAX, base));
    }

    private PorterDuffColorFilter filterFor(int colour) {
        for (int i = 0; i < filterCount; i++) {
            if (filterKeys[i] == colour) return filterVals[i];
        }
        PorterDuffColorFilter filter = new PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN);
        if (filterCount == filterKeys.length) {
            int[] biggerKeys = new int[filterKeys.length * 2];
            PorterDuffColorFilter[] biggerVals = new PorterDuffColorFilter[filterVals.length * 2];
            System.arraycopy(filterKeys, 0, biggerKeys, 0, filterCount);
            System.arraycopy(filterVals, 0, biggerVals, 0, filterCount);
            filterKeys = biggerKeys;
            filterVals = biggerVals;
        }
        filterKeys[filterCount] = colour;
        filterVals[filterCount] = filter;
        filterCount++;
        return filter;
    }

    private static int blendColour(int a, int b, float f) {
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >>> 16) & 0xFF;
        int bg = (b >>> 8) & 0xFF;
        int bb = b & 0xFF;
        int alpha = (int) (aa + (ba - aa) * f + 0.5f);
        int red = (int) (ar + (br - ar) * f + 0.5f);
        int green = (int) (ag + (bg - ag) * f + 0.5f);
        int blue = (int) (ab + (bb - ab) * f + 0.5f);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    // Place a respawning particle at the edge its fall direction comes
    // from (rainDir: 0 down, 1 up, 2 right, 3 left, 4 down-right, 5 down-left).
    private void placeAtFallEdge(int i, int w, int h) {
        switch (cfg.rainDir) {
            case 1:
                x[i] = rnd.nextFloat() * w;
                y[i] = h + rnd.nextFloat() * h * 0.2f + 40f;
                break;
            case 2:
                x[i] = -rnd.nextFloat() * w * 0.2f - 40f;
                y[i] = rnd.nextFloat() * h;
                break;
            case 3:
                x[i] = w + rnd.nextFloat() * w * 0.2f + 40f;
                y[i] = rnd.nextFloat() * h;
                break;
            case 4:
                if (rnd.nextFloat() < 0.5f) {
                    x[i] = rnd.nextFloat() * w;
                    y[i] = -rnd.nextFloat() * h * 0.2f - 40f;
                } else {
                    x[i] = -rnd.nextFloat() * w * 0.2f - 40f;
                    y[i] = rnd.nextFloat() * h;
                }
                break;
            case 5:
                if (rnd.nextFloat() < 0.5f) {
                    x[i] = rnd.nextFloat() * w;
                    y[i] = -rnd.nextFloat() * h * 0.2f - 40f;
                } else {
                    x[i] = w + rnd.nextFloat() * w * 0.2f + 40f;
                    y[i] = rnd.nextFloat() * h;
                }
                break;
            default:
                break;
        }
    }

    private void spawn(int i, int w, int h, boolean anywhere) {
        float d = density();
        pushOX[i] = 0f;
        pushOY[i] = 0f;
        pushOVX[i] = 0f;
        pushOVY[i] = 0f;
        x[i] = rnd.nextFloat() * w;
        y[i] = anywhere ? rnd.nextFloat() * h : -rnd.nextFloat() * h * 0.2f - 40f;
        ph[i] = rnd.nextFloat() * 6.2831853f;
        rot[i] = rnd.nextFloat() * 360f;
        tintIdx[i] = assignTint(cfg.colour);
        twIdx[i] = assignTint(cfg.twinkleColour);
        twSmooth[i] = 0.5f + 0.5f * (float) Math.sin(t * 1.1f + ph[i] * 5f);

        if ((cfg.activeMode == 1 || cfg.activeMode == 2)) {
            if (!anywhere) placeAtFallEdge(i, w, h);
            rad[i] = d * (0.7f + rnd.nextFloat() * 0.9f) * (cfg.mainSize / 100f);
            vy[i] = d * (620f + rnd.nextFloat() * 900f) * (0.9f + rnd.nextFloat() * 0.2f)
                    * (cfg.weatherSpeed / 100f);
            len[i] = vy[i] * (0.028f + rnd.nextFloat() * 0.016f) * (cfg.mainSize / 100f);
            if (cfg.rainShape == 1) len[i] = rad[i] * 2f; // drops are circles, not streaks
            else if (cfg.rainShape >= 2) len[i] = rad[i] * 4f; // stretched sprites
            tilt[i] = 0.05f + rnd.nextFloat() * 0.12f;
            amp[i] = 0f;
            freq[i] = 0f;
            vr[i] = cfg.rainShape >= 2 ? (rnd.nextFloat() - 0.5f) * 240f : 0f;
            fade[i] = 0.55f + rnd.nextFloat() * 0.45f;
        } else {
            if (cfg.activeMode == 8) {
                // Fireflies: wander is computed in the draw loop; vy unused.
                rad[i] = d * (1.1f + rnd.nextFloat() * 1.7f) * (cfg.mainSize / 100f);
                vy[i] = 0f;
                amp[i] = d * (18f + rnd.nextFloat() * 42f);
                freq[i] = 0.25f + rnd.nextFloat() * 0.55f;
                vr[i] = 0f;
                fade[i] = 0.55f + rnd.nextFloat() * 0.45f;
            } else if (cfg.activeMode == 10) {
                // Star rain (reference video 2, measured frame-to-frame
                // 2026-12-15): dense neon outlined stars, sizes skewed
                // small (median ~3.5% of screen width, largest ~9%).
                // Fall speed since 0.8.29 is a random 13-22% of screen
                // height/s for EVERY star, independent of its size:
                // the Size slider is purely visual (bigger glyphs must
                // not fall faster — that read as dolly/depth zoom).
                // Hue cycles +300deg/s per star and brightness pulses
                // ~2-3x (see draw); vertical only.
                float size = 2.0f + (float) Math.pow(rnd.nextFloat(), 2.6f) * 8.0f;
                // Fixed size 120 in Star rain (0.8.31): the Particle
                // size row is hidden in this mode, and changing the
                // stored slider (preset/dev) must not resize stars.
                rad[i] = d * size * (effectiveMainSize() / 100f);
                vy[i] = h > 0
                        ? h * (0.13f + rnd.nextFloat() * 0.09f)
                                * (cfg.weatherSpeed / 100f)
                        : d * (95f + rnd.nextFloat() * 70f)
                                * (cfg.weatherSpeed / 100f);
                // No sway at all (since 0.8.25): amp/freq stay zero so
                // no code path can drift a star sideways like snow.
                // Rotation locked upright since 0.8.27: random static
                // orientations read as tumbling on device.
                amp[i] = 0f;
                freq[i] = 0f;
                vr[i] = 0f;
                rot[i] = 0f;
                fade[i] = 0.75f + rnd.nextFloat() * 0.25f;
                tintIdx[i] = rnd.nextInt(12);
            } else if (cfg.activeMode == 9) {
                // Rainbow stars (reference video 1, measured
                // frame-to-frame 2026-12-15): sparse FILLED pastel
                // stars (diameter ~6% of screen width) all falling
                // at the SAME speed regardless of size — ~79% of
                // screen height per second — colour shifting with
                // height (see draw). Vertical only (video dx ~ 0).
                float size = 5.0f + (float) Math.pow(rnd.nextFloat(), 1.3f) * 6.0f;
                // Effective size (locked 100 for mode 9 since
                // 0.8.44): this branch read cfg.mainSize directly
                // until 0.8.46 — the snow slider resized Rainbow
                // stars (owner report: huge after mainsize=400).
                rad[i] = d * size * (effectiveMainSize() / 100f);
                if (h > 0) {
                    vy[i] = h * 0.79f * (0.95f + rnd.nextFloat() * 0.1f)
                            * (cfg.weatherSpeed / 100f);
                } else {
                    // Dead fallback (spawn always has a laid-out height);
                    // kept size-independent like the main formula.
                    vy[i] = d * (650f + rnd.nextFloat() * 80f)
                            * (cfg.weatherSpeed / 100f);
                }
                // No sway at all (since 0.8.25): see Star rain above.
                amp[i] = 0f;
                freq[i] = 0f;
                vr[i] = 0f;
                rot[i] = 0f;
                fade[i] = 0.85f + rnd.nextFloat() * 0.15f;
                tintIdx[i] = rnd.nextInt(12);
            } else if (cfg.activeMode == 7) {
                // Leaves: slow flutter fall with a fast tumble.
                // Speed independent of size since 0.8.29 (see Star rain).
                float size = 2.5f + rnd.nextFloat() * 4.5f;
                rad[i] = d * size * (cfg.mainSize / 100f);
                vy[i] = d * (16f + rnd.nextFloat() * 14f)
                        * (cfg.weatherSpeed / 100f);
                amp[i] = d * (14f + rnd.nextFloat() * 30f);
                freq[i] = 0.25f + rnd.nextFloat() * 0.5f;
                vr[i] = (rnd.nextFloat() - 0.5f) * 220f;
                fade[i] = 0.75f + rnd.nextFloat() * 0.25f;
            } else {
                // Snow: fall speed is an independent random draw since
                // 0.8.29 — it must NOT grow with the particle's size
                // (Size is purely visual; speed-by-size read as the
                // whole field dollies toward/away from the viewer).
                // Bigger range since 0.8.42 (owner: flakes read
                // tiny even at max size): median ~4.7dp, max 12dp
                // at size 100 (was median ~3.0, max 8.0).
                float size = 2.5f + (float) Math.pow(rnd.nextFloat(), 2.1) * 9.5f;
                rad[i] = d * size * (cfg.mainSize / 100f);
                // 0.8.1 physics restored in 0.8.45 (owner: snow in
                // 0.8.1 was prettier): fall speed GROWS with the
                // flake's own size — small flakes drift slowly,
                // big flakes fall fast (depth). The 0.8.29
                // decoupling was for the Size SLIDER dolly feel;
                // per-particle coupling is the 0.8.1 look.
                vy[i] = d * (9f + size * 4.2f) * (0.85f + rnd.nextFloat() * 0.3f)
                        * (cfg.weatherSpeed / 100f);
                amp[i] = d * (2f + rnd.nextFloat() * 17f);
                freq[i] = 0.10f + rnd.nextFloat() * 0.45f;
                vr[i] = (rnd.nextFloat() - 0.5f) * 34f;
                fade[i] = 0.70f + rnd.nextFloat() * 0.30f;
            }
            len[i] = 0f;
            tilt[i] = 0f;
            // Snow respawns at the top edge only (checked in
            // spawn(): y above screen when !anywhere) — the fall
            // direction setting no longer applies to snow (0.8.42).
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        touchOffValid = false;
        reset();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        touchOffValid = false;
        Plugin.track(this);
        installWindowWatch();
        attachPreDraw();
        last = 0;
        lookedAt = 0;
        if (count == 0) reset();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        ensureGyro(false);
        ensureShake(false);
        removeWindowWatch();
        for (OverlayFx fx : overlays) {
            try {
                fx.view.getOverlay().remove(fx.ring);
            } catch (Throwable ignored) {
            }
        }
        overlays.clear();
        restoreCommentsPanel();
        restoreVideoBaseline();
        detachPreDraw();
        removeCallbacks(saverWake);
        saverWakePosted = false;
        removeCallbacks(idleWake);
        idleWakePosted = false;
        removeCallbacks(thunderRun);
        thunderPending = false;
        Plugin.untrack(this);
        super.onDetachedFromWindow();
    }

    private void attachPreDraw() {
        if (preDrawListener != null) return;
        try {
            Activity a = host.get();
            if (a == null || a.isFinishing()) return;
            View decor = a.getWindow().getDecorView();
            ViewTreeObserver observer = decor.getViewTreeObserver();
            if (observer == null || !observer.isAlive()) return;
            preDrawListener = new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    try {
                        if (cfg.keepVideoFull) tickKeepVideoPin(preDrawDecor);
                    } catch (Throwable ignored) {
                    }
                    runTweaks();
                    return true;
                }
            };
            layoutListener = new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    tweaksDirty = true;
                }
            };
            preDrawDecor = decor;
            observer.addOnPreDrawListener(preDrawListener);
            observer.addOnGlobalLayoutListener(layoutListener);
            tweaksDirty = true;
        } catch (Throwable ignored) {
            preDrawListener = null;
            layoutListener = null;
            preDrawDecor = null;
        }
    }

    private void detachPreDraw() {
        if (preDrawListener == null && layoutListener == null) return;
        try {
            if (preDrawDecor != null) {
                ViewTreeObserver observer = preDrawDecor.getViewTreeObserver();
                if (observer != null && observer.isAlive()) {
                    if (preDrawListener != null) {
                        observer.removeOnPreDrawListener(preDrawListener);
                    }
                    if (layoutListener != null) {
                        observer.removeOnGlobalLayoutListener(layoutListener);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        preDrawListener = null;
        layoutListener = null;
        preDrawDecor = null;
    }

    private static final String[] PASS_NAMES = {"tweaks", "topTabs", "friends",
            "rename", "avatar", "searchPlus", "snowflake", "panelLabels",
            "badge", "comments"};
    static final int[] passFails = new int[10];
    static String lastPassError = "";

    private void runTweaks() {
        if (tweaksMuted || !tweaksDirty) return;
        tweaksDirty = false;
        Activity a = host.get();
        if (a == null || a.isFinishing()) return;
        View root;
        try {
            root = a.getWindow().getDecorView();
        } catch (Throwable ignored) {
            return;
        }
        float h = getHeight();
        try {
            applyTweaks(root, h);
        } catch (Throwable ignored) {
            tweaksFailed(0, ignored);
            return;
        }
        try {
            applyTopTabsPass(root);
        } catch (Throwable ignored) {
            tweaksFailed(1, ignored);
            return;
        }
        try {
            applyFriendsPass(root);
        } catch (Throwable ignored) {
            tweaksFailed(2, ignored);
            return;
        }
        try {
            applyRenamePass(root);
        } catch (Throwable ignored) {
            tweaksFailed(3, ignored);
            return;
        }
        try {
            applyMyAvatarPass(root);
        } catch (Throwable ignored) {
            tweaksFailed(4, ignored);
            return;
        }
        try {
            applySearchPlusPass(root);
        } catch (Throwable ignored) {
            tweaksFailed(5, ignored);
            return;
        }
        try {
            applySnowflakePass(root);
        } catch (Throwable ignored) {
            tweaksFailed(6, ignored);
            return;
        }
        try {
            applyPanelLabelsPass(root);
        } catch (Throwable ignored) {
            tweaksFailed(7, ignored);
            return;
        }
        try {
            applyBadgePass(root);
        } catch (Throwable ignored) {
            tweaksFailed(8, ignored);
            return;
        }
        try {
            applyCommentsPass(root);
        } catch (Throwable ignored) {
            tweaksFailed(9, ignored);
            return;
        }
        tweaksErrors = 0;
    }

    private void tweaksFailed(int pass, Throwable t) {
        try {
            if (pass >= 0 && pass < passFails.length) passFails[pass]++;
            lastPassError = (pass >= 0 && pass < PASS_NAMES.length
                    ? PASS_NAMES[pass] : "?") + ": " + t;
        } catch (Throwable ignored) {
        }
        if (++tweaksErrors >= 8 && !tweaksMuted) {
            tweaksMuted = true;
            Plugin.screenLog(Plugin.SCREENLOG_WARN,
                    "твики отключены: 8 неудачных проходов подряд");
        }
    }

    private boolean powerSaverOn(long now) {
        if (now - saverCheckedAt < 2000) return saverOn;
        saverCheckedAt = now;
        try {
            PowerManager pm = (PowerManager) getContext()
                    .getSystemService(Context.POWER_SERVICE);
            saverOn = pm != null && pm.isPowerSaveMode();
        } catch (Throwable ignored) {
            saverOn = false;
        }
        return saverOn;
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            last = 0;
            postInvalidateOnAnimation();
        }
    }

    /** Taps are watched here and never taken: always false, the app gets them all. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        trackFromEvent(event, false);
        return false;
    }

    // Screen-coords -> view-coords offset (0.8.49): touchOffX/Y
    // now hold THIS VIEW'S screen location, and window-path
    // coords are derived from MotionEvent raw (screen) coords:
    // local = raw - viewLoc. The previous decor-relative delta
    // (viewLoc - decorLoc, subtracted from window coords) was
    // still wrong on the owner's device after 0.8.48 (trail
    // particles in the top-left corner) — decor location is
    // evidently not the window-coords origin there (dialog/
    // panel windows, insets). Raw coords need no decor at all.
    // Computed fresh on every event (uncached since 0.8.48: a
    // cached sample during a startup animation poisoned drags).
    private void touchOffset() {
        touchOffX = 0f;
        touchOffY = 0f;
        try {
            getLocationOnScreen(trackViewLoc);
            touchOffX = trackViewLoc[0];
            touchOffY = trackViewLoc[1];
            if (touchOffX < -500f || touchOffX > 3000f
                    || touchOffY < -500f || touchOffY > 3000f) {
                touchOffX = 0f;
                touchOffY = 0f;
            }
        } catch (Throwable ignored) {
        }
    }

    private void trackFromEvent(MotionEvent event, boolean windowCoords) {
        try {
            int action = event.getActionMasked();
            float offX = 0f;
            float offY = 0f;
            if (windowCoords) {
                touchOffset();
                offX = touchOffX;
                offY = touchOffY;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    int id = event.getPointerId(i);
                    Pt pt = pointers.get(id);
                    if (pt == null) continue;
                    // Window path: raw (screen) coords minus view
                    // screen location; dispatch path: already local.
                    float x = windowCoords ? event.getRawX(i) - offX : event.getX(i);
                    float y = windowCoords ? event.getRawY(i) - offY : event.getY(i);
                    pt.dragX = x;
                    pt.dragY = y;
                    pt.dragPending = true;
                    playSwipeSound(x, y, pt);
                }
                syncLeadPointer();
                return;
            }
            int index = 0;
            if ((action == MotionEvent.ACTION_POINTER_DOWN
                    || action == MotionEvent.ACTION_POINTER_UP)
                    && event.getActionIndex() < event.getPointerCount()) {
                index = event.getActionIndex();
            }
            int id = event.getPointerId(index);
            // Burst-on-DOWN spawns only from the dispatch path
            // (windowCoords=false, exact local coords): the window
            // path runs first with offset coords and used to spawn
            // a second burst at wrong coords (top-left corner).
            trackTouch(action,
                    (windowCoords ? event.getRawX(index) : event.getX(index)) - offX,
                    (windowCoords ? event.getRawY(index) : event.getY(index)) - offY,
                    id, !windowCoords);
        } catch (Throwable ignored) {
        }
    }

    private void trackTouch(int action, float x, float y, int pointerId,
                            boolean spawnBurst) {
        if (action == MotionEvent.ACTION_DOWN
                || action == MotionEvent.ACTION_POINTER_DOWN) {
            Pt pt = new Pt();
            pt.downX = x;
            pt.downY = y;
            pt.dragX = x;
            pt.dragY = y;
            pt.trailX = x;
            pt.trailY = y;
            pt.hasTrail = true;
            pointers.put(pointerId, pt);
            lookedAt = 0;
            tweaksDirty = true;
            long pinNow = SystemClock.uptimeMillis();
            float pinD = density();
            boolean pinDouble = cfg.pinDraw && lastDownAt != 0
                    && pinNow - lastDownAt >= 60 && pinNow - lastDownAt <= 320
                    && Math.abs(x - lastDownX) < 40f * pinD
                    && Math.abs(y - lastDownY) < 40f * pinD;
            playTapSounds(x, y);
            try {
                if (spawnBurst && cfg.burst && cfg.burstTap) {
                    Activity a = host.get();
                    if (a != null && (cfg.burstAnywhere
                            || clickableAt(a.getWindow().getDecorView(),
                                    x, y))) {
                        burst(x, y);
                    }
                }
            } catch (Throwable ignored) {
            }
            if (pinDouble) {
                pinSegs.clear();
                pinDots.clear();
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_UP) {
            // Close the dot-line stroke at the release point: without
            // this final segment+dot the pinned chain ends one trail
            // step short of where the finger lifted and the pieces
            // visibly separate when the solid strip disappears.
            Pt pt = pointers.get(pointerId);
            if (pt != null && cfg.burstEffect == 5 && pt.boomHas) {
                float dx = x - pt.boomLastX;
                float dy = y - pt.boomLastY;
                if (dx * dx + dy * dy > 1f) {
                    boomSegs.add(new float[]{pt.boomLastX, pt.boomLastY, x, y, t});
                    if (boomSegs.size() > 220) boomSegs.remove(0);
                    if (cfg.pinDraw) {
                        pinSegs.add(new float[]{pt.boomLastX, pt.boomLastY, x, y});
                        if (pinSegs.size() > 600) pinSegs.remove(0);
                    }
                }
                if (cfg.pinDraw) {
                    pinDots.add(new float[]{x, y});
                    if (pinDots.size() > 200) pinDots.remove(0);
                }
                pt.boomLastX = x;
                pt.boomLastY = y;
            }
            pointers.remove(pointerId);
            if (action == MotionEvent.ACTION_UP) pointers.clear();
            lookedAt = 0;
            tweaksDirty = true;
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pointers.clear();
            lookedAt = 0;
            tweaksDirty = true;
        }
        syncLeadPointer();
    }

    /** Mirror the lead (first) pointer into the legacy single-pointer
     *  fields used by touch-push and other singleton readers. */
    private void syncLeadPointer() {
        Pt lead = pointers.isEmpty() ? null
                : pointers.values().iterator().next();
        pointerDown = lead != null;
        if (lead != null) {
            downX = lead.downX;
            downY = lead.downY;
            dragX = lead.dragX;
            dragY = lead.dragY;
            trailX = lead.trailX;
            trailY = lead.trailY;
            hasTrail = lead.hasTrail;
            dragPending = lead.dragPending;
            swipeSoundPlayed = lead.swipeSnd;
        }
    }

    private void playTapSounds(float x, float y) {
        long now = SystemClock.uptimeMillis();
        float d = density();
        boolean doubleTap = lastDownAt != 0 && now - lastDownAt >= 60 && now - lastDownAt <= 320
                && Math.abs(x - lastDownX) < 40f * d && Math.abs(y - lastDownY) < 40f * d;
        lastDownAt = now;
        lastDownX = x;
        lastDownY = y;
        int w = getWidth();
        int h = getHeight();
        boolean heartZone = w > 0 && h > 0 && x > w * 0.82f && y > h * 0.42f && y < h * 0.88f;
        boolean liked = false;
        if (cfg.haptics && (doubleTap || heartZone) && now - lastLikeSoundAt >= 250) {
            haptic(30);
        }
        if (cfg.likeSound && (doubleTap || heartZone) && now - lastLikeSoundAt >= 250) {
            lastLikeSoundAt = now;
            liked = true;
            Sounds.playChoice(getContext(), cfg.likeSoundChoice, cfg.soundVolume / 100f);
        }
        if (cfg.tapSound && !liked && now - lastTapSoundAt >= 70) {
            lastTapSoundAt = now;
            Sounds.playChoice(getContext(), cfg.tapSoundChoice, cfg.soundVolume / 100f);
        }
    }

    private void playSwipeSound(float x, float y, Pt pt) {
        if (!cfg.swipeSound || pt.swipeSnd) return;
        float d = density();
        float dy = Math.abs(y - pt.downY);
        float dx = Math.abs(x - pt.downX);
        if (dy > 120f * d && dy > dx * 1.4f) {
            pt.swipeSnd = true;
            Sounds.playChoice(getContext(), cfg.swipeSoundChoice, cfg.soundVolume / 100f);
        }
    }

    // A view that never takes a touch only ever sees ACTION_DOWN: once another
    // child accepts it, every MOVE goes straight to that child. The window
    // callback sees every event before dispatch, so watch the drag there and
    // forward everything untouched.
    private void installWindowWatch() {
        if (windowCallback != null) return;
        try {
            Activity a = host.get();
            if (a == null || a.isFinishing()) return;
            final Window window = a.getWindow();
            final Window.Callback original = window.getCallback();
            if (original == null) return;
            windowOriginal = original;
            windowCallback = new Window.Callback() {
                @Override public boolean dispatchKeyEvent(KeyEvent event) {
                    return original != null && original.dispatchKeyEvent(event);
                }
                @Override public boolean dispatchKeyShortcutEvent(KeyEvent event) {
                    return original != null && original.dispatchKeyShortcutEvent(event);
                }
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    if (snowPressConsuming) {
                        int presAct = event.getActionMasked();
                        if (presAct == MotionEvent.ACTION_DOWN) {
                            // Lost-UP recovery: a fresh DOWN arrived while
                            // still consuming, so the previous UP never
                            // came — reset and fall through to normal
                            // handling instead of eating touches forever.
                            snowPressConsuming = false;
                            snowPressStart = 0;
                        } else {
                            if (presAct == MotionEvent.ACTION_UP) {
                                long heldMs = SystemClock.uptimeMillis()
                                        - snowPressStart;
                                snowPressConsuming = false;
                                snowPressStart = 0;
                                if (heldMs >= 600 && cfg.snowHoldRestart) {
                                    Plugin.restartTikTokFromSnow();
                                } else {
                                    Plugin.toggleSnowFromButton();
                                }
                                return true;
                            }
                            if (presAct == MotionEvent.ACTION_CANCEL) {
                                snowPressConsuming = false;
                                snowPressStart = 0;
                                return true;
                            }
                            if (presAct == MotionEvent.ACTION_MOVE
                                    && !tapHitsSnowflake(event)) {
                                // Slid off the button: cancel the press.
                                snowPressConsuming = false;
                                snowPressStart = 0;
                            }
                            return true;
                        }
                    }
                    if (cfg.snowOn && cfg.snowAction != 0
                            && event.getActionMasked() == MotionEvent.ACTION_DOWN
                            && tapHitsSnowflake(event)) {
                        snowPressStart = SystemClock.uptimeMillis();
                        snowPressConsuming = true;
                        return true;
                    }
                    if (cfg.hideCreate && cfg.searchPlus
                            && event.getActionMasked() == MotionEvent.ACTION_DOWN
                            && tapHitsSearchPlus(event)) {
                        startCreate();
                        return true;
                    }
                    if (cfg.unfollowBtn
                            && event.getActionMasked() == MotionEvent.ACTION_DOWN
                            && tapHitsUnfollowButton(event)) {
                        startUnfollow();
                        return true;
                    }
                    if (cfg.petOn && petHandleTouch(event)) {
                        return true;
                    }
                    // Window-callback tracking stays (0.8.47): it is
                    // the ONLY source of ACTION_MOVE drags once a
                    // TikTok child accepts the touch (dispatch then
                    // bypasses this view). What changed: the offset
                    // cache is invalidated on every DOWN (above,
                    // via trackFromEvent recompute) so coords are
                    // fresh, and DOWN bursts spawn only from the
                    // dispatch path (trackTouch spawnBurst flag) —
                    // previously both paths spawned, the window one
                    // at stale-offset coords (top-left corner bug).
                    trackFromEvent(event, true);
                    return original != null && original.dispatchTouchEvent(event);
                }
                @Override public boolean dispatchTrackballEvent(MotionEvent event) {
                    return original != null && original.dispatchTrackballEvent(event);
                }
                @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
                    return original != null && original.dispatchGenericMotionEvent(event);
                }
                @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
                    return original != null && original.dispatchPopulateAccessibilityEvent(event);
                }
                @Override public View onCreatePanelView(int featureId) {
                    return original == null ? null : original.onCreatePanelView(featureId);
                }
                @Override public boolean onCreatePanelMenu(int featureId, Menu menu) {
                    return original != null && original.onCreatePanelMenu(featureId, menu);
                }
                @Override public boolean onPreparePanel(int featureId, View view, Menu menu) {
                    return original != null && original.onPreparePanel(featureId, view, menu);
                }
                @Override public boolean onMenuOpened(int featureId, Menu menu) {
                    return original != null && original.onMenuOpened(featureId, menu);
                }
                @Override public boolean onMenuItemSelected(int featureId, MenuItem item) {
                    return original != null && original.onMenuItemSelected(featureId, item);
                }
                @Override public void onWindowAttributesChanged(WindowManager.LayoutParams attrs) {
                    if (original != null) original.onWindowAttributesChanged(attrs);
                }
                @Override public void onContentChanged() {
                    if (original != null) original.onContentChanged();
                }
                @Override public void onWindowFocusChanged(boolean hasFocus) {
                    if (original != null) original.onWindowFocusChanged(hasFocus);
                }
                @Override public void onAttachedToWindow() {
                    if (original != null) original.onAttachedToWindow();
                }
                @Override public void onDetachedFromWindow() {
                    if (original != null) original.onDetachedFromWindow();
                }
                @Override public void onPanelClosed(int featureId, Menu menu) {
                    if (original != null) original.onPanelClosed(featureId, menu);
                }
                @Override public boolean onSearchRequested(SearchEvent searchEvent) {
                    return original != null && original.onSearchRequested(searchEvent);
                }
                @Override public boolean onSearchRequested() {
                    return original != null && original.onSearchRequested();
                }
                @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) {
                    return original == null ? null : original.onWindowStartingActionMode(callback);
                }
                @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) {
                    return original == null ? null : original.onWindowStartingActionMode(callback, type);
                }
                @Override public void onActionModeStarted(ActionMode mode) {
                    if (original != null) original.onActionModeStarted(mode);
                }
                @Override public void onActionModeFinished(ActionMode mode) {
                    if (original != null) original.onActionModeFinished(mode);
                }
                @Override public void onProvideKeyboardShortcuts(List shortcuts, Menu menu, int deviceId) {
                    if (original != null) original.onProvideKeyboardShortcuts(shortcuts, menu, deviceId);
                }
                @Override public void onPointerCaptureChanged(boolean hasCapture) {
                    if (original != null) original.onPointerCaptureChanged(hasCapture);
                }
            };
            window.setCallback(windowCallback);
        } catch (Throwable ignored) {
            windowCallback = null;
            windowOriginal = null;
        }
    }

    private void removeWindowWatch() {
        if (windowCallback == null) return;
        try {
            Activity a = host.get();
            if (a != null && !a.isFinishing()) {
                Window window = a.getWindow();
                if (window.getCallback() == windowCallback) {
                    window.setCallback(windowOriginal);
                }
            }
        } catch (Throwable ignored) {
        }
        windowCallback = null;
        windowOriginal = null;
    }

    private void ensureGyro(boolean want) {
        try {
            if (want && !gyroListening) {
                if (sensorManager == null) {
                    sensorManager = (SensorManager) getContext()
                            .getSystemService(Context.SENSOR_SERVICE);
                }
                if (sensorManager != null && gyroSensor == null) {
                    gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
                    if (gyroSensor == null) {
                        gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                    }
                }
                if (sensorManager != null && gyroSensor != null
                        && sensorManager.registerListener(
                                gyroListener, gyroSensor, SensorManager.SENSOR_DELAY_UI)) {
                    gyroListening = true;
                }
            } else if (!want && gyroListening) {
                if (sensorManager != null) sensorManager.unregisterListener(gyroListener);
                gyroListening = false;
                hasGyro = false;
            }
        } catch (Throwable ignored) {
        }
    }

    // ---- what is on screen -------------------------------------------------

    // ---- unfollow button above the feed avatar (Tweaks for TikTok) ----

    private View unfollowAvatar;
    private String unfollowKey;
    private boolean unfollowFollowing;
    private boolean unfollowResolved;
    private long unfollowCheckedAt;
    private long unfollowPixelAt;
    private float unfollowBtnCx;
    private float unfollowBtnCy;
    private float unfollowBtnR;
    private boolean unfollowBtnShown;
    private volatile boolean unfollowPending;
    private volatile int unfollowAttempt;
    private long unfollowStartedAt;
    private String unfollowPendingNick;
    private String unfollowPendingUid;
    private String unfollowPendingSec;
    private View unfollowRoot;

    private void collectAvatars(View view, ArrayList<View> out) {
        try {
            if (view.getId() != View.NO_ID
                    && "user_avatar".equals(
                            view.getResources().getResourceEntryName(view.getId()))) {
                out.add(view);
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectAvatars(group.getChildAt(i), out);
            }
        }
    }

    private boolean hasFeedPagerAncestor(View view) {
        try {
            View child = view;
            for (int depth = 0; depth < 60; depth++) {
                android.view.ViewParent parent = child.getParent();
                if (!(parent instanceof View)) return false;
                if (parent instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) parent;
                    try {
                        if (group.getId() != View.NO_ID && "viewpager".equals(
                                group.getResources().getResourceEntryName(group.getId()))) {
                            return true;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                child = (View) parent;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private View findActiveAvatar(View root) {
        ArrayList<View> all = new ArrayList<View>();
        collectAvatars(root, all);
        float w = getWidth();
        float h = getHeight();
        View best = null;
        float bestScore = Float.MAX_VALUE;
        for (View v : all) {
            try {
                if (v.getWidth() <= 0 || !reallyShown(v)) continue;
                float[] box = transformedBox(v);
                float cx = (box[0] + box[2]) / 2f;
                float cy = (box[1] + box[3]) / 2f;
                if (cx < w * 0.55f) continue;
                float score = Math.abs(cx - w * 0.92f) + Math.abs(cy - h * 0.5f) * 0.25f;
                if (!isOnActivePage(v)) score += w;
                if (score < bestScore) {
                    bestScore = score;
                    best = v;
                }
            } catch (Throwable ignored) {
            }
        }
        return best;
    }

    /** Fallback follow-state guess: is the + badge painted at the avatar's bottom? */
    private Boolean detectBadgePresent(View avatar) {
        try {
            int w = avatar.getWidth();
            int h = avatar.getHeight();
            if (w < 24 || h < 24) return null;
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            try {
                Canvas c = new Canvas(bmp);
                avatar.draw(c);
                float[] hsv = new float[3];
                Color.colorToHSV(cfg.accent, hsv);
                float accentHue = hsv[0];
                int x0 = (int) (w * 0.30f);
                int x1 = (int) (w * 0.70f);
                int y0 = (int) (h * 0.68f);
                int total = 0;
                int badge = 0;
                int cx0 = (int) (w * 0.42f);
                int cx1 = (int) (w * 0.58f);
                int cy0 = (int) (h * 0.84f);
                int cTotal = 0;
                int cWhite = 0;
                for (int y = y0; y < h; y += 2) {
                    for (int x = x0; x < x1; x += 2) {
                        int px = bmp.getPixel(x, y);
                        if (Color.alpha(px) < 200) continue;
                        Color.colorToHSV(px, hsv);
                        total++;
                        float hue = hsv[0];
                        float dh = Math.abs(hue - accentHue);
                        if (dh > 180f) dh = 360f - dh;
                        boolean hueOk = dh < 30f || hue > 325f || hue < 18f
                                || (hue > 120f && hue < 195f);
                        if (hueOk && hsv[1] > 0.45f && hsv[2] > 0.25f
                                && hsv[2] < 0.95f) {
                            badge++;
                        }
                        if (x >= cx0 && x < cx1 && y >= cy0) {
                            cTotal++;
                            if (hsv[1] < 0.2f && hsv[2] > 0.8f) cWhite++;
                        }
                    }
                }
                if (total < 20) return null;
                float ringFrac = badge / (float) total;
                float whiteFrac = cTotal == 0 ? 0f : cWhite / (float) cTotal;
                // The badge's white plus sits at the avatar's bottom centre:
                // a coloured disc there with a white core is a strong signal
                // (a plain photo rarely has both at exactly this spot).
                boolean present = ringFrac > 0.55f
                        || (ringFrac > 0.32f && whiteFrac > 0.05f);
                return Boolean.valueOf(present);
            } finally {
                bmp.recycle();
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String stripProfileSuffix(String desc) {
        if (desc != null && desc.endsWith(" profile")) {
            return desc.substring(0, desc.length() - 8);
        }
        return desc;
    }

    private void updateUnfollowButton(long now) {
        if (!cfg.unfollowBtn) {
            unfollowBtnShown = false;
            return;
        }
        if (unfollowPending && now - unfollowStartedAt > 8000) {
            unfollowPending = false;
            Plugin.unfollowNote = "unfollow timeout";
            unfollowCheckedAt = 0;
        }
        Activity a = host.get();
        if (a == null || a.isFinishing()) {
            unfollowBtnShown = false;
            return;
        }
        // The avatar view is recycled between pages: a changed description
        // means a new author, resolve right away instead of at the next tick.
        if (unfollowAvatar != null) {
            try {
                CharSequence cd = unfollowAvatar.getContentDescription();
                String descNow = cd == null ? null : cd.toString();
                if (descNow != null && !descNow.equals(unfollowKey)) {
                    unfollowCheckedAt = 0;
                }
            } catch (Throwable ignored) {
            }
        }
        if (now - unfollowCheckedAt >= cfg.unfollowInterval
                || (unfollowAvatar == null && now - unfollowCheckedAt >= 150)) {
            unfollowCheckedAt = now;
            View root;
            try {
                root = a.getWindow().getDecorView();
            } catch (Throwable ignored) {
                unfollowBtnShown = false;
                return;
            }
            unfollowRoot = root;
            View avatar = findActiveAvatar(root);
            if (avatar == null) {
                unfollowBtnShown = false;
                unfollowAvatar = null;
                unfollowResolved = false;
                return;
            }
            if (!hasFeedPagerAncestor(avatar)) {
                // Search/profile/comment avatars reuse the user_avatar entry
                // name but have no follow badge: the pixel fallback would
                // read "no badge" as "following". The button is feed-only.
                unfollowBtnShown = false;
                unfollowAvatar = null;
                unfollowResolved = false;
                return;
            }
            String desc = null;
            try {
                CharSequence cd = avatar.getContentDescription();
                desc = cd == null ? null : cd.toString();
            } catch (Throwable ignored) {
            }
            boolean newKey = unfollowKey == null ? desc != null : !unfollowKey.equals(desc);
            if (newKey) {
                unfollowKey = desc;
                unfollowResolved = false;
                unfollowPixelAt = 0;
            }
            unfollowAvatar = avatar;
            if (!unfollowResolved || now - unfollowPixelAt > cfg.unfollowInterval) {
                Plugin.AuthorInfo ai = desc == null ? null : Plugin.authorForDesc(desc);
                if (ai != null) {
                    unfollowFollowing = ai.following;
                    unfollowResolved = true;
                    unfollowPixelAt = now;
                } else {
                    // No model author: only our own (un)follow override or a
                    // positively detected + badge may resolve the state.
                    // "No badge found" is inconclusive (the badge may be
                    // drawn outside the avatar bounds) — stay hidden rather
                    // than guess "following" and show a bogus minus.
                    Boolean ov = desc == null ? null
                            : Plugin.unfollowOverrideFor(stripProfileSuffix(desc));
                    if (ov != null) {
                        unfollowFollowing = ov.booleanValue();
                        unfollowResolved = true;
                        unfollowPixelAt = now;
                    } else if (now - unfollowPixelAt
                            > Math.max(900, cfg.unfollowInterval)) {
                        Boolean badge = detectBadgePresent(avatar);
                        if (badge != null && badge.booleanValue()) {
                            unfollowFollowing = false;
                            unfollowResolved = true;
                            unfollowPixelAt = now;
                        }
                    }
                }
            }
        }
        // Position every frame from the cached avatar, so the button rides
        // along with the page while scrolling instead of snapping at look ticks.
        try {
            if (unfollowAvatar == null || !unfollowAvatar.isAttachedToWindow()
                    || !reallyShown(unfollowAvatar)) {
                unfollowBtnShown = false;
                return;
            }
            float[] box = transformedBox(unfollowAvatar);
            float wdt = box[2] - box[0];
            float hgt = box[3] - box[1];
            if (wdt <= 0 || hgt <= 0) {
                unfollowBtnShown = false;
                return;
            }
            unfollowBtnR = Math.min(wdt, hgt) * 0.24f;
            float minR = density() * 6f;
            if (unfollowBtnR < minR) unfollowBtnR = minR;
            unfollowBtnCx = (box[0] + box[2]) / 2f;
            unfollowBtnCy = box[1];
        } catch (Throwable ignored) {
            unfollowBtnShown = false;
            return;
        }
        boolean commentsOpen = false;
        try {
            View header = unfollowRoot == null ? null : findCommentsHeaderCached(unfollowRoot);
            commentsOpen = header != null && header.isShown();
        } catch (Throwable ignored) {
        }
        unfollowBtnShown = unfollowResolved && unfollowFollowing && !unfollowPending
                && !commentsOpen;
    }

    private void startUnfollow() {
        try {
            Plugin.AuthorInfo ai = unfollowKey == null ? null : Plugin.authorForDesc(unfollowKey);
            if (ai == null || ai.uid.length() == 0) {
                Plugin.unfollowNote = "unfollow: no author info";
                unfollowResolved = false;
                unfollowPixelAt = 0;
                return;
            }
            unfollowPendingNick = ai.nickname;
            unfollowPendingUid = ai.uid;
            unfollowPendingSec = ai.secUid;
            unfollowAttempt++;
            invokeFollowService(ai.uid, ai.secUid, false);
        } catch (Throwable ignored) {
        }
    }

    private void invokeFollowService(final String uid, final String secUid,
            final boolean swapped) {
        unfollowPending = true;
        unfollowStartedAt = SystemClock.uptimeMillis();
        unfollowBtnShown = false;
        final int attemptId = unfollowAttempt;
        try {
            Class<?> svcClass = Class.forName(
                    "com.ss.android.ugc.aweme.friends.services.FollowService");
            Object svc = svcClass.getDeclaredConstructor().newInstance();
            Class<?> cbClass = Class.forName("X.169W");
            java.lang.reflect.InvocationHandler handler =
                    new java.lang.reflect.InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, java.lang.reflect.Method method,
                                Object[] args) {
                            String name = method.getName();
                            if ("LIZIZ".equals(name)) {
                                if (attemptId == unfollowAttempt) {
                                    unfollowPending = false;
                                    Plugin.setUnfollowFollowing(unfollowPendingNick, false);
                                    Plugin.unfollowNote = "unfollow ok swapped=" + swapped;
                                    unfollowResolved = false;
                                    unfollowCheckedAt = 0;
                                    postInvalidate();
                                }
                                return null;
                            }
                            if ("LIZ".equals(name)) {
                                String err = args != null && args.length > 0 && args[0] != null
                                        ? String.valueOf(args[0]) : "?";
                                if (attemptId == unfollowAttempt && !swapped) {
                                    Plugin.unfollowNote = "unfollow retry swapped: " + err;
                                    invokeFollowService(uid, secUid, true);
                                } else if (attemptId == unfollowAttempt) {
                                    unfollowPending = false;
                                    Plugin.unfollowNote = "unfollow fail: " + err;
                                    postInvalidate();
                                }
                                return null;
                            }
                            if ("toString".equals(name)) return "WhimsyFollowCb";
                            if ("hashCode".equals(name)) {
                                return Integer.valueOf(System.identityHashCode(proxy));
                            }
                            if ("equals".equals(name)) {
                                return Boolean.valueOf(args != null && args.length > 0
                                        && proxy == args[0]);
                            }
                            return null;
                        }
                    };
            Object callback = java.lang.reflect.Proxy.newProxyInstance(
                    svcClass.getClassLoader(), new Class<?>[]{cbClass}, handler);
            java.lang.reflect.Method send = svcClass.getMethod("sendRequest",
                    String.class, String.class, int.class, cbClass);
            Plugin.unfollowNote = "unfollow sent swapped=" + swapped;
            if (swapped) {
                send.invoke(svc, secUid, uid, Integer.valueOf(0), callback);
            } else {
                send.invoke(svc, uid, secUid, Integer.valueOf(0), callback);
            }
        } catch (Throwable thrown) {
            unfollowPending = false;
            Plugin.unfollowNote = "unfollow invoke fail: " + thrown;
        }
    }

    private boolean tapHitsUnfollowButton(MotionEvent event) {
        if (!unfollowBtnShown || unfollowPending) return false;
        float[] xy = eventViewXy(event);
        if (xy == null) return false;
        float dx = xy[0] - unfollowBtnCx;
        float dy = xy[1] - unfollowBtnCy;
        float hit = unfollowBtnR * 1.35f;
        return dx * dx + dy * dy <= hit * hit;
    }

    // ---- Tilkayo pets: roam UI anchors, race with stolen buttons, draggable ----

    private final Bitmap[] petBitmaps = new Bitmap[11];
    private final ArrayList<float[]> petAnchors = new ArrayList<float[]>();
    private final ArrayList<View> petAnchorViews = new ArrayList<View>();
    private long petAnchorsAt;
    private long petLastSoundAt;
    private View petLikeView;
    private long petFlipCdUntil;
    private long petLikeCdUntil;
    private final RectF petScratchRect = new RectF();

    private static final int PET_IDLE = 0;
    private static final int PET_WALK = 1;
    private static final int PET_RACE = 2;
    private static final int PET_GRABBED_ELEM = 3;
    private static final int PET_DRAG = 4;
    private static final int PET_AIR = 5;

    private final class Pet {
        float x;
        float y;
        float fromX;
        float fromY;
        float toX;
        float toY;
        float phase;
        float legDur = 1f;
        float dir = 1f;
        int skin;
        int state = PET_IDLE;
        long until;
        long stealCdUntil;
        long raceUntil;
        float vx;
        float vy;
        float grabX;
        float grabY;
        float grabPx;
        float grabPy;
        long grabAt;
        boolean wantLike;
        View stolenView;
        Bitmap stolenBmp;
        float stolenCx;
        float stolenCy;
        long stolenAt;
        long sayUntil;
        String sayText;
        long hopAt;
        long squashAt;
        int tapCount;
        long tapWindowAt;
    }

    private final ArrayList<float[]> boomDots = new ArrayList<float[]>();
    private final ArrayList<float[]> boomSegs = new ArrayList<float[]>();
    private final ArrayList<float[]> pinDots = new ArrayList<float[]>();
    private final ArrayList<float[]> pinSegs = new ArrayList<float[]>();

    private final ArrayList<Pet> pets = new ArrayList<Pet>();

    private float petHeightPx() {
        return density() * 46f * (cfg.petSize / 100f);
    }

    private final boolean[] petDecoding = new boolean[11];
    private int petGen;

    private void releasePetBitmap() {
        petGen++;
        synchronized (petBitmaps) {
            for (int i = 0; i < petBitmaps.length; i++) {
                if (petBitmaps[i] != null) {
                    try {
                        petBitmaps[i].recycle();
                    } catch (Throwable ignored) {
                    }
                    petBitmaps[i] = null;
                }
                petDecoding[i] = false;
            }
        }
    }

    // Decode runs on a worker thread: ensurePetBitmap is called from
    // onDraw (main thread), and a Base64+PNG decode there hitches the
    // first frames of a pet/skin. Returns null until the decode lands;
    // callers already tolerate that (updatePet waits, drawPetOne skips).
    private Bitmap ensurePetBitmap(final int skin) {
        int idx = skin;
        if (idx < 0 || idx >= PetBank.B64.length) idx = 0;
        if (idx >= petBitmaps.length) idx = 0;
        synchronized (petBitmaps) {
            if (petBitmaps[idx] != null) return petBitmaps[idx];
            if (petDecoding[idx]) return null;
            petDecoding[idx] = true;
        }
        final int at = idx;
        final int gen = petGen;
        try {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Bitmap b = null;
                    try {
                        byte[] raw = android.util.Base64.decode(PetBank.B64[at],
                                android.util.Base64.DEFAULT);
                        b = android.graphics.BitmapFactory.decodeByteArray(
                                raw, 0, raw.length);
                    } catch (Throwable ignored) {
                    }
                    synchronized (petBitmaps) {
                        petDecoding[at] = false;
                        if (b != null && gen == petGen && petBitmaps[at] == null) {
                            petBitmaps[at] = b;
                            b = null;
                        }
                    }
                    if (b != null) {
                        try {
                            b.recycle();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }).start();
        } catch (Throwable ignored) {
            synchronized (petBitmaps) {
                petDecoding[at] = false;
            }
        }
        return null;
    }

    private void petPlayChoice(int choice) {
        if (!cfg.petSound || choice <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (now - petLastSoundAt < 900) return;
        petLastSoundAt = now;
        try {
            Activity a = host.get();
            if (a != null) {
                Sounds.playPetChoice(a.getApplicationContext(), choice,
                        cfg.soundVolume / 100f);
            }
        } catch (Throwable ignored) {
        }
    }

    private void petSay(Pet pet, boolean force) {
        if (!cfg.petPhrases) return;
        long now = SystemClock.uptimeMillis();
        if (!force && rnd.nextFloat() < 0.7f) return;
        try {
            String[] phrases = L10n.PET_PHRASES[cfg.effectiveLang()];
            pet.sayText = phrases[rnd.nextInt(phrases.length)];
            pet.sayUntil = now + 2600;
        } catch (Throwable ignored) {
        }
    }

    private void collectAnchorsDfs(View view, float d) {
        try {
            boolean clickable = false;
            try {
                clickable = view.isClickable() || view.hasOnClickListeners();
            } catch (Throwable ignored) {
            }
            if (clickable && view.getWidth() > 0 && reallyShown(view)) {
                float bw = view.getWidth() / d;
                float bh = view.getHeight() / d;
                if (bw >= 16f && bw <= 180f && bh >= 14f && bh <= 180f) {
                    float[] box = transformedBox(view);
                    if (box[2] > 0 && box[0] < getWidth() && box[3] > 0
                            && box[1] < getHeight()) {
                        petAnchors.add(new float[]{(box[0] + box[2]) / 2f, box[1],
                                box[2] - box[0], box[3] - box[1]});
                        petAnchorViews.add(view);
                        if (petAnchors.size() >= 56) return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectAnchorsDfs(group.getChildAt(i), d);
                if (petAnchors.size() >= 56) return;
            }
        }
    }

    private void collectPetAnchors(View root) {
        petAnchors.clear();
        petAnchorViews.clear();
        petLikeView = null;
        if (root != null) collectAnchorsDfs(root, density());
        float w = getWidth();
        float h = getHeight();
        if (w > 0 && h > 0) {
            petAnchors.add(new float[]{w * 0.14f, h * 0.16f, 0f, 0f});
            petAnchorViews.add(null);
            petAnchors.add(new float[]{w * 0.86f, h * 0.16f, 0f, 0f});
            petAnchorViews.add(null);
            petAnchors.add(new float[]{w * 0.5f, h * 0.94f, 0f, 0f});
            petAnchorViews.add(null);
        }
        // the like button: first small clickable on the right rail below the avatar
        float avCy = -1f;
        for (int i = 0; i < petAnchorViews.size(); i++) {
            View v = petAnchorViews.get(i);
            if (v == null) continue;
            try {
                int id = v.getId();
                if (id != View.NO_ID && "user_avatar".equals(
                        v.getResources().getResourceEntryName(id))) {
                    float[] a = petAnchors.get(i);
                    avCy = a[1] + a[3] / 2f;
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        if (avCy >= 0f) {
            float bd = Float.MAX_VALUE;
            float d = density();
            for (int i = 0; i < petAnchorViews.size(); i++) {
                View v = petAnchorViews.get(i);
                if (v == null) continue;
                float[] a = petAnchors.get(i);
                float cy = a[1] + a[3] / 2f;
                float dy = cy - avCy;
                if (a[0] > w * 0.72f && dy > 0 && dy < d * 240f
                        && a[2] / d > 24f && a[2] / d < 80f && dy < bd) {
                    bd = dy;
                    petLikeView = v;
                }
            }
        }
    }

    private boolean insidePicture(float x, float y) {
        return hasPicture && x > picture[0] && x < picture[2]
                && y > picture[1] && y < picture[3];
    }

    private int nearestPetAnchor(Pet pet) {
        int best = -1;
        float bd = Float.MAX_VALUE;
        for (int i = 0; i < petAnchors.size(); i++) {
            float[] a = petAnchors.get(i);
            float dx = a[0] - pet.x;
            float dy = a[1] - pet.y;
            float d2 = dx * dx + dy * dy;
            if (d2 < bd) {
                bd = d2;
                best = i;
            }
        }
        return best;
    }

    private int pickPetAnchor(Pet pet, int exclude) {
        int n = petAnchors.size();
        if (n == 0) return -1;
        float maxDist = getWidth() * 0.62f;
        for (int tries = 0; tries < 10; tries++) {
            int i = rnd.nextInt(n);
            if (i == exclude) continue;
            float[] a = petAnchors.get(i);
            if (cfg.petNoVideo && insidePicture(a[0], a[1])) continue;
            float dx = a[0] - pet.x;
            float dy = a[1] - pet.y;
            if (dx * dx + dy * dy <= maxDist * maxDist) return i;
        }
        int i = rnd.nextInt(n);
        return i == exclude ? (i + 1) % n : i;
    }

    private int petAnchorIndexOfView(View target) {
        for (int i = 0; i < petAnchorViews.size(); i++) {
            if (petAnchorViews.get(i) == target) return i;
        }
        return -1;
    }

    private boolean petStealable(View v) {
        if (v == null) return false;
        try {
            String cn = v.getClass().getName();
            if (cn.contains("Switch") || cn.contains("SeekBar")
                    || cn.contains("CompoundButton") || cn.contains("SurfaceView")
                    || cn.contains("TextureView")) return false;
            try {
                int id = v.getId();
                if (id != View.NO_ID && "user_avatar".equals(
                        v.getResources().getResourceEntryName(id))) return false;
            } catch (Throwable ignored) {
            }
            Activity a = host.get();
            if (a != null && a.getClass().getName().endsWith("SettingsActivity")) {
                return false;
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean tryStealPetButton(Pet pet, int idx) {
        if (idx < 0 || idx >= petAnchorViews.size()) return false;
        View v = petAnchorViews.get(idx);
        if (v == null || !petStealable(v)) return false;
        Bitmap snap = null;
        try {
            int bw = v.getWidth();
            int bh = v.getHeight();
            if (bw < 8 || bh < 8) return false;
            snap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(snap);
            v.draw(c);
            float[] box = transformedBox(v);
            pet.stolenBmp = snap;
            snap = null;
            pet.stolenView = v;
            pet.stolenCx = (box[0] + box[2]) / 2f;
            pet.stolenCy = (box[1] + box[3]) / 2f;
            pet.stolenAt = SystemClock.uptimeMillis();
            v.setVisibility(View.INVISIBLE);
            petPlayChoice(cfg.petStealChoice);
            return true;
        } catch (Throwable ignored) {
            try {
                if (pet.stolenView != null) {
                    pet.stolenView.setVisibility(View.VISIBLE);
                }
            } catch (Throwable ignored2) {
            }
            pet.stolenView = null;
            if (pet.stolenBmp != null) {
                try {
                    pet.stolenBmp.recycle();
                } catch (Throwable ignored2) {
                }
                pet.stolenBmp = null;
            }
            if (snap != null) {
                try {
                    snap.recycle();
                } catch (Throwable ignored2) {
                }
            }
            return false;
        }
    }

    private void dropStolenPetButton(Pet pet) {
        try {
            if (pet.stolenView != null) pet.stolenView.setVisibility(View.VISIBLE);
        } catch (Throwable ignored) {
        }
        pet.stolenView = null;
        if (pet.stolenBmp != null) {
            try {
                pet.stolenBmp.recycle();
            } catch (Throwable ignored) {
            }
            pet.stolenBmp = null;
        }
    }

    private int petsCarrying() {
        int n = 0;
        for (Pet p : pets) {
            if (p.stolenView != null) n++;
        }
        return n;
    }

    private float petSpeedPx(boolean fast) {
        return density() * 62f * (cfg.petSpeed / 100f) * (fast ? 2.1f : 1f);
    }

    private void petStartLeg(Pet pet, int idx, boolean fast) {
        float[] a = petAnchors.get(idx);
        pet.fromX = pet.x;
        pet.fromY = pet.y;
        pet.toX = a[0];
        pet.toY = a[1];
        float dx = pet.toX - pet.fromX;
        float dy = pet.toY - pet.fromY;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        pet.legDur = Math.max(0.3f, dist / Math.max(1f, petSpeedPx(fast)));
        pet.phase = 0f;
        if (Math.abs(dx) > 2f) pet.dir = dx > 0 ? 1f : -1f;
    }

    private void syntheticTapAt(float x, float y) {
        try {
            Activity a = host.get();
            if (a == null) return;
            View decor = a.getWindow().getDecorView();
            long now = SystemClock.uptimeMillis();
            MotionEvent dn = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
            decor.dispatchTouchEvent(dn);
            dn.recycle();
            MotionEvent up = MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x, y, 0);
            decor.dispatchTouchEvent(up);
            up.recycle();
        } catch (Throwable ignored) {
        }
    }

    private void syntheticTapView(View v) {
        try {
            int[] loc = new int[2];
            v.getLocationOnScreen(loc);
            View decor = getRootView();
            int[] dl = new int[2];
            if (decor != null) decor.getLocationOnScreen(dl);
            float x = loc[0] - dl[0] + v.getWidth() / 2f;
            float y = loc[1] - dl[1] + v.getHeight() / 2f;
            syntheticTapAt(x, y);
        } catch (Throwable ignored) {
        }
    }

    private void petFlipSwipe() {
        try {
            Activity a = host.get();
            if (a == null) return;
            View decor = a.getWindow().getDecorView();
            float w = decor.getWidth();
            float h = decor.getHeight();
            if (w <= 0 || h <= 0) return;
            long now = SystemClock.uptimeMillis();
            float x = w * 0.5f;
            float y1 = h * 0.72f;
            float y2 = h * 0.30f;
            MotionEvent dn = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y1, 0);
            decor.dispatchTouchEvent(dn);
            dn.recycle();
            for (int i = 1; i <= 5; i++) {
                float yy = y1 + (y2 - y1) * (i / 5f);
                MotionEvent mv = MotionEvent.obtain(now, now + i * 40L,
                        MotionEvent.ACTION_MOVE, x, yy, 0);
                decor.dispatchTouchEvent(mv);
                mv.recycle();
            }
            MotionEvent up = MotionEvent.obtain(now, now + 240, MotionEvent.ACTION_UP, x, y2, 0);
            decor.dispatchTouchEvent(up);
            up.recycle();
        } catch (Throwable ignored) {
        }
    }

    private void petIdleDecide(Pet pet, long now) {
        int cur = nearestPetAnchor(pet);
        if (cfg.petSteal && now >= pet.stealCdUntil && cur >= 0
                && petsCarrying() < 3 && tryStealPetButton(pet, cur)) {
            pet.raceUntil = now + 4000 + (long) (rnd.nextFloat() * 3000f);
            int tgt = pickPetAnchor(pet, cur);
            if (tgt >= 0) {
                petStartLeg(pet, tgt, true);
                pet.state = PET_RACE;
                return;
            }
            dropStolenPetButton(pet);
        }
        if (cfg.petLike && hasPicture && now >= petLikeCdUntil && petLikeView != null) {
            int li = petAnchorIndexOfView(petLikeView);
            if (li == cur) {
                syntheticTapView(petLikeView);
                petLikeCdUntil = now + 25000;
                petPlayChoice(cfg.petTapChoice);
                pet.until = now + 1500;
                return;
            }
            if (li >= 0) {
                pet.wantLike = true;
                petStartLeg(pet, li, false);
                pet.state = PET_WALK;
                return;
            }
        }
        if (cfg.petFlip && hasPicture && now >= petFlipCdUntil) {
            petFlipSwipe();
            petFlipCdUntil = now + 20000;
            pet.hopAt = now;
            pet.until = now + 1200;
            return;
        }
        int tgt = pickPetAnchor(pet, cur);
        if (tgt >= 0) {
            petStartLeg(pet, tgt, false);
            pet.state = PET_WALK;
        } else {
            pet.until = now + 1500;
        }
    }

    private void petArrive(Pet pet, long now) {
        if (pet.wantLike && petLikeView != null) {
            pet.wantLike = false;
            syntheticTapView(petLikeView);
            petLikeCdUntil = now + 25000;
            petPlayChoice(cfg.petTapChoice);
        }
        pet.state = PET_IDLE;
        pet.until = now + 1200 + (long) (rnd.nextFloat() * 2600f);
        petSay(pet, false);
    }

    private void updatePetOne(Pet pet, long now, float dt) {
        float w = getWidth();
        float h = getHeight();
        float hgt = petHeightPx();
        if (pet.stolenView != null && pet.state != PET_GRABBED_ELEM
                && now - pet.stolenAt > 1800) {
            try {
                float[] box = transformedBox(pet.stolenView);
                float cx = (box[0] + box[2]) / 2f;
                float cy = (box[1] + box[3]) / 2f;
                float dx = cx - pet.stolenCx;
                float dy = cy - pet.stolenCy;
                float lim = density() * 160f;
                if (dx * dx + dy * dy > lim * lim) {
                    dropStolenPetButton(pet);
                    if (pet.state == PET_RACE) {
                        pet.state = PET_IDLE;
                        pet.until = now + 600;
                    }
                }
            } catch (Throwable ignored) {
                dropStolenPetButton(pet);
            }
        }
        if (cfg.petChaseFinger && pointerDown && pet.stolenView == null
                && (pet.state == PET_IDLE || pet.state == PET_WALK)) {
            float tx = dragX;
            float ty = dragY + hgt * 0.9f;
            float dx = tx - pet.x;
            float dy = ty - pet.y;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (Math.abs(dx) > 2f) pet.dir = dx > 0 ? 1f : -1f;
            float step = petSpeedPx(false) * dt;
            if (dist > 0.1f) {
                float k = Math.min(1f, step / dist);
                pet.x += dx * k;
                pet.y += dy * k;
            }
            pet.phase += dt * 2f;
        } else if (pet.state == PET_IDLE) {
            if (now >= pet.until) petIdleDecide(pet, now);
        } else if (pet.state == PET_WALK || pet.state == PET_RACE) {
            pet.phase += dt / pet.legDur;
            if (pet.phase >= 1f) {
                pet.x = pet.toX;
                pet.y = pet.toY;
                pet.phase = 1f;
                if (pet.state == PET_RACE) {
                    if (now < pet.raceUntil) {
                        int tgt = pickPetAnchor(pet, -1);
                        if (tgt >= 0) {
                            petStartLeg(pet, tgt, true);
                        } else {
                            dropStolenPetButton(pet);
                            pet.state = PET_IDLE;
                            pet.until = now + 1000;
                        }
                    } else {
                        dropStolenPetButton(pet);
                        pet.stealCdUntil = now + (long) (cfg.petStealInterval * 1000f
                                * (0.7f + rnd.nextFloat() * 0.6f));
                        pet.state = PET_IDLE;
                        pet.until = now + 1200;
                    }
                } else {
                    petArrive(pet, now);
                }
            } else {
                float p = pet.phase;
                pet.x = pet.fromX + (pet.toX - pet.fromX) * p;
                float dist = (float) Math.hypot(pet.toX - pet.fromX, pet.toY - pet.fromY);
                float hop = dist > density() * 120f
                        ? (float) Math.sin(p * Math.PI) * density() * 26f : 0f;
                pet.y = pet.fromY + (pet.toY - pet.fromY) * p - hop;
            }
        } else if (pet.state == PET_GRABBED_ELEM) {
            float tx = pet.grabX;
            float ty = pet.grabY + hgt * 0.45f;
            float dx = tx - pet.x;
            float dy = ty - pet.y;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (Math.abs(dx) > 2f) pet.dir = dx > 0 ? 1f : -1f;
            float step = petSpeedPx(true) * 1.15f * dt;
            if (dist > 0.1f) {
                float k = Math.min(1f, step / dist);
                pet.x += dx * k;
                pet.y += dy * k;
            }
            float cdx = pet.grabX - pet.x;
            float cdy = pet.grabY - (pet.y - hgt * 0.5f);
            float catchR = hgt * 0.6f;
            if (cdx * cdx + cdy * cdy <= catchR * catchR) {
                pet.state = PET_RACE;
                pet.raceUntil = now + 3500;
                int tgt = pickPetAnchor(pet, -1);
                if (tgt >= 0) petStartLeg(pet, tgt, true);
            }
        } else if (pet.state == PET_DRAG) {
            float k = Math.min(1f, dt * 16f);
            pet.x += (pet.grabX - pet.x) * k;
            pet.y += ((pet.grabY + hgt * 0.5f) - pet.y) * k;
            if (Math.abs(pet.grabX - pet.x) > 2f) {
                pet.dir = pet.grabX > pet.x ? 1f : -1f;
            }
        } else if (pet.state == PET_AIR) {
            pet.vy += density() * 1000f * dt;
            pet.x += pet.vx * dt;
            pet.y += pet.vy * dt;
            float floor = h - 3f;
            if (pet.y >= floor) {
                pet.y = floor;
                if (Math.abs(pet.vy) > 70f) {
                    pet.vy = -pet.vy * 0.72f;
                    pet.vx *= 0.86f;
                    pet.squashAt = now;
                } else {
                    pet.vy = 0f;
                    pet.vx = 0f;
                    pet.state = PET_IDLE;
                    pet.until = now + 700;
                }
            }
            if (pet.x < 8f) {
                pet.x = 8f;
                pet.vx = Math.abs(pet.vx) * 0.78f;
                pet.squashAt = now;
            } else if (pet.x > w - 8f) {
                pet.x = w - 8f;
                pet.vx = -Math.abs(pet.vx) * 0.78f;
                pet.squashAt = now;
            }
            if (pet.y < hgt) {
                pet.y = hgt;
                pet.vy = Math.abs(pet.vy) * 0.7f;
            }
            if (Math.abs(pet.vx) > 2f) pet.dir = pet.vx > 0 ? 1f : -1f;
        }
        if (pet.x < 4f) pet.x = 4f;
        if (pet.x > w - 4f) pet.x = w - 4f;
        if (pet.y < 4f) pet.y = 4f;
        if (pet.y > h - 2f) pet.y = h - 2f;
        if (cfg.petNoVideo && hasPicture) {
            float cx = pet.x;
            float cy = pet.y - hgt * 0.5f;
            if (insidePicture(cx, cy)) {
                float dl = cx - picture[0];
                float dr = picture[2] - cx;
                float dtp = cy - picture[1];
                float db = picture[3] - cy;
                float m = Math.min(Math.min(dl, dr), Math.min(dtp, db));
                if (m == dl) pet.x = picture[0] - 2f;
                else if (m == dr) pet.x = picture[2] + 2f;
                else if (m == dtp) pet.y = picture[1] + hgt * 0.5f - 2f;
                else pet.y = picture[3] + hgt * 0.5f + 2f;
            }
        }
    }

    private void updatePet(long now, float dt) {
        if (!cfg.petOn) {
            for (Pet p : pets) dropStolenPetButton(p);
            pets.clear();
            releasePetBitmap();
            return;
        }
        if (ensurePetBitmap(cfg.petSkin) == null) return;
        Activity a = host.get();
        if (a == null || a.isFinishing()) {
            for (Pet p : pets) dropStolenPetButton(p);
            pets.clear();
            releasePetBitmap();
            return;
        }
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        while (pets.size() > cfg.petCount) {
            Pet p = pets.remove(pets.size() - 1);
            dropStolenPetButton(p);
        }
        while (pets.size() < cfg.petCount) {
            Pet p = new Pet();
            int i = pets.size();
            p.skin = cfg.petCount > 1
                    ? (cfg.petSkin + i) % PetBank.B64.length : cfg.petSkin;
            p.x = w * (0.8f - 0.12f * i);
            p.y = h * (0.7f - 0.06f * i);
            p.until = now + 900 + i * 700L;
            pets.add(p);
            petPlayChoice(cfg.petSpawnChoice);
            if (rnd.nextFloat() < 0.4f) petSay(p, true);
        }
        if (cfg.petCount <= 1) {
            for (Pet p : pets) p.skin = cfg.petSkin;
        }
        if (now - petAnchorsAt > 900 || petAnchors.isEmpty()) {
            petAnchorsAt = now;
            try {
                collectPetAnchors(a.getWindow().getDecorView());
            } catch (Throwable ignored) {
            }
        }
        for (int i = 0; i < pets.size(); i++) {
            updatePetOne(pets.get(i), now, dt);
        }
    }

    private boolean petHit(Pet pet, float x, float y) {
        float hgt = petHeightPx();
        float dx = x - pet.x;
        float dy = y - (pet.y - hgt * 0.5f);
        float hit = hgt * 0.8f;
        return dx * dx + dy * dy <= hit * hit;
    }

    private void petPoke(Pet pet) {
        long now = SystemClock.uptimeMillis();
        pet.hopAt = now;
        petPlayChoice(cfg.petTapChoice);
        petSay(pet, true);
        if (cfg.petTapHearts) {
            if (now - pet.tapWindowAt > 1500) {
                pet.tapWindowAt = now;
                pet.tapCount = 0;
            }
            pet.tapCount++;
            if (pet.tapCount >= 3) {
                pet.tapCount = 0;
                spawnHeartBurst(pet.x, pet.y - petHeightPx() * 0.5f);
            }
        }
    }

    private void spawnConfetti(float px, float py, int count, float speedScale) {
        int savedShape = spawnShapeChoice;
        int savedColour = spawnColourChoice;
        spawnShapeChoice = CONFETTI_KIND;
        spawnColourChoice = 6; // random palette per particle
        try {
            spawnBurst(px, py, count, speedScale, 1.3f);
        } finally {
            spawnShapeChoice = savedShape;
            spawnColourChoice = savedColour;
        }
    }

    private void spawnBubbles(float px, float py, int count, float speedScale) {
        int savedShape = spawnShapeChoice;
        int savedColour = spawnColourChoice;
        spawnShapeChoice = BUBBLE_KIND;
        spawnColourChoice = 1; // palette light blue
        int start = bursts;
        try {
            spawnBurst(px, py, count, speedScale * 0.7f, 1.6f);
        } finally {
            spawnShapeChoice = savedShape;
            spawnColourChoice = savedColour;
        }
        float d = density();
        for (int i = 0; i < count; i++) {
            int at = (start + i) % BURST;
            bvy[at] = -Math.abs(bvy[at]) - d * 40f;
            bvx[at] *= 0.35f;
        }
    }

    private void spawnHeartBurst(float px, float py) {
        if (allParticlesSuppressed()) return;
        int savedShape = spawnShapeChoice;
        int savedColour = spawnColourChoice;
        spawnShapeChoice = 5; // sprite kind 5 = heart
        spawnColourChoice = 2; // palette pink
        try {
            spawnBurst(px, py, 14, 0.7f, 1.2f);
        } finally {
            spawnShapeChoice = savedShape;
            spawnColourChoice = savedColour;
        }
    }

    private boolean petHandleTouch(MotionEvent event) {
        try {
            float[] xy = eventViewXy(event);
            if (xy == null) return false;
            int act = event.getActionMasked();
            long now = SystemClock.uptimeMillis();
            if (act == MotionEvent.ACTION_DOWN) {
                for (Pet pet : pets) {
                    if (pet.state == PET_RACE && pet.stolenBmp != null
                            && petHit(pet, xy[0], xy[1])) {
                        pet.state = PET_GRABBED_ELEM;
                        pet.grabX = xy[0];
                        pet.grabY = xy[1];
                        petPoke(pet);
                        return true;
                    }
                }
                for (Pet pet : pets) {
                    if (petHit(pet, xy[0], xy[1])) {
                        petPoke(pet);
                        int cur = nearestPetAnchor(pet);
                        if (pet.state == PET_IDLE && cfg.petSteal && cur >= 0
                                && petsCarrying() < 3 && tryStealPetButton(pet, cur)) {
                            pet.state = PET_GRABBED_ELEM;
                            pet.grabX = xy[0];
                            pet.grabY = xy[1];
                            return true;
                        }
                        pet.state = PET_DRAG;
                        pet.grabX = xy[0];
                        pet.grabY = xy[1];
                        pet.grabPx = xy[0];
                        pet.grabPy = xy[1];
                        pet.grabAt = now;
                        pet.vx = 0f;
                        pet.vy = 0f;
                        return true;
                    }
                }
                return false;
            }
            if (act == MotionEvent.ACTION_MOVE) {
                for (Pet pet : pets) {
                    if (pet.state == PET_GRABBED_ELEM) {
                        pet.grabX = xy[0];
                        pet.grabY = xy[1];
                        return true;
                    }
                    if (pet.state == PET_DRAG) {
                        long dtm = now - pet.grabAt;
                        if (dtm > 5) {
                            float ivx = (xy[0] - pet.grabPx) * 1000f / dtm;
                            float ivy = (xy[1] - pet.grabPy) * 1000f / dtm;
                            pet.vx = pet.vx * 0.65f + ivx * 0.35f;
                            pet.vy = pet.vy * 0.65f + ivy * 0.35f;
                            pet.grabAt = now;
                        }
                        pet.grabPx = xy[0];
                        pet.grabPy = xy[1];
                        pet.grabX = xy[0];
                        pet.grabY = xy[1];
                        return true;
                    }
                }
                return false;
            }
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                boolean consumed = false;
                for (Pet pet : pets) {
                    if (pet.state == PET_GRABBED_ELEM) {
                        dropStolenPetButton(pet);
                        pet.state = PET_IDLE;
                        pet.until = now + 500;
                        pet.stealCdUntil = now + 1200;
                        consumed = true;
                    } else if (pet.state == PET_DRAG) {
                        float maxV = density() * 1400f;
                        if (pet.vx > maxV) pet.vx = maxV;
                        if (pet.vx < -maxV) pet.vx = -maxV;
                        if (pet.vy > maxV) pet.vy = maxV;
                        if (pet.vy < -maxV) pet.vy = -maxV;
                        pet.state = PET_AIR;
                        consumed = true;
                    }
                }
                return consumed;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    String petDebugState() {
        try {
            if (pets.isEmpty()) return "pets:0";
            StringBuilder sb = new StringBuilder("pets:");
            sb.append(pets.size());
            for (int i = 0; i < pets.size(); i++) {
                Pet p = pets.get(i);
                sb.append(" [").append(i)
                        .append(" st=").append(p.state)
                        .append(" x=").append((int) p.x)
                        .append(" y=").append((int) p.y);
                if (p.stolenView != null) sb.append(" carrying");
                if (p.sayText != null
                        && SystemClock.uptimeMillis() < p.sayUntil) {
                    sb.append(" say='").append(p.sayText).append("'");
                }
                sb.append("]");
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "pets: error";
        }
    }

    private void drawBoomMarks(Canvas canvas) {
        if (allParticlesSuppressed()) return;
        if (boomDots.isEmpty() && boomSegs.isEmpty()
                && !(cfg.burstEffect == 5 && !pointers.isEmpty())) return;
        try {
            float d = density();
            float dotR = d * 4f * Math.max(0.4f,
                    Math.min(2f, cfg.burstSize / 100f));
            int base = cfg.burstColourValue();
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(1f, d * 1.6f));
            for (int i = boomSegs.size() - 1; i >= 0; i--) {
                float[] sgm = boomSegs.get(i);
                float age = t - sgm[4];
                if (age > 0.4f) {
                    boomSegs.remove(i);
                    continue;
                }
                paint.setColor(base);
                paint.setAlpha((int) (200f * (1f - age / 0.4f)));
                canvas.drawLine(sgm[0], sgm[1], sgm[2], sgm[3], paint);
            }
            paint.setStyle(Paint.Style.FILL);
            for (int i = boomDots.size() - 1; i >= 0; i--) {
                float[] dt2 = boomDots.get(i);
                float age = t - dt2[2];
                if (age > 0.45f) {
                    boomDots.remove(i);
                    continue;
                }
                paint.setColor(base);
                paint.setAlpha((int) (235f * (1f - age / 0.45f)));
                canvas.drawCircle(dt2[0], dt2[1], dotR, paint);
            }
            if (cfg.burstEffect == 5 && !pointers.isEmpty()) {
                // solid strip from each drag start straight to its
                // finger, on top of the fading path segments
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(Math.max(1f, d * 1.6f));
                paint.setColor(base);
                paint.setAlpha(220);
                for (Pt pt : pointers.values()) {
                    if (!pt.hasTrail) continue;
                    canvas.drawLine(pt.downX, pt.downY, pt.dragX, pt.dragY, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(255);
                for (Pt pt : pointers.values()) {
                    if (!pt.hasTrail) continue;
                    canvas.drawCircle(pt.dragX, pt.dragY, dotR, paint);
                }
                paint.setAlpha(220);
                for (Pt pt : pointers.values()) {
                    if (!pt.hasTrail) continue;
                    canvas.drawCircle(pt.downX, pt.downY, dotR, paint);
                }
            }
            paint.setAlpha(255);
        } catch (Throwable ignored) {
        }
    }

    private void drawPinMarks(Canvas canvas) {
        if (pinSegs.isEmpty() && pinDots.isEmpty()) return;
        if (allParticlesSuppressed()) return;
        try {
            float d = density();
            float dotR = d * 4f * Math.max(0.4f,
                    Math.min(2f, cfg.burstSize / 100f));
            int base = cfg.burstColourValue();
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(1f, d * 1.6f));
            paint.setColor(base);
            paint.setAlpha(220);
            for (int i = 0; i < pinSegs.size(); i++) {
                float[] sgm = pinSegs.get(i);
                canvas.drawLine(sgm[0], sgm[1], sgm[2], sgm[3], paint);
            }
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < pinDots.size(); i++) {
                float[] dt2 = pinDots.get(i);
                canvas.drawCircle(dt2[0], dt2[1], dotR, paint);
            }
            paint.setAlpha(255);
        } catch (Throwable ignored) {
        }
    }

    private void drawPet(Canvas canvas) {
        if (!cfg.petOn) return;
        for (Pet pet : pets) {
            drawPetOne(canvas, pet);
        }
    }

    private void drawPetOne(Canvas canvas, Pet pet) {
        try {
            long now = SystemClock.uptimeMillis();
            float d = density();
            float hgt = petHeightPx();
            Bitmap bmp = ensurePetBitmap(pet.skin);
            if (bmp == null) return;
            float sc = hgt / Math.max(1, bmp.getHeight());
            float wid = bmp.getWidth() * sc;
            float bob;
            if (pet.state == PET_WALK || pet.state == PET_RACE
                    || pet.state == PET_GRABBED_ELEM) {
                bob = Math.abs((float) Math.sin(t * 9f)) * d * 2.2f;
            } else if (pet.state == PET_AIR) {
                bob = 0f;
            } else {
                bob = (float) Math.sin(t * 1.7f) * d * 0.8f;
            }
            long sinceHop = now - pet.hopAt;
            if (sinceHop < 350) {
                bob += (float) Math.sin(sinceHop / 350f * Math.PI) * d * 14f;
            }
            float squashY = 1f;
            if (now - pet.squashAt < 160) squashY = 0.85f;
            float feetY = pet.y - bob;
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            canvas.save();
            try {
                canvas.translate(pet.x, feetY);
                canvas.scale(pet.dir, squashY);
                petScratchRect.set(-wid / 2f, -hgt, wid / 2f, 0f);
                canvas.drawBitmap(bmp, null, petScratchRect, paint);
                if (pet.stolenBmp != null) {
                    float sw = pet.stolenBmp.getWidth();
                    float sh = pet.stolenBmp.getHeight();
                    float maxW = getWidth() * 0.9f;
                    if (sw > maxW) {
                        sh *= maxW / sw;
                        sw = maxW;
                    }
                    canvas.save();
                    try {
                        canvas.translate(wid * 0.30f, -hgt * 0.45f);
                        canvas.rotate((float) Math.sin(t * 7f) * 6f);
                        petScratchRect.set(-sw / 2f, -sh / 2f, sw / 2f, sh / 2f);
                        canvas.drawBitmap(pet.stolenBmp, null, petScratchRect, paint);
                    } finally {
                        canvas.restore();
                    }
                }
                if (cfg.activeMode == 1 || cfg.activeMode == 2) {
                    // Rain/thunderstorm: the pet holds an umbrella.
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setStrokeWidth(Math.max(1f, d * 1.8f));
                    paint.setColor(0xE63A3F4B);
                    paint.setAlpha(255);
                    petScratchRect.set(-wid * 0.62f, -hgt - d * 17f,
                            wid * 0.62f, -hgt + d * 7f);
                    canvas.drawArc(petScratchRect, 180f, 180f, false, paint);
                    canvas.drawLine(wid * 0.16f, -hgt - d * 15f,
                            wid * 0.16f, -hgt + d * 9f, paint);
                }
            } finally {
                canvas.restore();
            }
            if (cfg.petPhrases && pet.sayText != null && now < pet.sayUntil) {
                drawPetBubble(canvas, pet, d, hgt);
            }
        } catch (Throwable ignored) {
        }
    }

    private void drawPetBubble(Canvas canvas, Pet pet, float d, float hgt) {
        try {
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(d * 12.5f);
            float tw = paint.measureText(pet.sayText);
            float bw = tw + d * 24f;
            float bh = d * 30f;
            float bx = pet.x - bw / 2f;
            float by = pet.y - hgt - bh - d * 10f;
            if (bx < 6f) bx = 6f;
            if (bx + bw > getWidth() - 6f) bx = getWidth() - 6f - bw;
            if (by < 6f) by = 6f;
            paint.setColor(0xEFFFFFFF);
            paint.setAlpha(238);
            petScratchRect.set(bx, by, bx + bw, by + bh);
            canvas.drawRoundRect(petScratchRect, bh / 2f, bh / 2f, paint);
            paint.setColor(0xFF222222);
            paint.setAlpha(255);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(pet.sayText, bx + bw / 2f, by + bh * 0.66f, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        } catch (Throwable ignored) {
        }
    }

    private float[] eventViewXy(MotionEvent event) {
        try {
            touchOffset();
            return new float[]{event.getRawX() - touchOffX,
                    event.getRawY() - touchOffY};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private float[] mxHeadY;
    private float[] mxSpeed;
    private int[] mxTrail;
    private float[] mxHue;
    private int mxCols;
    private static final String MX_CHARS =
            "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏ0123456789XYZ<>*+-=:・.*";

    private Bitmap[] noiseTiles;
    private Bitmap crtOverlay;
    private final RectF scratchRect = new RectF();

    private Bitmap[] ensureNoiseTiles() {
        if (noiseTiles != null) return noiseTiles;
        Bitmap[] tiles = new Bitmap[4];
        for (int tI = 0; tI < tiles.length; tI++) {
            Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
            int[] px = new int[256 * 256];
            for (int i = 0; i < px.length; i++) {
                int v = rnd.nextInt(256);
                px[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
            }
            b.setPixels(px, 0, 256, 0, 0, 256, 256);
            tiles[tI] = b;
        }
        noiseTiles = tiles;
        return tiles;
    }

    private Bitmap ensureCrtOverlay() {
        if (crtOverlay != null) return crtOverlay;
        int w = 480;
        int h = 800;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF000000);
        p.setAlpha(72);
        for (int y = 0; y < h; y += 3) {
            c.drawRect(0f, y, w, y + 1.4f, p);
        }
        p.setShader(new android.graphics.RadialGradient(w / 2f, h / 2f,
                Math.max(w, h) * 0.72f,
                new int[]{0x00000000, 0x00000000, 0x66000000},
                new float[]{0f, 0.62f, 1f},
                android.graphics.Shader.TileMode.CLAMP));
        p.setAlpha(255);
        c.drawRect(0f, 0f, w, h, p);
        p.setShader(null);
        crtOverlay = b;
        return b;
    }

    private void drawVideoFilter(Canvas canvas) {
        int f = cfg.videoFilter;
        if (f == 0) {
            if (noiseTiles != null) {
                for (Bitmap b : noiseTiles) {
                    try {
                        if (b != null) b.recycle();
                    } catch (Throwable ignored) {
                    }
                }
                noiseTiles = null;
            }
            if (crtOverlay != null) {
                try {
                    crtOverlay.recycle();
                } catch (Throwable ignored) {
                }
                crtOverlay = null;
            }
            return;
        }
        if (!hasPicture) return;
        float l = picture[0];
        float top = picture[1];
        float r = picture[2];
        float bot = picture[3];
        float wdt = r - l;
        float hgt = bot - top;
        if (wdt <= 0 || hgt <= 0) return;
        float strength = cfg.videoFilterStrength / 100f;
        canvas.save();
        try {
            canvas.clipRect(l, top, r, bot);
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            if (f == 1 || f == 3) {
                Bitmap[] tiles = ensureNoiseTiles();
                int nf = (int) (t * 14f);
                Bitmap tile = tiles[Math.abs(nf) % tiles.length];
                int alpha = (int) ((f == 1 ? 150 : 85) * strength);
                if (alpha > 255) alpha = 255;
                if (alpha < 0) alpha = 0;
                paint.setAlpha(alpha);
                int ox = Math.abs(nf * 67) % 256;
                int oy = Math.abs(nf * 131) % 256;
                for (float xx = l - ox; xx < r; xx += 256f) {
                    for (float yy = top - oy; yy < bot; yy += 256f) {
                        canvas.drawBitmap(tile, xx, yy, paint);
                    }
                }
                paint.setAlpha(255);
            }
            if (f == 2 || f == 3) {
                Bitmap overlay = ensureCrtOverlay();
                int alpha = (int) ((f == 2 ? 235 : 150) * strength);
                if (alpha > 255) alpha = 255;
                if (alpha < 0) alpha = 0;
                paint.setAlpha(alpha);
                scratchRect.set(l, top, r, bot);
                canvas.drawBitmap(overlay, null, scratchRect, paint);
                paint.setAlpha(255);
            }
            if (f == 3) {
                float bandH = hgt * 0.09f;
                float span = hgt + bandH;
                float yy = top - bandH + (float) ((t * 160f) % span);
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha(Math.max(0, Math.min(255, (int) (30 * strength))));
                canvas.drawRect(l, yy, r, Math.min(bot, yy + bandH), paint);
                paint.setColor(0xFF000000);
                paint.setAlpha(Math.max(0, Math.min(255, (int) (22 * strength))));
                canvas.drawRect(l, yy + bandH, r, Math.min(bot, yy + bandH * 1.4f), paint);
                paint.setAlpha(255);
            }
        } catch (Throwable ignored) {
        } finally {
            canvas.restore();
        }
        paint.setAlpha(255);
    }

    private void drawUnfollowButton(Canvas canvas) {
        if (!unfollowBtnShown || !cfg.unfollowBtn) return;
        try {
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(cfg.accent);
            paint.setAlpha(255);
            canvas.drawCircle(unfollowBtnCx, unfollowBtnCy, unfollowBtnR, paint);
            float lum = 0.299f * (Color.red(cfg.accent) / 255f)
                    + 0.587f * (Color.green(cfg.accent) / 255f)
                    + 0.114f * (Color.blue(cfg.accent) / 255f);
            paint.setColor(lum > 0.75f ? 0xFF222222 : 0xFFFFFFFF);
            paint.setStrokeWidth(Math.max(1.5f, unfollowBtnR * 0.34f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            float half = unfollowBtnR * 0.5f;
            canvas.drawLine(unfollowBtnCx - half, unfollowBtnCy,
                    unfollowBtnCx + half, unfollowBtnCy, paint);
            paint.setAlpha(255);
        } catch (Throwable ignored) {
        }
    }

    private void look() {
        long now = SystemClock.uptimeMillis();
        // While the finger is down (feed swipes), refresh the picture
        // boxes at most 100 ms stale instead of lookInterval: the
        // stale rect is how slow leaves/stars slipped over the video
        // during swipe transitions while fast rain never lingered.
        long lookGap = pointerDown ? Math.min((long) cfg.lookInterval, 100L)
                : cfg.lookInterval;
        if (lookedAt != 0 && now - lookedAt < lookGap) return;
        lookedAt = now;
        zoneLookDone = true;

        // NOTE: zones are NOT reset here (since 0.8.17). A transient
        // detection failure (mid-swipe neither page qualifies) used to
        // clear hasPicture/lastPlayerBox entirely until the next
        // successful look, letting slow leaves/stars draw over the
        // video. Zones now persist and expire in overPicture() after
        // 3 s without a successful detection (pictureGoodAt).
        Activity a = host.get();
        if (a == null || a.isFinishing()) return;

        View root;
        try {
            root = a.getWindow().getDecorView();
        } catch (Throwable thrown) {
            return;
        }

        float w = getWidth();
        float h = getHeight();
        float screen = w * h;
        if (screen <= 0) return;

        View player = findPlayer(root);
        if (player == null) {
            // Relaxed second tier (0.8.34): measured on device that
            // the strict findPlayer (alpha >= 0.99) can fail for
            // 20 s stretches on some videos, expiring the zones and
            // letting stars draw over the whole video. Accept a
            // really-shown player_view at alpha >= 0.4 (still far
            // above crossfade ghosts / retained fragments at ~0)
            // so the zones stay fresh; strict detection remains
            // primary whenever it succeeds.
            player = findPlayerRelaxed(root);
            dbgRelaxedAlpha = player == null ? -1f : alphaChain(player);
        }
        if (player != null) {
            float[] box = boxOf(player);
            // Temporal union for the player box too (0.8.33, same
            // animation-shrink reason as unionPictureRect); per-edge
            // 2.5 s decay envelope since 0.8.38.
            if (lastPlayerBox == null) {
                lastPlayerBox = box;
                for (int i = 0; i < 4; i++) pbEnvAt[i] = now;
            } else if ((box[2] - box[0]) * (box[3] - box[1])
                    < (lastPlayerBox[2] - lastPlayerBox[0])
                    * (lastPlayerBox[3] - lastPlayerBox[1]) * 0.7f) {
                // Snap reset on big shrink (0.8.51, same as picture).
                lastPlayerBox = box;
                for (int i = 0; i < 4; i++) pbEnvAt[i] = now;
                dbgUnionResets++;
            } else {
                for (int i = 0; i < 4; i++) {
                    boolean moreExtreme = i < 2
                            ? box[i] < lastPlayerBox[i] : box[i] > lastPlayerBox[i];
                    if (moreExtreme) {
                        lastPlayerBox[i] = box[i];
                        pbEnvAt[i] = now;
                    } else if (now - pbEnvAt[i] >= 2500) {
                        lastPlayerBox[i] = box[i];
                        pbEnvAt[i] = now;
                        dbgUnionResets++;
                    }
                }
            }
            // pictureGoodAt is NO LONGER bumped here (0.8.51):
            // only a validated content-bearing detection (gate
            // below) refreshes it — bumping on any player sighting
            // kept stale full-size zones alive on the comments
            // screen. The player box has its own pbGoodAt.
            pbGoodAt = now;
            float playerArea = Math.max(1f, (box[2] - box[0]) * (box[3] - box[1]));
            float onScreen = overlap(box, new float[]{0f, 0f, w, h});
            // Shrunk-player gate (0.8.51, arena review): with the
            // comments panel open the player occupies only ~30%
            // of screen height — the old 50% height gate dropped
            // every such look, leaving stale full-size zones over
            // the panel and sides for seconds.
            boolean standardVideo = (box[2] - box[0]) >= w * 0.85f
                    && (box[3] - box[1]) >= h * 0.5f
                    && onScreen >= playerArea * 0.5f;
            boolean shrunkVideo = (box[2] - box[0]) >= w * 0.85f
                    && (box[3] - box[1]) >= h * 0.2f
                    && onScreen >= playerArea * 0.4f;
            if (standardVideo || shrunkVideo) {
                pictureGoodAt = now;
                View adapted = findByEntryName(player, "video_adapted_wrapper_container");
                if (adapted != null) {
                    lastAdaptedBox = transformedBox(adapted);
                    lastAdaptedAt = now;
                }
                // The surface lives inside player_view (the adapted wrapper beside it is
                // an empty measurement container), and TikTok scales the player when the
                // comments panel shrinks the visible frame — use the transformed rect.
                View content = findContentLeaf(player);
                if (content != null) {
                    float[] cb = transformedBox(content);
                    lastAdaptedBox = cb;
                    lastAdaptedAt = now;
                    unionPictureRect(cb);
                } else if (adapted != null && reallyShown(adapted)) {
                    setPicture(transformedBox(adapted), screen);
                }
                if (!hasPicture) {
                    View inside = largestLeaf(player, screen * 0.2f);
                    if (inside == null) inside = player;
                    setPicture(transformedBox(inside), screen);
                }
                clampPictureBelowPanel(root);
                return;
            }
        }

        View media = largestMedia(root, screen * 0.2f);
        if (media != null) setPicture(transformedBox(media), screen);
        clampPictureBelowPanel(root);
        // Not a video screen (0.8.42): no player found this look,
        // no media, and no shown player_view anywhere (retained
        // feed fragments are alpha-0/GONE → reallyShown false).
        // Drop stale feed zones now instead of waiting out the
        // 3 s expiry — the weather vanished for ~1-3 s after
        // every feed→profile switch. Mid-playback detection
        // hiccups keep zones because the playing player_view IS
        // really shown; finger-down (swipe) never clears.
        if (media == null && !pointerDown && !findAnyShownPlayer(root)) {
            clearZones();
        }
    }

    private boolean findAnyShownPlayer(View view) {
        if (view == null) return false;
        try {
            if (view.getId() != View.NO_ID && reallyShown(view)
                    && "player_view".equals(
                    view.getResources().getResourceEntryName(view.getId()))) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (findAnyShownPlayer(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void clearZones() {
        hasPicture = false;
        pictureClamped = false;
        lastPlayerBox = null;
        lastAdaptedBox = null;
        lastAdaptedAt = 0;
        pictureGoodAt = 0;
        for (int i = 0; i < 4; i++) {
            picEnvAt[i] = 0;
            pbEnvAt[i] = 0;
        }
    }

    private View cachedHeader;
    private long headerCheckedAt;

    private View findCommentsHeaderCached(View root) {
        long now = SystemClock.uptimeMillis();
        if (cachedHeader != null && now - headerCheckedAt < cfg.lookInterval) {
            try {
                if (cachedHeader.isAttachedToWindow() && cachedHeader.isShown()) {
                    return cachedHeader;
                }
            } catch (Throwable ignored) {
            }
        }
        View found = findCommentsHeader(root);
        cachedHeader = found;
        headerCheckedAt = now;
        return found;
    }

    private View findCommentsHeader(View view) {
        if (view instanceof TextView) {
            // Visible headers only (0.8.32): TikTok keeps sibling
            // fragments (incl. a closed comments panel) in the tree;
            // a hidden retained header used to false-positive here,
            // clamping the picture zone mid-video and disabling the
            // player-box zone, so stars leaked over the lower video.
            if (!reallyShown(view)) return null;
            String t = ((TextView) view).getText() == null ? ""
                    : ((TextView) view).getText().toString();
            if (isCommentsHeader(t)) {
                float[] box = boxOf(view);
                float cx = (box[0] + box[2]) / 2f;
                float w = getWidth();
                if (w > 0 && cx > w * 0.3f && cx < w * 0.7f) return view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findCommentsHeader(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean isCommentsHeader(String raw) {
        String plain = raw.trim();
        if (plain.equals("Comments") || plain.equals("Комментарии")
                || plain.equals("Коментарі")) {
            return true;
        }
        int i = 0;
        while (i < raw.length()) {
            char c = raw.charAt(i);
            if (Character.isDigit(c)) break;
            if (c == '‎' || c == '‏' || c == ' ' || c == ' ') {
                i++;
                continue;
            }
            return false;
        }
        if (i >= raw.length()) return false;
        String t = raw.substring(i).trim();
        return t.endsWith(" comments") || t.endsWith(" комментария")
                || t.endsWith(" комментариев") || t.endsWith(" комментарий")
                || t.endsWith(" коментарів") || t.endsWith(" коментаря")
                || t.endsWith(" коментар");
    }

    /** Particles may cover the comments panel area itself; only the visible video above it stays clean. */
    private void clampPictureBelowPanel(View root) {
        if (!hasPicture) return;
        try {
            View header = findCommentsHeaderCached(root);
            if (header == null) return;
            float d = density();
            float panelTop = boxOf(header)[1] - 8f * d;
            // A real comments panel header sits in the lower
            // ~70% (measured ~30% on this TikTok build — the
            // 0.8.37 guard at 35% rejected real panels). Only
            // near-top matches are rejected (0.8.42).
            if (panelTop < getHeight() * 0.15f) return;
            if (picture[3] > panelTop && picture[1] < panelTop) {
                picture[3] = panelTop;
                pictureClamped = true;
            }
        } catch (Throwable ignored) {
        }
    }

    private void applyTweaks(View view, float h) {
        // Nothing to hide or capture and never acted yet: skip the walk
        // entirely (a settings change forces a fresh pass via refresh()).
        if (!cfg.hideCreate && !cfg.hideShop && !cfg.hideTako
                && !cfg.searchPlus && !tweaksEverActed) return;
        try {
            CharSequence cd = view.getContentDescription();
            String s = cd == null ? "" : cd.toString();
            boolean isCreate = "Create".equalsIgnoreCase(s) || "Создать".equals(s) || "Створити".equals(s);
            boolean isShop = "Shop".equalsIgnoreCase(s) || "Магазин".equals(s);
            boolean isTako = false;
            if (cfg.hideTako && !isCreate && !isShop) {
                try {
                    int rid = view.getId();
                    if (rid != View.NO_ID) {
                        String en = entryNames.get(rid);
                        if (en == null) {
                            en = view.getResources().getResourceEntryName(rid);
                            entryNames.put(rid, en);
                        }
                        isTako = "z1s".equals(en);
                    }
                } catch (Throwable ignored) {
                }
                // Multi-signal fallback if the entry name above changes in a TikTok
                // update: AI-looking label in the bottom-right corner area only.
                if (!isTako && looksLikeAiButton(view, s)) {
                    float[] box = boxOf(view);
                    float w = getWidth();
                    isTako = w > 0 && box[1] > h * 0.8f && box[0] > w * 0.55f;
                }
            }
            if (isCreate || isShop || isTako) {
                float[] box = boxOf(view);
                boolean inZone;
                boolean wantHide;
                if (isCreate) {
                    inZone = box[1] > h * 0.8f;
                    wantHide = cfg.hideCreate;
                } else if (isShop) {
                    inZone = box[1] < h * 0.2f;
                    wantHide = cfg.hideShop;
                } else {
                    inZone = box[1] > h * 0.8f;
                    wantHide = cfg.hideTako;
                }
                if (inZone) {
                    tweaksEverActed = true;
                    if (isCreate) createBtnView = view;
                    if (wantHide && view.getVisibility() == VISIBLE) {
                        view.setVisibility(GONE);
                    } else if (!wantHide && view.getVisibility() == GONE) {
                        view.setVisibility(VISIBLE);
                    }
                }
                return;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) {
                    applyTweaks(group.getChildAt(i), h);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Content description or a direct child label says "TikTok AI" / "AI" / "Tako". */
    private static boolean looksLikeAiButton(View view, String cd) {
        String t = cd.trim().toLowerCase(java.util.Locale.ROOT);
        if (t.contains("tiktok ai") || t.contains("tako") || t.equals("ai")) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof TextView) {
                    CharSequence cs = ((TextView) child).getText();
                    if (cs == null) continue;
                    String s = cs.toString().trim();
                    if (s.equalsIgnoreCase("AI") || s.equalsIgnoreCase("TikTok AI")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Hide Following / For You in the top strip (text-based like the rename pass,
     *  so it works with renames on: matches originals, stored originals and the
     *  user's custom names). Restores everything when the toggle goes off. */
    private void applyTopTabsPass(View view) {
        if (!cfg.hideTopTabs) {
            for (int i = hiddenTopTabs.size() - 1; i >= 0; i--) {
                View v = hiddenTopTabs.get(i);
                if (v != null) {
                    try {
                        if (v.getVisibility() == GONE) v.setVisibility(VISIBLE);
                    } catch (Throwable ignored) {
                    }
                }
            }
            hiddenTopTabs.clear();
            return;
        }
        topTabsWalk(view);
    }

    private void topTabsWalk(View view) {
        if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (tv.getVisibility() == VISIBLE && isTopTab(tv)) {
                tv.setVisibility(GONE);
                if (!hiddenTopTabs.contains(tv)) hiddenTopTabs.add(tv);
            }
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                topTabsWalk(group.getChildAt(i));
            }
        }
    }

    private boolean isTopTab(TextView tv) {
        String cur = tv.getText() == null ? "" : tv.getText().toString();
        if (cur.length() == 0) return false;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return false;
        float[] box = boxOf(tv);
        if (!(box[1] < h * 0.15f && box[1] >= -4f && box[0] > w * 0.08f && box[2] < w * 0.92f)) {
            return false;
        }
        String stored = renamedOriginals.get(tv);
        int tab = tabIndexOf(cur);
        if (tab < 0 && stored != null) tab = tabIndexOf(stored);
        if (tab >= 4) return true;
        return cur.equals(cfg.tabNames[4]) || cur.equals(cfg.tabNames[5]);
    }

    /** Hide the bottom panel's tab labels (icons only). Matched like the
     *  rename pass (source names, stored originals, custom names), bottom
     *  zone only — top Following/For You labels stay. Restores when off. */




























    private void applyPanelLabelsPass(View view) {
        if (!cfg.hidePanelLabels) {
            for (int i = hiddenPanelLabels.size() - 1; i >= 0; i--) {
                View v = hiddenPanelLabels.get(i);
                if (v != null) {
                    try {
                        if (v.getVisibility() == GONE) v.setVisibility(VISIBLE);
                    } catch (Throwable ignored) {
                    }
                }
            }
            hiddenPanelLabels.clear();
            for (int i = panelIcons.size() - 1; i >= 0; i--) {
                try {
                    panelIcons.get(i).setTranslationY(panelIconBaseY.get(i));
                } catch (Throwable ignored) {
                }
            }
            panelIcons.clear();
            panelIconBaseY.clear();
            return;
        }
        panelLabelsWalk(view);
    }

    private int panelTabOf(TextView tv) {
        String cur = tv.getText() == null ? "" : tv.getText().toString();
        if (cur.length() == 0) return -1;
        String stored = renamedOriginals.get(tv);
        int tab = tabIndexOf(cur);
        if (tab < 0 && stored != null) tab = tabIndexOf(stored);
        if (tab >= 0) return tab;
        for (int t = 0; t < 4; t++) {
            if (cur.equals(cfg.tabNames[t])) return t;
        }
        return -1;
    }

    /** TikTok raises the Friends-tab story avatar above the icon row;
     *  with labels hidden that looks uneven — shift the story avatar
     *  container down so its center matches the other tab icons
     *  (recorded in panelIcons, restored with them on toggle off). */
    private void alignStoryAvatar(TextView tv) {
        try {
            View cell = friendsCellOf(tv);
            if (!(cell instanceof ViewGroup) || panelIcons.isEmpty()) return;
            View story = null;
            float bestArea = 0f;
            ViewGroup g = (ViewGroup) cell;
            for (int i = 0; i < g.getChildCount(); i++) {
                View child = g.getChildAt(i);
                if (child == tv || child.getWidth() <= 0) continue;
                float area = child.getWidth() * (float) child.getHeight();
                if (area > bestArea) {
                    bestArea = area;
                    story = child;
                }
            }
            if (story == null) return;
            View ref = panelIcons.get(0);
            if (ref == story) return;
            float[] rc = boxOf(ref);
            float[] sc = boxOf(story);
            if (rc[2] <= rc[0] || sc[2] <= sc[0]) return;
            float delta = (rc[1] + rc[3]) / 2f - (sc[1] + sc[3]) / 2f;
            if (delta < 1f) return;
            if (!panelIcons.contains(story)) {
                panelIcons.add(story);
                panelIconBaseY.add(story.getTranslationY());
            }
            story.setTranslationY(story.getTranslationY() + delta);
        } catch (Throwable ignored) {
        }
    }

    private boolean isAncestorOf(View a, View b) {
        android.view.ViewParent parent = b == null ? null : b.getParent();
        while (parent instanceof View) {
            if (parent == a) return true;
            parent = ((View) parent).getParent();
        }
        return false;
    }

    private void panelLabelsWalk(View view) {
        if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (tv.getVisibility() == VISIBLE && isPanelLabel(tv)) {
                // Center the icon in the freed space: shift it down by half
                // the label height (original translation restored on toggle off).
                View icon = findTabIcon(tv);
                if (icon != null && !panelIcons.contains(icon)) {
                    panelIcons.add(icon);
                    panelIconBaseY.add(icon.getTranslationY());
                    icon.setTranslationY(icon.getTranslationY()
                            + tv.getHeight() * 0.75f);
                }
                tv.setVisibility(GONE);
                if (!hiddenPanelLabels.contains(tv)) hiddenPanelLabels.add(tv);
                if (panelTabOf(tv) == 3) alignStoryAvatar(tv);
            } else if (tv.getVisibility() == GONE
                    && hiddenPanelLabels.contains(tv)
                    && panelTabOf(tv) == 3) {
                // Label already hidden by an earlier pass: TikTok may
                // have re-raised the story avatar since, keep aligning.
                alignStoryAvatar(tv);
            }
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                panelLabelsWalk(group.getChildAt(i));
            }
        }
    }

    private boolean isPanelLabel(TextView tv) {
        String cur = tv.getText() == null ? "" : tv.getText().toString();
        if (cur.length() == 0) return false;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return false;
        float[] box = boxOf(tv);
        if (!(box[1] > h * 0.8f)) return false;
        String stored = renamedOriginals.get(tv);
        int tab = tabIndexOf(cur);
        if (tab < 0 && stored != null) tab = tabIndexOf(stored);
        if (tab >= 0 && tab < 4) return true;
        for (int t = 0; t < 4; t++) {
            if (cur.equals(cfg.tabNames[t])) return true;
        }
        return false;
    }

    /** Nearest ImageView above the label within its parent subtree — the
     *  tab's icon. Used both to center it when labels hide and to swap the
     *  Profile icon for the user's avatar. */
    private View findTabIcon(TextView tv) {
        android.view.ViewParent parent = tv.getParent();
        if (!(parent instanceof ViewGroup)) return null;
        if (tv.getVisibility() == VISIBLE) {
            float[] lb = boxOf(tv);
            View[] best = new View[1];
            float[] bestBottom = new float[]{Float.NEGATIVE_INFINITY};
            searchTabIcon((ViewGroup) parent, lb, best, bestBottom, 0);
            if (best[0] != null) return best[0];
        }
        // Hidden (GONE) label has no box: search the label's cell subtree
        // (climbing a few ancestors) for its largest image-like view.
        View node = tv;
        for (int depth = 0; depth < 4; depth++) {
            android.view.ViewParent p = node.getParent();
            if (!(p instanceof ViewGroup)) return null;
            View found = largestImageIn((ViewGroup) p, 0);
            if (found != null) return found;
            node = (View) p;
        }
        return null;
    }

    private View largestImageIn(ViewGroup group, int depth) {
        if (depth > 3) return null;
        View best = null;
        float bestArea = 0f;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if ((child instanceof android.widget.ImageView
                    || child.getClass().getName().contains("Drawee"))
                    && child.getWidth() > 0 && child.getHeight() > 0) {
                float area = child.getWidth() * (float) child.getHeight();
                if (area > bestArea) {
                    bestArea = area;
                    best = child;
                }
            }
            if (child instanceof ViewGroup) {
                View sub = largestImageIn((ViewGroup) child, depth + 1);
                if (sub != null) {
                    float area = sub.getWidth() * (float) sub.getHeight();
                    if (area > bestArea) {
                        bestArea = area;
                        best = sub;
                    }
                }
            }
        }
        return best;
    }

    private void searchTabIcon(ViewGroup group, float[] lb, View[] best,
                               float[] bestBottom, int depth) {
        if (depth > 3) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof android.widget.ImageView
                    && child.getWidth() > 0 && child.getHeight() > 0) {
                float[] b = boxOf(child);
                if (b[3] <= lb[1] + density() * 6f && b[3] > bestBottom[0]
                        && b[2] > lb[0] && b[0] < lb[2]) {
                    bestBottom[0] = b[3];
                    best[0] = child;
                }
            }
            if (child instanceof ViewGroup) {
                searchTabIcon((ViewGroup) child, lb, best, bestBottom, depth + 1);
            }
        }
    }

    /** Replace the Profile tab icon with the user's own avatar, captured
     *  from their own profile header (the Edit profile button marks that
     *  screen). Original drawable/scale restored when toggled off. */
    private void applyMyAvatarPass(View root) {
        if (!cfg.myAvatarTab) {
            for (int i = myAvatarIcons.size() - 1; i >= 0; i--) {
                try {
                    android.widget.ImageView iv =
                            (android.widget.ImageView) myAvatarIcons.get(i);
                    iv.setImageDrawable(myAvatarDrawables.get(i));
                    iv.setScaleType(myAvatarScales.get(i));
                    iv.setRotation(0f);
                } catch (Throwable ignored) {
                }
            }
            myAvatarIcons.clear();
            myAvatarDrawables.clear();
            myAvatarScales.clear();
            profileLabelIcons.clear();
            wasOwnProfile = false;
            return;
        }
        // Recapture on every entry to the own profile (avatar/account
        // may have changed) and refresh at most every 2 minutes while
        // staying there; the shaped bitmap is regenerated when the
        // source or the shape setting changes.
        boolean onOwn = containsOwnProfileMark(root);
        long now = System.currentTimeMillis();
        boolean stale = Plugin.ownAvatarBitmap == null
                || now - Plugin.ownAvatarCapturedAt > 120000;
        if (onOwn && (!wasOwnProfile || stale)) {
            long before = Plugin.ownAvatarCapturedAt;
            captureOwnAvatar(root);
            // Latch "visited" only when this attempt actually refreshed
            // the bitmap; a failed attempt (image still loading, old
            // bitmap still around) retries on the next pass.
            wasOwnProfile = Plugin.ownAvatarCapturedAt > before;
        } else {
            wasOwnProfile = onOwn;
        }
        Bitmap bmp = shapedAvatarBitmap();
        if (bmp == null) return;
        myAvatarWalk(root, bmp);
    }

    /** TikTok swaps the tab icon drawable on selection changes (often
     *  without a layout pass), so keep re-asserting our bitmap on the
     *  recorded icon views every frame — cheap (one or two views). */
    private void reapplyMyAvatar() {
        if (!cfg.myAvatarTab || myAvatarIcons.isEmpty()) {
            return;
        }
        Bitmap bmp = shapedAvatarBitmap();
        if (bmp == null) return;
        try {
            for (int i = 0; i < myAvatarIcons.size(); i++) {
                android.widget.ImageView iv =
                        (android.widget.ImageView) myAvatarIcons.get(i);
                android.graphics.drawable.Drawable d = iv.getDrawable();
                boolean ours = d instanceof android.graphics.drawable.BitmapDrawable
                        && ((android.graphics.drawable.BitmapDrawable) d)
                                .getBitmap() == bmp;
                if (!ours) {
                    iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    iv.setImageBitmap(bmp);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** The tab avatar bitmap: the captured square picture as-is
     *  (shape choice removed in 0.7.32 — square and static only). */
    private Bitmap shapedAvatarBitmap() {
        return Plugin.ownAvatarBitmap;
    }

    private void myAvatarWalk(View view, Bitmap bmp) {
        if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (isProfileTabLabel(tv)) {
                View icon = profileLabelIcons.get(tv);
                if (icon == null) {
                    icon = findTabIcon(tv);
                    if (icon != null) profileLabelIcons.put(tv, icon);
                }
                if (icon == null && !avatarIconMissLogged) {
                    avatarIconMissLogged = true;
                    Plugin.diagLog(Plugin.SCREENLOG_WARN,
                            "снег: иконка профиля не найдена для аватарки");
                }
                if (icon instanceof android.widget.ImageView) {
                    android.widget.ImageView iv = (android.widget.ImageView) icon;
                    if (!myAvatarIcons.contains(iv)) {
                        myAvatarIcons.add(iv);
                        myAvatarDrawables.add(iv.getDrawable());
                        myAvatarScales.add(iv.getScaleType());
                        if (!avatarReplacedLogged) {
                            avatarReplacedLogged = true;
                            Plugin.diagLog(Plugin.SCREENLOG_INFO,
                                    "снег: иконка профиля заменена аватаркой");
                        }
                    }
                    iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    iv.setImageBitmap(bmp);
                    iv.setRotation(0f);
                }
            }
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                myAvatarWalk(group.getChildAt(i), bmp);
            }
        }
    }

    private boolean isProfileTabLabel(TextView tv) {
        String cur = tv.getText() == null ? "" : tv.getText().toString();
        if (cur.length() == 0) return false;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return false;
        if (tv.getVisibility() == VISIBLE) {
            float[] box = boxOf(tv);
            if (!(box[1] > h * 0.8f)) return false;
        }
        String stored = renamedOriginals.get(tv);
        int tab = tabIndexOf(cur);
        if (tab < 0 && stored != null) tab = tabIndexOf(stored);
        if (tab == 3) return true;
        return cur.equals(cfg.tabNames[3]);
    }

    /** Snapshot the own-profile header avatar (192px square) into
     *  Plugin.ownAvatarBitmap. Only fires on the user's own profile
     *  screen (Edit profile mark); the largest square-ish ImageView in
     *  the top half is the header avatar. */
    private void captureOwnAvatar(View root) {
        try {
            if (!containsOwnProfileMark(root)) {
                if (!avatarMarkMissLogged) {
                    avatarMarkMissLogged = true;
                    Plugin.diagLog(Plugin.SCREENLOG_WARN,
                            "снег: свой профиль не опознан для аватарки");
                }
                return;
            }
            float d = density();
            float h = getHeight();
            float scrW = getWidth();
            ArrayList<View> cands = new ArrayList<View>();
            // Current header layout puts the avatar top-right; fall back to
            // anywhere in the top strip if nothing matches there.
            collectHeaderCandidates(root, d, h, scrW * 0.45f, cands, 0);
            if (cands.isEmpty()) {
                collectHeaderCandidates(root, d, h, -1f, cands, 0);
            }
            if (cands.isEmpty()) {
                if (!avatarViewMissLogged) {
                    avatarViewMissLogged = true;
                    Plugin.diagLog(Plugin.SCREENLOG_ERROR,
                            "снег: аватарка в заголовке профиля не найдена");
                }
                return;
            }
            // Largest first; draw each candidate and keep the most
            // photo-like (opaque + colourful). Flat placeholders and
            // transparent frames score near zero, so capture retries on
            // a later pass until the real avatar image has loaded.
            for (int i = 0; i < cands.size(); i++) {
                for (int j = i + 1; j < cands.size(); j++) {
                    View a = cands.get(i);
                    View b = cands.get(j);
                    if (b.getWidth() * b.getHeight()
                            > a.getWidth() * a.getHeight()) {
                        cands.set(i, b);
                        cands.set(j, a);
                    }
                }
            }
            // Pick the SMALLEST photo-like candidate: the inner avatar
            // picture itself, not its decorative frame container (which
            // would bake the wavy border into every shape, square too).
            Bitmap bestBmp = null;
            int bestArea = Integer.MAX_VALUE;
            int tried = Math.min(12, cands.size());
            for (int i = 0; i < tried; i++) {
                View cand = cands.get(i);
                Bitmap bmp = drawSquare192(cand);
                if (bmp == null) continue;
                float score = bitmapPhotoScore(bmp);
                int area = cand.getWidth() * cand.getHeight();
                if (score > 0.22f && area < bestArea) {
                    if (bestBmp != null) bestBmp.recycle();
                    bestBmp = bmp;
                    bestArea = area;
                } else {
                    bmp.recycle();
                }
            }
            if (bestBmp == null) return;
            // Old bitmap intentionally not recycled: other SnowView
            // instances may still hold it in their shaped caches.
            Plugin.ownAvatarBitmap = bestBmp;
            Plugin.ownAvatarCapturedAt = System.currentTimeMillis();
            Plugin.diagLog(Plugin.SCREENLOG_INFO, "снег: аватарка захвачена");
        } catch (Throwable ignored) {
        }
    }

    /** True when the view's box actually intersects the screen.
     *  Retained pager fragments (visited profiles) stay "shown" with
     *  alpha 1 but translated off-screen — classification walks must
     *  not count their marks/stats/titles. */
    private boolean onScreenOf(View view) {
        try {
            float[] b = boxOf(view);
            return b[2] > b[0] && b[3] > b[1]
                    && b[0] >= -4f && b[1] >= -4f
                    && b[0] < getWidth() && b[1] < getHeight();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean containsOwnProfileMark(View view) {
        // Only VISIBLE views count: MainActivity keeps sibling tab
        // fragments in the tree, and a hidden own-profile fragment must
        // not mark the feed as "on own profile" — that recaptured a
        // feed author's avatar into the tab icon (fixed in 0.7.33).
        if (view == null || view.getVisibility() != VISIBLE
                || !view.isShown() || view.getAlpha() < 0.25f) {
            return false;
        }
        // The new profile header has no Edit text button — the pencil icon
        // carries "Edit profile" as its content description instead.
        CharSequence cd = view.getContentDescription();
        if (cd != null) {
            String d = cd.toString();
            if (("Edit profile".equalsIgnoreCase(d)
                    || "Редактировать профиль".equalsIgnoreCase(d)
                    || "Редагувати профіль".equalsIgnoreCase(d))
                    && onScreenOf(view)) {
                return true;
            }
        }
        if (view instanceof TextView) {
            String t = ((TextView) view).getText() == null ? ""
                    : ((TextView) view).getText().toString();
            // TikTok Studio entry only exists on the owner's own profile.
            return onScreenOf(view) && ("Edit profile".equals(t)
                    || "Редактировать профиль".equals(t)
                    || "Редагувати профіль".equals(t)
                    || "TikTok Studio".equals(t));
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (containsOwnProfileMark(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void collectHeaderCandidates(View view, float d, float h,
                                         float minX, ArrayList<View> out,
                                         int depth) {
        if (depth > 40 || view == null) return;
        if (view.getVisibility() != VISIBLE || !view.isShown()) return;
        boolean imageLike = view instanceof android.widget.ImageView
                || view.getClass().getName().contains("Drawee");
        if (imageLike && view.getWidth() > 0) {
            float[] b = boxOf(view);
            float bw = b[2] - b[0];
            float bh = b[3] - b[1];
            if (b[1] >= 0f && b[1] < h * 0.30f && b[3] < h * 0.38f
                    && b[0] > minX
                    && bw > d * 35f && bw < d * 170f
                    && bh > d * 35f && bh < d * 170f
                    && bw / bh > 0.55f && bw / bh < 1.8f) {
                out.add(view);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                collectHeaderCandidates(g.getChildAt(i), d, h, minX, out, depth + 1);
            }
        }
    }

    private Bitmap drawSquare192(View v) {
        try {
            int w = v.getWidth();
            int hh = v.getHeight();
            if (w <= 0 || hh <= 0) return null;
            Bitmap src = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(src);
            v.draw(c);
            int size = Math.min(w, hh);
            Bitmap cropped = Bitmap.createBitmap(src, (w - size) / 2,
                    (hh - size) / 2, size, size);
            if (cropped != src) src.recycle();
            Bitmap scaled = Bitmap.createScaledBitmap(cropped, 192, 192, true);
            if (scaled != cropped) cropped.recycle();
            return scaled;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Photo-likeness: opaque coverage times colour variance. A loaded
     *  photo scores high; a flat grey placeholder or a mostly
     *  transparent frame scores near zero. */
    private float bitmapPhotoScore(Bitmap bmp) {
        try {
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            if (w <= 0 || h <= 0) return 0f;
            long n = 0;
            long opaque = 0;
            double sum = 0;
            double sumSq = 0;
            for (int y = 0; y < h; y += 3) {
                for (int x = 0; x < w; x += 3) {
                    int px = bmp.getPixel(x, y);
                    n++;
                    if (Color.alpha(px) > 200) {
                        opaque++;
                        int gray = (Color.red(px) + Color.green(px)
                                + Color.blue(px)) / 3;
                        sum += gray;
                        sumSq += (double) gray * gray;
                    }
                }
            }
            if (opaque < 20 || n == 0) return 0f;
            double mean = sum / opaque;
            double var = sumSq / opaque - mean * mean;
            double sd = Math.sqrt(Math.max(0, var));
            double frac = opaque / (double) n;
            return (float) (frac * Math.min(1.0, sd / 38.0));
        } catch (Throwable ignored) {
            return 0f;
        }
    }

    /** Small "+" under the top-right search icon (shown only with the
     *  big create button hidden): tapping it clicks the native create
     *  button, opening video creation. */
    private void applySearchPlusPass(View root) {
        searchIconView = null;
        if (!cfg.hideCreate || !cfg.searchPlus) return;
        try {
            searchIconView = findSearchIcon(root);
        } catch (Throwable ignored) {
        }
    }

    private View findSearchIcon(View view) {
        if (view == null || view.getVisibility() != VISIBLE
                || !view.isShown()) {
            return null;
        }
        CharSequence cd = view.getContentDescription();
        if (cd != null) {
            String s = cd.toString();
            if ("Search".equalsIgnoreCase(s) || "Поиск".equals(s)
                    || "Пошук".equals(s)) {
                float w = getWidth();
                float h = getHeight();
                if (w > 0 && h > 0) {
                    float[] b = boxOf(view);
                    float cx = (b[0] + b[2]) / 2f;
                    if (b[1] < h * 0.18f && cx > w * 0.7f
                            && b[2] > b[0] && b[3] > b[1]) {
                        return view;
                    }
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findSearchIcon(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private float[] searchPlusBox() {
        if (searchIconView == null) return null;
        float[] box = boxOf(searchIconView);
        if (box[2] <= box[0] || box[3] <= box[1]) return null;
        float d = density();
        float diam = Math.min(box[2] - box[0], box[3] - box[1]) * 0.8f;
        diam = Math.max(d * 14f, Math.min(diam, d * 24f));
        float cx = (box[0] + box[2]) / 2f;
        float cy = box[3] + d * 5f + diam / 2f;
        return new float[]{cx, cy, diam};
    }

    private boolean tapHitsSearchPlus(MotionEvent event) {
        try {
            float[] plus = searchPlusBox();
            if (plus == null) return false;
            float[] xy = eventViewXy(event);
            if (xy == null) return false;
            float hit = Math.max(plus[2], density() * 44f) * 0.5f;
            float dx = xy[0] - plus[0];
            float dy = xy[1] - plus[1];
            return dx * dx + dy * dy <= hit * hit;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void startCreate() {
        try {
            View target = createBtnView;
            if (target != null && !target.isAttachedToWindow()) {
                // Stale capture from a rebuilt bottom bar: re-find it now.
                try {
                    applyTweaks(getRootView(), getHeight());
                } catch (Throwable ignored) {
                }
                target = createBtnView;
            }
            for (int depth = 0; depth < 4 && target != null; depth++) {
                if (target.isClickable() && target.performClick()) return;
                android.view.ViewParent parent = target.getParent();
                target = parent instanceof View ? (View) parent : null;
            }
            if (createBtnView != null) createBtnView.performClick();
        } catch (Throwable ignored) {
        }
    }

    private void drawSearchPlus(Canvas canvas) {
        if (!cfg.hideCreate || !cfg.searchPlus) return;
        try {
            float[] plus = searchPlusBox();
            if (plus == null) return;
            float cx = plus[0];
            float cy = plus[1];
            float radius = plus[2] / 2f;
            float arm = radius * 0.55f;
            float d = density();
            paint.setColorFilter(null);
            // Ringed plus (like a small round create badge): white
            // ring + plus, no fill.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(1.2f, d * 1.5f));
            paint.setColor(0xFF000000);
            paint.setAlpha(120);
            float sy = cy + d * 0.7f;
            canvas.drawCircle(cx, sy, radius, paint);
            canvas.drawLine(cx - arm, sy, cx + arm, sy, paint);
            canvas.drawLine(cx, sy - arm, cx, sy + arm, paint);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(240);
            canvas.drawCircle(cx, cy, radius, paint);
            paint.setStrokeWidth(Math.max(1.2f, d * 1.9f));
            canvas.drawLine(cx - arm, cy, cx + arm, cy, paint);
            canvas.drawLine(cx, cy - arm, cx, cy + arm, paint);
            paint.setAlpha(255);
        } catch (Throwable ignored) {
        }
    }

    private boolean weatherSuppressed() {
        return cfg.snowOn && cfg.snowAction == 1 && Plugin.snowDisabled;
    }

    private boolean allParticlesSuppressed() {
        return cfg.snowOn && cfg.snowAction == 2 && Plugin.snowDisabled;
    }

    /** Locate the top-left eye icon (own-profile mark search style:
     *  content description or resource name mentioning "eye", top-left
     *  zone, shown views only). Null is fine — drawing falls back to a
     *  fixed spot on MainActivity. */
    private void applySnowflakePass(View root) {
        eyeView = null;
        if (!cfg.snowOn) {
            snowFeedOk = false;
            snowNonFeedStreak = 0;
            snowBoxCache = null;
            snowCommentsOpen = false;
            return;
        }
        try {
            // Comments panel open over the feed: clear instantly (no
            // grace/streak linger) — the panel header is a hard sign.
            // The header search itself has no visibility checks and
            // finds the retained (closed, off-screen) panel forever,
            // so require it shown, opaque enough and on screen.
            View commentsHeader = findCommentsHeaderCached(root);
            if (commentsHeader != null
                    && commentsHeader.getVisibility() == VISIBLE
                    && commentsHeader.isShown()
                    && commentsHeader.getAlpha() >= 0.25f
                    && onScreenOf(commentsHeader)) {
                snowCommentsOpen = true;
                snowFeedOk = false;
                snowNonFeedStreak = 0;
                snowBoxCache = null;
                return;
            }
            snowCommentsOpen = false;
            // Feed-only: search screens have a query field on top, and
            // the same eye slot exists on Profile/Friends/Inbox — those
            // screens are recognized by their own marks (own-profile
            // marks, profile stats row, other-tab titles). A single
            // non-feed classification during a swipe transition is
            // treated as transient (streak hysteresis): only two in a
            // row clear the cached box, so mid-flip misreads cannot
            // blink the button out.
            boolean feed = !hasTopSearchField(root)
                    && !containsOwnProfileMark(root)
                    && !hasOtherTabTitle(root) && !hasProfileStats(root);
            if (feed) {
                snowFeedOk = true;
                snowNonFeedStreak = 0;
                eyeView = findEyeIcon(root);
            } else if (++snowNonFeedStreak >= 2) {
                snowFeedOk = false;
                snowBoxCache = null;
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean hasTopSearchField(View view) {
        if (view == null || view.getVisibility() != VISIBLE
                || !view.isShown() || view.getAlpha() < 0.25f) {
            return false;
        }
        if (view instanceof android.widget.EditText) {
            float h = getHeight();
            if (h > 0 && boxOf(view)[1] < h * 0.25f && onScreenOf(view)) {
                return true;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasTopSearchField(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private boolean hasOtherTabTitle(View view) {
        if (view == null || view.getVisibility() != VISIBLE
                || !view.isShown() || view.getAlpha() < 0.25f) {
            return false;
        }
        if (view instanceof TextView) {
            String t = ((TextView) view).getText() == null ? ""
                    : ((TextView) view).getText().toString().trim();
            boolean title = "Friends".equals(t) || "Друзья".equals(t)
                    || "Друзі".equals(t) || "Inbox".equals(t)
                    || "Входящие".equals(t) || "Вхідні".equals(t);
            float h = getHeight();
            if (title && h > 0 && boxOf(view)[1] < h * 0.18f
                    && onScreenOf(view)) {
                return true;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasOtherTabTitle(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private boolean hasProfileStats(View root) {
        int[] hits = new int[1];
        collectProfileStats(root, hits);
        return hits[0] >= 2;
    }

    private void collectProfileStats(View view, int[] hits) {
        if (view == null || view.getVisibility() != VISIBLE
                || !view.isShown() || view.getAlpha() < 0.25f
                || hits[0] >= 2) {
            return;
        }
        if (view instanceof TextView) {
            String t = ((TextView) view).getText() == null ? ""
                    : ((TextView) view).getText().toString().trim();
            float h = getHeight();
            if (h > 0 && boxOf(view)[1] < h * 0.45f && onScreenOf(view)
                    && ("Following".equals(t) || "Followers".equals(t)
                    || "Follower".equals(t)
                    || "Подписки".equals(t) || "Подписчики".equals(t)
                    || "Подписчик".equals(t)
                    || "Підписки".equals(t) || "Підписники".equals(t))) {
                hits[0]++;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                collectProfileStats(g.getChildAt(i), hits);
                if (hits[0] >= 2) return;
            }
        }
    }

    private View findEyeIcon(View view) {
        if (view == null || view.getVisibility() != VISIBLE
                || !view.isShown() || view.getAlpha() < 0.25f) {
            return null;
        }
        boolean eyed = false;
        CharSequence cd = view.getContentDescription();
        if (cd != null) {
            // The eye is TikTok's dimming toggle ("Dimming off. Tap to
            // turn on" / RU/UK Затемнение…), not an "eye" label.
            String s = cd.toString().toLowerCase(java.util.Locale.ROOT);
            eyed = s.contains("dimming") || s.contains("затемн")
                    || s.contains("eye") || s.contains("глаз")
                    || s.contains("око") || s.contains("live");
        }
        if (!eyed && view instanceof TextView) {
            CharSequence cs = ((TextView) view).getText();
            if (cs != null && "LIVE".equalsIgnoreCase(cs.toString().trim())) {
                eyed = true;
            }
        }
        if (!eyed && view instanceof android.widget.ImageView) {
            // LIVE badge in the same slot: a plain ImageView hugging the
            // top-left corner (no text/cd), unlike the indented pencil.
            float w0 = getWidth();
            float h0 = getHeight();
            if (w0 > 0 && h0 > 0) {
                float[] b0 = boxOf(view);
                float bw0 = b0[2] - b0[0];
                float bh0 = b0[3] - b0[1];
                float d0 = density();
                if (b0[0] < d0 * 12f && b0[1] < h0 * 0.11f
                        && bw0 > d0 * 18f && bw0 < d0 * 64f
                        && bh0 > d0 * 18f && bh0 < d0 * 64f) {
                    eyed = true;
                }
            }
        }
        if (!eyed && view.getId() != View.NO_ID) {
            try {
                String entry = view.getResources()
                        .getResourceEntryName(view.getId())
                        .toLowerCase(java.util.Locale.ROOT);
                eyed = entry.contains("eye");
            } catch (Throwable ignored) {
            }
        }
        if (eyed) {
            float w = getWidth();
            float h = getHeight();
            if (w > 0 && h > 0) {
                float[] b = boxOf(view);
                float cx = (b[0] + b[2]) / 2f;
                if (b[1] < h * 0.11f && cx < w * 0.3f && b[0] >= -4f
                        && b[2] > b[0] && b[3] > b[1]) {
                    return view;
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findEyeIcon(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private float[] snowflakeBox() {
        if (snowCommentsOpen) return null;
        float[] fresh = computeSnowflakeBox();
        if (fresh != null) {
            snowBoxCache = fresh;
            snowBoxAt = System.currentTimeMillis();
            return fresh;
        }
        // Transient misses while flipping feed videos (eye fades or
        // the player box leaves the screen mid-scroll): reuse the
        // last good box briefly, but only while the screen still
        // classifies as feed — other tabs clear the cache in the pass.
        // The cached eye view can also go stale when TikTok rebuilds
        // the top bar (photo posts, flips): re-find it on demand,
        // throttled, instead of waiting for the next layout pass.
        long nowMs = System.currentTimeMillis();
        if (snowFeedOk && nowMs - lastEyeSearchAt > 300) {
            lastEyeSearchAt = nowMs;
            try {
                View found = findEyeIcon(getRootView());
                if (found != null) {
                    eyeView = found;
                    fresh = computeSnowflakeBox();
                    if (fresh != null) {
                        snowBoxCache = fresh;
                        snowBoxAt = nowMs;
                        return fresh;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (snowFeedOk && snowBoxCache != null
                && nowMs - snowBoxAt < 2500) {
            return snowBoxCache;
        }
        return null;
    }

    private float[] computeSnowflakeBox() {
        // Only where the eye itself is (feed): no fixed fallback, so the
        // button never hangs over Friends/Inbox/Profile screens.
        if (eyeView == null) return null;
        // The cached eye may belong to a now-hidden feed fragment
        // (tab switches do not always re-run the layout pass): only
        // draw while the eye itself is shown and on screen.
        if (eyeView.getVisibility() != VISIBLE || !eyeView.isShown()
                || eyeView.getAlpha() < 0.25f) {
            return null;
        }
        float[] b = boxOf(eyeView);
        if (b[2] <= b[0] || b[3] <= b[1]) return null;
        if (b[0] < -4f || b[1] < -4f
                || b[0] > getWidth() || b[1] > getHeight()) {
            return null;
        }
        float d = density();
        float bwS = b[2] - b[0];
        float bhS = b[3] - b[1];
        float size = Math.min(bwS * 0.52f, d * 26f);
        size = Math.max(size, Math.min(bwS, bhS) * 0.4f);
        float cx = (b[0] + b[2]) / 2f;
        float cy = b[3] + d * 2f + size / 2f;
        return new float[]{cx, cy, size};
    }

    private boolean tapHitsSnowflake(MotionEvent event) {
        try {
            float[] box = snowflakeBox();
            if (box == null) return false;
            float[] xy = eventViewXy(event);
            if (xy == null) return false;
            float hit = Math.max(box[2], density() * 44f) * 0.5f;
            float dx = xy[0] - box[0];
            float dy = xy[1] - box[1];
            return dx * dx + dy * dy <= hit * hit;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void drawSnowflakeBtn(Canvas canvas) {
        if (!cfg.snowOn) return;
        try {
            float[] box = snowflakeBox();
            if (box == null) return;
            float cx = box[0];
            float cy = box[1];
            float r = box[2] / 2f;
            float d = density();
            boolean crossed = Plugin.snowDisabled && cfg.snowAction != 0;
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(1.2f, r * 0.18f));
            paint.setColor(0xFF000000);
            paint.setAlpha(55);
            drawSnowShape(canvas, cx, cy + d * 0.4f, r);
            if (crossed) drawSnowSlash(canvas, cx, cy + d * 0.4f, r);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(240);
            drawSnowShape(canvas, cx, cy, r);
            if (crossed) drawSnowSlash(canvas, cx, cy, r);
            paint.setAlpha(255);
        } catch (Throwable ignored) {
        }
    }

    private void drawSnowShape(Canvas canvas, float cx, float cy, float r) {
        for (int k = 0; k < 6; k++) {
            double ang = Math.toRadians(-90 + k * 60);
            float dx = (float) Math.cos(ang);
            float dy = (float) Math.sin(ang);
            canvas.drawLine(cx, cy, cx + dx * r, cy + dy * r, paint);
            float bx = cx + dx * r * 0.55f;
            float by = cy + dy * r * 0.55f;
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                double bang = ang + sgn * Math.toRadians(50);
                float bl = r * 0.48f;
                canvas.drawLine(bx, by,
                        bx + (float) Math.cos(bang) * bl,
                        by + (float) Math.sin(bang) * bl, paint);
            }
        }
    }

    private void drawSnowSlash(Canvas canvas, float cx, float cy, float r) {
        float w = paint.getStrokeWidth();
        paint.setStrokeWidth(Math.max(1.2f, r * 0.18f));
        canvas.drawLine(cx - r * 0.95f, cy - r * 0.95f,
                cx + r * 0.95f, cy + r * 0.95f, paint);
        paint.setStrokeWidth(w);
    }

    /** Hide the whole Friends (Music) tab cell on the bottom panel, icon included:
     *  climb from the label to the small tab container. Restores when toggled off. */
    private void applyFriendsPass(View view) {
        if (!cfg.hideFriends) {
            for (int i = hiddenFriends.size() - 1; i >= 0; i--) {
                View v = hiddenFriends.get(i);
                if (v != null) {
                    try {
                        if (v.getVisibility() == GONE) v.setVisibility(VISIBLE);
                    } catch (Throwable ignored) {
                    }
                }
            }
            hiddenFriends.clear();
            return;
        }
        friendsWalk(view);
    }

    private void friendsWalk(View view) {
        if (view instanceof TextView) {
            TextView tv = (TextView) view;
            if (tv.getVisibility() == VISIBLE && isFriendsTab(tv)) {
                View cell = friendsCellOf(tv);
                if (cell.getVisibility() == VISIBLE) {
                    cell.setVisibility(GONE);
                    if (!hiddenFriends.contains(cell)) hiddenFriends.add(cell);
                }
            }
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                friendsWalk(group.getChildAt(i));
            }
        }
    }

    private View friendsCellOf(TextView tv) {
        float w = getWidth();
        float h = getHeight();
        View best = tv;
        View node = tv;
        for (int depth = 0; depth < 4; depth++) {
            android.view.ViewParent parent = node.getParent();
            if (!(parent instanceof View)) break;
            View p = (View) parent;
            float[] box = boxOf(p);
            if (w > 0 && h > 0 && ((box[2] - box[0]) > w * 0.34f || (box[3] - box[1]) > h * 0.14f)) {
                break;
            }
            best = p;
            node = p;
        }
        return best;
    }

    private boolean isFriendsTab(TextView tv) {
        String cur = tv.getText() == null ? "" : tv.getText().toString();
        CharSequence cdSeq = tv.getContentDescription();
        String cd = cdSeq == null ? "" : cdSeq.toString();
        if (cur.length() == 0 && cd.length() == 0) return false;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return false;
        float[] box = boxOf(tv);
        if (!(box[1] > h * 0.8f)) return false;
        String stored = renamedOriginals.get(tv);
        int tab = tabIndexOf(cur);
        if (tab < 0 && stored != null) tab = tabIndexOf(stored);
        if (tab == 1) return true;
        if (cur.equals(cfg.tabNames[1])) return true;
        // MargyT replaces the Friends tab with Music there.
        return isFriendsWord(cur) || isFriendsWord(cd);
    }

    private static boolean isFriendsWord(String s) {
        String t = s.trim();
        return t.equalsIgnoreCase("Music") || t.equals("Музыка") || t.equals("Музика")
                || t.equalsIgnoreCase("Friends");
    }

    // Transparent comments: fade the comments panel's own background (the
    // sheet node above the "N comments" header), remembering the original
    // drawable. Hunger for layers: if something still looks opaque, the
    // window scrim behind the panel is the remaining suspect.
    private View commentsPanelView;
    private Drawable commentsPanelBg;

    private void applyCommentsPass(View root) {
        View header = cfg.transparentComments
                ? findCommentsHeaderCached(root) : null;
        boolean open = header != null;
        // Keep-video-full pinning/capture lives in tickKeepVideoPin
        // (every pre-draw); here only the toggle-off restore remains.
        if (!cfg.keepVideoFull) {
            restoreVideoBaseline();
        }
        if (!cfg.transparentComments) {
            restoreCommentsPanel();
            return;
        }
        if (!open) {
            restoreCommentsPanel();
            return;
        }
        View panel = commentsPanelOf(header);
        if (panel == null) {
            restoreCommentsPanel();
            return;
        }
        int alpha = Math.max(0, Math.min(255, cfg.commentsAlpha * 255 / 100));
        try {
            if (panel != commentsPanelView) {
                restoreCommentsPanel();
                Drawable bg = panel.getBackground();
                if (bg == null) return;
                commentsPanelView = panel;
                commentsPanelBg = bg;
                Drawable mutated = bg.mutate();
                panel.setBackground(mutated);
                mutated.setAlpha(alpha);
            } else if (panel.getBackground() != null) {
                panel.getBackground().setAlpha(alpha);
            }
        } catch (Throwable ignored) {
        }
    }

    private View commentsPanelOf(View header) {
        float w = getWidth();
        View node = header;
        for (int depth = 0; depth < 8; depth++) {
            android.view.ViewParent parent = node.getParent();
            if (!(parent instanceof View)) return null;
            View p = (View) parent;
            try {
                if (p.getBackground() != null && (w <= 0 || p.getWidth() >= w * 0.9f)) return p;
            } catch (Throwable ignored) {
            }
            node = p;
        }
        return null;
    }

    private void restoreCommentsPanel() {
        try {
            if (commentsPanelView != null && commentsPanelBg != null) {
                commentsPanelView.setBackground(commentsPanelBg);
            }
        } catch (Throwable ignored) {
        }
        commentsPanelView = null;
        commentsPanelBg = null;
    }

    // TikTok shrinks AND lifts the video while comments are open (photo posts
    // stay full-bleed, hence transparency looked perfect there). Keep-video-full
    // pins the whole player-to-surface chain (up to video_visible_area_container)
    // back to the transforms captured while comments were closed, so the video
    // does not move or resize at all; restored when the toggle goes off.
    private static final class PinnedView {
        final View view;
        final float sx;
        final float sy;
        final float tx;
        final float ty;

        PinnedView(View view, float sx, float sy, float tx, float ty) {
            this.view = view;
            this.sx = sx;
            this.sy = sy;
            this.tx = tx;
            this.ty = ty;
        }
    }

    private final ArrayList<PinnedView> videoBaseline = new ArrayList<PinnedView>();
    private View videoBaselineLeaf;
    private long keepLastOpenAt;
    private long keepClosedSince;
    private long keepHeaderSearchAt;
    private long keepFallbackAt;
    private boolean keepPinWasActive;

    // Open = the (cached) comments header is actually shown. The raw
    // header search also matches the retained closed panel, so never
    // treat "found in tree" as open. Fresh searches are throttled:
    // 200 ms until a header instance was ever found, 600 ms after.
    private boolean commentsOpenNow(View root, boolean forceSearch) {
        long now = SystemClock.uptimeMillis();
        View h = cachedHeader;
        if (h != null) {
            try {
                if (h.isAttachedToWindow() && h.isShown()
                        && h.getVisibility() == VISIBLE) return true;
            } catch (Throwable ignored) {
            }
            if (!forceSearch && now - keepHeaderSearchAt < 600) return false;
        } else if (!forceSearch && now - keepHeaderSearchAt < 200) {
            return false;
        }
        keepHeaderSearchAt = now;
        View found;
        try {
            found = findCommentsHeaderCached(root);
        } catch (Throwable ignored) {
            return false;
        }
        if (found == null) return false;
        try {
            return found.isShown() && found.getVisibility() == VISIBLE;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // Runs on EVERY pre-draw (not only on layout-dirty passes): TikTok
    // animates the player shrink/lift with transforms only, which does
    // not fire OnGlobalLayout, so the old dirty-gated pin landed a
    // frame-to-seconds late and the video visibly jerked. Pinning the
    // cached baseline transforms here (a handful of setScale calls, no
    // tree walk while a baseline exists) overrides the animator in the
    // same frame it applies. The baseline is (re)captured only after
    // comments stayed closed for >1 s and the last open was >1.2 s ago,
    // so mid-animation transforms can never poison it. The pin window
    // extends 1.5 s past the last open sighting to cover both the
    // opening and closing animations seamlessly (baseline == the
    // closed-state transforms, which is where TikTok ends up anyway).
    private long keepCaptureAt;

    private void tickKeepVideoPin(View root) {
        if (root == null) return;
        if (!cfg.keepVideoFull) {
            if (keepPinWasActive) {
                keepPinWasActive = false;
                restoreVideoBaseline();
            }
            return;
        }
        try {
            long now = SystemClock.uptimeMillis();
            boolean openNow = commentsOpenNow(root, tweaksDirty);
            if (openNow) {
                keepLastOpenAt = now;
                keepClosedSince = 0;
            } else if (keepClosedSince == 0) {
                keepClosedSince = now;
            }
            if (!openNow && now - keepLastOpenAt > 1200
                    && now - keepClosedSince > 1000
                    && now - keepCaptureAt > 500) {
                // videoChain() walks the player tree; at most 2/s is
                // plenty for a closed-state baseline (0.8.9).
                keepCaptureAt = now;
                captureVideoBaseline(root);
            }
            boolean pinActive = openNow
                    || (keepLastOpenAt != 0 && now - keepLastOpenAt < 1500);
            if (pinActive) {
                keepPinWasActive = true;
                pinVideoBaseline(root);
            } else {
                keepPinWasActive = false;
            }
        } catch (Throwable ignored) {
        }
    }

    private ArrayList<View> videoChain(View root) {
        try {
            View player = findPlayer(root);
            if (player == null) return null;
            View content = findContentLeaf(player);
            View node = content != null ? content : player;
            ArrayList<View> chain = new ArrayList<View>();
            for (int depth = 0; depth < 12 && node != null; depth++) {
                chain.add(node);
                String entry = "";
                try {
                    if (node.getId() != View.NO_ID) {
                        entry = node.getResources().getResourceEntryName(node.getId());
                    }
                } catch (Throwable ignored) {
                }
                if ("video_visible_area_container".equals(entry)) break;
                android.view.ViewParent parent = node.getParent();
                node = parent instanceof View ? (View) parent : null;
            }
            return chain.isEmpty() ? null : chain;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void captureVideoBaseline(View root) {
        try {
            ArrayList<View> chain = videoChain(root);
            if (chain == null || chain.isEmpty()) return;
            View leaf = chain.get(0);
            if (leaf == videoBaselineLeaf && !videoBaseline.isEmpty()) return;
            videoBaselineLeaf = leaf;
            videoBaseline.clear();
            for (View v : chain) {
                videoBaseline.add(new PinnedView(v, v.getScaleX(), v.getScaleY(),
                        v.getTranslationX(), v.getTranslationY()));
            }
        } catch (Throwable ignored) {
        }
    }

    private void pinVideoBaseline(View root) {
        try {
            if (videoBaseline.isEmpty()) {
                long now = SystemClock.uptimeMillis();
                if (now - keepFallbackAt < 300) return;
                keepFallbackAt = now;
                ArrayList<View> chain = videoChain(root);
                if (chain != null) {
                    for (View v : chain) {
                        if (v.getScaleX() != 1f) v.setScaleX(1f);
                        if (v.getScaleY() != 1f) v.setScaleY(1f);
                    }
                }
                return;
            }
            for (PinnedView p : videoBaseline) {
                p.view.setScaleX(p.sx);
                p.view.setScaleY(p.sy);
                p.view.setTranslationX(p.tx);
                p.view.setTranslationY(p.ty);
            }
        } catch (Throwable ignored) {
        }
    }

    private void restoreVideoBaseline() {
        for (PinnedView p : videoBaseline) {
            try {
                p.view.setScaleX(p.sx);
                p.view.setScaleY(p.sy);
                p.view.setTranslationX(p.tx);
                p.view.setTranslationY(p.ty);
            } catch (Throwable ignored) {
            }
        }
        videoBaseline.clear();
        videoBaselineLeaf = null;
    }

    /** Typing burst: when the focused field gains a character, spark at the caret. */
    private void eraseCelebrate(float px, float py) {
        if (allParticlesSuppressed()) return;
        if (cfg.typingBurst) {
            spawnTyping(px, py);
            return;
        }
        checkDroneHit(px, py);
        spawnBurst(px, py, cfg.burstCount,
                cfg.burstSpeed / 100f * cfg.burstForce / 100f, 1.15f);
    }

    private void pollTyping() {
        try {
            Activity a = host.get();
            if (a == null || a.isFinishing()) return;
            View focused = a.getWindow().getDecorView().findFocus();
            if (!(focused instanceof EditText)) {
                lastTypeView = null;
                lastTypeLen = 0;
                return;
            }
            EditText et = (EditText) focused;
            int len = et.getText() == null ? 0 : et.getText().length();
            boolean grew = et == lastTypeView && len > lastTypeLen;
            boolean erased = cfg.eraseBurst && et == lastTypeView
                    && len < lastTypeLen;
            lastTypeView = et;
            lastTypeLen = len;
            if (erased) {
                // Burst at the caret (where the deletion happened),
                // same spot the typing spark uses.
                float[] box = boxOf(et);
                int sel = et.getSelectionEnd();
                if (sel < 0) sel = len;
                if (sel > len) sel = len;
                String before = et.getText().subSequence(0, sel).toString();
                float tw = et.getPaint().measureText(before);
                float cx = box[0] + et.getPaddingLeft() + tw - et.getScrollX();
                float cy = (box[1] + box[3]) / 2f;
                if (cx < box[0] + 4f) cx = box[0] + 4f;
                if (cx > box[2] - 4f) cx = box[2] - 4f;
                eraseCelebrate(cx, cy);
                return;
            }
            if (!grew || !cfg.typingBurst) return;
            float[] box = boxOf(et);
            int sel = et.getSelectionEnd();
            if (sel < 0) sel = len;
            if (sel > len) sel = len;
            String before = et.getText().subSequence(0, sel).toString();
            float tw = et.getPaint().measureText(before);
            float cx = box[0] + et.getPaddingLeft() + tw - et.getScrollX();
            float cy = (box[1] + box[3]) / 2f;
            if (cx < box[0] + 4f) cx = box[0] + 4f;
            if (cx > box[2] - 4f) cx = box[2] - 4f;
            spawnTyping(cx, cy);
        } catch (Throwable ignored) {
        }
    }

    /** Typing spark with its own effect/size/speed/count/colour, independent of burst settings. */
    private void spawnTyping(float px, float py) {
        if (allParticlesSuppressed()) return;
        checkDroneHit(px, py);
        int typingStart = bursts; // pool cursor before spawning (0.8.52)
        int savedColour = spawnColourChoice;
        int savedSize = cfg.burstSize;
        spawnColourChoice = cfg.typingColour;
        cfg.burstSize = cfg.typingSize;
        try {
            float sizeK = cfg.typingSize / 100f;
            if (cfg.typingEffect == 1) {
                spawnBolts(px, py, Math.max(1, cfg.typingCount / 2));
            } else if (cfg.typingEffect == 2) {
                spawnFog(px, py, cfg.typingCount, sizeK * 0.6f);
            } else if (cfg.typingEffect == 3) {
                spawnRing(px, py, 0.55f * sizeK);
            } else if (cfg.typingEffect == 4) {
                spawnExplosion(px, py, 0.5f * sizeK, Math.max(2, cfg.typingCount));
            } else if (cfg.typingEffect == 5) {
                boomDots.add(new float[]{px, py, t});
                if (boomDots.size() > 24) boomDots.remove(0);
            } else if (cfg.typingEffect == 6) {
                spawnGlass(px, py, 0.5f * sizeK, Math.max(2, cfg.typingCount));
            } else if (cfg.typingEffect == 7) {
                spawnConfetti(px, py, Math.max(2, cfg.typingCount),
                        0.35f * cfg.typingSpeed / 100f);
            } else if (cfg.typingEffect == 8) {
                spawnBubbles(px, py, Math.max(2, cfg.typingCount),
                        0.35f * cfg.typingSpeed / 100f);
            } else {
                spawnBurst(px, py, cfg.typingCount,
                        0.35f * cfg.typingSpeed / 100f, sizeK);
            }
        } finally {
            spawnColourChoice = savedColour;
            cfg.burstSize = savedSize;
        }
        // Everything spawned above is Typing-origin (0.8.52 fps split):
        // mark its pool range so the burst loop steps it with typingDt.
        int spawned = (bursts - typingStart + BURST) % BURST;
        for (int i = 0; i < spawned; i++) {
            btyping[(typingStart + i) % BURST] = true;
        }
    }

    private void applyRenamePass(View view) {
        if (!cfg.renameTabs) {
            // Restore from the tracked map instead of walking the whole
            // tree: renamedOriginals holds every view we ever renamed.
            for (java.util.Map.Entry<TextView, String> e
                    : new java.util.ArrayList<java.util.Map.Entry<TextView, String>>(
                            renamedOriginals.entrySet())) {
                try {
                    TextView tv = e.getKey();
                    String cur = tv.getText() == null ? "" : tv.getText().toString();
                    if (cur.length() > 0 && !e.getValue().equals(cur)) {
                        tv.setText(e.getValue());
                    }
                } catch (Throwable ignored) {
                }
            }
            return;
        }
        if (view instanceof TextView) renameText((TextView) view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyRenamePass(group.getChildAt(i));
            }
        }
    }

    private void renameText(TextView tv) {
        CharSequence cs = tv.getText();
        if (cs == null || cs.length() == 0) return;
        String cur = cs.toString();
        if (!cfg.renameTabs) {
            String orig = renamedOriginals.get(tv);
            if (orig != null && !orig.equals(cur)) tv.setText(orig);
            return;
        }
        String stored = renamedOriginals.get(tv);
        int tab = tabIndexOf(cur);
        if (tab < 0 && stored != null) tab = tabIndexOf(stored);
        if (tab < 0) return;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float[] box = boxOf(tv);
        boolean inZone = tab >= 4
                ? (box[1] < h * 0.15f && box[0] > w * 0.18f && box[2] < w * 0.82f)
                : (box[1] > h * 0.8f);
        if (!inZone) {
            // A view renamed while scrolling through the zone gets its
            // original back once it leaves the zone.
            if (stored != null && !stored.equals(cur)) tv.setText(stored);
            return;
        }
        if (stored == null && isSourceName(cur, tab)) {
            renamedOriginals.put(tv, cur);
        }
        String target = cfg.tabNames[tab];
        if (target == null || target.length() == 0) {
            target = L10n.TABNAMES[cfg.effectiveLang()][tab];
        }
        if (!target.equals(cur)) tv.setText(target);
    }

    private static int tabIndexOf(String text) {
        for (int l = 0; l < L10n.TABNAMES.length; l++) {
            for (int t = 0; t < L10n.TABNAMES[l].length; t++) {
                if (L10n.TABNAMES[l][t].equals(text) || L10n.TAB_RENAMED[l][t].equals(text)) return t;
            }
        }
        return -1;
    }

    private static boolean isSourceName(String text, int tab) {
        for (int l = 0; l < L10n.TABNAMES.length; l++) {
            if (L10n.TABNAMES[l][tab].equals(text)) return true;
        }
        return false;
    }

    private void applyBadgePass(View root) {
        if (!cfg.hideInboxBadge) {
            for (int i = hiddenBadges.size() - 1; i >= 0; i--) {
                View badge = hiddenBadges.get(i);
                if (badge != null) {
                    try {
                        badge.setVisibility(VISIBLE);
                    } catch (Throwable ignored) {
                    }
                }
            }
            hiddenBadges.clear();
            return;
        }
        View inbox = cachedInboxTab;
        try {
            if (inbox != null && (!inbox.isAttachedToWindow() || !inbox.isShown())) inbox = null;
        } catch (Throwable ignored) {
            inbox = null;
        }
        if (inbox == null) {
            inbox = findInboxTab(root);
            cachedInboxTab = inbox;
        }
        if (inbox == null) return;
        View scope = inbox;
        for (int up = 0; up < 2; up++) {
            android.view.ViewParent parent = scope.getParent();
            if (parent instanceof View) {
                scope = (View) parent;
            } else {
                break;
            }
        }
        View icon = largestImage(inbox);
        collectBadge(scope, inbox, icon);
    }

    private View findInboxTab(View view) {
        float h = getHeight();
        try {
            CharSequence cd = view.getContentDescription();
            String s = cd == null ? "" : cd.toString();
            for (int l = 0; l < L10n.TABNAMES.length; l++) {
                if (L10n.TABNAMES[l][2].equals(s) && boxOf(view)[1] > h * 0.8f) return view;
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findInboxTab(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private View largestImage(View view) {
        View best = null;
        float bestArea = 0f;
        if (view instanceof android.widget.ImageView) {
            float area = view.getWidth() * (float) view.getHeight();
            if (area > bestArea) {
                bestArea = area;
                best = view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = largestImage(group.getChildAt(i));
                if (found != null) {
                    float area = found.getWidth() * (float) found.getHeight();
                    if (area > bestArea) {
                        bestArea = area;
                        best = found;
                    }
                }
            }
        }
        return best;
    }

    private void collectBadge(View view, View inbox, View icon) {
        if (view == null) return;
        if (view != inbox && view != icon && isBadgeCandidate(view, inbox)) {
            if (!hiddenBadges.contains(view)) hiddenBadges.add(view);
            if (view.getVisibility() == VISIBLE) view.setVisibility(GONE);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectBadge(group.getChildAt(i), inbox, icon);
            }
        }
    }

    private boolean isBadgeCandidate(View view, View inbox) {
        if (view.getVisibility() != VISIBLE) return false;
        float d = density();
        float[] b = boxOf(view);
        float[] ib = boxOf(inbox);
        float pad = 12f * d;
        if (overlap(b, new float[]{ib[0] - pad, ib[1] - pad, ib[2] + pad, ib[3] + pad}) <= 0f) {
            return false;
        }
        float bw = b[2] - b[0];
        float bh = b[3] - b[1];
        if (bw <= 0 || bh <= 0 || bw > 30f * d || bh > 30f * d) return false;
        if (view instanceof TextView) {
            String t = ((TextView) view).getText() == null ? ""
                    : ((TextView) view).getText().toString().trim();
            return isBadgeText(t);
        }
        if (view instanceof android.widget.ImageView) return true;
        if (view instanceof ViewGroup) return hasBadgeText(view);
        float cx = (b[0] + b[2]) / 2f;
        float cy = (b[1] + b[3]) / 2f;
        return cx > (ib[0] + ib[2]) / 2f && cy < (ib[1] + ib[3]) / 2f;
    }

    private static boolean isBadgeText(String t) {
        if ("•".equals(t)) return true;
        if (t.length() == 0 || t.length() > 3) return false;
        for (int i = 0; i < t.length(); i++) {
            if (!Character.isDigit(t.charAt(i))) return false;
        }
        return true;
    }

    private static boolean hasBadgeText(View view) {
        if (view instanceof TextView) {
            String t = ((TextView) view).getText() == null ? ""
                    : ((TextView) view).getText().toString().trim();
            if (isBadgeText(t)) return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasBadgeText(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void setPicture(float[] box, float screen) {
        if ((box[2] - box[0]) * (box[3] - box[1]) < screen * 0.2f) return;
        unionPictureRect(box);
    }

    // Temporal union of recent picture detections (0.8.33): TikTok
    // animates the player during feed swipes and slide transitions,
    // so instantaneous rects shrink/shift for a few hundred ms
    // (measured live: pic bottom 2020 -> 1797 -> 1474 within
    // seconds) and stars leaked over the exposed video edges.
    // Suppressing against the 2-second union keeps the edges
    // covered through animations; the comments-panel clamp still
    // cuts the bottom whenever the panel is really open, and the
    // union expires via pictureGoodAt like before.
    private void unionPictureRect(float[] box) {
        long now = SystemClock.uptimeMillis();
        // Input validation (0.8.51, arena review): a NaN or
        // inverted/empty box from a mid-animation transform must
        // never poison the envelope for 2.5 s.
        if (Float.isNaN(box[0]) || Float.isNaN(box[1])
                || Float.isNaN(box[2]) || Float.isNaN(box[3])
                || box[2] <= box[0] || box[3] <= box[1]) {
            return;
        }
        if (!hasPicture) {
            picture[0] = box[0];
            picture[1] = box[1];
            picture[2] = box[2];
            picture[3] = box[3];
            for (int i = 0; i < 4; i++) picEnvAt[i] = now;
        } else if ((box[2] - box[0]) * (box[3] - box[1])
                < (picture[2] - picture[0]) * (picture[3] - picture[1]) * 0.7f) {
            // Snap reset on big shrink (0.8.51, arena review):
            // comments-open / aspect change shrinks the frame to
            // <70% — adopt it now instead of latching the old
            // full-screen envelope for 2.5 s (panel/sides stayed
            // suppressed). Gradual animation shrinks (<30% per
            // step) still go through the per-edge envelope below.
            picture[0] = box[0];
            picture[1] = box[1];
            picture[2] = box[2];
            picture[3] = box[3];
            for (int i = 0; i < 4; i++) picEnvAt[i] = now;
            dbgUnionResets++;
        } else {
            // Per-edge envelope with 2.5 s decay (0.8.38): an edge
            // only relaxes to the current box after 2.5 s without a
            // more extreme detection, so a >=2 s detection gap can
            // no longer replace the zone with a mid-animation
            // shifted rect and uncover a strip (the left-side
            // leaks on photo slides). Still settles to new geometry
            // within 2.5 s of it becoming stable.
            for (int i = 0; i < 4; i++) {
                boolean moreExtreme = i < 2 ? box[i] < picture[i] : box[i] > picture[i];
                if (moreExtreme) {
                    picture[i] = box[i];
                    picEnvAt[i] = now;
                } else if (now - picEnvAt[i] >= 2500) {
                    picture[i] = box[i];
                    picEnvAt[i] = now;
                    dbgUnionResets++;
                }
            }
        }
        hasPicture = true;
        pictureClamped = false;
        pictureGoodAt = now;
    }

    private final int[] boxSpot = new int[2];
    private final int[] ownSpot = new int[2];
    private long ownSpotAt;
    private final int[] trackViewLoc = new int[2];
    private final int[] trackDecorLoc = new int[2];
    private float touchOffX;
    private float touchOffY;
    private boolean touchOffValid;
    private final java.util.HashMap<Integer, String> entryNames =
            new java.util.HashMap<Integer, String>();

    private float[] boxOf(View view) {
        view.getLocationOnScreen(boxSpot);
        long now = SystemClock.uptimeMillis();
        if (now - ownSpotAt > 100) {
            getLocationOnScreen(ownSpot);
            ownSpotAt = now;
        }
        float left = boxSpot[0] - ownSpot[0];
        float top = boxSpot[1] - ownSpot[1];
        return new float[]{left, top, left + view.getWidth(), top + view.getHeight()};
    }

    /** boxOf plus scale/pivot/translation transforms: TikTok shrinks the player with
     *  scaleX/scaleY (pivot at centre) when comments open, so the rendered frame is
     *  smaller than the layout bounds. Maps the four corners through the ancestor chain. */
    private float densityCache = -1f;

    private float density() {
        if (densityCache < 0f) {
            try {
                densityCache = getResources().getDisplayMetrics().density;
            } catch (Throwable ignored) {
                densityCache = 1f;
            }
        }
        return densityCache;
    }

    private final Matrix scratchMatrix = new Matrix();
    private final ArrayList<View> scratchChain = new ArrayList<View>();
    private final float[] scratchPts = new float[8];
    private final int[] scratchLoc = new int[2];

    private float[] transformedBox(View view) {
        try {
            ArrayList<View> chain = scratchChain;
            chain.clear();
            View v = view;
            while (v != null) {
                chain.add(0, v);
                android.view.ViewParent parent = v.getParent();
                v = parent instanceof View ? (View) parent : null;
            }
            Matrix m = scratchMatrix;
            m.reset();
            for (View step : chain) {
                m.postTranslate(step.getLeft() - step.getScrollX(),
                        step.getTop() - step.getScrollY());
                m.postConcat(step.getMatrix());
            }
            chain.clear();
            float w = view.getWidth();
            float h = view.getHeight();
            float[] pts = scratchPts;
            pts[0] = 0f; pts[1] = 0f; pts[2] = w; pts[3] = 0f;
            pts[4] = 0f; pts[5] = h; pts[6] = w; pts[7] = h;
            m.mapPoints(pts);
            int[] mine = scratchLoc;
            getLocationOnScreen(mine);
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            for (int i = 0; i < pts.length; i += 2) {
                minX = Math.min(minX, pts[i]);
                maxX = Math.max(maxX, pts[i]);
                minY = Math.min(minY, pts[i + 1]);
                maxY = Math.max(maxY, pts[i + 1]);
            }
            return new float[]{minX - mine[0], minY - mine[1], maxX - mine[0], maxY - mine[1]};
        } catch (Throwable ignored) {
            return boxOf(view);
        }
    }

    private static float overlap(float[] a, float[] b) {
        float left = Math.max(a[0], b[0]);
        float top = Math.max(a[1], b[1]);
        float right = Math.min(a[2], b[2]);
        float bottom = Math.min(a[3], b[3]);
        if (right <= left || bottom <= top) return 0f;
        return (right - left) * (bottom - top);
    }

    /** Shown on the current screen right now: ancestors visible and clipped rect non-empty.
     *  Off-tab pager pages keep their player_view laid out, but fail this check. */
    private static float alphaChain(View view) {
        float effectiveAlpha = 1f;
        View v = view;
        while (v != null) {
            effectiveAlpha *= v.getAlpha();
            android.view.ViewParent parent = v.getParent();
            v = parent instanceof View ? (View) parent : null;
        }
        return effectiveAlpha;
    }

    private static boolean reallyShown(View view) {
        try {
            if (!view.isShown()) return false;
            if (alphaChain(view) < 0.05f) return false;
            android.graphics.Rect rect = new android.graphics.Rect();
            return view.getGlobalVisibleRect(rect) && rect.width() > 0 && rect.height() > 0;
        } catch (Throwable ignored) {
            return view.getVisibility() == VISIBLE;
        }
    }

    /** Fully opaque active page only (since 0.8.30): retained fragments
     *  of other tabs stay laid out under the current tab and can pass
     *  reallyShown (alpha >= 0.05, global rect full-screen) during/after
     *  tab crossfades — their stale player zones then suppress weather
     *  on the current tab (at large particle sizes almost everything)
     *  and refresh pictureGoodAt forever. Picture detection must only
     *  accept the settled active page (effective alpha ~1). */
    private static boolean fullyShown(View view) {
        try {
            return reallyShown(view) && alphaChain(view) >= 0.99f;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Largest media leaf inside the adapted wrapper: the actual frame, without letterbox bars. */
    // Prefer a real surface/texture leaf over an ImageView: a
    // full-size poster ImageView behind a shrunk (comments-open)
    // surface otherwise wins on overlap and the detected frame
    // stays full-size (0.8.42).
    private View findSurfaceLeaf(View view, float least) {
        View best = null;
        float bestSeen = 0f;
        if ((view instanceof SurfaceView || view instanceof TextureView)
                && reallyShown(view)
                && !bitmapMostlyTransparent(view)) {
            float[] box = transformedBox(view);
            if ((box[2] - box[0]) * (box[3] - box[1]) >= least) {
                float seen = overlap(box, new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = view;
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findSurfaceLeaf(group.getChildAt(i), least);
                if (found != null) {
                    float seen = overlap(transformedBox(found),
                            new float[]{0f, 0f, getWidth(), getHeight()});
                    if (seen > bestSeen) {
                        bestSeen = seen;
                        best = found;
                    }
                }
            }
        }
        return best;
    }

    private View findContentLeaf(View view) {
        float leastAll = getWidth() * (float) getHeight() * 0.08f;
        View surf = findSurfaceLeaf(view, leastAll);
        if (surf != null) return surf;
        View best = null;
        float bestSeen = 0f;
        float least = leastAll;
        if ((view instanceof SurfaceView || view instanceof TextureView
                || view instanceof android.widget.ImageView)
                && reallyShown(view)
                && (!(view instanceof android.widget.ImageView)
                || ((android.widget.ImageView) view).getDrawable() != null)
                && !bitmapMostlyTransparent(view)) {
            float[] box = transformedBox(view);
            if ((box[2] - box[0]) * (box[3] - box[1]) >= least) {
                float seen = overlap(box, new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = view;
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findContentLeaf(group.getChildAt(i));
                if (found != null) {
                    float seen = overlap(transformedBox(found), new float[]{0f, 0f, getWidth(), getHeight()});
                    if (seen > bestSeen) {
                        bestSeen = seen;
                        best = found;
                    }
                }
            }
        }
        return best;
    }

    private View findByEntryName(View view, String entry) {
        try {
            if (view.getId() != View.NO_ID
                    && entry.equals(view.getResources().getResourceEntryName(view.getId()))) {
                return view;
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByEntryName(group.getChildAt(i), entry);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** True unless a vertical pager ancestor clearly has another visible page nearer
     *  the current scroll position (mid-swipe neighbours must not win). Conservative:
     *  any ambiguity — no pager, horizontal layout, no tall visible child — passes. */
    private static boolean isOnActivePage(View view) {
        try {
            View child = view;
            for (int depth = 0; depth < 60; depth++) {
                android.view.ViewParent parent = child.getParent();
                if (!(parent instanceof ViewGroup)) return true;
                ViewGroup group = (ViewGroup) parent;
                String entry = "";
                try {
                    if (group.getId() != View.NO_ID) {
                        entry = group.getResources().getResourceEntryName(group.getId());
                    }
                } catch (Throwable ignored) {
                }
                if ("viewpager".equals(entry)
                        || group.getClass().getName().contains("ViewPager")) {
                    View nearest = null;
                    int distance = Integer.MAX_VALUE;
                    boolean stacked = false;
                    int firstTop = Integer.MIN_VALUE;
                    for (int i = 0; i < group.getChildCount(); i++) {
                        View candidate = group.getChildAt(i);
                        if (candidate.getVisibility() != View.VISIBLE) continue;
                        if (group.getHeight() > 0
                                && candidate.getHeight() < group.getHeight() * 0.4f) continue;
                        if (firstTop == Integer.MIN_VALUE) firstTop = candidate.getTop();
                        else if (candidate.getTop() != firstTop) stacked = true;
                        int dd = Math.abs(candidate.getTop() - group.getScrollY());
                        if (dd < distance) {
                            distance = dd;
                            nearest = candidate;
                        }
                    }
                    if (!stacked) return true;
                    return nearest == null || nearest == child;
                }
                child = group;
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    private View findPlayerRelaxed(View view) {
        View best = null;
        float bestSeen = 0f;
        try {
            float w = getWidth();
            float h = getHeight();
            if (reallyShown(view) && alphaChain(view) >= 0.4f
                    && view.getId() != View.NO_ID
                    && "player_view".equals(
                    view.getResources().getResourceEntryName(view.getId()))
                    && isOnActivePage(view)) {
                float[] box = boxOf(view);
                float area = (box[2] - box[0]) * (box[3] - box[1]);
                float seen = overlap(box, new float[]{0f, 0f, w, h});
                if (area > 0f && seen >= area * 0.5f
                        && area >= w * h * 0.2f && seen > bestSeen) {
                    bestSeen = seen;
                    best = view;
                }
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findPlayerRelaxed(group.getChildAt(i));
                if (found == null) continue;
                float seen = overlap(boxOf(found),
                        new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = found;
                }
            }
        }
        return best;
    }

    private View findPlayer(View view) {
        View best = null;
        float bestSeen = 0f;
        try {
            if (fullyShown(view) && view.getId() != View.NO_ID
                    && "player_view".equals(
                    view.getResources().getResourceEntryName(view.getId()))
                    && isOnActivePage(view)) {
                float seen = overlap(boxOf(view), new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = view;
                }
            }
        } catch (Throwable ignored) {
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findPlayer(group.getChildAt(i));
                if (found == null) continue;
                float seen = overlap(boxOf(found), new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = found;
                }
            }
        }
        return best;
    }

    private View largestLeaf(View view, float least) {
        View best = null;
        float bestSeen = 0f;
        boolean leaf = true;
        if (view instanceof ViewGroup) leaf = ((ViewGroup) view).getChildCount() == 0;
        if (leaf && reallyShown(view)) {
            float[] box = boxOf(view);
            if ((box[2] - box[0]) * (box[3] - box[1]) >= least) {
                bestSeen = overlap(box, new float[]{0f, 0f, getWidth(), getHeight()});
                if (bestSeen > 0f) best = view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = largestLeaf(group.getChildAt(i), least);
                if (found == null) continue;
                float seen = overlap(boxOf(found), new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = found;
                }
            }
        }
        return best;
    }

    private static boolean bitmapMostlyTransparent(View view) {
        if (!(view instanceof android.widget.ImageView)) return false;
        try {
            Drawable drawable = ((android.widget.ImageView) view).getDrawable();
            if (!(drawable instanceof BitmapDrawable)) return false;
            Bitmap bmp = ((BitmapDrawable) drawable).getBitmap();
            if (bmp == null) return false;
            int bw = bmp.getWidth();
            int bh = bmp.getHeight();
            if (bw <= 0 || bh <= 0) return false;
            int step = Math.max(1, Math.min(bw, bh) / 24);
            long sum = 0;
            int n = 0;
            for (int yy = 0; yy < bh; yy += step) {
                for (int xx = 0; xx < bw; xx += step) {
                    sum += (bmp.getPixel(xx, yy) >>> 24) & 0xFF;
                    n++;
                }
            }
            return n > 0 && sum / n < 13;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private View largestMedia(View view, float least) {
        View best = null;
        float bestSeen = 0f;
        if ((view instanceof SurfaceView || view instanceof TextureView
                || view instanceof android.widget.ImageView)
                // Relaxed from fullyShown (0.8.34, same reason as
                // findPlayerRelaxed): alpha >= 0.4 keeps crossfade
                // ghosts/retained fragments (~0) out while not
                // letting zones expire on alpha-0.9x players.
                && reallyShown(view) && alphaChain(view) >= 0.4f
                && (!(view instanceof android.widget.ImageView)
                || ((android.widget.ImageView) view).getDrawable() != null)
                && !bitmapMostlyTransparent(view)) {
            float[] box = boxOf(view);
            if ((box[2] - box[0]) * (box[3] - box[1]) >= least) {
                bestSeen = overlap(box, new float[]{0f, 0f, getWidth(), getHeight()});
                if (bestSeen > 0f) best = view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = largestMedia(group.getChildAt(i), least);
                if (found == null) continue;
                float seen = overlap(boxOf(found), new float[]{0f, 0f, getWidth(), getHeight()});
                if (seen > bestSeen) {
                    bestSeen = seen;
                    best = found;
                }
            }
        }
        return best;
    }

    /** Background snow never enters the picture: not even its edge. */
    private boolean overPicture(int i) {
        // Fresh instance fail-closed (0.8.38): until the first
        // look() has run on this view, draw nothing rather than
        // everything (zones are still zeroed). After that first
        // look, screens without a player fail open as before.
        if (!zoneLookDone) return true;
        // Zones persist across failed looks (see look()) but expire
        // after 3 s without a successful detection, so navigating to
        // a screen without a player eventually frees the weather.
        // Frame/pb freshness tracked separately since 0.8.51 (the
        // player box stays a valid fallback after the frame goes
        // stale, and vice versa). frameNowMs is set once per frame
        // in onDraw (debug dumps set it at entry).
        long nowT = frameNowMs > 0 ? frameNowMs : SystemClock.uptimeMillis();
        boolean picFresh = hasPicture && pictureGoodAt > 0
                && nowT - pictureGoodAt <= 3000;
        boolean pbFresh = lastPlayerBox != null && pbGoodAt > 0
                && nowT - pbGoodAt <= 3000;
        if (!picFresh && !pbFresh) return false;
        // Test the DRAWN footprint (push offsets + draw-scale bumps),
        // not the bare centre±rad, against TWO zones: the adapted
        // video frame (picture) and the whole player_view box
        // (lastPlayerBox). The frame-only test let leaves/stars fly
        // over the player area whenever the frame rect was smaller
        // than the rendered video (letterbox/transform edge cases,
        // or no frame detected at all); rain only looked clean
        // because its len-extended test covered a far bigger zone.
        // With comments open (picture clamped to the panel top) the
        // player zone is skipped so particles still cover the panel.
        float cx = x[i] + pushOX[i];
        float cy = y[i] + pushOY[i];
        boolean rain = cfg.activeMode == 1 || cfg.activeMode == 2;
        float r = rad[i];
        if (rain) {
            if (cfg.rainShape >= 2) r *= 2.4f;
        } else if (cfg.activeMode == 8) {
            r *= 3f;
        } else if (cfg.activeMode == 7 || cfg.activeMode == 9 || cfg.activeMode == 10) {
            r *= 1.35f;
        } else if (kind[i] != 0 && kind[i] != EMOJI_KIND) {
            r *= 1.35f;
        }
        if (!rain) {
            // Cap the suppression radius (since 0.8.30): at large
            // particle Size the full drawn footprint (draw radius +
            // margin) exceeds the screen margins around the video,
            // so EVERY particle was suppressed and the field looked
            // empty despite max density. Capping the test radius at
            // 30dp lets large particles near a zone edge still draw
            // (their glyph may overlap the zone edge by the excess —
            // the tradeoff for visibility at huge sizes); at normal
            // sizes the cap never engages and the test is unchanged.
            float cap = density() * 30f;
            if (r > cap) r = cap;
            // Safety margin around the zones (4dp since 0.8.45;
            // was 24dp): look() refreshes the boxes only every
            // lookInterval, so during swipes the rects lag the
            // real video. The per-edge envelope (0.8.38) and the
            // canvas clip now cover that lag, so particles may
            // come right up to the frame edge again like in
            // 0.7.31 (owner: the 24dp margin left black bands
            // around the video).
            r += density() * 4f;
        }
        if (picFresh) {
            // Effective frame (0.8.42): picture unioned with the
            // fresh adapted-wrapper box (the rendered frame incl.
            // crop), bottom still clamp-cut when clamped. The
            // player box is only a fallback when no frame was
            // detected — using it as a second zone blocked the
            // letterbox bars and the comments panel (owner
            // screenshots) whenever player_view spanned them.
            float f0 = picture[0], f1 = picture[1];
            float f2 = picture[2], f3 = picture[3];
            if (lastAdaptedBox != null
                    && SystemClock.uptimeMillis() - lastAdaptedAt <= 2500) {
                if (lastAdaptedBox[0] < f0) f0 = lastAdaptedBox[0];
                if (lastAdaptedBox[1] < f1) f1 = lastAdaptedBox[1];
                if (lastAdaptedBox[2] > f2) f2 = lastAdaptedBox[2];
                if (!pictureClamped && lastAdaptedBox[3] > f3) {
                    f3 = lastAdaptedBox[3];
                }
            }
            if (rain) {
                if (cx + r > f0 && cx - r < f2
                        && cy > f1 - len[i] && cy < f3) return true;
            } else if (cx + r > f0 && cx - r < f2
                    && cy + r > f1 && cy - r < f3) {
                return true;
            }
        }
        float[] pb = lastPlayerBox;
        if (!picFresh && pbFresh && pb != null) {
            if (cx + r > pb[0] && cx - r < pb[2]
                    && cy + r > pb[1] && cy - r < pb[3]) return true;
        }
        return false;
    }

    private boolean clickableAt(View view, float px, float py) {
        return clickableViewAt(view, px, py) != null;
    }

    private View clickableViewAt(View view, float px, float py) {
        if (view == this || view.getVisibility() != VISIBLE) return null;
        float[] box = boxOf(view);
        if (px < box[0] || px >= box[2] || py < box[1] || py >= box[3]) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View found = clickableViewAt(group.getChildAt(i), px, py);
                if (found != null) return found;
            }
        }
        return view.isClickable() || view.isLongClickable() ? view : null;
    }

    // Ring-effect bursts on a tapped element also draw a ring clipped to that
    // element through its ViewOverlay (the technique textanimation uses for
    // per-field overlays). Purely additive: any failure keeps the canvas ring.
    private final ArrayList<OverlayFx> overlays = new ArrayList<OverlayFx>();

    private static final class OverlayFx {
        final View view;
        final RingOverlay ring;
        float age;

        OverlayFx(View view, RingOverlay ring) {
            this.view = view;
            this.ring = ring;
        }
    }

    private static final class RingOverlay extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float cx;
        private final float cy;
        private final float maxR;
        private final int colour;
        float prog;

        RingOverlay(float cx, float cy, float maxR, int colour) {
            this.cx = cx;
            this.cy = cy;
            this.maxR = maxR;
            this.colour = colour;
            paint.setStyle(Paint.Style.STROKE);
        }

        @Override
        public void draw(Canvas canvas) {
            float e = Ease.outCubic(prog);
            paint.setColor(colour);
            paint.setAlpha((int) ((1f - prog) * 220f));
            paint.setStrokeWidth(2f + 3f * (1f - prog));
            canvas.drawCircle(cx, cy, maxR * (0.15f + 0.85f * e), paint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private boolean attachOverlayRing(float px, float py) {
        try {
            Activity a = host.get();
            if (a == null || a.isFinishing()) return false;
            View target = clickableViewAt(a.getWindow().getDecorView(), px, py);
            if (target == null || !target.isAttachedToWindow()) return false;
            float[] box = boxOf(target);
            float d = density();
            float maxR = d * (26f + rnd.nextFloat() * 18f)
                    * (cfg.burstSize / 100f) * (cfg.burstForce / 100f);
            int colour = cfg.burstColour >= 6
                    ? tintColour(cfg.burstColour, assignTint(cfg.burstColour))
                    : cfg.burstColourValue();
            RingOverlay ring = new RingOverlay(px - box[0], py - box[1], maxR, colour);
            ring.setBounds(0, 0, target.getWidth(), target.getHeight());
            target.getOverlay().add(ring);
            overlays.add(new OverlayFx(target, ring));
            target.invalidate();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void updateOverlays(float dt) {
        for (int i = overlays.size() - 1; i >= 0; i--) {
            OverlayFx fx = overlays.get(i);
            fx.age += dt;
            float prog = fx.age / 0.5f;
            if (prog >= 1f) {
                try {
                    fx.view.getOverlay().remove(fx.ring);
                } catch (Throwable ignored) {
                }
                overlays.remove(i);
            } else {
                fx.ring.prog = prog;
                try {
                    fx.view.invalidate();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    String debugPicture() {
        String base = !hasPicture ? "picture=none " + getWidth() + "x" + getHeight()
                : "picture=" + (int) picture[0] + "," + (int) picture[1] + ","
                + (int) picture[2] + "," + (int) picture[3]
                + " screen=" + getWidth() + "x" + getHeight();
        base += " playerB=" + boxString(lastPlayerBox) + " adaptedB=" + boxString(lastAdaptedBox);
        return base;
    }

    private static String boxString(float[] b) {
        if (b == null) return "-";
        return (int) b[0] + "," + (int) b[1] + "," + (int) b[2] + "," + (int) b[3];
    }

    void debugBurst() {
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) burst(w / 2f, h / 2f);
    }

    private void burst(float px, float py) {
        if (allParticlesSuppressed()) return;
        checkDroneHit(px, py);
        if (cfg.burstEffect == 1) {
            spawnBolts(px, py, cfg.burstCount);
        } else if (cfg.burstEffect == 2) {
            spawnFog(px, py, cfg.burstCount, cfg.burstSize / 100f);
        } else if (cfg.burstEffect == 3) {
            if (!attachOverlayRing(px, py)) spawnRing(px, py, 1f);
        } else if (cfg.burstEffect == 4) {
            spawnExplosion(px, py, 1f, cfg.burstCount);
        } else if (cfg.burstEffect == 5) {
            boomDots.add(new float[]{px, py, t});
            if (boomDots.size() > 24) boomDots.remove(0);
            if (cfg.pinDraw) {
                pinDots.add(new float[]{px, py});
                if (pinDots.size() > 200) pinDots.remove(0);
            }
        } else if (cfg.burstEffect == 6) {
            spawnGlass(px, py, cfg.burstSize / 100f, cfg.burstCount);
        } else if (cfg.burstEffect == 7) {
            spawnConfetti(px, py, cfg.burstCount,
                    cfg.burstSpeed / 100f * cfg.burstForce / 100f);
        } else if (cfg.burstEffect == 8) {
            spawnBubbles(px, py, cfg.burstCount,
                    cfg.burstSpeed / 100f * cfg.burstForce / 100f);
        } else {
            spawnBurst(px, py, cfg.burstCount,
                    cfg.burstSpeed / 100f * cfg.burstForce / 100f, 1f);
        }
    }

    /** Small puff left behind while the finger is being dragged across the screen. */
    private void trail(float px, float py, int pointerId) {
        dbgTrailX = px;
        dbgTrailY = py;
        if (allParticlesSuppressed()) return;
        checkDroneHit(px, py);
        if (cfg.burstEffect == 1) {
            spawnBolts(px, py, Math.max(1, cfg.trailCount / 2));
        } else if (cfg.burstEffect == 2) {
            spawnFog(px, py, cfg.trailCount, cfg.burstSize / 100f * 0.6f);
        } else if (cfg.burstEffect == 3) {
            spawnRing(px, py, 0.55f);
        } else if (cfg.burstEffect == 4) {
            spawnExplosion(px, py, 0.5f, cfg.trailCount * 2);
        } else if (cfg.burstEffect == 5) {
            Pt pt = pointers.get(pointerId);
            if (pt != null) {
                if (!pt.boomHas) {
                    // First segment starts at the DOWN point itself,
                    // otherwise the start dot sits one step away from
                    // the chain and they look disconnected.
                    pt.boomLastX = pt.downX;
                    pt.boomLastY = pt.downY;
                    pt.boomHas = true;
                }
                boomSegs.add(new float[]{pt.boomLastX, pt.boomLastY, px, py, t});
                if (boomSegs.size() > 220) boomSegs.remove(0);
                if (cfg.pinDraw) {
                    pinSegs.add(new float[]{pt.boomLastX, pt.boomLastY, px, py});
                    if (pinSegs.size() > 600) pinSegs.remove(0);
                }
                pt.boomLastX = px;
                pt.boomLastY = py;
            }
        } else if (cfg.burstEffect == 6) {
            spawnGlass(px, py, 0.45f, Math.max(1, cfg.trailCount / 2));
        } else if (cfg.burstEffect == 7) {
            spawnConfetti(px, py, cfg.trailCount, 0.35f * cfg.burstSpeed / 100f);
        } else if (cfg.burstEffect == 8) {
            spawnBubbles(px, py, cfg.trailCount, 0.35f * cfg.burstSpeed / 100f);
        } else {
            spawnBurst(px, py, cfg.trailCount, 0.35f * cfg.burstSpeed / 100f, 0.7f);
        }
    }

    private void haptic(long ms) {
        if (!cfg.haptics) return;
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(
                    Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) v.vibrate(ms);
        } catch (Throwable ignored) {
        }
    }

    private void spawnExplosion(float px, float py, float scale, int emberCount) {
        haptic(45);
        spawnExplosionInternal(px, py, scale, emberCount, 0f, true);
    }

    private void spawnExplosionInternal(float px, float py, float scale, int emberCount,
                                        float delay, boolean allowSubs) {
        float d = density();
        int at = expCursor;
        expCursor = (expCursor + 1) % EXPLOSIONS;
        expX[at] = px;
        expY[at] = py;
        expMax[at] = d * (34f + rnd.nextFloat() * 14f)
                * (cfg.burstSize / 100f) * (cfg.burstForce / 100f) * scale;
        expFull[at] = 0.5f;
        expLife[at] = expFull[at];
        expDelay[at] = delay;
        expSpeed[at] = (cfg.burstSpeed / 100f) * (cfg.burstForce / 100f) * scale;
        expEmbers[at] = emberCount;
        if (delay <= 0f) {
            spawnEmbers(px, py, expSpeed[at], scale, emberCount);
        }
        if (allowSubs) {
            for (int k = 1; k <= 2; k++) {
                double ang = rnd.nextDouble() * Math.PI * 2;
                float dist = expMax[at] * 0.55f;
                spawnExplosionInternal(px + (float) Math.cos(ang) * dist,
                        py + (float) Math.sin(ang) * dist * 0.6f,
                        scale * (k == 1 ? 0.55f : 0.4f),
                        Math.max(2, emberCount / 3),
                        0.12f * k + rnd.nextFloat() * 0.05f, false);
            }
        }
    }

    private void spawnEmbers(float px, float py, float speedScale, float sizeScale, int emberCount) {
        float d = density();
        for (int i = 0; i < emberCount; i++) {
            int e = (emCursor + i) % EMBERS;
            double ang = rnd.nextDouble() * Math.PI * 2;
            float speed = d * (60f + rnd.nextFloat() * 260f) * speedScale;
            emX[e] = px;
            emY[e] = py;
            emVX[e] = (float) Math.cos(ang) * speed;
            emVY[e] = (float) Math.sin(ang) * speed - d * 50f * speedScale;
            emFull[e] = 0.3f + rnd.nextFloat() * 0.5f;
            emLife[e] = emFull[e];
            emSize[e] = d * (1.2f + rnd.nextFloat() * 2.2f) * sizeScale;
            int r = rnd.nextInt(10);
            emShade[e] = r < 2 ? 3 : r % 3;
        }
        emCursor = (emCursor + emberCount) % EMBERS;
    }

    /** Explosion effect + drones weather + Shahed/bomb shapes, toggle on: tapping or swiping through a drone shoots it down. */
    private int droneActiveCount() {
        return Math.max(1, Math.min(DRONES, cfg.droneCount));
    }

    private void checkDroneHit(float px, float py) {
        if (!cfg.droneShootdown) return;
        if (cfg.burstEffect != 4 || cfg.activeMode != 5 || !dronesInit) return;
        if (cfg.droneShape != 1 && cfg.droneShape != 2) return;
        float d = density();
        for (int i = 0; i < droneActiveCount(); i++) {
            if (droneState[i] != 0) continue;
            float u = droneScale[i] * d * 1.25f;
            float cy = droneY[i] + (float) Math.sin(t * 1.3f + dronePhase[i]) * d * 7f;
            float hitR = 38f * u + 12f * d;
            float dx = droneX[i] - px;
            float dy = cy - py;
            if (dx * dx + dy * dy <= hitR * hitR) {
                droneState[i] = 1;
                droneFallV[i] = 0f;
                droneRot[i] = 0f;
                spawnExplosion(droneX[i], cy, 2.2f, 60);
            }
        }
    }

    /** Glass-break tap effect: a jagged crack web at the impact point plus
     *  triangular shards that fly out, fall and bounce off the edges. */
    private void spawnGlass(float px, float py, float scale, int count) {
        float d = density();
        float s = Math.max(0.15f, Math.min(2.5f, scale));
        float speedK = Math.max(0.3f, Math.min(2.5f,
                (cfg.burstSpeed / 100f) * (cfg.burstForce / 100f)));
        // Crack web: jagged rays radiating from the impact point, each ray
        // stored as four points relative to (px, py).
        int c = crackCursor;
        crackCursor = (crackCursor + 1) % CRACKS;
        crX[c] = px;
        crY[c] = py;
        crFull[c] = 0.55f;
        crLife[c] = crFull[c];
        int rayCount = 7 + rnd.nextInt(5);
        float[][] rays = new float[rayCount][];
        float[] lens = new float[rayCount];
        float baseR = d * (55f + rnd.nextFloat() * 65f) * s * (cfg.burstForce / 100f);
        for (int r = 0; r < rayCount; r++) {
            double ang = Math.PI * 2.0 * r / rayCount
                    + (rnd.nextFloat() - 0.5f) * 0.55;
            float dirX = (float) Math.cos(ang);
            float dirY = (float) Math.sin(ang);
            float len = baseR * (0.55f + rnd.nextFloat() * 0.75f);
            int pts = 4;
            float[] ray = new float[pts * 2];
            float cx = 0f;
            float cy = 0f;
            ray[0] = 0f;
            ray[1] = 0f;
            for (int j = 1; j < pts; j++) {
                float stepLen = len / pts * (0.7f + rnd.nextFloat() * 0.6f);
                float side = (rnd.nextFloat() - 0.5f) * stepLen * 0.9f;
                cx += dirX * stepLen - dirY * side;
                cy += dirY * stepLen + dirX * side;
                ray[j * 2] = cx;
                ray[j * 2 + 1] = cy;
            }
            rays[r] = ray;
            lens[r] = Math.max(1f, (float) Math.sqrt(cx * cx + cy * cy));
        }
        crRays[c] = rays;
        crRayLen[c] = lens;
        // Shards: triangular fragments thrown outward from the impact.
        int n = Math.max(1, count);
        for (int i = 0; i < n; i++) {
            int at = shardCursor;
            shardCursor = (shardCursor + 1) % SHARDS;
            double ang = rnd.nextDouble() * Math.PI * 2;
            float speed = d * (70f + rnd.nextFloat() * 300f) * s * speedK;
            shX[at] = px;
            shY[at] = py;
            shVX[at] = (float) Math.cos(ang) * speed;
            shVY[at] = (float) Math.sin(ang) * speed - d * 90f * s;
            shRot[at] = rnd.nextFloat() * 360f;
            shVR[at] = (rnd.nextFloat() - 0.5f) * 720f;
            shFull[at] = 0.7f + rnd.nextFloat() * 0.7f;
            shLife[at] = shFull[at];
            shSize[at] = d * (4f + rnd.nextFloat() * 9f) * s;
        }
    }

    private void spawnSplash(float px, float py) {
        int at = splashCursor;
        splashCursor = (splashCursor + 1) % SPLASHES;
        splashX[at] = px;
        splashY[at] = py;
        splashFull[at] = 0.35f + rnd.nextFloat() * 0.2f;
        splashLife[at] = splashFull[at];
    }

    private void spawnRing(float px, float py, float scale) {
        float d = density();
        int at = ringCursor;
        ringCursor = (ringCursor + 1) % RINGS;
        ringX[at] = px;
        ringY[at] = py;
        ringMax[at] = d * (26f + rnd.nextFloat() * 18f)
                * (cfg.burstSize / 100f) * (cfg.burstForce / 100f) * scale;
        ringFull[at] = 0.5f;
        ringLife[at] = ringFull[at];
        ringTint[at] = assignTint(spawnColour());
        ringChoice[at] = spawnColour();
    }

    /** One jagged ambient bolt for thunderstorm weather, kept off the picture. */
    private void spawnStormBolt(int w, int h) {
        float d = density();
        for (int attempt = 0; attempt < 8; attempt++) {
            float ox = rnd.nextFloat() * w;
            float oy = -d * 6f;
            float cx = ox;
            float cy = oy;
            float minX = ox;
            float maxX = ox;
            float minY = oy;
            float maxY = oy;
            float stepY = h * (0.045f + rnd.nextFloat() * 0.05f);
            float[] pts = new float[STORM_POINTS * 2];
            pts[0] = 0f;
            pts[1] = 0f;
            for (int j = 1; j < STORM_POINTS; j++) {
                cx += (rnd.nextFloat() - 0.5f) * d * 38f;
                cy += stepY * (0.7f + rnd.nextFloat() * 0.6f);
                pts[j * 2] = cx - ox;
                pts[j * 2 + 1] = cy - oy;
                if (cx < minX) minX = cx;
                if (cx > maxX) maxX = cx;
                if (cy > maxY) maxY = cy;
            }
            if (hasPicture && maxX > picture[0] - 2f && minX < picture[2] + 2f
                    && maxY > picture[1] - 2f && minY < picture[3] + 2f) {
                continue;
            }
            float full = 0.32f + rnd.nextFloat() * 0.18f;
            commitStorm(ox, oy, pts, full);
            scheduleThunder();
            if (rnd.nextFloat() < 0.75f) {
                int k = 2 + rnd.nextInt(3);
                float bx = ox + pts[k * 2];
                float by = oy + pts[k * 2 + 1];
                float dir = rnd.nextFloat() < 0.5f ? -1f : 1f;
                float[] bpts = new float[STORM_POINTS * 2];
                float bcx = bx;
                float bcy = by;
                float bMinX = bx;
                float bMaxX = bx;
                float bMaxY = by;
                for (int j = 1; j < STORM_POINTS; j++) {
                    bcx += dir * d * (12f + rnd.nextFloat() * 18f);
                    bcy += stepY * (0.35f + rnd.nextFloat() * 0.4f);
                    bpts[j * 2] = bcx - bx;
                    bpts[j * 2 + 1] = bcy - by;
                    if (bcx < bMinX) bMinX = bcx;
                    if (bcx > bMaxX) bMaxX = bcx;
                    if (bcy > bMaxY) bMaxY = bcy;
                }
                if (!(hasPicture && bMaxX > picture[0] - 2f && bMinX < picture[2] + 2f
                        && bMaxY > picture[1] - 2f && by < picture[3] + 2f)) {
                    commitStorm(bx, by, bpts, full * 0.85f);
                }
            }
            return;
        }
    }

    private void commitStorm(float ox, float oy, float[] pts, float full) {
        int at = stormCursor;
        stormCursor = (stormCursor + 1) % STORM_BOLTS;
        stormOx[at] = ox;
        stormOy[at] = oy;
        stormPts[at] = pts;
        stormFull[at] = full;
        stormLife[at] = full;
        stormTint[at] = assignTint(cfg.lightningColour);
    }

    private void spawnBolts(float px, float py, int count) {
        float d = density();
        for (int i = 0; i < count; i++) {
            int at = (boltCursor + i) % BOLTS;
            double angle = rnd.nextDouble() * Math.PI * 2;
            float dirX = (float) Math.cos(angle);
            float dirY = (float) Math.sin(angle);
            float step = d * (16f + rnd.nextFloat() * 20f) * (cfg.burstForce / 100f);
            float cx = px;
            float cy = py;
            boltPts[at][0] = 0f;
            boltPts[at][1] = 0f;
            for (int j = 1; j < BOLT_POINTS; j++) {
                float along = step * (0.7f + rnd.nextFloat() * 0.6f);
                float side = (rnd.nextFloat() - 0.5f) * step * 1.4f;
                cx += dirX * along - dirY * side;
                cy += dirY * along + dirX * side;
                boltPts[at][j * 2] = cx - px;
                boltPts[at][j * 2 + 1] = cy - py;
            }
            boltOx[at] = px;
            boltOy[at] = py;
            boltFull[at] = 0.28f + rnd.nextFloat() * 0.18f;
            boltLife[at] = boltFull[at];
            boltTint[at] = assignTint(spawnColour());
            boltChoice[at] = spawnColour();
        }
        boltCursor = (boltCursor + count) % BOLTS;
    }

    private void spawnFog(float px, float py, int count, float scale) {
        float d = density();
        for (int i = 0; i < count; i++) {
            int at = (fogCursor + i) % FOGS;
            fogX[at] = px + (rnd.nextFloat() - 0.5f) * 36f * d * scale;
            fogY[at] = py + (rnd.nextFloat() - 0.5f) * 36f * d * scale;
            fogR[at] = d * (10f + rnd.nextFloat() * 14f) * scale;
            fogFull[at] = 0.7f + rnd.nextFloat() * 0.5f;
            fogLife[at] = fogFull[at];
            fogTint[at] = assignTint(spawnColour());
            fogChoice[at] = spawnColour();
        }
        fogCursor = (fogCursor + count) % FOGS;
    }

    private void spawnBurst(float px, float py, int size, float speedScale, float lifeScale) {
        float d = density();
        for (int i = 0; i < size; i++) {
            int at = (bursts + i) % BURST;
            double angle = rnd.nextDouble() * Math.PI * 2;
            float speed = d * (90f + rnd.nextFloat() * 320f) * speedScale;
            bx[at] = px;
            by[at] = py;
            bvx[at] = (float) Math.cos(angle) * speed;
            bvy[at] = (float) Math.sin(angle) * speed
                    - (cfg.burstBehaviour == 1 ? 0f : d * 60f * speedScale);
            bfull[at] = (0.45f + rnd.nextFloat() * 0.45f) * lifeScale;
            blife[at] = bfull[at];
            bkind[at] = spawnShapeChoice >= 0 ? spawnShapeChoice
                    : kindForShape(cfg.burstShape);
            btyping[at] = false; // tap/trail origin; spawnTyping remarks its range
            bemojiIdx[at] = rnd.nextInt(emojiParts().length);
            btint[at] = assignTint(spawnColour());
            bchoice[at] = spawnColour();
            brad[at] = d * (1.8f + rnd.nextFloat() * 3.0f) * (speedScale < 1f ? 0.8f : 1f)
                    * (cfg.burstSize / 100f);
            brot[at] = rnd.nextFloat() * 360f;
            bvr[at] = (rnd.nextFloat() - 0.5f) * 220f;
        }
        bursts = (bursts + size) % BURST;
    }

    // ---- drawing -----------------------------------------------------------

    /** Measured onDraw cadence over the last frameStamps window; shown
     *  in the dev dump (fpsDraw) to prove the idle-sleep cadence. */
    /** Dev snapshot of main-particle state for motion measurements:
     *  per particle i: x,y,amp,freq*100,vr,pushOX,pushOY,rot,vy,rad,
     *  hue9 (mode-9 colour-by-height hue), over (1 = suppressed by
     *  overPicture right now). Two snapshots seconds apart show
     *  exactly who moves sideways; over/hue explain visibility. */
    String debugStars() {
        frameNowMs = SystemClock.uptimeMillis();
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("stars mode=").append(cfg.activeMode)
                    .append(" count=").append(count)
                    .append(" t=").append((int) (t * 1000f))
                    .append(" picAge=").append(SystemClock.uptimeMillis() - pictureGoodAt)
                    .append(" hasPic=").append(hasPicture ? 1 : 0)
                    // Zone rects (0.8.32) to diagnose stars leaking
                    // over the video: compare against the real frame.
                    .append(" pic=").append((int) picture[0]).append(',')
                    .append((int) picture[1]).append(',')
                    .append((int) picture[2]).append(',')
                    .append((int) picture[3])
                    .append(" pb=").append(lastPlayerBox == null ? "-" :
                            (int) lastPlayerBox[0] + "," + (int) lastPlayerBox[1]
                            + "," + (int) lastPlayerBox[2] + "," + (int) lastPlayerBox[3])
                    .append(" clamped=").append(pictureClamped ? 1 : 0)
                    .append(" dbgRA=").append((int) (dbgRelaxedAlpha * 100f))
                    .append(" maxGap=").append(dbgMaxPicGap)
                    .append(" drawsMax=").append(dbgDrawsMax)
                    .append(" lastDrawn=");
            for (int k = 0; k < 16; k++) {
                int di = dbgDrawnIdx[k];
                sb.append(di).append(':').append((int) x[di]).append(',')
                        .append((int) y[di]).append(',');
            }
            sb.append(" clampF=").append(dbgClampFrames).append('/').append(dbgFrames)
                    .append(" unionR=").append(dbgUnionResets)
                    .append(" tOff=").append((int) touchOffX).append(',').append((int) touchOffY)
                    .append(" trail=").append((int) dbgTrailX).append(',').append((int) dbgTrailY);
            try {
                Pt leadPt = pointers.isEmpty() ? null
                        : pointers.values().iterator().next();
                sb.append(" down=").append(leadPt == null ? -1 : (int) leadPt.downX)
                        .append(',').append(leadPt == null ? -1 : (int) leadPt.downY)
                        .append(" drag=").append(leadPt == null ? -1 : (int) leadPt.dragX)
                        .append(',').append(leadPt == null ? -1 : (int) leadPt.dragY);
            } catch (Throwable ignored) {
            }
            dbgDrawsMax = 0;
            dbgClampFrames = 0;
            dbgFrames = 0;
            dbgUnionResets = 0;
            for (int i = 0; i < count; i++) {
                float frac = y[i] / Math.max(1f, (float) getHeight());
                float f = (frac - 0.12f) / 0.80f;
                if (f < 0f) f = 0f;
                else if (f > 1f) f = 1f;
                float e = f * f * (3f - 2f * f);
                int hue9 = (int) (305f - 260f * e);
                sb.append("\n#").append(i)
                        .append(":").append((int) x[i])
                        .append(",").append((int) y[i])
                        .append(",").append((int) amp[i])
                        .append(",").append((int) (freq[i] * 100f))
                        .append(",").append((int) vr[i])
                        .append(",").append((int) pushOX[i])
                        .append(",").append((int) pushOY[i])
                        .append(",").append((int) rot[i])
                        .append(",").append((int) vy[i])
                        .append(",").append((int) rad[i])
                        .append(",").append(hue9)
                        .append(",").append(overPicture(i) ? 1 : 0);
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "stars: error";
        }
    }

    String debugFps() {
        try {
            long n = Math.min(frameCount, 120L);
            if (n < 2) return "0";
            int newest = (int) ((frameCount - 1) % 120);
            int oldest = (int) ((frameCount - n) % 120);
            long span = frameStamps[newest] - frameStamps[oldest];
            if (span <= 0) return "0";
            return Long.toString((n - 1) * 1000L / span);
        } catch (Throwable ignored) {
            return "?";
        }
    }

    private final Matrix drawMatrix = new Matrix();

    /** One drawBitmap with a composed matrix instead of
     *  save/translate/rotate/scale/restore per particle (240+260 a frame). */
    private void drawSprite(Canvas canvas, Bitmap bmp, float cx, float cy,
                            float degrees, float scale, Paint paint) {
        // pre* (not post*): post ops prepend (M' = Op*M), which
        // puts the outer translate innermost — the sprite centre
        // then lands at scale*(cx,cy) instead of (cx,cy), i.e.
        // pulled toward the origin by (1-scale) — invisible for
        // weather (scale ~1) but burst particles (scale ~0.3)
        // were drawn in the top-left corner instead of at the
        // finger (owner reports; confetti unaffected — it draws
        // via canvas.translate). pre* builds T*R*S*T(-o) as intended.
        Matrix m = drawMatrix;
        m.reset();
        m.preTranslate(cx, cy);
        m.preRotate(degrees);
        m.preScale(scale, scale);
        m.preTranslate(-SPRITE / 2f, -SPRITE / 2f);
        canvas.drawBitmap(bmp, m, paint);
    }

    /** True while something is actually animating and needs vsync frames.
     *  When false, onDraw sleeps to a 100 ms wake cadence (loader/typing
     *  polls and tweaks passes still run on wake) instead of invalidating
     *  every vsync for an empty transparent overlay. */
    private boolean needsFrame() {
        try {
            if (cfg.petOn && !pets.isEmpty()) return true;
            if (!pointers.isEmpty() || !overlays.isEmpty()
                    || !boomDots.isEmpty()) return true;
            if (cfg.videoFilter != 0 && hasPicture) return true;
            if (unfollowBtnShown) return true;
            // Weather (snow/rain/storm/fog/aurora/drones/matrix) always
            // animates unless the snowflake button suppressed it; cfg.snowOn
            // alone is only that button, NOT the weather master switch.
            if (cfg.weatherOn && !weatherSuppressed()
                    && !allParticlesSuppressed()) return true;
            if (flashLife > 0f) return true;
            for (int i = 0; i < BURST; i++) {
                if (blife[i] > 0f) return true;
            }
            for (int i = 0; i < BOLTS; i++) {
                if (boltLife[i] > 0f) return true;
            }
            for (int i = 0; i < FOGS; i++) {
                if (fogLife[i] > 0f) return true;
            }
            for (int i = 0; i < STORM_BOLTS; i++) {
                if (stormLife[i] > 0f) return true;
            }
            for (int i = 0; i < SPLASHES; i++) {
                if (splashLife[i] > 0f) return true;
            }
            for (int i = 0; i < RINGS; i++) {
                if (ringLife[i] > 0f) return true;
            }
            for (int i = 0; i < EXPLOSIONS; i++) {
                if (expLife[i] > 0f || expDelay[i] > 0f) return true;
            }
            for (int i = 0; i < EMBERS; i++) {
                if (emLife[i] > 0f) return true;
            }
            for (int i = 0; i < SHARDS; i++) {
                if (shLife[i] > 0f) return true;
            }
            for (int i = 0; i < CRACKS; i++) {
                if (crLife[i] > 0f) return true;
            }
        } catch (Throwable ignored) {
            return true;
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Only the front activity's layer draws (0.8.33): on
        // translucent screens (profile drawer, MargyT sheets) the
        // activity underneath stays resumed and its layer would
        // double-draw the weather (a visible extra pile of stars,
        // worst in the exposed strip) and could leak stars over
        // the front screen's video with stale zones. Clear so no
        // frozen frame of ours shows through the translucency.
        try {
            Activity fa = Plugin.frontActivity;
            if (fa != null && host.get() != fa) {
                canvas.drawColor(0, PorterDuff.Mode.CLEAR);
                return;
            }
        } catch (Throwable ignored) {
        }

        if (preDrawListener == null) attachPreDraw();

        long now = SystemClock.uptimeMillis();
        frameStamps[(int) (frameCount % 120)] = now;
        frameCount++;
        // Skipped/frozen frames still redraw the current state with dt = 0:
        // returning without drawing would clear the view (the old flicker).
        boolean frozen = cfg.saverFreeze && powerSaverOn(now);
        int skip = cfg.fpsChoice == 1 ? 1 : cfg.fpsChoice == 2 ? 3 : 0;
        boolean stepped = true;
        if (!frozen && skip > 0) {
            // Wrapped counter (0.8.53): no int overflow after ~a year.
            frameNo = (frameNo + 1) % (skip + 1);
            stepped = frameNo == 0;
        }

        frameNowMs = now; // per-frame clock for overPicture (0.8.51)
        // Diag (0.8.35): worst zone age at draw instants — if this
        // exceeds 3000, overPicture() expires and stars leak over
        // the video no matter what snapshots happen to catch.
        if (pictureGoodAt > 0) {
            long gap = now - pictureGoodAt;
            if (gap > dbgMaxPicGap) dbgMaxPicGap = gap;
        }
        look();
        updateUnfollowButton(now);

        float dt = !stepped || frozen || last == 0 ? 0f
                : Math.min(skip > 0 ? 0.05f * (skip + 1) : 0.05f,
                        Math.max(0f, (now - last) / 1000f));
        if (stepped && !frozen) last = now;
        else if (frozen) last = 0; // no unfreeze time-spike (0.8.53)
        // Burst/typing own cadence (0.8.52): same stepped scheme,
        // separate counters so Tap particles and Typing particles
        // (flagged in btyping) update at their own FPS settings.
        int bSkip = cfg.burstFpsChoice == 1 ? 1 : cfg.burstFpsChoice == 2 ? 3 : 0;
        boolean bStepped = true;
        if (!frozen && bSkip > 0) {
            burstFrameNo = (burstFrameNo + 1) % (bSkip + 1);
            bStepped = burstFrameNo == 0;
        }
        if (burstLast == 0 && !frozen) burstLast = now; // first frame inits clock (no dead step)
        float burstDt = !bStepped || frozen || burstLast == 0 ? 0f
                : Math.min(bSkip > 0 ? 0.05f * (bSkip + 1) : 0.05f,
                        Math.max(0f, (now - burstLast) / 1000f));
        if (bStepped && !frozen) burstLast = now;
        else if (frozen) burstLast = 0;
        int tSkip = cfg.typingFpsChoice == 1 ? 1 : cfg.typingFpsChoice == 2 ? 3 : 0;
        boolean tStepped = true;
        if (!frozen && tSkip > 0) {
            typingFrameNo = (typingFrameNo + 1) % (tSkip + 1);
            tStepped = typingFrameNo == 0;
        }
        if (typingLast == 0 && !frozen) typingLast = now;
        float typingDt = !tStepped || frozen || typingLast == 0 ? 0f
                : Math.min(tSkip > 0 ? 0.05f * (tSkip + 1) : 0.05f,
                        Math.max(0f, (now - typingLast) / 1000f));
        if (tStepped && !frozen) typingLast = now;
        else if (frozen) typingLast = 0;
        t += dt;
        updateOverlays(dt);
        updatePet(now, dt);
        reapplyMyAvatar();

        // The mod stores the settings but does not always tell the plugin, so
        // look at them now and then; they are in memory, this is cheap.
        if (loader != null && now - reread > 500) {
            reread = now;
            try {
                loader.run();
            } catch (Throwable thrown) {
                String key = thrown.getClass().getSimpleName()
                        + ": " + thrown.getMessage();
                if (!key.equals(lastLoaderError)
                        || now - lastLoaderErrorAt > 30000) {
                    lastLoaderError = key;
                    lastLoaderErrorAt = now;
                    Plugin.diagLog(Plugin.SCREENLOG_ERROR, "load: " + key);
                }
            }
        }

        if ((cfg.typingBurst || cfg.eraseBurst) && now - lastTypeCheck > 100) {
            lastTypeCheck = now;
            pollTyping();
        }

        // While fingers are dragged, leave a trail of the same burst
        // particles wherever each finger goes, not only on the first tap.
        if (cfg.burst && cfg.burstTrail && !pointers.isEmpty()) {
            float step = density() * cfg.trailSpacing;
            for (java.util.Map.Entry<Integer, Pt> e : pointers.entrySet()) {
                Pt pt = e.getValue();
                if (!pt.dragPending) continue;
                if (!pt.hasTrail) {
                    pt.trailX = pt.dragX;
                    pt.trailY = pt.dragY;
                    pt.hasTrail = true;
                }
                float dx = pt.dragX - pt.trailX;
                float dy = pt.dragY - pt.trailY;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                int guard = 0;
                while (dist >= step && guard < 8) {
                    guard++;
                    pt.trailX += dx / dist * step;
                    pt.trailY += dy / dist * step;
                    trail(pt.trailX, pt.trailY, e.getKey());
                    dx = pt.dragX - pt.trailX;
                    dy = pt.dragY - pt.trailY;
                    dist = (float) Math.sqrt(dx * dx + dy * dy);
                }
                if (dist < step) pt.dragPending = false;
            }
            syncLeadPointer();
        }

        if (count != wantedCount()) reset();
        rescaleForMainSize();
        rescaleForWeatherSpeed();
        if (cfg.activeMode != seenMode) reset();
        if (count == 0) reset();
        if (count == 0) return;

        float d = density();
        int alpha = Math.max(6, Math.min(255, cfg.alpha * 255 / 100));
        int colour = cfg.colourValue();
        if (tint == null || tinted != colour) {
            tinted = colour;
            tint = new PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN);
        }
        int burstColour = cfg.burstColourValue();
        if (burstTint == null || burstTinted != burstColour) {
            burstTinted = burstColour;
            burstTint = new PorterDuffColorFilter(burstColour, PorterDuff.Mode.SRC_IN);
        }
        int burstAlpha = Math.max(6, Math.min(255, cfg.burstAlpha * 255 / 100));

        canvas.save();

        float wind = d * (14f * (float) Math.sin(t * 0.11f) + 6f * (float) Math.sin(t * 0.29f))
                * (cfg.wind / 100f);
        if (cfg.gusts) {
            float g = 0.75f + 0.45f * (float) Math.sin(t * 0.23f)
                    + 0.3f * (float) Math.sin(t * 0.07f + 1.3f);
            wind *= Math.max(0.15f, g);
        }
        if (cfg.tiltWind && hasGyro) {
            wind += gyroFallX * d * 240f * (cfg.wind / 100f);
        }

        float rainDx = 0f;
        float rainDy = 1f;
        float rainBaseRot = 0f;
        switch (cfg.rainDir) {
            case 1:
                rainDy = -1f;
                rainBaseRot = 180f;
                break;
            case 2:
                rainDx = 1f;
                rainDy = 0f;
                rainBaseRot = 90f;
                break;
            case 3:
                rainDx = -1f;
                rainDy = 0f;
                rainBaseRot = -90f;
                break;
            case 4:
                rainDx = 0.7071f;
                rainDy = 0.7071f;
                rainBaseRot = 45f;
                break;
            case 5:
                rainDx = -0.7071f;
                rainDy = 0.7071f;
                rainBaseRot = -45f;
                break;
            default:
                break;
        }

        // Finger velocity for the touch-push springs (px/s, clamped).
        float fingerVX = 0f;
        float fingerVY = 0f;
        if (cfg.touchPush && pointerDown) {
            if (prevDragValid && dt > 0f) {
                fingerVX = (dragX - prevDragX) / dt;
                fingerVY = (dragY - prevDragY) / dt;
                float fv = (float) Math.sqrt(fingerVX * fingerVX
                        + fingerVY * fingerVY);
                float fvMax = d * 4200f;
                if (fv > fvMax && fv > 0.01f) {
                    fingerVX *= fvMax / fv;
                    fingerVY *= fvMax / fv;
                }
            }
            prevDragX = dragX;
            prevDragY = dragY;
            prevDragValid = true;
        } else {
            prevDragValid = false;
        }

        if (!cfg.pinDraw && (!pinSegs.isEmpty() || !pinDots.isEmpty())) {
            pinSegs.clear();
            pinDots.clear();
        }

        // "All particles" includes the background weather itself.
        boolean weatherOff = !cfg.weatherOn || weatherSuppressed()
                || allParticlesSuppressed();
        boolean particlesOff = allParticlesSuppressed();
        if (dbgDrawsFrame > dbgDrawsMax) dbgDrawsMax = dbgDrawsFrame;
        dbgDrawsFrame = 0;
        dbgFrames++;
        if (pictureClamped) dbgClampFrames++;
        // Hard guarantee (0.8.39): clip the canvas to OUTSIDE the
        // picture/player zones for the whole weather loop, so no
        // weather glyph can paint over the video even if a zone
        // update lands mid-frame (the leak mechanism that survived
        // every logic-level fix). Same rects + margin as
        // overPicture; burst/typing particles below stay unclipped.
        canvas.save();
        long nowC = frameNowMs > 0 ? frameNowMs : SystemClock.uptimeMillis();
        boolean picFreshC = hasPicture && pictureGoodAt > 0
                && nowC - pictureGoodAt <= 3000;
        boolean pbFreshC = lastPlayerBox != null && pbGoodAt > 0
                && nowC - pbGoodAt <= 3000;
        if (!cfg.overVideo && (picFreshC || pbFreshC)) {
            float mgn = d * 4f; // matches overPicture margin (0.8.45)
            // Two SEPARATE clips, intersected: a single even-odd
            // path with two overlapping holes would count the
            // overlap region as filled (outer + 2 holes = odd)
            // and fail to exclude it — the 0.8.39 clip bug found
            // on device (stars still showed over the video).
            // Hole 1: effective frame (picture union fresh
            // adapted box, bottom clamp-cut) — same rects as
            // overPicture (0.8.42), only when the frame is fresh.
            if (picFreshC) {
            float f0 = picture[0], f1 = picture[1];
            float f2 = picture[2], f3 = picture[3];
            if (lastAdaptedBox != null
                    && SystemClock.uptimeMillis() - lastAdaptedAt <= 2500) {
                if (lastAdaptedBox[0] < f0) f0 = lastAdaptedBox[0];
                if (lastAdaptedBox[1] < f1) f1 = lastAdaptedBox[1];
                if (lastAdaptedBox[2] > f2) f2 = lastAdaptedBox[2];
                if (!pictureClamped && lastAdaptedBox[3] > f3) {
                    f3 = lastAdaptedBox[3];
                }
            }
            clipHolePath.reset();
            clipHolePath.setFillType(Path.FillType.EVEN_ODD);
            clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
            clipHolePath.addRect(f0 - mgn, f1 - mgn,
                    f2 + mgn, f3 + mgn, Path.Direction.CW);
            canvas.clipPath(clipHolePath);
            }
            // Hole 2: player box ONLY as fallback when no fresh
            // frame (0.8.42/0.8.51) — as a second zone it blocked
            // letterbox bars and the comments panel.
            if (!picFreshC && pbFreshC) {
                clipHolePath.reset();
                clipHolePath.setFillType(Path.FillType.EVEN_ODD);
                clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
                clipHolePath.addRect(lastPlayerBox[0] - mgn,
                        lastPlayerBox[1] - mgn, lastPlayerBox[2] + mgn,
                        lastPlayerBox[3] + mgn, Path.Direction.CW);
                canvas.clipPath(clipHolePath);
            }
        }
        for (int i = 0; i < count && !weatherOff; i++) {
            if (cfg.activeMode >= 3 && cfg.activeMode != 7 && cfg.activeMode != 8 && cfg.activeMode != 9 && cfg.activeMode != 10) continue; // fog/aurora/drones/matrix draw their own scenery
            boolean rainMode = (cfg.activeMode == 1 || cfg.activeMode == 2);
            boolean fallMode = rainMode || cfg.activeMode == 0;
            if (dt > 0f) {
                if (rainMode) {
                    x[i] += (rainDx * vy[i] + wind * 0.7f
                            + rainDy * vy[i] * tilt[i] * 0.35f) * dt;
                    y[i] += (rainDy * vy[i]
                            - rainDx * vy[i] * tilt[i] * 0.35f) * dt;
                    if (cfg.rainShape >= 2) rot[i] += vr[i] * dt;
                } else if (cfg.activeMode == 8) {
                    // Fireflies wander on a Lissajous-like path.
                    x[i] += ((float) Math.sin(t * freq[i] * 6.2831853f + ph[i]) * amp[i]
                            + wind * 0.25f) * dt;
                    y[i] += (float) Math.cos(t * freq[i] * 4.398f + ph[i] * 1.7f)
                            * amp[i] * 0.55f * dt;
                } else if (fallMode) {
                    // Rain/storm along the fall direction; snow
                    // ALWAYS straight down (0.8.42: the rain
                    // direction setting no longer applies to snow
                    // — it flew up/sideways/diagonally with it).
                    // Sway across the fall direction stays.
                    // (Stars never reach this branch — see 9/10.)
                    float fdx = rainMode ? rainDx : 0f;
                    float fdy = rainMode ? rainDy : 1f;
                    float sway = (float) Math.sin(t * freq[i] * 6.2831853f + ph[i]) * amp[i];
                    // Snow calming (0.8.46): this branch is snow-only
                    // (rain handled above) — gentler wind drift and
                    // sway so flakes drift down instead of flying
                    // sideways (owner report).
                    x[i] += (fdx * vy[i] + wind * 0.5f - fdy * sway * 0.55f) * dt;
                    y[i] += (fdy * vy[i] + fdx * sway) * dt;
                    rot[i] += vr[i] * dt;
                } else if (cfg.activeMode == 9 || cfg.activeMode == 10) {
                    // Stars fall purely vertically (since 0.8.23, made
                    // airtight in 0.8.25): no sway, no wind, no spin —
                    // x never changes here and touch-push is zeroed
                    // below, so they cannot drift sideways like snow.
                    y[i] += vy[i] * dt;
                    rot[i] = 0f;
                    pushOX[i] = 0f;
                    pushOY[i] = 0f;
                    pushOVX[i] = 0f;
                    pushOVY[i] = 0f;
                } else {
                    y[i] += vy[i] * dt;
                    x[i] += ((float) Math.sin(t * freq[i] * 6.2831853f + ph[i]) * amp[i] + wind) * dt;
                    rot[i] += vr[i] * dt;
                }
                // Touch-push spring: finger within 120dp pushes the particle
                // away (plus a share of the finger's own velocity, so a
                // swipe shoves particles sideways); spring pulls it home.
                // Star modes (9/10) are exempt since 0.8.25: a finger
                // shove during a feed scroll must not move them sideways —
                // they fall purely down (offsets were zeroed above).
                {
                    float pox = pushOX[i];
                    float poy = pushOY[i];
                    float povx = pushOVX[i];
                    float powy = pushOVY[i];
                    if (cfg.touchPush && pointerDown
                            && cfg.activeMode != 9 && cfg.activeMode != 10) {
                        float dxp = x[i] + pox - dragX;
                        float dyp = y[i] + poy - dragY;
                        float radius = d * 120f;
                        float distSq = dxp * dxp + dyp * dyp;
                        if (distSq < radius * radius) {
                            float dist = (float) Math.sqrt(distSq);
                            if (dist > 0.01f) {
                                float k = 1f - dist / radius;
                                float acc = d * 3400f * k * k;
                                // Snow gets no finger-velocity shove
                                // (0.8.46): during feed scrolls it flew
                                // sideways/up with the flick. The
                                // proximity spring above still applies.
                                float fvShare = cfg.activeMode == 0 ? 0f : 3.2f;
                                povx += (dxp / dist * acc
                                        + fingerVX * fvShare * k) * dt;
                                powy += (dyp / dist * acc
                                        + fingerVY * fvShare * k) * dt;
                            }
                        }
                    }
                    povx += (-pox * 42f - povx * 6f) * dt;
                    powy += (-poy * 42f - powy * 6f) * dt;
                    pox += povx * dt;
                    poy += powy * dt;
                    float maxOff = d * 280f;
                    if (pox > maxOff) pox = maxOff;
                    else if (pox < -maxOff) pox = -maxOff;
                    if (poy > maxOff) poy = maxOff;
                    else if (poy < -maxOff) poy = -maxOff;
                    pushOX[i] = pox;
                    pushOY[i] = poy;
                    pushOVX[i] = povx;
                    pushOVY[i] = powy;
                }
            }

            boolean exited;
            if (rainMode) {
                switch (cfg.rainDir) {
                    case 1:
                        exited = y[i] < rad[i] * 0.8f;
                        break;
                    case 2:
                        exited = x[i] > w - rad[i] * 0.8f;
                        break;
                    case 3:
                        exited = x[i] < rad[i] * 0.8f;
                        break;
                    case 4:
                        exited = x[i] > w - rad[i] * 0.8f || y[i] > h - rad[i] * 0.8f;
                        break;
                    case 5:
                        exited = x[i] < rad[i] * 0.8f || y[i] > h - rad[i] * 0.8f;
                        break;
                    default:
                        exited = y[i] > h - rad[i] * 0.8f;
                        break;
                }
            } else if (cfg.activeMode == 8) {
                exited = x[i] < -rad[i] * 3f || x[i] > w + rad[i] * 3f
                        || y[i] < -rad[i] * 3f || y[i] > h + rad[i] * 3f;
            } else {
                exited = y[i] > h - rad[i] * 0.8f;
            }
            if (exited) {
                if (rainMode && cfg.rainShape == 1 && cfg.rainDir <= 1
                        && (cfg.overVideo || !overPicture(i))) {
                    float sy = cfg.rainDir == 1 ? Math.max(y[i], 1f)
                            : Math.min(y[i], h - 1f);
                    spawnSplash(x[i], sy);
                }
                spawn(i, w, h, cfg.activeMode == 8);
            }
            if (!rainMode || cfg.rainDir == 0) {
                if (x[i] < -rad[i] * 3f) x[i] = w + rad[i];
                else if (x[i] > w + rad[i] * 3f) x[i] = -rad[i];
            }

            int a = (int) (fade[i] * alpha);
            if (!cfg.overVideo && overPicture(i)) continue;
            if (a <= 2) continue;
            dbgDrawnIdx[dbgDrawnPos++ % 16] = i;
            dbgDrawsFrame++;
            int pc = cfg.colour >= 6 ? tintColour(cfg.colour, tintIdx[i]) : colour;
            if (cfg.activeMode == 9) {
                // Pastel stars: hue by screen height, measured from
                // the reference: ~305deg magenta holding at the top,
                // easing through blue/green to ~45deg yellow at the
                // bottom (smoothstep over frac 0.12..0.92), plus a
                // small per-particle offset against lockstep.
                float frac = y[i] / Math.max(1f, (float) h);
                float f = (frac - 0.12f) / 0.80f;
                if (f < 0f) f = 0f;
                else if (f > 1f) f = 1f;
                float e = f * f * (3f - 2f * f);
                float hue = 305f - 260f * e + ((tintIdx[i] % 5) - 2) * 6f;
                pc = pastelHue(hue);
            } else if (cfg.activeMode == 10) {
                // Star rain shimmer (measured): hue cycles forward
                // ~300deg/s per star from a random base, brightness
                // pulses ~2-3x with a per-star rate. Hue quantized
                // to 4deg steps so the colour-filter cache is bounded.
                float hueDeg = tintIdx[i] * 30f + ph[i] * 57.29578f + t * 300f;
                float q = Math.round(hueDeg / 4f) * 4f % 360f;
                if (q < 0f) q += 360f;
                pc = neonHue(q);
                float pulse = 0.5f + 0.5f * (float) Math.sin(
                        t * (4.5f + (tintIdx[i] % 5) * 1.3f) + ph[i] * 7f);
                a = (int) (a * (0.32f + 0.68f * pulse));
                if (a <= 2) continue;
            }
            if (cfg.twinkle && cfg.activeMode != 9 && cfg.activeMode != 10) {
                float target = 0.5f + 0.5f * (float) Math.sin(t * 1.1f + ph[i] * 5f);
                float k = Math.min(1f, dt * 3.5f);
                twSmooth[i] += (target - twSmooth[i]) * k;
                float tw = twSmooth[i];
                int twc = cfg.twinkleColour >= 6
                        ? tintColour(cfg.twinkleColour, twIdx[i])
                        : cfg.paletteValue(cfg.twinkleColour);
                float q = Math.round(tw * 31f) / 31f;
                pc = blendColour(pc, twc, q);
                a = (int) (a * (0.72f + 0.28f * tw));
                if (a <= 2) continue;
            }

            if ((cfg.activeMode == 1 || cfg.activeMode == 2)) {
                paint.setColorFilter(null);
                paint.setColor(pc);
                paint.setAlpha(a);
                if (cfg.rainShape == 1) {
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(x[i] + pushOX[i], y[i] + pushOY[i], Math.max(1f, rad[i] * 1.6f), paint);
                } else if (cfg.rainShape >= 2) {
                    int kind = cfg.rainShape == 2 ? 2 : cfg.rainShape == 3 ? 5
                            : cfg.rainShape == 5 ? EMOJI_KIND : 1;
                    Bitmap rainSprite = kind == EMOJI_KIND
                            ? emojiSprite(emojiIdx[i]) : sprite(kind);
                    if (rainSprite != null) {
                        paint.setColorFilter(kind == EMOJI_KIND ? null
                                : ((cfg.twinkle || cfg.colour >= 6) ? filterFor(pc) : tint));
                        paint.setStyle(Paint.Style.FILL);
                        drawSprite(canvas, rainSprite,
                                x[i] + pushOX[i], y[i] + pushOY[i],
                                keyframeAngle(rot[i])
                                        + tilt[i] * 57.29578f + rainBaseRot,
                                rad[i] * 2.4f / SR, paint); // rain rad is tiny vs streak length
                    }
                } else {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(rad[i]);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    canvas.drawLine(x[i] + pushOX[i] - rainDx * len[i]
                                    + rainDy * len[i] * tilt[i],
                            y[i] + pushOY[i] - rainDy * len[i]
                                    - rainDx * len[i] * tilt[i],
                            x[i] + pushOX[i], y[i] + pushOY[i], paint);
                }
                continue;
            }

            int drawKind = kind[i];
            if (cfg.activeMode == 7) {
                drawKind = 6; // leaves: always the leaf sprite (Snow Shape row is hidden)
            }
            if (cfg.activeMode == 9) {
                drawKind = 13; // pastel stars: always filled
            } else if (cfg.activeMode == 10) {
                drawKind = tintIdx[i] % 4 == 0 ? 13 : 14; // star rain: mostly outlined
            }
            float drawScale = rad[i] / SR;
            if (drawKind != 0 && drawKind != EMOJI_KIND) {
                // Stroked shapes (snowflake/star/diamond/...) vanish at
                // small scales — draw them a bit larger than the dot.
                drawScale *= 1.35f;
            }
            if (cfg.activeMode == 8) {
                float pulse = 0.55f + 0.45f
                        * (float) Math.sin(t * 2.2f + ph[i] * 7f);
                a = (int) (a * pulse);
                if (a <= 2) continue;
                drawKind = 0; // fireflies are glowing dots
                drawScale = rad[i] * 3f / SR;
            }
            Bitmap sprite = drawKind == EMOJI_KIND
                    ? emojiSprite(emojiIdx[i]) : sprite(drawKind);
            if (sprite == null) continue;
            paint.setColorFilter(drawKind == EMOJI_KIND ? null
                    : ((cfg.twinkle || cfg.colour >= 6 || cfg.activeMode == 9
                            || cfg.activeMode == 10) ? filterFor(pc) : tint));
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(a);
            if (cfg.activeMode == 10) {
                // Neon halo under Star rain (the reference stars glow;
                // a scaled, faint copy of the sprite fakes the bloom).
                paint.setAlpha((int) (a * 0.32f));
                drawSprite(canvas, sprite,
                        x[i] + pushOX[i], y[i] + pushOY[i], rot[i],
                        drawScale * 1.55f, paint);
                paint.setAlpha(a);
            }
            drawSprite(canvas, sprite,
                    x[i] + pushOX[i], y[i] + pushOY[i], rot[i], drawScale, paint);
        }

        for (int i = 0; i < SPLASHES && !weatherOff; i++) {
            if (splashLife[i] <= 0f) continue;
            splashLife[i] -= dt;
            if (splashLife[i] <= 0f) continue;
            float prog = 1f - splashLife[i] / splashFull[i];
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, d * 1.2f));
            paint.setColor(colour);
            paint.setAlpha((int) ((1f - prog) * alpha));
            canvas.drawCircle(splashX[i], splashY[i], d * (2f + Ease.outCubic(prog) * 12f), paint);
        }

        if (!weatherOff && cfg.activeMode == 3) {
            if (!weatherFogInit) {
                for (int i = 0; i < WEATHER_FOGS; i++) {
                    wFogX[i] = rnd.nextFloat() * w;
                    wFogY[i] = rnd.nextFloat() * h;
                    wFogR[i] = d * (45f + rnd.nextFloat() * 95f);
                    wFogSpeed[i] = d * (4f + rnd.nextFloat() * 10f);
                }
                weatherFogInit = true;
            }
            canvas.save();
            if (hasPicture) {
                clipHolePath.reset();
                clipHolePath.setFillType(Path.FillType.EVEN_ODD);
                clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
                clipHolePath.addRect(picture[0], picture[1], picture[2], picture[3], Path.Direction.CW);
                canvas.clipPath(clipHolePath);
            }
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(colour);
            paint.setAlpha(Math.max(2, (int) (alpha * 0.16f
                    * (cfg.fogOpacity / 100f))));
            int fogN = Math.max(1, Math.round(WEATHER_FOGS
                    * (cfg.fogDensity / 100f)));
            for (int i = 0; i < fogN; i++) {
                if (dt > 0f) {
                    wFogX[i] += (wFogSpeed[i] + wind * 0.35f) * dt;
                    if (wFogX[i] > w + wFogR[i]) {
                        wFogX[i] = -wFogR[i];
                        wFogOX[i] = 0f;
                        wFogOVX[i] = 0f;
                    } else if (wFogX[i] < -wFogR[i]) {
                        wFogX[i] = w + wFogR[i];
                        wFogOX[i] = 0f;
                        wFogOVX[i] = 0f;
                    }
                    // Touch-push spring, slower/heavier than particles:
                    // influence radius is the puff radius plus 90dp.
                    float foX = wFogOX[i];
                    float foY = wFogOY[i];
                    float fovX = wFogOVX[i];
                    float fovY = wFogOVY[i];
                    if (cfg.touchPush && pointerDown) {
                        float dxp = wFogX[i] + foX - dragX;
                        float dyp = wFogY[i] + foY - dragY;
                        float radius = wFogR[i] + d * 90f;
                        float distSq = dxp * dxp + dyp * dyp;
                        if (distSq < radius * radius) {
                            float dist = (float) Math.sqrt(distSq);
                            if (dist > 0.01f) {
                                float k = 1f - dist / radius;
                                float acc = d * 900f * k * k;
                                fovX += (dxp / dist * acc
                                        + fingerVX * 1.6f * k) * dt;
                                fovY += (dyp / dist * acc
                                        + fingerVY * 1.6f * k) * dt;
                            }
                        }
                    }
                    fovX += (-foX * 10f - fovX * 3.2f) * dt;
                    fovY += (-foY * 10f - fovY * 3.2f) * dt;
                    foX += fovX * dt;
                    foY += fovY * dt;
                    float maxOff = d * 260f;
                    if (foX > maxOff) foX = maxOff;
                    else if (foX < -maxOff) foX = -maxOff;
                    if (foY > maxOff) foY = maxOff;
                    else if (foY < -maxOff) foY = -maxOff;
                    wFogOX[i] = foX;
                    wFogOY[i] = foY;
                    wFogOVX[i] = fovX;
                    wFogOVY[i] = fovY;
                }
                canvas.drawCircle(wFogX[i] + wFogOX[i],
                        wFogY[i] + wFogOY[i], wFogR[i], paint);
            }
            canvas.restore();
        }

        if (!weatherOff && cfg.activeMode == 4) {
            canvas.save();
            if (hasPicture) {
                clipHolePath.reset();
                clipHolePath.setFillType(Path.FillType.EVEN_ODD);
                clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
                clipHolePath.addRect(picture[0], picture[1], picture[2], picture[3], Path.Direction.CW);
                canvas.clipPath(clipHolePath);
            }
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int band = 0; band < 3; band++) {
                auroraPath.reset();
                float baseY = h * (0.10f + 0.085f * band);
                float amp = d * (16f + 8f * band);
                float step = d * 14f;
                boolean first = true;
                float at = t * (cfg.auroraSpeed / 100f);
                for (float x = -step; x <= w + step; x += step) {
                    float y = baseY
                            + (float) Math.sin(x * 0.008f + at * (0.3f + 0.12f * band) + band * 2.1f) * amp
                            + (float) Math.sin(x * 0.021f - at * 0.45f) * d * 5f;
                    if (first) {
                        auroraPath.moveTo(x, y);
                        first = false;
                    } else {
                        auroraPath.lineTo(x, y);
                    }
                }
                int bc = band == 0 ? 0xFF39FF88 : band == 1 ? 0xFF33E0FF : 0xFF9A5CFF;
                float pulse = 0.75f + 0.25f * (float) Math.sin(at * 0.35f + band * 1.7f);
                int aa = (int) ((74f - 15f * band) * pulse * (0.3f + 0.7f * cfg.alpha / 100f));
                paint.setColor(bc);
                paint.setAlpha(Math.max(0, Math.min(255, aa)));
                paint.setStrokeWidth(d * (34f - 7f * band));
                canvas.drawPath(auroraPath, paint);
            }
            canvas.restore();
        }

        if (!weatherOff && cfg.activeMode == 5) {
            if (!dronesInit) {
                for (int i = 0; i < DRONES; i++) {
                    droneX[i] = rnd.nextFloat() * w;
                    droneY[i] = h * (0.08f + rnd.nextFloat() * 0.8f);
                    droneScale[i] = 0.55f + rnd.nextFloat() * 0.95f;
                    droneSpeed[i] = d * (14f + rnd.nextFloat() * 30f);
                    dronePhase[i] = rnd.nextFloat() * 6.2831853f;
                    droneDir[i] = rnd.nextFloat() < 0.5f ? -1 : 1;
                }
                dronesInit = true;
            }
            canvas.save();
            if (hasPicture) {
                clipHolePath.reset();
                clipHolePath.setFillType(Path.FillType.EVEN_ODD);
                clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
                clipHolePath.addRect(picture[0], picture[1], picture[2], picture[3], Path.Direction.CW);
                canvas.clipPath(clipHolePath);
            }
            for (int i = 0; i < droneActiveCount(); i++) {
                if (droneState[i] == 2) {
                    droneRespawnT[i] -= dt;
                    if (droneRespawnT[i] <= 0f) {
                        float span = 90f * d * droneScale[i];
                        droneX[i] = droneDir[i] > 0 ? -span : w + span;
                        droneY[i] = h * (0.08f + rnd.nextFloat() * 0.8f);
                        droneState[i] = 0;
                        droneFallV[i] = 0f;
                        droneRot[i] = 0f;
                    } else {
                        continue;
                    }
                }
                float u = droneScale[i] * d * 1.25f;
                float cy;
                int droneAlpha = alpha;
                if (droneState[i] == 1) {
                    if (dt > 0f) {
                        droneFallV[i] += 700f * d * dt;
                        droneY[i] += droneFallV[i] * dt;
                        droneX[i] += droneDir[i] * 24f * d * dt;
                        droneRot[i] += 5f * dt;
                        if (rnd.nextFloat() < 0.35f) {
                            spawnEmbers(droneX[i], droneY[i], 0.15f, 0.9f, 1);
                        }
                        if (droneY[i] > h + 50f * u) {
                            droneState[i] = 2;
                            droneRespawnT[i] = 1.2f + rnd.nextFloat() * 2.5f;
                            continue;
                        }
                    }
                    cy = droneY[i];
                    if (cy > h * 0.85f) {
                        droneAlpha = (int) (alpha * Math.max(0f, (h - cy) / (h * 0.15f)));
                    }
                    canvas.save();
                    canvas.translate(droneX[i], cy);
                    canvas.rotate(droneRot[i]);
                    drawDroneByShape(canvas, 0f, 0f, u, dronePhase[i], droneDir[i], droneAlpha);
                    canvas.restore();
                } else {
                    if (dt > 0f) {
                        droneX[i] += droneDir[i] * (droneSpeed[i] + wind * 0.15f) * dt;
                        float span = 90f * d * droneScale[i];
                        if (droneDir[i] > 0 && droneX[i] > w + span) droneX[i] = -span;
                        else if (droneDir[i] < 0 && droneX[i] < -span) droneX[i] = w + span;
                    }
                    cy = droneY[i] + (float) Math.sin(t * 1.3f + dronePhase[i]) * d * 7f;
                    drawDroneByShape(canvas, droneX[i], cy, u, dronePhase[i],
                            droneDir[i], droneAlpha);
                }
            }
            canvas.restore();
        }

        for (int i = 0; i < FOGS && !particlesOff; i++) {
            if (fogLife[i] <= 0f) continue;
            fogLife[i] -= dt;
            if (fogLife[i] <= 0f) continue;
            float prog = 1f - fogLife[i] / fogFull[i];
            float env = (float) Math.sin(Math.PI * prog);
            int fa = (int) (burstAlpha * env * 0.35f);
            if (fa <= 2) continue;
            int fogColour = fogChoice[i] >= 6
                    ? tintColour(fogChoice[i], fogTint[i]) : cfg.paletteValue(fogChoice[i]);
            paint.setColorFilter(null);
            paint.setColor(fogColour);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(fa);
            canvas.drawCircle(fogX[i], fogY[i], fogR[i] * (1f + prog * 2.2f), paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(burstColour);
        paint.setAlpha(200);
        // Tilt wind must not affect (or even wake the gyro for)
        // the star modes: hidden there since 0.8.31/0.8.32.
        ensureGyro(cfg.burstBehaviour == 2
                || (cfg.tiltWind && cfg.activeMode != 9
                        && cfg.activeMode != 10));
        ensureShake(cfg.shakeShatter);
        float gravScale = cfg.burstGravity / 100f;
        float gravX = 0f;
        float gravY = 900f * d * gravScale;
        if (cfg.burstBehaviour == 2 && hasGyro) {
            float tx = 0.65f * gyroFallX;
            float ty = 0.65f + 0.65f * gyroFallY;
            float glen = (float) Math.sqrt(tx * tx + ty * ty);
            if (glen > 0.01f) {
                gravX = 900f * d * gravScale * tx / glen;
                gravY = 900f * d * gravScale * ty / glen;
            }
        }
        canvas.restore(); // pop the weather clip (0.8.39)
        for (int i = 0; i < BURST && !particlesOff; i++) {
            float bdt = btyping[i] ? typingDt : burstDt; // 0.8.52 per-origin cadence
            if (blife[i] <= 0f) continue;
            blife[i] -= bdt;
            if (bdt > 0f) {
                if (bkind[i] == CONFETTI_KIND) {
                    float drag = Math.max(0f, 1f - 1.2f * bdt);
                    bvx[i] *= drag;
                    bvy[i] = bvy[i] * drag + d * 160f * bdt;
                    bx[i] += (bvx[i]
                            + (float) Math.sin(t * 9f + i * 1.7f) * d * 36f) * bdt;
                    by[i] += bvy[i] * bdt;
                    brot[i] += bvr[i] * bdt;
                } else if (bkind[i] == BUBBLE_KIND) {
                    float drag = Math.max(0f, 1f - 0.8f * bdt);
                    bvx[i] *= drag;
                    bvy[i] = bvy[i] * drag - d * 300f * bdt;
                    bx[i] += (bvx[i]
                            + (float) Math.sin(t * 5f + i * 2.3f) * d * 22f) * bdt;
                    by[i] += bvy[i] * bdt;
                    brot[i] += bvr[i] * bdt * 0.3f;
                } else {
                    if (cfg.burstBehaviour == 1) {
                        float drag = Math.max(0f, 1f - 1.6f * bdt);
                        bvx[i] *= drag;
                        bvy[i] *= drag;
                    } else {
                        bvx[i] += gravX * bdt;
                        bvy[i] += gravY * bdt;
                    }
                    bx[i] += bvx[i] * bdt;
                    by[i] += bvy[i] * bdt;
                    brot[i] += bvr[i] * bdt;
                }
            }
            float part = bfull[i] > 0f ? Math.max(0f, blife[i] / bfull[i]) : 0f;
            float easedPart = Ease.smooth(part);
            int ba = (int) (easedPart * burstAlpha);
            if (ba <= 2) continue;
            if (bkind[i] == CONFETTI_KIND) {
                paint.setColorFilter(null);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(tintColour(bchoice[i], btint[i]));
                paint.setAlpha(ba);
                float cw = brad[i] * (0.55f + 0.45f * easedPart) * 1.6f;
                float ch = cw * 0.62f;
                canvas.save();
                canvas.translate(bx[i], by[i]);
                canvas.rotate(brot[i]);
                canvas.drawRect(-cw, -ch, cw, ch, paint);
                canvas.restore();
                paint.setAlpha(255);
                continue;
            }
            Bitmap burstSprite = bkind[i] == EMOJI_KIND
                    ? emojiSprite(bemojiIdx[i]) : sprite(bkind[i]);
            if (burstSprite == null) continue;
            paint.setColorFilter(bkind[i] == EMOJI_KIND ? null : (bchoice[i] >= 6
                    ? filterFor(tintColour(bchoice[i], btint[i]))
                    : (bchoice[i] == cfg.burstColour ? burstTint
                            : filterFor(cfg.paletteValue(bchoice[i])))));
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(ba);
            float bk = brad[i] / SR * (0.55f + 0.45f * easedPart);
            drawSprite(canvas, burstSprite, bx[i], by[i], brot[i], bk, paint);
        }

        for (int i = 0; i < BOLTS && !particlesOff; i++) {
            if (boltLife[i] <= 0f) continue;
            boltLife[i] -= dt;
            if (boltLife[i] <= 0f) continue;
            float part = boltLife[i] / boltFull[i];
            int ba = (int) (part * burstAlpha);
            if (ba <= 2) continue;
            int boltColour = boltChoice[i] >= 6
                    ? tintColour(boltChoice[i], boltTint[i]) : cfg.paletteValue(boltChoice[i]);
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(boltColour);
            paint.setAlpha(ba);
            paint.setStrokeWidth(d * (1.2f + 1.6f * part));
            for (int j = 0; j < BOLT_POINTS - 1; j++) {
                canvas.drawLine(boltOx[i] + boltPts[i][j * 2], boltOy[i] + boltPts[i][j * 2 + 1],
                        boltOx[i] + boltPts[i][j * 2 + 2], boltOy[i] + boltPts[i][j * 2 + 3], paint);
            }
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha((int) (ba * 0.7f));
            paint.setStrokeWidth(Math.max(1f, d * (0.5f + 0.7f * part)));
            for (int j = 0; j < BOLT_POINTS - 1; j++) {
                canvas.drawLine(boltOx[i] + boltPts[i][j * 2], boltOy[i] + boltPts[i][j * 2 + 1],
                        boltOx[i] + boltPts[i][j * 2 + 2], boltOy[i] + boltPts[i][j * 2 + 3], paint);
            }
        }

        for (int i = 0; i < RINGS && !particlesOff; i++) {
            if (ringLife[i] <= 0f) continue;
            ringLife[i] -= dt;
            if (ringLife[i] <= 0f) continue;
            float part = ringLife[i] / ringFull[i];
            float prog = 1f - part;
            int ra = (int) (part * burstAlpha);
            if (ra <= 2) continue;
            int ringColour = ringChoice[i] >= 6
                    ? tintColour(ringChoice[i], ringTint[i]) : cfg.paletteValue(ringChoice[i]);
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(ringColour);
            paint.setAlpha(ra);
            paint.setStrokeWidth(d * (1f + 3f * part));
            canvas.drawCircle(ringX[i], ringY[i], ringMax[i] * (0.15f + 0.85f * Ease.outCubic(prog)), paint);
        }

        for (int i = 0; i < EXPLOSIONS && !particlesOff; i++) {
            if (expDelay[i] > 0f) {
                expDelay[i] -= dt;
                if (expDelay[i] > 0f) continue;
                spawnEmbers(expX[i], expY[i], expSpeed[i], expSpeed[i], expEmbers[i]);
            }
            if (expLife[i] <= 0f) continue;
            expLife[i] -= dt;
            if (expLife[i] <= 0f) continue;
            float prog = 1f - expLife[i] / expFull[i];
            float ease = 1f - (1f - prog) * (1f - prog);
            float aScale = burstAlpha / 255f;
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            if (prog < 0.3f) {
                paint.setColor(0xFFFFF2B0);
                paint.setAlpha((int) ((1f - prog / 0.3f) * 255f * aScale));
                canvas.drawCircle(expX[i], expY[i],
                        expMax[i] * (0.5f + Ease.outQuad(prog / 0.3f) * 1.6f), paint);
            }
            float easedProg = Ease.outCubic(prog);
            float smokeR = expMax[i] * (0.45f + 0.9f * easedProg);
            float smokeA = (float) Math.sin(Math.PI * Math.min(1f, prog * 1.15f));
            paint.setColor(0xFF44484D);
            paint.setAlpha((int) (smokeA * 75f * aScale));
            canvas.drawCircle(expX[i], expY[i] - expMax[i] * 0.5f * prog, smokeR, paint);
            paint.setAlpha((int) (smokeA * 55f * aScale));
            canvas.drawCircle(expX[i] + (i % 2 == 0 ? -1 : 1) * expMax[i] * 0.3f,
                    expY[i] - expMax[i] * 0.85f * prog, smokeR * 0.7f, paint);
            float dustR = expMax[i] * (0.5f + 1.3f * easedProg);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xFFB49B78);
            paint.setAlpha((int) ((1f - prog) * 110f * aScale));
            paint.setStrokeWidth(Math.max(1f, d * (2.5f * (1f - prog) + 0.6f)));
            droneRect.set(expX[i] - dustR, expY[i] + dustR * 0.35f,
                    expX[i] + dustR, expY[i] + dustR * 0.72f);
            canvas.drawOval(droneRect, paint);
            paint.setStyle(Paint.Style.FILL);
            float fireR = expMax[i] * (0.25f + 0.65f * ease)
                    * (1f + 0.12f * (float) Math.sin(t * 43f + i * 1.71f) * (1f - prog));
            paint.setColor(0xFFFF6A22);
            paint.setAlpha((int) ((1f - prog) * 200f * aScale));
            canvas.drawCircle(expX[i], expY[i], fireR, paint);
            paint.setColor(0xFFFFA63D);
            paint.setAlpha((int) ((1f - prog) * 220f * aScale));
            canvas.drawCircle(expX[i], expY[i], fireR * 0.68f, paint);
            paint.setColor(0xFFFFE08A);
            paint.setAlpha((int) ((1f - prog * prog) * 255f * aScale));
            canvas.drawCircle(expX[i], expY[i], fireR * 0.38f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xFFFFB066);
            paint.setAlpha((int) ((1f - prog) * 180f * aScale));
            paint.setStrokeWidth(Math.max(1f, d * (3f * (1f - prog) + 0.5f)));
            canvas.drawCircle(expX[i], expY[i], expMax[i] * (0.35f + 1.25f * Ease.outBack(prog) * 0.9f), paint);
        }
        for (int i = 0; i < EMBERS && !particlesOff; i++) {
            if (emLife[i] <= 0f) continue;
            emLife[i] -= dt;
            if (emLife[i] <= 0f) continue;
            if (dt > 0f) {
                emVY[i] += 520f * d * (cfg.burstGravity / 100f) * dt;
                float drag = Math.max(0f, 1f - 1.2f * dt);
                emVX[i] *= drag;
                emX[i] += emVX[i] * dt;
                emY[i] += emVY[i] * dt;
            }
            float part = emLife[i] / emFull[i];
            int ea = (int) (part * burstAlpha);
            if (ea <= 2) continue;
            paint.setColorFilter(null);
            if (emShade[i] == 3) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF3A3A3A);
                paint.setAlpha(ea);
                canvas.save();
                canvas.translate(emX[i], emY[i]);
                canvas.rotate(t * 540f + i * 37f);
                float ds = Math.max(1f, emSize[i] * (0.5f + 0.5f * part));
                canvas.drawRect(-ds, -ds * 0.6f, ds, ds * 0.6f, paint);
                canvas.restore();
                continue;
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(0.8f, emSize[i] * 0.5f));
            paint.setColor(emShade[i] == 0 ? 0xFFFFD24A
                    : emShade[i] == 1 ? 0xFFFF8A3D : 0xFFFF5533);
            paint.setAlpha((int) (ea * 0.45f));
            canvas.drawLine(emX[i] - emVX[i] * 0.025f, emY[i] - emVY[i] * 0.025f, emX[i], emY[i], paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(ea);
            canvas.drawCircle(emX[i], emY[i], Math.max(0.8f, emSize[i] * (0.4f + 0.6f * part)), paint);
        }

        if (!weatherOff && cfg.activeMode == 6) {
            float glyph = d * 15f * (cfg.matrixSize / 100f);
            float step = glyph * 0.62f;
            int wantCols = Math.max(1, (int) Math.ceil(w / step));
            int activeCols = Math.max(1, (int) Math.round(
                    wantCols * cfg.matrixDensity / 100f));
            if (mxHeadY == null || mxCols != wantCols) {
                mxHeadY = new float[wantCols];
                mxSpeed = new float[wantCols];
                mxTrail = new int[wantCols];
                mxHue = new float[wantCols];
                for (int i = 0; i < wantCols; i++) {
                    mxHeadY[i] = rnd.nextFloat() * h;
                    mxSpeed[i] = d * (110f + rnd.nextFloat() * 260f);
                    mxTrail[i] = 8 + rnd.nextInt(13);
                    mxHue[i] = rnd.nextFloat() * 360f;
                }
                mxCols = wantCols;
            }
            float speedMul = cfg.matrixSpeed / 100f;
            if (dt > 0f) {
                for (int i = 0; i < activeCols && i < mxCols; i++) {
                    mxHeadY[i] += mxSpeed[i] * speedMul * dt;
                    if (mxHeadY[i] > h + mxTrail[i] * glyph) {
                        mxHeadY[i] = -rnd.nextFloat() * h * 0.3f;
                        mxSpeed[i] = d * (110f + rnd.nextFloat() * 260f);
                        mxTrail[i] = 8 + rnd.nextInt(13);
                        mxHue[i] = rnd.nextFloat() * 360f;
                    }
                }
            }
            canvas.save();
            if (hasPicture && !cfg.overVideo) {
                clipHolePath.reset();
                clipHolePath.setFillType(Path.FillType.EVEN_ODD);
                clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
                clipHolePath.addRect(picture[0], picture[1], picture[2], picture[3], Path.Direction.CW);
                canvas.clipPath(clipHolePath);
            }
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(android.graphics.Typeface.MONOSPACE);
            paint.setTextSize(glyph);
            int tick = cfg.matrixFlicker ? (int) (t * 9f) : 0;
            for (int c = 0; c < activeCols && c < mxCols; c++) {
                float x = c * step + step * 0.2f;
                float headY = mxHeadY[c];
                int trail = mxTrail[c];
                int baseColour;
                switch (cfg.matrixColour) {
                    case 1:
                        baseColour = 0xFFFFB02E;
                        break;
                    case 2:
                        baseColour = 0xFF33E0FF;
                        break;
                    case 3:
                        baseColour = 0xFFFF3D7F;
                        break;
                    case 4:
                        baseColour = 0xFFFFFFFF;
                        break;
                    case 5:
                        baseColour = android.graphics.Color.HSVToColor(0,
                                new float[]{mxHue[c], 0.85f, 1f});
                        break;
                    default:
                        baseColour = 0xFF39FF5A;
                        break;
                }
                int br = Color.red(baseColour);
                int bg = Color.green(baseColour);
                int bcol = Color.blue(baseColour);
                for (int i = 1; i < trail; i++) {
                    float gy = headY - i * glyph;
                    if (gy < -glyph || gy > h + glyph) continue;
                    float fade = 1f - i / (float) trail;
                    float bright = 0.12f + 0.88f * fade * fade;
                    paint.setColor(0xFF000000 | ((int) (br * bright) << 16)
                            | ((int) (bg * bright) << 8) | (int) (bcol * bright));
                    paint.setAlpha(Math.max(0, Math.min(255,
                            (int) (alpha * (0.25f + 0.75f * fade)))));
                    int ci = (c * 131 + i * 17 + tick * 13) % MX_CHARS.length();
                    canvas.drawText(MX_CHARS.substring(ci, ci + 1), x, gy, paint);
                }
                if (headY > -glyph && headY < h + glyph) {
                    int ci = (c * 131 + tick * 13) % MX_CHARS.length();
                    int hr = br + (255 - br) * 3 / 4;
                    int hg = bg + (255 - bg) * 3 / 4;
                    int hb = bcol + (255 - bcol) * 3 / 4;
                    paint.setColor(0xFF000000 | (hr << 16) | (hg << 8) | hb);
                    paint.setAlpha(alpha);
                    canvas.drawText(MX_CHARS.substring(ci, ci + 1), x, headY, paint);
                }
            }
            paint.setAlpha(255);
            canvas.restore();
        }

        // Glass effect: crack webs (revealed fast, then fading) + shards.
        for (int i = 0; i < CRACKS && !particlesOff; i++) {
            if (crLife[i] <= 0f) continue;
            crLife[i] -= dt;
            if (crLife[i] <= 0f) continue;
            float[][] rays = crRays[i];
            if (rays == null) continue;
            float age = crFull[i] - crLife[i];
            float reveal = Math.min(1f, age / 0.12f);
            float fade = crFull[i] > 0f ? crLife[i] / crFull[i] : 0f;
            int ca = (int) (fade * burstAlpha);
            if (ca <= 2) continue;
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(ca);
            paint.setStrokeWidth(Math.max(1f, d * 1.4f));
            for (int r = 0; r < rays.length; r++) {
                float[] ray = rays[r];
                if (ray == null || ray.length < 4) continue;
                int segs = ray.length / 2 - 1;
                for (int j = 0; j < segs; j++) {
                    float segStart = (float) j / segs;
                    if (reveal <= segStart) break;
                    float segEnd = (float) (j + 1) / segs;
                    float ex = ray[j * 2];
                    float ey = ray[j * 2 + 1];
                    float nx = ray[j * 2 + 2];
                    float ny = ray[j * 2 + 3];
                    if (reveal < segEnd) {
                        float f = (reveal - segStart)
                                / Math.max(0.001f, segEnd - segStart);
                        nx = ex + (nx - ex) * f;
                        ny = ey + (ny - ey) * f;
                    }
                    canvas.drawLine(crX[i] + ex, crY[i] + ey,
                            crX[i] + nx, crY[i] + ny, paint);
                }
            }
            // Faint web ring joining the neighbours' mid points.
            paint.setAlpha((int) (ca * 0.45f));
            paint.setStrokeWidth(Math.max(1f, d * 0.8f));
            glassPath.reset();
            boolean started = false;
            for (int r = 0; r < rays.length; r++) {
                float[] ray = rays[r];
                if (ray == null || ray.length < 6) continue;
                if (!started) {
                    glassPath.moveTo(crX[i] + ray[4], crY[i] + ray[5]);
                    started = true;
                } else {
                    glassPath.lineTo(crX[i] + ray[4], crY[i] + ray[5]);
                }
            }
            if (started) {
                glassPath.close();
                canvas.drawPath(glassPath, paint);
            }
            paint.setAlpha(255);
        }
        for (int i = 0; i < SHARDS && !particlesOff; i++) {
            if (shLife[i] <= 0f) continue;
            shLife[i] -= dt;
            if (shLife[i] <= 0f) continue;
            if (dt > 0f) {
                shVY[i] += 900f * d * (cfg.burstGravity / 100f) * dt;
                float drag = Math.max(0f, 1f - 0.8f * dt);
                shVX[i] *= drag;
                shX[i] += shVX[i] * dt;
                shY[i] += shVY[i] * dt;
                shRot[i] += shVR[i] * dt;
                float szb = Math.max(2f, shSize[i]);
                if (shX[i] < szb) {
                    shX[i] = szb;
                    shVX[i] = -shVX[i] * 0.45f;
                } else if (shX[i] > w - szb) {
                    shX[i] = w - szb;
                    shVX[i] = -shVX[i] * 0.45f;
                }
                if (shY[i] > h - szb) {
                    shY[i] = h - szb;
                    shVY[i] = -shVY[i] * 0.7f;
                    shVX[i] *= 0.7f;
                    shVR[i] *= 0.6f;
                    if (Math.abs(shVY[i]) < d * 30f) shVY[i] = 0f;
                }
                if (shY[i] < szb) {
                    shY[i] = szb;
                    shVY[i] = -shVY[i] * 0.45f;
                }
            }
            float part = shFull[i] > 0f ? shLife[i] / shFull[i] : 0f;
            int sa = (int) (part * burstAlpha);
            if (sa <= 2) continue;
            float sz = Math.max(1.5f, shSize[i] * (0.5f + 0.5f * part));
            int shade = (i * 31) % 3;
            int shardColour = shade == 0 ? 0xFFDFF6FF
                    : shade == 1 ? 0xFFBFE9FF : 0xFFFFFFFF;
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(shardColour);
            paint.setAlpha((int) (sa * 0.9f));
            canvas.save();
            canvas.translate(shX[i], shY[i]);
            canvas.rotate(shRot[i]);
            glassPath.reset();
            glassPath.moveTo(-sz, sz * 0.7f);
            glassPath.lineTo(sz * 0.2f, -sz);
            glassPath.lineTo(sz, sz * 0.5f);
            glassPath.close();
            canvas.drawPath(glassPath, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(sa);
            paint.setStrokeWidth(Math.max(1f, d * 0.7f));
            canvas.drawPath(glassPath, paint);
            canvas.restore();
            paint.setAlpha(255);
        }

        if (!weatherOff && cfg.activeMode == 2 && dt > 0f) {
            stormTimer -= dt;
            if (stormTimer <= 0f) {
                spawnStormBolt(w, h);
                stormTimer = (1.1f + rnd.nextFloat() * 2.4f)
                        * (100f / Math.max(1, cfg.boltFreq));
                if (cfg.stormFlash) flashLife = 0.16f;
            }
        }
        if (!weatherOff && flashLife > 0f) {
            flashLife -= dt;
            float fa = Math.max(0f, flashLife / 0.16f);
            if (fa > 0f) {
                canvas.save();
                if (hasPicture) {
                    clipHolePath.reset();
                    clipHolePath.setFillType(Path.FillType.EVEN_ODD);
                    clipHolePath.addRect(0, 0, w, h, Path.Direction.CW);
                    clipHolePath.addRect(picture[0], picture[1], picture[2], picture[3], Path.Direction.CW);
                    canvas.clipPath(clipHolePath);
                }
                paint.setColorFilter(null);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha((int) (fa * 64f));
                canvas.drawRect(0, 0, w, h, paint);
                canvas.restore();
            }
        }
        for (int i = 0; i < STORM_BOLTS && !weatherOff; i++) {
            if (stormLife[i] <= 0f) continue;
            stormLife[i] -= dt;
            if (stormLife[i] <= 0f) continue;
            float part = stormLife[i] / stormFull[i];
            int sa = (int) (part * 255f);
            if (sa <= 2) continue;
            int stormColour = cfg.lightningColour >= 6
                    ? tintColour(cfg.lightningColour, stormTint[i])
                    : cfg.paletteValue(cfg.lightningColour);
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(stormColour);
            paint.setAlpha(sa);
            paint.setStrokeWidth(d * (1.4f + 2.0f * part));
            for (int j = 0; j < STORM_POINTS - 1; j++) {
                canvas.drawLine(stormOx[i] + stormPts[i][j * 2], stormOy[i] + stormPts[i][j * 2 + 1],
                        stormOx[i] + stormPts[i][j * 2 + 2], stormOy[i] + stormPts[i][j * 2 + 3], paint);
            }
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha((int) (sa * 0.75f));
            paint.setStrokeWidth(Math.max(1f, d * (0.6f + 0.8f * part)));
            for (int j = 0; j < STORM_POINTS - 1; j++) {
                canvas.drawLine(stormOx[i] + stormPts[i][j * 2], stormOy[i] + stormPts[i][j * 2 + 1],
                        stormOx[i] + stormPts[i][j * 2 + 2], stormOy[i] + stormPts[i][j * 2 + 3], paint);
            }
        }

        canvas.restore();
        drawBoomMarks(canvas);
        drawPinMarks(canvas);
        drawVideoFilter(canvas);
        drawUnfollowButton(canvas);
        drawPet(canvas);
        drawSearchPlus(canvas);
        drawSnowflakeBtn(canvas);
        drawScreenLog(canvas);
        if (frozen) {
            // Battery saver: halt the loop on this frame, re-check in 2 s.
            if (!saverWakePosted) {
                saverWakePosted = true;
                postDelayed(saverWake, 2000);
            }
        } else if (needsFrame()) {
            postInvalidateOnAnimation();
        } else if (!idleWakePosted) {
            // Nothing animating: sleep until the next 100 ms wake instead
            // of burning vsync on an empty transparent overlay.
            idleWakePosted = true;
            postDelayed(idleWake, 100);
        }
    }

    /** On-screen debug log (secret Screen logs category): the newest line
     *  sits at the bottom (lines stack upward) or at the top (stacking
     *  downward) per screenLogPos; drawn above everything, video included.
     *  INFO pale, WARN amber, ERROR red, each row stamped HH:mm:ss + tag. */
    private final java.util.ArrayList<Plugin.ScreenLogLine> screenLogLines =
            new java.util.ArrayList<Plugin.ScreenLogLine>();
    private final String[] screenLogRows = new String[20];
    private final int[] screenLogLevels = new int[20];

    private void drawScreenLog(Canvas canvas) {
        if (!cfg.screenLogOn) return;
        try {
            java.util.ArrayList<Plugin.ScreenLogLine> all = Plugin.screenLogSnapshot();
            java.util.ArrayList<Plugin.ScreenLogLine> lines = screenLogLines;
            lines.clear();
            for (int i = 0; i < all.size(); i++) {
                Plugin.ScreenLogLine e = all.get(i);
                boolean show;
                switch (cfg.screenLogLevel) {
                    case 1:
                        show = e.level == Plugin.SCREENLOG_ERROR;
                        break;
                    case 2:
                        show = e.level == Plugin.SCREENLOG_WARN;
                        break;
                    case 3:
                        show = e.level >= Plugin.SCREENLOG_WARN;
                        break;
                    default:
                        show = true;
                        break;
                }
                if (show) lines.add(e);
            }
            if (lines.isEmpty()) return;
            int want = Math.min(Math.min(Math.max(1, cfg.screenLogLines),
                    lines.size()), screenLogRows.length);
            int width = getWidth();
            int height = getHeight();
            if (width <= 0 || height <= 0) return;
            float d = density();
            float textSize = d * 11.5f;
            float lineH = textSize * 1.35f;
            float padX = d * 8f;
            float padY = d * 6f;
            float margin = d * 6f;
            float maxPanelW = width - margin * 2f;
            paint.setColorFilter(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(android.graphics.Typeface.MONOSPACE);
            paint.setTextSize(textSize);
            String[] rows = screenLogRows;
            int[] levels = screenLogLevels;
            float widest = 0f;
            for (int j = 0; j < want; j++) {
                Plugin.ScreenLogLine e = lines.get(lines.size() - want + j);
                String tag = e.level == Plugin.SCREENLOG_ERROR ? "ERR"
                        : e.level == Plugin.SCREENLOG_WARN ? "WRN" : "INF";
                String row = e.stamp + " " + tag + " " + e.msg
                        + (e.count > 1 ? " (×" + e.count + ")" : "");
                float tw = paint.measureText(row);
                while (row.length() > 2 && tw > maxPanelW - padX * 2f) {
                    row = row.substring(0, row.length() - 2) + "…";
                    tw = paint.measureText(row);
                }
                rows[j] = row;
                levels[j] = e.level;
                if (tw > widest) widest = tw;
            }
            float panelW = Math.min(maxPanelW, widest + padX * 2f);
            float blockH = lineH * want + padY * 2f;
            boolean bottomUp = cfg.screenLogPos == 0;
            float topY = bottomUp ? height - margin - blockH : d * 28f;
            paint.setColor(0xFF000000);
            paint.setAlpha(165);
            canvas.drawRect(margin, topY, margin + panelW, topY + blockH, paint);
            paint.setAlpha(255);
            for (int j = 0; j < want; j++) {
                float baseline = bottomUp
                        ? topY + blockH - padY - (want - 1 - j) * lineH
                        : topY + padY + textSize + j * lineH;
                paint.setColor(levels[j] == Plugin.SCREENLOG_ERROR ? 0xFFFF6B5E
                        : levels[j] == Plugin.SCREENLOG_WARN ? 0xFFFFC14D
                        : 0xFFE8F0E9);
                canvas.drawText(rows[j], margin + padX, baseline, paint);
            }
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setAlpha(255);
        } catch (Throwable ignored) {
        }
    }

    private void drawDroneByShape(Canvas canvas, float cx, float cy, float u, float phase, int dir, int bodyAlpha) {
        if (cfg.droneShape == 1) {
            drawShahed(canvas, cx, cy, u * 1.35f, phase, dir, bodyAlpha);
        } else if (cfg.droneShape == 2) {
            drawBombDrone(canvas, cx, cy, u, phase, dir, bodyAlpha);
        } else if (cfg.droneShape == 3) {
            drawBarrelDrone(canvas, cx, cy, u * 1.3f, phase, dir, bodyAlpha);
        } else {
            drawDrone(canvas, cx, cy, u, phase, dir, bodyAlpha);
        }
    }

    private void drawShahed(Canvas canvas, float cx, float cy, float u, float phase, int dir, int bodyAlpha) {
        Paint p = dronePaint;
        p.setColorFilter(null);
        float f = dir;
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(bodyAlpha);
        // delta wing (sandy grey, darker lower half)
        dronePath.reset();
        dronePath.moveTo(cx + f * 12f * u, cy);
        dronePath.lineTo(cx - f * 22f * u, cy - 21f * u);
        dronePath.lineTo(cx - f * 12f * u, cy);
        dronePath.lineTo(cx - f * 22f * u, cy + 21f * u);
        dronePath.close();
        p.setColor(0xFFB5AA97);
        p.setAlpha(bodyAlpha);
        canvas.drawPath(dronePath, p);
        dronePath.reset();
        dronePath.moveTo(cx + f * 12f * u, cy);
        dronePath.lineTo(cx - f * 12f * u, cy);
        dronePath.lineTo(cx - f * 22f * u, cy + 21f * u);
        dronePath.close();
        p.setColor(0xFFA29884);
        p.setAlpha(bodyAlpha);
        canvas.drawPath(dronePath, p);
        // wing panel lines
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.1f * u));
        p.setColor(0xFF8B8271);
        p.setAlpha(bodyAlpha);
        canvas.drawLine(cx + f * 4f * u, cy, cx - f * 20f * u, cy - 19f * u, p);
        canvas.drawLine(cx + f * 4f * u, cy, cx - f * 20f * u, cy + 19f * u, p);
        p.setStyle(Paint.Style.FILL);
        // fuselage spine over the wing root, extending into the nose base
        droneRect.set(cx - 18f * u, cy - 3.5f * u, cx + 18f * u, cy + 3.5f * u);
        p.setColor(0xFFC0B5A0);
        p.setAlpha(bodyAlpha);
        canvas.drawRoundRect(droneRect, 3.5f * u, 3.5f * u, p);
        // elongated pointed nose cone, base overlapping the spine
        dronePath.reset();
        dronePath.moveTo(cx + f * 38f * u, cy);
        dronePath.quadTo(cx + f * 28f * u, cy - 5.5f * u, cx + f * 6f * u, cy - 5f * u);
        dronePath.lineTo(cx + f * 6f * u, cy + 5f * u);
        dronePath.quadTo(cx + f * 28f * u, cy + 5.5f * u, cx + f * 38f * u, cy);
        dronePath.close();
        p.setColor(0xFFC9BFA9);
        p.setAlpha(bodyAlpha);
        canvas.drawPath(dronePath, p);
        // thin seam ring where nose meets fuselage
        p.setColor(0xFF555044);
        p.setAlpha(bodyAlpha);
        float bx = cx + f * 12f * u;
        canvas.drawRect(Math.min(bx, bx + f * 1.2f * u), cy - 5f * u,
                Math.max(bx, bx + f * 1.2f * u), cy + 5f * u, p);
        // engine block + rear propeller
        float ex = cx - f * 19f * u;
        p.setColor(0xFF5A5348);
        p.setAlpha(bodyAlpha);
        canvas.drawRect(Math.min(ex, ex + f * 6f * u), cy - 3f * u,
                Math.max(ex, ex + f * 6f * u), cy + 3f * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.8f * u));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFF39434D);
        p.setAlpha(bodyAlpha);
        float ang = t * 30f + phase;
        float ca = (float) Math.cos(ang) * 6.5f * u;
        float sa = (float) Math.sin(ang) * 6.5f * u;
        float px = cx - f * 24f * u;
        canvas.drawLine(px - ca, cy - sa, px + ca, cy + sa, p);
        canvas.drawLine(px + sa, cy - ca, px - sa, cy + ca, p);
        // rear winglets at the wing tips
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF9A9180);
        p.setAlpha(bodyAlpha);
        float wy1 = cy - 21f * u;
        float wy2 = cy + 21f * u;
        canvas.drawRect(Math.min(cx - f * 22f * u, cx - f * 22f * u - f * 7f * u), wy1 - 3f * u,
                Math.max(cx - f * 22f * u, cx - f * 22f * u - f * 7f * u), wy1 + 3f * u, p);
        canvas.drawRect(Math.min(cx - f * 22f * u, cx - f * 22f * u - f * 7f * u), wy2 - 3f * u,
                Math.max(cx - f * 22f * u, cx - f * 22f * u - f * 7f * u), wy2 + 3f * u, p);
        // small vertical fin on top of the rear fuselage
        dronePath.reset();
        dronePath.moveTo(cx - f * 14f * u, cy - 3f * u);
        dronePath.lineTo(cx - f * 21f * u, cy - 11f * u);
        dronePath.lineTo(cx - f * 8f * u, cy - 4f * u);
        dronePath.close();
        p.setColor(0xFFA89E8C);
        p.setAlpha(bodyAlpha);
        canvas.drawPath(dronePath, p);
        p.setAlpha(255);
    }

    private void drawBombDrone(Canvas canvas, float cx, float cy, float u, float phase, int dir, int bodyAlpha) {
        drawDrone(canvas, cx, cy - 8f * u, u * 0.8f, phase, dir, bodyAlpha);
        Paint p = dronePaint;
        p.setColorFilter(null);
        p.setStyle(Paint.Style.FILL);
        float f = dir;
        // cone bomb slung below, tip forward
        dronePath.reset();
        dronePath.moveTo(cx + f * 24f * u, cy + 15f * u);
        dronePath.lineTo(cx - f * 4f * u, cy + 6f * u);
        dronePath.lineTo(cx - f * 4f * u, cy + 22f * u);
        dronePath.close();
        p.setColor(0xFF7A5636);
        p.setAlpha(bodyAlpha);
        p.setAlpha(bodyAlpha);
        canvas.drawPath(dronePath, p);
        // bomb tail body
        droneRect.set(cx - f * 14f * u - (f < 0 ? -2f * u : 10f * u), cy + 5f * u,
                cx - f * 14f * u + (f < 0 ? 10f * u : 2f * u), cy + 23f * u);
        if (f < 0) droneRect.set(cx - 4f * u, cy + 5f * u, cx + 16f * u, cy + 23f * u);
        else droneRect.set(cx - 16f * u, cy + 5f * u, cx + 4f * u, cy + 23f * u);
        p.setColor(0xFF6B4A2A);
        p.setAlpha(bodyAlpha);
        canvas.drawRoundRect(droneRect, 5f * u, 5f * u, p);
        // straps
        p.setColor(0xFFB9C0C7);
        p.setAlpha(bodyAlpha);
        p.setAlpha(Math.max(2, (int) (bodyAlpha * 0.8f)));
        canvas.drawRect(cx - 2f * u, cy + 4f * u, cx + 1f * u, cy + 24f * u, p);
        canvas.drawRect(cx - f * 8f * u, cy + 4f * u, cx - f * 8f * u + 3f * u, cy + 24f * u, p);
        // whip antenna
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.6f * u));
        p.setColor(0xFF232A31);
        p.setAlpha(bodyAlpha);
        p.setAlpha(bodyAlpha);
        canvas.drawLine(cx - f * 12f * u, cy - 10f * u, cx - f * 19f * u, cy - 24f * u, p);
        p.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx - f * 19f * u, cy - 24f * u, 2f * u, p);
        p.setAlpha(255);
    }

    private void drawBarrelDrone(Canvas canvas, float cx, float cy, float u, float phase, int dir, int bodyAlpha) {
        Paint p = dronePaint;
        p.setColorFilter(null);
        float f = dir;
        // barrel body: yellow base, blue top half (clipped to rounded rect)
        droneRect.set(cx - 22f * u, cy - 10f * u, cx + 22f * u, cy + 10f * u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFD8C93A);
        p.setAlpha(bodyAlpha);
        p.setAlpha(bodyAlpha);
        canvas.drawRoundRect(droneRect, 9f * u, 9f * u, p);
        canvas.save();
        dronePath.reset();
        dronePath.addRoundRect(droneRect, 9f * u, 9f * u, Path.Direction.CW);
        canvas.clipPath(dronePath);
        p.setColor(0xFF2E6FD8);
        p.setAlpha(bodyAlpha);
        canvas.drawRect(cx - 22f * u, cy - 10f * u, cx + 22f * u, cy, p);
        canvas.restore();
        // barrel ribs
        p.setColor(0xFF8E8E8E);
        p.setAlpha(bodyAlpha);
        p.setAlpha(Math.max(2, (int) (bodyAlpha * 0.55f)));
        canvas.drawRect(cx - 8f * u, cy - 10f * u, cx - 6f * u, cy + 10f * u, p);
        canvas.drawRect(cx + 8f * u, cy - 10f * u, cx + 10f * u, cy + 10f * u, p);
        // top plank wing
        p.setColor(0xFFC8CFD6);
        p.setAlpha(bodyAlpha);
        p.setAlpha(bodyAlpha);
        canvas.drawRect(cx - 18f * u, cy - 15f * u, cx + 14f * u, cy - 11f * u, p);
        // front face
        float fx = cx + f * 22f * u;
        p.setColor(0xFFDDE3E8);
        p.setAlpha(bodyAlpha);
        canvas.drawOval(fx - 5f * u, cy - 9f * u, fx + 5f * u, cy + 9f * u, p);
        // spinning propeller on the front face
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 3f * u));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFF1E242B);
        p.setAlpha(bodyAlpha);
        float ang = t * 24f + phase;
        float ca = (float) Math.cos(ang) * 15f * u;
        float sa = (float) Math.sin(ang) * 15f * u;
        canvas.drawLine(fx - ca, cy - sa, fx + ca, cy + sa, p);
        canvas.drawLine(fx + sa, cy - ca, fx - sa, cy + ca, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF39434D);
        p.setAlpha(bodyAlpha);
        canvas.drawCircle(fx, cy, 2.6f * u, p);
        // little tail fin at the back top
        dronePath.reset();
        dronePath.moveTo(cx - f * 20f * u, cy - 8f * u);
        dronePath.lineTo(cx - f * 24f * u, cy - 17f * u);
        dronePath.lineTo(cx - f * 13f * u, cy - 11f * u);
        dronePath.close();
        p.setColor(0xFF2E6FD8);
        p.setAlpha(bodyAlpha);
        canvas.drawPath(dronePath, p);
        p.setAlpha(255);
    }

    private void drawDrone(Canvas canvas, float cx, float cy, float u, float phase, int dir, int bodyAlpha) {
        Paint p = dronePaint;
        p.setColorFilter(null);
        // arms
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 3f * u));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFF3A454F);
        p.setAlpha(bodyAlpha);
        float[][] rotors = {{-17f, -7f}, {17f, -7f}, {-17f, 7f}, {17f, 7f}};
        for (int i = 0; i < rotors.length; i++) {
            canvas.drawLine(cx, cy, cx + rotors[i][0] * u, cy + rotors[i][1] * u, p);
        }
        // legs
        canvas.drawLine(cx - 6f * u, cy + 3f * u, cx - 8f * u, cy + 9f * u, p);
        canvas.drawLine(cx + 6f * u, cy + 3f * u, cx + 8f * u, cy + 9f * u, p);
        // body
        p.setStyle(Paint.Style.FILL);
        droneRect.set(cx - 15f * u, cy - 4.5f * u, cx + 15f * u, cy + 4.5f * u);
        canvas.drawRoundRect(droneRect, 4f * u, 4f * u, p);
        // camera ball
        p.setColor(0xFF10151B);
        canvas.drawCircle(cx, cy + 6f * u, 3.2f * u, p);
        p.setColor(0xFF69DCA7);
        canvas.drawCircle(cx, cy + 6f * u, 1.3f * u, p);
        // rotors: ring + spinning blades
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.4f * u));
        p.setColor(0xFF5A6875);
        p.setAlpha(Math.max(2, (int) (bodyAlpha * 0.85f)));
        float ang = t * 28f + phase;
        for (int i = 0; i < rotors.length; i++) {
            float rx = cx + rotors[i][0] * u;
            float ry = cy + rotors[i][1] * u;
            canvas.drawCircle(rx, ry, 8f * u, p);
            float ca = (float) Math.cos(ang + i * 1.57f) * 8f * u;
            float sa = (float) Math.sin(ang + i * 1.57f) * 8f * u;
            canvas.drawLine(rx - ca, ry - sa, rx + ca, ry + sa, p);
        }
        // blinking navigation lights (green front, red back)
        boolean blink = Math.sin(t * 5f + phase * 3f) > 0.2f;
        p.setStyle(Paint.Style.FILL);
        float frontX = dir > 0 ? cx + 17f * u : cx - 17f * u;
        float backX = dir > 0 ? cx - 17f * u : cx + 17f * u;
        p.setColor(0xFF55FF88);
        p.setAlpha(blink ? bodyAlpha : Math.max(2, (int) (bodyAlpha * 0.2f)));
        canvas.drawCircle(frontX, cy - 7f * u, 1.8f * u, p);
        p.setColor(0xFFFF5555);
        canvas.drawCircle(backX, cy - 7f * u, 1.8f * u, p);
        p.setAlpha(255);
    }

    private Bitmap[] emojiBitmaps;
    private String emojiBitmapKey;
    private String[] emojiParts;
    private String emojiPartsKey;

    private String[] emojiParts() {
        String key = cfg.emoji == null ? "" : cfg.emoji;
        if (emojiParts != null && key.equals(emojiPartsKey)) return emojiParts;
        // Split into grapheme-ish clusters (max 5): ZWJ sequences,
        // variation selectors, skin tones and flag pairs stay one
        // glyph — splitting by raw codepoint broke e.g. the brown
        // mushroom into mushroom + invisible ZWJ + brown square.
        java.util.ArrayList<String> parts = new java.util.ArrayList<String>();
        int i = 0;
        while (i < key.length() && parts.size() < 5) {
            int start = i;
            int cp = key.codePointAt(i);
            int riCount = isRegionalIndicator(cp) ? 1 : 0;
            i += Character.charCount(cp);
            while (i < key.length()) {
                int ncp = key.codePointAt(i);
                boolean join = ncp == 0x200D
                        || (ncp >= 0xFE00 && ncp <= 0xFE0F)
                        || (ncp >= 0x1F3FB && ncp <= 0x1F3FF)
                        || (isRegionalIndicator(ncp) && riCount % 2 == 1);
                if (!join) break;
                if (isRegionalIndicator(ncp)) riCount++;
                i += Character.charCount(ncp);
                if (ncp == 0x200D && i < key.length()) {
                    int zcp = key.codePointAt(i);
                    if (isRegionalIndicator(zcp)) riCount++;
                    i += Character.charCount(zcp);
                }
            }
            parts.add(key.substring(start, i));
        }
        if (parts.isEmpty()) parts.add("❄");
        emojiParts = parts.toArray(new String[parts.size()]);
        emojiPartsKey = key;
        return emojiParts;
    }

    private boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    private Bitmap emojiSprite(int idx) {
        String[] parts = emojiParts();
        if (idx < 0 || idx >= parts.length) idx = 0;
        String key = cfg.emoji == null ? "" : cfg.emoji;
        if (emojiBitmaps == null || emojiBitmaps.length != parts.length
                || !key.equals(emojiBitmapKey)) {
            if (emojiBitmaps != null) {
                for (Bitmap old : emojiBitmaps) {
                    if (old != null) old.recycle();
                }
            }
            emojiBitmaps = new Bitmap[parts.length];
            emojiBitmapKey = key;
            for (int i = 0; i < parts.length; i++) {
                emojiBitmaps[i] = drawEmojiBitmap(parts[i]);
            }
        }
        return emojiBitmaps[idx];
    }

    private Bitmap drawEmojiBitmap(String glyph) {
        try {
            Bitmap b = Bitmap.createBitmap(SPRITE, SPRITE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(48f);
            float gw = p.measureText(glyph);
            if (gw > 56f) {
                p.setTextSize(Math.max(16f, 48f * 56f / gw));
            }
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(Color.WHITE);
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(glyph, SPRITE / 2f,
                    SPRITE / 2f - (fm.ascent + fm.descent) / 2f, p);
            return b;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Bitmap sprite(int kind) {
        if (kind == EMOJI_KIND) return emojiSprite(0);
        if (sprites == null) sprites = new Bitmap[15]; // KINDS + emoji/confetti handled apart + star kinds 13/14
        Bitmap b = sprites[kind];
        if (b != null) return b;

        b = Bitmap.createBitmap(SPRITE, SPRITE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        float cx = SPRITE / 2f;
        float cy = SPRITE / 2f;

        switch (kind) {
            case 0: // a dot
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, SR * 0.34f, p);
                break;
            case 1: // a six-armed snowflake with twigs
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.10f);
                p.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 6; i++) {
                    c.save();
                    c.rotate(60f * i, cx, cy);
                    c.drawLine(cx, cy, cx, cy - SR, p);
                    c.drawLine(cx, cy - SR * 0.52f, cx - SR * 0.26f, cy - SR * 0.72f, p);
                    c.drawLine(cx, cy - SR * 0.52f, cx + SR * 0.26f, cy - SR * 0.72f, p);
                    c.drawLine(cx, cy - SR * 0.80f, cx - SR * 0.17f, cy - SR * 0.92f, p);
                    c.drawLine(cx, cy - SR * 0.80f, cx + SR * 0.17f, cy - SR * 0.92f, p);
                    c.restore();
                }
                break;
            case 2: { // a six-pointed star
                Path path = new Path();
                int points = 6;
                for (int i = 0; i < points * 2; i++) {
                    float a = (float) (Math.PI * i / points - Math.PI / 2);
                    float r = (i % 2 == 0) ? SR : SR * 0.44f;
                    float px = cx + (float) Math.cos(a) * r;
                    float py = cy + (float) Math.sin(a) * r;
                    if (i == 0) path.moveTo(px, py);
                    else path.lineTo(px, py);
                }
                path.close();
                p.setStyle(Paint.Style.FILL);
                c.drawPath(path, p);
                break;
            }
            case 3: { // a diamond
                float r = SR * 0.82f;
                Path path = new Path();
                path.moveTo(cx, cy - r);
                path.lineTo(cx + r * 0.62f, cy);
                path.lineTo(cx, cy + r);
                path.lineTo(cx - r * 0.62f, cy);
                path.close();
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.13f);
                c.drawPath(path, p);
                break;
            }
            case 4: { // a sparkle
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.10f);
                p.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 4; i++) {
                    c.save();
                    c.rotate(45f * i, cx, cy);
                    c.drawLine(cx, cy - SR * 0.95f, cx, cy + SR * 0.95f, p);
                    c.restore();
                }
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, SR * 0.15f, p);
                break;
            }
            case 5: { // a heart
                Path path = new Path();
                path.moveTo(cx, cy + SR * 0.92f);
                path.cubicTo(cx - SR * 1.02f, cy + SR * 0.05f,
                        cx - SR * 0.55f, cy - SR * 0.98f, cx, cy - SR * 0.32f);
                path.cubicTo(cx + SR * 0.55f, cy - SR * 0.98f,
                        cx + SR * 1.02f, cy + SR * 0.05f, cx, cy + SR * 0.92f);
                path.close();
                p.setStyle(Paint.Style.FILL);
                c.drawPath(path, p);
                break;
            }
            case 6: { // a leaf
                Path path = new Path();
                path.moveTo(cx, cy + SR * 0.92f);
                path.quadTo(cx - SR * 0.88f, cy, cx, cy - SR * 0.92f);
                path.quadTo(cx + SR * 0.88f, cy, cx, cy + SR * 0.92f);
                path.close();
                p.setStyle(Paint.Style.FILL);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.09f);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(cx, cy + SR * 0.72f, cx, cy - SR * 0.68f, p);
                break;
            }
            default:
            case 7: { // a bubble
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.13f);
                c.drawCircle(cx, cy, SR * 0.78f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx - SR * 0.28f, cy - SR * 0.28f, SR * 0.16f, p);
                break;
            }
            case 8: { // a ring
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.16f);
                c.drawCircle(cx, cy, SR * 0.72f, p);
                break;
            }
            case 9: { // a triangle
                Path path = new Path();
                path.moveTo(cx, cy - SR * 0.85f);
                path.lineTo(cx + SR * 0.78f, cy + SR * 0.65f);
                path.lineTo(cx - SR * 0.78f, cy + SR * 0.65f);
                path.close();
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.14f);
                p.setStrokeJoin(Paint.Join.ROUND);
                c.drawPath(path, p);
                break;
            }
            case 10: { // a plus
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SR * 0.24f);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(cx - SR * 0.75f, cy, cx + SR * 0.75f, cy, p);
                c.drawLine(cx, cy - SR * 0.75f, cx, cy + SR * 0.75f, p);
                break;
            }
            case 13: // five-pointed star, filled (rainbow-stars weather)
            case 14: { // five-pointed star, outline
                Path path = new Path();
                for (int i = 0; i < 10; i++) {
                    float a = (float) (-Math.PI / 2 + i * Math.PI / 5);
                    float r = i % 2 == 0 ? SR * 0.92f : SR * 0.42f;
                    float px = cx + (float) Math.cos(a) * r;
                    float py = cy + (float) Math.sin(a) * r;
                    if (i == 0) path.moveTo(px, py);
                    else path.lineTo(px, py);
                }
                path.close();
                if (kind == 13) {
                    p.setStyle(Paint.Style.FILL);
                } else {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(SR * 0.14f);
                }
                c.drawPath(path, p);
                break;
            }
        }

        sprites[kind] = b;
        return b;
    }
}
