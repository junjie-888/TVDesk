package com.tvdesk.desk;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.util.Calendar;

/**
 * 定时音乐调度：用 AlarmManager 每天在设定时刻唤醒。
 * 时间基准走 TimeSource（系统/网络/自定义都一致），换算成真实系统时间后设置闹钟。
 *
 * 支持多组：每组一个独立的 PendingIntent（靠 requestCode 区分），互不影响。
 */
public final class MusicScheduler {

    public static final String ACTION_ALARM = "com.tvdesk.desk.action.MUSIC_ALARM";

    /** 闹钟意图里带上组下标 */
    public static final String EXTRA_GROUP = "group";

    private static final int REQUEST_BASE = 20261024;
    private static final String TAG = "TVDesk";

    private MusicScheduler() {
    }

    /** 某一组是否具备播放条件：总开关打开 + 该组已选音乐 */
    public static boolean ready(Context ctx, int group) {
        return Prefs.musicEnabled(ctx) && Prefs.groupReady(ctx, group);
    }

    /**
     * 某一组下一次触发的时间戳（真实系统时间）。
     * 若今天该时刻已过，则顺延到明天。
     */
    public static long nextTrigger(Context ctx, int group) {
        long nowShown = TimeSource.now(ctx);
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowShown);

        Calendar target = (Calendar) now.clone();
        target.set(Calendar.HOUR_OF_DAY, Prefs.musicHour(ctx, group));
        target.set(Calendar.MINUTE, Prefs.musicMinute(ctx, group));
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);
        // 留 2 秒余量，避免闹钟刚触发就重排到同一时刻导致连播
        if (target.getTimeInMillis() <= nowShown + 2000L) {
            target.add(Calendar.DAY_OF_MONTH, 1);
        }
        long delta = target.getTimeInMillis() - nowShown;
        return System.currentTimeMillis() + delta;
    }

    /** 重新安排全部组的闹钟（设置变化、开机、播放结束后都要调用） */
    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        // 先把所有组取消掉，再按当前配置重排，避免减组后残留旧闹钟
        for (int i = 0; i < Prefs.MAX_GROUPS; i++) {
            try {
                am.cancel(pendingIntent(ctx, i));
            } catch (Throwable ignored) {
            }
        }
        int count = Prefs.musicCount(ctx);
        for (int i = 0; i < count; i++) {
            if (!ready(ctx, i)) {
                continue;
            }
            setOne(am, ctx, i);
        }
    }

    /** 只重排某一组（闹钟触发后调用，不影响其他组） */
    public static void scheduleGroup(Context ctx, int group) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null || !ready(ctx, group)) {
            return;
        }
        setOne(am, ctx, group);
    }

    private static void setOne(AlarmManager am, Context ctx, int group) {
        PendingIntent pi = pendingIntent(ctx, group);
        try {
            am.cancel(pi);
        } catch (Throwable ignored) {
        }
        long at = nextTrigger(ctx, group);
        try {
            if (Build.VERSION.SDK_INT >= 19) {
                am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            }
            Log.i(TAG, "music alarm group " + group + " at " + at);
        } catch (Throwable t) {
            // 部分电视固件限制精确闹钟，退回普通闹钟
            try {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 取消全部组的闹钟 */
    public static void cancel(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        for (int i = 0; i < Prefs.MAX_GROUPS; i++) {
            try {
                am.cancel(pendingIntent(ctx, i));
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * 每组的 PendingIntent 靠 requestCode 区分。
     * 注意：extras 不参与 PendingIntent 的身份判断，所以必须用不同的 requestCode，
     * 否则多组会互相覆盖，最后只剩一个闹钟。
     */
    private static PendingIntent pendingIntent(Context ctx, int group) {
        Intent intent = new Intent(ctx, MusicAlarmReceiver.class);
        intent.setAction(ACTION_ALARM);
        intent.putExtra(EXTRA_GROUP, group);
        return PendingIntent.getBroadcast(ctx, REQUEST_BASE + group, intent,
                PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
