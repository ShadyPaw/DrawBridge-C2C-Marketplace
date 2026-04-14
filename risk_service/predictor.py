# -*- coding: utf-8 -*-
"""
模型加载与推理模块
优先复用仓库 ai_research 目录下的已有 ONNX 模型
"""
import os
import json
import numpy as np

try:
    import onnxruntime as ort
except ImportError:
    ort = None

from schemas import RiskPredictRequest

# ---------- 默认路径 ----------
_BASE_DIR = os.path.dirname(os.path.abspath(__file__))
_AI_RESEARCH_DIR = os.path.join(os.path.dirname(_BASE_DIR), "ai_research")

# 优先使用 v2 模型 (4 维输入, 147 万条数据训练)
_DEFAULT_MODEL_PATH = os.path.join(_AI_RESEARCH_DIR, "cargo_risk_model_v2.onnx")
_FALLBACK_MODEL_PATH = os.path.join(_AI_RESEARCH_DIR, "cargo_risk_model.onnx")
_META_PATH = os.path.join(_AI_RESEARCH_DIR, "cargo_risk_model_v2_meta.json")

# ---------- 金额标准化参数 (与 v2 meta 一致) ----------
_DEFAULT_AMOUNT_MEAN = 226.6760755357186
_DEFAULT_AMOUNT_SCALE = 269.87439335002


class RiskPredictor:
    """ONNX 风险推理器（单例使用）"""

    def __init__(self, model_path: str = None):
        self.session = None
        self.model_version = "unknown"
        self.feature_count = 4
        self.amount_mean = _DEFAULT_AMOUNT_MEAN
        self.amount_scale = _DEFAULT_AMOUNT_SCALE
        self._load_model(model_path)

    # ------------------------------------------------------------------ #
    #                         模型加载                                     #
    # ------------------------------------------------------------------ #
    def _load_model(self, model_path: str = None):
        if ort is None:
            print("[Predictor] onnxruntime not installed, running in fallback-only mode")
            return

        path = model_path or _DEFAULT_MODEL_PATH
        if not os.path.exists(path):
            path = _FALLBACK_MODEL_PATH

        if not os.path.exists(path):
            print(f"[Predictor] No model file found at {path}, running in fallback-only mode")
            return

        try:
            self.session = ort.InferenceSession(path)
            # 推断输入维度
            input_meta = self.session.get_inputs()[0]
            shape = input_meta.shape
            if len(shape) >= 2 and isinstance(shape[1], int) and shape[1] > 0:
                self.feature_count = shape[1]

            # 尝试读取 meta 文件
            if os.path.exists(_META_PATH):
                with open(_META_PATH, "r", encoding="utf-8") as f:
                    meta = json.load(f)
                self.model_version = meta.get("model_name", "cargo_risk_model")
                scaler = meta.get("amount_scaler", {})
                self.amount_mean = scaler.get("mean", _DEFAULT_AMOUNT_MEAN)
                self.amount_scale = scaler.get("scale", _DEFAULT_AMOUNT_SCALE)
            else:
                self.model_version = os.path.basename(path).replace(".onnx", "")

            print(f"[Predictor] Model loaded: {path} (features={self.feature_count}, version={self.model_version})")
        except Exception as e:
            print(f"[Predictor] Failed to load model: {e}")
            self.session = None

    # ------------------------------------------------------------------ #
    #                         推理                                         #
    # ------------------------------------------------------------------ #
    def predict(self, req: RiskPredictRequest) -> dict:
        """
        执行推理，返回 dict:
        {
            "fraud_probability": float,
            "feature_count": int,
            "model_input_tensor": str,
            "model_version": str,
            "used_model": bool
        }
        """
        tensor, tensor_str = self._build_tensor(req)

        if self.session is None:
            # 模型不可用时走规则降级
            return {
                "fraud_probability": self._fallback_probability(req),
                "feature_count": self.feature_count,
                "model_input_tensor": tensor_str,
                "model_version": self.model_version + "(fallback)",
                "used_model": False,
            }

        try:
            input_name = self.session.get_inputs()[0].name
            outputs = self.session.run(None, {input_name: tensor})
            # XGBoost ONNX 输出: [labels, probabilities]
            probs = outputs[1]  # shape: (1, 2)
            fraud_prob = float(probs[0][1])
            return {
                "fraud_probability": max(0.0, min(1.0, fraud_prob)),
                "feature_count": self.feature_count,
                "model_input_tensor": tensor_str,
                "model_version": self.model_version,
                "used_model": True,
            }
        except Exception as e:
            print(f"[Predictor] Inference error: {e}")
            return {
                "fraud_probability": self._fallback_probability(req),
                "feature_count": self.feature_count,
                "model_input_tensor": tensor_str,
                "model_version": self.model_version + "(error-fallback)",
                "used_model": False,
            }

    # ------------------------------------------------------------------ #
    #                         特征构造                                     #
    # ------------------------------------------------------------------ #
    def _build_tensor(self, req: RiskPredictRequest):
        """根据模型维度构建输入张量"""
        scaled_amount = (req.transaction_amount - self.amount_mean) / max(self.amount_scale, 1e-6)

        if self.feature_count >= 6:
            arr = np.array(
                [[req.register_days, req.trade_count, req.report_count,
                  req.avg_reply_hours, float(req.public_credit_score), scaled_amount]],
                dtype=np.float32,
            )
        elif self.feature_count >= 5:
            arr = np.array(
                [[req.register_days, req.trade_count, req.report_count,
                  req.avg_reply_hours, float(req.public_credit_score)]],
                dtype=np.float32,
            )
        else:
            # 4 维 (默认)
            arr = np.array(
                [[req.register_days, req.trade_count, req.report_count, scaled_amount]],
                dtype=np.float32,
            )

        tensor_str = "[" + ",".join(f"{v:.4f}" for v in arr[0]) + "]"
        return arr, tensor_str

    # ------------------------------------------------------------------ #
    #                         降级规则                                     #
    # ------------------------------------------------------------------ #
    @staticmethod
    def _fallback_probability(req: RiskPredictRequest) -> float:
        """模型不可用时基于规则的简单风险估算"""
        if req.public_credit_score < 60:
            return 0.85
        if req.report_count > 3 and req.avg_reply_hours > 12:
            return 0.65
        if req.register_days < 7 and req.trade_count > 15:
            return 0.55
        if req.public_credit_score > 90:
            return 0.08
        if req.public_credit_score >= 60:
            return 0.25
        return 0.50


import pickle
from pathlib import Path

import xgboost as xgb


_NATIVE_BASE_DIR = Path(__file__).resolve().parent
_NATIVE_AI_DIR = _NATIVE_BASE_DIR.parent / "ai_research"
_NATIVE_MODEL_PATH = _NATIVE_AI_DIR / "cargo_risk_model_v5_simulated.json"
_NATIVE_SCALER_PATH = _NATIVE_AI_DIR / "cargo_risk_model_v5_simulated_scaler.pkl"
_NATIVE_META_PATH = _NATIVE_AI_DIR / "cargo_risk_model_v5_simulated_meta.json"
_DEFAULT_FEATURE_ORDER = [
    "registerDays",
    "tradeCount",
    "reportCount",
    "avgReplyHours",
    "publicCreditScore",
    "scaledAmount",
]


class RiskPredictor:
    """Native XGBoost predictor for the final FastAPI inference chain."""

    def __init__(self, model_path: str = None, scaler_path: str = None, meta_path: str = None):
        self.model_path = str(Path(model_path) if model_path else _NATIVE_MODEL_PATH)
        self.scaler_path = str(Path(scaler_path) if scaler_path else _NATIVE_SCALER_PATH)
        self.meta_path = str(Path(meta_path) if meta_path else _NATIVE_META_PATH)

        self.model = None
        self.scaler = None
        self.meta = {}
        self.session = None
        self.is_ready = False
        self.inference_backend = "xgboost-native"
        self.model_version = "cargo_risk_model_v5_simulated"
        self.feature_order = list(_DEFAULT_FEATURE_ORDER)
        self.feature_count = len(self.feature_order)
        self._load_assets()

    def _load_assets(self):
        meta_file = Path(self.meta_path)
        if meta_file.exists():
            with meta_file.open("r", encoding="utf-8") as file:
                self.meta = json.load(file)
            self.model_version = self.meta.get("model_name", self.model_version)
            self.feature_order = self.meta.get("feature_order", self.feature_order)
            self.feature_count = len(self.feature_order)

        scaler_file = Path(self.scaler_path)
        if scaler_file.exists():
            with scaler_file.open("rb") as file:
                self.scaler = pickle.load(file)

        model_file = Path(self.model_path)
        if model_file.exists():
            booster = xgb.Booster()
            booster.load_model(str(model_file))
            self.model = booster
            self.session = booster

        self.is_ready = self.model is not None and self.scaler is not None
        if self.is_ready:
            print(
                "[Predictor] Native model loaded: {} (features={}, version={})".format(
                    self.model_path, self.feature_count, self.model_version
                )
            )
        else:
            print(
                "[Predictor] Native model not ready, using fallback mode. model_exists={} scaler_exists={}".format(
                    Path(self.model_path).exists(),
                    Path(self.scaler_path).exists(),
                )
            )

    def predict(self, req: RiskPredictRequest) -> dict:
        vector, tensor_str = self._build_feature_vector(req)
        if not self.is_ready:
            return {
                "fraud_probability": self._fallback_probability(req),
                "feature_count": self.feature_count,
                "model_input_tensor": tensor_str,
                "model_version": self.model_version + "(fallback)",
                "used_model": False,
                "success": False,
                "error_message": "Native XGBoost model not ready",
            }

        try:
            dmatrix = xgb.DMatrix(np.array([vector], dtype=np.float32))
            fraud_prob = float(self.model.predict(dmatrix)[0])
            return {
                "fraud_probability": max(0.0, min(1.0, fraud_prob)),
                "feature_count": self.feature_count,
                "model_input_tensor": tensor_str,
                "model_version": self.model_version,
                "used_model": True,
                "success": True,
            }
        except Exception as exc:
            print("[Predictor] Native inference error: {}".format(exc))
            return {
                "fraud_probability": self._fallback_probability(req),
                "feature_count": self.feature_count,
                "model_input_tensor": tensor_str,
                "model_version": self.model_version + "(error-fallback)",
                "used_model": False,
                "success": False,
                "error_message": str(exc),
            }

    def _build_feature_vector(self, req: RiskPredictRequest):
        scaled_amount = self._scale_amount(req.transaction_amount)
        values = {
            "registerDays": float(req.register_days),
            "tradeCount": float(req.trade_count),
            "reportCount": float(req.report_count),
            "avgReplyHours": float(req.avg_reply_hours),
            "publicCreditScore": float(req.public_credit_score),
            "scaledAmount": float(scaled_amount),
            "completedTradeCount": float(req.completed_trade_count),
            "sellerCreditScore": float(req.seller_credit_score),
            "realNameVerified": 1.0 if req.real_name_verified else 0.0,
        }
        vector = np.array([values[name] for name in self.feature_order], dtype=np.float32)
        tensor_str = "[" + ",".join("{:.4f}".format(value) for value in vector) + "]"
        return vector, tensor_str

    def _scale_amount(self, transaction_amount: float) -> float:
        if self.scaler is not None:
            amount_frame = np.array([[transaction_amount]], dtype=np.float32)
            try:
                import pandas as pd

                amount_frame = pd.DataFrame(amount_frame, columns=["amount"])
            except Exception:
                pass
            scaled = self.scaler.transform(amount_frame)
            return float(scaled[0][0])

        scaler_meta = self.meta.get("scaler", {})
        mean = float(scaler_meta.get("mean", 0.0))
        scale = float(scaler_meta.get("scale", 1.0))
        safe_scale = scale if abs(scale) > 1e-6 else 1.0
        return float((transaction_amount - mean) / safe_scale)

    @staticmethod
    def _fallback_probability(req: RiskPredictRequest) -> float:
        if req.public_credit_score < 60:
            return 0.85
        if req.report_count > 3 and req.avg_reply_hours > 12:
            return 0.65
        if req.register_days < 7 and req.trade_count > 15:
            return 0.55
        if req.public_credit_score > 90:
            return 0.08
        if req.public_credit_score >= 60:
            return 0.25
        return 0.50
