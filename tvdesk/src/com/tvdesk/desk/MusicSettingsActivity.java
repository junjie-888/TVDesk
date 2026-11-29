package com.tvdesk.desk;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 定时播放音乐设置（独立弹窗页）。
 * 从原来的设置页里拆出来，单独成页，避免主设置项过多。
 * 所有配置仍走 Prefs / MusicScheduler，行为与拆分前一致。
 */
public class MusicSettingsActivity extends BaseActivity {

    private LinearLayout list;
    private TextView tvState;

    private LinearLayout rowMusic;
    private LinearLayout rowGroupCount;
    private LinearLayout rowMusicDuration;
    private LinearLayout rowMusicTest;
    private TextView vMusic;
    private TextView vGroupCount;
    private TextView vMusicDuration;

    private final LinearLayout[] rowGHour = new LinearLayout[Prefs.MAX_GROUPS];
    private final LinearLayout[] rowGMinute = new LinearLayout[Prefs.MAX_GROUPS];
    private final LinearLayout[] rowGPick = new LinearLayout[Prefs.MAX_GROUPS];
    private final TextView[] vGHour = new TextView[Prefs.MAX_GROUPS];
    private final TextView[] vGMinute = new TextView[Prefs.MAX_GROUPS];
    private final TextView[] vGPick = new TextView[Prefs.MAX_GROUPS];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_music_settings);
        enterFullscreen();

        list = (LinearLayout) findViewById(R.id.list);
        tvState = (TextView) findViewById(R.id.tvMusicCfgState);
        buildRows();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 从选曲页返回后刷新
        refreshMusicRows();
        if (getCurrentFocus() == null) {
            list.post(new Runnable() {
                @Override
                public void run() {
                    if (list != null && list.getChildCount() > 0) {
                        list.getChildAt(0).requestFocus();
                    }
                }
            });
        }
    }

    // ===================== 定时播放音乐 =====================

    private void buildRows() {
        rowMusic = addSimpleRow(getString(R.string.item_music), musicValue(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean value = !Prefs.musicEnabled(MusicSettingsActivity.this);
                        Prefs.setMusicEnabled(MusicSettingsActivity.this, value);
                        if (value) {
                            fillDefaultMusic();
                            MusicScheduler.schedule(MusicSettingsActivity.this);
                        } else {
                            MusicScheduler.cancel(MusicSettingsActivity.this);
                        }
                        refreshMusicRows();
                    }
                });
        vMusic = (TextView) rowMusic.findViewWithTag("row_value");

        rowGroupCount = addAdjustRow(getString(R.string.item_music_group_count), new Adjust() {
            @Override
            public void adjust(int delta) {
                int next = Prefs.musicCount(MusicSettingsActivity.this) + delta;
                if (next < 1) {
                    next = 1;
                }
                if (next > Prefs.MAX_GROUPS) {
                    next = Prefs.MAX_GROUPS;
                }
                Prefs.setMusicCount(MusicSettingsActivity.this, next);
                fillDefaultMusic();
                afterMusicChanged();
            }
        });
        vGroupCount = (TextView) rowGroupCount.findViewWithTag("row_value");

        rowMusicDuration = addSimpleRow(getString(R.string.item_music_duration),
                musicDurationText(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int next = Prefs.nextMusicDuration(Prefs.musicDuration(MusicSettingsActivity.this));
                        Prefs.setMusicDuration(MusicSettingsActivity.this, next);
                        afterMusicChanged();
                    }
                });
        vMusicDuration = (TextView) rowMusicDuration.findViewWithTag("row_value");

        rowMusicTest = addSimpleRow(getString(R.string.item_music_test), "",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int group = firstGroupWithMusic();
                        if (group < 0) {
                            Toast.makeText(MusicSettingsActivity.this, R.string.music_need_file,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        try {
                            Intent intent = new Intent(MusicSettingsActivity.this, MusicPlayActivity.class);
                            intent.putExtra(MusicPlayActivity.EXTRA_GROUP, group);
                            startActivity(intent);
                        } catch (Throwable ignored) {
                        }
                    }
                });

        for (int i = 0; i < Prefs.MAX_GROUPS; i++) {
            final int group = i;

            rowGHour[i] = addAdjustRow(getString(R.string.item_music_group_hour, i + 1),
                    new Adjust() {
                        @Override
                        public void adjust(int delta) {
                            Prefs.setMusicHour(MusicSettingsActivity.this, group,
                                    Prefs.musicHour(MusicSettingsActivity.this, group) + delta);
                            afterMusicChanged();
                        }
                    });
            vGHour[i] = (TextView) rowGHour[i].findViewWithTag("row_value");

            rowGMinute[i] = addAdjustRow(getString(R.string.item_music_group_minute, i + 1),
                    new Adjust() {
                        @Override
                        public void adjust(int delta) {
                            Prefs.setMusicMinute(MusicSettingsActivity.this, group,
                                    Prefs.musicMinute(MusicSettingsActivity.this, group) + delta);
                            afterMusicChanged();
                        }
                    });
            vGMinute[i] = (TextView) rowGMinute[i].findViewWithTag("row_value");

            rowGPick[i] = addSimpleRow(getString(R.string.item_music_group_pick, i + 1), "",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            try {
                                Intent intent = new Intent(MusicSettingsActivity.this,
                                        MusicPickerActivity.class);
                                intent.putExtra(MusicPickerActivity.EXTRA_GROUP, group);
                                startActivity(intent);
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            vGPick[i] = (TextView) rowGPick[i].findViewWithTag("row_value");
        }

        refreshMusicRows();
    }

    private void fillDefaultMusic() {
        int count = Prefs.musicCount(this);
        for (int i = 0; i < count; i++) {
            if (!Prefs.groupReady(this, i)) {
                Prefs.setMusicPath(this, i, MusicSource.BUILTIN_YUZHOU);
                Prefs.setMusicTitle(this, i, getString(R.string.music_builtin_title));
            }
        }
    }

    private int firstGroupWithMusic() {
        int count = Prefs.musicCount(this);
        for (int i = 0; i < count; i++) {
            if (Prefs.groupReady(this, i)) {
                return i;
            }
        }
        return -1;
    }

    private void afterMusicChanged() {
        refreshMusicRows();
        if (Prefs.musicEnabled(this)) {
            MusicScheduler.schedule(this);
        }
    }

    private void refreshMusicRows() {
        boolean on = Prefs.musicEnabled(this);
        int vis = on ? View.VISIBLE : View.GONE;
        rowGroupCount.setVisibility(vis);
        rowMusicDuration.setVisibility(vis);
        rowMusicTest.setVisibility(vis);

        int count = Prefs.musicCount(this);
        vGroupCount.setText(getString(R.string.music_group_count_value, count));
        vMusicDuration.setText(musicDurationText());

        for (int i = 0; i < Prefs.MAX_GROUPS; i++) {
            int gv = (on && i < count) ? View.VISIBLE : View.GONE;
            rowGHour[i].setVisibility(gv);
            rowGMinute[i].setVisibility(gv);
            rowGPick[i].setVisibility(gv);
            if (gv == View.VISIBLE) {
                vGHour[i].setText(pad2(Prefs.musicHour(this, i)) + " 时");
                vGMinute[i].setText(pad2(Prefs.musicMinute(this, i)) + " 分");
                vGPick[i].setText(groupTitleText(i));
            }
        }
        vMusic.setText(musicValue());
        tvState.setText(getString(on ? R.string.music_cfg_on : R.string.music_cfg_off));
    }

    private String musicValue() {
        if (!Prefs.musicEnabled(this)) {
            return getString(R.string.off);
        }
        return getString(R.string.music_groups_on, Prefs.musicCount(this),
                Prefs.musicDuration(this));
    }

    private String musicDurationText() {
        return Prefs.musicDuration(this) + " 分钟";
    }

    private String groupTitleText(int group) {
        if (!Prefs.groupReady(this, group)) {
            return getString(R.string.music_none);
        }
        String title = Prefs.musicTitle(this, group);
        if (title.length() == 0) {
            return getString(R.string.music_none);
        }
        if (title.length() > 10) {
            title = title.substring(0, 10) + "…";
        }
        return title;
    }

    private static String pad2(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    // ===================== 行构建辅助 =====================

    private LinearLayout addSimpleRow(String title, String value, View.OnClickListener listener) {
        return addRowInternal(title, value, listener);
    }

    private LinearLayout addAdjustRow(String title, final Adjust adjust) {
        LinearLayout row = addRowInternal(title, "", null);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adjust.adjust(1);
            }
        });
        row.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) {
                    return false;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    adjust.adjust(1);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    adjust.adjust(-1);
                    return true;
                }
                return false;
            }
        });
        return row;
    }

    private interface Adjust {
        void adjust(int delta);
    }

    private LinearLayout addRowInternal(String title, String value, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.setting_row_bg);
        row.setFocusable(true);
        row.setClickable(true);
        int padH = dp(22);
        int padV = dp(14);
        row.setPadding(padH, padV, padH, padV);

        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(17);
        label.setTextColor(0xFFE4EAF5);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(this);
        valueView.setText(value);
        valueView.setTextSize(15);
        valueView.setTextColor(0xFF6EA8FF);
        valueView.setGravity(Gravity.RIGHT);
        valueView.setMinWidth(dp(110));
        valueView.setTag("row_value");

        row.addView(label);
        row.addView(valueView);
        row.setOnClickListener(listener);
        row.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                        || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    v.performClick();
                    return true;
                }
                return false;
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        list.addView(row, lp);
        return row;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }
}
