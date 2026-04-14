# -*- coding: utf-8 -*-
"""
CargoCO Python 风控推理服务
Flask HTTP 服务，供 Spring Boot 后端通过 HTTP 调用

启动方式:
  pip install -r requirements.txt
  python app.py

接口:
  GET  /health           - 健康检查
  POST /risk/predict     - 风险推理
"""
import json
import os
import traceback
from flask import Flask, request, jsonify
from predictor import RiskPredictor
from schemas import RiskPredictRequest, RiskPredictResponse

app = Flask(__name__)

# 全局单例推理器 —— 应用启动时加载模型
predictor = RiskPredictor()


@app.route("/health", methods=["GET"])
def health():
    """健康检查接口"""
    return jsonify({
        "status": "UP",
        "modelLoaded": predictor.session is not None,
        "modelVersion": predictor.model_version,
        "featureCount": predictor.feature_count,
    })


@app.route("/risk/predict", methods=["POST"])
def risk_predict():
    """
    风险推理接口

    请求体 (JSON):
    {
        "requestId": "uuid",
        "registerDays": 30.0,
        "tradeCount": 5.0,
        "reportCount": 0.0,
        "avgReplyHours": 6.0,
        "publicCreditScore": 95,
        "transactionAmount": 200.0,
        "completedTradeCount": 3.0,
        "sellerCreditScore": 90,
        "realNameVerified": true
    }

    响应体 (JSON):
    {
        "requestId": "uuid",
        "fraudProbability": 0.12,
        "modelVersion": "cargo_risk_model_v2",
        "featureCount": 4,
        "modelInputTensor": "[30.0000,5.0000,0.0000,-0.0988]",
        "success": true
    }
    """
    try:
        data = request.get_json(force=True, silent=True)
        if data is None:
            return jsonify(RiskPredictResponse(
                request_id="",
                fraud_probability=0.5,
                model_version="error",
                feature_count=0,
                model_input_tensor="[]",
                used_model_inference=False,
                success=False,
                error_message="Invalid JSON body",
            ).to_dict()), 400

        req = RiskPredictRequest(data)
        result = predictor.predict(req)

        response = RiskPredictResponse(
            request_id=req.request_id,
            fraud_probability=result["fraud_probability"],
            model_version=result["model_version"],
            feature_count=result["feature_count"],
            model_input_tensor=result["model_input_tensor"],
            used_model_inference=result["used_model"],
            success=True,
        )
        print(f"[RiskPredict][{req.request_id}] fraud_prob={result['fraud_probability']:.4f} "
              f"used_model={result['used_model']} tensor={result['model_input_tensor']}")
        return jsonify(response.to_dict())

    except Exception as e:
        traceback.print_exc()
        return jsonify(RiskPredictResponse(
            request_id=str(data.get("requestId", "") if data else ""),
            fraud_probability=0.5,
            model_version="error",
            feature_count=0,
            model_input_tensor="[]",
            used_model_inference=False,
            success=False,
            error_message=str(e),
        ).to_dict()), 500


import uvicorn
from fastapi import FastAPI


app = FastAPI(title="CargoCO Risk Inference Service", version="3.0.0")
predictor = RiskPredictor()


@app.get("/health")
def fastapi_health():
    return {
        "status": "UP",
        "modelLoaded": predictor.is_ready,
        "modelVersion": predictor.model_version,
        "featureCount": predictor.feature_count,
        "inferenceBackend": predictor.inference_backend,
        "modelPath": predictor.model_path,
        "scalerPath": predictor.scaler_path,
    }


@app.post("/risk/predict")
def fastapi_risk_predict(request: RiskPredictRequest):
    result = predictor.predict(request)
    response = RiskPredictResponse(
        request_id=request.request_id,
        fraud_probability=result["fraud_probability"],
        model_version=result["model_version"],
        feature_count=result["feature_count"],
        model_input_tensor=result["model_input_tensor"],
        used_model_inference=result["used_model"],
        success=result["success"],
        error_message=result.get("error_message"),
    )
    print(
        f"[RiskPredict][{request.request_id}] fraud_prob={result['fraud_probability']:.4f} "
        f"used_model={result['used_model']} tensor={result['model_input_tensor']}"
    )
    return response.model_dump(by_alias=True, exclude_none=True)


if __name__ == "__main__":
    host = os.getenv("RISK_SERVICE_HOST", "0.0.0.0")
    port = int(os.getenv("RISK_SERVICE_PORT", "5000"))
    print("=" * 60)
    print("  CargoCO Risk Inference Service")
    print(f"  Backend: {predictor.inference_backend}")
    print(f"  Model: {predictor.model_version}")
    print(f"  Features: {predictor.feature_count}")
    print(f"  Model Ready: {predictor.is_ready}")
    print(f"  Listen: {host}:{port}")
    print("=" * 60)
    uvicorn.run(app, host=host, port=port, log_level="info")
