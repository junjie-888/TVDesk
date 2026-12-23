package com.tvdesk.desk;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 信号源（HDMI / AV / 电视）入口探测。
 *
 * 虽然 Android 5.0 起有 TvInputManager（API 21），但各电视厂商的切换入口
 * 仍各不相同，没法写死。所以这里用「运行时探测 + 打分排序」：
 *   1. 先试 Android TV 标准 action  com.android.tv.action.VIEW_INPUTS
 *   2. 再扫描所有启动项，按类名 / 包名 / 显示名里的关键词打分
 *   3. 最后补上几个常见厂商的固定入口（能解析才收）
 *
 * 探测到的每一条都是「能打开信号源界面的入口」，点进去由系统自己弹源列表。
 */
public final class SourceManager {

    /** Android TV 标准：打开输入源选择器 */
    private static final String ACTION_VIEW_INPUTS = "com.android.tv.action.VIEW_INPUTS";

    /** 强命中：基本只可能是信号源界面 */
    private static final String[] STRONG = {
            "tvsource", "tv_source", "sourceactivity", "source_activity",
            "inputsource", "input_source", "switchsource", "hdmiswitch",
            "tvinput", "tv_input", "sourceselect", "source_select"
    };

    /** 弱命中：可能沾边，需要再判断 */
    private static final String[] WEAK = {
            "source", "input", "hdmi", "signal",
            "信号源", "输入源", "信源", "切换信号", "输入选择", "外部输入"
    };

    /** 排除：这些肯定不是信号源 */
    private static final String[] BLACK = {
            "inputmethod", "input_method", "keyboard", "ime", "pinyin",
            "search", "browser", "camera", "record", "editor",
            "appstore", "market", "update", "upgrade"
    };

    /** 常见厂商的固定入口，能 resolve 才收 */
    private static final String[][] KNOWN = {
            // 小米电视
            {"com.xiaomi.mitv.tvhome", "com.xiaomi.mitv.tvhome.activity.TvSourceActivity"},
            {"com.xiaomi.mitv.tvhome", "com.xiaomi.mitv.tvhome.TvSourceActivity"},
            {"com.xiaomi.mitv.settings", "com.xiaomi.mitv.settings.tvsource.TvSourceActivity"},
            {"com.mitv.tvhome", "com.mitv.tvhome.activity.TvSourceActivity"},
            // TCL（注意固件里包名拼成了 sourcemananger，多一个 n）
            {"com.tcl.sourcemananger", "com.tcl.sourcemanager.MainActivity"},
            {"com.tcl.sourcemanager", "com.tcl.sourcemanager.MainActivity"},
            {"com.tcl.tv", "com.tcl.tv.source.SourceActivity"},
            {"com.tcl.settings", "com.tcl.settings.source.SourceActivity"},
            // 通用 / AOSP TV
            {"com.android.tv.settings", "com.android.tv.settings.inputs.InputsActivity"},
            {"com.android.tv", "com.android.tv.MainActivity"},
            {"com.android.tv", "com.android.tv.settings.MainSettings"},
            // 其它常见国产方案
            {"com.hisense.tv.settings", "com.hisense.tv.settings.TvSourceActivity"},
            {"com.skyworth.tv", "com.skyworth.tv.source.SourceActivity"},
            {"com.tcl.tv.settings", "com.tcl.tv.settings.TvSourceActivity"},
            {"com.changhong.tv", "com.changhong.tv.source.SourceActivity"}
    };

    private SourceManager() {
    }

    // ===================== 探测 =====================

    /** 探测所有可用的信号源入口，按可信度从高到低排序 */
    public static List<Entry> probe(Context ctx) {
        return probe(ctx, false);
    }

    /** 深度探测：额外扫描所有已安装应用的 Activity（能捞到没有图标的系统内部页） */
    public static List<Entry> probeDeep(Context ctx) {
        return probe(ctx, true);
    }

    private static List<Entry> probe(Context ctx, boolean deep) {
        List<Entry> out = new ArrayList<Entry>();
        PackageManager pm = ctx.getPackageManager();

        // 1. Android TV 标准 action
        try {
            Intent std = new Intent(ACTION_VIEW_INPUTS);
            ResolveInfo ri = pm.resolveActivity(std, 0);
            if (ri != null && ri.activityInfo != null) {
                std.setClassName(ri.activityInfo.packageName, ri.activityInfo.name);
                out.add(new Entry(
                        labelOf(pm, ri, ctx.getString(R.string.source_system_panel)),
                        ri.activityInfo.packageName, ri.activityInfo.name,
                        std, 1000, true));
            }
        } catch (Throwable ignored) {
        }

        // 2. 扫描启动项
        try {
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> all = pm.queryIntentActivities(main, 0);
            if (all != null) {
                for (ResolveInfo ri : all) {
                    if (ri.activityInfo == null) {
                        continue;
                    }
                    String pkg = ri.activityInfo.packageName;
                    String cls = ri.activityInfo.name;
                    String text = (pkg + " " + cls + " " + labelOf(pm, ri, "")).toLowerCase();
                    if (containsAny(text, BLACK)) {
                        continue;
                    }
                    int score = scoreOf(text);
                    if (score <= 0) {
                        continue;
                    }
                    if (isSame(out, pkg, cls)) {
                        continue;
                    }
                    Intent it = new Intent(Intent.ACTION_MAIN);
                    it.addCategory(Intent.CATEGORY_LAUNCHER);
                    it.setComponent(new ComponentName(pkg, cls));
                    it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    out.add(new Entry(labelOf(pm, ri, pkg), pkg, cls, it, score, false));
                }
            }
        } catch (Throwable ignored) {
        }

        // 3. 厂商固定入口
        for (String[] pair : KNOWN) {
            try {
                Intent it = new Intent(Intent.ACTION_MAIN);
                it.setComponent(new ComponentName(pair[0], pair[1]));
                it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (pm.resolveActivity(it, 0) == null) {
                    continue;
                }
                if (isSame(out, pair[0], pair[1])) {
                    continue;
                }
                out.add(new Entry(pair[0], pair[0], pair[1], it, 800, false));
            } catch (Throwable ignored) {
            }
        }

        // 4. 深度扫描：所有已安装应用的 Activity（含没有启动图标的系统内部页）
        if (deep) {
            try {
                List<PackageInfo> pkgs = pm.getInstalledPackages(PackageManager.GET_ACTIVITIES);
                if (pkgs != null) {
                    for (PackageInfo pi : pkgs) {
                        if (pi.activities == null) {
                            continue;
                        }
                        for (ActivityInfo ai : pi.activities) {
                            if (ai == null || !ai.exported) {
                                continue;
                            }
                            String text = (ai.packageName + " " + ai.name).toLowerCase();
                            if (containsAny(text, BLACK)) {
                                continue;
                            }
                            int score = scoreOf(text);
                            if (score <= 0) {
                                continue;
                            }
                            if (isSame(out, ai.packageName, ai.name)) {
                                continue;
                            }
                            Intent it = new Intent();
                            it.setComponent(new ComponentName(ai.packageName, ai.name));
                            it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            // 深度命中降一档，别盖过有图标的入口
                            out.add(new Entry(labelOfActivity(pm, ai, ai.packageName),
                                    ai.packageName, ai.name, it, score - 100, false));
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        Collections.sort(out, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return b.score - a.score;
            }
        });
        return out;
    }

    private static int scoreOf(String text) {
        for (String k : STRONG) {
            if (text.contains(k)) {
                return 600;
            }
        }
        for (String k : WEAK) {
            if (text.contains(k)) {
                // "input" 单独出现太宽，降一档
                return "input".equals(k) ? 200 : 400;
            }
        }
        return 0;
    }

    private static boolean containsAny(String text, String[] keys) {
        for (String k : keys) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSame(List<Entry> list, String pkg, String cls) {
        for (Entry e : list) {
            if (e.pkg.equals(pkg) && e.cls.equals(cls)) {
                return true;
            }
        }
        return false;
    }

    private static String labelOf(PackageManager pm, ResolveInfo ri, String fallback) {
        try {
            CharSequence cs = ri.loadLabel(pm);
            if (cs != null && cs.length() > 0) {
                return cs.toString();
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static String labelOfActivity(PackageManager pm, ActivityInfo ai, String fallback) {
        try {
            CharSequence cs = ai.loadLabel(pm);
            if (cs != null && cs.length() > 0) {
                return cs.toString();
            }
        } catch (Throwable ignored) {
        }
        // 没有标签就用类名最后一段，至少能看出是干什么的
        String name = ai.name;
        int dot = name.lastIndexOf('.');
        return dot >= 0 && dot < name.length() - 1 ? name.substring(dot + 1) : fallback;
    }

    // ===================== 启动 =====================

    /** 打开某个入口，成功返回 true */
    public static boolean open(Context ctx, Entry entry) {
        if (entry == null) {
            return false;
        }
        try {
            Intent it = new Intent(entry.intent);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(it);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 系统是否实现了 Android TV 标准信号源面板 */
    public static boolean hasSystemPanel(Context ctx) {
        try {
            return ctx.getPackageManager().resolveActivity(
                    new Intent(ACTION_VIEW_INPUTS), 0) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 当前设备是否能真正呼出「系统信源面板」：
     * 要么支持标准 VIEW_INPUTS，要么能解析到 TCL 的 ShowWindowService。
     * 两者都没有时（如小米电视2），该入口无效，界面上应隐藏，避免点了没反应。
     */
    public static boolean canOpenSystemPanel(Context ctx) {
        if (hasSystemPanel(ctx)) {
            return true;
        }
        try {
            PackageManager pm = ctx.getPackageManager();
            String[][] targets = {
                    {"com.tcl.sourcemananger", "com.tcl.insrc.ShowWindowService", "com.tcl.insrc.SHOW_WINDOW"},
                    {"com.tcl.sourcemanager", "com.tcl.insrc.ShowWindowService", "com.tcl.insrc.SHOW_WINDOW"}
            };
            for (String[] t : targets) {
                Intent it = new Intent(t[2]);
                it.setComponent(new ComponentName(t[0], t[1]));
                if (pm.resolveService(it, 0) != null) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 拉起固件自己的信源面板（TCL 已验证可用）。
     * 试遍已知的 TCL Service 入口，成功返回 true。
     */
    public static boolean openSourcePanel(Context ctx) {
        String[][] targets = {
                {"com.tcl.sourcemananger", "com.tcl.insrc.ShowWindowService", "com.tcl.insrc.SHOW_WINDOW"},
                {"com.tcl.sourcemanager", "com.tcl.insrc.ShowWindowService", "com.tcl.insrc.SHOW_WINDOW"}
        };
        for (String[] t : targets) {
            try {
                Intent it = new Intent(t[2]);
                it.setComponent(new ComponentName(t[0], t[1]));
                it.putExtra("show", true);
                if (ctx.startService(it) != null) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /** 打开系统信号源面板（标准 action），失败返回 false */
    public static boolean openSystemPanel(Context ctx) {
        try {
            Intent it = new Intent(ACTION_VIEW_INPUTS);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (ctx.getPackageManager().resolveActivity(it, 0) == null) {
                return false;
            }
            ctx.startActivity(it);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 数据类：一个可用的信号源入口 */
    public static final class Entry {
        public final String label;
        public final String pkg;
        public final String cls;
        public final Intent intent;
        public final int score;
        public final boolean standard;

        Entry(String label, String pkg, String cls, Intent intent, int score, boolean standard) {
            this.label = label;
            this.pkg = pkg;
            this.cls = cls;
            this.intent = intent;
            this.score = score;
            this.standard = standard;
        }

        public String id() {
            return pkg + "/" + cls;
        }
    }
}
