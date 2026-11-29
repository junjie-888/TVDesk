package com.tvdesk.desk;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 桌面键守护（无障碍服务）。
 *
 * 为什么需要它：
 * 部分固件（实测 TCL / Amlogic p34a5，Android 5.1）在安装时拒绝任何声明了
 * CATEGORY_HOME 的第三方应用，报 INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES，
 * 改用 activity-alias 声明同样被拒。也就是说本应用没法注册成系统桌面，
 * 按遥控器「桌面」键时固件一定会把 TCL 自己的桌面拉起来。
 *
 * 做法：监听窗口变化，发现前台变成了系统桌面（任何声明了 HOME 的应用），
 * 就把本应用拉回前台。要临时回到电视自带桌面，在设置里把「桌面键守护」关掉即可。
 */
public class HomeGuardService extends AccessibilityService {

    /** 桌面包名缓存（queryIntentActivities 结果，装/卸应用后会过期，靠 TTL 兜底） */
    private Set<String> homePackages;
    private long homePackagesAt;

    private static final long CACHE_TTL_MS = 60000L;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        dbg("service connected");
        try {
            AccessibilityServiceInfo info = getServiceInfo();
            if (info != null) {
                info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
                info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
                info.notificationTimeout = 80;
                setServiceInfo(info);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) {
            return;
        }
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        if (!Prefs.homeGuard(this)) {
            dbg("guard off");
            return;
        }
        CharSequence cs = event.getPackageName();
        if (cs == null) {
            return;
        }
        String pkg = cs.toString();
        if (pkg.length() == 0 || pkg.equals(getPackageName())) {
            return;
        }
        if (!isSystemHome(pkg)) {
            dbg("not home: " + pkg);
            return;
        }
        dbg("guard fired for " + pkg);
        bringBack();
    }

    /**
     * 把本应用拉回前台。
     * 默认：正在放定时音乐/视频就回对应播放页，其余情况回桌面。
     * 「守护始终回主页」开启后：无论当前在哪个页面，一律回桌面主页。
     */
    private void bringBack() {
        Class<?> target = BaseActivity.lastScreen;
        Class<?> cls;
        if (Prefs.guardHomeOnly(this)) {
            cls = HomeActivity.class;
        } else if (MusicPlayActivity.class.equals(target)) {
            cls = MusicPlayActivity.class;
        } else if (VideoPlayActivity.class.equals(target)) {
            cls = VideoPlayActivity.class;
        } else {
            cls = HomeActivity.class;
        }
        Intent intent = new Intent(this, cls);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            // 用 PendingIntent 发送，系统对无障碍服务发起的 PendingIntent 更"信任"，
            // 实测比直接 startActivity 快很多（TCL 上从 5 秒降到 1 秒内）。
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                    this, 0, intent, android.app.PendingIntent.FLAG_UPDATE_CURRENT);
            pi.send();
            dbg("bringBack -> " + intent.getComponent().getClassName());
        } catch (Throwable t) {
            dbg("bringBack fail " + t);
            try {
                startActivity(intent);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 调试日志：写到 sdcard 根目录，方便用 adb 拉出来看 */
    private void dbg(String msg) {
        try {
            java.io.File f = new java.io.File("/sdcard/tvdesk_guard.log");
            if (f.length() > 64 * 1024) {
                f.delete();
            }
            java.io.FileWriter w = new java.io.FileWriter(f, true);
            w.write(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                    .format(new java.util.Date()) + " " + msg + "\n");
            w.close();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onInterrupt() {
    }

    /** pkg 是否是系统里声明了 HOME 的桌面应用 */
    private boolean isSystemHome(String pkg) {
        long now = SystemClock.uptimeMillis();
        if (homePackages == null || now - homePackagesAt > CACHE_TTL_MS) {
            homePackages = queryHomePackages();
            homePackagesAt = now;
        }
        return homePackages.contains(pkg);
    }

    private Set<String> queryHomePackages() {
        Set<String> result = new HashSet<String>();
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> list = getPackageManager().queryIntentActivities(intent, 0);
            if (list != null) {
                for (ResolveInfo info : list) {
                    if (info.activityInfo != null && info.activityInfo.packageName != null) {
                        result.add(info.activityInfo.packageName);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return result;
    }
}
