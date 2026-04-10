package com.cl.myapplication;

public class RssiDirNative {
    static {
        try {
            System.loadLibrary("uwbota_jni");
        } catch (UnsatisfiedLinkError e) {
            e.printStackTrace();
        }
    }

    private static final RssiDirNative INSTANCE = new RssiDirNative();
    public static RssiDirNative getInstance() {
        return INSTANCE;
    }

    /**
     * Reset the angle history.
     * Call this function when the BT Device needs to be switched to another one.
     */
    public native void resetHistory();

    /**
     * Estimate the angle between two RSSI sources.
     *
     * @param rssiA The RSSI value of the first source
     * @param rssiB The RSSI value of the second source
     * @param distCm dist_a or dist_b
     * @return The estimated angle in degrees
     */
    public native float estimateAngle(float rssiA, float rssiB, float distCm);

    /**
     * Run a self-test for the angle estimator.
     *
     * @return The number of test items returned, or error code
     */
    public native int selfTest();

    /**
     * Send a fixed command by type.
     *
     * @param ttyPath Serial port path (e.g., "/dev/ttyS0")
     * @param baud Baud rate
     * @param type Command type (e.g., 0x01 for start scan)
     * (start/stop/clear/reboot/ota/version)
     *  0x01,0x02,0x04,0x05,0x10,0x20
     *  0x06 (GATT), 0x07 (Filter Lower) use uartSendCmdWithData
     * @return Bytes written on success (>0), < 0 on error
     */
    public native int uartSendCmd(String ttyPath, int baud, int type);

    /**
     * Send a command with data.
     *
     * @param ttyPath Serial port path
     * @param baud Baud rate
     * @param type Command type
     * @param data Data byte array
     * @param len Length of data
     * @return Bytes written on success (>0), < 0 on error
     */
    public native int uartSendCmdWithData(String ttyPath, int baud, int type, byte[] data, int len);

    /**
     * Send a fixed command by File Descriptor (Recommended)
     * Use this if you already have the SerialPort opened in Java.
     *
     * @param fd The file descriptor (int) of the serial port
     * @param type Command type
     * @return Bytes written on success (>0), < 0 on error
     */
    public native int uartSendCmdFd(int fd, int type);

    /**
     * Send a command with data by File Descriptor (Recommended)
     *
     * @param fd The file descriptor (int) of the serial port
     * @param type Command type
     * @param data Data byte array
     * @param len Length of data
     * @return Bytes written on success (>0), < 0 on error
     */
    public native int uartSendCmdWithDataFd(int fd, int type, byte[] data, int len);
}
