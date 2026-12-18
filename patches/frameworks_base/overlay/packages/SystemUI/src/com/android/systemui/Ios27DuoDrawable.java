/*
 * Copyright (C) 2026 Nusantara 10 LTS dreamlte (@admsoloraya)
 *
 * Unified iOS 27 (iPhone Duo-Only) circular status bar indicator:
 *   - Outer 248-degree rounded arc: live battery percentage (charging/low/power-save accents)
 *   - Center glyph: live Wi-Fi strength (dot + 2 rounded arcs), cellular data label (LTE/4G/3G), or Airplane
 *   - Bottom 4 curved dots: live cellular signal bars (0..4) completing the circular contour
 */
package com.android.systemui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class Ios27DuoDrawable extends Drawable {

    private static final float RING_START_ANGLE = 146f;
    private static final float RING_SWEEP_MAX = 248f;
    private static final float[] DOT_ANGLES_DEG = {122.0f, 100.7f, 79.3f, 58.0f};

    private static final int LOW_BATTERY_THRESHOLD = 15;

    private static final int COLOR_CHARGING_DARK_BAR = 0xFF34C759;
    private static final int COLOR_CHARGING_LIGHT_BAR = 0xFF248A3D;
    private static final int COLOR_LOW_DARK_BAR = 0xFFFF3B30;
    private static final int COLOR_LOW_LIGHT_BAR = 0xFFD70015;
    private static final int COLOR_POWERSAVE_DARK_BAR = 0xFFFFCC00;
    private static final int COLOR_POWERSAVE_LIGHT_BAR = 0xFFD97706;

    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mWifiArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mArcRect = new RectF();
    private final RectF mWifiRect = new RectF();
    private final Path mAirplanePath = new Path();

    private final int mIntrinsicSize;

    private int mForegroundColor = Color.WHITE;
    private int mTrackColor = 0x4CFFFFFF;
    private boolean mIsLightStatusBar = false;

    private int mBatteryLevel = 100;
    private boolean mCharging = false;
    private boolean mPowerSave = false;

    private boolean mWifiVisible = false;
    private int mWifiLevel = 0;

    private int mMobileLevel = 0;
    private String mDataLabel = "";

    private boolean mAirplaneMode = false;

    public Ios27DuoDrawable(Context context) {
        mIntrinsicSize = context.getResources().getDimensionPixelSize(
                R.dimen.status_bar_battery_ios27_duo_size);

        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeCap(Paint.Cap.ROUND);
        mRingPaint.setStrokeJoin(Paint.Join.ROUND);

        mFillPaint.setStyle(Paint.Style.FILL);

        mWifiArcPaint.setStyle(Paint.Style.STROKE);
        mWifiArcPaint.setStrokeCap(Paint.Cap.ROUND);
        mWifiArcPaint.setStrokeJoin(Paint.Join.ROUND);

        mTextPaint.setTextAlign(Paint.Align.CENTER);
        mTextPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
    }

    public void setBatteryLevel(int level) {
        int clamped = Math.max(0, Math.min(100, level));
        if (mBatteryLevel != clamped) {
            mBatteryLevel = clamped;
            invalidateSelf();
        }
    }

    public void setCharging(boolean charging) {
        if (mCharging != charging) {
            mCharging = charging;
            invalidateSelf();
        }
    }

    public void setPowerSaveEnabled(boolean powerSave) {
        if (mPowerSave != powerSave) {
            mPowerSave = powerSave;
            invalidateSelf();
        }
    }

    public void setWifiState(boolean visible, int level) {
        int clamped = Math.max(0, Math.min(4, level));
        if (mWifiVisible != visible || mWifiLevel != clamped) {
            mWifiVisible = visible;
            mWifiLevel = clamped;
            invalidateSelf();
        }
    }

    public void setMobileState(int level, @Nullable String dataLabel) {
        int clamped = Math.max(0, Math.min(4, level));
        String cleanLabel = dataLabel == null ? "" : dataLabel;
        if (mMobileLevel != clamped || !TextUtils.equals(mDataLabel, cleanLabel)) {
            mMobileLevel = clamped;
            mDataLabel = cleanLabel;
            invalidateSelf();
        }
    }

    public void setAirplaneMode(boolean airplaneMode) {
        if (mAirplaneMode != airplaneMode) {
            mAirplaneMode = airplaneMode;
            invalidateSelf();
        }
    }

    public void setColors(int foregroundColor, int backgroundColor, int singleToneColor) {
        int primary = singleToneColor != 0 ? singleToneColor : foregroundColor;
        int r = Color.red(primary);
        int g = Color.green(primary);
        int b = Color.blue(primary);
        int a = Color.alpha(primary);
        if (a == 0) {
            a = 255;
        }
        int fg = Color.argb(a, r, g, b);
        double lum = 0.299 * r + 0.587 * g + 0.114 * b;
        boolean lightBar = lum < 128.0;
        int trackAlpha = Math.round((lightBar ? 70f : 76f) * (a / 255f));
        int track = Color.argb(trackAlpha, r, g, b);

        if (mForegroundColor != fg || mTrackColor != track || mIsLightStatusBar != lightBar) {
            mForegroundColor = fg;
            mTrackColor = track;
            mIsLightStatusBar = lightBar;
            invalidateSelf();
        }
    }

    private int resolveBatteryArcColor() {
        int alpha = Color.alpha(mForegroundColor);
        int base;
        if (mCharging) {
            base = mIsLightStatusBar ? COLOR_CHARGING_LIGHT_BAR : COLOR_CHARGING_DARK_BAR;
        } else if (mBatteryLevel <= LOW_BATTERY_THRESHOLD) {
            base = mIsLightStatusBar ? COLOR_LOW_LIGHT_BAR : COLOR_LOW_DARK_BAR;
        } else if (mPowerSave) {
            base = mIsLightStatusBar ? COLOR_POWERSAVE_LIGHT_BAR : COLOR_POWERSAVE_DARK_BAR;
        } else {
            return mForegroundColor;
        }
        return Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect bounds = getBounds();
        final float w = bounds.width();
        final float h = bounds.height();
        final float size = Math.min(w, h);
        if (size <= 0f) {
            return;
        }

        final float cx = bounds.exactCenterX();
        final float cy = bounds.top + h * 0.49f;
        final float radius = size * 0.405f;
        final float ringStroke = Math.max(1.5f, size * 0.080f);

        // 1. Outer battery arc (subtle background track + active live sweep)
        mRingPaint.setStrokeWidth(ringStroke);
        mArcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        mRingPaint.setColor(mTrackColor);
        canvas.drawArc(mArcRect, RING_START_ANGLE, RING_SWEEP_MAX, false, mRingPaint);

        if (mBatteryLevel > 0) {
            float sweep = RING_SWEEP_MAX * (mBatteryLevel / 100f);
            mRingPaint.setColor(resolveBatteryArcColor());
            canvas.drawArc(mArcRect, RING_START_ANGLE, sweep, false, mRingPaint);
        }

        // 2. Bottom 4 curved cellular signal dots continuing the circular contour
        final float dotRadius = Math.max(1.0f, size * 0.050f);
        for (int i = 0; i < DOT_ANGLES_DEG.length; i++) {
            double rad = Math.toRadians(DOT_ANGLES_DEG[i]);
            float dx = cx + (float) (radius * Math.cos(rad));
            float dy = cy + (float) (radius * Math.sin(rad));
            boolean lit = !mAirplaneMode && i < mMobileLevel;
            mFillPaint.setColor(lit ? mForegroundColor : mTrackColor);
            canvas.drawCircle(dx, dy, dotRadius, mFillPaint);
        }

        // 3. Center emblem: Airplane > Wi-Fi > Mobile Data label > dimmed Wi-Fi
        if (mAirplaneMode) {
            drawAirplane(canvas, cx, cy, size);
        } else if (mWifiVisible) {
            drawWifiGlyph(canvas, cx, cy, size, mWifiLevel, false);
        } else if (!TextUtils.isEmpty(mDataLabel)) {
            drawDataLabel(canvas, cx, cy, size, mDataLabel);
        } else {
            drawWifiGlyph(canvas, cx, cy, size, 0, true);
        }
    }

    private void drawWifiGlyph(Canvas canvas, float cx, float cy, float size,
            int wifiLevel, boolean allDimmed) {
        final float wCy = cy + size * 0.115f;
        final float wDotR = Math.max(1.0f, size * 0.052f);
        final float wStroke = Math.max(1.4f, size * 0.068f);

        mWifiArcPaint.setStrokeWidth(wStroke);

        // Bottom Wi-Fi dot (tier 1)
        mFillPaint.setColor((!allDimmed && wifiLevel >= 1) ? mForegroundColor : mTrackColor);
        canvas.drawCircle(cx, wCy, wDotR, mFillPaint);

        // Inner Wi-Fi arc (tier 2)
        float innerR = size * 0.145f;
        mWifiRect.set(cx - innerR, wCy - innerR, cx + innerR, wCy + innerR);
        mWifiArcPaint.setColor((!allDimmed && wifiLevel >= 2) ? mForegroundColor : mTrackColor);
        canvas.drawArc(mWifiRect, 226f, 88f, false, mWifiArcPaint);

        // Outer Wi-Fi arc (tier 3 & 4)
        float outerR = size * 0.255f;
        mWifiRect.set(cx - outerR, wCy - outerR, cx + outerR, wCy + outerR);
        mWifiArcPaint.setColor((!allDimmed && wifiLevel >= 3) ? mForegroundColor : mTrackColor);
        canvas.drawArc(mWifiRect, 225f, 90f, false, mWifiArcPaint);
    }

    private void drawDataLabel(Canvas canvas, float cx, float cy, float size, String label) {
        float scale = label.length() >= 4 ? 0.18f : (label.length() == 3 ? 0.21f : 0.25f);
        mTextPaint.setTextSize(size * scale);
        mTextPaint.setColor(mForegroundColor);
        Paint.FontMetrics fm = mTextPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f - size * 0.02f;
        canvas.drawText(label, cx, baseline, mTextPaint);
    }

    private void drawAirplane(Canvas canvas, float cx, float cy, float size) {
        float u = size * 0.022f;
        mAirplanePath.reset();
        // Horizontal nose-right compact airplane silhouette
        mAirplanePath.moveTo(cx + 8.0f * u, cy);
        mAirplanePath.lineTo(cx + 5.0f * u, cy - 1.4f * u);
        mAirplanePath.lineTo(cx + 1.5f * u, cy - 1.4f * u);
        mAirplanePath.lineTo(cx - 2.2f * u, cy - 7.8f * u);
        mAirplanePath.lineTo(cx - 4.0f * u, cy - 7.8f * u);
        mAirplanePath.lineTo(cx - 1.8f * u, cy - 1.4f * u);
        mAirplanePath.lineTo(cx - 5.8f * u, cy - 1.4f * u);
        mAirplanePath.lineTo(cx - 7.8f * u, cy - 3.6f * u);
        mAirplanePath.lineTo(cx - 9.0f * u, cy - 3.6f * u);
        mAirplanePath.lineTo(cx - 7.6f * u, cy);
        mAirplanePath.lineTo(cx - 9.0f * u, cy + 3.6f * u);
        mAirplanePath.lineTo(cx - 7.8f * u, cy + 3.6f * u);
        mAirplanePath.lineTo(cx - 5.8f * u, cy + 1.4f * u);
        mAirplanePath.lineTo(cx - 1.8f * u, cy + 1.4f * u);
        mAirplanePath.lineTo(cx - 4.0f * u, cy + 7.8f * u);
        mAirplanePath.lineTo(cx - 2.2f * u, cy + 7.8f * u);
        mAirplanePath.lineTo(cx + 1.5f * u, cy + 1.4f * u);
        mAirplanePath.lineTo(cx + 5.0f * u, cy + 1.4f * u);
        mAirplanePath.close();

        mFillPaint.setColor(mForegroundColor);
        canvas.drawPath(mAirplanePath, mFillPaint);
    }

    @Override
    public int getIntrinsicWidth() {
        return mIntrinsicSize;
    }

    @Override
    public int getIntrinsicHeight() {
        return mIntrinsicSize;
    }

    @Override
    public void setAlpha(int alpha) {
        mRingPaint.setAlpha(alpha);
        mFillPaint.setAlpha(alpha);
        mWifiArcPaint.setAlpha(alpha);
        mTextPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mRingPaint.setColorFilter(colorFilter);
        mFillPaint.setColorFilter(colorFilter);
        mWifiArcPaint.setColorFilter(colorFilter);
        mTextPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
