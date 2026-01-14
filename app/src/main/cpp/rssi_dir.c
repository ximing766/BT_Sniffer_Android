// Direction estimator native C implementation
// Matches Python behavior in rssi_dir.py

#include <stdlib.h>
#include <math.h>
#include <string.h>
#include <stdint.h>
#include <stddef.h>
#include "../include/rssi_dir.h"

#if !defined(_WIN32)
#include <unistd.h>
#endif

typedef struct {
    float angle_history[5];
    int   history_count;
    int   history_index;
    int   last_side; // -1: Left(A), 1: Right(B), 0: Unknown
} de_state;

static de_state g_state = { {0}, 0, 0, 0 };
// Lookup table keys and values (delta_rssi -> angle)
static const float NEAR_KEYS[]   = {-15,-12,-9,-6,-4,-2, 0, 2, 4, 6, 9,12,15};
static const float NEAR_VALS[]   = {-90,-75,-60,-45,-30,-15, 0,15,30,45,60,75,90};
static const int   NEAR_SIZE     = 13;

static const float MID_KEYS[]    = {-10,-8,-6,-4,-3,-2, 0, 2, 3, 4, 6, 8,10};
static const float MID_VALS[]    = {-90,-75,-60,-45,-30,-15, 0,15,30,45,60,75,90};
static const int   MID_SIZE      = 13;

static const float FAR_KEYS[]    = { -8,-6,-5,-4,-3,-2, 0, 2, 3, 4, 5, 6, 8};
static const float FAR_VALS[]    = { -90,-75,-60,-45,-30,-15, 0,15,30,45,60,75,90};
static const int   FAR_SIZE      = 13;

// Zone thresholds
static const float ZONE_NEAR = -50.0f;
static const float ZONE_MID  = -60.0f;
static const float ZONE_FAR  = -70.0f;
static const float HYST_DB   = 3.0f;

static float interpolate_angle(const float* keys, const float* values, int n, float delta) {
    if (delta <= keys[0]) {
        return values[0];
    } else if (delta >= keys[n-1]) {
        return values[n-1];
    }
    for (int i = 0; i < n - 1; ++i) {
        float k1 = keys[i], k2 = keys[i+1];
        if (k1 <= delta && delta <= k2) {
            float v1 = values[i], v2 = values[i+1];
            float ratio = (delta - k1) / (k2 - k1);
            return v1 + ratio * (v2 - v1);
        }
    }
    return 0.0f;
}

static float round1(float x) {
    // Round to 1 decimal place
    return floorf(x * 10.0f + 0.5f) / 10.0f;
}

RSIIDIR_API void de_reset_history(void) {
    for (int i = 0; i < 5; ++i) g_state.angle_history[i] = 0.0f;
    g_state.history_count = 0;
    g_state.history_index = 0;
    g_state.last_side = 0;
}

RSIIDIR_API float de_estimate_angle(float rssi_a, float rssi_b, float dist_cm) {

    float raw_diff   = rssi_b - rssi_a;
    float delta_rssi = raw_diff;

    // Hysteresis state machine (real-world mapping)
    // delta>0 (rssi_b stronger) => Right(B), delta<0 => Left(A)
    if (g_state.last_side == 0) {
        if (raw_diff > 0.0f) g_state.last_side = 1;   // Right(B)
        else if (raw_diff < 0.0f) g_state.last_side = -1; // Left(A)
    } else if (g_state.last_side == -1) { // Left(A)
        if (raw_diff > HYST_DB) {
            g_state.last_side = 1; // switch to Right(B)
        } else {
            // Keep left: clamp delta to non-positive
            if (delta_rssi > 0.0f) delta_rssi = 0.0f;
        }
    } else if (g_state.last_side == 1) { // Right(B)
        if (raw_diff < -HYST_DB) {
            g_state.last_side = -1; // switch to Left(A)
        } else {
            // Keep right: clamp delta to non-negative
            if (delta_rssi < 0.0f) delta_rssi = 0.0f;
        }
    }

    // Zone selection: prefer distance if provided, else fallback to average RSSI
    const float* keys = FAR_KEYS;
    const float* vals = FAR_VALS;
    int size = FAR_SIZE;
    if (dist_cm >= 0.0f) {
        if (dist_cm < 100.0f) {
            keys = NEAR_KEYS; vals = NEAR_VALS; size = NEAR_SIZE;
        } else if (dist_cm < 300.0f) {
            keys = MID_KEYS;  vals = MID_VALS;  size = MID_SIZE;
        } else {
            keys = FAR_KEYS;  vals = FAR_VALS;  size = FAR_SIZE;
        }
    } else {
        float avg_rssi = (rssi_a + rssi_b) * 0.5f;
        if (avg_rssi > ZONE_NEAR) {
            keys = NEAR_KEYS; vals = NEAR_VALS; size = NEAR_SIZE;
        } else if (avg_rssi > ZONE_MID) {
            keys = MID_KEYS;  vals = MID_VALS;  size = MID_SIZE;
        } else {
            keys = FAR_KEYS;  vals = FAR_VALS;  size = FAR_SIZE;
        }
    }

    float raw_angle = interpolate_angle(keys, vals, size, delta_rssi);

    // No sign flip: lookup tables map delta>0 -> +angle (Right), delta<0 -> -angle (Left)

    // Weighted smoothing (new 0.6, history 0.4)
    float avg_history = raw_angle;
    if (g_state.history_count > 0) {
        float sum = 0.0f;
        for (int i = 0; i < g_state.history_count; ++i) sum += g_state.angle_history[i];
        avg_history = sum / (float)g_state.history_count;
    }
    float final_angle = raw_angle * 0.6f + avg_history * 0.4f;

    // Push raw angle into circular history buffer
    g_state.angle_history[g_state.history_index] = raw_angle;
    g_state.history_index = (g_state.history_index + 1) % 5;
    if (g_state.history_count < 5) g_state.history_count += 1;

    return round1(final_angle);
}

RSIIDIR_API int de_selftest(float* out_angles, float* out_dists, int max_items) {
    if (!out_angles || !out_dists || max_items <= 0) return -1;
    const float tests[][3] = {
        {-54.0f, -66.0f, 50.0f},
        {-70.0f, -60.0f, 316.0f},
        {-65.5f, -65.5f, 178.0f},
        {-58.0f, -72.0f, 79.0f},
        {-74.0f, -68.0f, 501.0f},
    };
    int n = (int)(sizeof(tests)/sizeof(tests[0]));
    if (n > max_items) n = max_items;
    de_reset_history();
    for (int i = 0; i < n; ++i) {
        float a = tests[i][0], b = tests[i][1], d = tests[i][2];
        float ang = de_estimate_angle(a, b, d);
        out_angles[i] = ang;
        out_dists[i]  = d;
    }
    return n;
}

static unsigned char uart_checksum(unsigned char cmd, unsigned char len, const unsigned char* data, unsigned int n) {
    unsigned char c = cmd ^ len;
    for (unsigned int i = 0; i < n; ++i) c ^= data[i];
    return c;
}

RSIIDIR_API int uart_build_frame(unsigned char cmd,
                                 const unsigned char* data,
                                 unsigned int len,
                                 unsigned char* out_buf,
                                 unsigned int out_size) {
    unsigned int frame_len = 2 + 1 + 1 + len + 1;
    if (!out_buf || out_size < frame_len) return -1;
    out_buf[0] = 0xAA;
    out_buf[1] = 0x55;
    out_buf[2] = cmd;
    out_buf[3] = (unsigned char)len;
    if (len && data) memcpy(out_buf + 4, data, len);
    out_buf[4 + len] = uart_checksum(cmd, (unsigned char)len, data, len);
    return (int)frame_len;
}

// ------------------------------------------------------------------------------------------------
// UART Sending Implementation
// ------------------------------------------------------------------------------------------------

// Core send function using File Descriptor
RSIIDIR_API int uart_send_frame_fd(int fd, const unsigned char* frame, unsigned int frame_len) {
    if (fd < 0 || !frame || frame_len == 0) return -1;
#if defined(_WIN32)
    return -1;
#else
    // Use write directly
    int w = (int)write(fd, frame, frame_len);
    // Optional: fsync(fd) or tcdrain(fd) if needed, but might block
    return w;
#endif
}

#if defined(_WIN32)
RSIIDIR_API int uart_send_frame(const char* tty_path,
                                int baud,
                                const unsigned char* frame,
                                unsigned int frame_len) {
    (void)tty_path; (void)baud; (void)frame; (void)frame_len;
    return -1;
}
#else
#include <termios.h>
#include <fcntl.h>
#include <errno.h>

static speed_t map_baud(int baud) {
    switch (baud) {
        case 9600: return B9600;
        case 19200: return B19200;
        case 38400: return B38400;
        case 57600: return B57600;
        case 115200: return B115200;
        case 921600: return B921600;
        case 1000000: return B1000000;
        default: return B1000000;
    }
}

RSIIDIR_API int uart_send_frame(const char* tty_path,
                                int baud,
                                const unsigned char* frame,
                                unsigned int frame_len) {
    if (!tty_path || !frame || frame_len == 0) return -1;
    int fd = open(tty_path, O_RDWR | O_NOCTTY | O_SYNC);
    if (fd < 0) return -2;
    struct termios tio;
    if (tcgetattr(fd, &tio) != 0) { close(fd); return -3; }
    cfmakeraw(&tio);
    speed_t spd = map_baud(baud);
    cfsetispeed(&tio, spd);
    cfsetospeed(&tio, spd);
    tio.c_cflag |= (CLOCAL | CREAD);
    tio.c_cflag &= ~CRTSCTS;
    tio.c_cflag &= ~PARENB;
    tio.c_cflag &= ~CSTOPB;
    tio.c_cflag &= ~CSIZE;
    tio.c_cflag |= CS8;
    if (tcsetattr(fd, TCSANOW, &tio) != 0) { close(fd); return -4; }
    
    // Delegate to FD-based sender
    int w = uart_send_frame_fd(fd, frame, frame_len);
    
    tcdrain(fd);
    close(fd);
    return w;
}
#endif

// ------------------------------------------------------------------------------------------------
// Command Helpers
// ------------------------------------------------------------------------------------------------

static int send_simple(const char* tty_path, int baud, unsigned char cmd,
                       const unsigned char* data, unsigned int len) {
    unsigned char buf[256];
    int n = uart_build_frame(cmd, data, len, buf, sizeof(buf));
    if (n <= 0) return -1;
    return uart_send_frame(tty_path, baud, buf, (unsigned int)n);
}

static int send_simple_fd(int fd, unsigned char cmd,
                       const unsigned char* data, unsigned int len) {
    unsigned char buf[256];
    int n = uart_build_frame(cmd, data, len, buf, sizeof(buf));
    if (n <= 0) return -1;
    return uart_send_frame_fd(fd, buf, (unsigned int)n);
}

RSIIDIR_API int uart_send_cmd(const char* tty_path, int baud, unsigned char type) {
    switch (type) {
        case CMD_START_SCAN: // start scan
        case CMD_STOP_SCAN: // stop scan
        case CMD_CLEAR_FILTER: // clear filter
        case CMD_REBOOT: // reboot
        case CMD_ENTER_DFU: // enter ota
        case CMD_GET_VERSION: // get version
        case CMD_DISTANCE_CALIB: // distance calibration
            return send_simple(tty_path, baud, type, NULL, 0);
        default:
            return -1;
    }
}

RSIIDIR_API int uart_send_cmd_with_data(const char* tty_path, int baud, unsigned char type,
                                        const unsigned char* data, unsigned int len) {
    return send_simple(tty_path, baud, type, data, len);
}

RSIIDIR_API int uart_send_cmd_fd(int fd, unsigned char type) {
    switch (type) {
        case CMD_START_SCAN: 
        case CMD_STOP_SCAN: 
        case CMD_CLEAR_FILTER: 
        case CMD_REBOOT: 
        case CMD_ENTER_DFU: 
        case CMD_GET_VERSION: 
        case CMD_DISTANCE_CALIB: 
            return send_simple_fd(fd, type, NULL, 0);
        default:
            return -1;
    }
}

RSIIDIR_API int uart_send_cmd_with_data_fd(int fd, unsigned char type,
                                           const unsigned char* data, unsigned int len) {
    return send_simple_fd(fd, type, data, len);
}
