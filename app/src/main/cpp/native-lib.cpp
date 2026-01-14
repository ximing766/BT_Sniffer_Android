#include <jni.h>
#include <string>
#include <android/log.h>
#include "rssi_dir.h"

#define LOG_TAG "BLE_JNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT void JNICALL
Java_com_cl_myapplication_RssiDirNative_resetHistory(
        JNIEnv* env,
        jobject /* this */) {
    LOGI("Calling de_reset_history");
    de_reset_history();
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_cl_myapplication_RssiDirNative_estimateAngle(
        JNIEnv* env,
        jobject /* this */,
        jfloat rssi_a,
        jfloat rssi_b,
        jfloat dist_cm) {
    
    LOGI("Calling de_estimate_angle with rssi_a=%f, rssi_b=%f, dist_cm=%f", rssi_a, rssi_b, dist_cm);
    float result = de_estimate_angle(rssi_a, rssi_b, dist_cm);
    LOGI("de_estimate_angle returned: %f", result);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_cl_myapplication_RssiDirNative_selfTest(
        JNIEnv* env,
        jobject /* this */) {
    
    const int MAX_ITEMS = 5;
    float angles[MAX_ITEMS];
    float dists[MAX_ITEMS];
    
    LOGI("Calling de_selftest with max_items=%d", MAX_ITEMS);
    int count = de_selftest(angles, dists, MAX_ITEMS);
    LOGI("de_selftest returned count: %d", count);
    
    if (count > 0) {
        for (int i = 0; i < count && i < MAX_ITEMS; ++i) {
             LOGI("Selftest Item [%d]: Angle=%f, Dist=%f", i, angles[i], dists[i]);
        }
    } else {
        LOGE("de_selftest returned no items or error");
    }
    
    return count;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_cl_myapplication_RssiDirNative_uartSendCmd(
        JNIEnv* env,
        jobject /* this */,
        jstring tty_path,
        jint baud,
        jint type) {
    
    const char *path = env->GetStringUTFChars(tty_path, 0);
    LOGI("Calling uart_send_cmd with path=%s, baud=%d, type=%d", path, baud, type);
    
    int result = uart_send_cmd(path, baud, (unsigned char)type);
    
    env->ReleaseStringUTFChars(tty_path, path);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_cl_myapplication_RssiDirNative_uartSendCmdWithData(
        JNIEnv* env,
        jobject /* this */,
        jstring tty_path,
        jint baud,
        jint type,
        jbyteArray data,
        jint len) {
            
    const char *path = env->GetStringUTFChars(tty_path, 0);
    jbyte *bytes = env->GetByteArrayElements(data, 0);
    unsigned char *unsigned_bytes = (unsigned char *)bytes;
    
    LOGI("Calling uart_send_cmd_with_data with path=%s, baud=%d, type=%d, len=%d", path, baud, type, len);
    
    int result = uart_send_cmd_with_data(path, baud, (unsigned char)type, unsigned_bytes, len);
    
    env->ReleaseStringUTFChars(tty_path, path);
    env->ReleaseByteArrayElements(data, bytes, 0);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_cl_myapplication_RssiDirNative_uartSendCmdFd(
        JNIEnv* env,
        jobject /* this */,
        jint fd,
        jint type) {
    
    LOGI("Calling uart_send_cmd_fd with fd=%d, type=%d", fd, type);
    int result = uart_send_cmd_fd(fd, (unsigned char)type);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_cl_myapplication_RssiDirNative_uartSendCmdWithDataFd(
        JNIEnv* env,
        jobject /* this */,
        jint fd,
        jint type,
        jbyteArray data,
        jint len) {
            
    jbyte *bytes = env->GetByteArrayElements(data, 0);
    unsigned char *unsigned_bytes = (unsigned char *)bytes;
    
    LOGI("Calling uart_send_cmd_with_data_fd with fd=%d, type=%d, len=%d", fd, type, len);
    
    int result = uart_send_cmd_with_data_fd(fd, (unsigned char)type, unsigned_bytes, len);
    
    env->ReleaseByteArrayElements(data, bytes, 0);
    return result;
}
