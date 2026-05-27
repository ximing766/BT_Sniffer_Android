package com.cl.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.os.Handler;   // ✅ 正确
import android.os.Looper;
import android.util.Log;     // ✅ 正确（日志打印）
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.databinding.DataBindingUtil;

import com.cl.myapplication.databinding.ActivityMultiSerialBinding;
import com.cl.serialportlibrary.MultiSerialPortManager;
import com.cl.serialportlibrary.SerialPortFinder;
import com.cl.serialportlibrary.SimpleSerialPortManager;
import com.cl.serialportlibrary.stick.BaseStickPackageHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 串口调试工具
 */
public class MultiSerialPortActivity extends AppCompatActivity {
    
    private static final String TAG = "SerialPortActivity";
    private static final String PORT_1_ID = "PORT_1";
    private static final String PORT_2_ID = "PORT_2";
    
    // BM: 串口波特率
    private static final int BAUDRATE = 921600;
    private static final int DATABITS = 8;
    private static final int PARITY = 0; // NONE
    private static final int STOPBITS = 1;

    private ActivityMultiSerialBinding binding;

    private final SimpleDateFormat timeFormatter = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault());
    
    private String[] mDevices;
    
    // 串口 1 状态
    private String selectedDevice1 = "";
    private boolean isPort1Opened = false;

    // 串口 2 状态
    private String selectedDevice2 = "";
    private boolean isPort2Opened = false;

    private SerialPortLogger mLogger1;
    private SerialPortLogger mLogger2;

    // Buffers for sticky packets processing
    private StringBuilder mBuffer1 = new StringBuilder();
    private StringBuilder mBuffer2 = new StringBuilder();

    private SnifferPageManager mSnifferManager;
    private SettingPageManager mSettingManager;
    private RssiPageManager mRssiManager;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = DataBindingUtil.setContentView(this, R.layout.activity_multi_serial);
        
        initViews();
        initData();
        
        // Start Foreground Service
        startService(new Intent(this, SerialService.class));
        
        // Auto open serial ports
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!isPort1Opened) openSerialPort1();
            if (!isPort2Opened) openSerialPort2();
        }, 500); // Small delay to ensure UI and devices are fully initialized
        
        // MYTODO: JNI Test
        int selfTestResult = RssiDirNative.getInstance().selfTest();
        if (selfTestResult > 0) {
            Toast.makeText(this, "JNI SelfTest Success: " + selfTestResult + " items", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "JNI SelfTest Failed: " + selfTestResult, Toast.LENGTH_LONG).show();
        }
    }
    
    private void initViews() {
        // 刷新按钮
        binding.btnRefreshPorts.setOnClickListener(v -> refreshSerialPorts());

        // 串口 1 事件
        binding.btnOpen1.setOnClickListener(v -> toggleSerialPort1());
        binding.btnSend1.setOnClickListener(v -> sendData1());
        binding.btnClear1.setOnClickListener(v -> binding.tvData1.setText(""));
        
        // 串口 2 事件
        binding.btnOpen2.setOnClickListener(v -> toggleSerialPort2());
        binding.btnSend2.setOnClickListener(v -> sendData2());
        binding.btnClear2.setOnClickListener(v -> binding.tvData2.setText(""));

        initNavigation();
        
        mSnifferManager = new SnifferPageManager(this, binding.pageSniffer);
        mSettingManager = new SettingPageManager(this, binding.pageSetting);
        mRssiManager = new RssiPageManager(this, binding.pageRssi);
    }

    private void initNavigation() {
        binding.navMonitor.setOnClickListener(v -> switchPage(0));
        binding.navSniffer.setOnClickListener(v -> switchPage(1));
        binding.navRssi.setOnClickListener(v -> switchPage(2));
        binding.navSetting.setOnClickListener(v -> switchPage(3));

        // Default to page 0
        switchPage(0);
    }

    public void switchPage(int index) {
        // Update Content Visibility
        binding.pageMonitor.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        binding.pageSniffer.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        binding.pageRssi.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        binding.pageSetting.setVisibility(index == 3 ? View.VISIBLE : View.GONE);

        // Update Nav Colors
        int colorSelected = ContextCompat.getColor(this, R.color.nav_text_selected);
        int colorNormal = ContextCompat.getColor(this, R.color.nav_text_normal);

        binding.tvNavMonitor.setTextColor(index == 0 ? colorSelected : colorNormal);
        binding.tvNavSniffer.setTextColor(index == 1 ? colorSelected : colorNormal);
        binding.tvNavRssi.setTextColor(index == 2 ? colorSelected : colorNormal);
        binding.tvNavSetting.setTextColor(index == 3 ? colorSelected : colorNormal);
        
        // 当切换到 RSSI 面板时，更新其数据
        if (index == 2 && mRssiManager != null && mSnifferManager != null) {
            mRssiManager.updateSelectedDevice(mSnifferManager.getSelectedDevice());
        }
    }

    private void initData() {
        initDevices();
        setupSpinners();
    }
    
    private void initDevices() {
        SerialPortFinder serialPortFinder = new SerialPortFinder();
        mDevices = serialPortFinder.getAllDevicesPath();
        if (mDevices.length == 0) {
            mDevices = new String[]{"NO_DEVICE"};
        }
        
        // Default selection logic
        selectedDevice1 = mDevices[0];
        selectedDevice2 = mDevices[0];

        // Try to set defaults: ttyS0 for Port 1, ttyS1 for Port 2
        for (String device : mDevices) {
            if (device.contains("ttyS0")) {
                selectedDevice1 = device;
            } else if (device.contains("ttyS1")) {
                selectedDevice2 = device;
            }
        }
    }
    
    private void setupSpinners() {
        // 串口 1 设备
        setupSpinner(binding.spinnerDevice1, mDevices, selectedDevice1, position -> {
            selectedDevice1 = mDevices[position];
            if (isPort1Opened) closeSerialPort1();
        });

        // 串口 2 设备
        setupSpinner(binding.spinnerDevice2, mDevices, selectedDevice2, position -> {
            selectedDevice2 = mDevices[position];
            if (isPort2Opened) closeSerialPort2();
        });
    }
    
    private void setupSpinner(Spinner spinner, String[] data, String defaultSelection, OnSpinnerItemSelectedListener listener) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_default_item, data);
        adapter.setDropDownViewResource(R.layout.spinner_item);
        spinner.setAdapter(adapter);
        
        // Set default selection
        if (defaultSelection != null) {
            for (int i = 0; i < data.length; i++) {
                if (data[i].equals(defaultSelection)) {
                    spinner.setSelection(i);
                    break;
                }
            }
        }

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                listener.onItemSelected(position);
            }
            
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }
    
    private void refreshSerialPorts() {
        initDevices();
        setupSpinners();
        Toast.makeText(this, "串口列表已刷新", Toast.LENGTH_SHORT).show();
    }

    // ================= 串口 1 逻辑 =================

    private void toggleSerialPort1() {
        if (isPort1Opened) {
            closeSerialPort1();
        } else {
            openSerialPort1();
        }
    }
    // BM:打开串口
    public void openSerialPort1() {
        if ("NO_DEVICE".equals(selectedDevice1)) {
            appendLog(binding.tvData1, "打开失败：没有可用串口设备");
            return;
        }

        MultiSerialPortManager manager = SimpleSerialPortManager.multi();

        manager.openSerialPort(PORT_1_ID, selectedDevice1, BAUDRATE,
            new MultiSerialPortManager.SerialPortConfig.Builder()
                .setDatabits(DATABITS)
                .setParity(PARITY)
                .setStopbits(STOPBITS)
                .setStickyPacketHelpers(new BaseStickPackageHelper())
                .build(),
            (serialId, success, status) -> {
                isPort1Opened = success;
                runOnUiThread(() -> {
                    updateButtonState1();
                    if (success) {
                        appendLog(binding.tvData1, "串口打开成功: " + selectedDevice1);
                        mLogger1 = new SerialPortLogger(selectedDevice1);
                    } else {
                        appendLog(binding.tvData1, "串口打开失败: " + status);
                    }
                });
            },
            new MultiSerialPortManager.OnSerialPortDataCallback() {
                @Override
                public void onDataReceived(String serialId, byte[] data) {
                    if (mLogger1 != null) {
                        mLogger1.logData(data);
                    }
                    handleReceivedData(data, mBuffer1, binding.tvData1, binding.cbHexRecv1.isChecked(), 1);
                }

                @Override
                public void onDataSent(String serialId, byte[] data) {
                    processReceivedData(binding.tvData1, binding.cbHexRecv1.isChecked(), data, "TX");
                }
            });
    }

    public void closeSerialPort1() {
        if (mLogger1 != null) {
            mLogger1.stopLogging();
            mLogger1 = null;
        }
        MultiSerialPortManager manager = SimpleSerialPortManager.multi();
        manager.closeSerialPort(PORT_1_ID);
        isPort1Opened = false;
        updateButtonState1();
        appendLog(binding.tvData1, "串口已关闭");
    }

    private void updateButtonState1() {
        binding.btnOpen1.setText(isPort1Opened ? "关闭" : "打开");
        int color = getResources().getColor(isPort1Opened ? R.color.secondary_text : R.color.colorAccent);
        binding.btnOpen1.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
    }

    private void sendData1() {
        if (!isPort1Opened) {
            Toast.makeText(this, "请先打开串口 1", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String content = binding.etSend1.getText().toString();
        if (TextUtils.isEmpty(content)) {
            Toast.makeText(this, "发送内容不能为空", Toast.LENGTH_SHORT).show();
            return;
        }

        byte[] dataToSend;
        if (binding.cbHexSend1.isChecked()) {
            try {
                dataToSend = hexStringToBytes(content);
            } catch (Exception e) {
                Toast.makeText(this, "HEX 格式错误", Toast.LENGTH_SHORT).show();
                return;
            }
        } else {
            dataToSend = content.getBytes();
        }

        MultiSerialPortManager manager = SimpleSerialPortManager.multi();
        boolean success = manager.sendData(PORT_1_ID, dataToSend);
        if (!success) {
            appendLog(binding.tvData1, "发送失败");
        }
    }

    // ================= 串口 2 逻辑 =================

    private void toggleSerialPort2() {
        if (isPort2Opened) {
            closeSerialPort2();
        } else {
            openSerialPort2();
        }
    }

    public void openSerialPort2() {
        if ("NO_DEVICE".equals(selectedDevice2)) {
            appendLog(binding.tvData2, "打开失败：没有可用串口设备");
            return;
        }

        MultiSerialPortManager manager = SimpleSerialPortManager.multi();

        manager.openSerialPort(PORT_2_ID, selectedDevice2, BAUDRATE,
            new MultiSerialPortManager.SerialPortConfig.Builder()
                .setDatabits(DATABITS)
                .setParity(PARITY)
                .setStopbits(STOPBITS)
                .setStickyPacketHelpers(new BaseStickPackageHelper())
                .build(),
            (serialId, success, status) -> {
                isPort2Opened = success;
                runOnUiThread(() -> {
                    updateButtonState2();
                    if (success) {
                        appendLog(binding.tvData2, "串口打开成功: " + selectedDevice2);
                        mLogger2 = new SerialPortLogger(selectedDevice2);
                    } else {
                        appendLog(binding.tvData2, "串口打开失败: " + status);
                    }
                });
            },
            new MultiSerialPortManager.OnSerialPortDataCallback() {
                @Override
                public void onDataReceived(String serialId, byte[] data) {
                    if (mLogger2 != null) {
                        mLogger2.logData(data);
                    }
                    handleReceivedData(data, mBuffer2, binding.tvData2, binding.cbHexRecv2.isChecked(), 2);
                }

                @Override
                public void onDataSent(String serialId, byte[] data) {
                    processReceivedData(binding.tvData2, binding.cbHexRecv2.isChecked(), data, "TX");
                }
            });
    }

    public void closeSerialPort2() {
        if (mLogger2 != null) {
            mLogger2.stopLogging();
            mLogger2 = null;
        }
        MultiSerialPortManager manager = SimpleSerialPortManager.multi();
        manager.closeSerialPort(PORT_2_ID);
        isPort2Opened = false;
        updateButtonState2();
        appendLog(binding.tvData2, "串口已关闭");
    }

    private void updateButtonState2() {
        binding.btnOpen2.setText(isPort2Opened ? "关闭" : "打开");
        int color = getResources().getColor(isPort2Opened ? R.color.secondary_text : R.color.colorAccent);
        binding.btnOpen2.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
    }

    private void sendData2() {
        if (!isPort2Opened) {
            Toast.makeText(this, "请先打开串口 2", Toast.LENGTH_SHORT).show();
            return;
        }

        String content = binding.etSend2.getText().toString();
        if (TextUtils.isEmpty(content)) {
            Toast.makeText(this, "发送内容不能为空", Toast.LENGTH_SHORT).show();
            return;
        }

        byte[] dataToSend;
        if (binding.cbHexSend2.isChecked()) {
            try {
                dataToSend = hexStringToBytes(content);
            } catch (Exception e) {
                Toast.makeText(this, "HEX 格式错误", Toast.LENGTH_SHORT).show();
                return;
            }
        } else {
            dataToSend = content.getBytes();
        }

        MultiSerialPortManager manager = SimpleSerialPortManager.multi();
        boolean success = manager.sendData(PORT_2_ID, dataToSend);
        if (!success) {
            appendLog(binding.tvData2, "发送失败");
        }
    }

    // ================= 通用工具方法 =================

    /**
     * Handle received data with buffering for ASCII mode to fix split logs
     */
    private void handleReceivedData(byte[] data, StringBuilder buffer, TextView textView, boolean isHexMode, int portIndex) {
        if (isHexMode) {
            // Hex mode: process directly without buffering
            processReceivedData(textView, true, data, "RX");
            if (mSnifferManager != null) {
                // Pass raw string for compatibility, though Sniffer likely expects lines
                mSnifferManager.onSerialData(portIndex, new String(data));
            }
        } else {
            // ASCII mode: buffer and split by newline
            synchronized (buffer) {
                buffer.append(new String(data));
                int index;
                while ((index = buffer.indexOf("\n")) != -1) {
                    String line = buffer.substring(0, index + 1); // Include newline
                    String cleanLine = line.trim();
                    if (!cleanLine.isEmpty()) {
                        final String log = "RX: " + cleanLine;
                        runOnUiThread(() -> appendLog(textView, log));

                        if (mSnifferManager != null) {
                            mSnifferManager.onSerialData(portIndex, line);
                        }
                    }
                    buffer.delete(0, index + 1);
                }

                // Prevent buffer overflow
                if (buffer.length() > 4096) {
                    String remaining = buffer.toString();
                    final String log = "RX: " + remaining;
                    runOnUiThread(() -> appendLog(textView, log));
                    if (mSnifferManager != null) {
                        mSnifferManager.onSerialData(portIndex, remaining);
                    }
                    buffer.setLength(0);
                }
            }
        }
    }

    private void processReceivedData(TextView textView, boolean isHexMode, byte[] data, String type) {
        String displayText;
        if (isHexMode) {
            displayText = bytesToHex(data);
        } else {
            displayText = new String(data);
        }
        final String log = type + ": " + displayText;
        runOnUiThread(() -> appendLog(textView, log));
    }

    private void appendLog(TextView textView, String message) {
        String time = timeFormatter.format(new Date());
        String logLine = (textView.length() > 0 ? "\n" : "") + time + " " + message;
        
        // Use append instead of setText for better performance
        textView.append(logLine);

        // Limit length to prevent memory/performance issues
        if (textView.length() > 100000) {
            String content = textView.getText().toString();
            textView.setText("...[Truncated]\n" + content.substring(content.length() - 50000));
        }

        // Auto Scroll
        View parent = (View) textView.getParent();
        if (parent instanceof android.widget.ScrollView) {
            final android.widget.ScrollView scrollView = (android.widget.ScrollView) parent;
            scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
        }
    }
    
    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X ", b));
        }
        return sb.toString().trim();
    }

    private byte[] hexStringToBytes(String hexString) {
        hexString = hexString.replaceAll("\\s+", ""); // 去除空格
        if (hexString.length() % 2 != 0) {
            // 如果长度是奇数，前面补0（或者抛出异常，视需求而定，这里补0比较友好）
            hexString = "0" + hexString;
        }
        int len = hexString.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hexString.charAt(i), 16) << 4)
                                 + Character.digit(hexString.charAt(i+1), 16));
        }
        return data;
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mSnifferManager != null) {
            mSnifferManager.release();
        }
        if (mRssiManager != null) {
            mRssiManager.release();
        }
        closeSerialPort1();
        closeSerialPort2();
    }

    // Getters for SettingPageManager
    public String getSelectedDevice1() {
        return selectedDevice1;
    }

    public boolean isPort1Opened() {
        return isPort1Opened;
    }

    public String getSelectedDevice2() {
        return selectedDevice2;
    }

    public boolean isPort2Opened() {
        return isPort2Opened;
    }
    
    private interface OnSpinnerItemSelectedListener {
        void onItemSelected(int position);
    }
}
