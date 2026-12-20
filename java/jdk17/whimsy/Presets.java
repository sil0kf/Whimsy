package jdk17.whimsy;

import java.util.ArrayList;

import cat.narezany.margyt.plugin.PluginContext;

/**
 * User presets: saved snapshots of the plugin settings under a name the
 * user picks. Stored encoded in the plugin prefs under one string key —
 * one preset per line: name TAB comma-separated ints TAB bool bits.
 */
final class Presets {

    private static final String KEY = "userpresets";
    private static final int INT_COUNT = 66;
    private static final int BOOL_COUNT = 52;

    static final class Preset {
        String name = "";
        final int[] v = new int[INT_COUNT];
        final boolean[] b = new boolean[BOOL_COUNT];
    }

    static ArrayList<Preset> load(PluginContext ctx) {
        try {
            return parse(ctx.getString(KEY, ""));
        } catch (Throwable ignored) {
            return new ArrayList<Preset>();
        }
    }

    static ArrayList<Preset> parse(String raw) {
        ArrayList<Preset> list = new ArrayList<Preset>();
        if (raw == null || raw.length() == 0) return list;
        try {
            String[] lines = raw.split("\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.length() == 0) continue;
                String[] parts = line.split("\t", -1);
                if (parts.length < 3) continue;
                String name = parts[0].trim();
                if (name.length() == 0) continue;
                Preset p = new Preset();
                p.name = name;
                p.b[0] = true;
                p.b[1] = true;
                p.b[2] = true;
                p.b[5] = true;
                p.b[6] = true;
                p.b[7] = true;
                p.b[8] = true;
                p.b[10] = true; // storm flash default on
                String[] ints = parts[1].split(",");
                for (int j = 0; j < ints.length && j < INT_COUNT; j++) {
                    try {
                        p.v[j] = Integer.parseInt(ints[j].trim());
                    } catch (Throwable ignored) {
                    }
                }
                if (ints.length < 17) p.v[16] = 100;
                if (ints.length < 20) p.v[19] = 1; // lightning colour default (light blue)
                // v[18] rain shape defaults to 0 (stripes)
                if (ints.length < 21) p.v[20] = 20; // weather cycle default
                if (ints.length < 22) p.v[21] = 4;  // trail count default
                if (ints.length < 23) p.v[22] = 70; // sound volume default
                if (ints.length < 25) p.v[24] = 1;  // like sound choice default (Ding)
                if (ints.length < 26) p.v[25] = 2;  // swipe sound choice default (Whoosh)
                if (ints.length < 29) p.v[28] = 265; // shake force default
                if (ints.length < 31) p.v[30] = 60;  // comments alpha default
                if (ints.length < 37) {
                    p.v[33] = 100; // typing size default
                    p.v[34] = 100; // typing speed default
                    p.v[35] = 6;   // typing count default
                }
                if (ints.length < 38) p.v[37] = 700; // look interval default
                if (ints.length < 39) p.v[38] = 700; // unfollow interval default
                if (ints.length < 41) p.v[40] = 100; // video filter strength default
                if (ints.length < 43) {
                    p.v[41] = 100; // pet speed default
                    p.v[42] = 100; // pet size default
                }
                if (ints.length < 45) p.v[44] = 1;  // pet count default
                if (ints.length < 46) p.v[45] = 15; // steal interval default
                if (ints.length < 53) {
                    p.v[50] = 100; // matrix size default
                    p.v[51] = 100; // matrix speed default
                    p.v[52] = 100; // matrix density default
                }
                if (ints.length < 57) p.v[56] = 4; // night weather default (aurora)
                if (ints.length < 58) p.v[57] = 100; // weather speed default
                if (ints.length < 59) p.v[58] = 100; // bolt freq default
                if (ints.length < 60) p.v[59] = 100; // fog density default
                if (ints.length < 61) p.v[60] = 100; // fog opacity default
                if (ints.length < 62) p.v[61] = 7;   // drone count default
                if (ints.length < 63) p.v[62] = 100; // aurora speed default
                if (ints.length < 64) p.v[63] = 100; // burst gravity default
                if (ints.length < 65) p.v[64] = 14;  // trail spacing default
                if (ints.length < 66) p.v[65] = 70;  // thunder volume default
                // v[23] tap sound choice defaults to 0 (Pop)
                String bits = parts[2].trim();
                for (int j = 0; j < bits.length() && j < BOOL_COUNT; j++) {
                    p.b[j] = bits.charAt(j) == '1';
                }
                if (bits.length() < 17) p.b[16] = true; // saver freeze default on
                if (bits.length() < 51) p.b[50] = true; // weather on (slot 50, default on)
                list.add(p);
            }
        } catch (Throwable ignored) {
        }
        return list;
    }

    static String encode(ArrayList<Preset> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            Preset p = list.get(i);
            if (i > 0) sb.append('\n');
            sb.append(p.name).append('\t');
            for (int j = 0; j < INT_COUNT; j++) {
                if (j > 0) sb.append(',');
                sb.append(p.v[j]);
            }
            sb.append('\t');
            for (int j = 0; j < BOOL_COUNT; j++) {
                sb.append(p.b[j] ? '1' : '0');
            }
        }
        return sb.toString();
    }

    static void persist(PluginContext ctx, ArrayList<Preset> list) {
        try {
            ctx.putString(KEY, encode(list));
        } catch (Throwable ignored) {
        }
    }

    static Preset snapshot(String name, Config cfg) {
        Preset p = new Preset();
        p.name = name;
        p.v[0] = cfg.shape;
        p.v[1] = cfg.mode;
        p.v[2] = cfg.alpha;
        p.v[3] = cfg.density;
        p.v[4] = cfg.mainSize;
        p.v[5] = cfg.wind;
        p.v[6] = 0; // legacy fps slot, unused since 0.4.6 (kept for format compatibility)
        p.v[7] = cfg.colour;
        p.v[8] = cfg.burstShape;
        p.v[9] = cfg.burstColour;
        p.v[10] = cfg.burstBehaviour;
        p.v[11] = cfg.burstCount;
        p.v[12] = cfg.burstSize;
        p.v[13] = cfg.burstSpeed;
        p.v[14] = cfg.burstAlpha;
        p.v[15] = cfg.twinkleColour;
        p.v[16] = cfg.burstForce;
        p.v[17] = cfg.burstEffect;
        p.v[18] = cfg.rainShape;
        p.v[19] = cfg.lightningColour;
        p.v[20] = 0; // legacy weatherCycle slot, unused since 0.6.0
        p.v[21] = cfg.trailCount;
        p.v[22] = cfg.soundVolume;
        p.v[23] = cfg.tapSoundChoice;
        p.v[24] = cfg.likeSoundChoice;
        p.v[25] = cfg.swipeSoundChoice;
        p.v[26] = cfg.droneShape;
        p.v[27] = cfg.fpsChoice;
        p.v[28] = cfg.shakeForce;
        p.v[29] = cfg.quickButton;
        p.v[30] = cfg.commentsAlpha;
        p.v[32] = cfg.typingEffect;
        p.v[33] = cfg.typingSize;
        p.v[34] = cfg.typingSpeed;
        p.v[35] = cfg.typingCount;
        p.v[36] = cfg.typingColour;
        p.v[37] = cfg.lookInterval;
        p.v[38] = cfg.unfollowInterval;
        p.v[39] = cfg.videoFilter;
        p.v[40] = cfg.videoFilterStrength;
        p.v[41] = cfg.petSpeed;
        p.v[42] = cfg.petSize;
        p.v[43] = cfg.petSkin;
        p.v[44] = cfg.petCount;
        p.v[45] = cfg.petStealInterval;
        p.v[46] = cfg.petSpawnChoice;
        p.v[47] = cfg.petStealChoice;
        p.v[48] = cfg.petTapChoice;
        p.v[49] = cfg.matrixColour;
        p.v[50] = cfg.matrixSize;
        p.v[51] = cfg.matrixSpeed;
        p.v[52] = cfg.matrixDensity;
        p.v[53] = cfg.rainDir;
        p.v[54] = 0; // myAvatarShape removed in 0.7.32, slot kept unused
        p.v[55] = cfg.snowAction;
        p.v[56] = cfg.nightWeather;
        p.v[57] = cfg.weatherSpeed;
        p.v[58] = cfg.boltFreq;
        p.v[59] = cfg.fogDensity;
        p.v[60] = cfg.fogOpacity;
        p.v[61] = cfg.droneCount;
        p.v[62] = cfg.auroraSpeed;
        p.v[63] = cfg.burstGravity;
        p.v[64] = cfg.trailSpacing;
        p.v[65] = cfg.thunderVolume;
        p.b[0] = cfg.burst;
        p.b[1] = cfg.burstTap;
        p.b[2] = cfg.burstTrail;
        p.b[3] = cfg.burstAnywhere;
        p.b[4] = cfg.twinkle;
        p.b[5] = cfg.hideCreate;
        p.b[6] = cfg.hideShop;
        p.b[7] = cfg.hideTako;
        p.b[8] = false; // shake slot, unused since 0.5.0
        p.b[9] = cfg.gusts;
        p.b[10] = cfg.stormFlash;
        p.b[11] = cfg.renameTabs;
        p.b[12] = cfg.hideInboxBadge;
        p.b[13] = cfg.tapSound;
        p.b[14] = cfg.likeSound;
        p.b[15] = cfg.swipeSound;
        p.b[16] = cfg.saverFreeze;
        p.b[17] = cfg.tiltWind;
        p.b[18] = cfg.hideTopTabs;
        p.b[19] = cfg.overVideo;
        p.b[20] = cfg.hideFriends;
        p.b[21] = cfg.shakeShatter;
        p.b[22] = cfg.transparentComments;
        p.b[23] = cfg.keepVideoFull;
        p.b[24] = cfg.typingBurst;
        p.b[25] = cfg.droneShootdown;
        p.b[26] = cfg.unfollowBtn;
        p.b[27] = cfg.petOn;
        p.b[28] = cfg.petSteal;
        p.b[29] = cfg.petSound;
        p.b[30] = cfg.petPhrases;
        p.b[31] = cfg.petNoVideo;
        p.b[32] = cfg.petFlip;
        p.b[33] = cfg.petLike;
        p.b[34] = cfg.matrixFlicker;
        p.b[35] = cfg.touchPush;
        p.b[36] = cfg.hidePanelLabels;
        p.b[37] = cfg.myAvatarTab;
        p.b[38] = cfg.searchPlus;
        p.b[39] = cfg.snowOn;
        p.b[40] = cfg.snowHoldRestart;
        p.b[41] = cfg.haptics;
        p.b[42] = cfg.thunderSound;
        p.b[43] = false; // markSelf removed in 0.8.6, slot kept unused
        p.b[44] = false; // markFollowing removed in 0.8.6, slot kept unused
        p.b[45] = cfg.eraseBurst;
        p.b[46] = cfg.petChaseFinger;
        p.b[47] = cfg.petTapHearts;
        p.b[48] = cfg.autoWeather;
        p.b[49] = cfg.pinDraw;
        p.b[50] = cfg.weatherOn;
        p.b[51] = false; // unused since 0.8.54 (profile-switch feature removed)
        return p;
    }

    static void apply(PluginContext ctx, Preset p) {
        try {
            android.content.SharedPreferences.Editor e = ctx.prefs().edit();
            e.putInt("shape", p.v[0]);
            e.putInt("fall", p.v[1]);
            e.putInt("alpha", p.v[2]);
            e.putInt("count", p.v[3]);
            e.putInt("mainsize", p.v[4]);
            e.putInt("wind", p.v[5]);
            // v[6] was the removed fps limit — intentionally not applied
            e.putInt("colour", p.v[7]);
            e.putInt("burstshape", p.v[8]);
            e.putInt("burstcolour", p.v[9]);
            e.putInt("burstbehaviour", p.v[10]);
            e.putInt("burstcount", p.v[11]);
            e.putInt("burstsize", p.v[12]);
            e.putInt("burstspeed", p.v[13]);
            e.putInt("burstalpha", p.v[14]);
            e.putInt("twinklecolour", p.v[15]);
            e.putInt("burstforce", p.v[16]);
            e.putInt("bursteffect", p.v[17]);
            e.putInt("rainshape", p.v[18]);
            e.putInt("lightningcolour", p.v[19]);
            e.putInt("trailcount", p.v[21]);
            e.putInt("soundvolume", p.v[22]);
            e.putInt("tapsoundchoice", p.v[23]);
            e.putInt("likesoundchoice", p.v[24]);
            e.putInt("swipesoundchoice", p.v[25]);
            e.putInt("droneshape", p.v[26]);
            e.putInt("fpsrate", p.v[27]);
            e.putInt("shakeforce", p.v[28]);
            e.putInt("quickbutton", p.v[29]);
            e.putInt("commentsalpha", p.v[30]);
            // v[31] was the removed feed scroll effect — intentionally not applied
            e.putInt("typingeffect", p.v[32]);
            e.putInt("typingsize", p.v[33]);
            e.putInt("typingspeed", p.v[34]);
            e.putInt("typingcount", p.v[35]);
            e.putInt("typingcolour", p.v[36]);
            e.putInt("lookinterval", p.v[37]);
            e.putInt("unfollowinterval", p.v[38]);
            e.putInt("videofilter", p.v[39]);
            e.putInt("videofilterstrength", p.v[40]);
            e.putInt("petspeed", p.v[41]);
            e.putInt("petsize", p.v[42]);
            e.putInt("petskin", p.v[43]);
            e.putInt("petcount", p.v[44]);
            e.putInt("petstealinterval", p.v[45]);
            e.putInt("petsoundspawn", p.v[46]);
            e.putInt("petsoundsteal", p.v[47]);
            e.putInt("petsoundtap", p.v[48]);
            e.putInt("matrixcolour", p.v[49]);
            e.putInt("matrixsize", p.v[50]);
            e.putInt("matrixspeed", p.v[51]);
            e.putInt("matrixdensity", p.v[52]);
            e.putInt("raindir", p.v[53]);
            e.putInt("snowaction", p.v[55]);
            e.putInt("nightweather", p.v[56]);
            e.putInt("weatherspeed", p.v[57]);
            e.putInt("boltfreq", p.v[58]);
            e.putInt("fogdensity", p.v[59]);
            e.putInt("fogopacity", p.v[60]);
            e.putInt("dronecount", p.v[61]);
            e.putInt("auroraspeed", p.v[62]);
            e.putInt("burstgravity", p.v[63]);
            e.putInt("trailspacing", p.v[64]);
            e.putInt("thundervolume", p.v[65]);
            e.putBoolean("burst", p.b[0]);
            e.putBoolean("bursttap", p.b[1]);
            e.putBoolean("bursttrail", p.b[2]);
            e.putBoolean("burstanywhere", p.b[3]);
            e.putBoolean("twinkle", p.b[4]);
            e.putBoolean("hidecreate", p.b[5]);
            e.putBoolean("hideshop", p.b[6]);
            e.putBoolean("hidetako", p.b[7]);
            // b[8] was shake-to-shatter, removed in 0.5.0 — intentionally not applied
            e.putBoolean("gusts", p.b[9]);
            e.putBoolean("stormflash", p.b[10]);
            e.putBoolean("renametabs", p.b[11]);
            e.putBoolean("hideinboxbadge", p.b[12]);
            e.putBoolean("tapclick", p.b[13]);
            e.putBoolean("likesound", p.b[14]);
            e.putBoolean("swipesound", p.b[15]);
            e.putBoolean("saverfreeze", p.b[16]);
            e.putBoolean("tiltwind", p.b[17]);
            e.putBoolean("hidetoptabs", p.b[18]);
            e.putBoolean("overvideo", p.b[19]);
            e.putBoolean("hidefriendstab", p.b[20]);
            e.putBoolean("shakeshatter", p.b[21]);
            e.putBoolean("transparentcomments", p.b[22]);
            e.putBoolean("keepvideofull", p.b[23]);
            e.putBoolean("typingburst", p.b[24]);
            e.putBoolean("droneshootdown", p.b[25]);
            e.putBoolean("unfollowbutton", p.b[26]);
            e.putBoolean("peton", p.b[27]);
            e.putBoolean("petsteal", p.b[28]);
            e.putBoolean("petsound", p.b[29]);
            e.putBoolean("petphrases", p.b[30]);
            e.putBoolean("petnovideo", p.b[31]);
            e.putBoolean("petflip", p.b[32]);
            e.putBoolean("petlike", p.b[33]);
            e.putBoolean("matrixflicker", p.b[34]);
            e.putBoolean("touchpush", p.b[35]);
            e.putBoolean("hidepanellabels", p.b[36]);
            e.putBoolean("myavatartab", p.b[37]);
            e.putBoolean("searchplus", p.b[38]);
            e.putBoolean("snowbtn", p.b[39]);
            e.putBoolean("snowholdrestart", p.b[40]);
            e.putBoolean("haptics", p.b[41]);
            e.putBoolean("thundersound", p.b[42]);
            e.putBoolean("eraseburst", p.b[45]);
            e.putBoolean("petchasefinger", p.b[46]);
            e.putBoolean("pettaphearts", p.b[47]);
            e.putBoolean("autoweather", p.b[48]);
            e.putBoolean("pindraw", p.b[49]);
            e.putBoolean("weatheron", p.b[50]);
            // b[51] unused since 0.8.54 (profile-switch feature removed)
            e.apply();
        } catch (Throwable ignored) {
        }
    }

    static Preset find(ArrayList<Preset> list, String name) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).name.equals(name)) return list.get(i);
        }
        return null;
    }

    static void put(ArrayList<Preset> list, Preset preset) {
        Preset old = find(list, preset.name);
        if (old != null) {
            list.remove(old);
        }
        list.add(preset);
    }
}
