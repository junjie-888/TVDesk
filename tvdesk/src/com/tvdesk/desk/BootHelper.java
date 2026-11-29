package com.tvdesk.desk;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.util.List;

/** 开机拉起桌面的公共逻辑 */
public final class BootHelper {

    public static final String ACTION_RETRY = "com.tvdesk.desk.action.BOOT_RETRY";

    private BootHelper() {
    }

    public static void startHome(Context ctx) {
        try {
            // 已成为默认桌面时走 HomeEntryActivity，避免出现两个桌面任务栈
            Class<?> target = LauncherUtil.isDefaultHome(ctx)
                    ? HomeEntryActivity.class : HomeActivity.class;
            Intent home = new Intent(ctx, target);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            ctx.startActivity(home);
        } catch (Throwable ignored) {
            // 系统限制后台启动时静默失败
        }
    }

    /** 开机后延时重试：部分定制系统在开机瞬间会吞掉 Activity 启动 */
    public static void scheduleRetry(Context ctx, int seconds) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) {
                return;
            }
            Intent intent = new Intent(ctx, BootRetryReceiver.class);
            intent.setAction(ACTION_RETRY);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, seconds, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT);
            am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + seconds * 1000L, pi);
        } catch (Throwable ignored) {
        }
    }

    /** 当前前台应用包名，取不到返回 null */
    public static String topPackage(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) {
                return null;
            }
            List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(1);
            if (tasks == null || tasks.isEmpty() || tasks.get(0).topActivity == null) {
                return null;
            }
            return tasks.get(0).topActivity.getPackageName();
        } catch (Throwable t) {
            return null;
        }
    }

    /** 判断某个包名是不是「桌面」类应用（避免打断正在播放的视频） */
    public static boolean isLauncher(String pkg) {
        if (pkg == null) {
            return false;
        }
        String p = pkg.toLowerCase();
        return p.contains("launcher") || p.contains("home") || p.contains("tvhome") || p.contains("desk");
    }

    /** 仅当停留在桌面时才接管，保证不会把用户从播放中拽出来 */
    public static void startHomeIfOnLauncher(Context ctx) {
        String top = topPackage(ctx);
        if (top == null) {
            return;
        }
        if (top.equals(ctx.getPackageName())) {
            return;
        }
        if (isLauncher(top)) {
            startHome(ctx);
        }
    }

    static long now() {
        return SystemClock.uptimeMillis();
    }
}
