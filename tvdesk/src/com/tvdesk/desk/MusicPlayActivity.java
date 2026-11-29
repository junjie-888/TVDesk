package com.tvdesk.desk;

import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * 定时音乐播放页：全屏显示曲目与剩余时间，按任意键停止。
 * 播放时长到点后自动停止并退出。
 */
public class MusicPlayActivity extends BaseActivity {

    public static final String EXTRA_AUTO = "auto";
    /** 播哪一组（默认 0） */
    public static final String EXTRA_GROUP = "group";

    /** 播放页是否在前台（供桌面键守护判断，避免把定时音乐抢掉） */
    public static volatile boolean running;

    private TextView tvTitle;
    private TextView tvState;
    private TextView tvRemain;

    private MediaPlayer player;
    private AudioManager audioManager;
    private final Handler handler = new Handler();
    private long endAt;
    private boolean stopping;
    private boolean finished;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            long left = endAt - SystemClock.uptimeMillis();
            if (left <= 0) {
                stopAndFinish();
                return;
            }
            tvRemain.setText(getString(R.string.music_remain, format(left)));
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_music);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        enterFullscreen();

        tvTitle = (TextView) findViewById(R.id.tvMusicTitle);
        tvState = (TextView) findViewById(R.id.tvMusicState);
        tvRemain = (TextView) findViewById(R.id.tvMusicRemain);

        int group = Prefs.clampGroup(getIntent() == null ? 0
                : getIntent().getIntExtra(EXTRA_GROUP, 0));

        String spec = Prefs.musicPath(this, group);
        String title = Prefs.musicTitle(this, group);
        tvTitle.setText(title.length() > 0 ? title : getString(R.string.music_default_title));

        if (spec.length() == 0) {
            Toast.makeText(this, R.string.music_no_file, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        // 内置曲目优先用 fd 直接播（不用解压 5MB）；取不到再退回解成文件
        AssetFileDescriptor raw = MusicSource.isBuiltin(spec)
                ? MusicSource.openBuiltin(this) : null;
        String playPath = null;
        if (raw == null) {
            File file = MusicSource.resolve(this, spec);
            if (file == null || !file.exists()) {
                tvState.setText(R.string.music_file_missing);
                Toast.makeText(this, R.string.music_file_missing, Toast.LENGTH_LONG).show();
                return;
            }
            playPath = file.getAbsolutePath();
        }

        int minutes = Prefs.musicDuration(this);
        tvRemain.setText(getString(R.string.music_remain, format(minutes * 60L * 1000L)));
        startPlay(raw, playPath, minutes);
    }

    private void startPlay(AssetFileDescriptor afd, String path, int minutes) {
        try {
            audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (audioManager != null) {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN);
            }
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if (afd != null) {
                player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            } else {
                player.setDataSource(path);
            }
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Throwable t) {
            tvState.setText(R.string.music_play_fail);
            Toast.makeText(this, R.string.music_play_fail, Toast.LENGTH_LONG).show();
            releasePlayer();
            return;
        } finally {
            closeFd(afd);
        }
        endAt = SystemClock.uptimeMillis() + minutes * 60L * 1000L;
        tvState.setText(R.string.music_playing);
        handler.post(ticker);
    }

    /** MediaPlayer 在 setDataSource(fd,...) 里已经 dup 了描述符，prepare 之后可以关 */
    private static void closeFd(AssetFileDescriptor afd) {
        if (afd != null) {
            try {
                afd.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private void stopAndFinish() {
        if (finished) {
            return;
        }
        finished = true;
        stopPlayback();
        finish();
        overridePendingTransition(0, 0);
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    player.stop();
                }
            } catch (Throwable ignored) {
            }
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        if (audioManager != null) {
            try {
                audioManager.abandonAudioFocus(null);
            } catch (Throwable ignored) {
            }
            audioManager = null;
        }
    }

    private static String format(long millis) {
        long total = Math.max(0, millis) / 1000L;
        long m = total / 60L;
        long s = total % 60L;
        return (m < 10 ? "0" + m : String.valueOf(m)) + ":" + (s < 10 ? "0" + s : String.valueOf(s));
    }

    @Override
    protected void onResume() {
        super.onResume();
        running = true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        running = false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        running = false;
        handler.removeCallbacks(ticker);
        releasePlayer();
    }

    /**
     * 按键/触摸停止播放。
     * 注意：按下时只停止播放、抬起时才退出。
     * 若在按下时就 finish，抬起事件会落到恢复出来的下层页面
     * （Activity 默认在 onKeyUp 处理返回键），导致设置页被一起关掉。
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            stopPlayback();
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            finishSelf();
        }
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            stopPlayback();
        } else if (ev.getAction() == MotionEvent.ACTION_UP) {
            finishSelf();
        }
        return true;
    }

    @Override
    public void onBackPressed() {
        stopAndFinish();
    }

    /** 立即停止播放并更新界面，但页面保留到按键抬起 */
    private void stopPlayback() {
        if (stopping) {
            return;
        }
        stopping = true;
        handler.removeCallbacks(ticker);
        releasePlayer();
        tvState.setText(R.string.music_stopped);
        tvRemain.setText("");
    }

    /** 退出页面（只执行一次） */
    private void finishSelf() {
        if (finished) {
            return;
        }
        finished = true;
        stopPlayback();
        finish();
        overridePendingTransition(0, 0);
    }
}
