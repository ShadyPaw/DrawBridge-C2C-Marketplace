# -*- coding: utf-8 -*-
"""
请求 / 响应数据结构定义
与 Spring Boot 侧 RiskPredictRequest / RiskPredictResponse 对齐
"""


class RiskPredictRequest:
    """从 Spring Boot 发过来的风控推理请求"""

    __slots__ = (
        "request_id",
        "register_days",
        "trade_count",
        "report_count",
        "avg_reply_hours",
        "public_credit_score",
        "transaction_amount",
        "completed_trade_count",
        "seller_credit_score",
        "real_name_verified",
    )

    def __init__(self, data: dict):
        self.request_id = data.get("requestId", "")
        self.register_days = float(data.get("registerDays", 0))
        self.trade_count = float(data.get("tradeCount", 0))
        self.report_count = float(data.get("reportCount", 0))
        self.avg_reply_hours = float(data.get("avgReplyHours", 6.0))
        self.public_credit_score = int(data.get("publicCreditScore", 100))
        self.transaction_amount = float(data.get("transactionAmount", 0))
        self.completed_trade_count = float(data.get("completedTradeCount", 0))
        self.seller_credit_score = int(data.get("sellerCreditScore", 100))
        self.real_name_verified = bool(data.get("realNameVerified", True))


class RiskPredictResponse:
    """返回给 Spring Boot 的风控推理结果"""

    def __init__(
        self,
        request_id: str,
        fraud_probability: float,
        model_version: str,
        feature_count: int,
        model_input_tensor: str,
        used_model_inference: bool = True,
        success: bool = True,
        error_message: str = None,
    ):
        self.request_id = request_id
        self.fraud_probability = fraud_probability
        self.model_version = model_version
        self.feature_count = feature_count
        self.model_input_tensor = model_input_tensor
        self.used_model_inference = used_model_inference
        self.success = success
        self.error_message = error_message

    def to_dict(self) -> dict:
        result = {
            "requestId": self.request_id,
            "fraudProbability": round(self.fraud_probability, 6),
            "modelVersion": self.model_version,
            "featureCount": self.feature_count,
            "modelInputTensor": self.model_input_tensor,
            "usedModelInference": self.used_model_inference,
            "success": self.success,
        }
        if self.error_message:
            result["errorMessage"] = self.error_message
        return result


from typing import Optional

from pydantic import BaseModel, ConfigDict, Field


class RiskPredictRequest(BaseModel):
    model_config = ConfigDict(populate_by_name=True, extra="ignore")

    request_id: str = Field(default="", alias="requestId")
    register_days: float = Field(default=0.0, alias="registerDays")
    trade_count: float = Field(default=0.0, alias="tradeCount")
    report_count: float = Field(default=0.0, alias="reportCount")
    avg_reply_hours: float = Field(default=6.0, alias="avgReplyHours")
    public_credit_score: int = Field(default=100, alias="publicCreditScore")
    transaction_amount: float = Field(default=0.0, alias="transactionAmount")
    completed_trade_count: float = Field(default=0.0, alias="completedTradeCount")
    seller_credit_score: int = Field(default=100, alias="sellerCreditScore")
    real_name_verified: bool = Field(default=True, alias="realNameVerified")


class RiskPredictResponse(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    request_id: str = Field(default="", alias="requestId")
    fraud_probability: float = Field(default=0.5, alias="fraudProbability")
    model_version: str = Field(default="unknown", alias="modelVersion")
    feature_count: int = Field(default=0, alias="featureCount")
    model_input_tensor: str = Field(default="[]", alias="modelInputTensor")
    used_model_inference: bool = Field(default=False, alias="usedModelInference")
    success: bool = Field(default=True, alias="success")
    error_message: Optional[str] = Field(default=None, alias="errorMessage")
