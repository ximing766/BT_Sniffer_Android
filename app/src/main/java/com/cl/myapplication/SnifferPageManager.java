package com.cl.myapplication;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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

    private TextView tvTargetName, tvTargetInfo;
    private RadarView mRadarView;

    private Handler mBuzzerHandler = new Handler(Looper.getMainLooper());
    private int mCurrentBuzzerState = 0; // 0: OFF, 1: ON, 2: INTERMITTENT
    private static final int STATE_OFF = 0;
    private static final int STATE_ON = 1;
    private static final int STATE_INTERMITTENT = 2;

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
        rvDevices.setAdapter(mAdapter);

        tvTargetName = mRootView.findViewById(R.id.tv_target_name);
        tvTargetInfo = mRootView.findViewById(R.id.tv_target_info);
        mRadarView = mRootView.findViewById(R.id.radar_view);

        mAdapter.setOnDeviceClickListener(device -> {
            mSelectedDevice = device;
            mAdapter.setSelectedMac(device.mac);
            updateTargetView();
        });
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

    private void updateTargetView() {
        if (mSelectedDevice == null) return;

        tvTargetName.setText(mSelectedDevice.name + "\n" + mSelectedDevice.mac);
        tvTargetInfo.setText(String.format("RSSI A: %d | RSSI B: %d", 
                mSelectedDevice.rssiA, mSelectedDevice.rssiB));
        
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
    }
}
