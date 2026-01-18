package com.cl.myapplication;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SnifferDeviceAdapter extends RecyclerView.Adapter<SnifferDeviceAdapter.ViewHolder> {

    private final List<BleDevice> mDevices = new ArrayList<>();
    private OnDeviceClickListener mListener;
    private String mSelectedMac = "";

    public interface OnDeviceClickListener {
        void onDeviceClick(BleDevice device);
    }

    public void setOnDeviceClickListener(OnDeviceClickListener listener) {
        mListener = listener;
    }

    public void setDevices(List<BleDevice> devices) {
        mDevices.clear();
        mDevices.addAll(devices);
        notifyDataSetChanged();
    }

    public void updateDevice(BleDevice device) {
        int index = mDevices.indexOf(device);
        if (index >= 0) {
            BleDevice existing = mDevices.get(index);
            // Update fields
            existing.rssiA = device.rssiA != -100 ? device.rssiA : existing.rssiA;
            existing.rssiB = device.rssiB != -100 ? device.rssiB : existing.rssiB;
            // Only update distance if it's valid (>= 0)
            if (device.distance >= 0) {
                existing.distance = device.distance;
            }
            existing.lastUpdate = device.lastUpdate;
            notifyItemChanged(index);
        } else {
            // New device, ensure distance is not -1 for UI
            if (device.distance < 0) device.distance = 0;
            mDevices.add(device);
            notifyItemInserted(mDevices.size() - 1);
        }
    }

    public void setSelectedMac(String mac) {
        mSelectedMac = mac;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_device, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BleDevice device = mDevices.get(position);
        holder.tvName.setText(device.name);
        holder.tvMac.setText(device.mac);
        holder.tvRssiA.setText(String.format(Locale.getDefault(), "RSSI A: %d", device.rssiA));
        holder.tvRssiB.setText(String.format(Locale.getDefault(), "RSSI B: %d", device.rssiB));
        holder.tvDist.setText(String.format(Locale.getDefault(), "Dist: %.1fm", device.distance));

        boolean isSelected = device.mac.equals(mSelectedMac);
        holder.rootLayout.setBackgroundResource(isSelected ? R.color.colorVeryLightBlue : R.color.bg_surface);
        
        holder.rootLayout.setOnClickListener(v -> {
            if (mListener != null) {
                mListener.onDeviceClick(device);
            }
        });
    }

    @Override
    public int getItemCount() {
        return mDevices.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout rootLayout;
        TextView tvName, tvMac, tvRssiA, tvRssiB, tvDist;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            rootLayout = itemView.findViewById(R.id.layout_root);
            tvName = itemView.findViewById(R.id.tv_name);
            tvMac = itemView.findViewById(R.id.tv_mac);
            tvRssiA = itemView.findViewById(R.id.tv_rssi_a);
            tvRssiB = itemView.findViewById(R.id.tv_rssi_b);
            tvDist = itemView.findViewById(R.id.tv_dist);
        }
    }
}
