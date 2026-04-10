# Android JNI 集成实现文档

本文档将 NDK 编译 C 库 (`librssi_dir.so`) 集成到 Android 项目，并通过 JNI 封装供上层 Kotlin/Java 代码调用。

## 1. 整体架构

*   **原始 C 库**: `librssi_dir.so` (预编译库，包含核心算法)
*   **JNI 封装层**: `libxxx_jni.so` (由 `native-lib.cpp` 编译而来)
*   **应用层**: `RssiDirNative.java` (Java 接口)

## 2. 文件目录结构

```text
app/src/main/
├── cpp/
│   ├── include/
│   │   └── rssi_dir.h          # 原始 C 库的头文件 (API 定义)
│   ├── native-lib.cpp          # JNI 实现代码 (C++ source)
│   └── CMakeLists.txt          # 构建脚本 (链接配置)
├── jniLibs/
│   └── arm64-v8a/
│       └── librssi_dir.so      # 预编译的原始 C 动态库
└── java/com/example/xxx/
    └── RssiDirNative.java        # Java 层的调用接口
```

## 3. 实现步骤详解

### 第一步：导入预编译库 (Prebuilt Library)

将编译好的 `.so` 文件放置在 `jniLibs` 目录下对应的架构文件夹中（如 `arm64-v8a`），并将对应的头文件放入 `cpp/include`。

*   **库文件**: `app/src/main/jniLibs/arm64-v8a/librssi_dir.so`
*   **头文件**: `app/src/main/cpp/include/rssi_dir.h`

### 第二步：配置 CMake 构建脚本

1.  **导入**`librssi_dir.so`。
2.  **编译**`native-lib.cpp` 并**链接**到该库。

### 第三步：实现 JNI 封装层 (C++)

在 `native-lib.cpp` 中，按照 JNI 规范编写函数。

### 第四步：定义 Kotlin 接口

在 Kotlin 层创建一个 `object`（单例），加载生成的 JNI 库，并声明 `external` 方法。

## 4. 运行时流程

1.  App 启动，访问 `RssiDirNative` 类。
2.  `init` 代码块执行，调用 `System.loadLibrary("xxx_jni")`。

## 5. 串口命令协议说明

### 5.1 通用控制指令 (无数据负载)
通过 `uart_send_cmd` 接口发送，仅包含指令类型 (Command Type)。

| 指令名称 | 16进制码 | 说明 |
| :--- | :--- | :--- |
| **Start** | `0x01` | 开始扫描/工作 |
| **Stop** | `0x02` | 停止扫描/工作 |
| **Clear** | `0x04` | 清除过滤ID |
| **Reboot** | `0x05` | 重启设备 |
| **OTA** | `0x10` | 进入 OTA 升级模式 |
| **Version** | `0x20` | 查询版本信息 |

### 5.2 参数配置指令 (带数据负载)
通过 `uart_send_cmd_with_data` 接口发送，包含指令类型及具体参数数据。

#### 5.2.1 设置过滤 ID (Set Filter IDs)
*   **指令码**: `0x03`
*   **数据格式**: Byte Array (ID 列表)
*   **说明**: 设置需要过滤的设备 ID 列表。
*   **示例**: `data = [0x01, 0x02]` 表示只接收 ID 为 01 和 02 的设备数据。

#### 5.2.2 距离校准 (Distance Calibration)
*   **指令码**: `0x21`
*   **数据格式**: 2 Bytes `[RSSI_D0_ABS, N_VALUE_X10]`
    1.  **Byte 0**: `RSSI_D0_ABS` - 1米处 RSSI 的绝对值 (dBm)。
    2.  **Byte 1**: `N_VALUE_X10` - 环境衰减因子 N 的 10 倍值。
*   **说明**: 用于校准测距算法参数。
*   **示例**: `data = [0x32, 0x1E]`
    *   `0x32` (Hex) = 50 (Dec) -> 表示 1米处 RSSI 为 -50 dBm。
    *   `0x1E` (Hex) = 30 (Dec) -> 表示环境因子 N = 3.0。

#### 5.2.3 GATT 连接控制 (GATT)
*   **指令码**: `0x06`
*   **数据格式**: 1 Byte `[STATUS]`
    1.  **Byte 0**: `0` 表示关闭，`1` 表示开启。
*   **说明**: 开启或关闭 Apple GATT 连接。
*   **示例**: `data = [0x01]` 表示开启 GATT。

#### 5.2.4 Lower 过滤控制 (Filter Lower)
*   **指令码**: `0x07`
*   **数据格式**: 1 Byte `[STATUS]`
    1.  **Byte 0**: `0` 表示关闭，`1` 表示开启。
*   **说明**: 开启或关闭 Lower Filter 功能。
*   **示例**: `data = [0x01]` 表示开启 Lower Filter。

### 5.3.3 串口接口
**提供了两类串口接口**：
1. **基于路径的接口**：`uart_send_cmd`、`uart_send_cmd_with_data`
2. **基于文件描述符的接口**：`uart_send_cmd_fd`、`uart_send_cmd_with_data_fd`
3. **使用时应当基于串口状态自动切换接口**：
    * 若串口已打开，优先使用基于文件描述符的接口。
    * 若串口未打开，使用基于路径的接口。

### 5.3.4 串口参数
**串口参数**：
*   **波特率**: 460800 bps
*   **数据位**: 8 bits
*   **无校验位**
*   **1 个停止位**

