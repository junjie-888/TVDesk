package com.tvdesk.desk;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** 轻量配置存储 */
public final class Prefs {

    private static final String NAME = "tvdesk_prefs";

    public static final String KEY_BOOT = "boot_autostart";
    public static final String KEY_SS_ENABLED = "ss_enabled";
    public static final String KEY_SS_TIMEOUT = "ss_timeout_min";
    public static final String KEY_SHOW_SECONDS = "show_seconds";
    public static final String KEY_SHOW_LUNAR = "show_lunar";
    public static final String KEY_LAST_SOURCE = "last_source";
    public static final String KEY_TIME_SOURCE = "time_source";
    /** 桌面键守护（无障碍服务）开关 */
    public static final String KEY_HOME_GUARD = "home_guard";
    /** 守护触发时是否始终回主页（否则回当前播放页） */
    public static final String KEY_GUARD_HOME_ONLY = "guard_home_only";
    /** 桌面上被隐藏的应用包名集合 */
    public static final String KEY_HIDDEN_APPS = "hidden_apps";
    /** 桌面图标自定义顺序（逗号分隔的包名，配置备份自动覆盖） */
    public static final String KEY_APP_ORDER = "app_order";

    public static final String KEY_MUSIC_ENABLED = "music_enabled";
    /** 第 0 组沿用老键名，老用户升级后配置自动延续 */
    public static final String KEY_MUSIC_HOUR = "music_hour";
    public static final String KEY_MUSIC_MINUTE = "music_minute";
    public static final String KEY_MUSIC_DURATION = "music_duration_min";
    public static final String KEY_MUSIC_PATH = "music_path";
    public static final String KEY_MUSIC_TITLE = "music_title";
    /** 定时组数 */
    public static final String KEY_MUSIC_COUNT = "music_count";

    /** 最多几组定时 */
    public static final int MAX_GROUPS = 5;

    /** 可选的屏保等待时间（分钟） */
    public static final int[] TIMEOUTS = {1, 3, 5, 10, 20, 30};

    /** 可选的定时音乐播放时长（分钟） */
    public static final int[] MUSIC_DURATIONS = {1, 3, 5, 10, 15, 30, 60};

    private Prefs() {
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    /** 统一落盘入口：先 commit 到 SharedPreferences，再镜像一份到本地备份文件 */
    private static void persist(Context ctx, SharedPreferences.Editor editor) {
        editor.commit();
        ConfigBackup.backup(ctx);
    }

    public static boolean bootAutostart(Context ctx) {
        return sp(ctx).getBoolean(KEY_BOOT, true);
    }

    public static void setBootAutostart(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_BOOT, value));
    }

    public static boolean screensaverEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_SS_ENABLED, true);
    }

    public static void setScreensaverEnabled(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_SS_ENABLED, value));
    }

    public static int timeoutMinutes(Context ctx) {
        return sp(ctx).getInt(KEY_SS_TIMEOUT, 3);
    }

    public static void setTimeoutMinutes(Context ctx, int minutes) {
        persist(ctx, sp(ctx).edit().putInt(KEY_SS_TIMEOUT, minutes));
    }

    public static boolean showSeconds(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_SECONDS, true);
    }

    public static void setShowSeconds(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_SHOW_SECONDS, value));
    }

    /** 是否显示农历 */
    public static boolean showLunar(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_LUNAR, true);
    }

    public static void setShowLunar(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_SHOW_LUNAR, value));
    }

    /** 时间来源：0=系统时间 1=网络时间 2=自定义时间 */
    public static int timeSource(Context ctx) {
        return sp(ctx).getInt(KEY_TIME_SOURCE, 0);
    }

    public static void setTimeSource(Context ctx, int value) {
        persist(ctx, sp(ctx).edit().putInt(KEY_TIME_SOURCE, value));
    }

    public static int nextTimeSource(int current) {
        return (current + 1) % 3;
    }

    /** 桌面键守护：开启后，按遥控器「桌面」键被系统桌面接走时自动拉回本应用 */
    public static boolean homeGuard(Context ctx) {
        return sp(ctx).getBoolean(KEY_HOME_GUARD, true);
    }

    public static void setHomeGuard(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_HOME_GUARD, value));
    }

    /** 守护始终回主页：开启后守护触发时一律回桌面，不回播放页 */
    public static boolean guardHomeOnly(Context ctx) {
        return sp(ctx).getBoolean(KEY_GUARD_HOME_ONLY, false);
    }

    public static void setGuardHomeOnly(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_GUARD_HOME_ONLY, value));
    }

    /** 某个应用包名是否被隐藏 */
    public static boolean isAppHidden(Context ctx, String pkg) {
        if (pkg == null || pkg.length() == 0) {
            return false;
        }
        try {
            Set<String> set = sp(ctx).getStringSet(KEY_HIDDEN_APPS, null);
            return set != null && set.contains(pkg);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 设置/取消隐藏某个应用；默认不在集合里即显示 */
    public static void setAppHidden(Context ctx, String pkg, boolean hidden) {
        if (pkg == null || pkg.length() == 0) {
            return;
        }
        try {
            Set<String> cur = sp(ctx).getStringSet(KEY_HIDDEN_APPS, null);
            Set<String> next = new HashSet<String>();
            if (cur != null) {
                next.addAll(cur);
            }
            if (hidden) {
                next.add(pkg);
            } else {
                next.remove(pkg);
            }
            persist(ctx, sp(ctx).edit().putStringSet(KEY_HIDDEN_APPS, next));
        } catch (Throwable ignored) {
        }
    }

    /** 当前隐藏的所有包名 */
    public static Set<String> hiddenApps(Context ctx) {
        Set<String> result = new HashSet<String>();
        try {
            Set<String> set = sp(ctx).getStringSet(KEY_HIDDEN_APPS, null);
            if (set != null) {
                result.addAll(set);
            }
        } catch (Throwable ignored) {
        }
        return result;
    }

    /** 自定义图标顺序：逗号分隔的包名列表，空表示按拼音默认排序 */
    public static String appOrder(Context ctx) {
        String v = sp(ctx).getString(KEY_APP_ORDER, "");
        return v == null ? "" : v;
    }

    public static void setAppOrder(Context ctx, String order) {
        persist(ctx, sp(ctx).edit().putString(KEY_APP_ORDER, order == null ? "" : order));
    }

    /** 上次用过的信号源入口 id（pkg/cls） */
    public static String lastSource(Context ctx) {
        return sp(ctx).getString(KEY_LAST_SOURCE, "");
    }

    public static void setLastSource(Context ctx, String id) {
        persist(ctx, sp(ctx).edit().putString(KEY_LAST_SOURCE, id == null ? "" : id));
    }

    public static int nextTimeout(int current) {        for (int i = 0; i < TIMEOUTS.length; i++) {
            if (TIMEOUTS[i] == current) {
                return TIMEOUTS[(i + 1) % TIMEOUTS.length];
            }
        }
        return TIMEOUTS[0];
    }

    // ===================== 定时播放音乐 =====================

    /** 组下标越界时夹回合法范围 */
    public static int clampGroup(int group) {
        if (group < 0) {
            return 0;
        }
        return group >= MAX_GROUPS ? MAX_GROUPS - 1 : group;
    }

    private static String groupKey(String base, int group) {
        return group <= 0 ? base : base + "_" + group;
    }

    public static boolean musicEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_MUSIC_ENABLED, false);
    }

    public static void setMusicEnabled(Context ctx, boolean value) {
        persist(ctx, sp(ctx).edit().putBoolean(KEY_MUSIC_ENABLED, value));
    }

    /** 当前启用的定时组数（1 ~ MAX_GROUPS） */
    public static int musicCount(Context ctx) {
        int v = sp(ctx).getInt(KEY_MUSIC_COUNT, 1);
        if (v < 1) {
            return 1;
        }
        return v > MAX_GROUPS ? MAX_GROUPS : v;
    }

    public static void setMusicCount(Context ctx, int value) {
        int v = value < 1 ? 1 : (value > MAX_GROUPS ? MAX_GROUPS : value);
        persist(ctx, sp(ctx).edit().putInt(KEY_MUSIC_COUNT, v));
    }

    public static int musicHour(Context ctx, int group) {
        return sp(ctx).getInt(groupKey(KEY_MUSIC_HOUR, clampGroup(group)), 7);
    }

    public static void setMusicHour(Context ctx, int group, int value) {
        persist(ctx, sp(ctx).edit().putInt(groupKey(KEY_MUSIC_HOUR, clampGroup(group)), wrap(value, 24)));
    }

    public static int musicMinute(Context ctx, int group) {
        return sp(ctx).getInt(groupKey(KEY_MUSIC_MINUTE, clampGroup(group)), 0);
    }

    public static void setMusicMinute(Context ctx, int group, int value) {
        persist(ctx, sp(ctx).edit().putInt(groupKey(KEY_MUSIC_MINUTE, clampGroup(group)), wrap(value, 60)));
    }

    public static int musicDuration(Context ctx) {
        return sp(ctx).getInt(KEY_MUSIC_DURATION, 10);
    }

    public static void setMusicDuration(Context ctx, int value) {
        persist(ctx, sp(ctx).edit().putInt(KEY_MUSIC_DURATION, value));
    }

    public static int nextMusicDuration(int current) {
        for (int i = 0; i < MUSIC_DURATIONS.length; i++) {
            if (MUSIC_DURATIONS[i] == current) {
                return MUSIC_DURATIONS[(i + 1) % MUSIC_DURATIONS.length];
            }
        }
        return MUSIC_DURATIONS[0];
    }

    public static String musicPath(Context ctx, int group) {
        String v = sp(ctx).getString(groupKey(KEY_MUSIC_PATH, clampGroup(group)), "");
        return v == null ? "" : v;
    }

    public static void setMusicPath(Context ctx, int group, String path) {
        persist(ctx, sp(ctx).edit().putString(groupKey(KEY_MUSIC_PATH, clampGroup(group)),
                path == null ? "" : path));
    }

    public static String musicTitle(Context ctx, int group) {
        String v = sp(ctx).getString(groupKey(KEY_MUSIC_TITLE, clampGroup(group)), "");
        return v == null ? "" : v;
    }

    public static void setMusicTitle(Context ctx, int group, String title) {
        persist(ctx, sp(ctx).edit().putString(groupKey(KEY_MUSIC_TITLE, clampGroup(group)),
                title == null ? "" : title));
    }

    /** 某一组是否已选好音乐 */
    public static boolean groupReady(Context ctx, int group) {
        return musicPath(ctx, group).length() > 0;
    }

    /** 清空某一组的音乐（用于把内置曲目换回未选择） */
    public static void clearGroupMusic(Context ctx, int group) {
        persist(ctx, sp(ctx).edit()
                .putString(groupKey(KEY_MUSIC_PATH, clampGroup(group)), "")
                .putString(groupKey(KEY_MUSIC_TITLE, clampGroup(group)), "")
                );
    }

    /** 上次自动检查更新的时间戳（毫秒） */
    public static final String KEY_UPDATE_LAST_CHECK = "update_last_check";

    /** 上次自动检查更新的时间（0 表示从未检查） */
    public static long lastUpdateCheck(Context ctx) {
        return sp(ctx).getLong(KEY_UPDATE_LAST_CHECK, 0L);
    }

    public static void setLastUpdateCheck(Context ctx, long time) {
        sp(ctx).edit().putLong(KEY_UPDATE_LAST_CHECK, time).commit();
    }

    /** 循环取值（用于时/分调整） */
    public static int wrap(int value, int mod) {
        int v = value % mod;
        return v < 0 ? v + mod : v;
    }
}
