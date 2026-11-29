package com.tvdesk.desk;

import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.Calendar;

/** 翻页时钟屏保 */
public class ScreensaverActivity extends BaseActivity {

    /** 屏保是否正在显示（供桌面键守护判断，避免把屏保抢掉） */
    public static volatile boolean running;

    private static final String[] WEEKS = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};

    private View root;
    private FlipClockView flipClock;
    private TextView tvDate;
    private TextView tvWeek;
    private TextView tvLunar;
    private View lunarDivider;

    /** 农历缓存（只在日期变化时重算） */
    private int lunarKey = -1;
    private String lunarCache = "";

    private final Handler handler = new Handler();
    private long created;
    private boolean closing;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateTime();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_screensaver);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        enterFullscreen();

        root = findViewById(R.id.root);
        flipClock = (FlipClockView) findViewById(R.id.flipClock);
        tvDate = (TextView) findViewById(R.id.tvDate);
        tvWeek = (TextView) findViewById(R.id.tvWeek);
        tvLunar = (TextView) findViewById(R.id.tvLunar);
        lunarDivider = findViewById(R.id.lunarDivider);

        updateTime();
    }

    @Override
    protected void onResume() {
        super.onResume();
        running = true;
        created = SystemClock.uptimeMillis();
        closing = false;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(360).start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        running = false;
        handler.removeCallbacks(ticker);
    }

    private void updateTime() {
        Calendar c = Calendar.getInstance();
        long nowMillis = TimeSource.now(this);
        c.setTimeInMillis(nowMillis);

        if (!TimeSource.isValid(nowMillis)) {
            flipClock.setVisibility(View.INVISIBLE);
            tvDate.setText(getString(R.string.time_syncing_short));
            tvWeek.setText("");
            tvLunar.setText("");
            lunarDivider.setVisibility(View.GONE);
            return;
        }
        flipClock.setVisibility(View.VISIBLE);

        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        int second = c.get(Calendar.SECOND);

        flipClock.setShowSeconds(Prefs.showSeconds(this));
        flipClock.setTime(hour, minute, second);
        boolean showSeconds = Prefs.showSeconds(this);
        flipClock.setColonVisible(!showSeconds || second % 2 == 0);

        int year = c.get(Calendar.YEAR);
        int month = c.get(Calendar.MONTH) + 1;
        int day = c.get(Calendar.DAY_OF_MONTH);
        tvDate.setText(year + "年" + month + "月" + day + "日");
        tvWeek.setText(WEEKS[c.get(Calendar.DAY_OF_WEEK) - 1]);

        // 农历
        String lunar = Prefs.showLunar(this) ? lunarText(year, month, day) : "";
        boolean showLunar = lunar.length() > 0;
        lunarDivider.setVisibility(showLunar ? View.VISIBLE : View.GONE);
        tvLunar.setVisibility(showLunar ? View.VISIBLE : View.GONE);
        tvLunar.setText(showLunar ? getString(R.string.lunar_prefix) + lunar : "");
    }

    /** 农历月日文字（按天缓存，避免每秒重算） */
    private String lunarText(int year, int month, int day) {
        int key = year * 10000 + month * 100 + day;
        if (key != lunarKey) {
            lunarKey = key;
            Lunar lunar = Lunar.fromSolar(year, month, day);
            lunarCache = lunar == null ? "" : lunar.monthDay();
        }
        return lunarCache;
    }

    private void dismiss() {
        if (closing) {
            return;
        }
        closing = true;
        handler.removeCallbacks(ticker);
        root.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
            @Override
            public void run() {
                finish();
                overridePendingTransition(0, 0);
            }
        }).start();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (SystemClock.uptimeMillis() - created > 450) {
                dismiss();
            }
        }
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            if (SystemClock.uptimeMillis() - created > 450) {
                dismiss();
            }
        }
        return true;
    }

    @Override
    public void onBackPressed() {
        dismiss();
    }
}
