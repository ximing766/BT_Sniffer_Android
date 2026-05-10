package com.cl.myapplication;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.cl.serialportlibrary.MultiSerialPortManager;
import com.cl.serialportlibrary.SerialPortFinder;
import com.google.android.material.button.MaterialButton;

import java.io.FileDescriptor;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SettingPageManager {

    private final Activity mActivity;
    private final View mRootView;
    private final MultiSerialPortActivity mHostActivity;

    private Spinner spinnerTargetPort;
    private Switch switchBuzzer;
    private Switch switchGatt;
    private Switch switchFilterLower;
    private Switch switchBleAdv;
    private String selectedPortPath = "";
    private String[] mDevices;

    // Calibration
    private SeekBar seekRssiD0, seekNValue;
    private TextView tvRssiD0, tvNValue;
    private int valRssiD0 = 50; // Default 50 (Range 30-80)
    private int valNValue = 30; // Default 30 (3.0)

    // Filter IDs
    private EditText etFilterId;
    private TextView tvFilterList;
    private List<Byte> filterIds = new ArrayList<>();

    // Logs
    private TextView tvLogs;
    private SimpleDateFormat timeFormatter = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    public SettingPageManager(Activity activity, View rootView) {
        this.mActivity = activity;
        this.mRootView = rootView;
        if (activity instanceof MultiSerialPortActivity) {
            this.mHostActivity = (MultiSerialPortActivity) activity;
        } else {
            this.mHostActivity = null;
        }
        initViews();
        initData();
    }

    private void initViews() {
        spinnerTargetPort = mRootView.findViewById(R.id.spinner_target_port);
        
        // App Settings
        switchBuzzer = mRootView.findViewById(R.id.switch_buzzer);
        SharedPreferences prefs = mActivity.getSharedPreferences("AppConfig", Context.MODE_PRIVATE);
        boolean isBuzzerEnabled = prefs.getBoolean("pref_buzzer_enabled", true);
        switchBuzzer.setChecked(isBuzzerEnabled);
        switchBuzzer.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("pref_buzzer_enabled", isChecked).apply();
        });

        // GATT Control (0x06)
        switchGatt = mRootView.findViewById(R.id.switch_gatt);
        boolean isGattEnabled = prefs.getBoolean("pref_gatt_enabled_v2", false);
        switchGatt.setChecked(isGattEnabled);
        switchGatt.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("pref_gatt_enabled_v2", isChecked).apply();
            sendCmd(0x06, new byte[]{(byte) (isChecked ? 1 : 0)});
        });

        // Filter Lower Control (0x07)
        switchFilterLower = mRootView.findViewById(R.id.switch_filter_lower);
        boolean isFilterLowerEnabled = prefs.getBoolean("pref_filter_lower_enabled", true);
        switchFilterLower.setChecked(isFilterLowerEnabled);
        switchFilterLower.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("pref_filter_lower_enabled", isChecked).apply();
            sendCmd(0x07, new byte[]{(byte) (isChecked ? 1 : 0)});
        });

        // BLE Advertising Control (0x08)
        switchBleAdv = mRootView.findViewById(R.id.switch_ble_adv);
        boolean isBleAdvEnabled = prefs.getBoolean("pref_ble_adv_enabled", false);
        switchBleAdv.setChecked(isBleAdvEnabled);
        switchBleAdv.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("pref_ble_adv_enabled", isChecked).apply();
            sendCmd(0x08, new byte[]{(byte) (isChecked ? 1 : 0)});
        });

        // General Commands
        setupCmdButton(R.id.btn_cmd_start, 0x01);
        setupCmdButton(R.id.btn_cmd_stop, 0x02);
        setupCmdButton(R.id.btn_cmd_clear, 0x04);
        setupCmdButton(R.id.btn_cmd_reboot, 0x05);
        setupCmdButton(R.id.btn_cmd_version, 0x20);

        // OTA Button (Special logic)
        MaterialButton btnOta = mRootView.findViewById(R.id.btn_cmd_ota);
        btnOta.setOnClickListener(v -> handleOtaCommand());

        // Calibration
        seekRssiD0 = mRootView.findViewById(R.id.seek_rssi_d0);
        tvRssiD0 = mRootView.findViewById(R.id.tv_rssi_d0);
        seekNValue = mRootView.findViewById(R.id.seek_n_value);
        tvNValue = mRootView.findViewById(R.id.tv_n_value);
        
        setupCalibration();

        mRootView.findViewById(R.id.btn_calibrate).setOnClickListener(v -> sendCalibration());

        // Filter
        etFilterId = mRootView.findViewById(R.id.et_filter_id);
        tvFilterList = mRootView.findViewById(R.id.tv_filter_list);
        mRootView.findViewById(R.id.btn_add_filter).setOnClickListener(v -> addFilterId());
        mRootView.findViewById(R.id.btn_del_filter).setOnClickListener(v -> clearFilterIds());
        mRootView.findViewById(R.id.btn_set_filter).setOnClickListener(v -> sendFilterIds());

        // Logs
        tvLogs = mRootView.findViewById(R.id.tv_setting_logs);
        mRootView.findViewById(R.id.btn_clear_logs).setOnClickListener(v -> {
            tvLogs.setText("");
        });
    }

    private void initData() {
        SerialPortFinder serialPortFinder = new SerialPortFinder();
        mDevices = serialPortFinder.getAllDevicesPath();
        if (mDevices.length == 0) {
            mDevices = new String[]{"NO_DEVICE"};
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(mActivity, R.layout.spinner_default_item, mDevices);
        adapter.setDropDownViewResource(R.layout.spinner_item);
        spinnerTargetPort.setAdapter(adapter);

        spinnerTargetPort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedPortPath = mDevices[position];
                appendLog("Selected Port: " + selectedPortPath);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        
        // Select first by default
        if (mDevices.length > 0) selectedPortPath = mDevices[0];
    }

    private void setupCmdButton(int btnId, int cmdType) {
        MaterialButton btn = mRootView.findViewById(btnId);
        btn.setOnClickListener(v -> sendCmd(cmdType, null));
    }

    private void handleOtaCommand() {
        if ("NO_DEVICE".equals(selectedPortPath) || TextUtils.isEmpty(selectedPortPath)) {
            Toast.makeText(mActivity, "请先选择串口", Toast.LENGTH_SHORT).show();
            return;
        }

        if (mHostActivity == null) return;

        boolean isPort1Target = selectedPortPath.equals(mHostActivity.getSelectedDevice1());
        boolean isPort2Target = selectedPortPath.equals(mHostActivity.getSelectedDevice2());

        // Step 1: Ensure port is opened
        boolean wasOpenedBefore = false;
        if (isPort1Target) {
            wasOpenedBefore = mHostActivity.isPort1Opened();
            if (!wasOpenedBefore) {
                mHostActivity.openSerialPort1();
            }
        } else if (isPort2Target) {
            wasOpenedBefore = mHostActivity.isPort2Opened();
            if (!wasOpenedBefore) {
                mHostActivity.openSerialPort2();
            }
        } else {
            Toast.makeText(mActivity, "Target Port 不在主页列表内", Toast.LENGTH_SHORT).show();
            return;
        }

        // Delay handling if port was just opened
        long initialDelay = wasOpenedBefore ? 0 : 500;
        
        mRootView.postDelayed(() -> {
            // Step 2: Send STOP command
            sendCmd(0x02, null); // STOP

            // Step 3: Wait 500ms then send OTA command
            mRootView.postDelayed(() -> {
                sendCmd(0x10, null); // OTA

                // Step 4: Wait 500ms then close port
                mRootView.postDelayed(() -> {
                    if (isPort1Target) {
                        mHostActivity.closeSerialPort1();
                    } else if (isPort2Target) {
                        mHostActivity.closeSerialPort2();
                    }
                    Toast.makeText(mActivity, "OTA准备完成，串口已关闭", Toast.LENGTH_SHORT).show();
                }, 500);

            }, 500);

        }, initialDelay);
    }

    private void setupCalibration() {
        // RSSI_D0: 30 ~ 80
        seekRssiD0.setMax(50); // 0-50 (Range size)
        seekRssiD0.setProgress(20); // Default 50 (30 + 20)
        seekRssiD0.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                valRssiD0 = 30 + progress;
                tvRssiD0.setText("RSSI_D0_ABS: " + valRssiD0 + " dBm");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // N_VALUE: 10 ~ 50
        seekNValue.setMax(40); // 0-40
        seekNValue.setProgress(20); // 30
        seekNValue.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                valNValue = 10 + progress;
                tvNValue.setText("N_VALUE_X10: " + valNValue);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void addFilterId() {
        String input = etFilterId.getText().toString().trim();
        if (TextUtils.isEmpty(input)) {
            Toast.makeText(mActivity, "Please enter ID", Toast.LENGTH_SHORT).show();
            return;
        }

        // Support multiple IDs separated by space or comma
        String[] tokens = input.split("[,\\s]+");
        int addedCount = 0;
        
        for (String token : tokens) {
            try {
                int val = Integer.parseInt(token, 16);
                if (val < 0 || val > 255) {
                    appendLog("Invalid ID: " + token + " (Must be 00-FF)");
                    continue;
                }
                filterIds.add((byte) val);
                addedCount++;
            } catch (NumberFormatException e) {
                appendLog("Format Error: " + token + " (Not Hex)");
            }
        }

        if (addedCount > 0) {
            updateFilterList();
            etFilterId.setText("");
            Toast.makeText(mActivity, "Added " + addedCount + " IDs", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(mActivity, "No valid IDs added", Toast.LENGTH_SHORT).show();
        }
    }

    private void clearFilterIds() {
        if (filterIds.isEmpty()) {
            appendLog("Clear Filter: Already Empty");
            return;
        }
        filterIds.clear();
        updateFilterList();
        appendLog("Filter IDs Cleared");
        Toast.makeText(mActivity, "Filter IDs Cleared", Toast.LENGTH_SHORT).show();
    }

    private void updateFilterList() {
        if (filterIds.isEmpty()) {
            tvFilterList.setText("No IDs selected");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Byte b : filterIds) {
            sb.append(String.format("%02X ", b));
        }
        tvFilterList.setText(sb.toString().trim());
    }

    private void sendFilterIds() {
        if (filterIds.isEmpty()) {
            Toast.makeText(mActivity, "Please add IDs first", Toast.LENGTH_SHORT).show();
            return;
        }
        byte[] data = new byte[filterIds.size()];
        for (int i = 0; i < filterIds.size(); i++) {
            data[i] = filterIds.get(i);
        }
        sendCmd(0x03, data);
    }

    private void sendCalibration() {
        byte[] data = new byte[]{(byte) valRssiD0, (byte) valNValue};
        sendCmd(0x21, data);
    }

    private void sendCmd(int type, byte[] data) {
        String cmdHex = String.format("0x%02X", type);
        appendLog("Cmd " + cmdHex);

        if ("NO_DEVICE".equals(selectedPortPath) || TextUtils.isEmpty(selectedPortPath)) {
            Toast.makeText(mActivity, "Mock Sent: " + cmdHex, Toast.LENGTH_SHORT).show();
            return;
        }

        // Check status in Host Activity
        boolean isOpened = false;
        String openedSerialId = null;

        if (mHostActivity != null) {
            if (selectedPortPath.equals(mHostActivity.getSelectedDevice1()) && mHostActivity.isPort1Opened()) {
                isOpened = true;
                openedSerialId = "PORT_1";
            } else if (selectedPortPath.equals(mHostActivity.getSelectedDevice2()) && mHostActivity.isPort2Opened()) {
                isOpened = true;
                openedSerialId = "PORT_2";
            }
        }

        int result;
        if (isOpened && openedSerialId != null) {
            // Use deep reflection to get FD, avoiding dependency on library update
            FileDescriptor fd = null;
            try {
                Object multiManager = MultiSerialPortManager.getInstance();
                java.lang.reflect.Field mapField = MultiSerialPortManager.class.getDeclaredField("serialPortManagers");
                mapField.setAccessible(true);
                java.util.Map<?, ?> map = (java.util.Map<?, ?>) mapField.get(multiManager);
                Object serialManager = map.get(openedSerialId);
                if (serialManager != null) {
                    java.lang.reflect.Field fdField = serialManager.getClass().getDeclaredField("mFd");
                    fdField.setAccessible(true);
                    fd = (FileDescriptor) fdField.get(serialManager);
                }
            } catch (Exception e) {
                e.printStackTrace();
                appendLog("Error getting FD: " + e.getMessage());
            }

            int fdInt = getFdFromDescriptor(fd);
            if (fdInt == -1) {
                Toast.makeText(mActivity, "Failed to get FD", Toast.LENGTH_SHORT).show();
                return;
            }

            if (data == null) {
                result = RssiDirNative.getInstance().uartSendCmdFd(fdInt, type);
            } else {
                result = RssiDirNative.getInstance().uartSendCmdWithDataFd(fdInt, type, data, data.length);
            }
        } else {
            // Use Path (Not opened in App)
            // Assuming default baudrate 115200 as per Activity
            int baud = 460800;
            if (data == null) {
                result = RssiDirNative.getInstance().uartSendCmd(selectedPortPath, baud, type);
            } else {
                result = RssiDirNative.getInstance().uartSendCmdWithData(selectedPortPath, baud, type, data, data.length);
            }
        }

        if (result > 0) {
            Toast.makeText(mActivity, "Command Sent Success", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(mActivity, "Command Failed: " + result, Toast.LENGTH_SHORT).show();
        }
    }

    private int getFdFromDescriptor(FileDescriptor fd) {
        if (fd == null) return -1;
        try {
            java.lang.reflect.Field field = FileDescriptor.class.getDeclaredField("descriptor");
            field.setAccessible(true);
            return field.getInt(fd);
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    private void appendLog(String message) {
        if (tvLogs == null) return;
        String time = timeFormatter.format(new Date());
        String currentText = tvLogs.getText().toString();
        
        String newLog = currentText + (currentText.isEmpty() ? "" : "\n") + time + " " + message;
        
        // Keep logs clean, max 2000 chars
        if (newLog.length() > 2000) {
            newLog = "...[Truncated]\n" + newLog.substring(newLog.length() - 1500);
        }
        
        tvLogs.setText(newLog);
        
        // Auto Scroll
        View parent = (View) tvLogs.getParent();
        if (parent instanceof android.widget.ScrollView) {
            final android.widget.ScrollView scrollView = (android.widget.ScrollView) parent;
            scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
        }
    }
}