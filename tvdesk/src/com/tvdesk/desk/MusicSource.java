package com.tvdesk.desk;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 音乐来源解析。
 *
 * 内置曲目在配置里只存一个标记（builtin:yuzhou），播放时直接从 res/raw 取 fd 播，
 * 取不到才退回到把文件解到应用私有目录。这样不依赖外部存储、不怕缓存被清。
 */
public final class MusicSource {

    /** 内置曲目：渔舟唱晚 */
    public static final String BUILTIN_YUZHOU = "builtin:yuzhou";

    /** 解压到私有目录后的文件名 */
    private static final String BUILTIN_FILE = "builtin_yuzhou.mp3";

    /** 内置曲目字节数，用来判断是否需要重新解压（换音频必须同步改这个值） */
    private static final long BUILTIN_SIZE = 1152799L;

    /** v2.2 及以前内置的是 wav，换 mp3 后把老缓存清掉，省 ~5MB */
    private static final String LEGACY_FILE = "builtin_yuzhou.wav";

    private MusicSource() {
    }

    /** 是否内置曲目标记 */
    public static boolean isBuiltin(String spec) {
        return spec != null && spec.startsWith("builtin:");
    }

    /**
     * 直接打开内置曲目的 AssetFileDescriptor。
     * res/raw 里的 mp3 是 STORED（不压缩）的，所以能拿到 fd + 偏移，不用先解到磁盘，
     * 播放页启动时不会卡。取不到（比如被压缩了）返回 null，由调用方退回 ensureBuiltin。
     */
    public static AssetFileDescriptor openBuiltin(Context ctx) {
        try {
            return ctx.getResources().openRawResourceFd(R.raw.yuzhou);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 解析成可直接交给 MediaPlayer 的文件；解析不出来返回 null */
    public static File resolve(Context ctx, String spec) {
        if (spec == null || spec.length() == 0) {
            return null;
        }
        if (isBuiltin(spec)) {
            return ensureBuiltin(ctx);
        }
        File f = new File(spec);
        return f.exists() ? f : null;
    }

    /** 把内置曲目解到私有目录（只解一次）；失败返回 null */
    public static synchronized File ensureBuiltin(Context ctx) {
        File out = new File(ctx.getFilesDir(), BUILTIN_FILE);
        if (out.exists() && out.length() == BUILTIN_SIZE) {
            return out;
        }
        // 顺手清掉旧版 wav 缓存
        try {
            File legacy = new File(ctx.getFilesDir(), LEGACY_FILE);
            if (legacy.exists()) {
                legacy.delete();
            }
        } catch (Throwable ignored) {
        }
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            in = ctx.getResources().openRawResource(R.raw.yuzhou);
            File tmp = new File(ctx.getFilesDir(), BUILTIN_FILE + ".tmp");
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                fos.write(buf, 0, n);
            }
            fos.flush();
            fos.close();
            fos = null;
            if (out.exists() && !out.delete()) {
                return null;
            }
            return tmp.renameTo(out) ? out : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (Throwable ignored) {
                }
            }
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
