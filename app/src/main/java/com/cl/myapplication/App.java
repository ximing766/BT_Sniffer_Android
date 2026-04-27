package com.cl.myapplication;

import android.app.Application;

import com.hjq.toast.ToastUtils;
import com.cl.serialportlibrary.SimpleSerialPortManager;
import com.cl.serialportlibrary.SerialPortFinder;

import java.io.DataOutputStream;
import java.io.IOException;


public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ToastUtils.init(this);
        
        // Reset RSSI log on app start
        CsvLogger.resetLog();
        
        // Grant permissions for serial ports
        new Thread(this::grantSerialPortPermissions).start();

        new SimpleSerialPortManager.QuickConfig()
                .setIntervalSleep(50)                    // 读取间隔50ms
                .setEnableLog(true)                      // 启用日志 (关键信息仍保留，高频数据Log已在源码中注释)
                .setLogTag("SerialPortApp")              // 设置日志标签
                .setDatabits(8)                          // 数据位8
                .setParity(0)                            // 无校验
                .setStopbits(1)                          // 停止位1
                .setStickyPacketStrategy(SimpleSerialPortManager.StickyPacketStrategy.NO_PROCESSING) // 不处理黏包
                .setMaxPacketSize(1024)                  // 最大包大小1KB
                .apply(this);
    }

    /**
     * Grant 777 permissions to all found serial port devices
     */
    private void grantSerialPortPermissions() {
        SerialPortFinder finder = new SerialPortFinder();
        String[] devices = finder.getAllDevicesPath();
        if (devices == null || devices.length == 0) {
            // Fallback to wildcard if no devices found (or finder fails)
            executeRootCommand("chmod 777 /dev/ttyS*");
        } else {
            for (String device : devices) {
                executeRootCommand("chmod 777 " + device);
            }
        }
        
        // Grant permission for Buzzer control
        executeRootCommand("chmod 777 /sys/kernel/kobject_example/foo");
    }

    private boolean executeRootCommand(String command) {
        Process process = null;
        DataOutputStream os = null;
        try {
            process = Runtime.getRuntime().exec("su");
            os = new DataOutputStream(process.getOutputStream());
            os.writeBytes(command + "\n");
            os.writeBytes("exit\n");
            os.flush();
            int exitValue = process.waitFor();
            return exitValue == 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            try {
                if (os != null) os.close();
                if (process != null) process.destroy();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
