package com.tvdesk.desk;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import java.util.List;

/** 桌面相关的小工具 */
public final class LauncherUtil {

    private LauncherUtil() {
    }

    /**
     * 本应用是否声明了 HOME 入口。
     * 只有声明了，系统「主屏幕切换列表」里才会出现本应用。
     */
    public static boolean hasHomeEntry(Context ctx) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> list = ctx.getPackageManager().queryIntentActivities(intent, 0);
            if (list != null) {
                for (ResolveInfo info : list) {
                    if (info.activityInfo != null
                            && ctx.getPackageName().equals(info.activityInfo.packageName)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 当前系统默认桌面是不是本应用 */
    public static boolean isDefaultHome(Context ctx) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo info = ctx.getPackageManager()
                    .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null
                    && ctx.getPackageName().equals(info.activityInfo.packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 系统里可切换的桌面数量（含本应用） */
    public static int homeCount(Context ctx) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> list = ctx.getPackageManager().queryIntentActivities(intent, 0);
            return list == null ? 0 : list.size();
        } catch (Throwable t) {
            return 0;
        }
    }

    /**
     * 打开系统的「主屏幕 / 默认桌面」选择界面。
     * 国产电视的入口各不相同，这里按优先级逐个尝试，最后回退到 HOME 选择器。
     */
    public static void openDefaultHomePicker(Context ctx) {
        if (!hasHomeEntry(ctx)) {
            Toast.makeText(ctx, R.string.home_entry_missing, Toast.LENGTH_LONG).show();
            return;
        }

        // 1) 标准入口（Android 5.0+）
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                ctx.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (Throwable ignored) {
            }
        }

        // 2) 扫一遍设置类应用里名字带 home / launcher / desktop 的页面
        if (openSettingsHomePage(ctx)) {
            return;
        }

        // 3) 回退：HOME 选择器（未设默认桌面时会弹出列表）
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
            Toast.makeText(ctx, R.string.default_home_tip, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(ctx, R.string.no_home_picker, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * 桌面键守护（无障碍服务）是否已被系统启用。
     * 有些电视固件没有辅助功能设置页，只能靠安装脚本用 adb 写入。
     */
    public static boolean isAccessibilityEnabled(Context ctx) {
        try {
            String enabled = Settings.Secure.getString(ctx.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null || enabled.length() == 0) {
                return false;
            }
            String me = ctx.getPackageName() + "/" + HomeGuardService.class.getName();
            String shortName = ctx.getPackageName() + "/.HomeGuardService";
            return enabled.contains(me) || enabled.contains(shortName);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 打开系统辅助功能设置页；这台电视没有这个页面时返回 false */
    public static boolean openAccessibilitySettings(Context ctx) {
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 在设置类应用里查找「主屏幕」页面并打开 */
    private static boolean openSettingsHomePage(Context ctx) {        try {
            PackageManager pm = ctx.getPackageManager();
            Intent probe = new Intent(Intent.ACTION_MAIN);
            probe.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> apps = pm.queryIntentActivities(probe, 0);
            if (apps == null) {
                return false;
            }
            for (ResolveInfo app : apps) {
                if (app.activityInfo == null) {
                    continue;
                }
                String pkg = app.activityInfo.packageName;
                if (pkg.equals(ctx.getPackageName())) {
                    continue;
                }
                String lowerPkg = pkg.toLowerCase();
                if (!lowerPkg.contains("settings") && !lowerPkg.contains("tcl")) {
                    continue;
                }
                Intent all = new Intent();
                all.setPackage(pkg);
                all.setAction(Intent.ACTION_MAIN);
                List<ResolveInfo> acts = pm.queryIntentActivities(all, 0);
                if (acts == null) {
                    continue;
                }
                for (ResolveInfo act : acts) {
                    if (act.activityInfo == null) {
                        continue;
                    }
                    String cls = act.activityInfo.name;
                    String lower = cls.toLowerCase();
                    if (lower.contains("home") || lower.contains("launcher")
                            || lower.contains("desktop") || lower.contains("homescreen")) {
                        try {
                            Intent it = new Intent();
                            it.setComponent(new ComponentName(pkg, cls));
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            ctx.startActivity(it);
                            return true;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
