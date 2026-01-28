package com.cl.myapplication;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

public class RadarView extends View {

    private Paint mGridPaint;
    private Paint mAxisPaint;
    private Paint mTextPaint;
    private Paint mTargetPaint;
    private Paint mTargetLinePaint;
    private Paint mAnchorPaint;
    private Paint mBackgroundPaint;
    private Paint mScanPaint;

    private float mAngle = 0f;
    private float mDistanceCm = 0f; // Distance in CM
    private boolean mHasTarget = false;

    // Config
    private float mMaxDistCm = 700f; // Max distance to show (7m)
    private float mAnchorSpacingCm = 10f; // Distance between A and B
    
    // Animation
    private float mScanAngle = 0f;
    private ValueAnimator mScanAnimator;
    private ValueAnimator mAngleAnimator;
    private ValueAnimator mDistAnimator; // [新增] 距离动画
    
    // Display values (animated)
    private float mDisplayedAngle = 0f;
    private float mDisplayedDistCm = 0f;
    
    // Target values (raw)
    private float mTargetAngle = 0f;
    private float mTargetDistCm = 0f;

    public RadarView(Context context) {
        super(context);
        init();
    }

    public RadarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public RadarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        // 1. Background (Radial Gradient for "Radar" depth)
        mBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mBackgroundPaint.setStyle(Paint.Style.FILL);

        // 2. Grid (Cyan/Teal, thinner)
        mGridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mGridPaint.setColor(Color.parseColor("#4000E5FF")); // Cyan with low alpha
        mGridPaint.setStyle(Paint.Style.STROKE);
        mGridPaint.setStrokeWidth(2f);
        mGridPaint.setPathEffect(new DashPathEffect(new float[]{10, 10}, 0));

        // 3. Axis
        mAxisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mAxisPaint.setColor(Color.parseColor("#30FFFFFF"));
        mAxisPaint.setStyle(Paint.Style.STROKE);
        mAxisPaint.setStrokeWidth(2f);
        mAxisPaint.setPathEffect(new DashPathEffect(new float[]{20, 20}, 0));

        // 4. Text
        mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTextPaint.setColor(Color.parseColor("#80FFFFFF"));
        mTextPaint.setTextSize(32f);
        mTextPaint.setTextAlign(Paint.Align.LEFT);

        // 5. Target Point (Glowing effect)
        mTargetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTargetPaint.setColor(Color.parseColor("#00E5FF")); // Cyan
        mTargetPaint.setStyle(Paint.Style.FILL);
        mTargetPaint.setShadowLayer(10f, 0, 0, Color.parseColor("#00E5FF"));

        // 6. Target Line
        mTargetLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTargetLinePaint.setColor(Color.parseColor("#8000E5FF"));
        mTargetLinePaint.setStyle(Paint.Style.STROKE);
        mTargetLinePaint.setStrokeWidth(3f);

        // 7. Anchors
        mAnchorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mAnchorPaint.setColor(Color.WHITE);
        mAnchorPaint.setStyle(Paint.Style.FILL);
        
        // 8. Scanning Effect
        mScanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mScanPaint.setStyle(Paint.Style.FILL);

        // Start Animation
        startScanAnimation();
    }
    
    private void startScanAnimation() {
        mScanAnimator = ValueAnimator.ofFloat(0f, 360f);
        mScanAnimator.setDuration(3000); // 3 seconds per rotation
        mScanAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mScanAnimator.setInterpolator(new LinearInterpolator());
        mScanAnimator.addUpdateListener(animation -> {
            mScanAngle = (float) animation.getAnimatedValue();
            invalidate();
        });
        mScanAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        
        // Update Gradients based on size
        // Background Radial Gradient: Dark Blue to Black
        RadialGradient bgGradient = new RadialGradient(w / 2f, h, Math.max(w, h),
                new int[]{Color.parseColor("#1A237E"), Color.parseColor("#000000")},
                null, Shader.TileMode.CLAMP);
        mBackgroundPaint.setShader(bgGradient);
        
        // Scan Gradient (Sweep)
        // Transparent to Cyan
        SweepGradient scanGradient = new SweepGradient(w / 2f, h - 50f,
                new int[]{Color.TRANSPARENT, Color.parseColor("#2000E5FF")},
                new float[]{0f, 1f});
        mScanPaint.setShader(scanGradient);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mScanAnimator != null) mScanAnimator.cancel();
        if (mAngleAnimator != null) mAngleAnimator.cancel();
        if (mDistAnimator != null) mDistAnimator.cancel();
    }

    /**
     * Update target position
     * @param targetAngle Degrees, positive = right
     * @param distanceMeters Distance in meters
     */
    public void updateTarget(float targetAngle, float distanceMeters) {
        float newDistCm = distanceMeters * 100f;
        mHasTarget = true;
        
        // 1. Angle Animation (Existing logic optimized)
        // Normalize angles to 0-360 for consistent math
        float currentAngle = mDisplayedAngle;
        float diff = targetAngle - currentAngle;
        while (diff < -180) diff += 360;
        while (diff > 180) diff -= 360;
        float optimizedTargetAngle = currentAngle + diff;

        if (Math.abs(optimizedTargetAngle - currentAngle) > 0.5f) {
            if (mAngleAnimator != null && mAngleAnimator.isRunning()) {
                mAngleAnimator.cancel();
            }
            mAngleAnimator = ValueAnimator.ofFloat(currentAngle, optimizedTargetAngle);
            mAngleAnimator.setDuration(300);
            mAngleAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
            mAngleAnimator.addUpdateListener(animation -> {
                mDisplayedAngle = (float) animation.getAnimatedValue();
                invalidate();
            });
            mAngleAnimator.start();
        } else {
            mDisplayedAngle = targetAngle;
        }

        // 2. Distance Animation (New logic)
        if (Math.abs(newDistCm - mDisplayedDistCm) > 1.0f) { // Only animate if change > 1cm
            if (mDistAnimator != null && mDistAnimator.isRunning()) {
                mDistAnimator.cancel();
            }
            mDistAnimator = ValueAnimator.ofFloat(mDisplayedDistCm, newDistCm);
            mDistAnimator.setDuration(300);
            mDistAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
            mDistAnimator.addUpdateListener(animation -> {
                mDisplayedDistCm = (float) animation.getAnimatedValue();
                invalidate();
            });
            mDistAnimator.start();
        } else {
            mDisplayedDistCm = newDistCm;
            invalidate();
        }
        
        // Update raw target values
        mTargetAngle = targetAngle;
        mTargetDistCm = newDistCm;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        float cx = w / 2f;
        float cy = h - 50f; // Origin Y (bottom with padding)

        // 0. Draw Background
        canvas.drawRect(0, 0, w, h, mBackgroundPaint);

        // Calculate Scale
        float availableHeight = cy - 50f; 
        float scale = availableHeight / mMaxDistCm;

        // 1. Draw Axis
        canvas.drawLine(cx, 0, cx, cy, mAxisPaint); // Vertical center line
        canvas.drawLine(0, cy, w, cy, mAxisPaint);  // Horizontal baseline

        // 2. Draw Distance Grid (100cm steps)
        for (int d = 100; d <= mMaxDistCm; d += 100) {
            float r = d * scale;
            canvas.drawCircle(cx, cy, r, mGridPaint);
            
            // Draw text
            if (d % 200 == 0) { // Show text every 2m to reduce clutter
                canvas.drawText(d + "cm", cx + 5, cy - r - 5, mTextPaint);
            }
        }

        // 3. Draw Scan Effect
        canvas.save();
        canvas.rotate(mScanAngle, cx, cy);
        canvas.drawCircle(cx, cy, mMaxDistCm * scale, mScanPaint);
        canvas.restore();


        // 4. Draw Anchors (A and B)
        float halfSpacing = (mAnchorSpacingCm / 2f) * scale;
        float ax = cx - halfSpacing;
        float bx = cx + halfSpacing;
        
        canvas.drawCircle(ax, cy, 6f, mAnchorPaint);
        canvas.drawText("A", ax - 10, cy + 30, mTextPaint);
        
        canvas.drawCircle(bx, cy, 6f, mAnchorPaint);
        canvas.drawText("B", bx - 10, cy + 30, mTextPaint);

        // 5. Draw Target (Use Animated Values)
        if (mHasTarget) {
            double rad = Math.toRadians(mDisplayedAngle);
            float tx = cx + (float) (mDisplayedDistCm * Math.sin(rad) * scale);
            float ty = cy - (float) (mDisplayedDistCm * Math.cos(rad) * scale);

            // Draw line from origin to target
            canvas.drawLine(cx, cy, tx, ty, mTargetLinePaint);

            // Draw target dot
            canvas.drawCircle(tx, ty, 15f, mTargetPaint);
            
            // Draw ripple effect (simple concentric circles)
            mTargetPaint.setAlpha(100);
            canvas.drawCircle(tx, ty, 25f, mTargetPaint);
            mTargetPaint.setAlpha(255);

            // Draw info text near target
            // Normalize angle to -180 to 180 for display
            float displayAngle = mDisplayedAngle;
            while (displayAngle > 180) displayAngle -= 360;
            while (displayAngle < -180) displayAngle += 360;
            
            String info = String.format("θ: %.1f°  D: %.1fcm", displayAngle, mDisplayedDistCm);
            float textX = tx + 30;
            float textY = ty;
            
            // Ensure text doesn't go off screen
            if (textX > w - 200) textX = tx - 220;
            
            canvas.drawText(info, textX, textY, mTextPaint);
        }
    }
}
