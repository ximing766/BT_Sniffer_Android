#!/usr/bin/env python3
# -*- coding: utf-8 -*-

# Copyright (C) 2025  Qilang² <ximing766@gmail.com>

from PyQt6.QtWidgets import (QWidget, QVBoxLayout, QHBoxLayout, QGridLayout, 
                            QGroupBox, QLabel, QSplitter, QSizePolicy, QMenu, QScrollArea, QFrame)
from PyQt6.QtSerialPort import QSerialPort, QSerialPortInfo
from PyQt6.QtCore import Qt, QTimer, QIODevice, QPointF, QRectF, QRegularExpression, QThread, pyqtSignal, QDateTime, QUrl
from PyQt6.QtGui import QPainter, QColor, QPen, QFont, QBrush, QPolygonF, QRegularExpressionValidator, QDesktopServices, QAction
from qfluentwidgets import (ComboBox, PushButton, LineEdit, TextEdit, ToolButton, CheckBox,
                           StrongBodyLabel, CaptionLabel, FluentIcon as FIF,
                           CardWidget, SimpleCardWidget, InfoBar, ScrollArea)
import math
import re
import time
import os
from rssi_dir import DirectionEstimator
from pages import BasePage
from core.simple_logger import SimpleLogger

# SerialReadThread removed to prevent thread affinity crash


# BM Serial Card
class SerialConfigWidget(CardWidget):
    line_received = pyqtSignal(str) # Signal for external parsers (emits decoded string)

    def __init__(self, title, parent=None):
        super().__init__(parent)
        self.serial = QSerialPort()
        # self.read_thread = None # Removed threading to fix crash
        self.logger = SimpleLogger()
        self.log_file_path = None
        
        # Data buffers
        self.received_lines = [] # List of bytes objects for re-rendering
        self.max_lines = 10000
        self.serial_buffer = bytearray()
        self.split_on_newline = True
        self._last_buffer_update_ts = 0.0
        
        # Timer for idle flush
        self.flush_timer = QTimer(self)
        self.flush_timer.setInterval(100)
        self.flush_timer.timeout.connect(self.check_flush_buffer)
        
        layout = QVBoxLayout(self)
        layout.setContentsMargins(5, 5, 5, 5)

        title = QLabel(title)
        
        grid = QGridLayout()
        grid.setVerticalSpacing(10)
        
        self.port_combo = ComboBox()
        self.refresh_ports()
        grid.addWidget(self.port_combo, 0, 0)
        
        self.baud_combo = ComboBox()
        self.baud_combo.addItems(['9600', '115200', '460800', '1000000', '3000000'])
        self.baud_combo.setCurrentText('460800')
        grid.addWidget(self.baud_combo, 0, 1)

        self.btn_refresh = ToolButton(FIF.SYNC)
        self.btn_refresh.clicked.connect(self.refresh_ports)
        grid.addWidget(self.btn_refresh, 0, 2)

        self.btn_open = ToolButton(FIF.PLAY)
        self.btn_open.clicked.connect(self.toggle_serial)
        grid.addWidget(self.btn_open, 0, 3)

        self.btn_clear = ToolButton(FIF.DELETE)
        self.btn_clear.clicked.connect(self.clear_log)
        grid.addWidget(self.btn_clear, 0, 4)

        
        
        self.btn_hex_rec = CheckBox("HEX")
        self.btn_hex_rec.clicked.connect(self.toggle_hex_rec_mode)
        grid.addWidget(self.btn_hex_rec, 1, 0)
        
        self.chk_timestamp = CheckBox("TIME")
        self.chk_timestamp.setToolTip("显示时间戳")
        self.chk_timestamp.setChecked(False)
        grid.addWidget(self.chk_timestamp, 1, 1)
        
        self.chk_autoscroll = CheckBox("AUTO")
        self.chk_autoscroll.setToolTip("自动滚动")
        self.chk_autoscroll.setChecked(True)
        grid.addWidget(self.chk_autoscroll, 1, 2)   

        self.btn_open_log = ToolButton(FIF.DOCUMENT)
        self.btn_open_log.setFixedWidth(40)
        self.btn_open_log.setToolTip("打开当前日志文件")
        self.btn_open_log.clicked.connect(self.open_current_log)
        self.btn_open_log.setEnabled(False)
        grid.addWidget(self.btn_open_log, 1, 3)
        
        self.btn_open_folder = ToolButton(FIF.FOLDER)
        self.btn_open_folder.setFixedWidth(40)
        self.btn_open_folder.setToolTip("打开日志文件夹")
        self.btn_open_folder.clicked.connect(self.open_log_folder)
        grid.addWidget(self.btn_open_folder, 1, 4)
        
        

        send_layout = QHBoxLayout()
        self.send_edit = LineEdit()
        self.send_edit.setText("rssi:-55 or dist:150")
        self.send_edit.setPlaceholderText("发送指令...")
        self.btn_send = ToolButton(FIF.SEND)
        self.btn_send.clicked.connect(self.send_data)
        self.btn_hex = CheckBox("HEX")
        self.btn_hex.clicked.connect(self.toggle_hex_send_mode)
        
        send_layout.addWidget(self.btn_hex)
        send_layout.addWidget(self.send_edit)
        send_layout.addWidget(self.btn_send)
        
        self.log_area = TextEdit()
        self.log_area.setPlaceholderText("接收数据...")
        self.log_area.setReadOnly(True)
        # Set max block count to avoid memory issues (slightly more than max_lines to allow buffer)
        self.log_area.document().setMaximumBlockCount(self.max_lines + 100)

        layout.addWidget(title)
        layout.addLayout(grid)
        layout.addWidget(self.log_area)
        layout.addLayout(send_layout)
        
    def refresh_ports(self):
        self.port_combo.clear()
        ports = QSerialPortInfo.availablePorts()
        for port in ports:
            self.port_combo.addItem(port.portName())
            
    def toggle_serial(self):
        if self.serial.isOpen():
            # Disconnect signals first to avoid pending events
            try:
                self.serial.readyRead.disconnect(self.on_ready_read)
            except: pass
            
            self.serial.close()
            self.flush_timer.stop()
            
            self.btn_open.setIcon(FIF.PLAY)
            self.port_combo.setEnabled(True)
            self.baud_combo.setEnabled(True)
            self.log_area.append(">>> 串口已关闭")
        else:
            port_name = self.port_combo.currentText()
            if not port_name:
                return
                
            self.serial.setPortName(port_name)
            self.serial.setBaudRate(int(self.baud_combo.currentText()))
            
            if self.serial.open(QIODevice.OpenModeFlag.ReadWrite):
                self.btn_open.setIcon(FIF.PAUSE)
                self.port_combo.setEnabled(False)
                self.baud_combo.setEnabled(False)
                self.log_area.append(f">>> 串口 {port_name} 已打开")
                
                # Start logging
                self.log_file_path = self.logger.start_logging(prefix=f"{port_name}")
                self.btn_open_log.setEnabled(True)
                
                # Setup Async Read
                self.serial.readyRead.connect(self.on_ready_read)
                self.serial.errorOccurred.connect(self.handle_serial_error)
                
                # Sync split mode
                self.split_on_newline = not self.btn_hex_rec.isChecked()
                self.serial_buffer.clear()
                self.flush_timer.start()
            else:
                self.log_area.append(f"无法打开串口 {port_name}")

    def on_ready_read(self):
        while self.serial.bytesAvailable():
            data = self.serial.readAll().data()
            if not data: continue
            
            if self.split_on_newline:
                self.serial_buffer.extend(data)
                self._last_buffer_update_ts = time.time()
                
                # Safety limit to prevent memory exhaustion
                if len(self.serial_buffer) > 1024 * 1024:
                     self.serial_buffer = self.serial_buffer[-1024:]
                     
                while True:
                    pos_n = self.serial_buffer.find(b"\n")
                    pos_r = self.serial_buffer.find(b"\r")
                    positions = [p for p in (pos_n, pos_r) if p != -1]
                    if not positions: break
                    
                    line_end = min(positions)
                    line = bytes(self.serial_buffer[:line_end + 1])
                    self.serial_buffer = self.serial_buffer[line_end + 1:]
                    
                    if line.strip():
                        self.handle_data_received(line)
            else:
                self.handle_data_received(data)

    def check_flush_buffer(self):
        if self.split_on_newline and self.serial_buffer:
             now = time.time()
             if now - self._last_buffer_update_ts >= 0.2:
                 line = bytes(self.serial_buffer)
                 self.serial_buffer.clear()
                 if line.strip():
                     self.handle_data_received(line)

    def handle_serial_error(self, error):
        if error == QSerialPort.SerialPortError.NoError: return
        # Don't log if closed cleanly (ResourceError often happens on close/unplug)
        if not self.serial.isOpen() and error == QSerialPort.SerialPortError.ResourceError:
            return
            
        self.log_area.append(f">>> 串口错误: {self.serial.errorString()}")
        if self.serial.isOpen() and error != QSerialPort.SerialPortError.NoError:
             self.toggle_serial()

    def handle_data_received(self, data: bytes):
        # 1. Save raw bytes to buffer
        self.received_lines.append(data)
        if len(self.received_lines) > self.max_lines:
            self.received_lines.pop(0)
            
        # 2. Format for display
        hex_mode = self.btn_hex_rec.isChecked()
        timestamp = self.chk_timestamp.isChecked()
        
        display_text = ""
        if hex_mode:
            display_text = " ".join([f"{b:02X}" for b in data])
        else:
            display_text = data.decode('utf-8', errors='replace').strip()
            
        if not display_text:
            return

        if timestamp:
            time_str = QDateTime.currentDateTime().toString("HH:mm:ss.zzz")
            display_text = f"[{time_str}] {display_text}"
            
        sb = self.log_area.verticalScrollBar()
        prev_val = None
        if not self.chk_autoscroll.isChecked():
            prev_val = sb.value()

        self.log_area.append(display_text)
        
        # 3. Auto Scroll
        if self.chk_autoscroll.isChecked():
            sb.setValue(sb.maximum())
        elif prev_val is not None:
            sb.setValue(prev_val)
            
        self.logger.log(display_text + "\n")
        
        # 5. Emit signal for external parsers (Try to decode as str)
        try:
            str_data = data.decode('utf-8', errors='ignore')
            self.line_received.emit(str_data)
        except:
            pass

    def send_data(self):
        if self.serial.isOpen():
            text = self.send_edit.text() # Don't strip, allow sending spaces/newlines if intended
            if not text: return
            
            try:
                if self.btn_hex.isChecked():
                    # Remove spaces for hex conversion
                    clean_hex = text.replace(" ", "")
                    data = bytes.fromhex(clean_hex)
                else:
                    data = text.encode('utf-8')
                
                self.serial.write(data)
                
            except ValueError:
                InfoBar.error("发送失败", "无效的HEX格式", parent=self)
                return
            except Exception as e:
                InfoBar.error("发送失败", str(e), parent=self)

    def toggle_hex_send_mode(self):
        if self.btn_hex.isChecked():
            self.send_edit.setValidator(QRegularExpressionValidator(QRegularExpression("[0-9A-Fa-f\\s]*")))
            self.send_edit.setPlaceholderText("发送HEX指令 (例: AA BB)...")
        else:
            self.send_edit.setValidator(None)
            self.send_edit.setPlaceholderText("发送指令...")
    
    def toggle_hex_rec_mode(self):
        # Switch split mode
        is_hex = self.btn_hex_rec.isChecked()
        self.split_on_newline = not is_hex
            
        # Re-render log from buffer
        self.log_area.clear()
        timestamp = self.chk_timestamp.isChecked()
        
        # We re-render the last N lines in the new format
        # Note: This might change how lines are split if we switched modes, 
        # but we can only re-display the *chunks* we received.
        # Ideally, we should just re-format the chunks we stored.
        
        sb = []
        for data in self.received_lines:
            if is_hex:
                txt = " ".join([f"{b:02X}" for b in data])
            else:
                txt = data.decode('utf-8', errors='replace').strip()
            
            if not txt: continue
                
            if timestamp:
                # We don't have original timestamps for buffered lines unless we stored them.
                # For simplicity, we skip timestamps on re-render or use current (bad).
                # Or we just don't re-render timestamps for old data.
                # Let's just show the data.
                pass 
                # Ideally we should store (timestamp, data) tuples in received_lines.
            
            # Re-rendering 10000 lines is heavy. Let's limit re-render to 1000 lines.
            sb.append(txt)
            
        # Optimization: batch append
        if len(sb) > 1000:
            sb = sb[-1000:] # Only show last 1000 on toggle to be fast
            
        self.log_area.setPlainText("\n".join(sb))
        
        if self.chk_autoscroll.isChecked():
            self.log_area.verticalScrollBar().setValue(
                self.log_area.verticalScrollBar().maximum()
            )

    def clear_log(self):
        self.log_area.clear()
        self.received_lines.clear()
        
    def open_log_folder(self):
        path = self.logger.get_log_dir()
        QDesktopServices.openUrl(QUrl.fromLocalFile(path))
        
    def open_current_log(self):
        path = self.logger.get_current_log_file()
        if path and os.path.exists(path):
            QDesktopServices.openUrl(QUrl.fromLocalFile(path))
        else:
            InfoBar.warning("提示", "当前没有正在记录的日志文件", parent=self)

# BM: Finder          
class FinderWidget(QWidget):
    def __init__(self, parent=None):
        super().__init__(parent)
        self.rssi_a = -100
        self.rssi_b = -100
        self.dist_a = 0.0
        self.dist_b = 0.0
        self.angle  = 0.0   
        
        self.estimator = DirectionEstimator()
        self.anchor_dist_cm = 10.0  # 仅用于绘图渲染的间距
        
        self.target_valid = False
        
        self.setAutoFillBackground(True)
        palette = self.palette()
        palette.setColor(self.backgroundRole(), QColor("#F0F4F8"))
        self.setPalette(palette)

    def update_data(self, rssi_a, dist_a, rssi_b, dist_b):
        self.rssi_a = rssi_a
        self.dist_a = dist_a
        self.rssi_b = rssi_b
        self.dist_b = dist_b
        
        self.calculate_position()
        self.update() # Trigger repaint
    
    # BM: Position
    def calculate_position(self):
        """ 使用查找表法估算角度 """
        try:
            # 查找表法不需要复杂的三角函数计算
            avg_dist = self.dist_a    # 避免距离跳动使用一个距离
            self.angle = self.estimator.estimate_angle(self.rssi_a, self.rssi_b, avg_dist)
            # print(f"Angle: {self.angle:.1f}°")  
            self.target_valid = True
        except Exception as e:
            print(f"Calculation error: {e}")
            self.target_valid = False

    def paintEvent(self, event):
        painter = QPainter(self)
        painter.setRenderHint(QPainter.RenderHint.Antialiasing)
        
        w = self.width()
        h = self.height()
        cx = w / 2
        cy = h - 50 # Bottom center with margin
        
        # Scale: 10cm on screen = 100 pixels (example)
        # We need to fit the view. Let's assume max distance is 600cm
        max_view_dist = max(600.0, self.dist_a, self.dist_b) * 1.2
        scale = (h - 100) / max_view_dist 
        if scale < 0.1: scale = 0.1 # Min scale
        
        # Draw Coordinate System
        painter.setPen(QPen(QColor("#DDDDDD"), 1, Qt.PenStyle.DashLine))
        painter.drawLine(int(cx), 0, int(cx), h) # Y-axis
        painter.drawLine(0, int(cy), w, int(cy)) # X-axis (Baseline)
        
        # Draw Distance Grid (1m, 2m, 3m...)
        painter.setPen(QPen(QColor("#EEEEEE"), 1, Qt.PenStyle.DotLine))
        painter.setBrush(Qt.BrushStyle.NoBrush)
        for d in range(100, int(max_view_dist) + 1, 100):
            r = d * scale
            painter.drawEllipse(QPointF(cx, cy), r, r)
            painter.drawText(int(cx) + 5, int(cy - r), f"{d}cm")

        # Draw Anchors (A at left, B at right, centered at cx)
        # Distance l=10cm. So +/- 5cm from center.
        ax = cx - (self.anchor_dist_cm/2) * scale
        bx = cx + (self.anchor_dist_cm/2) * scale
        
        self.draw_anchor(painter, ax, cy, "A")
        self.draw_anchor(painter, bx, cy, "B")
        
        if self.target_valid:
            # If θ > 0, it leans right (towards B). If θ < 0, leans left.
            
            avg_dist = (self.dist_a + self.dist_b) / 2.0
            if avg_dist <= 0: avg_dist = 50 # Default for visibility
            
            rad = math.radians(self.angle)
            tx = cx + avg_dist * math.sin(rad) * scale
            ty = cy - avg_dist * math.cos(rad) * scale
            
            # Draw Line to Target
            painter.setPen(QPen(QColor("#4CC2FF"), 2))
            painter.drawLine(int(cx), int(cy), int(tx), int(ty))
            
            # Draw Target Point
            painter.setBrush(QBrush(QColor("#0099FF")))
            painter.drawEllipse(QPointF(tx, ty), 8, 8)
            
            # Draw Info Text
            info_text = f"θ: {self.angle:.1f}°\nDist: {avg_dist:.1f}cm"
            painter.setPen(QColor("#1bbee2"))
            painter.drawText(int(tx) + 15, int(ty), info_text)

    def draw_anchor(self, painter, x, y, label):
        painter.setBrush(QBrush(QColor("#ffffff")))
        painter.drawEllipse(QPointF(x, y), 6, 6)
        painter.drawText(int(x)-5, int(y)+20, label)

class DeviceInfo:
    def __init__(self, mac, name="Unknown"):
        self.mac = mac
        self.name = name
        self.rssi_a = -100
        self.dist_a = 0.0
        self.rssi_b = -100
        self.dist_b = 0.0
        self.last_seen = 0.0

class DeviceCard(SimpleCardWidget):
    deviceClicked = pyqtSignal(str) # Emits MAC

    def __init__(self, device_info, parent=None):
        super().__init__(parent)
        self.device_info = device_info
        self.setCursor(Qt.CursorShape.PointingHandCursor)
        self.setFixedHeight(65)
        
        # Layout
        self.h_layout = QHBoxLayout(self)
        self.h_layout.setContentsMargins(15, 10, 15, 10)
        
        # Info
        self.v_layout = QVBoxLayout()
        self.v_layout.setSpacing(2)
        
        self.name_label = StrongBodyLabel(device_info.name, self)
        self.name_label.setTextColor(QColor(100, 100, 100), QColor(50, 50, 50))

        # self.mac_label = CaptionLabel(device_info.mac, self)
        # self.mac_label.setTextColor(QColor(100, 100, 100), QColor(50, 50, 50))
        
        self.info_label = QLabel("Waiting...", self)
        # self.info_label.setTextColor(QColor(100, 100, 100), QColor(50, 50, 50))
        
        self.v_layout.addWidget(self.name_label)
        # self.v_layout.addWidget(self.mac_label)
        self.v_layout.addWidget(self.info_label)
        
        self.h_layout.addLayout(self.v_layout)
        self.h_layout.addStretch(1)
        
        self.last_is_selected = None
        self.update_ui(False)
        
    def update_ui(self, is_selected):
        # Update text
        self.name_label.setText(self.device_info.name)
        
        rssi_a_str = f"{self.device_info.rssi_a}" if self.device_info.rssi_a > -100 else "--"
        rssi_b_str = f"{self.device_info.rssi_b}" if self.device_info.rssi_b > -100 else "--"
        dist_a_str = f"{self.device_info.dist_a:.0f}" if self.device_info.dist_a > 0 else "--"
        dist_b_str = f"{self.device_info.dist_b:.0f}" if self.device_info.dist_b > 0 else "--"
        
        # Calculate RSSI Diff
        diff_str = "--"
        if self.device_info.rssi_a > -100 and self.device_info.rssi_b > -100:
            diff = self.device_info.rssi_a - self.device_info.rssi_b
            diff_str = f"{diff:+d}"
            
        self.info_label.setText(f"R: ({rssi_a_str}  {rssi_b_str}) D: ({dist_a_str} {dist_b_str}) Δ: {diff_str}dB")
        
        # Style (Only update if changed to avoid performance hit)
        if self.last_is_selected != is_selected:
            self.last_is_selected = is_selected
            if is_selected:
                self.setStyleSheet("""
                    DeviceCard { 
                        border: 2px solid #0099FF; 
                        background-color: rgba(0, 153, 255, 0.1); 
                        border-radius: 6px; 
                    }
                    QLabel { color: #f9f9f9; }
                """)
            else:
                self.setStyleSheet("""
                    DeviceCard { 
                        border: 1px solid #a9cee5; 
                        background-color: #a9e5e5; 
                        border-radius: 6px; 
                    }
                    QLabel { color: #555555; }
                """)
            
    def mouseReleaseEvent(self, event):
        super().mouseReleaseEvent(event)
        self.deviceClicked.emit(self.device_info.mac)

    def mousePressEvent(self, event):
        super().mousePressEvent(event)

class BluetoothFinderPage(BasePage):
    
    def __init__(self, parent=None):
        super().__init__("bluetooth_finder", parent)
        self.devices = {} # Map MAC -> DeviceInfo
        self.device_cards = {} # Map MAC -> DeviceCard
        self.current_mac = None
        
        # Keep these for legacy/manual commands
        self.rssi_a = -100
        self.dist_a = 0
        self.rssi_b = -100
        self.dist_b = 0
        
    def init_content(self):
        content_layout = QHBoxLayout()
        content_layout.setContentsMargins(20, 20, 20, 20)
        content_layout.setSpacing(20)
        
        # Left Panel (Controls)
        left_panel = QWidget()
        left_layout = QVBoxLayout(left_panel)
        left_layout.setContentsMargins(0, 0, 0, 0)
        left_layout.setSpacing(15)
        
        self.config_a = SerialConfigWidget("Anchor A")
        self.config_a.line_received.connect(lambda line: self.process_line(line, "A"))
        left_layout.addWidget(self.config_a)
        
        self.config_b = SerialConfigWidget("Anchor B")
        self.config_b.line_received.connect(lambda line: self.process_line(line, "B"))
        left_layout.addWidget(self.config_b)
        
        # left_layout.addStretch()
        
        # Right Panel (Visualization + Device List Overlay)
        right_panel = QWidget()
        right_layout = QGridLayout(right_panel)
        right_layout.setContentsMargins(0, 0, 0, 0)
        
        # 1. Finder Widget (Background)
        self.finder_widget = FinderWidget()
        right_layout.addWidget(self.finder_widget, 0, 0)
        
        # 2. Device List (Overlay Top-Left)
        self.scroll = QScrollArea()
        self.scroll.setWidgetResizable(True)
        self.scroll.setFixedWidth(300)
        self.scroll.setFixedHeight(250)

        self.device_list_widget = QWidget()
        self.device_list_widget.setObjectName("DeviceListContainer")
        self.device_list_layout = QVBoxLayout(self.device_list_widget)
        self.device_list_layout.setContentsMargins(0, 0, 0, 0)
        self.device_list_layout.setSpacing(10)
        # self.device_list_layout.addStretch()
        
        self.scroll.setWidget(self.device_list_widget)
        
        # Add to grid with alignment
        right_layout.addWidget(self.scroll, 0, 0, Qt.AlignmentFlag.AlignTop | Qt.AlignmentFlag.AlignLeft)
        
        # BM PANEL SETTINGS
        content_layout.addWidget(left_panel, 1) # 1/3 width
        content_layout.addWidget(right_panel, 2) # 2/3 width

        self.layout.addLayout(content_layout)

    # BM: Process Uart data
    def process_line(self, line: str, anchor_id: str):
        parse_line = line.strip()
        if not parse_line: return
        
        # 1. Try to parse as specific device data
        # Pattern: ... MAC, rssi = X, dist = Y, ...
        mac_match = re.search(r'([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5})', parse_line)
        
        if mac_match:
            mac = mac_match.group(1).upper()
            
            # Extract other fields
            rssi_match = re.search(r'rssi\s*=\s*(-?\d+)', parse_line, re.IGNORECASE)
            dist_match = re.search(r'dist\s*=\s*(\d+\.?\d*)', parse_line, re.IGNORECASE)
            name_match = re.search(r'Name\s*=\s*(.*?)(?:,|$)', parse_line, re.IGNORECASE)
            
            # Get or create device info
            if mac not in self.devices:
                name = name_match.group(1).strip() if name_match else "Unknown"
                self.devices[mac] = DeviceInfo(mac, name)
                self.create_device_card(mac)
            
            device = self.devices[mac]
            device.last_seen = time.time()
            if name_match and name_match.group(1).strip() != "Unknown":
                device.name = name_match.group(1).strip()
                
            # Update values based on anchor
            if rssi_match:
                try:
                    val = int(rssi_match.group(1))
                    if anchor_id == "A": device.rssi_a = val
                    else: device.rssi_b = val
                except ValueError: pass
                
            if dist_match:
                try:
                    val = float(dist_match.group(1)) * 100 # Meters to CM
                    if anchor_id == "A": device.dist_a = val
                    else: device.dist_b = val
                except ValueError: pass
                
            # Update UI
            self.update_device_card(mac)
            
            # If this is the selected device, update Finder
            if self.current_mac == mac:
                self.finder_widget.update_data(device.rssi_a, device.dist_a, device.rssi_b, device.dist_b)
                
        else:
            # 2. Legacy / Manual Command Parsing (No MAC)
            # rssi:-55 or dist:150
            rssi_match = re.search(r'rssi[:=\s]*(-?\d+)', parse_line, re.IGNORECASE)
            dist_match = re.search(r'dist(?:ance)?[:=\s]*(\d+\.?\d*)', parse_line, re.IGNORECASE)
            
            updated = False
            if rssi_match:
                try:
                    val = int(rssi_match.group(1))
                    if anchor_id == "A": self.rssi_a = val
                    else: self.rssi_b = val
                    updated = True
                except ValueError: pass
                
            if dist_match:
                try:
                    raw_val = float(dist_match.group(1))
                    # Smart convert: if < 10, assume meters, else cm
                    if raw_val < 10.0:
                        val = raw_val * 100
                    else:
                        val = raw_val
                        
                    if anchor_id == "A": self.dist_a = val
                    else: self.dist_b = val
                    updated = True
                except ValueError: pass
            
            if updated:
                # print(f"Updated Manual: A={self.rssi_a},{self.dist_a} B={self.rssi_b},{self.dist_b}")
                self.finder_widget.update_data(self.rssi_a, self.dist_a, self.rssi_b, self.dist_b)

    def create_device_card(self, mac):
        device = self.devices[mac]
        card = DeviceCard(device)
        card.deviceClicked.connect(self.select_device)
        
        self.device_list_layout.insertWidget(0, card)
        self.device_cards[mac] = card
        
    def update_device_card(self, mac):
        if mac in self.device_cards:
            self.device_cards[mac].update_ui(mac == self.current_mac)
            
    def select_device(self, mac):
        # Reset estimator history when switching devices to avoid smoothing artifacts
        if self.current_mac != mac:
            self.finder_widget.estimator.reset_history()
            
        self.current_mac = mac
        
        # Update all cards style
        for m, card in self.device_cards.items():
            card.update_ui(m == mac)
            
        # Update finder with stored data
        if mac in self.devices:
            d = self.devices[mac]
            self.finder_widget.update_data(d.rssi_a, d.dist_a, d.rssi_b, d.dist_b)
            
            
    def on_deactivate(self):
        super().on_deactivate()
