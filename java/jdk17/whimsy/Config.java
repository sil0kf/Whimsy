package jdk17.whimsy;

/** Everything the settings screen can change, in one place both sides read. */
final class Config {
    int shape = 1;      // 0 точки, 1 снежинки, 2 звёзды, 3 ромбы, 4 искры, 5 микс, 6 сердечки, 7 листья, 8 пузырьки
    int mode = 0;       // weather type choice: 0 снег, 1 дождь, 2 гроза, 3 туман, 4 аврора, 5 дроны, 6 матрица, 7 листья, 8 светлячки, 9 радужные звёзды, 10 звёздный дождь
    boolean weatherOn = true; // мастер-выключатель фоновой погоды (бёрсты/петы/фильтры не трогает)
    int activeMode = 0;   // == mode (kept for SnowView rendering paths)
    int density = 85;   // частиц
    int alpha = 50;     // непрозрачность, проценты
    int mainSize = 100; // размер основного снега и дождя, проценты
    int wind = 100;     // сила бокового ветра, проценты
    int weatherSpeed = 100; // скорость падения погоды (снег/дождь/гроза/листья/звёзды), проценты
    boolean hideCreate = false; // прятать центральную кнопку + на панели вкладок
    boolean searchPlus = false; // маленький плюс под поиском при скрытой кнопке создания
    boolean snowOn = false;       // снежинка под глазом на экране
    int snowAction = 1;           // действие снежинки: 0 ничего, 1 только погоду, 2 все частицы
    boolean snowHoldRestart = false; // удержание снежинки перезапускает TikTok
    boolean hideShop = false;   // прятать вкладку Shop сверху
    boolean hideTako = false;   // прятать кнопку TikTok AI справа внизу
    boolean renameTabs = false;     // переименовать вкладки панели и Following/For You (прикол)
    boolean hidePanelLabels = false; // скрыть подписи вкладок нижней панели (только иконки)
    boolean myAvatarTab = false;        // заменять иконку вкладки Profile своей аватаркой
    String[] tabNames = {"Homebase", "Besties", "Letters", "Me", "My peeps", "For Youuu"}; // свои имена вкладок (load() заполняет из prefs tabname0..5)
    boolean tapSound = false;    // синтезированный хлопок при нажатии
    boolean likeSound = false;   // звонок при лайке (двойной тап / сердечко)
    boolean swipeSound = false;  // шелест при вертикальном свайпе
    int soundVolume = 70;        // громкость звуков, проценты
    int tapSoundChoice = 0;      // индекс звука нажатия: 0..2 встроенные, 3+ свои файлы из папки sounds/
    int likeSoundChoice = 1;     // индекс звука лайка
    int swipeSoundChoice = 2;    // индекс звука свайпа
    boolean hideInboxBadge = false; // прятать бейдж с числом сообщений на Inbox
    boolean hideTopTabs = false;    // прятать вкладки Following/For You в верхней полосе
    boolean hideFriends = false;    // прятать вкладку Friends (Music) на нижней панели
    boolean shakeShatter = false;   // тряска телефона: рассыпать интерфейс (Rubble мода), ещё тряска — вернуть
    int shakeForce = 265;           // порог тряски, проценты от g (265 ≈ 2.6g)
    boolean transparentComments = false; // прозрачная панель комментариев (альфа её фона)
    boolean keepVideoFull = false;       // не сжимать и не двигать видео при открытых комментариях
    int commentsAlpha = 60;         // непрозрачность панели комментариев, проценты
    int quickButton = 0;            // 0 выкл, 1 ссылка на видео, 2 рассыпать интерфейс, 3 тест взрыва
    boolean typingBurst = false;    // частицы при вводе текста (каждая новая буква)
    boolean eraseBurst = false;   // бёрст у каретки при стирании символов (текст уменьшился)
    int typingEffect = 0;           // эффект печати: как burstEffect (0 частицы, 1 молнии, 2 туман, 3 кольцо, 4 взрыв)
    int typingSize = 100;           // размер частиц печати, проценты
    int typingSpeed = 100;          // скорость частиц печати, проценты
    int typingCount = 6;            // частиц на букву
    int typingColour = 0;           // отдельный цвет печати: как colour
    String emoji = "❄";            // символ для формы Emoji (снег/дождь/взрыв)
    int lookInterval = 700;         // мс между проверками, что видео на экране
    int colour = 0;     // 0 белый, 1 голубой, 2 розовый, 3 золотой, 4 зелёный, 5 акцент, 6 случайный, 7 радуга
    boolean burst = true;
    boolean burstTap = true;
    boolean burstTrail = true;
    boolean burstAnywhere = false;
    int burstShape = 1;    // форма частиц взрыва: как shape
    int burstColour = 0;   // отдельный цвет взрыва: как colour
    int burstCount = 26;   // частиц при нажатии
    int burstSize = 100;   // размер частиц взрыва, проценты
    int burstSpeed = 100;  // скорость частиц взрыва, проценты
    int burstAlpha = 100;  // прозрачность частиц взрыва, проценты
    int burstBehaviour = 0; // 0 вниз, 1 распыление, 2 гироскоп
    int burstForce = 100;      // сила разлёта частиц tap-взрыва, проценты
    int burstEffect = 0;       // 0 частицы, 1 молнии, 2 туман
    boolean pinDraw = false;   // dot-line штрихи закрепляются до двойного тапа (эффект 5)
    int burstGravity = 100;    // гравитация бёрстов/осколков/углей, проценты от 900 dp/s²
    boolean twinkle = false;
    int twinkleColour = 5;  // акцент по умолчанию, как colour (0..7)
    int rainShape = 0;      // форма дождя: 0 полоски, 1 капли, 2 звёзды, 3 сердечки, 4 снежинки (видна при mode 1/2)
    int droneShape = 0;     // форма дрона: 0 обычный, 1 Шохед, 2 с боеприпасом, 3 бочка (видна при mode==5)
    boolean droneShootdown = false; // сбивание дронов тапом/свайпом (только Взрыв + Дроны + Шохед/Движухалёт)
    int droneCount = 7;         // одновременных дронов (1..7)
    boolean unfollowBtn = false;      // кнопка минус над аватаркой: прямая отписка без открытия профиля
    int unfollowInterval = 700;       // мс между проверками статуса подписки автора
    int videoFilter = 0;              // 0 выкл, 1 помехи, 2 ЭЛТ, 3 VHS (оверлей-симуляция поверх кадра)
    int videoFilterStrength = 100;    // сила видеофильтра, проценты
    boolean petOn = false;            // питомец Тилкайо: сервал, лазающий по интерфейсу
    boolean petSteal = false;         // питомец иногда утаскивает кнопку интерфейса
    boolean petSound = false;         // мяукать при появлении и краже (meow.ogg)
    int petSpeed = 100;               // скорость питомца, проценты
    int petSize = 100;                // размер питомца, проценты
    int petSkin = 0;                  // индекс скина в PetBank/L10n.PETSKINS
    boolean petPhrases = false;       // речевые облачка с фразами
    boolean petNoVideo = false;       // не залазить на кадр видео
    boolean petFlip = false;          // иногда сам листает видео дальше
    boolean petLike = false;          // иногда сам ставит лайк
    boolean petChaseFinger = false;   // питомец бежит за пальцем во время драга
    boolean petTapHearts = false;     // 3 тапа по питомцу — сердечки и мяу
    int petCount = 1;                 // сколько питомцев одновременно (1..5)
    int petStealInterval = 15;        // сек между кражами (номинал)
    int petSpawnChoice = 0;           // выбор звука спавна: 0 выкл, 1+ = playChoice(idx-1)
    int petStealChoice = 0;           // выбор звука кражи
    int petTapChoice = 0;             // выбор звука нажатия на питомца
    boolean showSounds = false;       // категория Sounds видна в листе (включается в служебном диалоге)
    boolean showVideoFilters = false; // то же для Video filters
    boolean showTilkayo = false;      // то же для Tilkayo
    boolean showQuickButton = false;  // то же для категории Quick button
    boolean devMode = false;          // dev-режим: командный файл в whimsy_dev (включается в служебном диалоге)
    boolean showDebugLogs = false;    // секретная категория Screen logs видна в листе (служебный диалог)
    boolean showAllSettings = false;  // debug toggle: show every conditionally-hidden row (0.8.42)
    boolean companionApi = false;     // local socket API for the companion app (0.8.55)
    boolean screenLogOn = false;      // показывать журнал поверх экрана
    int screenLogLevel = 0;           // 0 полный, 1 ошибки, 2 предупреждения, 3 ошибки+предупреждения
    int screenLogPos = 0;             // 0 снизу вверх, 1 сверху вниз
    int screenLogLines = 8;           // строк на экране (3..20)
    int matrixColour = 0;             // 0 зелёный, 1 янтарь, 2 циан, 3 маджента, 4 белый, 5 радуга
    int matrixSize = 100;             // размер глифа матрицы, проценты
    int matrixSpeed = 100;            // скорость падения, проценты
    int matrixDensity = 100;          // плотность колонок, проценты
    boolean matrixFlicker = false;    // глифы меняются на лету
    int rainDir = 0;                  // направление дождя: 0 вниз, 1 вверх, 2 вправо, 3 влево, 4 ↘, 5 ↙
    int lightningColour = 1; // цвет грозовых молний (виден при mode==2)
    int boltFreq = 100;        // частота молний в грозу, проценты (100 = интервал 1.1-3.5 c)
    boolean gusts = false;   // порывы ветра (модуляция силы ветра по времени)
    boolean stormFlash = true; // вспышка при грозовой молнии (видна при mode==2)
    boolean thunderSound = false; // раскат грома через паузу после молнии (видна при mode==2)
    int thunderVolume = 70;       // громкость грома, проценты (отдельно от общей громкости)
    int trailCount = 4;      // частиц/пуффов за шаг следа пальца
    int trailSpacing = 14;   // шаг следа пальца, dp
    int langPref = 0;      // 0 авто, 1 русский, 2 английский, 3 украинский
    int fpsChoice = 0;     // 0 полная скорость, 1 = 30 fps, 2 = 15 fps (пропуск кадров по vsync)
    int burstFpsChoice = 0;  // Tap particles cadence, same scale (0.8.52)
    int typingFpsChoice = 0; // Typing particles cadence, same scale (0.8.52)
    boolean saverFreeze = true; // в энергосбережении не перерисовывать последний кадр
    boolean tiltWind = false;   // наклон телефона добавляет боковой ветер
    boolean touchPush = false;  // палец отталкивает частицы погоды (снег/дождь/туман)
    boolean haptics = false;  // короткая вибрация при взрыве частиц и лайке
    boolean autoWeather = false;  // ночью (22:00-06:00) активен ночной режим вместо выбранного
    int nightWeather = 4;         // ночной режим при autoWeather (4 aurora)
    int fogDensity = 100;         // видимых клубов погодного тумана, проценты от 26
    int fogOpacity = 100;         // прозрачность погодного тумана, проценты
    int auroraSpeed = 100;        // скорость лент авроры, проценты
    boolean overVideo = false;  // рисовать основные частицы также поверх самого видео

    int effectiveLang() {
        if (langPref == 1) return L10n.RU;
        if (langPref == 2) return L10n.EN;
        if (langPref == 3) return L10n.UK;
        return L10n.deviceLang();
    }

    int accent = 0xFFFFFFFF;

    int colourValue() {
        return valueFor(colour);
    }

    int burstColourValue() {
        return valueFor(burstColour);
    }

    int paletteValue(int index) {
        return valueFor(index);
    }

    private int valueFor(int choice) {
        switch (choice) {
            case 1: return 0xFFA8D8FF; // голубой
            case 2: return 0xFFFF9CCE; // розовый
            case 3: return 0xFFFFD24A; // золотой
            case 4: return 0xFF9BF0A0; // зелёный
            case 5: return accent;     // акцент темы
            case 8: return accent;     // акцент-микс: база та же, оттенки даёт accentVariant
            default: return 0xFFFFFFFF;
        }
    }

    private int[] accentPaletteCache;
    private int accentPaletteBase = Integer.MIN_VALUE;

    /** Six harmonious variants of the theme accent (hue neighbours), for colour choice 8. */
    int accentVariant(int index) {
        if (accentPaletteCache == null || accentPaletteBase != accent) {
            accentPaletteBase = accent;
            accentPaletteCache = buildAccentPalette(accent);
        }
        int i = index % accentPaletteCache.length;
        if (i < 0) i += accentPaletteCache.length;
        return accentPaletteCache[i];
    }

    private static int[] buildAccentPalette(int base) {
        float[] hsv = new float[3];
        android.graphics.Color.RGBToHSV(
                (base >> 16) & 0xFF, (base >> 8) & 0xFF, base & 0xFF, hsv);
        if (hsv[1] < 0.15f) hsv[1] = 0.15f; // серый акцент не должен умирать
        if (hsv[2] < 0.55f) hsv[2] = 0.55f;
        float h = hsv[0];
        float s = hsv[1];
        float v = hsv[2];
        return new int[]{
                android.graphics.Color.HSVToColor(new float[]{h, s, clamp01(v)}),
                android.graphics.Color.HSVToColor(new float[]{normHue(h + 24f), s, clamp01(v)}),
                android.graphics.Color.HSVToColor(new float[]{normHue(h - 24f), s, clamp01(v * 0.9f)}),
                android.graphics.Color.HSVToColor(new float[]{normHue(h + 48f), s, 1f}),
                android.graphics.Color.HSVToColor(new float[]{normHue(h - 48f), s * 0.55f, 1f}),
                android.graphics.Color.HSVToColor(new float[]{h, s * 0.45f, 1f}),
        };
    }

    private static float clamp01(float f) {
        return f < 0f ? 0f : f > 1f ? 1f : f;
    }

    private static float normHue(float h) {
        h %= 360f;
        return h < 0f ? h + 360f : h;
    }
}
