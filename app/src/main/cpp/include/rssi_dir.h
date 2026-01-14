// Copyright (C) 2025
// Direction estimator native C API

#pragma once

#if defined(_WIN32)
#  define RSIIDIR_API __declspec(dllexport)
#elif defined(__GNUC__)
#  define RSIIDIR_API __attribute__((visibility("default")))
#else
#  define RSIIDIR_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

#define CMD_START_SCAN      0x01
#define CMD_STOP_SCAN       0x02
#define CMD_SET_FILTER      0x03
#define CMD_CLEAR_FILTER    0x04
#define CMD_REBOOT          0x05
#define CMD_ENTER_DFU       0x10
#define CMD_GET_VERSION     0x20
#define CMD_DISTANCE_CALIB  0x21

/*
 * @brief Reset the angle history
 *
 * Call this function when the BT Device needs to be switch to another one.
 */
RSIIDIR_API void  de_reset_history(void);
/*
 * @brief Estimate the angle between two RSSI sources
 *
 * @param rssi_a The RSSI value of the first source
 * @param rssi_b The RSSI value of the second source
 * @param dist_cm dist_a or dist_b
 * @return The estimated angle in degrees
 */
RSIIDIR_API float de_estimate_angle(float rssi_a, float rssi_b, float dist_cm);

/*
 * @brief Run a self-test for the angle estimator
 */
RSIIDIR_API int   de_selftest(float* out_angles, float* out_dists, int max_items);
/*
 * @brief Send a fixed command by type
 *
 * (start/stop/clear/reboot/ota/version)
 *  0x01,0x02,0x04,0x05,0x10,0x20
 */
RSIIDIR_API int   uart_send_cmd(const char* tty_path, int baud, unsigned char type);

// 0x03 : Set filter IDs    e.g. data = [0x01,0x02] filter ID 0x01,0x02
// 0x21 : Distance calibration
// - **RSSI_D0_ABS**: 100 ~ 50 dBm
// - **N_VALUE_X10**: 10 - 50
//  e.g. data = [0x32,0x1E] RSSI_D0_ABS = -50 dBm, N_VALUE_X10 = 30 (recommended)
RSIIDIR_API int   uart_send_cmd_with_data(const char* tty_path, int baud, unsigned char type,
                                          const unsigned char* data, unsigned int len);

/*
 * @param fd The file descriptor of the opened serial port
 */
RSIIDIR_API int   uart_send_cmd_fd(int fd, unsigned char type);

/*
 * @brief Send a command with data by File Descriptor
 */
RSIIDIR_API int   uart_send_cmd_with_data_fd(int fd, unsigned char type,
                                             const unsigned char* data, unsigned int len);

#ifdef __cplusplus
}
#endif
