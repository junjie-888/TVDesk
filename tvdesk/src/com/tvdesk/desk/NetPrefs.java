package com.tvdesk.desk;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * 网络共享连接信息。
 * 全部存入 tvdesk_prefs，因此自动进入 ConfigBackup 的 config_backup.json 本地备份。
 * 密码经 NetCrypto AES 加密后才落盘，明文仅在内存中短暂使用。
 */
public final class NetPrefs {

    private static final String KEY_PATH = "net_smb_path";
    private static final String KEY_USER = "net_smb_user";
    private static final String KEY_PASS = "net_smb_pass_enc";
    private static final String KEY_HISTORY = "net_history_v1";
    private static final int MAX_HISTORY = 12;

    public static final class History {
        public String path;
        public String user;
        public String passEnc;

        public History(String path, String user, String passEnc) {
            this.path = path;
            this.user = user;
            this.passEnc = passEnc;
        }

        public String pass(Context ctx) {
            return NetCrypto.decrypt(ctx, passEnc);
        }
    }

    private NetPrefs() {
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences("tvdesk_prefs", Context.MODE_PRIVATE);
    }

    public static void saveSmb(Context ctx, String path, String user, String pass) {
        SharedPreferences.Editor ed = sp(ctx).edit();
        ed.putString(KEY_PATH, path == null ? "" : path.trim());
        ed.putString(KEY_USER, user == null ? "" : user.trim());
        ed.putString(KEY_PASS, NetCrypto.encrypt(ctx, pass));
        ed.commit();
        ConfigBackup.backup(ctx);
    }

    public static String smbPath(Context ctx) {
        return sp(ctx).getString(KEY_PATH, "");
    }

    public static String smbUser(Context ctx) {
        return sp(ctx).getString(KEY_USER, "");
    }

    /** 返回解密后的明文密码（仅内存使用） */
    public static String smbPass(Context ctx) {
        return NetCrypto.decrypt(ctx, sp(ctx).getString(KEY_PASS, ""));
    }

    /** 返回密文（供界面显示「已加密保存」，不展示明文） */
    public static String encryptedPass(Context ctx) {
        return sp(ctx).getString(KEY_PASS, "");
    }

    public static boolean hasSmb(Context ctx) {
        return smbPath(ctx).length() > 0;
    }

    // ===================== 历史连接（成功连接后记录） =====================

    /** 连接成功时记录：按路径+用户名去重并置顶 */
    public static void addHistory(Context ctx, String path, String user, String pass) {
        String p = path == null ? "" : path.trim();
        if (p.length() == 0) {
            return;
        }
        String u = user == null ? "" : user.trim();
        String enc = NetCrypto.encrypt(ctx, pass);
        List<History> list = history(ctx);
        List<History> out = new ArrayList<History>();
        out.add(new History(p, u, enc));
        for (History h : list) {
            if (h.path.equalsIgnoreCase(p) && h.user.equalsIgnoreCase(u)) {
                continue;
            }
            out.add(h);
            if (out.size() >= MAX_HISTORY) {
                break;
            }
        }
        saveHistory(ctx, out);
    }

    public static List<History> history(Context ctx) {
        List<History> out = new ArrayList<History>();
        String raw = sp(ctx).getString(KEY_HISTORY, "");
        if (raw == null || raw.length() == 0) {
            return out;
        }
        // 每条记录：path \n user \n passEnc，记录间用 \u0001 分隔
        String[] recs = raw.split("\u0001");
        for (String rec : recs) {
            String[] f = rec.split("\n", -1);
            if (f.length >= 3 && f[0].length() > 0) {
                out.add(new History(f[0], f[1], f[2]));
            }
        }
        return out;
    }

    private static void saveHistory(Context ctx, List<History> list) {
        StringBuilder sb = new StringBuilder();
        for (History h : list) {
            sb.append(h.path).append('\n')
                    .append(h.user == null ? "" : h.user).append('\n')
                    .append(h.passEnc == null ? "" : h.passEnc).append('\u0001');
        }
        SharedPreferences.Editor ed = sp(ctx).edit();
        ed.putString(KEY_HISTORY, sb.toString());
        ed.commit();
        ConfigBackup.backup(ctx);
    }

    public static void removeHistory(Context ctx, int index) {
        List<History> list = history(ctx);
        if (index < 0 || index >= list.size()) {
            return;
        }
        list.remove(index);
        saveHistory(ctx, list);
    }

    public static void clearHistory(Context ctx) {
        SharedPreferences.Editor ed = sp(ctx).edit();
        ed.remove(KEY_HISTORY);
        ed.commit();
        ConfigBackup.backup(ctx);
    }
}
