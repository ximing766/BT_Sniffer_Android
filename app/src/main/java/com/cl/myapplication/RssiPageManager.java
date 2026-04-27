package com.cl.myapplication;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public class RssiPageManager {

    private final Activity mActivity;
    private final View mRootView;

    private TextView tvName;
    private GaugeView gaugeRssiA;
    private GaugeView gaugeRssiB;

    private String mMac;

    public RssiPageManager(Activity activity, View rootView) {
        this.mActivity = activity;
        this.mRootView = rootView;
        initViews();
        EventBus.getDefault().register(this);
    }

    private void initViews() {
        tvName = mRootView.findViewById(R.id.tv_dash_name);
        gaugeRssiA = mRootView.findViewById(R.id.gauge_rssi_a);
        gaugeRssiB = mRootView.findViewById(R.id.gauge_rssi_b);

        gaugeRssiA.setTitle("RSSI A");
        gaugeRssiB.setTitle("RSSI B");
    }

    public void updateSelectedDevice(BleDevice device) {
        if (device != null) {
            mMac = device.mac;
            tvName.setText(device.name != null && !device.name.isEmpty() ? device.name : "Unknown");
        } else {
            mMac = null;
            tvName.setText("No Device Selected");
            gaugeRssiA.setTargetValue(-100);
            gaugeRssiB.setTargetValue(-100);
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRssiUpdate(RssiUpdateEvent event) {
        if (mMac != null && mMac.equals(event.mac)) {
            if (event.rssiA != -100) gaugeRssiA.setTargetValue(event.rssiA);
            if (event.rssiB != -100) gaugeRssiB.setTargetValue(event.rssiB);
        }
    }

    public void release() {
        EventBus.getDefault().unregister(this);
    }
}
