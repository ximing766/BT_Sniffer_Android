package com.cl.myapplication;

public class RssiUpdateEvent {
    public String mac;
    public int rssiA;
    public int rssiB;
    public float distA;
    public float distB;

    public RssiUpdateEvent(String mac, int rssiA, int rssiB, float distA, float distB) {
        this.mac = mac;
        this.rssiA = rssiA;
        this.rssiB = rssiB;
        this.distA = distA;
        this.distB = distB;
    }
}
