package com.tvdesk.desk;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 开机延时重试：只在当前停留在桌面时接管 */
public class BootRetryReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !BootHelper.ACTION_RETRY.equals(intent.getAction())) {
            return;
        }
        if (!Prefs.bootAutostart(context)) {
            return;
        }
        BootHelper.startHomeIfOnLauncher(context);
    }
}
