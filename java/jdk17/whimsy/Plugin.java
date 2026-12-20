package jdk17.whimsy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import cat.narezany.margyt.plugin.MargyPlugin;

public final class Plugin extends MargyPlugin {

    static final String TAG = "margyt.whimsy.overlay";

    private static final String VERSION = "0.8.55";

    private static final ArrayList<SnowView> LIVE = new ArrayList<SnowView>();

    // Front (resumed) activity, tracked for the draw gate in
    // SnowView.onDraw (0.8.33): only its layer draws, so translucent
    // screens don't double-draw the weather from the activity below.
    static volatile Activity frontActivity;

    // Per-weather / per-effect setting snapshots (0.8.46): each
    // weather mode (and each burst/typing effect) remembers its
    // own tweaks; switching loads that mode's snapshot (or factory
    // defaults for never-configured ones) instead of carrying the
    // previous mode's values over. See applyPerModeSnapshots().
    private static boolean perModeInit;
    private static int lastModeSaved = -1;
    private static int lastBurstEffectSaved = -1;
    private static int lastTypingEffectSaved = -1;
    private static volatile boolean presetJustApplied;

    private final Config cfg = new Config();

    private final ArrayList<Presets.Preset> userPresets = new ArrayList<Presets.Preset>();
    private final HashSet<String> registeredPresets = new HashSet<String>();

    private int versionTaps;
    private long lastVersionTapAt;
    private String lastScreen = "";
    private long lastSheetVisibilityAt;


    static void track(SnowView view) {
        if (!LIVE.contains(view)) LIVE.add(view);
    }

    static void untrack(SnowView view) {
        LIVE.remove(view);
    }

    @Override
    public void onStart(Context context) {
        self = this;
        load();
        userPresets.clear();
        userPresets.addAll(Presets.load(margyt()));
        int lang = cfg.effectiveLang();
        String ttVersion = "";
        try {
            ttVersion = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
            if (ttVersion == null) ttVersion = "";
        } catch (Throwable ignored) {
        }
        String[] forms = L10n.FORMS[lang];
        String[] fall = L10n.FALL[lang];
        String[] rainForms = L10n.RAINFORMS[lang];
        String[] colours = L10n.COLOURS[lang];
        refreshRuntimeSounds();
        java.util.List<String> runtimeNames = Sounds.runtimeNames();
        String[] soundChoices = new String[3 + SoundBank.NAMES.length + runtimeNames.size()];
        for (int i = 0; i < 3; i++) soundChoices[i] = L10n.BUILTIN_SOUNDS[lang][i];
        for (int i = 0; i < SoundBank.NAMES.length; i++) {
            String nm = SoundBank.NAMES[i];
            int dot = nm.lastIndexOf('.');
            soundChoices[3 + i] = dot > 0 ? nm.substring(0, dot) : nm;
        }
        for (int i = 0; i < runtimeNames.size(); i++) {
            soundChoices[3 + SoundBank.NAMES.length + i] = runtimeNames.get(i);
        }
        String[] petSoundChoices = new String[1 + soundChoices.length];
        petSoundChoices[0] = L10n.t(lang, L10n.PETSOUND_OFF);
        System.arraycopy(soundChoices, 0, petSoundChoices, 1, soundChoices.length);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_PRESETS));
        margyt().addSettingsRow(L10n.t(lang, L10n.PRESET_TITLE),
                L10n.t(lang, L10n.PRESET_SUB),
                () -> openSavePresetDialog());
        for (int i = 0; i < userPresets.size(); i++) {
            registerPresetRow(userPresets.get(i).name);
        }
        margyt().addSettingsRow(L10n.t(lang, L10n.PRESET_DELETE_TITLE),
                L10n.t(lang, L10n.PRESET_DELETE_SUB),
                () -> openDeletePreset());
        margyt().addSettingsRow(L10n.t(lang, L10n.PRESET_EXPORT_TITLE),
                L10n.t(lang, L10n.PRESET_EXPORT_SUB),
                () -> exportPresets());
        margyt().addSettingsRow(L10n.t(lang, L10n.PRESET_IMPORT_TITLE),
                L10n.t(lang, L10n.PRESET_IMPORT_SUB),
                () -> openImportPresetDialog());

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_SNOW));
        margyt().addSettingsToggle(L10n.t(lang, L10n.WEATHERON_TITLE),
                L10n.t(lang, L10n.WEATHERON_SUB), "weatheron", cfg.weatherOn);
        margyt().addSettingsToggle(L10n.t(lang, L10n.TWINKLE_TITLE),
                L10n.t(lang, L10n.TWINKLE_SUB), "twinkle", cfg.twinkle);
        margyt().addSettingsToggle(L10n.t(lang, L10n.GUSTS_TITLE),
                L10n.t(lang, L10n.GUSTS_SUB), "gusts", cfg.gusts);
        margyt().addSettingsToggle(L10n.t(lang, L10n.STORMFLASH_TITLE),
                L10n.t(lang, L10n.STORMFLASH_SUB), "stormflash", cfg.stormFlash);
        margyt().addSettingsToggle(L10n.t(lang, L10n.THUNDER_TITLE),
                L10n.t(lang, L10n.THUNDER_SUB), "thundersound", cfg.thunderSound);
        margyt().addSettingsToggle(L10n.t(lang, L10n.SAVER_TITLE),
                L10n.t(lang, L10n.SAVER_SUB), "saverfreeze", cfg.saverFreeze);
        margyt().addSettingsToggle(L10n.t(lang, L10n.TILTWIND_TITLE),
                L10n.t(lang, L10n.TILTWIND_SUB), "tiltwind", cfg.tiltWind);
        margyt().addSettingsToggle(L10n.t(lang, L10n.TOUCHPUSH_TITLE),
                L10n.t(lang, L10n.TOUCHPUSH_SUB), "touchpush", cfg.touchPush);
        margyt().addSettingsToggle(L10n.t(lang, L10n.OVERVIDEO_TITLE),
                L10n.t(lang, L10n.OVERVIDEO_SUB), "overvideo", cfg.overVideo);
        margyt().addSettingsToggle(L10n.t(lang, L10n.MATFLICKER_TITLE),
                L10n.t(lang, L10n.MATFLICKER_SUB), "matrixflicker", cfg.matrixFlicker);
        margyt().addSettingsToggle(L10n.t(lang, L10n.DRONESHOOT_TITLE),
                L10n.t(lang, L10n.DRONESHOOT_SUB), "droneshootdown", cfg.droneShootdown);
        margyt().addSettingsToggle(L10n.t(lang, L10n.AUTOWEATHER_TITLE),
                L10n.t(lang, L10n.AUTOWEATHER_SUB), "autoweather", cfg.autoWeather);
        margyt().addSettingsSlider(L10n.t(lang, L10n.ALPHA_TITLE),
                L10n.t(lang, L10n.ALPHA_SUB), "alpha", 10, 100, cfg.alpha);
        margyt().addSettingsSlider(L10n.t(lang, L10n.DENSITY_TITLE),
                L10n.t(lang, L10n.DENSITY_SUB), "count", 20, 150, cfg.density);
        margyt().addSettingsSlider(L10n.t(lang, L10n.MAINSIZE_TITLE),
                L10n.t(lang, L10n.MAINSIZE_SUB), "mainsize", 40, 400, cfg.mainSize);
        margyt().addSettingsSlider(L10n.t(lang, L10n.WIND_TITLE),
                L10n.t(lang, L10n.WIND_SUB), "wind", 0, 200, cfg.wind);
        margyt().addSettingsSlider(L10n.t(lang, L10n.WEATHERSPEED_TITLE),
                L10n.t(lang, L10n.WEATHERSPEED_SUB), "weatherspeed", 30, 250, cfg.weatherSpeed);
        // Picture-check interval (0.8.41: moved back from the
        // Config section, where 0.8.8 put it and the owner could
        // no longer find it — it lived in Weather up to 0.7.x).
        margyt().addSettingsSlider(L10n.t(lang, L10n.LOOK_TITLE),
                L10n.t(lang, L10n.LOOK_SUB), "lookinterval", 100, 2000, cfg.lookInterval);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BOLTFREQ_TITLE),
                L10n.t(lang, L10n.BOLTFREQ_SUB), "boltfreq", 25, 400, cfg.boltFreq);
        margyt().addSettingsSlider(L10n.t(lang, L10n.THUNDERVOLUME_TITLE),
                L10n.t(lang, L10n.THUNDERVOLUME_SUB), "thundervolume", 0, 100, cfg.thunderVolume);
        margyt().addSettingsSlider(L10n.t(lang, L10n.FOGDENSITY_TITLE),
                L10n.t(lang, L10n.FOGDENSITY_SUB), "fogdensity", 10, 100, cfg.fogDensity);
        margyt().addSettingsSlider(L10n.t(lang, L10n.FOGOPACITY_TITLE),
                L10n.t(lang, L10n.FOGOPACITY_SUB), "fogopacity", 10, 300, cfg.fogOpacity);
        margyt().addSettingsSlider(L10n.t(lang, L10n.AURORASPEED_TITLE),
                L10n.t(lang, L10n.AURORASPEED_SUB), "auroraspeed", 10, 300, cfg.auroraSpeed);
        margyt().addSettingsSlider(L10n.t(lang, L10n.DRONECOUNT_TITLE),
                L10n.t(lang, L10n.DRONECOUNT_SUB), "dronecount", 1, 7, cfg.droneCount);
        margyt().addSettingsSlider(L10n.t(lang, L10n.MATSIZE_TITLE),
                L10n.t(lang, L10n.MATSIZE_SUB), "matrixsize", 60, 200, cfg.matrixSize);
        margyt().addSettingsSlider(L10n.t(lang, L10n.MATSPEED_TITLE),
                L10n.t(lang, L10n.MATSPEED_SUB), "matrixspeed", 40, 250, cfg.matrixSpeed);
        margyt().addSettingsSlider(L10n.t(lang, L10n.MATDENSITY_TITLE),
                L10n.t(lang, L10n.MATDENSITY_SUB), "matrixdensity", 20, 150, cfg.matrixDensity);
        margyt().addSettingsChoice(L10n.t(lang, L10n.SHAPE_TITLE),
                L10n.t(lang, L10n.SHAPE_SUB), "shape", forms, cfg.shape);
        margyt().addSettingsChoice(L10n.t(lang, L10n.RAINSHAPE_TITLE),
                L10n.t(lang, L10n.RAINSHAPE_SUB), "rainshape", rainForms, cfg.rainShape);
        margyt().addSettingsChoice(L10n.t(lang, L10n.RAIN_DIR_TITLE),
                L10n.t(lang, L10n.RAIN_DIR_SUB), "raindir",
                L10n.RAIN_DIRS[lang], cfg.rainDir);
        margyt().addSettingsChoice(L10n.t(lang, L10n.DRONESHAPE_TITLE),
                L10n.t(lang, L10n.DRONESHAPE_SUB), "droneshape", L10n.DRONESHAPES[lang], cfg.droneShape);
        margyt().addSettingsChoice(L10n.t(lang, L10n.MATCOLOUR_TITLE),
                L10n.t(lang, L10n.MATCOLOUR_SUB), "matrixcolour",
                L10n.MATRIXCOLOURS[lang], cfg.matrixColour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.FALL_TITLE),
                L10n.t(lang, L10n.FALL_SUB), "fall", fall, cfg.mode);
        margyt().addSettingsChoice(L10n.t(lang, L10n.NIGHTWEATHER_TITLE),
                L10n.t(lang, L10n.NIGHTWEATHER_SUB), "nightweather", fall, cfg.nightWeather);
        margyt().addSettingsChoice(L10n.t(lang, L10n.COLOUR_TITLE),
                L10n.t(lang, L10n.COLOUR_SUB), "colour", colours, cfg.colour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.TWINKLE_COLOUR_TITLE),
                L10n.t(lang, L10n.TWINKLE_COLOUR_SUB), "twinklecolour", colours, cfg.twinkleColour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.LIGHTNINGCOLOUR_TITLE),
                L10n.t(lang, L10n.LIGHTNINGCOLOUR_SUB), "lightningcolour", colours, cfg.lightningColour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.FPS_TITLE),
                L10n.t(lang, L10n.FPS_SUB), "fpsrate", L10n.FPS_OPTIONS[lang], cfg.fpsChoice);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_BURST));
        margyt().addSettingsToggle(L10n.t(lang, L10n.BURST_TOGGLE_TITLE),
                L10n.t(lang, L10n.BURST_TOGGLE_SUB), "burst", cfg.burst);
        margyt().addSettingsToggle(L10n.t(lang, L10n.BURST_TAP_TITLE),
                L10n.t(lang, L10n.BURST_TAP_SUB), "bursttap", cfg.burstTap);
        margyt().addSettingsToggle(L10n.t(lang, L10n.BURST_TRAIL_TITLE),
                L10n.t(lang, L10n.BURST_TRAIL_SUB), "bursttrail", cfg.burstTrail);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PINDRAW_TITLE),
                L10n.t(lang, L10n.PINDRAW_SUB), "pindraw", cfg.pinDraw);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HAPTICS_TITLE),
                L10n.t(lang, L10n.HAPTICS_SUB), "haptics", cfg.haptics);
        margyt().addSettingsToggle(L10n.t(lang, L10n.BURST_ANYWHERE_TITLE),
                L10n.t(lang, L10n.BURST_ANYWHERE_SUB), "burstanywhere", cfg.burstAnywhere);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BURST_COUNT_TITLE),
                L10n.t(lang, L10n.BURST_COUNT_SUB), "burstcount", 5, 80, cfg.burstCount);
        margyt().addSettingsSlider(L10n.t(lang, L10n.TRAILCOUNT_TITLE),
                L10n.t(lang, L10n.TRAILCOUNT_SUB), "trailcount", 1, 30, cfg.trailCount);
        margyt().addSettingsSlider(L10n.t(lang, L10n.TRAILSPACING_TITLE),
                L10n.t(lang, L10n.TRAILSPACING_SUB), "trailspacing", 4, 40, cfg.trailSpacing);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BURST_SIZE_TITLE),
                L10n.t(lang, L10n.BURST_SIZE_SUB), "burstsize", 40, 400, cfg.burstSize);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BURST_SPEED_TITLE),
                L10n.t(lang, L10n.BURST_SPEED_SUB), "burstspeed", 30, 250, cfg.burstSpeed);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BURST_ALPHA_TITLE),
                L10n.t(lang, L10n.BURST_ALPHA_SUB), "burstalpha", 10, 100, cfg.burstAlpha);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BURSTFORCE_TITLE),
                L10n.t(lang, L10n.BURSTFORCE_SUB), "burstforce", 20, 300, cfg.burstForce);
        margyt().addSettingsSlider(L10n.t(lang, L10n.BURSTGRAVITY_TITLE),
                L10n.t(lang, L10n.BURSTGRAVITY_SUB), "burstgravity", 10, 300, cfg.burstGravity);
        margyt().addSettingsChoice(L10n.t(lang, L10n.BURSTEFFECT_TITLE),
                L10n.t(lang, L10n.BURSTEFFECT_SUB), "bursteffect", L10n.EFFECTS[lang], cfg.burstEffect);
        margyt().addSettingsChoice(L10n.t(lang, L10n.BURST_SHAPE_TITLE),
                L10n.t(lang, L10n.BURST_SHAPE_SUB), "burstshape", forms, cfg.burstShape);
        margyt().addSettingsChoice(L10n.t(lang, L10n.BURST_COLOUR_TITLE),
                L10n.t(lang, L10n.BURST_COLOUR_SUB), "burstcolour", colours, cfg.burstColour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.BURST_BEHAVIOUR_TITLE),
                L10n.t(lang, L10n.BURST_BEHAVIOUR_SUB),
                "burstbehaviour", L10n.BEHAVIOUR[lang], cfg.burstBehaviour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.BURSTFPS_TITLE),
                L10n.t(lang, L10n.BURSTFPS_SUB), "burstfps", L10n.FPS_OPTIONS[lang], cfg.burstFpsChoice);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_TYPING));
        margyt().addSettingsToggle(L10n.t(lang, L10n.TYPINGBURST_TITLE),
                L10n.t(lang, L10n.TYPINGBURST_SUB), "typingburst", cfg.typingBurst);
        margyt().addSettingsToggle(L10n.t(lang, L10n.ERASEBURST_TITLE),
                L10n.t(lang, L10n.ERASEBURST_SUB), "eraseburst", cfg.eraseBurst);
        margyt().addSettingsSlider(L10n.t(lang, L10n.TYPINGCOUNT_TITLE),
                L10n.t(lang, L10n.TYPINGCOUNT_SUB), "typingcount", 1, 20, cfg.typingCount);
        margyt().addSettingsSlider(L10n.t(lang, L10n.TYPINGSIZE_TITLE),
                L10n.t(lang, L10n.TYPINGSIZE_SUB), "typingsize", 40, 400, cfg.typingSize);
        margyt().addSettingsSlider(L10n.t(lang, L10n.TYPINGSPEED_TITLE),
                L10n.t(lang, L10n.TYPINGSPEED_SUB), "typingspeed", 30, 250, cfg.typingSpeed);
        margyt().addSettingsChoice(L10n.t(lang, L10n.TYPINGEFFECT_TITLE),
                L10n.t(lang, L10n.TYPINGEFFECT_SUB), "typingeffect", L10n.EFFECTS[lang], cfg.typingEffect);
        margyt().addSettingsChoice(L10n.t(lang, L10n.TYPINGCOLOUR_TITLE),
                L10n.t(lang, L10n.TYPINGCOLOUR_SUB), "typingcolour", colours, cfg.typingColour);
        margyt().addSettingsChoice(L10n.t(lang, L10n.TYPINGFPS_TITLE),
                L10n.t(lang, L10n.TYPINGFPS_SUB), "typingfps", L10n.FPS_OPTIONS[lang], cfg.typingFpsChoice);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_SOUNDS));
        margyt().addSettingsToggle(L10n.t(lang, L10n.TAPSOUND_TITLE),
                L10n.t(lang, L10n.TAPSOUND_SUB), "tapclick", cfg.tapSound);
        margyt().addSettingsChoice(L10n.t(lang, L10n.TAPCHOICE_TITLE),
                L10n.t(lang, L10n.TAPCHOICE_SUB), "tapsoundchoice", soundChoices, cfg.tapSoundChoice);
        margyt().addSettingsToggle(L10n.t(lang, L10n.LIKESOUND_TITLE),
                L10n.t(lang, L10n.LIKESOUND_SUB), "likesound", cfg.likeSound);
        margyt().addSettingsChoice(L10n.t(lang, L10n.LIKECHOICE_TITLE),
                L10n.t(lang, L10n.LIKECHOICE_SUB), "likesoundchoice", soundChoices, cfg.likeSoundChoice);
        margyt().addSettingsToggle(L10n.t(lang, L10n.SWIPESOUND_TITLE),
                L10n.t(lang, L10n.SWIPESOUND_SUB), "swipesound", cfg.swipeSound);
        margyt().addSettingsChoice(L10n.t(lang, L10n.SWIPECHOICE_TITLE),
                L10n.t(lang, L10n.SWIPECHOICE_SUB), "swipesoundchoice", soundChoices, cfg.swipeSoundChoice);
        margyt().addSettingsSlider(L10n.t(lang, L10n.SOUNDVOL_TITLE),
                L10n.t(lang, L10n.SOUNDVOL_SUB), "soundvolume", 10, 100, cfg.soundVolume);
        margyt().addSettingsRow(L10n.t(lang, L10n.URLSOUND_TITLE),
                L10n.t(lang, L10n.URLSOUND_SUB), () -> openUrlSoundDialog());

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_TWEAKS));
        margyt().addSettingsToggle(L10n.t(lang, L10n.SNOWBTN_TITLE),
                L10n.t(lang, L10n.SNOWBTN_SUB), "snowbtn", cfg.snowOn);
        String[] snowActionOptions = L10n.SNOWACTION_OPTIONS[lang];
        if (!cfg.showDebugLogs) {
            // The Screen logs (Hidden) option exists only when the
            // Debug logs section is enabled in the service dialog; the
            // host fixes options at registration, so toggling the
            // section needs a TikTok restart.
            snowActionOptions = new String[]{snowActionOptions[0],
                    snowActionOptions[1], snowActionOptions[2]};
        }
        margyt().addSettingsChoice(L10n.t(lang, L10n.SNOWACTION_TITLE),
                L10n.t(lang, L10n.SNOWACTION_SUB), "snowaction",
                snowActionOptions, cfg.snowAction);
        margyt().addSettingsToggle(L10n.t(lang, L10n.SNOWHOLDRESTART_TITLE),
                L10n.t(lang, L10n.SNOWHOLDRESTART_SUB), "snowholdrestart", cfg.snowHoldRestart);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDETAKO_TITLE),
                L10n.t(lang, L10n.HIDETAKO_SUB), "hidetako", cfg.hideTako);
        margyt().addSettingsToggle(L10n.t(lang, L10n.SHAKESHATTER_TITLE),
                L10n.t(lang, L10n.SHAKESHATTER_SUB), "shakeshatter", cfg.shakeShatter);
        margyt().addSettingsSlider(L10n.t(lang, L10n.SHAKEFORCE_TITLE),
                L10n.t(lang, L10n.SHAKEFORCE_SUB), "shakeforce", 150, 400, cfg.shakeForce);
        margyt().addSettingsToggle(L10n.t(lang, L10n.TRANSCOMMENTS_TITLE),
                L10n.t(lang, L10n.TRANSCOMMENTS_SUB), "transparentcomments", cfg.transparentComments);
        margyt().addSettingsSlider(L10n.t(lang, L10n.COMMENTSALPHA_TITLE),
                L10n.t(lang, L10n.COMMENTSALPHA_SUB), "commentsalpha", 0, 100, cfg.commentsAlpha);
        margyt().addSettingsToggle(L10n.t(lang, L10n.KEEPFULL_TITLE),
                L10n.t(lang, L10n.KEEPFULL_SUB), "keepvideofull", cfg.keepVideoFull);

        // Bottom tab bar (Home/Friends/Inbox/Profile) and the top strip
        // (Following/For You/Shop): everything that customizes those two.
        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_PANEL));
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDECREATE_TITLE),
                L10n.t(lang, L10n.HIDECREATE_SUB), "hidecreate", cfg.hideCreate);
        margyt().addSettingsToggle(L10n.t(lang, L10n.SEARCHPLUS_TITLE),
                L10n.t(lang, L10n.SEARCHPLUS_SUB), "searchplus", cfg.searchPlus);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDESHOP_TITLE),
                L10n.t(lang, L10n.HIDESHOP_SUB), "hideshop", cfg.hideShop);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDEINBOXBADGE_TITLE),
                L10n.t(lang, L10n.HIDEINBOXBADGE_SUB), "hideinboxbadge", cfg.hideInboxBadge);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDETOPTABS_TITLE),
                L10n.t(lang, L10n.HIDETOPTABS_SUB), "hidetoptabs", cfg.hideTopTabs);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDEFRIENDS_TITLE),
                L10n.t(lang, L10n.HIDEFRIENDS_SUB), "hidefriendstab", cfg.hideFriends);
        margyt().addSettingsToggle(L10n.t(lang, L10n.MYAVATAR_TITLE),
                L10n.t(lang, L10n.MYAVATAR_SUB), "myavatartab", cfg.myAvatarTab);
        margyt().addSettingsToggle(L10n.t(lang, L10n.HIDEPANELLABELS_TITLE),
                L10n.t(lang, L10n.HIDEPANELLABELS_SUB), "hidepanellabels", cfg.hidePanelLabels);
        margyt().addSettingsToggle(L10n.t(lang, L10n.RENAME_TITLE),
                L10n.t(lang, L10n.RENAME_SUB), "renametabs", cfg.renameTabs);
        for (int tab = 0; tab < 6; tab++) {
            final int t = tab;
            margyt().addSettingsRow(L10n.TABNAMES[lang][t], cfg.tabNames[t],
                    () -> openRenameTabDialog(t));
        }

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_TWEAKSTT)
                + (ttVersion.length() > 0 ? " " + ttVersion : ""));
        margyt().addSettingsToggle(L10n.t(lang, L10n.UNFOLLOW_TITLE),
                L10n.t(lang, L10n.UNFOLLOW_SUB), "unfollowbutton", cfg.unfollowBtn);
        margyt().addSettingsSlider(L10n.t(lang, L10n.UNFOLLOW_INTERVAL_TITLE),
                L10n.t(lang, L10n.UNFOLLOW_INTERVAL_SUB), "unfollowinterval",
                100, 2000, cfg.unfollowInterval);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_TILKAYO));
        margyt().addSettingsToggle(L10n.t(lang, L10n.PET_TITLE),
                L10n.t(lang, L10n.PET_SUB), "peton", cfg.petOn);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETSTEAL_TITLE),
                L10n.t(lang, L10n.PETSTEAL_SUB), "petsteal", cfg.petSteal);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETSOUND_TITLE),
                L10n.t(lang, L10n.PETSOUND_SUB), "petsound", cfg.petSound);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETPHRASES_TITLE),
                L10n.t(lang, L10n.PETPHRASES_SUB), "petphrases", cfg.petPhrases);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETNOVIDEO_TITLE),
                L10n.t(lang, L10n.PETNOVIDEO_SUB), "petnovideo", cfg.petNoVideo);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETFLIP_TITLE),
                L10n.t(lang, L10n.PETFLIP_SUB), "petflip", cfg.petFlip);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETLIKE_TITLE),
                L10n.t(lang, L10n.PETLIKE_SUB), "petlike", cfg.petLike);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETCHASE_TITLE),
                L10n.t(lang, L10n.PETCHASE_SUB), "petchasefinger", cfg.petChaseFinger);
        margyt().addSettingsToggle(L10n.t(lang, L10n.PETTAPHEARTS_TITLE),
                L10n.t(lang, L10n.PETTAPHEARTS_SUB), "pettaphearts", cfg.petTapHearts);
        margyt().addSettingsSlider(L10n.t(lang, L10n.PETSPEED_TITLE),
                L10n.t(lang, L10n.PETSPEED_SUB), "petspeed", 40, 250, cfg.petSpeed);
        margyt().addSettingsSlider(L10n.t(lang, L10n.PETSIZE_TITLE),
                L10n.t(lang, L10n.PETSIZE_SUB), "petsize", 40, 200, cfg.petSize);
        margyt().addSettingsSlider(L10n.t(lang, L10n.PETCOUNT_TITLE),
                L10n.t(lang, L10n.PETCOUNT_SUB), "petcount", 1, 5, cfg.petCount);
        margyt().addSettingsSlider(L10n.t(lang, L10n.PETSTEALINT_TITLE),
                L10n.t(lang, L10n.PETSTEALINT_SUB), "petstealinterval",
                5, 60, cfg.petStealInterval);
        margyt().addSettingsChoice(L10n.t(lang, L10n.PETSKIN_TITLE),
                L10n.t(lang, L10n.PETSKIN_SUB), "petskin",
                L10n.PETSKINS[lang], cfg.petSkin);
        margyt().addSettingsChoice(L10n.t(lang, L10n.PETSPAWN_TITLE),
                L10n.t(lang, L10n.PETSPAWN_SUB), "petsoundspawn",
                petSoundChoices, cfg.petSpawnChoice);
        margyt().addSettingsChoice(L10n.t(lang, L10n.PETSTEALSND_TITLE),
                L10n.t(lang, L10n.PETSTEALSND_SUB), "petsoundsteal",
                petSoundChoices, cfg.petStealChoice);
        margyt().addSettingsChoice(L10n.t(lang, L10n.PETTAP_TITLE),
                L10n.t(lang, L10n.PETTAP_SUB), "petsoundtap",
                petSoundChoices, cfg.petTapChoice);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_VIDEOFX));
        margyt().addSettingsChoice(L10n.t(lang, L10n.VIDEOFX_TITLE),
                L10n.t(lang, L10n.VIDEOFX_SUB), "videofilter",
                L10n.VIDEOFX_OPTIONS[lang], cfg.videoFilter);
        margyt().addSettingsSlider(L10n.t(lang, L10n.VIDEOFX_STRENGTH_TITLE),
                L10n.t(lang, L10n.VIDEOFX_STRENGTH_SUB), "videofilterstrength",
                20, 200, cfg.videoFilterStrength);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_QUICKBTN));
        margyt().addSettingsChoice(L10n.t(lang, L10n.QUICKBTN_TITLE),
                L10n.t(lang, L10n.QUICKBTN_SUB), "quickbutton",
                L10n.QUICK_OPTIONS[lang], cfg.quickButton);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_SCREENLOG));
        margyt().addSettingsToggle(L10n.t(lang, L10n.SCREENLOG_TITLE),
                L10n.t(lang, L10n.SCREENLOG_SUB), "screenlogon", cfg.screenLogOn);
        margyt().addSettingsSlider(L10n.t(lang, L10n.SCREENLOGLINES_TITLE),
                L10n.t(lang, L10n.SCREENLOGLINES_SUB), "screenloglines",
                3, 20, cfg.screenLogLines);
        margyt().addSettingsChoice(L10n.t(lang, L10n.SCREENLOGLEVEL_TITLE),
                L10n.t(lang, L10n.SCREENLOGLEVEL_SUB), "screenloglevel",
                L10n.SCREENLOGLEVEL_OPTIONS[lang], cfg.screenLogLevel);
        margyt().addSettingsChoice(L10n.t(lang, L10n.SCREENLOGPOS_TITLE),
                L10n.t(lang, L10n.SCREENLOGPOS_SUB), "screenlogpos",
                L10n.SCREENLOGPOS_OPTIONS[lang], cfg.screenLogPos);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_LANG));
        margyt().addSettingsChoice(L10n.t(lang, L10n.LANG_TITLE),
                L10n.t(lang, L10n.LANG_SUB), "lang", L10n.LANG_OPTIONS, cfg.langPref);

        margyt().addSettingsSection(L10n.t(lang, L10n.SEC_CONFIG));
        margyt().addSettingsRow(L10n.t(lang, L10n.EMOJI_TITLE),
                L10n.t(lang, L10n.EMOJI_SUB), () -> openEmojiDialog());
        margyt().addSettingsRow(L10n.t(lang, L10n.CONFIGCOPY_TITLE),
                L10n.t(lang, L10n.CONFIGCOPY_SUB), () -> copyConfigCode());
        margyt().addSettingsRow(L10n.t(lang, L10n.CONFIGIMPORT_TITLE),
                L10n.t(lang, L10n.CONFIGIMPORT_SUB), () -> openConfigImportDialog());
        margyt().addSettingsRow(L10n.t(lang, L10n.RESET_TITLE),
                L10n.t(lang, L10n.RESET_SUB), () -> confirmResetSettings());
        margyt().addSettingsRow(L10n.t(lang, L10n.CACHE_TITLE),
                L10n.t(lang, L10n.CACHE_SUB), () -> clearSoundCache());

        margyt().addSettingsSection("by DeepSeek & @openjdk17");
        margyt().addSettingsSection("Whimsy " + VERSION);

        margyt().onUiThread(() -> {
            Activity now = margyt().screen();
            if (now != null) attach(now);
        });
    }

    @Override
    public void onScreen(Activity activity, String name) {
        try {
            lastScreen = name != null ? name
                    : (activity != null ? activity.getClass().getName() : "");
        } catch (Throwable ignored) {
        }
        try {
            if (cfg.quickButton != 0 && activity != null
                    && activity.getClass().getName().startsWith("com.ss.")) {
                final int choice = cfg.quickButton;
                margyt().offer(L10n.QUICK_OPTIONS[cfg.effectiveLang()][choice],
                        () -> runQuickButton(choice));
            }
        } catch (Throwable ignored) {
        }
    }

    // ---- feed author capture for the unfollow button (Tweaks for TikTok) ----

    static final class AuthorInfo {
        final String nickname;
        final String uid;
        final String secUid;
        final String uniqueId;
        final int followStatus;
        final boolean following;
        final Object authorRef;

        AuthorInfo(String nickname, String uid, String secUid, String uniqueId,
                int followStatus, Object authorRef) {
            this.nickname = nickname;
            this.uid = uid == null ? "" : uid;
            this.secUid = secUid == null ? "" : secUid;
            this.uniqueId = uniqueId == null ? "" : uniqueId;
            this.followStatus = followStatus;
            this.following = followStatus != 0;
            this.authorRef = authorRef;
        }

        AuthorInfo withFollowing(boolean value) {
            return new AuthorInfo(nickname, uid, secUid, uniqueId, value ? 1 : 0, authorRef);
        }
    }

    private static final java.util.HashMap<String, AuthorInfo> feedAuthors =
            new java.util.HashMap<String, AuthorInfo>();
    private long autoHourCheckedAtMs;
    private int autoHourCached = -1;

    private boolean isNightHour() {
        try {
            long nowMs = System.currentTimeMillis();
            if (nowMs - autoHourCheckedAtMs > 60000 || autoHourCached < 0) {
                autoHourCheckedAtMs = nowMs;
                autoHourCached = java.util.Calendar.getInstance()
                        .get(java.util.Calendar.HOUR_OF_DAY);
            }
        } catch (Throwable ignored) {
            return false;
        }
        return autoHourCached >= 22 || autoHourCached < 6;
    }

    private static final java.util.HashMap<String, Boolean> unfollowOverride =
            new java.util.HashMap<String, Boolean>();
    static volatile String unfollowNote = "-";
    private static final java.util.HashMap<String, java.lang.reflect.Method> feedMethods =
            new java.util.HashMap<String, java.lang.reflect.Method>();

    /** Pet-choice index (0=Off, 1..3 synth, 4+ bank) for a SoundBank file name. */
    private static int petSoundDefault(String bankName, int fallback) {
        for (int i = 0; i < SoundBank.NAMES.length; i++) {
            if (bankName.equals(SoundBank.NAMES[i])) return 4 + i;
        }
        return fallback;
    }

    private static String truncateNote(String text) {
        if (text == null) return "?";
        return text.length() > 160 ? text.substring(0, 160) : text;
    }

    static void setUnfollowFollowing(String nickname, boolean following) {
        if (nickname == null) return;
        synchronized (unfollowOverride) {
            unfollowOverride.put(nickname, Boolean.valueOf(following));
        }
    }

    static Boolean unfollowOverrideFor(String nickname) {
        if (nickname == null) return null;
        synchronized (unfollowOverride) {
            return unfollowOverride.get(nickname);
        }
    }

    static AuthorInfo authorForDesc(String desc) {
        if (desc == null || desc.length() == 0) return null;
        String stripped = desc.endsWith(" profile")
                ? desc.substring(0, desc.length() - 8) : desc;
        AuthorInfo found = null;
        synchronized (feedAuthors) {
            // Tiered matching: a loose contains() first-match can hijack a
            // shorter nickname inside another author's description and
            // report somebody else's follow state. Exact/prefix wins;
            // contains() is a last resort for longer nicknames only.
            for (AuthorInfo ai : feedAuthors.values()) {
                if (stripped.equals(ai.nickname)
                        || stripped.equals("@" + ai.nickname)) {
                    found = ai;
                    break;
                }
            }
            if (found == null) {
                for (AuthorInfo ai : feedAuthors.values()) {
                    String nick = ai.nickname;
                    if (stripped.startsWith(nick + " ")
                            || stripped.startsWith("@" + nick + " ")
                            || stripped.startsWith(nick + "@")) {
                        found = ai;
                        break;
                    }
                }
            }
            if (found == null) {
                for (AuthorInfo ai : feedAuthors.values()) {
                    String nick = ai.nickname;
                    if (nick.length() >= 4 && stripped.contains(nick)) {
                        found = ai;
                        break;
                    }
                }
            }
        }
        if (found == null) return null;
        // The captured status goes stale when the user (un)follows on the feed:
        // TikTok mutates the same author object, so re-read it live.
        if (found.authorRef != null) {
            Object status = feedGet(found.authorRef, "getFollowStatus", "followStatus");
            if (status instanceof Number) {
                found = new AuthorInfo(found.nickname, found.uid, found.secUid,
                        found.uniqueId, ((Number) status).intValue(), found.authorRef);
            }
        }
        Boolean override;
        synchronized (unfollowOverride) {
            override = unfollowOverride.get(found.nickname);
        }
        if (override != null) {
            if (override.booleanValue() == found.following) {
                return found.withFollowing(override.booleanValue());
            }
            synchronized (unfollowOverride) {
                unfollowOverride.remove(found.nickname);
            }
        }
        return found;
    }

    private static Object feedGet(Object target, String getter, String field) {
        if (target == null) return null;
        String key = target.getClass().getName() + "#" + getter;
        java.lang.reflect.Method method;
        synchronized (feedMethods) {
            method = feedMethods.get(key);
            if (method == null) {
                try {
                    method = target.getClass().getMethod(getter);
                } catch (Throwable ignored) {
                    method = null;
                }
                feedMethods.put(key, method);
            }
        }
        if (method != null) {
            try {
                return method.invoke(target);
            } catch (Throwable ignored) {
            }
        }
        try {
            return target.getClass().getField(field).get(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String feedString(Object target, String getter, String field) {
        Object value = feedGet(target, getter, field);
        return value instanceof String ? (String) value : "";
    }

    @Override
    public java.util.List onFeed(java.util.List posts) {
        if (!cfg.unfollowBtn) return posts;
        try {
            if (posts != null && !posts.isEmpty()) {
                java.util.HashMap<String, AuthorInfo> captured =
                        new java.util.HashMap<String, AuthorInfo>();
                for (Object post : posts) {
                    Object author = feedGet(post, "getAuthor", "author");
                    if (author == null) continue;
                    String nickname = feedString(author, "getNickname", "nickname");
                    if (nickname.length() == 0) continue;
                    Object status = feedGet(author, "getFollowStatus", "followStatus");
                    int followStatus = status instanceof Number ? ((Number) status).intValue() : 0;
                    captured.put(nickname, new AuthorInfo(nickname,
                            feedString(author, "getUid", "uid"),
                            feedString(author, "getSecUid", "secUid"),
                            feedString(author, "getUniqueId", "uniqueId"),
                            followStatus, author));
                }
                synchronized (feedAuthors) {
                    if (feedAuthors.size() > 400) feedAuthors.clear();
                    feedAuthors.putAll(captured);
                }
                if ((unfollowNote.startsWith("feed:") || "-".equals(unfollowNote))
                        && !captured.isEmpty()) {
                    AuthorInfo first = captured.values().iterator().next();
                    unfollowNote = "feed: " + first.nickname + " status=" + first.followStatus
                            + " uid=" + first.uid;
                }
            }
        } catch (Throwable ignored) {
        }
        return posts;
    }

    private void runQuickButton(int choice) {
        try {
            if (choice == 1) {
                String id = margyt().currentVideoId();
                if (id != null && id.length() > 0) {
                    margyt().copyText("https://www.tiktok.com/video/" + id);
                }
            } else if (choice == 2) {
                for (int i = LIVE.size() - 1; i >= 0; i--) {
                    SnowView view = LIVE.get(i);
                    if (view != null && view.toggleRubble()) break;
                }
            } else if (choice == 3) {
                for (int i = LIVE.size() - 1; i >= 0; i--) {
                    SnowView view = LIVE.get(i);
                    if (view != null) view.debugBurst();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static final String URLSOUNDS_KEY = "urlsounds";

    private void refreshRuntimeSounds() {
        ArrayList<String> names = new ArrayList<String>();
        ArrayList<File> files = new ArrayList<File>();
        try {
            String raw = margyt().getString(URLSOUNDS_KEY, "");
            File dir = new File(margyt().context().getCacheDir(), "whimsy_sounds");
            if (raw != null && raw.length() > 0) {
                for (String line : raw.split("\n")) {
                    int tab = line.indexOf('\t');
                    if (tab <= 0) continue;
                    String fn = line.substring(tab + 1).trim();
                    if (fn.length() == 0 || fn.contains("/") || fn.contains("..")) continue;
                    File f = new File(dir, fn);
                    if (f.exists()) {
                        names.add(line.substring(0, tab).trim());
                        files.add(f);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        Sounds.setRuntime(names, files);
    }

    private void confirmResetSettings() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            int lang = cfg.effectiveLang();
            try {
                TextView message = new TextView(a);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                message.setPadding(pad, pad, pad, pad);
                message.setTextColor(0xFFFFFFFF);
                message.setText(L10n.t(lang, L10n.RESET_SUB));
                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.t(lang, L10n.RESET_TITLE));
                builder.setView(message);
                builder.setPositiveButton(L10n.t(lang, L10n.RESET_BUTTON), (dialog, which) -> {
                    try {
                        margyt().prefs().edit().clear().apply();
                    } catch (Throwable ignored) {
                    }
                    userPresets.clear();
                    load();
                    refreshRuntimeSounds();
                    broadcast();
                    try {
                        plog(L10n.t(cfg.effectiveLang(), L10n.RESET_DONE_LOG));
                    } catch (Throwable ignored) {
                    }
                    restartTikTokSoon();
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
        });
    }

    // A full reset clears prefs behind the host's back: already-built
    // switch/slider views keep stale checked states and labels until rows
    // are re-registered in onStart, which only a fresh process does. So
    // reset guarantees a restart: relaunch intent now, an alarm as a
    // fallback delivery after the kill, then kill our own process so the
    // next launch re-registers the whole sheet from defaults.
    private void restartTikTokSoon() {
        try {
            android.os.Handler handler = new android.os.Handler(
                    android.os.Looper.getMainLooper());
            handler.postDelayed(() -> {
                android.content.Context ctx = null;
                android.content.Intent launch = null;
                try {
                    ctx = margyt().context();
                    launch = ctx.getPackageManager()
                            .getLaunchIntentForPackage(ctx.getPackageName());
                } catch (Throwable ignored) {
                }
                if (ctx != null && launch != null) {
                    try {
                        android.content.Intent restart = android.content.Intent
                                .makeRestartActivityTask(launch.getComponent());
                        restart.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(restart);
                    } catch (Throwable ignored) {
                    }
                    try {
                        android.app.PendingIntent pi = android.app.PendingIntent
                                .getActivity(ctx, 0, launch,
                                        android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                                | android.app.PendingIntent.FLAG_IMMUTABLE);
                        android.app.AlarmManager alarms = (android.app.AlarmManager)
                                ctx.getSystemService(android.content.Context.ALARM_SERVICE);
                        long at = System.currentTimeMillis() + 1500;
                        try {
                            alarms.setExact(android.app.AlarmManager.RTC_WAKEUP, at, pi);
                        } catch (Throwable ignored) {
                            alarms.set(android.app.AlarmManager.RTC_WAKEUP, at, pi);
                        }
                    } catch (Throwable ignored) {
                    }
                }
                try {
                    android.os.Process.killProcess(android.os.Process.myPid());
                } catch (Throwable ignored) {
                }
            }, 700);
        } catch (Throwable ignored) {
        }
    }

    private void clearSoundCache() {
        int removed = 0;
        try {
            File dir = new File(margyt().context().getCacheDir(), "whimsy_sounds");
            removed += deleteRecursively(dir);
            File downloads = new File(margyt().context().getFilesDir(),
                    "margyt/plugin-downloads/" + margyt().id());
            removed += deleteRecursively(downloads);
            margyt().prefs().edit().remove(URLSOUNDS_KEY).apply();
            Sounds.setRuntime(new ArrayList<String>(), new ArrayList<File>());
        } catch (Throwable ignored) {
        }
        try {
            plog(L10n.t(cfg.effectiveLang(), L10n.CACHE_DONE_LOG) + " " + removed);
        } catch (Throwable ignored) {
        }
    }

    private static int deleteRecursively(File file) {
        try {
            if (file == null || !file.exists()) return 0;
            int removed = 0;
            if (file.isDirectory()) {
                File[] children = file.listFiles();
                if (children != null) {
                    for (File child : children) removed += deleteRecursively(child);
                }
            }
            if (file.delete()) removed++;
            return removed;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static String lastEmojiRaw;
    private static String lastEmojiClean;

    private static String sanitizeEmoji(String raw) {
        if (raw == null) return "❄";
        // load() re-reads prefs every 500 ms; the emoji pref almost never
        // changes, so skip the trim/substring work for the same raw value.
        if (raw.equals(lastEmojiRaw) && lastEmojiClean != null) {
            return lastEmojiClean;
        }
        String t = raw.trim();
        String clean;
        if (t.length() == 0) {
            clean = "❄";
        } else {
            int count = 0;
            int end = 0;
            while (end < t.length() && count < 5) {
                int cp = t.codePointAt(end);
                end += Character.charCount(cp);
                count++;
            }
            clean = t.substring(0, end);
        }
        lastEmojiRaw = raw;
        lastEmojiClean = clean;
        return clean;
    }

    private void openEmojiDialog() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                final EditText input = new EditText(a);
                input.setText(cfg.emoji);
                input.setSelection(input.getText().length());
                input.setTextColor(0xFFFFFFFF);
                input.setSingleLine(true);
                root.addView(input);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.t(lang, L10n.EMOJI_TITLE));
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.PRESET_SAVE_BUTTON), (dialog, which) -> {
                    try {
                        margyt().putString("emojisnow", sanitizeEmoji(input.getText().toString()));
                        load();
                    } catch (Throwable ignored) {
                    }
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor, L10n.t(lang, L10n.EMOJI_TITLE));
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView saveButton = findTextByContent(decor, L10n.t(lang, L10n.PRESET_SAVE_BUTTON));
                    if (saveButton != null) saveButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor, L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
                input.requestFocus();
            } catch (Throwable ignored) {
            }
        });
    }

    private void openUrlSoundDialog() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                final EditText input = new EditText(a);
                input.setHint(L10n.t(lang, L10n.URLSOUND_HINT));
                input.setTextColor(0xFFFFFFFF);
                input.setHintTextColor(0xFF9AA39B);
                input.setSingleLine(true);
                root.addView(input);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.t(lang, L10n.URLSOUND_TITLE));
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.URLSOUND_BUTTON), (dialog, which) -> {
                    String url = input.getText().toString().trim();
                    if (url.length() == 0) return;
                    try {
                        margyt().away("urlsound", () -> addUrlSound(url));
                    } catch (Throwable ignored) {
                    }
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor, L10n.t(lang, L10n.URLSOUND_TITLE));
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView addButton = findTextByContent(decor, L10n.t(lang, L10n.URLSOUND_BUTTON));
                    if (addButton != null) addButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor, L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
                input.requestFocus();
            } catch (Throwable thrown) {
                try {
                    elog("url sound dialog failed: " + thrown);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void addUrlSound(String url) {
        int lang = cfg.effectiveLang();
        try {
            byte[] data = margyt().fetch(url);
            if (data == null || data.length == 0 || data.length > 512 * 1024) {
                throw new IllegalStateException("size");
            }
            String base = url;
            int q = base.indexOf('?');
            if (q >= 0) base = base.substring(0, q);
            int slash = base.lastIndexOf('/');
            if (slash >= 0) base = base.substring(slash + 1);
            base = base.replaceAll("[^A-Za-z0-9._-]", "_");
            if (base.length() == 0 || base.indexOf('.') < 0) {
                base = "sound_" + (System.currentTimeMillis() % 100000) + ".mp3";
            }
            String fname = "url_" + (System.currentTimeMillis() % 100000000L) + "_" + base;
            File dir = new File(margyt().context().getCacheDir(), "whimsy_sounds");
            if (!dir.exists()) dir.mkdirs();
            File file = Sounds.writeAtomic(dir, fname, data);
            String display = base;
            int dot = display.lastIndexOf('.');
            if (dot > 0) display = display.substring(0, dot);
            if (display.length() == 0) display = fname;
            String raw = margyt().getString(URLSOUNDS_KEY, "");
            margyt().putString(URLSOUNDS_KEY,
                    raw + (raw != null && raw.length() > 0 ? "\n" : "") + display + "\t" + fname);
            Sounds.addRuntime(display, file);
            try {
                plog(L10n.t(lang, L10n.URLSOUND_OK_LOG));
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
            try {
                elog(L10n.t(lang, L10n.URLSOUND_FAIL_LOG));
            } catch (Throwable ignored2) {
            }
        }
    }

    @Override
    public void onSettingsChanged(String key) {
        lastSheetVisibilityAt = 0;
        load();
        if ("lang".equals(key)) {
            try {
                plog(L10n.t(cfg.effectiveLang(), L10n.LOG_LANG_RESTART));
            } catch (Throwable ignored) {
            }
        }
        broadcast();
    }

    private void registerPresetRow(final String name) {
        if (!registeredPresets.add(name)) return;
        try {
            margyt().addSettingsRow(name,
                    L10n.t(cfg.effectiveLang(), L10n.PRESET_APPLY_SUB),
                    () -> applyUserPreset(name));
        } catch (Throwable ignored) {
        }
    }

    private void applyUserPreset(String name) {
        ArrayList<Presets.Preset> list = Presets.load(margyt());
        Presets.Preset preset = Presets.find(list, name);
        if (preset == null) return;
        Presets.apply(margyt(), preset);
        presetJustApplied = true; // per-mode snapshots adopt preset values (0.8.46)
        load();
        broadcast();
    }

    private void openDeletePreset() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            int lang = cfg.effectiveLang();
            ArrayList<Presets.Preset> list = Presets.load(margyt());
            userPresets.clear();
            userPresets.addAll(list);
            if (list.isEmpty()) {
                try {
                    margyt().showWindow(L10n.t(lang, L10n.PRESET_DELETE_TITLE),
                            L10n.t(lang, L10n.PRESET_EMPTY_LOG));
                } catch (Throwable ignored) {
                }
                return;
            }
            String[] names = new String[list.size()];
            for (int i = 0; i < list.size(); i++) {
                names[i] = list.get(i).name;
            }
            try {
                margyt().choose(L10n.t(lang, L10n.PRESET_DELETE_TITLE), names, index -> {
                    if (index < 0 || index >= list.size()) return;
                    String removed = list.get(index).name;
                    list.remove(index);
                    Presets.persist(margyt(), list);
                    userPresets.clear();
                    userPresets.addAll(list);
                    registeredPresets.remove(removed);
                    try {
                        plog(L10n.t(cfg.effectiveLang(), L10n.PRESET_DELETED_LOG) + " " + removed);
                    } catch (Throwable ignored) {
                    }
                });
            } catch (Throwable ignored) {
            }
        });
    }

    private void exportPresets() {
        int lang = cfg.effectiveLang();
        ArrayList<Presets.Preset> list = Presets.load(margyt());
        userPresets.clear();
        userPresets.addAll(list);
        if (list.isEmpty()) {
            try {
                margyt().showWindow(L10n.t(lang, L10n.PRESET_EXPORT_TITLE),
                        L10n.t(lang, L10n.PRESET_EMPTY_LOG));
            } catch (Throwable ignored) {
            }
            return;
        }
        try {
            margyt().copyText(Presets.encode(list));
            plog(L10n.t(lang, L10n.PRESET_EXPORTED_LOG) + " " + list.size());
        } catch (Throwable ignored) {
        }
    }

    private void copyConfigCode() {
        try {
            ArrayList<Presets.Preset> one = new ArrayList<Presets.Preset>();
            one.add(Presets.snapshot("config", cfg));
            margyt().copyText(Presets.encode(one));
            plog(L10n.t(cfg.effectiveLang(), L10n.CONFIGCOPY_LOG));
        } catch (Throwable ignored) {
        }
    }

    private void openConfigImportDialog() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                final EditText input = new EditText(a);
                input.setHint(L10n.t(lang, L10n.PRESET_IMPORT_HINT));
                input.setTextColor(0xFFFFFFFF);
                input.setHintTextColor(0xFF9AA39B);
                input.setSingleLine(false);
                input.setMinLines(3);
                root.addView(input);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.t(lang, L10n.CONFIGIMPORT_TITLE));
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.PRESET_IMPORT_BUTTON), (dialog, which) -> {
                    ArrayList<Presets.Preset> parsed = Presets.parse(input.getText().toString());
                    int langNow = cfg.effectiveLang();
                    if (parsed.isEmpty()) {
                        try {
                            wlog(L10n.t(langNow, L10n.PRESET_IMPORT_BAD_LOG));
                        } catch (Throwable ignored) {
                        }
                        return;
                    }
                    try {
                        Presets.apply(margyt(), parsed.get(0));
                        presetJustApplied = true;
                    } catch (Throwable ignored) {
                    }
                    load();
                    broadcast();
                    refreshRuntimeSounds();
                    try {
                        plog(L10n.t(langNow, L10n.CONFIGIMPORT_OK));
                    } catch (Throwable ignored) {
                    }
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor,
                            L10n.t(lang, L10n.CONFIGIMPORT_TITLE));
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView importButton = findTextByContent(decor,
                            L10n.t(lang, L10n.PRESET_IMPORT_BUTTON));
                    if (importButton != null) importButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor,
                            L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
                input.requestFocus();
            } catch (Throwable thrown) {
                elog("config import dialog failed: " + thrown);
            }
        });
    }

    private void openImportPresetDialog() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                final EditText input = new EditText(a);
                input.setHint(L10n.t(lang, L10n.PRESET_IMPORT_HINT));
                input.setTextColor(0xFFFFFFFF);
                input.setHintTextColor(0xFF9AA39B);
                input.setSingleLine(false);
                input.setMinLines(3);
                root.addView(input);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.t(lang, L10n.PRESET_IMPORT_TITLE));
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.PRESET_IMPORT_BUTTON), (dialog, which) -> {
                    ArrayList<Presets.Preset> parsed = Presets.parse(input.getText().toString());
                    int langNow = cfg.effectiveLang();
                    if (parsed.isEmpty()) {
                        try {
                            wlog(L10n.t(langNow, L10n.PRESET_IMPORT_BAD_LOG));
                        } catch (Throwable ignored) {
                        }
                        return;
                    }
                    ArrayList<Presets.Preset> list = Presets.load(margyt());
                    for (int i = 0; i < parsed.size(); i++) {
                        Presets.put(list, parsed.get(i));
                    }
                    Presets.persist(margyt(), list);
                    userPresets.clear();
                    userPresets.addAll(list);
                    for (int i = 0; i < parsed.size(); i++) {
                        registerPresetRow(parsed.get(i).name);
                    }
                    try {
                        plog(L10n.t(langNow, L10n.PRESET_IMPORTED_LOG) + " " + parsed.size());
                    } catch (Throwable ignored) {
                    }
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor, L10n.t(lang, L10n.PRESET_IMPORT_TITLE));
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView importButton = findTextByContent(decor, L10n.t(lang, L10n.PRESET_IMPORT_BUTTON));
                    if (importButton != null) importButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor, L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
                input.requestFocus();
            } catch (Throwable thrown) {
                elog("preset import dialog failed: " + thrown);
            }
        });
    }

    private static TextView findTextByContent(View view, String text) {
        if (view == null) return null;
        if (view instanceof TextView && text.equals(viewText((TextView) view))) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findTextByContent(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String viewText(TextView view) {
        try {
            CharSequence cs = view.getText();
            return cs == null ? "" : cs.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private void openRenameTabDialog(final int tab) {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            load();
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                final EditText input = new EditText(a);
                input.setText(cfg.tabNames[tab]);
                input.setTextColor(0xFFFFFFFF);
                input.setHintTextColor(0xFF9AA39B);
                input.setSingleLine(true);
                root.addView(input);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.TABNAMES[lang][tab]);
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.PRESET_SAVE_BUTTON), (dialog, which) -> {
                    String v = input.getText().toString().trim()
                            .replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
                    int langNow = cfg.effectiveLang();
                    if (v.length() == 0) v = L10n.TABNAMES[langNow][tab];
                    if (v.length() > 16) v = v.substring(0, 16);
                    try {
                        margyt().putString("tabname" + tab, v);
                    } catch (Throwable ignored) {
                    }
                    load();
                    broadcast();
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor, L10n.TABNAMES[lang][tab]);
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView saveButton = findTextByContent(decor, L10n.t(lang, L10n.PRESET_SAVE_BUTTON));
                    if (saveButton != null) saveButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor, L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
                input.requestFocus();
                input.setSelection(input.getText().length());
            } catch (Throwable thrown) {
                elog("rename tab dialog failed: " + thrown);
            }
        });
    }

    private void openSavePresetDialog() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            load();
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                final EditText input = new EditText(a);
                input.setHint(L10n.t(lang, L10n.PRESET_NAME_HINT));
                input.setTextColor(0xFFFFFFFF);
                input.setHintTextColor(0xFF9AA39B);
                input.setSingleLine(true);
                root.addView(input);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle(L10n.t(lang, L10n.PRESET_TITLE));
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.PRESET_SAVE_BUTTON), (dialog, which) -> {
                    String name = input.getText().toString().trim()
                            .replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
                    if (name.length() == 0) {
                        name = L10n.t(cfg.effectiveLang(), L10n.PRESET_TITLE)
                                + " " + (userPresets.size() + 1);
                    }
                    if (name.length() > 40) name = name.substring(0, 40);
                    load();
                    ArrayList<Presets.Preset> list = Presets.load(margyt());
                    Presets.Preset preset = Presets.snapshot(name, cfg);
                    Presets.put(list, preset);
                    Presets.persist(margyt(), list);
                    userPresets.clear();
                    userPresets.addAll(list);
                    registerPresetRow(name);
                    try {
                        plog(L10n.t(cfg.effectiveLang(), L10n.PRESET_SAVED_LOG) + " " + name);
                    } catch (Throwable ignored) {
                    }
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor, L10n.t(lang, L10n.PRESET_TITLE));
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView saveButton = findTextByContent(decor, L10n.t(lang, L10n.PRESET_SAVE_BUTTON));
                    if (saveButton != null) saveButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor, L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
                input.requestFocus();
            } catch (Throwable thrown) {
                elog("снег: не удалось открыть сохранение пресета: " + thrown);
            }
        });
    }

    private void load() {
        cfg.shape = clamp(margyt().getInt("shape", 1), 0, 12);
        int rawMode = margyt().getInt("fall", 0);
        cfg.weatherOn = margyt().getBoolean("weatheron", true);
        cfg.mode = clamp(rawMode, 0, 10);
        cfg.alpha = clamp(margyt().getInt("alpha", 50), 10, 100);
        cfg.density = clamp(margyt().getInt("count", 85), 20, 150);
        cfg.mainSize = clamp(margyt().getInt("mainsize", 100), 40, 400);
        cfg.wind = clamp(margyt().getInt("wind", 100), 0, 200);
        cfg.weatherSpeed = clamp(margyt().getInt("weatherspeed", 100), 30, 250);
        cfg.lookInterval = clamp(margyt().getInt("lookinterval", 700), 100, 2000);
        cfg.hideCreate = margyt().getBoolean("hidecreate", false);
        cfg.searchPlus = margyt().getBoolean("searchplus", false);
        cfg.snowOn = margyt().getBoolean("snowbtn", false);
        int storedSnowAction = margyt().getInt("snowaction", 1);
        // Stored 4 was the removed Restart option (0.7.51): land on
        // All particles, the option right before it.
        cfg.snowAction = clamp(storedSnowAction == 4 ? 2 : storedSnowAction, 0, 3);
        cfg.snowHoldRestart = margyt().getBoolean("snowholdrestart", false);
        cfg.hideShop = margyt().getBoolean("hideshop", false);
        cfg.hideTako = margyt().getBoolean("hidetako", false);
        cfg.tapSound = margyt().getBoolean("tapclick", false);
        cfg.likeSound = margyt().getBoolean("likesound", false);
        cfg.swipeSound = margyt().getBoolean("swipesound", false);
        cfg.soundVolume = clamp(margyt().getInt("soundvolume", 70), 10, 100);
        int maxSoundChoice = 2 + SoundBank.NAMES.length + Sounds.runtimeCount();
        cfg.tapSoundChoice = clamp(margyt().getInt("tapsoundchoice", 0), 0, maxSoundChoice);
        cfg.likeSoundChoice = clamp(margyt().getInt("likesoundchoice", 1), 0, maxSoundChoice);
        cfg.swipeSoundChoice = clamp(margyt().getInt("swipesoundchoice", 2), 0, maxSoundChoice);
        cfg.renameTabs = margyt().getBoolean("renametabs", false);
        cfg.hidePanelLabels = margyt().getBoolean("hidepanellabels", false);
        cfg.myAvatarTab = margyt().getBoolean("myavatartab", false);
        cfg.hideInboxBadge = margyt().getBoolean("hideinboxbadge", false);
        cfg.hideTopTabs = margyt().getBoolean("hidetoptabs", false);
        cfg.hideFriends = margyt().getBoolean("hidefriendstab", false);
        cfg.shakeShatter = margyt().getBoolean("shakeshatter", false);
        cfg.shakeForce = clamp(margyt().getInt("shakeforce", 265), 150, 400);
        cfg.transparentComments = margyt().getBoolean("transparentcomments", false);
        cfg.keepVideoFull = margyt().getBoolean("keepvideofull", false);
        cfg.commentsAlpha = clamp(margyt().getInt("commentsalpha", 60), 0, 100);
        cfg.quickButton = clamp(margyt().getInt("quickbutton", 0), 0, 3);
        cfg.colour = clamp(margyt().getInt("colour", 0), 0, 8);
        cfg.burst = margyt().getBoolean("burst", true);
        cfg.burstTap = margyt().getBoolean("bursttap", true);
        cfg.burstTrail = margyt().getBoolean("bursttrail", true);
        cfg.burstAnywhere = margyt().getBoolean("burstanywhere", false);
        cfg.burstShape = clamp(margyt().getInt("burstshape", 1), 0, 12);
        cfg.burstColour = clamp(margyt().getInt("burstcolour", 0), 0, 8);
        cfg.burstCount = clamp(margyt().getInt("burstcount", 26), 5, 80);
        cfg.burstSize = clamp(margyt().getInt("burstsize", 100), 40, 400);
        cfg.burstSpeed = clamp(margyt().getInt("burstspeed", 100), 30, 250);
        cfg.burstAlpha = clamp(margyt().getInt("burstalpha", 100), 10, 100);
        cfg.burstBehaviour = clamp(margyt().getInt("burstbehaviour", 0), 0, 2);
        cfg.burstForce = clamp(margyt().getInt("burstforce", 100), 20, 300);
        cfg.burstEffect = clamp(margyt().getInt("bursteffect", 0), 0, 8);
        cfg.pinDraw = margyt().getBoolean("pindraw", false);
        cfg.burstGravity = clamp(margyt().getInt("burstgravity", 100), 10, 300);
        cfg.twinkle = margyt().getBoolean("twinkle", false);
        cfg.twinkleColour = clamp(margyt().getInt("twinklecolour", 5), 0, 8);
        cfg.rainShape = clamp(margyt().getInt("rainshape", 0), 0, 5);
        cfg.emoji = sanitizeEmoji(margyt().getString("emojisnow", "❄"));
        cfg.droneShape = clamp(margyt().getInt("droneshape", 0), 0, 3);
        cfg.droneShootdown = margyt().getBoolean("droneshootdown", false);
        cfg.droneCount = clamp(margyt().getInt("dronecount", 7), 1, 7);
        cfg.lightningColour = clamp(margyt().getInt("lightningcolour", 1), 0, 8);
        cfg.boltFreq = clamp(margyt().getInt("boltfreq", 100), 25, 400);
        cfg.fpsChoice = clamp(margyt().getInt("fpsrate", 0), 0, 2);
        cfg.burstFpsChoice = clamp(margyt().getInt("burstfps", 0), 0, 2);
        cfg.typingFpsChoice = clamp(margyt().getInt("typingfps", 0), 0, 2);
        cfg.saverFreeze = margyt().getBoolean("saverfreeze", true);
        cfg.tiltWind = margyt().getBoolean("tiltwind", false);
        cfg.touchPush = margyt().getBoolean("touchpush", false);
        cfg.haptics = margyt().getBoolean("haptics", false);
        cfg.overVideo = margyt().getBoolean("overvideo", false);
        cfg.unfollowBtn = margyt().getBoolean("unfollowbutton", false);
        cfg.unfollowInterval = clamp(margyt().getInt("unfollowinterval", 700), 100, 2000);
        cfg.videoFilter = clamp(margyt().getInt("videofilter", 0), 0, 3);
        cfg.videoFilterStrength = clamp(margyt().getInt("videofilterstrength", 100), 20, 200);
        cfg.petOn = margyt().getBoolean("peton", false);
        cfg.petSteal = margyt().getBoolean("petsteal", false);
        cfg.petSound = margyt().getBoolean("petsound", false);
        cfg.petSpeed = clamp(margyt().getInt("petspeed", 100), 40, 250);
        cfg.petSize = clamp(margyt().getInt("petsize", 100), 40, 200);
        cfg.petSkin = clamp(margyt().getInt("petskin", 0), 0,
                Math.max(0, PetBank.NAMES.length - 1));
        cfg.petPhrases = margyt().getBoolean("petphrases", false);
        cfg.petNoVideo = margyt().getBoolean("petnovideo", false);
        cfg.petFlip = margyt().getBoolean("petflip", false);
        cfg.petLike = margyt().getBoolean("petlike", false);
        cfg.petChaseFinger = margyt().getBoolean("petchasefinger", false);
        cfg.petTapHearts = margyt().getBoolean("pettaphearts", false);
        cfg.petCount = clamp(margyt().getInt("petcount", 1), 1, 5);
        cfg.petStealInterval = clamp(margyt().getInt("petstealinterval", 15), 5, 60);
        cfg.petSpawnChoice = Math.max(0, margyt().getInt("petsoundspawn",
                petSoundDefault("220019__chocktaw__fiji-meow-01.ogg",
                        petSoundDefault("meow.ogg", 4))));
        cfg.petStealChoice = Math.max(0, margyt().getInt("petsoundsteal",
                petSoundDefault("meow.ogg", 4)));
        cfg.petTapChoice = Math.max(0, margyt().getInt("petsoundtap",
                petSoundDefault("meow.ogg", 1)));
        cfg.matrixColour = clamp(margyt().getInt("matrixcolour", 0), 0, 5);
        cfg.matrixSize = clamp(margyt().getInt("matrixsize", 100), 60, 200);
        cfg.matrixSpeed = clamp(margyt().getInt("matrixspeed", 100), 40, 250);
        cfg.matrixDensity = clamp(margyt().getInt("matrixdensity", 100), 20, 150);
        cfg.matrixFlicker = margyt().getBoolean("matrixflicker", false);
        cfg.rainDir = clamp(margyt().getInt("raindir", 0), 0, 5);
        cfg.showSounds = margyt().getBoolean("showsounds", false);
        cfg.showVideoFilters = margyt().getBoolean("showvideofilters", false);
        cfg.showTilkayo = margyt().getBoolean("showtilkayo", false);
        cfg.showQuickButton = margyt().getBoolean("showquickbutton", false);
        cfg.devMode = margyt().getBoolean("devmode", false);
        cfg.companionApi = margyt().getBoolean("companionapi", false);
        cfg.showDebugLogs = margyt().getBoolean("showdebuglogs", false);
        cfg.showAllSettings = margyt().getBoolean("showallsettings", false);
        cfg.screenLogOn = margyt().getBoolean("screenlogon", false);
        cfg.screenLogLevel = clamp(margyt().getInt("screenloglevel", 0), 0, 3);
        cfg.screenLogPos = clamp(margyt().getInt("screenlogpos", 0), 0, 1);
        cfg.screenLogLines = clamp(margyt().getInt("screenloglines", 8), 3, 20);
        cfg.typingBurst = margyt().getBoolean("typingburst", false);
        cfg.eraseBurst = margyt().getBoolean("eraseburst",
                margyt().getBoolean("commentburst", false)); // legacy key pre-0.8.8
        cfg.typingEffect = clamp(margyt().getInt("typingeffect", 0), 0, 8);
        cfg.typingSize = clamp(margyt().getInt("typingsize", 100), 40, 400);
        cfg.typingSpeed = clamp(margyt().getInt("typingspeed", 100), 30, 250);
        cfg.typingCount = clamp(margyt().getInt("typingcount", 6), 1, 20);
        cfg.typingColour = clamp(margyt().getInt("typingcolour", 0), 0, 8);
        cfg.gusts = margyt().getBoolean("gusts", false);
        cfg.stormFlash = margyt().getBoolean("stormflash", true);
        cfg.thunderSound = margyt().getBoolean("thundersound", false);
        cfg.thunderVolume = clamp(margyt().getInt("thundervolume", 70), 0, 100);
        cfg.trailCount = clamp(margyt().getInt("trailcount", 4), 1, 30);
        cfg.trailSpacing = clamp(margyt().getInt("trailspacing", 14), 4, 40);
        cfg.autoWeather = margyt().getBoolean("autoweather", false);
        cfg.nightWeather = clamp(margyt().getInt("nightweather", 4), 0, 10);
        cfg.fogDensity = clamp(margyt().getInt("fogdensity", 100), 10, 100);
        cfg.fogOpacity = clamp(margyt().getInt("fogopacity", 100), 10, 300);
        cfg.auroraSpeed = clamp(margyt().getInt("auroraspeed", 100), 10, 300);
        cfg.activeMode = cfg.mode;
        if (cfg.autoWeather && isNightHour()) {
            cfg.activeMode = cfg.nightWeather;
        }
        cfg.langPref = clamp(margyt().getInt("lang", 0), 0, 3);
        for (int t = 0; t < 6; t++) {
            String v = margyt().getString("tabname" + t,
                    L10n.TABNAMES[cfg.effectiveLang()][t]);
            cfg.tabNames[t] = v == null || v.length() == 0
                    ? L10n.TABNAMES[cfg.effectiveLang()][t] : v;
        }
        try {
            cfg.accent = margyt().accentColour();
        } catch (Throwable ignored) {
        }
        if (cfg.devMode) {
            pollDevCommands();
        }
        // Companion API (0.8.55): the loopback socket serves the
        // same execDevCommand protocol; the companion toggle
        // starts it without enabling the file-command channel.
        if (cfg.devMode || cfg.companionApi) {
            startDevServer();
        } else {
            stopDevServer();
        }
        applyPerModeSnapshots();
        // Snowflake action 3 mirrors the screen-logs toggle state.
        if (cfg.snowAction == 3) {
            if (cfg.showDebugLogs) {
                snowDisabled = !cfg.screenLogOn;
            } else {
                cfg.snowAction = 0;
            }
        }
        scheduleSheetVisibility();
    }

    // ---- Per-weather / per-effect setting snapshots (0.8.46) ----
    // Each weather mode (and each burst/typing effect) remembers
    // its own subset of settings in prefs keys wm{mode}_* /
    // wb{effect}_* / wt{effect}_*. The global pref keys always
    // mirror the ACTIVE mode/effect (sliders bind to them), so on
    // a switch we snapshot the outgoing mode's cfg values, then
    // load the incoming mode's snapshot (or factory defaults —
    // the Config.java initializers — if never configured) into
    // both the global prefs and cfg. Subsets are deliberately the
    // per-weather tweaks only; mode-specific settings (fog,
    // matrix, drones, shapes...) stay global as before.
    private void applyPerModeSnapshots() {
        try {
            android.content.SharedPreferences p = margyt().prefs();
            if (!perModeInit) {
                perModeInit = true;
                lastModeSaved = cfg.mode;
                lastBurstEffectSaved = cfg.burstEffect;
                lastTypingEffectSaved = cfg.typingEffect;
                if (presetJustApplied) {
                    // A preset landed before the very first load:
                    // adopt its values wholesale and clear the flag
                    // (arena review: dangling flag would swallow the
                    // next manual switch's snapshot load).
                    presetJustApplied = false;
                    saveWeatherSnapshot(cfg.mode);
                    saveBurstSnapshot(cfg.burstEffect);
                    saveTypingSnapshot(cfg.typingEffect);
                } else {
                    // Seed: keep the user's current setup as the
                    // current mode/effects' baselines. Init marker
                    // is the dedicated _init key (legacy sentinel
                    // keys from 0.8.46 also count as initialized).
                    if (!snapshotInitialized(p, "wm" + cfg.mode + "_", "alpha")) {
                        saveWeatherSnapshot(cfg.mode);
                    }
                    if (!snapshotInitialized(p, "wb" + cfg.burstEffect + "_", "burstcount")) {
                        saveBurstSnapshot(cfg.burstEffect);
                    }
                    if (!snapshotInitialized(p, "wt" + cfg.typingEffect + "_", "typingsize")) {
                        saveTypingSnapshot(cfg.typingEffect);
                    }
                }
                return;
            }
            if (presetJustApplied) {
                // A preset set every global at once: adopt its
                // values as the current mode/effects' snapshots
                // instead of loading stored ones over them.
                presetJustApplied = false;
                saveWeatherSnapshot(cfg.mode);
                saveBurstSnapshot(cfg.burstEffect);
                saveTypingSnapshot(cfg.typingEffect);
                lastModeSaved = cfg.mode;
                lastBurstEffectSaved = cfg.burstEffect;
                lastTypingEffectSaved = cfg.typingEffect;
                return;
            }
            if (cfg.mode != lastModeSaved) {
                saveWeatherSnapshot(lastModeSaved);
                loadWeatherSnapshot(cfg.mode);
                lastModeSaved = cfg.mode;
            }
            if (cfg.burstEffect != lastBurstEffectSaved) {
                saveBurstSnapshot(lastBurstEffectSaved);
                loadBurstSnapshot(cfg.burstEffect);
                lastBurstEffectSaved = cfg.burstEffect;
            }
            if (cfg.typingEffect != lastTypingEffectSaved) {
                saveTypingSnapshot(lastTypingEffectSaved);
                loadTypingSnapshot(cfg.typingEffect);
                lastTypingEffectSaved = cfg.typingEffect;
            }
            // Continuous change-only sync (0.8.53, arena review):
            // keep the ACTIVE mode/effects' snapshots converged
            // with cfg so slider tweaks are never lost when a
            // preset/dev switch happens before the next natural
            // mode switch would have saved them. Writes only on
            // an actual mismatch (no pref churn when idle).
            syncWeatherIfChanged(p, cfg.mode);
            syncBurstIfChanged(p, cfg.burstEffect);
            syncTypingIfChanged(p, cfg.typingEffect);
        } catch (Throwable t) {
            logSnapshotError(t);
        }
    }

    private static long lastSnapErrLogAt;

    private void logSnapshotError(Throwable t) {
        try {
            long now = SystemClock.uptimeMillis();
            if (now - lastSnapErrLogAt > 30000) {
                lastSnapErrLogAt = now;
                wlog("perModeSnapshots: " + t);
            }
        } catch (Throwable ignored) {
        }
    }

    // Dedicated init marker (0.8.53); the 0.8.46 sentinel keys
    // (_alpha/_burstcount/_typingsize) also count as initialized
    // for snapshots saved before this version.
    private boolean snapshotInitialized(android.content.SharedPreferences p,
                                        String pre, String legacyKey) {
        try {
            return p.contains(pre + "init") || p.contains(pre + legacyKey);
        } catch (Throwable ignored) {
            return false;
        }
    }

    // Change-only continuous sync (0.8.53): if the active mode's
    // snapshot prefs differ from cfg, rewrite the snapshot.
    // Reading prefs each poll is cheap; writes only on mismatch.
    private void syncWeatherIfChanged(android.content.SharedPreferences p, int mode) {
        String pre = "wm" + mode + "_";
        if (!snapshotInitialized(p, pre, "alpha")
                || p.getInt(pre + "alpha", cfg.alpha) != cfg.alpha
                || p.getInt(pre + "count", cfg.density) != cfg.density
                || p.getInt(pre + "mainsize", cfg.mainSize) != cfg.mainSize
                || p.getInt(pre + "wind", cfg.wind) != cfg.wind
                || p.getInt(pre + "weatherspeed", cfg.weatherSpeed) != cfg.weatherSpeed
                || p.getInt(pre + "colour", cfg.colour) != cfg.colour
                || p.getBoolean(pre + "twinkle", cfg.twinkle) != cfg.twinkle
                || p.getBoolean(pre + "gusts", cfg.gusts) != cfg.gusts
                || p.getBoolean(pre + "tiltwind", cfg.tiltWind) != cfg.tiltWind
                || p.getBoolean(pre + "touchpush", cfg.touchPush) != cfg.touchPush
                || p.getBoolean(pre + "overvideo", cfg.overVideo) != cfg.overVideo) {
            saveWeatherSnapshot(mode);
        }
    }

    private void syncBurstIfChanged(android.content.SharedPreferences p, int effect) {
        String pre = "wb" + effect + "_";
        if (!snapshotInitialized(p, pre, "burstcount")
                || p.getInt(pre + "burstcount", cfg.burstCount) != cfg.burstCount
                || p.getInt(pre + "burstsize", cfg.burstSize) != cfg.burstSize
                || p.getInt(pre + "burstspeed", cfg.burstSpeed) != cfg.burstSpeed
                || p.getInt(pre + "burstalpha", cfg.burstAlpha) != cfg.burstAlpha
                || p.getInt(pre + "burstforce", cfg.burstForce) != cfg.burstForce
                || p.getInt(pre + "burstgravity", cfg.burstGravity) != cfg.burstGravity
                || p.getInt(pre + "burstcolour", cfg.burstColour) != cfg.burstColour
                || p.getInt(pre + "burstshape", cfg.burstShape) != cfg.burstShape
                || p.getInt(pre + "burstbehaviour", cfg.burstBehaviour) != cfg.burstBehaviour) {
            saveBurstSnapshot(effect);
        }
    }

    private void syncTypingIfChanged(android.content.SharedPreferences p, int effect) {
        String pre = "wt" + effect + "_";
        if (!snapshotInitialized(p, pre, "typingsize")
                || p.getInt(pre + "typingsize", cfg.typingSize) != cfg.typingSize
                || p.getInt(pre + "typingspeed", cfg.typingSpeed) != cfg.typingSpeed
                || p.getInt(pre + "typingcount", cfg.typingCount) != cfg.typingCount
                || p.getInt(pre + "typingcolour", cfg.typingColour) != cfg.typingColour) {
            saveTypingSnapshot(effect);
        }
    }

    private void saveWeatherSnapshot(int mode) {
        try {
            margyt().prefs().edit()
                    .putInt("wm" + mode + "_alpha", cfg.alpha)
                    .putInt("wm" + mode + "_count", cfg.density)
                    .putInt("wm" + mode + "_mainsize", cfg.mainSize)
                    .putInt("wm" + mode + "_wind", cfg.wind)
                    .putInt("wm" + mode + "_weatherspeed", cfg.weatherSpeed)
                    .putInt("wm" + mode + "_colour", cfg.colour)
                    .putBoolean("wm" + mode + "_twinkle", cfg.twinkle)
                    .putBoolean("wm" + mode + "_gusts", cfg.gusts)
                    .putBoolean("wm" + mode + "_tiltwind", cfg.tiltWind)
                    .putBoolean("wm" + mode + "_touchpush", cfg.touchPush)
                    .putBoolean("wm" + mode + "_overvideo", cfg.overVideo)
                    .putBoolean("wm" + mode + "_init", true)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private void loadWeatherSnapshot(int mode) {
        // Defaults below mirror Config.java field initializers.
        int alpha = 50, count = 85, mainsize = 100, wind = 100;
        int speed = 100, colour = 0;
        boolean tw = false, gu = false, tilt = false;
        boolean touch = false, over = false;
        try {
            android.content.SharedPreferences p = margyt().prefs();
            String pre = "wm" + mode + "_";
            alpha = clamp(p.getInt(pre + "alpha", alpha), 10, 100);
            count = clamp(p.getInt(pre + "count", count), 20, 150);
            mainsize = clamp(p.getInt(pre + "mainsize", mainsize), 40, 400);
            wind = clamp(p.getInt(pre + "wind", wind), 0, 200);
            speed = clamp(p.getInt(pre + "weatherspeed", speed), 30, 250);
            colour = clamp(p.getInt(pre + "colour", colour), 0, 8);
            tw = p.getBoolean(pre + "twinkle", tw);
            gu = p.getBoolean(pre + "gusts", gu);
            tilt = p.getBoolean(pre + "tiltwind", tilt);
            touch = p.getBoolean(pre + "touchpush", touch);
            over = p.getBoolean(pre + "overvideo", over);
            // Mirror into the global keys so the sheet sliders
            // (bound to globals) show this mode's values.
            p.edit()
                    .putInt("alpha", alpha).putInt("count", count)
                    .putInt("mainsize", mainsize).putInt("wind", wind)
                    .putInt("weatherspeed", speed).putInt("colour", colour)
                    .putBoolean("twinkle", tw).putBoolean("gusts", gu)
                    .putBoolean("tiltwind", tilt).putBoolean("touchpush", touch)
                    .putBoolean("overvideo", over)
                    .apply();
        } catch (Throwable ignored) {
        }
        cfg.alpha = alpha;
        cfg.density = count;
        cfg.mainSize = mainsize;
        cfg.wind = wind;
        cfg.weatherSpeed = speed;
        cfg.colour = colour;
        cfg.twinkle = tw;
        cfg.gusts = gu;
        cfg.tiltWind = tilt;
        cfg.touchPush = touch;
        cfg.overVideo = over;
        saveWeatherSnapshot(mode);
    }

    private void saveBurstSnapshot(int effect) {
        try {
            margyt().prefs().edit()
                    .putInt("wb" + effect + "_burstcount", cfg.burstCount)
                    .putInt("wb" + effect + "_burstsize", cfg.burstSize)
                    .putInt("wb" + effect + "_burstspeed", cfg.burstSpeed)
                    .putInt("wb" + effect + "_burstalpha", cfg.burstAlpha)
                    .putInt("wb" + effect + "_burstforce", cfg.burstForce)
                    .putInt("wb" + effect + "_burstgravity", cfg.burstGravity)
                    .putInt("wb" + effect + "_burstcolour", cfg.burstColour)
                    .putInt("wb" + effect + "_burstshape", cfg.burstShape)
                    .putInt("wb" + effect + "_burstbehaviour", cfg.burstBehaviour)
                    .putBoolean("wb" + effect + "_init", true)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private void loadBurstSnapshot(int effect) {
        int count = 26, size = 100, speed = 100, alpha = 100;
        int force = 100, gravity = 100, colour = 0, shape = 1, behaviour = 0;
        try {
            android.content.SharedPreferences p = margyt().prefs();
            String pre = "wb" + effect + "_";
            count = clamp(p.getInt(pre + "burstcount", count), 5, 80);
            size = clamp(p.getInt(pre + "burstsize", size), 40, 400);
            speed = clamp(p.getInt(pre + "burstspeed", speed), 30, 250);
            alpha = clamp(p.getInt(pre + "burstalpha", alpha), 10, 100);
            force = clamp(p.getInt(pre + "burstforce", force), 20, 300);
            gravity = clamp(p.getInt(pre + "burstgravity", gravity), 10, 300);
            colour = clamp(p.getInt(pre + "burstcolour", colour), 0, 8);
            shape = clamp(p.getInt(pre + "burstshape", shape), 0, 12);
            behaviour = clamp(p.getInt(pre + "burstbehaviour", behaviour), 0, 2);
            p.edit()
                    .putInt("burstcount", count).putInt("burstsize", size)
                    .putInt("burstspeed", speed).putInt("burstalpha", alpha)
                    .putInt("burstforce", force).putInt("burstgravity", gravity)
                    .putInt("burstcolour", colour).putInt("burstshape", shape)
                    .putInt("burstbehaviour", behaviour)
                    .apply();
        } catch (Throwable ignored) {
        }
        cfg.burstCount = count;
        cfg.burstSize = size;
        cfg.burstSpeed = speed;
        cfg.burstAlpha = alpha;
        cfg.burstForce = force;
        cfg.burstGravity = gravity;
        cfg.burstColour = colour;
        cfg.burstShape = shape;
        cfg.burstBehaviour = behaviour;
        saveBurstSnapshot(effect);
    }

    private void saveTypingSnapshot(int effect) {
        try {
            margyt().prefs().edit()
                    .putInt("wt" + effect + "_typingsize", cfg.typingSize)
                    .putInt("wt" + effect + "_typingspeed", cfg.typingSpeed)
                    .putInt("wt" + effect + "_typingcount", cfg.typingCount)
                    .putInt("wt" + effect + "_typingcolour", cfg.typingColour)
                    .putBoolean("wt" + effect + "_init", true)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private void loadTypingSnapshot(int effect) {
        int size = 100, speed = 100, count = 6, colour = 0;
        try {
            android.content.SharedPreferences p = margyt().prefs();
            String pre = "wt" + effect + "_";
            size = clamp(p.getInt(pre + "typingsize", size), 40, 400);
            speed = clamp(p.getInt(pre + "typingspeed", speed), 30, 250);
            count = clamp(p.getInt(pre + "typingcount", count), 1, 20);
            colour = clamp(p.getInt(pre + "typingcolour", colour), 0, 8);
            p.edit()
                    .putInt("typingsize", size).putInt("typingspeed", speed)
                    .putInt("typingcount", count).putInt("typingcolour", colour)
                    .apply();
        } catch (Throwable ignored) {
        }
        cfg.typingSize = size;
        cfg.typingSpeed = speed;
        cfg.typingCount = count;
        cfg.typingColour = colour;
        saveTypingSnapshot(effect);
    }

    private static int clamp(int value, int least, int most) {
        return value < least ? least : value > most ? most : value;
    }

    private void broadcast() {
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            SnowView view = LIVE.get(i);
            if (view != null) view.refresh();
        }
    }

    // ---- conditional row visibility in the host settings sheet -------------
    // The host API has no per-row visibility, and its sheet is a Dialog in a
    // separate window, so we find it through WindowManagerGlobal.mViews and
    // hide rows that currently change nothing (their parent toggle is off or
    // a sibling choice makes them irrelevant). All rows stay registered;
    // failures here just leave the sheet fully visible.

    private void scheduleSheetVisibility() {
        long now = SystemClock.uptimeMillis();
        if (now - lastSheetVisibilityAt < 350) return;
        lastSheetVisibilityAt = now;
        try {
            margyt().onUiThread(() -> applySheetVisibility());
        } catch (Throwable ignored) {
        }
    }

    // "?" help marks: sections/rows listed here get a " ?" suffix on their
    // title in the sheet and open an info window when the title is tapped.
    // To add one: append the L10n title key + per-language texts (RU/EN/UK).
    private static final int[] HELP_SECTION_KEYS = {L10n.SEC_SOUNDS, L10n.SEC_VIDEOFX};
    private static final String[][] HELP_SECTION_TEXTS = {
            {"очень плохо не стоит включать", "very bad — don't turn it on", "дуже погано — не варто вмикати"},
            {"Хуйня", "bullshit", "Хуйня"},
    };
    private static final int[] HELP_ROW_KEYS = {L10n.KEEPFULL_TITLE};
    private static final String[][] HELP_ROW_TEXTS = {
            {"работает не очень и дёргается", "works poorly and jitters", "працює не дуже й смикається"},
    };
    // "!" marks: the category-gated sections (service-dialog switches).
    // Sounds/Video filters
    // additionally carry a "?" help badge — there the "!" goes LEFT of
    // the "?" as one combined compound icon (see bothBadgesIcon()).
    private static final int[] BANG_SECTION_KEYS = {L10n.SEC_SOUNDS, L10n.SEC_VIDEOFX,
            L10n.SEC_TILKAYO, L10n.SEC_QUICKBTN, L10n.SEC_SCREENLOG};
    private static final String[][] BANG_SECTION_TEXTS = {
            {"Звуки интерфейса: хлопок на тап, звонок на лайк и шум на свайп. Часть звуков синтезируется на месте, кастомные файлы лежат в кэше приложения. Громкость — общий слайдер ниже.",
                    "Interface sounds: a pop on tap, a chime on like and a whoosh on swipe. Some sounds are synthesized on the spot, custom files live in the app cache. Volume is the shared slider below.",
                    "Звуки інтерфейсу: плеск на тап, дзвінок на лайк і шум на свайп. Частина звуків синтезується на місці, кастомні файли лежать у кеші застосунку. Гучність — спільний слайдер нижче."},
            {"Фильтры поверх видео (помехи, CRT, VHS) перерисовываются каждый кадр — это самая тяжёлая для GPU часть плагина, на слабых устройствах возможны просадки FPS.",
                    "Filters over the video (noise, CRT, VHS) redraw every frame — this is the heaviest GPU part of the plugin and may cost FPS on weak devices.",
                    "Фільтри поверх відео (перешкоди, CRT, VHS) перемальовуються кожен кадр — це найважча для GPU частина плагіна, на слабких пристроях можливі просадки FPS."},
            {"Питомцы бегают по элементам интерфейса, перепрыгивают между кнопками, иногда утаскивают кнопку с собой и могут сами лайкнуть или пролистать видео. Передвижения строятся по дереву представлений.",
                    "Pets roam interface elements, hop between buttons, sometimes carry a button away and can like or flip videos on their own. Their movement is built on the view tree.",
                    "Песи бігають елементами інтерфейсу, перестрибують між кнопками, іноді тягнуть кнопку із собою і можуть самі вподобати чи перегорнути відео. Рухи будуються за деревом представлень."},
            {"Плавающая кнопка поверх экрана: действие выбирается строкой ниже (скопировать ссылку на видео, тряска интерфейса или тестовый взрыв).",
                    "A floating button over the screen: its action is chosen by the row below (copy the video link, shake the interface, or a test burst).",
                    "Плаваюча кнопка поверх екрана: дію обирає рядок нижче (скопіювати посилання на відео, струс інтерфейсу або тестовий вибух)."},
            {"Экранный журнал: последние строки дневника плагина рисуются поверх экрана (уровни и число строк — ниже). Буфер дневника пишется всегда, даже когда оверлей выключен.",
                    "Screen log: the latest plugin diary lines drawn over the screen (level and line count below). The diary buffer always records, even when this overlay is off.",
                    "Екранний журнал: останні рядки щоденника плагіна малюються поверх екрана (рівень і кількість рядків — нижче). Буфер щоденника пишеться завжди, навіть коли оверлей вимкнений."},
    };

    private String bangTextForSection(String section, int lang) {
        for (int i = 0; i < BANG_SECTION_KEYS.length; i++) {
            if (section.equals(L10n.t(lang, BANG_SECTION_KEYS[i]))) {
                return BANG_SECTION_TEXTS[i][lang];
            }
        }
        return null;
    }

    private static final Object HELP_TAG = new Object();
    private static final Object VERSION_TAG = new Object();
    private static final Object CREDIT_TAG = new Object();
    private static final java.util.Set<View> sheetHiddenRows =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<View, Boolean>());

    private boolean categoryShown(String section, int lang) {
        if (!cfg.showSounds && section.equals(L10n.t(lang, L10n.SEC_SOUNDS))) return false;
        if (!cfg.showVideoFilters && section.equals(L10n.t(lang, L10n.SEC_VIDEOFX))) {
            return false;
        }
        if (!cfg.showTilkayo && section.equals(L10n.t(lang, L10n.SEC_TILKAYO))) return false;
        if (!cfg.showQuickButton && section.equals(L10n.t(lang, L10n.SEC_QUICKBTN))) {
            return false;
        }
        if (!cfg.showDebugLogs && section.equals(L10n.t(lang, L10n.SEC_SCREENLOG))) {
            return false;
        }
        return true;
    }

    private static BitmapDrawable helpIconDrawable;
    private static BitmapDrawable bangIconDrawable;
    private static BitmapDrawable bothBadgesDrawable;

    private int helpIconAccent = Integer.MIN_VALUE;
    private int bangIconAccent = Integer.MIN_VALUE;
    private int bothBadgesAccent = Integer.MIN_VALUE;

    private void drawBadgeGlyph(Canvas canvas, float cx, String glyph,
                                Paint fill, Paint ring, Paint text) {
        canvas.drawCircle(cx, 48f, 44f, fill);
        canvas.drawCircle(cx, 48f, 40f, ring);
        canvas.drawText(glyph, cx, 68f, text);
    }

    private BitmapDrawable buildBadges(String glyph1, String glyph2) {
        int accent = cfg.accent;
        int w = glyph2 != null ? 208 : 96;
        Bitmap bitmap = Bitmap.createBitmap(w, 96, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(accent);
        int r = (accent >> 16) & 0xFF;
        int g = (accent >> 8) & 0xFF;
        int b = accent & 0xFF;
        int ringColour = 0xFF000000 | ((int) (r * 0.55f) << 16) | ((int) (g * 0.55f) << 8) | (int) (b * 0.55f);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(5f);
        ring.setColor(ringColour);
        double lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(lum > 0.6 ? 0xFF1A1A1A : 0xFFFFFFFF);
        text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        text.setTextSize(58f);
        text.setTextAlign(Paint.Align.CENTER);
        drawBadgeGlyph(canvas, 48f, glyph1, fill, ring, text);
        if (glyph2 != null) drawBadgeGlyph(canvas, 160f, glyph2, fill, ring, text);
        return new BitmapDrawable(getResourcesCompat(), bitmap);
    }

    private BitmapDrawable helpIcon() {
        int accent = cfg.accent;
        if (helpIconDrawable != null && helpIconAccent == accent) return helpIconDrawable;
        helpIconAccent = accent;
        helpIconDrawable = buildBadges("?", null);
        return helpIconDrawable;
    }

    private BitmapDrawable bangIcon() {
        int accent = cfg.accent;
        if (bangIconDrawable != null && bangIconAccent == accent) return bangIconDrawable;
        bangIconAccent = accent;
        bangIconDrawable = buildBadges("!", null);
        return bangIconDrawable;
    }

    // "!" left of "?" in ONE bitmap: a TextView has a single compound
    // drawable slot on the end side, and a second badge view in the host
    // row broke the switch before (0.6.26) — never add a real view.
    private BitmapDrawable bothBadgesIcon() {
        int accent = cfg.accent;
        if (bothBadgesDrawable != null && bothBadgesAccent == accent) return bothBadgesDrawable;
        bothBadgesAccent = accent;
        bothBadgesDrawable = buildBadges("!", "?");
        return bothBadgesDrawable;
    }

    private android.content.res.Resources getResourcesCompat() {
        try {
            return margyt().context().getResources();
        } catch (Throwable ignored) {
            return android.content.res.Resources.getSystem();
        }
    }

    /** Wrap a section header into a row with a round "?" badge on the right edge. */
    private void wrapHelpHeader(final TextView tv, final String baseTitle, final String info) {
        wrapBadgesHeader(tv, baseTitle, null, info);
    }

    /** Section header badges: "!" (hidden-by-default debug category) and/or
     *  "?" (help text), "!" always LEFT of "?". One compound drawable —
     *  see bothBadgesIcon(). Either text may be null; the tap shows
     *  bang text first, then help text, in one window. */
    private void wrapBadgesHeader(final TextView tv, final String baseTitle,
                                  final String bangInfo, final String helpInfo) {
        if (tv.getTag() == HELP_TAG) return;
        // Badge right after the inscription: compound drawable at the text end.
        try {
            android.graphics.drawable.Drawable icon;
            float d = tv.getResources().getDisplayMetrics().density;
            int size = (int) (20f * d + 0.5f);
            int iconW = size;
            if (bangInfo != null && helpInfo != null) {
                icon = bothBadgesIcon();
                iconW = (int) (20f * d * 208f / 96f + 0.5f);
            } else if (bangInfo != null) {
                icon = bangIcon();
            } else {
                icon = helpIcon();
            }
            icon.setBounds(0, 0, iconW, size);
            tv.setCompoundDrawablesRelative(null, null, icon, null);
            tv.setCompoundDrawablePadding((int) (6f * d));
            // Full-width header would pin the badge to the far edge; wrap width
            // puts it right after the inscription.
            ViewGroup.LayoutParams lp = tv.getLayoutParams();
            if (lp != null && lp.width == ViewGroup.LayoutParams.MATCH_PARENT) {
                lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                tv.setLayoutParams(lp);
            }
            final String info = bangInfo == null ? helpInfo
                    : helpInfo == null ? bangInfo : bangInfo + "\n\n" + helpInfo;
            tv.setClickable(true);
            tv.setOnClickListener(v -> {
                try {
                    margyt().showWindow(baseTitle, info);
                } catch (Throwable ignored) {
                }
            });
            tv.setTag(HELP_TAG);
        } catch (Throwable ignored) {
        }
    }

    private void attachHelp(final TextView tv, final String baseTitle, final String info) {
        if (tv.getTag() == HELP_TAG) return;
        // Same generated round "?" badge as the section headers, as a compound
        // drawable at the title end, vertically centred with the switch.
        try {
            android.graphics.drawable.Drawable icon = helpIcon();
            float d = tv.getResources().getDisplayMetrics().density;
            int size = (int) (20f * d + 0.5f);
            icon.setBounds(0, 0, size, size);
            tv.setCompoundDrawablesRelative(null, null, icon, null);
            tv.setCompoundDrawablePadding((int) (6f * d));
            tv.setGravity(android.view.Gravity.CENTER_VERTICAL);
        } catch (Throwable ignored) {
        }
        tv.setClickable(true);
        tv.setOnClickListener(v -> {
            try {
                margyt().showWindow(baseTitle, info);
            } catch (Throwable ignored) {
            }
        });
        tv.setTag(HELP_TAG);
    }

    /** Make the @openjdk17 handle in the credit line open
     *  https://t.me/WhimsyMTP in the browser/Telegram. */
    private void makeCreditLink(TextView tv) {
        try {
            String text = tv.getText() == null ? "" : tv.getText().toString();
            int at = text.indexOf("@openjdk17");
            if (at < 0) return;
            android.text.SpannableString span =
                    new android.text.SpannableString(text);
            // Manual hit-test on touch-up: ClickableSpan clicks do not
            // reliably fire inside the host bottom sheet.
            // ClickableSpan/touch-up callbacks do not reliably fire
            // inside the host bottom sheet (parent intercepts the up);
            // OnClickListener does (same path as the version counter).
            // Record the down coords, hit-test in the click handler.
            final float[] downXY = new float[2];
            tv.setOnTouchListener((widget, event) -> {
                try {
                    if (event.getActionMasked()
                            == android.view.MotionEvent.ACTION_DOWN) {
                        downXY[0] = event.getX();
                        downXY[1] = event.getY();
                    }
                } catch (Throwable ignored) {
                }
                return false;
            });
            tv.setClickable(true);
            tv.setOnClickListener(widget -> {
                try {
                    android.text.Layout layout = ((TextView) widget).getLayout();
                    if (layout == null) return;
                    int line = layout.getLineForVertical((int) downXY[1]);
                    int off = layout.getOffsetForHorizontal(line, downXY[0]);
                    String currentText = ((TextView) widget).getText().toString();
                    int at2 = currentText.indexOf("@openjdk17");
                    if (at2 >= 0 && off >= at2
                            && off <= at2 + "@openjdk17".length()) {
                        try {
                            android.content.Intent intent =
                                    new android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(
                                                    "https://t.me/WhimsyMTP"));
                            intent.addFlags(
                                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                            widget.getContext().startActivity(intent);
                        } catch (Throwable thrown) {
                            diagLog(SCREENLOG_ERROR,
                                    "снег: ссылка не открылась: " + thrown);
                        }
                    }
                } catch (Throwable ignored) {
                }
            });
            span.setSpan(new android.text.style.ForegroundColorSpan(cfg.accent),
                    at, at + "@openjdk17".length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new android.text.style.UnderlineSpan(),
                    at, at + "@openjdk17".length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setText(span);
        } catch (Throwable ignored) {
        }
    }

    private void applySheetVisibility() {
        try {
            Activity a = margyt().screen();
            if (a == null) return;
            if (!a.getClass().getName().endsWith("SettingsActivity")) return;
            List<?> windows = allWindowViews();
            if (windows == null) return;
            // The sheet keeps the language it was registered in, but the
            // effective language can change under it (Language choice, or
            // Reset settings clearing langPref back to auto): then the
            // marker in cfg's language misses, the pass exits and every
            // conditional row stays visible. Detect the sheet's own
            // language from the marker (cfg language first, then the rest).
            int lang = cfg.effectiveLang();
            View column = null;
            for (int attempt = 0; attempt < 3 && column == null; attempt++) {
                int tryLang = attempt == 0 ? lang
                        : (attempt == 1 ? (lang + 1) % 3 : (lang + 2) % 3);
                String marker = L10n.t(tryLang, L10n.BURST_TOGGLE_TITLE);
                for (int i = 0; i < windows.size() && column == null; i++) {
                    Object w = windows.get(i);
                    if (!(w instanceof View)) continue;
                    TextView title = findTextByContent((View) w, marker);
                    if (title != null) {
                        column = columnOf(title);
                        if (column instanceof ViewGroup) lang = tryLang;
                    }
                }
            }
            if (!(column instanceof ViewGroup)) return;
            ViewGroup col = (ViewGroup) column;
            String section = "";
            String secSnow = L10n.t(lang, L10n.SEC_SNOW);
            String secBurst = L10n.t(lang, L10n.SEC_BURST);
            String secTweaks = L10n.t(lang, L10n.SEC_TWEAKS);
            String secPanel = L10n.t(lang, L10n.SEC_PANEL);
            String secSounds = L10n.t(lang, L10n.SEC_SOUNDS);
            String secTyping = L10n.t(lang, L10n.SEC_TYPING);
            for (int i = 0; i < col.getChildCount(); i++) {
                View child = col.getChildAt(i);
                if (child.getTag() == HELP_TAG) {
                    TextView header = firstText(child);
                    if (header != null) {
                        String raw = viewText(header);
                        section = raw.endsWith(" ?") ? raw.substring(0, raw.length() - 2) : raw;
                    }
                    child.setVisibility(categoryShown(section, lang)
                            ? View.VISIBLE : View.GONE);
                    continue;
                }
                if (child instanceof TextView) {
                    String raw = viewText((TextView) child);
                    section = raw.endsWith(" ?") ? raw.substring(0, raw.length() - 2) : raw;
                    for (int hIdx = 0; hIdx < HELP_SECTION_KEYS.length; hIdx++) {
                        String st = L10n.t(lang, HELP_SECTION_KEYS[hIdx]);
                        if (st.equals(section)) {
                            wrapBadgesHeader((TextView) child, st,
                                    bangTextForSection(section, lang),
                                    HELP_SECTION_TEXTS[hIdx][lang]);
                        }
                    }
                    if (child.getTag() != HELP_TAG) {
                        String bang = bangTextForSection(section, lang);
                        if (bang != null) {
                            wrapBadgesHeader((TextView) child, section, bang, null);
                        }
                    }
                    if (raw.equals("Whimsy " + VERSION) && child.getTag() != VERSION_TAG) {
                        child.setClickable(true);
                        child.setOnClickListener(v -> onVersionTapped());
                        child.setTag(VERSION_TAG);
                    }
                    if ("by DeepSeek & @openjdk17".equals(raw)
                            && child.getTag() != CREDIT_TAG) {
                        makeCreditLink((TextView) child);
                        child.setTag(CREDIT_TAG);
                    }
                    child.setVisibility(categoryShown(section, lang)
                            ? View.VISIBLE : View.GONE);
                    continue;
                }
                TextView first = firstText(child);
                if (first == null) continue;
                String rawTitle = viewText(first);
                String rowTitle = rawTitle.endsWith(" ?")
                        ? rawTitle.substring(0, rawTitle.length() - 2) : rawTitle;
                for (int hIdx = 0; hIdx < HELP_ROW_KEYS.length; hIdx++) {
                    String rt = L10n.t(lang, HELP_ROW_KEYS[hIdx]);
                    if (rt.equals(rowTitle)) {
                        attachHelp(first, rt, HELP_ROW_TEXTS[hIdx][lang]);
                    }
                }
                Boolean visible = rowVisible(lang, section, rowTitle, secSnow, secBurst, secTweaks, secSounds, secTyping, secPanel);
                if (visible != null) {
                    child.setVisibility(visible.booleanValue() ? View.VISIBLE : View.GONE);
                    if (visible.booleanValue()) {
                        sheetHiddenRows.remove(child);
                    } else {
                        sheetHiddenRows.add(child);
                    }
                } else if (sheetHiddenRows.contains(child)) {
                    // Rule says "leave alone", but we hid this row earlier in
                    // this sheet session (e.g. its category was hidden and
                    // has since been re-shown): put it back.
                    child.setVisibility(View.VISIBLE);
                    sheetHiddenRows.remove(child);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private Boolean rowVisible(int lang, String section, String title,
                               String secSnow, String secBurst, String secTweaks, String secSounds,
                               String secTyping, String secPanel) {
        if (!cfg.showSounds && section.equals(L10n.t(lang, L10n.SEC_SOUNDS))) {
            return Boolean.FALSE;
        }
        if (!cfg.showVideoFilters && section.equals(L10n.t(lang, L10n.SEC_VIDEOFX))) {
            return Boolean.FALSE;
        }
        if (!cfg.showTilkayo && section.equals(L10n.t(lang, L10n.SEC_TILKAYO))) {
            return Boolean.FALSE;
        }
        if (!cfg.showQuickButton && section.equals(L10n.t(lang, L10n.SEC_QUICKBTN))) {
            return Boolean.FALSE;
        }
        if (!cfg.showDebugLogs && section.equals(L10n.t(lang, L10n.SEC_SCREENLOG))) {
            return Boolean.FALSE;
        }
        // Show-all toggle (0.8.42, service dialog): every row below the
        // secret-category gates above becomes visible. Categories
        // gated by their own toggles (sounds/videoFX/tilkayo/
        // quick button/debug logs) stay gated as before; when such
        // a category IS enabled, its inner hidden rows show too.
        if (cfg.showAllSettings) {
            return Boolean.TRUE;
        }
        if (title.equals(L10n.t(lang, L10n.QUICKBTN_TITLE))) {
            return Boolean.valueOf(cfg.showQuickButton);
        }
        if (title.equals(L10n.t(lang, L10n.SEARCHPLUS_TITLE))) {
            return Boolean.valueOf(cfg.hideCreate);
        }
        if (title.equals(L10n.t(lang, L10n.SNOWACTION_TITLE))) {
            return Boolean.valueOf(cfg.snowOn);
        }
        if (title.equals(L10n.t(lang, L10n.SNOWHOLDRESTART_TITLE))) {
            return Boolean.valueOf(cfg.snowOn);
        }
        if (section.equals(L10n.t(lang, L10n.SEC_SCREENLOG))
                && !cfg.screenLogOn
                && (title.equals(L10n.t(lang, L10n.SCREENLOGLEVEL_TITLE))
                || title.equals(L10n.t(lang, L10n.SCREENLOGPOS_TITLE))
                || title.equals(L10n.t(lang, L10n.SCREENLOGLINES_TITLE)))) {
            return Boolean.FALSE;
        }
        if (section.equals(L10n.t(lang, L10n.SEC_TILKAYO))
                && (title.equals(L10n.t(lang, L10n.PETSTEAL_TITLE))
                || title.equals(L10n.t(lang, L10n.PETSOUND_TITLE))
                || title.equals(L10n.t(lang, L10n.PETPHRASES_TITLE))
                || title.equals(L10n.t(lang, L10n.PETNOVIDEO_TITLE))
                || title.equals(L10n.t(lang, L10n.PETFLIP_TITLE))
                || title.equals(L10n.t(lang, L10n.PETLIKE_TITLE))
                || title.equals(L10n.t(lang, L10n.PETCHASE_TITLE))
                || title.equals(L10n.t(lang, L10n.PETTAPHEARTS_TITLE))
                || title.equals(L10n.t(lang, L10n.PETSPEED_TITLE))
                || title.equals(L10n.t(lang, L10n.PETSIZE_TITLE))
                || title.equals(L10n.t(lang, L10n.PETCOUNT_TITLE))
                || title.equals(L10n.t(lang, L10n.PETSKIN_TITLE))
                || title.equals(L10n.t(lang, L10n.PETSPAWN_TITLE))
                || title.equals(L10n.t(lang, L10n.PETSTEALSND_TITLE))
                || title.equals(L10n.t(lang, L10n.PETTAP_TITLE)))) {
            return Boolean.valueOf(cfg.petOn);
        }
        if (section.equals(L10n.t(lang, L10n.SEC_TILKAYO))
                && title.equals(L10n.t(lang, L10n.PETSTEALINT_TITLE))) {
            return Boolean.valueOf(cfg.petOn && cfg.petSteal);
        }
        if (title.equals(L10n.t(lang, L10n.UNFOLLOW_INTERVAL_TITLE))) {
            return Boolean.valueOf(cfg.unfollowBtn);
        }
        if (title.equals(L10n.t(lang, L10n.VIDEOFX_STRENGTH_TITLE))) {
            return Boolean.valueOf(cfg.videoFilter != 0);
        }
        if (secTyping.equals(section)) {
            if (title.equals(L10n.t(lang, L10n.TYPINGBURST_TITLE))
                    || title.equals(L10n.t(lang, L10n.ERASEBURST_TITLE))) return null;
            return Boolean.valueOf(cfg.typingBurst);
        }
        if (secSounds.equals(section)) {
            if (title.equals(L10n.t(lang, L10n.SOUNDVOL_TITLE))) {
                return Boolean.valueOf(cfg.tapSound || cfg.likeSound || cfg.swipeSound);
            }
            if (title.equals(L10n.t(lang, L10n.TAPCHOICE_TITLE))) {
                return Boolean.valueOf(cfg.tapSound);
            }
            if (title.equals(L10n.t(lang, L10n.LIKECHOICE_TITLE))) {
                return Boolean.valueOf(cfg.likeSound);
            }
            if (title.equals(L10n.t(lang, L10n.SWIPECHOICE_TITLE))) {
                return Boolean.valueOf(cfg.swipeSound);
            }
            return null;
        }
        if (secTweaks.equals(section)) {
            if (title.equals(L10n.t(lang, L10n.SHAKEFORCE_TITLE))) {
                return Boolean.valueOf(cfg.shakeShatter);
            }
            if (title.equals(L10n.t(lang, L10n.COMMENTSALPHA_TITLE))) {
                return Boolean.valueOf(cfg.transparentComments);
            }
            return null;
        }
        if (secPanel.equals(section)) {
            for (int t = 0; t < 6; t++) {
                if (title.equals(L10n.TABNAMES[lang][t])) {
                    // Hidden tabs make their rename rows useless too;
                    // hidden panel labels hide every rename row.
                    boolean hiddenTab = (cfg.hidePanelLabels && t < 4)
                            || (t >= 4 && cfg.hideTopTabs) || (t == 1 && cfg.hideFriends);
                    return Boolean.valueOf(cfg.renameTabs && !hiddenTab);
                }
            }
            return null;
        }
        if (secSnow.equals(section)) {
            if (title.equals(L10n.t(lang, L10n.WEATHERON_TITLE))) return null;
            if (!cfg.weatherOn) {
                // Weather FPS row hides with the weather too (0.8.52)
                return Boolean.FALSE;
            }
            if (title.equals(L10n.t(lang, L10n.TWINKLE_TITLE))) {
                // twinkle only blends main particles (snow/rain/storm/leaves/fireflies); fog/aurora/drones skip them
                return Boolean.valueOf(cfg.mode < 3 || cfg.mode == 7 || cfg.mode == 8);
            }
            if (title.equals(L10n.t(lang, L10n.TWINKLE_COLOUR_TITLE))) {
                return Boolean.valueOf(cfg.twinkle
                        && (cfg.mode < 3 || cfg.mode == 7 || cfg.mode == 8));
            }
            if (title.equals(L10n.t(lang, L10n.SHAPE_TITLE))) {
                return Boolean.valueOf(cfg.mode == 0);
            }
            if (title.equals(L10n.t(lang, L10n.EMOJI_TITLE))) {
                return Boolean.valueOf((cfg.shape == 12 && cfg.mode == 0)
                        || (cfg.rainShape == 5 && (cfg.mode == 1 || cfg.mode == 2)));
            }
            if (title.equals(L10n.t(lang, L10n.RAINSHAPE_TITLE))) {
                return Boolean.valueOf(cfg.mode == 1 || cfg.mode == 2);
            }
            if (title.equals(L10n.t(lang, L10n.RAIN_DIR_TITLE))) {
                // Rain/storm only since 0.8.42: snow always falls
                // straight down (the direction setting made it fly
                // up/sideways). Leaves drift randomly, stars down.
                return Boolean.valueOf((cfg.mode == 1 || cfg.mode == 2)
                        && !cfg.tiltWind);
            }
            if (title.equals(L10n.t(lang, L10n.WIND_TITLE))) {
                // Stars fall purely vertically (no sway, no wind, no
                // touch-push since 0.8.25), so wind cannot affect them.
                return Boolean.valueOf(cfg.mode != 9 && cfg.mode != 10);
            }
            if (title.equals(L10n.t(lang, L10n.MAINSIZE_TITLE))
                    || title.equals(L10n.t(lang, L10n.GUSTS_TITLE))
                    || title.equals(L10n.t(lang, L10n.TILTWIND_TITLE))) {
                // Star modes: Particle size locked (240 in Star
                // rain, 100 in Rainbow stars since 0.8.44), so its
                // row is hidden; Wind gusts and Wind from phone
                // tilt are hidden too — stars fall purely
                // vertically and neither setting changes anything
                // there (the tilt gyro is not even enabled for
                // modes 9/10). Density is adjustable again since
                // 0.8.44 (was locked at 150/hidden in 0.8.31-0.8.43).
                return Boolean.valueOf(cfg.mode != 9 && cfg.mode != 10);
            }
            if (title.equals(L10n.t(lang, L10n.DRONESHAPE_TITLE))) {
                return Boolean.valueOf(cfg.mode == 5);
            }
            if (title.equals(L10n.t(lang, L10n.MATCOLOUR_TITLE))
                    || title.equals(L10n.t(lang, L10n.MATSIZE_TITLE))
                    || title.equals(L10n.t(lang, L10n.MATSPEED_TITLE))
                    || title.equals(L10n.t(lang, L10n.MATDENSITY_TITLE))
                    || title.equals(L10n.t(lang, L10n.MATFLICKER_TITLE))) {
                return Boolean.valueOf(cfg.mode == 6);
            }
            if (title.equals(L10n.t(lang, L10n.DRONESHOOT_TITLE))) {
                // shoot-down only exists for Explosion taps on Shahed/Bomb drones
                return Boolean.valueOf(cfg.mode == 5 && cfg.burstEffect == 4
                        && (cfg.droneShape == 1 || cfg.droneShape == 2));
            }
            if (title.equals(L10n.t(lang, L10n.COLOUR_TITLE))) {
                // aurora/drones/stars draw their own colours; main colour changes nothing there
                return Boolean.valueOf(cfg.mode != 4 && cfg.mode != 5
                        && cfg.mode != 6 && cfg.mode != 9 && cfg.mode != 10);
            }
            if (title.equals(L10n.t(lang, L10n.LIGHTNINGCOLOUR_TITLE))
                    || title.equals(L10n.t(lang, L10n.STORMFLASH_TITLE))
                    || title.equals(L10n.t(lang, L10n.THUNDER_TITLE))) {
                return Boolean.valueOf(cfg.mode == 2);
            }
            if (title.equals(L10n.t(lang, L10n.NIGHTWEATHER_TITLE))) {
                return Boolean.valueOf(cfg.autoWeather);
            }
            if (title.equals(L10n.t(lang, L10n.WEATHERSPEED_TITLE))) {
                return Boolean.valueOf(cfg.mode == 0 || cfg.mode == 1 || cfg.mode == 2
                        || cfg.mode == 7 || cfg.mode == 8 || cfg.mode == 9 || cfg.mode == 10);
            }
            if (title.equals(L10n.t(lang, L10n.BOLTFREQ_TITLE))
                    || title.equals(L10n.t(lang, L10n.THUNDERVOLUME_TITLE))) {
                return Boolean.valueOf(cfg.mode == 2);
            }
            if (title.equals(L10n.t(lang, L10n.FOGDENSITY_TITLE))
                    || title.equals(L10n.t(lang, L10n.FOGOPACITY_TITLE))) {
                return Boolean.valueOf(cfg.mode == 3);
            }
            if (title.equals(L10n.t(lang, L10n.AURORASPEED_TITLE))) {
                return Boolean.valueOf(cfg.mode == 4);
            }
            if (title.equals(L10n.t(lang, L10n.DRONECOUNT_TITLE))) {
                return Boolean.valueOf(cfg.mode == 5);
            }
            return null;
        }
        if (secBurst.equals(section)) {
            boolean master = cfg.burst;
            boolean tapOn = cfg.burstTap;
            boolean active = master && (tapOn || cfg.burstTrail);
            int effect = cfg.burstEffect;
            if (title.equals(L10n.t(lang, L10n.BURST_TAP_TITLE))
                    || title.equals(L10n.t(lang, L10n.BURST_TRAIL_TITLE))) {
                return Boolean.valueOf(master);
            }
            if (title.equals(L10n.t(lang, L10n.BURST_ANYWHERE_TITLE))) {
                return Boolean.valueOf(master && tapOn);
            }
            if (title.equals(L10n.t(lang, L10n.BURST_COUNT_TITLE))) {
                return Boolean.valueOf(active && effect != 3);
            }
            if (title.equals(L10n.t(lang, L10n.TRAILCOUNT_TITLE))) {
                return Boolean.valueOf(master && cfg.burstTrail && effect != 3);
            }
            if (title.equals(L10n.t(lang, L10n.BURST_ALPHA_TITLE))
                    || title.equals(L10n.t(lang, L10n.BURST_COLOUR_TITLE))
                    || title.equals(L10n.t(lang, L10n.BURSTFPS_TITLE))
                    || title.equals(L10n.t(lang, L10n.BURSTEFFECT_TITLE))) {
                return Boolean.valueOf(active);
            }
            if (title.equals(L10n.t(lang, L10n.BURST_SIZE_TITLE))) {
                return Boolean.valueOf(active && effect != 1);
            }
            if (title.equals(L10n.t(lang, L10n.BURST_SPEED_TITLE))) {
                return Boolean.valueOf(active && (effect == 0 || effect == 4
                        || effect == 7 || effect == 8));
            }
            if (title.equals(L10n.t(lang, L10n.BURST_SHAPE_TITLE))) {
                return Boolean.valueOf(active && effect == 0);
            }
            if (title.equals(L10n.t(lang, L10n.BURST_BEHAVIOUR_TITLE))) {
                // confetti/bubbles run their own physics, behaviour does not apply
                return Boolean.valueOf(active && effect == 0);
            }
            if (title.equals(L10n.t(lang, L10n.BURSTFORCE_TITLE))) {
                return Boolean.valueOf(active && effect != 2
                        && (effect == 1 || effect == 3 || effect == 4 || tapOn));
            }
            if (title.equals(L10n.t(lang, L10n.PINDRAW_TITLE))) {
                return Boolean.valueOf(active && effect == 5);
            }
            if (title.equals(L10n.t(lang, L10n.TRAILSPACING_TITLE))) {
                return Boolean.valueOf(master && cfg.burstTrail);
            }
            if (title.equals(L10n.t(lang, L10n.BURSTGRAVITY_TITLE))) {
                return Boolean.valueOf(active && (effect == 0 || effect == 4 || effect == 6));
            }
            return null;
        }
        return null;
    }

    /** Public API 29+ window list (own process); reflection so older APIs just fall back. */
    private static List<?> windowInspectorViews() {
        try {
            Class<?> k = Class.forName("android.view.inspector.WindowInspector");
            Object views = k.getMethod("getGlobalWindowViews").invoke(null);
            return views instanceof List ? (List<?>) views : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private List<?> allWindowViews() {
        List<?> inspectorViews = windowInspectorViews();
        if (inspectorViews != null && !inspectorViews.isEmpty()) return inspectorViews;
        try {
            Class<?> wmg = Class.forName("android.view.WindowManagerGlobal");
            Method getInstance = wmg.getDeclaredMethod("getInstance");
            getInstance.setAccessible(true);
            Object global = getInstance.invoke(null);
            try {
                Field viewsField = wmg.getDeclaredField("mViews");
                viewsField.setAccessible(true);
                Object views = viewsField.get(global);
                if (views instanceof List) return (List<?>) views;
            } catch (Throwable ignored) {
            }
            Method getViews = wmg.getDeclaredMethod("getViews");
            getViews.setAccessible(true);
            Object views = getViews.invoke(global);
            return views instanceof List ? (List<?>) views : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static View columnOf(TextView title) {
        // The sheet nests an inner column (all headers + rows) inside the
        // ScrollView's direct child, so pick the ancestor with the most
        // direct children — that one holds the section headers and rows.
        View node = title;
        View best = null;
        int bestKids = -1;
        while (node != null) {
            if (node instanceof ViewGroup) {
                int kids = ((ViewGroup) node).getChildCount();
                if (kids > bestKids) {
                    bestKids = kids;
                    best = node;
                }
            }
            android.view.ViewParent parent = node.getParent();
            node = parent instanceof View ? (View) parent : null;
        }
        return best;
    }

    private static TextView firstText(View view) {
        if (view == null) return null;
        if (view instanceof TextView && viewText((TextView) view).length() > 0) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = firstText(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private void onVersionTapped() {
        long now = SystemClock.uptimeMillis();
        if (now - lastVersionTapAt > 1200) versionTaps = 0;
        lastVersionTapAt = now;
        versionTaps++;
        if (versionTaps >= 7) {
            versionTaps = 0;
            openDebugMenu();
        }
    }

    private String firstFps() {
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            SnowView view = LIVE.get(i);
            if (view != null) return view.debugFps();
        }
        return "-";
    }

    private String debugInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("Whimsy ").append(VERSION).append('\n');
        sb.append("lang=").append(cfg.effectiveLang())
                .append(" pref=").append(cfg.langPref).append('\n');
        sb.append("shape=").append(cfg.shape)
                .append(" mode=").append(cfg.mode)
                .append(" active=").append(cfg.activeMode)
                .append(" alpha=").append(cfg.alpha)
                .append(" density=").append(cfg.density)
                .append(" mainSize=").append(cfg.mainSize)
                // Effective values actually used (size locked
                // 240/100 in star modes since 0.8.44; density =
                // slider everywhere again)
                .append(" effDensity=").append(cfg.density)
                .append(" effMainSize=").append(cfg.activeMode == 10 ? 240
                        : cfg.activeMode == 9 ? 100 : cfg.mainSize)
                .append(" wind=").append(cfg.wind)
                .append(" touchPush=").append(cfg.touchPush)
                .append(" lookInterval=").append(cfg.lookInterval)
                .append(" droneShoot=").append(cfg.droneShootdown)
                .append(" unfollowBtn=").append(cfg.unfollowBtn)
                .append(" unfollowInterval=").append(cfg.unfollowInterval)
                .append(" videoFilter=").append(cfg.videoFilter)
                .append(" matrix=").append(cfg.matrixColour)
                .append(" pet=").append(cfg.petOn).append("/").append(cfg.petSkin)
                .append(" petN=").append(cfg.petCount)
                .append(" dev=").append(cfg.devMode)
                .append(" companionApi=").append(cfg.companionApi)
                .append(" screenLog=").append(cfg.screenLogOn)
                .append("/").append(cfg.screenLogLevel)
                .append("/").append(cfg.screenLogPos)
                .append("/").append(cfg.screenLogLines)
                .append(" showDebugLogs=").append(cfg.showDebugLogs)
                .append(" showAllSettings=").append(cfg.showAllSettings)
                .append(" unfollowNote=").append(unfollowNote)
                .append(" hideCreate=").append(cfg.hideCreate)
                .append(" searchPlus=").append(cfg.searchPlus)
                .append(" snowBtn=").append(cfg.snowOn)
                .append("/").append(cfg.snowAction)
                .append(" snowDisabled=").append(snowDisabled)
                .append(" snowHoldRestart=").append(cfg.snowHoldRestart)
                .append(" hideShop=").append(cfg.hideShop)
                .append(" hideTako=").append(cfg.hideTako)
                .append(" hideTopTabs=").append(cfg.hideTopTabs)
                .append(" hideFriends=").append(cfg.hideFriends)
                .append(" shakeShatter=").append(cfg.shakeShatter)
                .append(" shakeForce=").append(cfg.shakeForce)
                .append(" renameTabs=").append(cfg.renameTabs)
                .append(" hidePanelLabels=").append(cfg.hidePanelLabels)
                .append(" myAvatarTab=").append(cfg.myAvatarTab)
                .append(" hideInboxBadge=").append(cfg.hideInboxBadge)
                .append(" tapSound=").append(cfg.tapSound)
                .append(" likeSound=").append(cfg.likeSound)
                .append(" swipeSound=").append(cfg.swipeSound)
                .append(" soundVolume=").append(cfg.soundVolume)
                .append(" tapChoice=").append(cfg.tapSoundChoice)
                .append(" likeChoice=").append(cfg.likeSoundChoice)
                .append(" swipeChoice=").append(cfg.swipeSoundChoice)
                .append(" customSounds=").append(SoundBank.NAMES.length)
                .append(" tabNames=");
        for (int t = 0; t < cfg.tabNames.length; t++) {
            if (t > 0) sb.append('|');
            sb.append(cfg.tabNames[t]);
        }
        sb.append(" colour=").append(cfg.colour).append('\n');
        sb.append("fpsDraw=").append(firstFps()).append('\n');
        sb.append("tweakFails=");
        for (int i = 0; i < SnowView.passFails.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(SnowView.passFails[i]);
        }
        sb.append(" lastPassError=").append(SnowView.lastPassError).append('\n');
        sb.append("twinkle=").append(cfg.twinkle)
                .append(" twinkleColour=").append(cfg.twinkleColour)
                .append(" rainShape=").append(cfg.rainShape)
                .append(" droneShape=").append(cfg.droneShape)
                .append(" lightningColour=").append(cfg.lightningColour)
                .append(" gusts=").append(cfg.gusts)
                .append(" stormFlash=").append(cfg.stormFlash)
                .append(" trailCount=").append(cfg.trailCount)
                .append(" fps=").append(cfg.fpsChoice)
                .append(" burstFps=").append(cfg.burstFpsChoice)
                .append(" typingFps=").append(cfg.typingFpsChoice)
                .append(" saverFreeze=").append(cfg.saverFreeze)
                .append(" tiltWind=").append(cfg.tiltWind)
                .append(" overVideo=").append(cfg.overVideo)
                .append(" transparentComments=").append(cfg.transparentComments)
                .append(" keepVideoFull=").append(cfg.keepVideoFull)
                .append(" typingBurst=").append(cfg.typingBurst)
                .append(" typingEffect=").append(cfg.typingEffect)
                .append(" typingSize=").append(cfg.typingSize)
                .append(" typingSpeed=").append(cfg.typingSpeed)
                .append(" typingCount=").append(cfg.typingCount)
                .append(" typingColour=").append(cfg.typingColour)
                .append(" commentsAlpha=").append(cfg.commentsAlpha).append('\n');
        sb.append("burst=").append(cfg.burst)
                .append(" tap=").append(cfg.burstTap)
                .append(" trail=").append(cfg.burstTrail)
                .append(" anywhere=").append(cfg.burstAnywhere).append('\n');
        sb.append("burstShape=").append(cfg.burstShape)
                .append(" burstColour=").append(cfg.burstColour)
                .append(" behaviour=").append(cfg.burstBehaviour)
                .append(" count=").append(cfg.burstCount)
                .append(" size=").append(cfg.burstSize)
                .append(" speed=").append(cfg.burstSpeed)
                .append(" alpha=").append(cfg.burstAlpha)
                .append(" force=").append(cfg.burstForce)
                .append(" effect=").append(cfg.burstEffect).append('\n');
        try {
            sb.append("videoId=").append(margyt().currentVideoId())
                    .append(" published=").append(margyt().currentVideoPublishedTime())
                    .append(" account=").append(margyt().accountId()).append('\n');
        } catch (Throwable ignored) {
        }
        sb.append("presets=").append(userPresets.size()).append('\n');
        for (int i = 0; i < userPresets.size(); i++) {
            sb.append(" - ").append(userPresets.get(i).name).append('\n');
        }
        sb.append("liveViews=").append(LIVE.size()).append('\n');
        for (int i = 0; i < LIVE.size(); i++) {
            SnowView view = LIVE.get(i);
            if (view != null) {
                sb.append("view").append(i).append(": ").append(view.debugPicture()).append('\n');
            }
        }
        sb.append("screen=").append(lastScreen).append('\n');
        try {
            Object service = margyt().context().getSystemService(Context.SENSOR_SERVICE);
            if (service instanceof SensorManager) {
                SensorManager sm = (SensorManager) service;
                sb.append("gravity=").append(sm.getDefaultSensor(Sensor.TYPE_GRAVITY) != null)
                        .append(" accel=").append(sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null)
                        .append('\n');
            }
        } catch (Throwable ignored) {
        }
        return sb.toString();
    }

    private void addDebugLabel(LinearLayout parent, Activity a, String label) {
        try {
            TextView tv = new TextView(a);
            tv.setText(label);
            tv.setTextColor(0xFFBFE8CF);
            tv.setTextSize(15f);
            int d = (int) (a.getResources().getDisplayMetrics().density + 0.5f);
            tv.setPadding(0, 14 * d, 0, 4 * d);
            parent.addView(tv);
        } catch (Throwable ignored) {
        }
    }

    private void addDebugSwitch(LinearLayout parent, Activity a, String label,
            boolean initial,
            android.widget.CompoundButton.OnCheckedChangeListener listener) {
        try {
            int d = (int) (a.getResources().getDisplayMetrics().density + 0.5f);
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 5 * d, 0, 5 * d);
            TextView tv = new TextView(a);
            tv.setText(label);
            tv.setTextColor(0xFFE8F0E9);
            tv.setTextSize(14f);
            tv.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            android.widget.Switch sw = new android.widget.Switch(a);
            sw.setChecked(initial);
            sw.setOnCheckedChangeListener(listener);
            row.addView(tv);
            row.addView(sw);
            parent.addView(row);
        } catch (Throwable ignored) {
        }
    }

    /** Turning a hidden category off in the service dialog wipes its settings
     *  back to defaults, so re-enabling it later starts from scratch.
     *  New hidden categories must add their case here. */
    private void resetCategoryPrefs(String which) {
        try {
            android.content.SharedPreferences.Editor e = margyt().prefs().edit();
            if ("sounds".equals(which)) {
                e.putBoolean("tapclick", false)
                        .putBoolean("likesound", false)
                        .putBoolean("swipesound", false)
                        .putInt("tapsoundchoice", 0)
                        .putInt("likesoundchoice", 1)
                        .putInt("swipesoundchoice", 2)
                        .putInt("soundvolume", 70);
            } else if ("videofilters".equals(which)) {
                e.putInt("videofilter", 0)
                        .putInt("videofilterstrength", 100);
            } else if ("tilkayo".equals(which)) {
                e.putBoolean("peton", false)
                        .putBoolean("petsteal", false)
                        .putBoolean("petsound", false)
                        .putBoolean("petphrases", false)
                        .putBoolean("petnovideo", false)
                        .putBoolean("petflip", false)
                        .putBoolean("petlike", false)
                        .putInt("petspeed", 100)
                        .putInt("petsize", 100)
                        .putInt("petskin", 0)
                        .putInt("petcount", 1)
                        .putInt("petstealinterval", 15)
                        .putInt("petsoundspawn", petSoundDefault(
                                "220019__chocktaw__fiji-meow-01.ogg",
                                petSoundDefault("meow.ogg", 4)))
                        .putInt("petsoundsteal", petSoundDefault("meow.ogg", 4))
                        .putInt("petsoundtap", petSoundDefault("meow.ogg", 1));
            } else if ("quickbutton".equals(which)) {
                e.putInt("quickbutton", 0);
            } else if ("debuglogs".equals(which)) {
                e.putBoolean("screenlogon", false)
                        .putInt("screenloglevel", 0)
                        .putInt("screenlogpos", 0)
                        .putInt("screenloglines", 8);
            }
            e.apply();
        } catch (Throwable ignored) {
        }
        try {
            load();
        } catch (Throwable ignored) {
        }
    }

    // ---- developer mode: file-driven commands for AI tooling ----
    // When devMode is on, load() polls <cache>/whimsy_dev/dev_commands.txt:
    // each non-empty non-# line is executed once (file deleted first) and
    // the reply goes to the diary ("dev> ...", readable via margyt_logs)
    // and appends to dev_log.txt next to it. Commands:
    //   ping | dump | state | burst | shake | petstate | stars
    //   weather <0-6> | set <key> <value> | get <key>

    private java.net.ServerSocket devServer;
    private Thread devThread;
    private volatile boolean devRunning;
    private final Object devLock = new Object();

    private void startDevServer() {
        synchronized (devLock) {
            if (devRunning) return;
            try {
                devServer = new java.net.ServerSocket(27183, 4,
                        java.net.InetAddress.getByName("127.0.0.1"));
            } catch (Throwable ignored) {
                devServer = null;
                return;
            }
            devRunning = true;
            devThread = new Thread(() -> {
                while (devRunning) {
                    try {
                        java.net.Socket sock = devServer.accept();
                        handleDevSocket(sock);
                    } catch (Throwable ignored) {
                        break;
                    }
                }
                devRunning = false;
            });
            devThread.setDaemon(true);
            devThread.start();
        }
    }

    private void stopDevServer() {
        synchronized (devLock) {
            devRunning = false;
            try {
                if (devServer != null) devServer.close();
            } catch (Throwable ignored) {
            }
            devServer = null;
            devThread = null;
        }
    }

    private void handleDevSocket(java.net.Socket sock) {
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(sock.getInputStream(), "UTF-8"));
            java.io.Writer w = new java.io.OutputStreamWriter(
                    sock.getOutputStream(), "UTF-8");
            String line;
            while ((line = r.readLine()) != null) {
                String t = line.trim();
                if (t.length() == 0 || t.startsWith("#")) continue;
                String reply = execDevCommand(t);
                devLog("dev> " + reply);
                w.write(reply);
                w.write("\n");
                w.flush();
            }
            w.close();
            r.close();
        } catch (Throwable ignored) {
        } finally {
            try {
                sock.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private java.io.File devDir() {
        try {
            java.io.File base = margyt().context().getExternalCacheDir();
            if (base == null) base = margyt().context().getCacheDir();
            java.io.File dir = new java.io.File(base, "whimsy_dev");
            if (!dir.exists()) dir.mkdirs();
            return dir;
        } catch (Throwable ignored) {
            return null;
        }
    }

    // --- On-screen log (secret Screen logs category) ---
    // Plugin writes INFO/WARN/ERROR lines here; SnowView draws the recent
    // ones over the screen (bottom-up or top-down). Buffer always records
    // (capped), so turning the overlay on shows recent history too.
    // Consecutive duplicates merge into one line with a (×N) counter.
    static final int SCREENLOG_INFO = 0;
    static final int SCREENLOG_WARN = 1;
    static final int SCREENLOG_ERROR = 2;

    static final class ScreenLogLine {
        final int level;
        final String stamp;
        final String msg;
        int count = 1;

        ScreenLogLine(int level, String stamp, String msg) {
            this.level = level;
            this.stamp = stamp;
            this.msg = msg;
        }
    }

    private static final java.util.ArrayList<ScreenLogLine> screenLogBuffer =
            new java.util.ArrayList<ScreenLogLine>();

    private static Plugin self;

    /** Diary + screen-buffer log callable from SnowView (diag capture etc.). */
    static void diagLog(int level, String text) {
        try {
            if (self == null) return;
            if (level == SCREENLOG_ERROR) self.elog(text);
            else if (level == SCREENLOG_WARN) self.wlog(text);
            else self.plog(text);
        } catch (Throwable ignored) {
        }
    }

    // Own-avatar bitmap for the Profile tab icon (captured by SnowView
    // from the user's own profile header; in-memory only, 192px square).
    static volatile android.graphics.Bitmap ownAvatarBitmap;
    static volatile long ownAvatarCapturedAt;
    // Snowflake button state (runtime only, shared by all SnowViews):
    // true while the chosen effect group is switched off by tapping it.
    static volatile boolean snowDisabled;

    /** Snowflake tap: flip the off-state; action 3 also flips the
     *  screen-logs pref (only reachable when the Debug logs section
     *  is enabled — the option is not even registered otherwise). */
    static void restartTikTokFromSnow() {
        try {
            if (self != null) self.restartTikTokSoon();
        } catch (Throwable ignored) {
        }
    }

    static void toggleSnowFromButton() {
        snowDisabled = !snowDisabled;
        try {
            if (self != null && self.cfg.snowAction == 3) {
                boolean logsOn = !snowDisabled;
                self.cfg.screenLogOn = logsOn;
                self.margyt().prefs().edit()
                        .putBoolean("screenlogon", logsOn).apply();
            }
        } catch (Throwable ignored) {
        }
    }

    static void screenLog(int level, String text) {
        if (text == null) return;
        String msg = text.replace('\n', ' ').replace('\r', ' ').trim();
        if (msg.length() == 0) return;
        if (msg.length() > 300) msg = msg.substring(0, 300) + "…";
        String stamp = new java.text.SimpleDateFormat("HH:mm:ss",
                java.util.Locale.US).format(new java.util.Date());
        synchronized (screenLogBuffer) {
            int last = screenLogBuffer.size() - 1;
            if (last >= 0) {
                ScreenLogLine prev = screenLogBuffer.get(last);
                if (prev.level == level && prev.msg.equals(msg)) {
                    prev.count++;
                    return;
                }
            }
            screenLogBuffer.add(new ScreenLogLine(level, stamp, msg));
            while (screenLogBuffer.size() > 300) screenLogBuffer.remove(0);
        }
    }

    static java.util.ArrayList<ScreenLogLine> screenLogSnapshot() {
        synchronized (screenLogBuffer) {
            return new java.util.ArrayList<ScreenLogLine>(screenLogBuffer);
        }
    }

    private void plog(String text) {
        try {
            margyt().log(text);
        } catch (Throwable ignored) {
        }
        screenLog(SCREENLOG_INFO, text);
    }

    private void elog(String text) {
        try {
            margyt().log(text);
        } catch (Throwable ignored) {
        }
        screenLog(SCREENLOG_ERROR, text);
    }

    private void wlog(String text) {
        try {
            margyt().log(text);
        } catch (Throwable ignored) {
        }
        screenLog(SCREENLOG_WARN, text);
    }

    private void devLog(String text) {
        try {
            plog(text);
        } catch (Throwable ignored) {
        }
        try {
            java.io.File dir = devDir();
            if (dir == null) return;
            java.io.FileWriter w = new java.io.FileWriter(
                    new java.io.File(dir, "dev_log.txt"), true);
            try {
                w.write(text);
                w.write("\n");
            } finally {
                w.close();
            }
        } catch (Throwable ignored) {
        }
    }

    private void pollDevCommands() {
        try {
            java.io.File dir = devDir();
            if (dir == null) return;
            java.io.File f = new java.io.File(dir, "dev_commands.txt");
            if (!f.isFile()) return;
            java.util.ArrayList<String> lines = new java.util.ArrayList<String>();
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.FileReader(f));
            try {
                String ln;
                while ((ln = r.readLine()) != null) lines.add(ln);
            } finally {
                r.close();
            }
            try {
                f.delete();
            } catch (Throwable ignored) {
            }
            for (String raw : lines) {
                String line = raw.trim();
                if (line.length() == 0 || line.startsWith("#")) continue;
                devLog("dev> " + execDevCommand(line));
            }
        } catch (Throwable ignored) {
        }
    }

    private String execDevCommand(String line) {
        try {
            String[] parts = line.split("\\s+");
            String cmd = parts[0].toLowerCase();
            if ("ping".equals(cmd)) return "pong";
            if ("dump".equals(cmd) || "state".equals(cmd)) return debugInfo();
            if ("burst".equals(cmd)) {
                margyt().onUiThread(() -> {
                    for (int i = LIVE.size() - 1; i >= 0; i--) {
                        SnowView view = LIVE.get(i);
                        if (view != null) view.debugBurst();
                    }
                });
                return "burst queued";
            }
            if ("shake".equals(cmd)) {
                margyt().onUiThread(() -> {
                    for (int i = LIVE.size() - 1; i >= 0; i--) {
                        SnowView view = LIVE.get(i);
                        if (view != null && view.toggleRubble()) break;
                    }
                });
                return "shake queued";
            }
            if ("presetcheck".equals(cmd)) {
                try {
                    Presets.Preset before = Presets.snapshot("roundtrip", cfg);
                    Presets.apply(margyt(), before);
                    load();
                    Presets.Preset after = Presets.snapshot("roundtrip", cfg);
                    int bad = 0;
                    for (int i = 0; i < before.v.length; i++) {
                        if (before.v[i] != after.v[i]) bad++;
                    }
                    for (int i = 0; i < before.b.length; i++) {
                        if (before.b[i] != after.b[i]) bad++;
                    }
                    Presets.apply(margyt(), before);
                    load();
                    return "presetcheck mismatches=" + bad + " restored=1";
                } catch (Throwable t) {
                    return "presetcheck error: " + t;
                }
            }
            if ("stars".equals(cmd)) {
                StringBuilder sb = new StringBuilder();
                for (int i = LIVE.size() - 1; i >= 0; i--) {
                    SnowView view = LIVE.get(i);
                    if (view != null) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(view.debugStars());
                    }
                }
                return sb.length() == 0 ? "stars: no live view" : sb.toString();
            }
            if ("petstate".equals(cmd)) {
                StringBuilder sb = new StringBuilder();
                for (int i = LIVE.size() - 1; i >= 0; i--) {
                    SnowView view = LIVE.get(i);
                    if (view != null) {
                        if (sb.length() > 0) sb.append("; ");
                        sb.append(view.petDebugState());
                    }
                }
                return sb.length() == 0 ? "pets: no live view" : sb.toString();
            }
            if ("weather".equals(cmd) && parts.length > 1) {
                int m = Integer.parseInt(parts[1]);
                margyt().prefs().edit().putInt("fall", m).apply();
                load();
                return "weather=" + cfg.mode;
            }
            if ("set".equals(cmd) && parts.length >= 3) {
                String key = parts[1];
                StringBuilder vb = new StringBuilder();
                for (int i = 2; i < parts.length; i++) {
                    if (i > 2) vb.append(' ');
                    vb.append(parts[i]);
                }
                String v = vb.toString();
                android.content.SharedPreferences.Editor e = margyt().prefs().edit();
                if ("true".equalsIgnoreCase(v)) {
                    e.putBoolean(key, true);
                } else if ("false".equalsIgnoreCase(v)) {
                    e.putBoolean(key, false);
                } else {
                    try {
                        e.putInt(key, Integer.parseInt(v));
                    } catch (NumberFormatException nfe) {
                        e.putString(key, v);
                    }
                }
                e.apply();
                load();
                return "set " + key + "=" + v + " ok";
            }
            if ("get".equals(cmd) && parts.length > 1) {
                Object v = margyt().prefs().getAll().get(parts[1]);
                return parts[1] + "=" + v;
            }
            return "unknown command: " + cmd;
        } catch (Throwable t) {
            return "error: " + t;
        }
    }

    private void applyDebugCategory() {
        lastSheetVisibilityAt = 0;
        try {
            scheduleSheetVisibility();
        } catch (Throwable ignored) {
        }
    }

    private void openDebugMenu() {
        Activity a = margyt().screen();
        if (a == null) return;
        margyt().onUiThread(() -> {
            load();
            int lang = cfg.effectiveLang();
            try {
                LinearLayout root = new LinearLayout(a);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = (int) (20 * a.getResources().getDisplayMetrics().density + 0.5f);
                root.setPadding(pad, pad, pad, pad);
                root.setBackgroundColor(0xFF202B24);

                LinearLayout content = new LinearLayout(a);
                content.setOrientation(LinearLayout.VERTICAL);

                TextView info = new TextView(a);
                info.setText(debugInfo());
                info.setTextColor(0xFFE8F0E9);
                info.setTextSize(13f);
                content.addView(info);

                addDebugLabel(content, a, "Developer");
                addDebugSwitch(content, a, "Developer mode", cfg.devMode,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("devmode", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.devMode = on;
                            if (on) {
                                devLog("dev> mode on; write commands to "
                                        + "whimsy_dev/dev_commands.txt (external cache)");
                            }
                        });

                addDebugLabel(content, a, "Categories in settings");
                addDebugSwitch(content, a, "Sounds section", cfg.showSounds,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("showsounds", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.showSounds = on;
                            if (!on) resetCategoryPrefs("sounds");
                            applyDebugCategory();
                        });
                addDebugSwitch(content, a, "Video filters section", cfg.showVideoFilters,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("showvideofilters", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.showVideoFilters = on;
                            if (!on) resetCategoryPrefs("videofilters");
                            applyDebugCategory();
                        });
                addDebugSwitch(content, a, "Tilkayo section", cfg.showTilkayo,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("showtilkayo", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.showTilkayo = on;
                            if (!on) resetCategoryPrefs("tilkayo");
                            applyDebugCategory();
                        });
                addDebugSwitch(content, a, "Quick button section", cfg.showQuickButton,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("showquickbutton", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.showQuickButton = on;
                            if (!on) resetCategoryPrefs("quickbutton");
                            applyDebugCategory();
                        });
                addDebugSwitch(content, a, "Debug logs section", cfg.showDebugLogs,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("showdebuglogs", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.showDebugLogs = on;
                            if (!on) resetCategoryPrefs("debuglogs");
                            applyDebugCategory();
                        });
                addDebugSwitch(content, a, "Show all settings", cfg.showAllSettings,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("showallsettings", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.showAllSettings = on;
                            applyDebugCategory();
                        });
                addDebugSwitch(content, a, "Companion app API", cfg.companionApi,
                        (btn, on) -> {
                            try {
                                margyt().prefs().edit()
                                        .putBoolean("companionapi", on).apply();
                            } catch (Throwable ignored) {
                            }
                            cfg.companionApi = on;
                            if (on) {
                                startDevServer();
                            } else if (!cfg.devMode) {
                                stopDevServer();
                            }
                        });


                final AlertDialog[] self = new AlertDialog[1];

                TextView rubbleButton = new TextView(a);
                rubbleButton.setText(L10n.t(lang, L10n.SHAKESHATTER_TITLE));
                rubbleButton.setTextColor(0xFFBFE8CF);
                rubbleButton.setTextSize(14f);
                rubbleButton.setPadding(0, pad, 0, 0);
                rubbleButton.setOnClickListener(v -> {
                    try {
                        if (self[0] != null) self[0].dismiss();
                    } catch (Throwable ignored) {
                    }
                    for (int i = LIVE.size() - 1; i >= 0; i--) {
                        SnowView view = LIVE.get(i);
                        if (view != null && view.toggleRubble()) break;
                    }
                });
                content.addView(rubbleButton);


                android.widget.ScrollView scroll = new android.widget.ScrollView(a);
                scroll.addView(content);
                scroll.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (int) (a.getResources().getDisplayMetrics().heightPixels * 0.55f)));
                root.addView(scroll);

                AlertDialog.Builder builder = new AlertDialog.Builder(a);
                builder.setTitle("Debug");
                builder.setView(root);
                builder.setPositiveButton(L10n.t(lang, L10n.DEBUG_TEST_BURST), (dialog, which) -> {
                    for (int i = LIVE.size() - 1; i >= 0; i--) {
                        SnowView view = LIVE.get(i);
                        if (view != null) view.debugBurst();
                    }
                });
                builder.setNeutralButton(L10n.t(lang, L10n.DEBUG_COPY), (dialog, which) -> {
                    try {
                        margyt().copyText(debugInfo());
                    } catch (Throwable ignored) {
                    }
                });
                builder.setNegativeButton(L10n.t(lang, L10n.BUTTON_CANCEL), null);
                AlertDialog dialog = builder.show();
                self[0] = dialog;
                try {
                    if (dialog.getWindow() != null) {
                        dialog.getWindow().setBackgroundDrawable(
                                new ColorDrawable(0xFF202B24));
                    }
                    View decor = dialog.getWindow() == null ? null
                            : dialog.getWindow().getDecorView();
                    TextView title = findTextByContent(decor, "Debug");
                    if (title != null) title.setTextColor(0xFFFFFFFF);
                    TextView testButton = findTextByContent(decor, L10n.t(lang, L10n.DEBUG_TEST_BURST));
                    if (testButton != null) testButton.setTextColor(0xFFBFE8CF);
                    TextView copyButton = findTextByContent(decor, L10n.t(lang, L10n.DEBUG_COPY));
                    if (copyButton != null) copyButton.setTextColor(0xFFBFE8CF);
                    TextView cancelButton = findTextByContent(decor, L10n.t(lang, L10n.BUTTON_CANCEL));
                    if (cancelButton != null) cancelButton.setTextColor(0xFFBFE8CF);
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
        });
    }

    @Override
    public void onActivityResumed(Activity activity) {
        if (activity == null) return;
        frontActivity = activity;
        try {
            attach(activity);
        } catch (Throwable thrown) {
            elog("снег: не удалось наложить на экран: " + thrown);
        }
    }

    @Override
    public void onActivityPaused(Activity activity) {
        if (activity == null) return;
        if (frontActivity == activity) frontActivity = null;
        try {
            detach(activity);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onStop() {
        margyt().onUiThread(() -> {
            try {
                for (int i = LIVE.size() - 1; i >= 0; i--) {
                    SnowView view = LIVE.get(i);
                    ViewGroup parent = view == null ? null : (ViewGroup) view.getParent();
                    if (parent != null) parent.removeView(view);
                }
                LIVE.clear();
            } catch (Throwable thrown) {
                elog("снег: не удалось убрать слой: " + thrown);
            }
        });
    }

    private void attach(Activity activity) {
        ViewGroup host = activity.findViewById(android.R.id.content);
        if (host == null) return;

        View existing = host.findViewWithTag(TAG);
        if (existing instanceof SnowView) {
            ((SnowView) existing).refresh();
            return;
        }

        SnowView view = new SnowView(activity, cfg, this::load);
        view.setTag(TAG);
        view.refresh();

        ViewGroup.LayoutParams params = host instanceof FrameLayout
                ? new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT)
                : new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);

        host.addView(view, params);
    }

    private void detach(Activity activity) {
        ViewGroup host = activity.findViewById(android.R.id.content);
        if (host == null) return;
        View existing = host.findViewWithTag(TAG);
        if (existing != null) host.removeView(existing);
    }
}
