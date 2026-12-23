package com.tvdesk.desk;

import android.media.AudioManager;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.MediaController;
import android.widget.Toast;
import android.widget.VideoView;

/**
 * 本地视频全屏播放页。
 * - 用 setVideoPath(绝对路径)，不走 file:// Uri，兼容 Android 7.0 (API 24) 的
 *   FileUriExposedException 限制。
 * - 播放完毕自动退出（回到桌面）。
 * - 按任意键 / 触摸退出。
 */
public class VideoPlayActivity extends BaseActivity {

    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_TITLE = "title";

    /** 播放页是否在前台（供桌面键守护判断当前回哪个页面） */
    public static volatile boolean running;

    private VideoView videoView;
    private boolean finished;
    private boolean stopping;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_play);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        enterFullscreen();
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        videoView = (VideoView) findViewById(R.id.videoView);

        String path = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_PATH);
        boolean network = path != null && (path.startsWith("http://") || path.startsWith("https://"));
        if (path == null || path.length() == 0
                || (!network && !new java.io.File(path).exists())) {
            Toast.makeText(this, R.string.video_play_fail, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        MediaController controller = new MediaController(this, false);
        videoView.setMediaController(controller);
        videoView.setVideoPath(path);
        videoView.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(android.media.MediaPlayer mp) {
                videoView.start();
            }
        });
        videoView.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(android.media.MediaPlayer mp) {
                // 播放完毕自动退出
                finishSelf();
            }
        });
        videoView.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                Toast.makeText(VideoPlayActivity.this, R.string.video_play_fail,
                        Toast.LENGTH_LONG).show();
                finishSelf();
                return true;
            }
        });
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
        if (videoView != null) {
            try {
                videoView.stopPlayback();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onBackPressed() {
        finishSelf();
    }

    /**
     * 按任意键退出：按下时先暂停，抬起时才 finish，
     * 避免 finish 后抬起事件落到下层页面把桌面/列表一起关掉。
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            pausePlayback();
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            finishSelf();
        }
        return true;
    }

    private void pausePlayback() {
        if (stopping) {
            return;
        }
        stopping = true;
        try {
            if (videoView != null && videoView.isPlaying()) {
                videoView.pause();
            }
        } catch (Throwable ignored) {
        }
    }

    private void finishSelf() {
        if (finished) {
            return;
        }
        finished = true;
        try {
            if (videoView != null && videoView.isPlaying()) {
                videoView.stopPlayback();
            }
        } catch (Throwable ignored) {
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
