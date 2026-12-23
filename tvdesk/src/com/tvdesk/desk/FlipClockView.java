package com.tvdesk.desk;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * 翻页时钟控件：4 位数字（HH:MM）或 6 位数字（HH:MM:SS），
 * 数字变化时以上下翻页的方式切换。纯 Canvas 绘制，最低 Android 5.0，不依赖任何支持库。
 */
public class FlipClockView extends View {

    private static final String[] DIGITS = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"};
    private static final int COUNT = 6;

    /** 当前正在显示的数字 */
    private final int[] shown = new int[COUNT];
    /** 即将翻到的数字 */
    private final int[] target = new int[COUNT];
    private final boolean[] flipping = new boolean[COUNT];

    /** 是否显示秒（6 位模式） */
    private boolean secondsMode = false;

    private boolean inited = false;
    private float progress = 1f;
    private ValueAnimator animator;
    private boolean colonVisible = true;

    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint splitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint colonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private Shader cardShader;
    private float shaderHeight = -1f;

    public FlipClockView(Context context) {
        this(context, null);
    }

    public FlipClockView(Context context, AttributeSet attrs) {
        super(context, attrs);
        digitPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        digitPaint.setColor(0xFFF5F8FD);
        digitPaint.setTextAlign(Paint.Align.CENTER);

        splitPaint.setColor(0xCC000000);
        colonPaint.setColor(0xFF5A93FF);
        edgePaint.setColor(0x1AFFFFFF);
        edgePaint.setStyle(Paint.Style.STROKE);
        setWillNotDraw(false);
    }

    /** 是否显示秒；切换后会重新排版 */
    public void setShowSeconds(boolean show) {
        if (secondsMode != show) {
            secondsMode = show;
            invalidate();
        }
    }

    /** 设置时间（24 小时制，不含秒） */
    public void setTime(int hour, int minute) {
        setTime(hour, minute, 0);
    }

    /** 设置时间（24 小时制）；secondsMode 为 true 时 second 生效 */
    public void setTime(int hour, int minute, int second) {
        int n = secondsMode ? COUNT : 4;
        int[] v = new int[n];
        v[0] = hour / 10 % 10;
        v[1] = hour % 10;
        v[2] = minute / 10 % 10;
        v[3] = minute % 10;
        if (secondsMode) {
            v[4] = second / 10 % 10;
            v[5] = second % 10;
        }
        if (!inited) {
            System.arraycopy(v, 0, shown, 0, n);
            System.arraycopy(v, 0, target, 0, n);
            inited = true;
            invalidate();
            return;
        }
        boolean changed = false;
        for (int i = 0; i < n; i++) {
            if (target[i] != v[i]) {
                // 若上一次翻页尚未结束，直接落到终点，避免叠加
                shown[i] = target[i];
                target[i] = v[i];
                flipping[i] = true;
                changed = true;
            }
        }
        if (changed) {
            startFlip();
        }
    }

    public void setColonVisible(boolean visible) {
        if (colonVisible != visible) {
            colonVisible = visible;
            invalidate();
        }
    }

    private void startFlip() {
        if (animator != null) {
            animator.cancel();
        }
        progress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        // 翻页时长拉长到 850ms，配合匀速插值，从电视距离也能看清上下翻页过程
        animator.setDuration(850);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                Object v = animation.getAnimatedValue();
                progress = v instanceof Float ? (Float) v : 1f;
                invalidate();
            }
        });
        animator.start();
    }

    private void finishFlip() {
        for (int i = 0; i < COUNT; i++) {
            shown[i] = target[i];
            flipping[i] = false;
        }
        progress = 1f;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!inited) {
            return;
        }
        if (progress >= 1f && isAnyFlipping()) {
            finishFlip();
        }

        int viewW = getWidth();
        int viewH = getHeight();
        if (viewW <= 0 || viewH <= 0) {
            return;
        }

        float cardH = viewH * 0.96f;
        float cardW = cardH * (secondsMode ? 0.64f : 0.70f);
        float gap = cardW * 0.11f;
        float colonW = cardW * 0.42f;
        int cards = secondsMode ? COUNT : 4;
        int colons = secondsMode ? 2 : 1;
        float total = cardW * cards + gap * (cards + colons - 1) + colonW * colons;
        if (total > viewW) {
            float k = viewW / total;
            cardH *= k;
            cardW *= k;
            gap *= k;
            colonW *= k;
        }
        total = cardW * cards + gap * (cards + colons - 1) + colonW * colons;

        float x = (viewW - total) / 2f;
        float y = (viewH - cardH) / 2f;
        float radius = cardW * 0.13f;

        drawDigit(canvas, x, y, cardW, cardH, radius, 0);
        x += cardW + gap;
        drawDigit(canvas, x, y, cardW, cardH, radius, 1);
        x += cardW + gap;

        if (colonVisible) {
            drawColon(canvas, x + colonW / 2f, y + cardH / 2f, cardW);
        }
        x += colonW + gap;

        drawDigit(canvas, x, y, cardW, cardH, radius, 2);
        x += cardW + gap;
        drawDigit(canvas, x, y, cardW, cardH, radius, 3);
        x += cardW + gap;

        if (secondsMode) {
            if (colonVisible) {
                drawColon(canvas, x + colonW / 2f, y + cardH / 2f, cardW);
            }
            x += colonW + gap;

            drawDigit(canvas, x, y, cardW, cardH, radius, 4);
            x += cardW + gap;
            drawDigit(canvas, x, y, cardW, cardH, radius, 5);
        }
    }

    private boolean isAnyFlipping() {
        int n = secondsMode ? COUNT : 4;
        for (int i = 0; i < n; i++) {
            if (flipping[i]) {
                return true;
            }
        }
        return false;
    }

    private void drawDigit(Canvas canvas, float x, float y, float w, float h, float radius, int index) {
        if (!flipping[index]) {
            drawCard(canvas, x, y, w, h, radius, shown[index]);
            drawSplit(canvas, x, y, w, h, radius);
            return;
        }

        float mid = y + h / 2f;
        float cx = x + w / 2f;
        float p = progress;

        // 1. 下半部分：保持旧数字
        canvas.save();
        canvas.clipRect(x, mid, x + w, y + h);
        drawCard(canvas, x, y, w, h, radius, shown[index]);
        canvas.restore();

        // 2. 上半部分：已经露出新数字
        canvas.save();
        canvas.clipRect(x, y, x + w, mid);
        drawCard(canvas, x, y, w, h, radius, target[index]);
        canvas.restore();

        if (p < 0.5f) {
            // 上半页向下翻折：高度从 1 收缩到 0，翻折叶片逐渐变暗
            float t = p * 2f;
            float scale = 1f - t;
            if (scale < 0.002f) {
                scale = 0.002f;
            }
            // 露出的新数字上半页投影
            shadePaint.setColor(Color.argb((int) (70 * (1f - t)), 0, 0, 0));
            canvas.drawRect(x, y, x + w, mid, shadePaint);
            canvas.save();
            canvas.clipRect(x, y, x + w, mid);
            canvas.scale(1f, scale, cx, mid);
            drawCard(canvas, x, y, w, h, radius, shown[index]);
            shadePaint.setColor(Color.argb((int) (185 * t), 0, 0, 0));
            rect.set(x, y, x + w, y + h);
            canvas.drawRoundRect(rect, radius, radius, shadePaint);
            // 翻折叶片下缘高光，突出"正在翻动"的纸片边缘
            edgePaint.setColor(Color.argb((int) (75 * t), 255, 255, 255));
            edgePaint.setStrokeWidth(Math.max(2f, h * 0.012f));
            canvas.drawLine(x + radius, mid, x + w - radius, mid, edgePaint);
            canvas.restore();
        } else {
            // 下半页展开：高度从 0 增长到 1，从暗到亮
            float t = (p - 0.5f) * 2f;
            float scale = t;
            if (scale < 0.002f) {
                scale = 0.002f;
            }
            // 尚未翻走的旧数字下半页投影
            shadePaint.setColor(Color.argb((int) (70 * t), 0, 0, 0));
            canvas.drawRect(x, mid, x + w, y + h, shadePaint);
            canvas.save();
            canvas.clipRect(x, mid, x + w, y + h);
            canvas.scale(1f, scale, cx, mid);
            drawCard(canvas, x, y, w, h, radius, target[index]);
            shadePaint.setColor(Color.argb((int) (185 * (1f - t)), 0, 0, 0));
            rect.set(x, y, x + w, y + h);
            canvas.drawRoundRect(rect, radius, radius, shadePaint);
            edgePaint.setColor(Color.argb((int) (75 * (1f - t)), 255, 255, 255));
            edgePaint.setStrokeWidth(Math.max(2f, h * 0.012f));
            canvas.drawLine(x + radius, mid, x + w - radius, mid, edgePaint);
            canvas.restore();
        }

        // 中缝
        drawSplit(canvas, x, y, w, h, radius);
    }

    /** 卡片中缝 + 上下页的细微高光，营造翻页质感 */
    private void drawSplit(Canvas canvas, float x, float y, float w, float h, float radius) {
        float mid = y + h / 2f;
        float lineH = Math.max(1.5f, h * 0.008f);
        float inset = Math.max(1.5f, radius * 0.08f);
        canvas.drawRect(x + inset, mid - lineH / 2f, x + w - inset, mid + lineH / 2f, splitPaint);
        edgePaint.setColor(0x14FFFFFF);
        edgePaint.setStrokeWidth(1f);
        canvas.drawLine(x + inset, mid - lineH * 1.8f, x + w - inset, mid - lineH * 1.8f, edgePaint);
    }

    private void drawCard(Canvas canvas, float x, float y, float w, float h, float radius, int value) {
        canvas.save();
        canvas.translate(x, y);
        rect.set(0, 0, w, h);
        cardPaint.setShader(getCardShader(h));
        canvas.drawRoundRect(rect, radius, radius, cardPaint);
        cardPaint.setShader(null);

        digitPaint.setTextSize(h * 0.72f);
        float baseline = h / 2f - (digitPaint.ascent() + digitPaint.descent()) / 2f;
        canvas.drawText(DIGITS[value], w / 2f, baseline, digitPaint);
        canvas.restore();
    }

    private void drawColon(Canvas canvas, float cx, float cy, float cardW) {
        float r = Math.max(2f, cardW * 0.052f);
        canvas.drawCircle(cx, cy - cardW * 0.16f, r, colonPaint);
        canvas.drawCircle(cx, cy + cardW * 0.16f, r, colonPaint);
    }

    private Shader getCardShader(float h) {
        if (cardShader == null || Math.abs(shaderHeight - h) > 0.5f) {
            cardShader = new LinearGradient(0f, 0f, 0f, h,
                    new int[]{0xFF2B303A, 0xFF1B1F26, 0xFF101317},
                    new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP);
            shaderHeight = h;
        }
        return cardShader;
    }
}
