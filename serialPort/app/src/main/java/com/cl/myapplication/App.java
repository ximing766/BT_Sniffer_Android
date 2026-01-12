package com.cl.myapplication;

import android.app.Application;

import com.hjq.toast.ToastUtils;
import com.cl.serialportlibrary.SimpleSerialPortManager;


public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ToastUtils.init(this);
        
        new SimpleSerialPortManager.QuickConfig()
                .setIntervalSleep(50)                    // 读取间隔50ms
                .setEnableLog(true)                      // 启用日志
                .setLogTag("SerialPortApp")              // 设置日志标签
                .setDatabits(8)                          // 数据位8
                .setParity(0)                            // 无校验
                .setStopbits(1)                          // 停止位1
                .setStickyPacketStrategy(SimpleSerialPortManager.StickyPacketStrategy.NO_PROCESSING) // 不处理黏包
                .setMaxPacketSize(1024)                  // 最大包大小1KB
                .apply(this);
    }
}
