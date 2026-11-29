package com.tvdesk.desk;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** 定时音乐闹钟：拉起播放页，并安排这一组的次日闹钟 */
public class MusicAlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        int group = intent == null ? 0 : intent.getIntExtra(MusicScheduler.EXTRA_GROUP, 0);
        group = Prefs.clampGroup(group);
        if (!MusicScheduler.ready(context, group)) {
            return;
        }
        Log.i("TVDesk", "music alarm fired, group " + group);
        try {
            Intent play = new Intent(context, MusicPlayActivity.class);
            play.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            play.putExtra(MusicPlayActivity.EXTRA_AUTO, true);
            play.putExtra(MusicPlayActivity.EXTRA_GROUP, group);
            context.startActivity(play);
        } catch (Throwable t) {
            Log.w("TVDesk", "start music activity failed: " + t);
        }
        // 排这一组的下一次（每天重复），其他组不受影响
        MusicScheduler.scheduleGroup(context, group);
    }
}
