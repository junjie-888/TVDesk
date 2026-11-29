package com.tvdesk.desk;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.Map;

/**
 * 配置本地备份。
 *
 * SharedPreferences 本身就写在应用私有目录、断电不会丢，但被「清除数据」或
 * 个别电视固件异常时会清空。这里额外把整个配置导出成一份 JSON 文件，放在
 * 应用私有外部目录（/sdcard/Android/data/<包名>/files/），每次配置变更自动
 * 覆盖写入，启动时若发现 SharedPreferences 为空而备份存在，就自动恢复。
 *
 * 只保存本应用 SharedPreferences 里的字符串/整数/布尔/字符串集合，
 * 不依赖第三方库（org.json 是 Android 系统自带的）。
 */
public final class ConfigBackup {

    private static final String FILE_NAME = "config_backup.json";

    private ConfigBackup() {
    }

    private static File backupFile(Context ctx) {
        File dir = ctx.getExternalFilesDir(null);
        if (dir == null) {
            dir = ctx.getFilesDir();
        }
        return new File(dir, FILE_NAME);
    }

    /** 把当前 SharedPreferences 全量写入备份文件（同步落盘） */
    public static void backup(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences("tvdesk_prefs", Context.MODE_PRIVATE);
            JSONObject json = new JSONObject();
            Map<String, ?> all = sp.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                Object v = e.getValue();
                if (v instanceof java.util.Set) {
                    org.json.JSONArray arr = new org.json.JSONArray();
                    for (Object o : (java.util.Set<?>) v) {
                        arr.put(String.valueOf(o));
                    }
                    json.put(e.getKey(), arr);
                } else {
                    json.put(e.getKey(), v);
                }
            }
            File f = backupFile(ctx);
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            Writer w = new OutputStreamWriter(new FileOutputStream(f, false), "UTF-8");
            try {
                w.write(json.toString());
                w.flush();
            } finally {
                w.close();
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 启动时调用：若 SharedPreferences 里几乎没数据，但备份文件存在且有效，
     * 则从备份恢复。返回是否真的恢复了。
     */
    public static boolean restoreIfNeeded(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences("tvdesk_prefs", Context.MODE_PRIVATE);
            // 有配置项就不动，避免覆盖用户最新设置
            if (sp.getAll() != null && sp.getAll().size() > 0) {
                return false;
            }
            File f = backupFile(ctx);
            if (!f.exists() || f.length() == 0) {
                return false;
            }
            StringBuilder sb = new StringBuilder();
            Reader r = new InputStreamReader(new java.io.FileInputStream(f), "UTF-8");
            try {
                char[] buf = new char[4096];
                int n;
                while ((n = r.read(buf)) > 0) {
                    sb.append(buf, 0, n);
                }
            } finally {
                r.close();
            }
            JSONObject json = new JSONObject(sb.toString());
            SharedPreferences.Editor ed = sp.edit();
            java.util.Iterator<String> keys = json.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object v = json.get(key);
                if (v instanceof org.json.JSONArray) {
                    org.json.JSONArray arr = (org.json.JSONArray) v;
                    java.util.Set<String> set = new java.util.HashSet<String>();
                    for (int i = 0; i < arr.length(); i++) {
                        set.add(arr.getString(i));
                    }
                    ed.putStringSet(key, set);
                } else if (v instanceof Boolean) {
                    ed.putBoolean(key, (Boolean) v);
                } else if (v instanceof Integer) {
                    ed.putInt(key, (Integer) v);
                } else if (v instanceof Long) {
                    ed.putLong(key, (Long) v);
                } else if (v instanceof String) {
                    ed.putString(key, (String) v);
                }
            }
            ed.commit();
            return json.length() > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 给设置页显示用：备份文件是否存在 */
    public static boolean exists(Context ctx) {
        try {
            return backupFile(ctx).exists();
        } catch (Throwable t) {
            return false;
        }
    }
}
