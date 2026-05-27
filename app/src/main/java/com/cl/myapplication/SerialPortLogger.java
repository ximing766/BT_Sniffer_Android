package com.cl.myapplication;

import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SerialPortLogger {

    private static final String TAG = "SerialPortLogger";
    private static final String LOG_DIR = "/data/local/tmp";
    private static final int MAX_LOG_FILES = 10;

    private File logFile;
    private FileOutputStream outputStream;
    private ExecutorService executorService;
    private boolean isLogging = false;

    public SerialPortLogger(String portName) {
        executorService = Executors.newSingleThreadExecutor();
        startLogging(portName);
    }

    private void startLogging(String portName) {
        executorService.submit(() -> {
            try {
                File dir = new File(LOG_DIR);
                if (!dir.exists()) {
                    dir.mkdirs();
                }

                String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
                String safePortName = portName != null ? portName.replace("/", "_") : "unknown";
                String fileName = "serial_" + safePortName + "_" + timestamp + ".log";
                logFile = new File(dir, fileName);

                outputStream = new FileOutputStream(logFile, true);
                isLogging = true;
                Log.i(TAG, "Started logging to: " + logFile.getAbsolutePath());
                
                cleanOldLogs(dir);
            } catch (IOException e) {
                Log.e(TAG, "Error creating log file: " + e.getMessage());
            }
        });
    }

    private void cleanOldLogs(File dir) {
        File[] files = dir.listFiles((d, name) -> name.startsWith("serial_") && name.endsWith(".log"));
        if (files != null && files.length > MAX_LOG_FILES) {
            Arrays.sort(files, new Comparator<File>() {
                @Override
                public int compare(File f1, File f2) {
                    return Long.compare(f1.lastModified(), f2.lastModified());
                }
            });
            for (int i = 0; i < files.length - MAX_LOG_FILES; i++) {
                if (files[i].delete()) {
                    Log.i(TAG, "Deleted old log file: " + files[i].getName());
                }
            }
        }
    }

    public void logData(byte[] data) {
        if (!isLogging || data == null || data.length == 0) return;
        executorService.submit(() -> {
            try {
                if (outputStream != null) {
                    outputStream.write(data);
                    outputStream.flush();
                }
            } catch (IOException e) {
                Log.e(TAG, "Error writing to log file: " + e.getMessage());
            }
        });
    }

    public void stopLogging() {
        if (!isLogging) return;
        isLogging = false;
        executorService.submit(() -> {
            try {
                if (outputStream != null) {
                    outputStream.close();
                    outputStream = null;
                    Log.i(TAG, "Stopped logging. Saved file: " + (logFile != null ? logFile.getAbsolutePath() : ""));
                }
            } catch (IOException e) {
                Log.e(TAG, "Error closing log file: " + e.getMessage());
            } finally {
                executorService.shutdown();
            }
        });
    }
}
