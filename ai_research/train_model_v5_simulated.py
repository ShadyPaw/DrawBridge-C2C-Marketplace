import argparse
import json
import pickle
from pathlib import Path

import numpy as np
import pandas as pd
import xgboost as xgb
from sklearn.metrics import (
    average_precision_score,
    classification_report,
    confusion_matrix,
    precision_recall_curve,
    precision_recall_fscore_support,
    roc_auc_score,
)
from sklearn.model_selection import train_test_split
from sklearn.preprocessing import StandardScaler


REQUIRED_COLUMNS = [
    "register_days",
    "trade_count",
    "report_count",
    "avg_reply_hours",
    "public_credit_score",
    "transaction_amount",
    "is_violation",
]

FEATURE_ORDER = [
    "registerDays",
    "tradeCount",
    "reportCount",
    "avgReplyHours",
    "publicCreditScore",
    "scaledAmount",
]

FEATURE_SEMANTICS = {
    "registerDays": "Seller registration age in days.",
    "tradeCount": "Historical trade count.",
    "reportCount": "Risk report count.",
    "avgReplyHours": "Average seller response time in hours.",
    "publicCreditScore": "Public-facing seller credit score.",
    "scaledAmount": "Standardized transaction amount.",
}

DEFAULT_THRESHOLDS = [0.5, 0.6, 0.7, 0.8]

TUNED_XGB_PARAMS = {
    "objective": "binary:logistic",
    "eval_metric": "aucpr",
    "tree_method": "hist",
    "n_estimators": 700,
    "early_stopping_rounds": 40,
    "learning_rate": 0.05,
    "max_depth": 4,
    "min_child_weight": 4,
    "subsample": 0.85,
    "colsample_bytree": 0.85,
    "reg_alpha": 0.1,
    "reg_lambda": 1.5,
}


def parse_args():
    base_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Train a 6D XGBoost risk model on the system-aligned simulated thesis dataset."
    )
    parser.add_argument(
        "--csv",
        type=str,
        default=str(base_dir / "train_data_v2.csv"),
        help="Path to the simulated training CSV.",
    )
    parser.add_argument(
        "--model",
        type=str,
        default=str(base_dir / "cargo_risk_model_v5_simulated.json"),
        help="Output path for the native XGBoost model json.",
    )
    parser.add_argument(
        "--scaler",
        type=str,
        default=str(base_dir / "cargo_risk_model_v5_simulated_scaler.pkl"),
        help="Output path for the fitted StandardScaler pickle.",
    )
    parser.add_argument(
        "--meta",
        type=str,
        default=str(base_dir / "cargo_risk_model_v5_simulated_meta.json"),
        help="Output path for the metadata json.",
    )
    parser.add_argument(
        "--test-size",
        type=float,
        default=0.2,
        help="Test split ratio.",
    )
    parser.add_argument(
        "--random-state",
        type=int,
        default=42,
        help="Random seed.",
    )
    return parser.parse_args()


def prepare_dataframe(df: pd.DataFrame) -> pd.DataFrame:
    missing = [column for column in REQUIRED_COLUMNS if column not in df.columns]
    if missing:
        raise ValueError("Dataset is missing required columns: {}".format(missing))

    frame = df[REQUIRED_COLUMNS].dropna().copy()
    for column in REQUIRED_COLUMNS:
        frame[column] = pd.to_numeric(frame[column], errors="coerce")
    frame = frame.dropna().copy()
    frame["is_violation"] = frame["is_violation"].astype(int)
    return frame.reset_index(drop=True)


def build_feature_frame(df: pd.DataFrame) -> pd.DataFrame:
    feature_df = pd.DataFrame(index=df.index)
    feature_df["registerDays"] = df["register_days"].astype(np.float32)
    feature_df["tradeCount"] = df["trade_count"].astype(np.float32)
    feature_df["reportCount"] = df["report_count"].astype(np.float32)
    feature_df["avgReplyHours"] = df["avg_reply_hours"].astype(np.float32)
    feature_df["publicCreditScore"] = df["public_credit_score"].astype(np.float32)
    feature_df["amount"] = df["transaction_amount"].astype(np.float32)
    return feature_df


def scale_amount(train_feature_df: pd.DataFrame, test_feature_df: pd.DataFrame):
    scaler = StandardScaler()
    train_scaled = scaler.fit_transform(train_feature_df[["amount"]]).astype(np.float32)
    test_scaled = scaler.transform(test_feature_df[["amount"]]).astype(np.float32)

    train_feature_df = train_feature_df.copy()
    test_feature_df = test_feature_df.copy()
    train_feature_df["scaledAmount"] = train_scaled[:, 0]
    test_feature_df["scaledAmount"] = test_scaled[:, 0]

    train_feature_df = train_feature_df.drop(columns=["amount"])
    test_feature_df = test_feature_df.drop(columns=["amount"])
    return train_feature_df, test_feature_df, scaler


def evaluate_at_threshold(y_true, y_prob, threshold):
    y_pred = (y_prob >= threshold).astype(int)
    precision, recall, f1, _ = precision_recall_fscore_support(
        y_true, y_pred, average="binary", zero_division=0
    )
    return {
        "threshold": float(threshold),
        "accuracy": float(np.mean(y_pred == y_true)),
        "fraud_precision": float(precision),
        "fraud_recall": float(recall),
        "fraud_f1": float(f1),
        "confusion_matrix": confusion_matrix(y_true, y_pred).tolist(),
        "classification_report": classification_report(
            y_true, y_pred, zero_division=0, output_dict=True
        ),
    }


def collect_threshold_snapshots(y_true, y_prob):
    snapshots = {}
    for threshold in DEFAULT_THRESHOLDS:
        snapshot = evaluate_at_threshold(y_true, y_prob, threshold)
        snapshots["{:.2f}".format(threshold)] = {
            "accuracy": snapshot["accuracy"],
            "fraud_precision": snapshot["fraud_precision"],
            "fraud_recall": snapshot["fraud_recall"],
            "fraud_f1": snapshot["fraud_f1"],
        }
    return snapshots


def find_best_f1_threshold(y_true, y_prob):
    precision, recall, thresholds = precision_recall_curve(y_true, y_prob)
    f1_scores = (2 * precision[:-1] * recall[:-1]) / np.clip(
        precision[:-1] + recall[:-1], 1e-12, None
    )
    best_index = int(np.nanargmax(f1_scores))
    threshold = float(thresholds[best_index])
    snapshot = evaluate_at_threshold(y_true, y_prob, threshold)
    snapshot["f1_from_pr_curve"] = float(f1_scores[best_index])
    return snapshot


def main():
    args = parse_args()

    csv_path = Path(args.csv)
    model_path = Path(args.model)
    scaler_path = Path(args.scaler)
    meta_path = Path(args.meta)

    if not csv_path.exists():
        raise FileNotFoundError("Dataset not found: {}".format(csv_path))

    print("--> [1/6] Loading simulated dataset")
    raw_df = pd.read_csv(csv_path)
    df = prepare_dataframe(raw_df)

    print("--> [2/6] Train/test split")
    train_df, test_df = train_test_split(
        df,
        test_size=args.test_size,
        random_state=args.random_state,
        stratify=df["is_violation"],
    )
    train_df = train_df.reset_index(drop=True)
    test_df = test_df.reset_index(drop=True)

    print("--> [3/6] Building 6D online-compatible feature contract")
    train_feature_df = build_feature_frame(train_df)
    test_feature_df = build_feature_frame(test_df)
    train_feature_df, test_feature_df, scaler = scale_amount(train_feature_df, test_feature_df)

    x_train = train_feature_df[FEATURE_ORDER].values.astype(np.float32)
    x_test = test_feature_df[FEATURE_ORDER].values.astype(np.float32)
    y_train = train_df["is_violation"].values
    y_test = test_df["is_violation"].values

    scale_pos_weight = float(np.sum(y_train == 0)) / max(float(np.sum(y_train == 1)), 1.0)

    print("--> [4/6] Training XGBoost")
    model = xgb.XGBClassifier(
        scale_pos_weight=scale_pos_weight,
        random_state=args.random_state,
        n_jobs=-1,
        **TUNED_XGB_PARAMS,
    )
    model.fit(x_train, y_train, eval_set=[(x_test, y_test)], verbose=False)

    print("--> [5/6] Evaluating")
    y_prob = model.predict_proba(x_test)[:, 1]
    default_metrics = evaluate_at_threshold(y_test, y_prob, 0.5)
    metrics = {
        "roc_auc": float(roc_auc_score(y_test, y_prob)),
        "pr_auc": float(average_precision_score(y_test, y_prob)),
        "fraud_precision": default_metrics["fraud_precision"],
        "fraud_recall": default_metrics["fraud_recall"],
        "fraud_f1": default_metrics["fraud_f1"],
        "confusion_matrix": default_metrics["confusion_matrix"],
        "classification_report": default_metrics["classification_report"],
    }
    threshold_snapshots = collect_threshold_snapshots(y_test, y_prob)
    best_f1_threshold = find_best_f1_threshold(y_test, y_prob)

    print("ROC-AUC        : {:.6f}".format(metrics["roc_auc"]))
    print("PR-AUC         : {:.6f}".format(metrics["pr_auc"]))
    print("Fraud Precision: {:.6f}".format(metrics["fraud_precision"]))
    print("Fraud Recall   : {:.6f}".format(metrics["fraud_recall"]))
    print("Fraud F1       : {:.6f}".format(metrics["fraud_f1"]))
    print(
        "Best F1 Threshold: {:.6f} -> Precision {:.6f}, Recall {:.6f}, F1 {:.6f}".format(
            best_f1_threshold["threshold"],
            best_f1_threshold["fraud_precision"],
            best_f1_threshold["fraud_recall"],
            best_f1_threshold["fraud_f1"],
        )
    )

    print("--> [6/6] Exporting assets")
    model_path.parent.mkdir(parents=True, exist_ok=True)
    scaler_path.parent.mkdir(parents=True, exist_ok=True)
    meta_path.parent.mkdir(parents=True, exist_ok=True)

    booster = model.get_booster()
    booster.save_model(model_path)
    with scaler_path.open("wb") as file:
        pickle.dump(scaler, file)

    meta = {
        "model_name": "cargo_risk_model_v5_simulated",
        "model_family": "XGBoost Native Booster (system-aligned simulated thesis dataset)",
        "positive_class": "high_risk_seller_or_transaction",
        "feature_order": FEATURE_ORDER,
        "feature_semantics": FEATURE_SEMANTICS,
        "data_source": str(csv_path),
        "sample_count": int(len(df)),
        "train_count": int(len(train_df)),
        "test_count": int(len(test_df)),
        "fraud_rate_all": float(df["is_violation"].mean()),
        "fraud_rate_train": float(train_df["is_violation"].mean()),
        "fraud_rate_test": float(test_df["is_violation"].mean()),
        "scale_pos_weight": float(scale_pos_weight),
        "best_iteration": int(getattr(model, "best_iteration", -1)),
        "training_params": {
            **TUNED_XGB_PARAMS,
            "scale_pos_weight": float(scale_pos_weight),
            "random_state": int(args.random_state),
        },
        "scaler": {
            "type": "StandardScaler",
            "feature": "transaction_amount",
            "mean": float(scaler.mean_[0]),
            "scale": float(scaler.scale_[0]),
            "var": float(scaler.var_[0]),
        },
        "metrics": metrics,
        "threshold_snapshots": threshold_snapshots,
        "best_f1_threshold": best_f1_threshold,
        "split_strategy": {
            "type": "train_test_split",
            "test_size": float(args.test_size),
            "random_state": int(args.random_state),
            "stratify": True,
        },
        "notes": [
            "This dataset is simulated for thesis experiments and must be labeled as a simulation dataset in the paper.",
            "Its feature schema is intentionally aligned with the online risk request fields already exposed by the current system.",
            "Compared with the public Kaggle transaction dataset, this simulation better matches seller-risk semantics such as reports, response time and platform credit.",
        ],
    }

    with meta_path.open("w", encoding="utf-8") as file:
        json.dump(meta, file, ensure_ascii=False, indent=2)

    print("Saved model: {}".format(model_path))
    print("Saved scaler: {}".format(scaler_path))
    print("Saved meta : {}".format(meta_path))


if __name__ == "__main__":
    main()
