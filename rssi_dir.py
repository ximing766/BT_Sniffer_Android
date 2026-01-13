# -*- coding: utf-8 -*-
import os
import ctypes
from ctypes import c_float, Structure, POINTER

class DirectionEstimator:
    """ctypes wrapper for minimal native C estimator (single function API)"""
    def __init__(self, lib_path=None):
        self._lib = self._load_lib(lib_path)
        self._lib.de_estimate_angle.argtypes = [c_float, c_float, c_float]
        self._lib.de_estimate_angle.restype = c_float
        # optional reset API
        try:
            self._lib.de_reset_history.argtypes = []
            self._lib.de_reset_history.restype = None
            self.reset_history()
        except AttributeError:
            pass

    def estimate_angle(self, rssi_a, rssi_b, dist_cm=None):
        d = float(dist_cm) if dist_cm is not None else -1.0
        return float(self._lib.de_estimate_angle(float(rssi_a), float(rssi_b), float(d)))

    def reset_history(self):
        if hasattr(self._lib, "de_reset_history"):
            self._lib.de_reset_history()

    def __del__(self):
        pass

    @staticmethod
    def _load_lib(lib_path):
        if lib_path:
            return ctypes.CDLL(lib_path)
        root = os.path.dirname(os.path.abspath(__file__))
        # 查找路径：
        # 1. 项目根目录 build/ (MinGW: librssi_dir.dll, MSVC: rssi_dir.dll)
        # 2. native/rssi_dir/build/
        # 3. 根目录同级
        candidates = [
            # 根目录 build
            os.path.join(root, "build", "librssi_dir.dll"),
            os.path.join(root, "build", "rssi_dir.dll"),
            # native 子目录 build
            os.path.join(root, "native", "rssi_dir", "build", "librssi_dir.dll"),
            os.path.join(root, "native", "rssi_dir", "build", "rssi_dir.dll"),
            # 根目录直接放置
            os.path.join(root, "librssi_dir.dll"),
            os.path.join(root, "rssi_dir.dll"),
        ]
        for p in candidates:
            if os.path.exists(p):
                return ctypes.CDLL(p)
        raise OSError("Native library not found (tried rssi_dir.dll, librssi_dir.dll). Please build with CMake.")
