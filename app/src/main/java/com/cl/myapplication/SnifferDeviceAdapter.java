package com.cl.myapplication;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class SnifferDeviceAdapter extends RecyclerView.Adapter<SnifferDeviceAdapter.ViewHolder> {

    private final List<BleDevice> mDevices = new ArrayList<>();
    private OnDeviceClickListener mListener;
    private OnDeviceLongClickListener mLongListener;
    private String mSelectedMac = "";

    public interface OnDeviceClickListener {
        void onDeviceClick(BleDevice device);
    }

    public interface OnDeviceLongClickListener {
        boolean onDeviceLongClick(BleDevice device);
    }

    public void setOnDeviceClickListener(OnDeviceClickListener listener) {
        mListener = listener;
    }

    public void setOnDeviceLongClickListener(OnDeviceLongClickListener listener) {
        mLongListener = listener;
    }

    public void setDevices(List<BleDevice> devices) {
        mDevices.clear();
        mDevices.addAll(devices);
        sortDevices();
        notifyDataSetChanged();
    }

    /**
     * Remove devices that haven't been updated for a while.
     * @param timeoutMs The timeout threshold in milliseconds
     * @return True if any device was removed, false otherwise
     */
    public boolean removeTimedOutDevices(long timeoutMs) {
        long now = System.currentTimeMillis();
        boolean removed = false;
        List<BleDevice> toRemove = new ArrayList<>();
        
        synchronized (mDevices) {
            for (BleDevice device : mDevices) {
                if (now - device.lastUpdate > timeoutMs) {
                    toRemove.add(device);
                    removed = true;
                }
            }
            if (removed) {
                mDevices.removeAll(toRemove);
                notifyDataSetChanged();
            }
        }
        return removed;
    }

    private long lastSortTime = 0;
    private long lastNotifyTime = 0;
    private static final long SORT_INTERVAL = 15000; // 15s
    private static final long NOTIFY_INTERVAL = 500; // 500ms for value updates

    public void updateDevice(BleDevice device) {
        synchronized (mDevices) {
            int index = mDevices.indexOf(device);
            boolean isNew = false;
            if (index >= 0) {
                BleDevice existing = mDevices.get(index);
                // Update fields
                
                // BM: Fix for name overwriting
                // Only update name if new name is NOT "Unknown", or if existing name is "Unknown"
                if (!"Unknown".equals(device.name)) {
                    existing.name = device.name;
                }
                
                existing.rssiA = device.rssiA != -100 ? device.rssiA : existing.rssiA;
                existing.rssiB = device.rssiB != -100 ? device.rssiB : existing.rssiB;
                
                if (device.deviceId != null) {
                    existing.deviceId = device.deviceId;
                }

                // Update distA / distB
                if (device.distA >= 0) existing.distA = device.distA;
                if (device.distB >= 0) existing.distB = device.distB;
                
                // Recalculate Average
                if (existing.distA >= 0 && existing.distB >= 0) {
                    existing.distance = (existing.distA + existing.distB) / 2.0f;
                } else if (existing.distA >= 0) {
                    existing.distance = existing.distA;
                } else if (existing.distB >= 0) {
                    existing.distance = existing.distB;
                }
                
                existing.lastUpdate = device.lastUpdate;
            } else {
                // New device
                // Ensure distance is calculated
                if (device.distA >= 0 && device.distB >= 0) {
                    device.distance = (device.distA + device.distB) / 2.0f;
                } else if (device.distA >= 0) {
                    device.distance = device.distA;
                } else if (device.distB >= 0) {
                    device.distance = device.distB;
                } else {
                    device.distance = 0;
                }
                
                mDevices.add(device);
                isNew = true;
            }
            
            long now = System.currentTimeMillis();
            if (isNew || now - lastSortTime >= SORT_INTERVAL) {
                sortDevices();
                notifyDataSetChanged();
                lastSortTime = now;
                lastNotifyTime = now;
            } else if (now - lastNotifyTime >= NOTIFY_INTERVAL) {
                // Update values (RSSI/Dist) without reordering
                notifyDataSetChanged();
                lastNotifyTime = now;
            }
        }
    }

    private void sortDevices() {
        Collections.sort(mDevices, new Comparator<BleDevice>() {
            @Override
            public int compare(BleDevice d1, BleDevice d2) {
                // 1. Priority: Selected device always on top
                boolean isSelected1 = d1.mac.equals(mSelectedMac);
                boolean isSelected2 = d2.mac.equals(mSelectedMac);
                
                if (isSelected1 && !isSelected2) return -1; // d1 first
                if (!isSelected1 && isSelected2) return 1;  // d2 first

                // 2. Priority: Max RSSI descending
                int maxRssi1 = Math.max(d1.rssiA, d1.rssiB);
                int maxRssi2 = Math.max(d2.rssiA, d2.rssiB);
                return Integer.compare(maxRssi2, maxRssi1);
            }
        });
    }

    public void setSelectedMac(String mac) {
        if (mac == null) mac = "";
        if (mSelectedMac.equals(mac)) return; // No change
        mSelectedMac = mac;
        sortDevices(); // Re-sort when selection changes
        notifyDataSetChanged();
    }

    @Override
    public long getItemId(int position) {
        // 使用 MAC 地址的哈希码作为唯一 ID
        // 这需要 setHasStableIds(true)
        return mDevices.get(position).hashCode();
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
        holder.tvName.setText(device.name != null && !device.name.isEmpty() ? device.name : "Unknown");
        // Display Device ID if available, otherwise MAC
        holder.tvMac.setText(device.deviceId != null ? device.deviceId : device.mac);
        holder.tvRssiA.setText("RSSI A: " + device.rssiA);
        holder.tvRssiB.setText("RSSI B: " + device.rssiB);
        holder.tvDist.setText(String.format(Locale.getDefault(), "Dist: %.1fm", device.distance));

        boolean isSelected = device.mac.equals(mSelectedMac);
        holder.rootLayout.setBackgroundResource(isSelected ? R.color.colorVeryLightBlue : R.color.bg_surface);
        
        holder.rootLayout.setOnClickListener(v -> {
            if (mListener != null) {
                mListener.onDeviceClick(device);
            }
        });

        holder.rootLayout.setOnLongClickListener(v -> {
            if (mLongListener != null) {
                return mLongListener.onDeviceLongClick(device);
            }
            return false;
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
