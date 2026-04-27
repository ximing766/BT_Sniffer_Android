package com.cl.myapplication;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class GaugeView extends View {

    private Paint arcPaint;
    private Paint tickPaint;
    private Paint textPaint;
    private Paint pointerPaint;
    private Paint centerCirclePaint;
    private Paint valueTextPaint;
    private Paint titleTextPaint;

    private RectF arcRect;
    private Path pointerPath;

    private float currentValue = -100f; // RSSI value (-100 to 0)
    private float targetValue = -100f;
    private float minValue = -100f;
    private float maxValue = 0f;

    private String title = "RSSI";
    private String unit = "dBm";

    // 10 segments of colors from light blue to dark blue
    private final int[] segmentColors = {
            Color.parseColor("#E1F5FE"),
            Color.parseColor("#B3E5FC"),
            Color.parseColor("#81D4FA"),
            Color.parseColor("#4FC3F7"),
            Color.parseColor("#29B6F6"),
            Color.parseColor("#03A9F4"),
            Color.parseColor("#039BE5"),
            Color.parseColor("#0288D1"),
            Color.parseColor("#0277BD"),
            Color.parseColor("#01579B")
    };

    public GaugeView(Context context) {
        super(context);
        init();
    }

    public GaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public GaugeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);

        tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tickPaint.setColor(Color.parseColor("#424242"));
        tickPaint.setStrokeWidth(3f);

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.parseColor("#424242"));
        textPaint.setTextSize(36f);
        textPaint.setTextAlign(Paint.Align.CENTER);

        pointerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pointerPaint.setColor(Color.parseColor("#1565C0"));
        pointerPaint.setStyle(Paint.Style.FILL);

        centerCirclePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        centerCirclePaint.setColor(Color.WHITE);
        centerCirclePaint.setStyle(Paint.Style.FILL);

        valueTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        valueTextPaint.setColor(Color.parseColor("#1565C0"));
        valueTextPaint.setTextSize(80f);
        valueTextPaint.setTextAlign(Paint.Align.CENTER);
        valueTextPaint.setFakeBoldText(true);

        titleTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleTextPaint.setColor(Color.parseColor("#0277BD"));
        titleTextPaint.setTextSize(40f);
        titleTextPaint.setTextAlign(Paint.Align.CENTER);
        titleTextPaint.setFakeBoldText(true);

        arcRect = new RectF();
        pointerPath = new Path();
    }

    public void setTitle(String title) {
        this.title = title;
        invalidate();
    }

    public void setTargetValue(float value) {
        if (value < minValue) value = minValue;
        if (value > maxValue) value = maxValue;

        this.targetValue = value;

        ValueAnimator animator = ValueAnimator.ofFloat(currentValue, targetValue);
        animator.setDuration(400);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            currentValue = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        int cx = width / 2;
        int cy = height / 2 + 50;

        int radius = Math.min(width, height) / 2 - 60;
        float strokeWidth = radius * 0.2f;
        arcPaint.setStrokeWidth(strokeWidth);

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        // Draw segmented arc
        float startAngle = 140f;
        float sweepAngle = 260f;
        float segmentSweep = sweepAngle / segmentColors.length;

        for (int i = 0; i < segmentColors.length; i++) {
            arcPaint.setColor(segmentColors[i]);
            canvas.drawArc(arcRect, startAngle + i * segmentSweep, segmentSweep + 0.5f, false, arcPaint); // +0.5f to prevent gaps
        }

        // Draw ticks and labels
        int tickCount = 11;
        float tickSweep = sweepAngle / (tickCount - 1);
        float tickRadius = radius - strokeWidth / 2;
        float labelRadius = radius + strokeWidth;

        for (int i = 0; i < tickCount; i++) {
            float angle = startAngle + i * tickSweep;
            float rad = (float) Math.toRadians(angle);

            // Tick marks
            float startX = cx + (float) Math.cos(rad) * (radius - strokeWidth / 2);
            float startY = cy + (float) Math.sin(rad) * (radius - strokeWidth / 2);
            float stopX = cx + (float) Math.cos(rad) * (radius + strokeWidth / 2);
            float stopY = cy + (float) Math.sin(rad) * (radius + strokeWidth / 2);
            canvas.drawLine(startX, startY, stopX, stopY, tickPaint);

            // Labels
            int labelValue = (int) (minValue + i * ((maxValue - minValue) / (tickCount - 1)));
            float textX = cx + (float) Math.cos(rad) * labelRadius;
            float textY = cy + (float) Math.sin(rad) * labelRadius + 12; // Adjust for text baseline
            canvas.drawText(String.valueOf(labelValue), textX, textY, textPaint);
        }

        // Draw texts
        canvas.drawText(title, cx, cy - radius * 0.3f, titleTextPaint);
        canvas.drawText((int) currentValue + " " + unit, cx, cy + radius * 0.6f, valueTextPaint);

        // Draw pointer
        float valueRatio = (currentValue - minValue) / (maxValue - minValue);
        float pointerAngle = startAngle + valueRatio * sweepAngle;
        drawPointer(canvas, cx, cy, radius * 0.75f, pointerAngle);
    }

    private void drawPointer(Canvas canvas, int cx, int cy, float length, float angle) {
        canvas.save();
        // 在Android中，0度默认是水平向右(3点钟方向)。
        // 我们的angle是以水平向右为0度计算出来的（因为使用了Math.cos和Math.sin的极坐标系），
        // 并且我们希望指针尖端（原本画在Y轴负方向即12点钟方向）旋转到这个angle位置。
        // 所以，我们需要把12点钟方向（即-90度）转到angle度，旋转的角度差是 angle - (-90) = angle + 90
        canvas.rotate(angle + 90, cx, cy);

        float baseRadius = length * 0.15f;

        pointerPath.reset();
        pointerPath.moveTo(cx, cy - length);
        pointerPath.lineTo(cx + baseRadius, cy);
        pointerPath.arcTo(new RectF(cx - baseRadius, cy - baseRadius, cx + baseRadius, cy + baseRadius), 0, 180);
        pointerPath.close();

        canvas.drawPath(pointerPath, pointerPaint);

        // Draw white circle in center
        canvas.drawCircle(cx, cy, baseRadius * 0.4f, centerCirclePaint);

        canvas.restore();
    }
}
