package com.tvdesk.desk;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 网络共享连接信息。
 * 全部存入 tvdesk_prefs，因此自动进入 ConfigBackup 的 config_backup.json 本地备份。
 * 密码经 NetCrypto AES 加密后才落盘，明文仅在内存中短暂使用。
 */
public final class NetPrefs {

    private static final String KEY_PATH = "net_smb_path";
    private static final String KEY_USER = "net_smb_user";
    private static final String KEY_PASS = "net_smb_pass_enc";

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
}
