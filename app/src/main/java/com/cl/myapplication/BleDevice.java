package com.cl.myapplication;

public class BleDevice {
    public String mac;
    public String name;
    public String deviceId; // New Field for Device ID
    public int rssiA = -100; // Port 1
    public int rssiB = -100; // Port 2
    public int lastValidRssiA = -100; // Last normal RSSI
    public int lastValidRssiB = -100; // Last normal RSSI
    public float distA = -1; // Port 1 Distance
    public float distB = -1; // Port 2 Distance
    public float distance = 0; // Average Distance
    public long lastUpdate;
    public float angle = 0;
    public float lastAngle = 0; // Cache for hysteresis filter

    // FPS tracking for Port A
    public int frameCountA = 0;
    public long lastFpsTimeA = 0;
    public int currentFpsA = 0;

    // FPS tracking for Port B
    public int frameCountB = 0;
    public long lastFpsTimeB = 0;
    public int currentFpsB = 0;

    // Flags for synchronized angle calculation
    public boolean hasNewRssiA = false;
    public boolean hasNewRssiB = false;

    public BleDevice(String mac, String name) {
        this.mac = mac;
        this.name = name;
        this.lastUpdate = System.currentTimeMillis();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BleDevice bleDevice = (BleDevice) o;
        return mac.equals(bleDevice.mac);
    }

    @Override
    public int hashCode() {
        return mac.hashCode();
    }
}
