package com.tvdesk.desk;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/**
 * 统一时间来源：
 *   0 系统时间  —— System.currentTimeMillis()
 *   1 网络时间  —— SNTP 同步（失败自动回退系统时间）
 *   2 自定义时间 —— 在设定时刻基础上继续走动
 */
public final class TimeSource {

    public static final int SYSTEM = 0;
    public static final int NETWORK = 1;
    public static final int CUSTOM = 2;

    private static final String SP_NAME = "tvdesk_time";
    private static final String KEY_NTP = "ntp_millis";
    private static final String KEY_NTP_AT = "ntp_real_at";
    private static final String KEY_OFFSET = "custom_offset_millis";

    /** 网络时间同步周期 */
    public static final long SYNC_INTERVAL = 30 * 60 * 1000L;
    /** 系统时间无效（开机未同步，如 1970-01-01）时的重试间隔 */
    public static final long INVALID_RETRY_INTERVAL = 10 * 1000L;
    /** 判定时间有效的下限：2020-01-01 */
    private static final long VALID_SINCE = 1577836800000L;

    public static final int SYNC_IDLE = 0;
    public static final int SYNC_OK = 1;
    public static final int SYNC_FAIL = 2;

    private static volatile long lastSyncAttempt = 0L;
    private static volatile int syncState = SYNC_IDLE;

    private TimeSource() {
    }

    public static int syncState() {
        return syncState;
    }

    /** 当前应显示的时间（epoch millis） */
    public static long now(Context ctx) {
        long t = rawNow(ctx);
        if (!isValid(t)) {
            // 系统时间尚未同步（开机瞬间常为 1970-01-01），改用已缓存的网络时间
            long cached = cachedNetwork(ctx);
            if (cached > 0) {
                return cached;
            }
        }
        return t;
    }

    /** 原始时间（不做有效性兜底） */
    private static long rawNow(Context ctx) {
        switch (Prefs.timeSource(ctx)) {
            case NETWORK: {
                long cached = cachedNetwork(ctx);
                return cached > 0 ? cached : System.currentTimeMillis();
            }
            case CUSTOM:
                return System.currentTimeMillis() + customOffset(ctx);
            default:
                return System.currentTimeMillis();
        }
    }

    /** 已缓存的网络时间按真实时钟继续走动；无缓存或无效返回 0 */
    private static long cachedNetwork(Context ctx) {
        long ntp = ntpMillis(ctx);
        long at = ntpAt(ctx);
        if (ntp > 0 && at > 0) {
            long cand = ntp + (System.currentTimeMillis() - at);
            if (isValid(cand)) {
                return cand;
            }
        }
        return 0L;
    }

    /** 时间是否可信（排除 1970 等未同步状态） */
    public static boolean isValid(long millis) {
        return millis >= VALID_SINCE;
    }

    /** 当前显示的时间是否可信 */
    public static boolean timeValid(Context ctx) {
        return isValid(now(ctx));
    }

    // ===================== 自定义时间 =====================

    public static long customOffset(Context ctx) {
        return sp(ctx).getLong(KEY_OFFSET, 0L);
    }

    public static void setCustomOffset(Context ctx, long offset) {
        sp(ctx).edit().putLong(KEY_OFFSET, offset).commit();
    }

    // ===================== 网络时间 =====================

    public static long lastSyncAttempt() {
        return lastSyncAttempt;
    }

    /** 是否需要重新同步（网络模式下超过周期未同步过） */
    public static boolean needSync() {
        return System.currentTimeMillis() - lastSyncAttempt > SYNC_INTERVAL;
    }

    /** 是否需要立刻发起一次同步（时间无效时快速重试，否则按网络模式周期） */
    public static boolean shouldSync(Context ctx) {
        long since = System.currentTimeMillis() - lastSyncAttempt;
        if (!timeValid(ctx)) {
            return since > INVALID_RETRY_INTERVAL;
        }
        return Prefs.timeSource(ctx) == NETWORK && since > SYNC_INTERVAL;
    }

    /** 异步同步网络时间，结果回调到主线程 */
    public static void syncNetwork(final Context ctx, final Callback cb) {
        lastSyncAttempt = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = doSync(ctx);
                syncState = ok ? SYNC_OK : SYNC_FAIL;
                Log.i("TVDesk", "ntp sync " + (ok ? "ok" : "failed"));
                if (cb != null) {
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            cb.onResult(ok);
                        }
                    });
                }
            }
        }).start();
    }

    private static boolean doSync(Context ctx) {
        String[] servers = {
                "cn.pool.ntp.org", "ntp.aliyun.com", "pool.ntp.org", "time.windows.com"
        };
        for (String server : servers) {
            try {
                long t = query(server);
                if (t > 0) {
                    SharedPreferences.Editor e = sp(ctx).edit();
                    e.putLong(KEY_NTP, t);
                    e.putLong(KEY_NTP_AT, System.currentTimeMillis());
                    e.commit();
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /** 极简 SNTP 客户端：返回 epoch millis，失败返回 0 */
    private static long query(String host) throws Exception {
        DatagramSocket socket = new DatagramSocket();
        try {
            socket.setSoTimeout(3000);
            InetAddress addr = InetAddress.getByName(host);
            byte[] buf = new byte[48];
            buf[0] = 0x1B; // LI=0, VN=3, Mode=3(client)
            DatagramPacket out = new DatagramPacket(buf, 48, addr, 123);
            socket.send(out);
            DatagramPacket in = new DatagramPacket(buf, 48);
            socket.receive(in);
            long seconds = ((long) (buf[40] & 0xFF) << 24)
                    | ((long) (buf[41] & 0xFF) << 16)
                    | ((long) (buf[42] & 0xFF) << 8)
                    | (buf[43] & 0xFF);
            long fraction = ((long) (buf[44] & 0xFF) << 24)
                    | ((long) (buf[45] & 0xFF) << 16)
                    | ((long) (buf[46] & 0xFF) << 8)
                    | (buf[47] & 0xFF);
            if (seconds == 0) {
                return 0;
            }
            return (seconds - 2208988800L) * 1000L + (fraction * 1000L) / 0x100000000L;
        } finally {
            socket.close();
        }
    }

    private static long ntpMillis(Context ctx) {
        return sp(ctx).getLong(KEY_NTP, 0L);
    }

    private static long ntpAt(Context ctx) {
        return sp(ctx).getLong(KEY_NTP_AT, 0L);
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
    }

    public interface Callback {
        void onResult(boolean ok);
    }
}
