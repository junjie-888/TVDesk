package com.tvdesk.desk;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 开机自启：收到开机广播后拉起桌面，并安排两次延时重试 */
public class BootReceiver extends BroadcastReceiver {

    private static final String ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON";
    private static final String ACTION_HTC_QUICKBOOT = "com.htc.intent.action.QUICKBOOT_POWERON";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(action)
                || ACTION_QUICKBOOT.equals(action)
                || ACTION_HTC_QUICKBOOT.equals(action);
        if (!boot) {
            return;
        }
        // 先尝试从本地备份恢复配置，再重排闹钟（防止数据被清后闹钟丢失）
        ConfigBackup.restoreIfNeeded(context);
        // 重启后闹钟会被系统清空，重新安排定时音乐
        MusicScheduler.schedule(context);
        if (!Prefs.bootAutostart(context)) {
            return;
        }
        BootHelper.startHome(context);
        BootHelper.scheduleRetry(context, 8);
        BootHelper.scheduleRetry(context, 20);
    }
}
