package com.cl.myapplication;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.greenrobot.eventbus.EventBus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SnifferPageManager {

    private final Activity mActivity;
    private final View mRootView;
    private SnifferDeviceAdapter mAdapter;
    private BleDevice mSelectedDevice;

    private TextView tvTargetName, tvTargetMac, tvTargetRssiA, tvTargetRssiB, tvTargetFpsA, tvTargetFpsB;
    private RadarView mRadarView;

    private Handler mBuzzerHandler = new Handler(Looper.getMainLooper());
    private int mCurrentBuzzerState = 0; // 0: OFF, 1: ON, 2: INTERMITTENT
    private static final int STATE_OFF = 0;
    private static final int STATE_ON = 1;
    private static final int STATE_INTERMITTENT = 2;

    private static final long DEVICE_TIMEOUT_MS = 30000; // BM 30 seconds timeout

    private final Runnable mTimeoutCheckRunnable = new Runnable() {
        @Override
        public void run() {
            if (mAdapter != null) {
                boolean anyRemoved = mAdapter.removeTimedOutDevices(DEVICE_TIMEOUT_MS);
                if (anyRemoved) {
                    // Check if current selected device was removed
                    checkSelectedDeviceStatus();
                }
            }
            mBuzzerHandler.postDelayed(this, 2000); // Check every 2 seconds
        }
    };

    private void checkSelectedDeviceStatus() {
        if (mSelectedDevice != null) {
            long now = System.currentTimeMillis();
            if (now - mSelectedDevice.lastUpdate > DEVICE_TIMEOUT_MS) {
                // Device is offline
                updateTargetView();
            }
        }
    }

    private Runnable mIntermittentRunnable = new Runnable() {
        @Override
        public void run() {
            if (mCurrentBuzzerState != STATE_INTERMITTENT) return;
            if (mActivity.isFinishing()) {
                setBuzzerState(STATE_OFF);
                return;
            }

            BuzzerUtil.setBuzzer(true);
            mBuzzerHandler.postDelayed(() -> {
                if (mCurrentBuzzerState == STATE_INTERMITTENT) {
                    BuzzerUtil.setBuzzer(false);
                }
            }, 100); // Short beep for "light" effect

            mBuzzerHandler.postDelayed(this, 1000); // 1s interval
        }
    };

    private void setBuzzerState(int state) {
        if (mCurrentBuzzerState == state) return;

        mCurrentBuzzerState = state;
        mBuzzerHandler.removeCallbacks(mIntermittentRunnable);

        if (state == STATE_ON) {
            BuzzerUtil.setBuzzer(true);
        } else if (state == STATE_OFF) {
            BuzzerUtil.setBuzzer(false);
        } else if (state == STATE_INTERMITTENT) {
            mIntermittentRunnable.run();
        }
    }

    // Regex patterns
    private static final Pattern PATTERN_MAC = Pattern.compile("MAC=([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5})");
    private static final Pattern PATTERN_ID = Pattern.compile("ID=([^\\s,]+)");
    private static final Pattern PATTERN_RSSI = Pattern.compile("rssi\\s*=\\s*(-?\\d+\\.?\\d*)");
    private static final Pattern PATTERN_DIST = Pattern.compile("dist\\s*=\\s*(\\d+\\.?\\d*)");
    private static final Pattern PATTERN_NAME = Pattern.compile("Name\\s*=\\s*(.*?)(?:,|$)");

    public SnifferPageManager(Activity activity, View rootView) {
        this.mActivity = activity;
        this.mRootView = rootView;
        initViews();
    }

    private void initViews() {
        RecyclerView rvDevices = mRootView.findViewById(R.id.rv_devices);
        rvDevices.setLayoutManager(new LinearLayoutManager(mActivity));
        mAdapter = new SnifferDeviceAdapter();
        mAdapter.setHasStableIds(true); // 开启 Stable IDs 优化点击和动画
        rvDevices.setAdapter(mAdapter);
        
        // 关闭默认动画以减少闪烁
        RecyclerView.ItemAnimator animator = rvDevices.getItemAnimator();
        if (animator instanceof androidx.recyclerview.widget.SimpleItemAnimator) {
            ((androidx.recyclerview.widget.SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
        }

        tvTargetName = mRootView.findViewById(R.id.tv_target_name);
        tvTargetMac = mRootView.findViewById(R.id.tv_target_mac);
        tvTargetRssiA = mRootView.findViewById(R.id.tv_target_rssi_a);
        tvTargetRssiB = mRootView.findViewById(R.id.tv_target_rssi_b);
        tvTargetFpsA = mRootView.findViewById(R.id.tv_target_fps_a);
        tvTargetFpsB = mRootView.findViewById(R.id.tv_target_fps_b);
        mRadarView = mRootView.findViewById(R.id.radar_view);

        mAdapter.setOnDeviceClickListener(device -> {
            if (mSelectedDevice != null && mSelectedDevice.mac.equals(device.mac)) {
                // If clicked on already selected device, deselect it
                mSelectedDevice = null;
                mAdapter.setSelectedMac(null);
                // Clear target view UI
                tvTargetName.setText("Name");
                tvTargetMac.setText("MAC / ID");
                tvTargetRssiA.setText("RSSI A: --");
                tvTargetRssiB.setText("RSSI B: --");
                tvTargetFpsA.setText("FPS A: 0");
                tvTargetFpsB.setText("FPS B: 0");
                if (mRadarView != null) {
                    mRadarView.updateTarget(0, 0);
                }
                setBuzzerState(STATE_OFF);
            } else {
                // Select new device
                mSelectedDevice = device;
                mAdapter.setSelectedMac(device.mac);
                updateTargetView();
            }
        });

        mAdapter.setOnDeviceLongClickListener(device -> {
            if (mActivity instanceof MultiSerialPortActivity) {
                // Update selected device immediately before switching tab
                mSelectedDevice = device;
                mAdapter.setSelectedMac(device.mac);
                updateTargetView();
                
                // Switch to RSSI tab (index 2)
                ((MultiSerialPortActivity) mActivity).switchPage(2);
            }
            return true;
        });

        // Start timeout check
        mBuzzerHandler.postDelayed(mTimeoutCheckRunnable, 5000);
    }

    public void onSerialData(int portIndex, String data) {
        // Data might come in chunks, but assuming line based or sufficient chunks for regex.
        // For simplicity, we process what we get. Ideally should buffer by lines.
        // The log shows "ID=..." lines.
        
        String[] lines = data.split("\n");
        for (String line : lines) {
            parseLine(portIndex, line);
        }
    }

    private void parseLine(int portIndex, String line) {
        Matcher macMatcher = PATTERN_MAC.matcher(line);
        if (!macMatcher.find()) return;
        String mac = macMatcher.group(1);

        Matcher rssiMatcher = PATTERN_RSSI.matcher(line);
        int rssi = -100;
        if (rssiMatcher.find()) {
            try {
                rssi = (int) Float.parseFloat(rssiMatcher.group(1));
            } catch (NumberFormatException e) {
                e.printStackTrace();
            }
        }

        Matcher distMatcher = PATTERN_DIST.matcher(line);
        float dist = -1; // Sentinel value indicating not found
        if (distMatcher.find()) {
            try {
                dist = Float.parseFloat(distMatcher.group(1));
            } catch (NumberFormatException e) {
                e.printStackTrace();
            }
        }

        Matcher nameMatcher = PATTERN_NAME.matcher(line);
        String name = "Unknown";
        if (nameMatcher.find()) {
            name = nameMatcher.group(1).trim();
        }

        String deviceId = null;
        Matcher idMatcher = PATTERN_ID.matcher(line);
        if (idMatcher.find()) {
            deviceId = idMatcher.group(1).trim();
        }

        // Create or Update Device
        BleDevice temp = new BleDevice(mac, name);
        temp.deviceId = deviceId;
        temp.distance = -1; // Initialize as invalid
        temp.distA = -1;
        temp.distB = -1;
        
        if (portIndex == 1) { // Port 1 (Serial A)
            temp.rssiA = rssi;
            if (dist >= 0) {
                temp.distA = dist;
            }
        } else { // Port 2 (Serial B)
            temp.rssiB = rssi;
            if (dist >= 0) {
                temp.distB = dist;
            }
        }
        
        // Update on UI Thread
        final float finalDist = dist;
        mActivity.runOnUiThread(() -> {
            mAdapter.updateDevice(temp);
            EventBus.getDefault().post(new RssiUpdateEvent(mac, temp.rssiA, temp.rssiB, temp.distA, temp.distB));
            if (mSelectedDevice != null && mSelectedDevice.mac.equals(mac)) {
                // Update selected device instance reference from adapter to keep latest data
                // But here we just update fields of local mSelectedDevice or fetch from adapter
                if (portIndex == 1) {
                    mSelectedDevice.rssiA = temp.rssiA;
                    mSelectedDevice.hasNewRssiA = true;
                    if (temp.distA >= 0) {
                        mSelectedDevice.distA = temp.distA;
                    }
                } else {
                    mSelectedDevice.rssiB = temp.rssiB;
                    mSelectedDevice.hasNewRssiB = true;
                    if (temp.distB >= 0) {
                        mSelectedDevice.distB = temp.distB;
                    }
                }
                
                if (temp.deviceId != null) {
                    mSelectedDevice.deviceId = temp.deviceId;
                }

                // Recalculate Average for Selected Device
                if (mSelectedDevice.distA >= 0 && mSelectedDevice.distB >= 0) {
                    mSelectedDevice.distance = (mSelectedDevice.distA + mSelectedDevice.distB) / 2.0f;
                } else if (mSelectedDevice.distA >= 0) {
                    mSelectedDevice.distance = mSelectedDevice.distA;
                } else if (mSelectedDevice.distB >= 0) {
                    mSelectedDevice.distance = mSelectedDevice.distB;
                }
                
                updateTargetView();
            }
        });
    }

    private long lastUiUpdateTime = 0;
    private static final long UI_UPDATE_INTERVAL_MS = 33; // ~30 FPS

    private void updateTargetView() {
        if (mSelectedDevice == null) return;

        long now = System.currentTimeMillis();
        // Throttle UI updates to ~30 FPS to save CPU
        if (now - lastUiUpdateTime < UI_UPDATE_INTERVAL_MS) {
            return;
        }
        lastUiUpdateTime = now;

        boolean isOffline = (now - mSelectedDevice.lastUpdate) > DEVICE_TIMEOUT_MS;

        if (isOffline) {
            tvTargetName.setText(mSelectedDevice.name + " [Disconnected]");
            tvTargetMac.setText(mSelectedDevice.mac);
            tvTargetRssiA.setText("RSSI A: --");
            tvTargetRssiB.setText("RSSI B: --");
            tvTargetFpsA.setText("FPS A: 0");
            tvTargetFpsB.setText("FPS B: 0");
            setBuzzerState(STATE_OFF);
            return;
        }

        tvTargetName.setText(mSelectedDevice.name);
        tvTargetMac.setText(mSelectedDevice.mac);

        // Calculate and update FPS A
        if (mSelectedDevice.hasNewRssiA) {
            mSelectedDevice.frameCountA++;
        }
        if (now - mSelectedDevice.lastFpsTimeA >= 1000) {
            mSelectedDevice.currentFpsA = mSelectedDevice.frameCountA;
            mSelectedDevice.frameCountA = 0;
            mSelectedDevice.lastFpsTimeA = now;
        }
        tvTargetFpsA.setText(String.format("FPS A: %d", mSelectedDevice.currentFpsA));

        // Calculate and update FPS B
        if (mSelectedDevice.hasNewRssiB) {
            mSelectedDevice.frameCountB++;
        }
        if (now - mSelectedDevice.lastFpsTimeB >= 1000) {
            mSelectedDevice.currentFpsB = mSelectedDevice.frameCountB;
            mSelectedDevice.frameCountB = 0;
            mSelectedDevice.lastFpsTimeB = now;
        }
        tvTargetFpsB.setText(String.format("FPS B: %d", mSelectedDevice.currentFpsB));

        // BM:Buzzer Control
        SharedPreferences prefs = mActivity.getSharedPreferences("AppConfig", Context.MODE_PRIVATE);
        boolean isBuzzerEnabled = prefs.getBoolean("pref_buzzer_enabled", true);

        if (isBuzzerEnabled && mSelectedDevice.distA >= 0 && mSelectedDevice.distB >= 0) {
            int targetState = STATE_OFF;
            if (mSelectedDevice.distance < 1.0f) {
                targetState = STATE_ON;
            } else if (mSelectedDevice.distance < 2.0f) {
                targetState = STATE_INTERMITTENT;
            }
            setBuzzerState(targetState);
        } else {
            setBuzzerState(STATE_OFF);
        }

        // Calculate Angle
        // Only calculate if BOTH RSSI values have been updated in this cycle
        if (mSelectedDevice.rssiA != -100 && mSelectedDevice.rssiB != -100 
                && mSelectedDevice.hasNewRssiA && mSelectedDevice.hasNewRssiB) {
            
            // BM: RSSI Jump Detection (Difference > 25dB)
            if (Math.abs(mSelectedDevice.rssiA - mSelectedDevice.rssiB) > 25) {
                // Log to CSV
                CsvLogger.logRssi(mSelectedDevice.rssiA, mSelectedDevice.rssiB, true);

                if (mSelectedDevice.lastValidRssiA != -100) {
                    mSelectedDevice.rssiA = mSelectedDevice.lastValidRssiA;
                    mSelectedDevice.rssiB = mSelectedDevice.lastValidRssiB;
                }
                mSelectedDevice.hasNewRssiA = false;
                mSelectedDevice.hasNewRssiB = false;
                
                // Show info with restored values
                tvTargetRssiA.setText(String.format("RSSI A: %d", mSelectedDevice.rssiA));
                tvTargetRssiB.setText(String.format("RSSI B: %d (Skip)", mSelectedDevice.rssiB));
                return;
            }

            // Normal update: save as last valid
            CsvLogger.logRssi(mSelectedDevice.rssiA, mSelectedDevice.rssiB, false);
            mSelectedDevice.lastValidRssiA = mSelectedDevice.rssiA;
            mSelectedDevice.lastValidRssiB = mSelectedDevice.rssiB;
            
            float distCm = mSelectedDevice.distance * 100.0f;
            float angle = RssiDirNative.getInstance().estimateAngle(
                    (float) mSelectedDevice.rssiA, 
                    (float) mSelectedDevice.rssiB, 
                    distCm);

            // Hysteresis: Only update if change > 5 degrees to avoid jitter
            // especially between left/right quadrants
            float diff = Math.abs(angle - mSelectedDevice.lastAngle);
            if (diff > 180) diff = 360 - diff;

            // 基础阈值
            float threshold = 5.0f;
            
            // 特殊处理 0 度左右 (左右象限切换)
            // 如果跨越了 0 度线 (从 Q4 到 Q1 或 Q1 到 Q4)，增加阈值以避免频繁跳变
            boolean crossZero = (mSelectedDevice.lastAngle > 270 && angle < 90) || 
                                (mSelectedDevice.lastAngle < 90 && angle > 270);
            
            if (crossZero) {
                threshold = 10.0f; // 增加到 10 度，增强 0 度附近的粘性
            }

            if (diff > threshold) {
                mSelectedDevice.angle = angle;
                mSelectedDevice.lastAngle = angle;
            } else {
                mSelectedDevice.angle = mSelectedDevice.lastAngle;
            }
            
            if (mRadarView != null) {
                mRadarView.updateTarget(mSelectedDevice.angle, mSelectedDevice.distance);
            }

            // Reset flags after calculation
            mSelectedDevice.hasNewRssiA = false;
            mSelectedDevice.hasNewRssiB = false;
        }

        // Show info after validation/restoration/skip
        String rssiAText = String.format("RSSI A: %d", mSelectedDevice.rssiA);
        String rssiBText = String.format("RSSI B: %d", mSelectedDevice.rssiB);
        
        // Add "Single" indicator if only one side was updated
        if (mSelectedDevice.hasNewRssiA && !mSelectedDevice.hasNewRssiB) {
            rssiAText += " (Single)";
        } else if (!mSelectedDevice.hasNewRssiA && mSelectedDevice.hasNewRssiB) {
            rssiBText += " (Single)";
        }

        tvTargetRssiA.setText(rssiAText);
        tvTargetRssiB.setText(rssiBText);
    }

    /**
     * Release resources and turn off buzzer.
     */
    public BleDevice getSelectedDevice() {
        return mSelectedDevice;
    }

    public void release() {
        mBuzzerHandler.removeCallbacksAndMessages(null);
        setBuzzerState(STATE_OFF);
        BuzzerUtil.setBuzzer(false);
    }
}
