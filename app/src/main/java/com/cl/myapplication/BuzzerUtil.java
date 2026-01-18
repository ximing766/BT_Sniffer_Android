package com.cl.myapplication;

import java.io.FileOutputStream;
import java.io.IOException;

public class BuzzerUtil {

    private static final String BUZZER_PATH = "/sys/kernel/kobject_example/foo";
    private static boolean mLastState = false; // Cache state to avoid repetitive IO

    public static void setBuzzer(boolean on) {
        if (on == mLastState) return;

        try (FileOutputStream fos = new FileOutputStream(BUZZER_PATH)) {
            String command = on ? "201" : "202";
            fos.write(command.getBytes());
            mLastState = on;
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
