package com.tvdesk.desk;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 读取系统中所有带启动图标的应用 */
public final class AppRepository {

    private AppRepository() {
    }

    public static List<AppInfo> load(Context ctx) {
        return load(ctx, true);
    }

    /** includeHidden=false 时不读隐藏过滤，供「管理桌面图标」列出全部应用 */
    public static List<AppInfo> load(Context ctx, boolean applyHiddenFilter) {
        PackageManager pm = ctx.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved;
        try {
            resolved = pm.queryIntentActivities(main, 0);
        } catch (Throwable t) {
            resolved = new ArrayList<ResolveInfo>();
        }

        String self = ctx.getPackageName();
        Set<String> hidden = applyHiddenFilter ? Prefs.hiddenApps(ctx) : null;
        Map<String, AppInfo> unique = new LinkedHashMap<String, AppInfo>();

        for (int i = 0; i < resolved.size(); i++) {
            ResolveInfo ri = resolved.get(i);
            if (ri == null || ri.activityInfo == null) {
                continue;
            }
            String pkg = ri.activityInfo.packageName;
            if (pkg == null || pkg.equals(self) || unique.containsKey(pkg)) {
                continue;
            }
            if (hidden != null && hidden.contains(pkg)) {
                continue;
            }
            AppInfo info = new AppInfo();
            info.packageName = pkg;
            info.activityName = ri.activityInfo.name;
            CharSequence label = null;
            try {
                label = ri.loadLabel(pm);
            } catch (Throwable ignored) {
            }
            String text = label == null ? "" : label.toString().trim();
            info.label = text.length() == 0 ? pkg : text;
            try {
                info.icon = ri.loadIcon(pm);
            } catch (Throwable ignored) {
            }
            unique.put(pkg, info);
        }

        List<AppInfo> list = new ArrayList<AppInfo>(unique.values());
        final Collator collator = Collator.getInstance(Locale.CHINA);
        try {
            Collections.sort(list, new Comparator<AppInfo>() {
                @Override
                public int compare(AppInfo a, AppInfo b) {
                    return collator.compare(a.label, b.label);
                }
            });
        } catch (Throwable ignored) {
        }
        applyCustomOrder(ctx, list);
        return list;
    }

    /** 按用户自定义顺序重排：已排序的包按保存顺序，新出现的包按拼音追加在后 */
    private static void applyCustomOrder(Context ctx, List<AppInfo> list) {
        String order = Prefs.appOrder(ctx);
        if (order == null || order.length() == 0 || list.size() < 2) {
            return;
        }
        String[] pkgs = order.split(",");
        java.util.Map<String, Integer> index = new java.util.HashMap<String, Integer>();
        for (int i = 0; i < pkgs.length; i++) {
            String p = pkgs[i].trim();
            if (p.length() > 0 && !index.containsKey(p)) {
                index.put(p, i);
            }
        }
        if (index.isEmpty()) {
            return;
        }
        final java.util.Map<String, Integer> orderIndex = index;
        Collections.sort(list, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                Integer ia = orderIndex.get(a.packageName);
                Integer ib = orderIndex.get(b.packageName);
                if (ia == null && ib == null) {
                    return 0;
                }
                if (ia == null) {
                    return 1;
                }
                if (ib == null) {
                    return -1;
                }
                return ia < ib ? -1 : (ia == ib ? 0 : 1);
            }
        });
    }

    /** 把当前列表的包名顺序序列化，供长按「移动」后保存 */
    public static String serializeOrder(List<AppInfo> list) {
        StringBuilder sb = new StringBuilder();
        if (list != null) {
            for (AppInfo info : list) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(info.packageName);
            }
        }
        return sb.toString();
    }

    public static Intent launchIntent(AppInfo info) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setClassName(info.packageName, info.activityName);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return intent;
    }
}
