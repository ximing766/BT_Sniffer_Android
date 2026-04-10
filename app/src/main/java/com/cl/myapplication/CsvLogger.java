package com.cl.myapplication;

import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;

public class CsvLogger {
    private static final String TAG = "CsvLogger";
    private static final String DIR_PATH = "/data/local/tmp/rssi";    
    private static final String FILE_NAME = "rssi_log.csv";
    private static final Object LOCK = new Object();

    public static void logRssi(int rssiA, int rssiB, boolean isSkipped) {
        new Thread(() -> {
            synchronized (LOCK) {
                File dir = new File(DIR_PATH);
                if (!dir.exists()) {
                    boolean created = dir.mkdirs();
                    if (!created) {
                        Log.e(TAG, "Failed to create directory: " + DIR_PATH);
                        return;
                    }
                }

                File file = new File(dir, FILE_NAME);
                boolean isNewFile = !file.exists();

                try (FileOutputStream fos = new FileOutputStream(file, true);
                     PrintWriter writer = new PrintWriter(fos)) {
                    
                    if (isNewFile) {
                        writer.println("RSSI-A,RSSI-B,SKIP?");
                    }
                    
                    writer.println(rssiA + "," + rssiB + "," + (isSkipped ? 1 : 0));
                    writer.flush();
                } catch (IOException e) {
                    Log.e(TAG, "Error writing to CSV: " + e.getMessage());
                }
            }
        }).start();
    }
}
