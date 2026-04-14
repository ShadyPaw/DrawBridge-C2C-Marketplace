import argparse
import json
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
from sklearn.model_selection import GroupShuffleSplit, train_test_split


REQUIRED_COLUMNS = [
    "transaction_id",
    "user_id",
    "account_age_days",
    "total_transactions_user",
    "avg_amount_user",
    "amount",
    "country",
    "bin_country",
    "channel",
    "merchant_category",
    "promo_used",
    "avs_match",
    "cvv_result",
    "three_ds_flag",
    "transaction_time",
    "shipping_distance_km",
    "is_fraud",
]

CATEGORICAL_COLUMNS = [
    "country",
    "bin_country",
    "channel",
    "merchant_category",
]

FEATURE_COLUMNS = [
    "account_age_days",
    "total_transactions_user",
    "avg_amount_user",
    "amount",
    "promo_used",
    "avs_match",
    "cvv_result",
    "three_ds_flag",
    "shipping_distance_km",
    "transaction_hour",
    "transaction_dayofweek",
    "is_weekend",
    "country_bin_mismatch",
    "amount_to_user_avg_ratio",
    "country",
    "bin_country",
    "channel",
    "merchant_category",
]

FEATURE_SEMANTICS = {
    "account_age_days": "User account age in days.",
    "total_transactions_user": "Total historical transactions of the user from the dataset.",
    "avg_amount_user": "Average transaction amount of the user from the dataset.",
    "amount": "Current transaction amount.",
    "promo_used": "Whether a promotion or coupon was used.",
    "avs_match": "Address Verification Service match flag.",
    "cvv_result": "Card CVV verification result flag.",
    "three_ds_flag": "3-D Secure verification flag.",
    "shipping_distance_km": "Shipping distance in kilometers.",
    "transaction_hour": "Hour extracted from transaction timestamp.",
    "transaction_dayofweek": "Day of week extracted from transaction timestamp.",
    "is_weekend": "Weekend indicator derived from the transaction timestamp.",
    "country_bin_mismatch": "Whether issuing BIN country differs from transaction country.",
    "amount_to_user_avg_ratio": "Current amount divided by the user's historical average amount.",
    "country": "Transaction country.",
    "bin_country": "Card BIN country.",
    "channel": "Transaction channel such as app or web.",
    "merchant_category": "Merchant category.",
}

DEFAULT_THRESHOLDS = [0.5, 0.6, 0.7, 0.8]

TUNED_XGB_PARAMS = {
    "objective": "binary:logistic",
    "eval_metric": "aucpr",
    "tree_method": "hist",
    "enable_categorical": True,
    "n_estimators": 1200,
    "early_stopping_rounds": 60,
    "learning_rate": 0.05,
    "max_depth": 6,
    "min_child_weight": 5,
    "subsample": 0.85,
    "colsample_bytree": 0.85,
    "reg_alpha": 0.1,
    "reg_lambda": 2.0,
    "max_delta_step": 2,
}


def parse_args():
    base_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Train an offline XGBoost fraud model on the E-Commerce Fraud Detection Dataset."
    )
    parser.add_argument(
        "--csv",
        type=str,
        default=r"E:\GoogleDownload\data_cargo\transactions.csv",
        help="Path to the transactions.csv dataset.",
    )
    parser.add_argument(
        "--split-mode",
        type=str,
        choices=["group_user", "random"],
        default="group_user",
        help="Use group-aware split by user_id or a random stratified split.",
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
    parser.add_argument(
        "--model",
        type=str,
        default=str(base_dir / "cargo_risk_model_transactions_v1.json"),
        help="Output path for the native XGBoost booster.",
    )
    parser.add_argument(
        "--meta",
        type=str,
        default=str(base_dir / "cargo_risk_model_transactions_v1_meta.json"),
        help="Output path for the result metadata JSON.",
    )
    return parser.parse_args()


def prepare_dataframe(df: pd.DataFrame) -> pd.DataFrame:
    missing = [column for column in REQUIRED_COLUMNS if column not in df.columns]
    if missing:
        raise ValueError("Dataset is missing required columns: {}".format(missing))

    frame = df[REQUIRED_COLUMNS].dropna().copy()
    numeric_columns = [
        "transaction_id",
        "user_id",
        "account_age_days",
        "total_transactions_user",
        "avg_amount_user",
        "amount",
        "promo_used",
        "avs_match",
        "cvv_result",
        "three_ds_flag",
        "shipping_distance_km",
        "is_fraud",
    ]
    for column in numeric_columns:
        frame[column] = pd.to_numeric(frame[column], errors="coerce")

    frame["transaction_time"] = pd.to_datetime(frame["transaction_time"], errors="coerce", utc=True)
    frame = frame.dropna().copy()
    frame["is_fraud"] = frame["is_fraud"].astype(int)

    return frame.reset_index(drop=True)


def build_feature_frame(df: pd.DataFrame) -> pd.DataFrame:
    frame = df.copy()
    frame["transaction_hour"] = frame["transaction_time"].dt.hour.astype(np.int16)
    frame["transaction_dayofweek"] = frame["transaction_time"].dt.dayofweek.astype(np.int16)
    frame["is_weekend"] = (frame["transaction_dayofweek"] >= 5).astype(np.int8)
    frame["country_bin_mismatch"] = (
        frame["country"].astype(str) != frame["bin_country"].astype(str)
    ).astype(np.int8)
    frame["amount_to_user_avg_ratio"] = (
        frame["amount"] / np.clip(frame["avg_amount_user"], 1e-6, None)
    ).astype(np.float32)
    return frame


def split_dataframe(df: pd.DataFrame, split_mode: str, test_size: float, random_state: int):
    if split_mode == "group_user":
        splitter = GroupShuffleSplit(
            n_splits=1,
            test_size=test_size,
            random_state=random_state,
        )
        train_idx, test_idx = next(
            splitter.split(df, df["is_fraud"], groups=df["user_id"])
        )
        train_df = df.iloc[train_idx].copy()
        test_df = df.iloc[test_idx].copy()
        return train_df.reset_index(drop=True), test_df.reset_index(drop=True)

    train_df, test_df = train_test_split(
        df,
        test_size=test_size,
        random_state=random_state,
        stratify=df["is_fraud"],
    )
    return train_df.reset_index(drop=True), test_df.reset_index(drop=True)


def align_categorical_columns(train_df: pd.DataFrame, test_df: pd.DataFrame):
    train_df = train_df.copy()
    test_df = test_df.copy()

    for column in CATEGORICAL_COLUMNS:
        train_df[column] = train_df[column].astype("category")
        test_df[column] = pd.Categorical(
            test_df[column],
            categories=train_df[column].cat.categories,
        )

    return train_df, test_df


def evaluate_at_threshold(y_true, y_prob, threshold: float):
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
    if len(thresholds) == 0:
        return evaluate_at_threshold(y_true, y_prob, 0.5)

    f1_scores = (2 * precision[:-1] * recall[:-1]) / np.clip(
        precision[:-1] + recall[:-1], 1e-12, None
    )
    best_index = int(np.nanargmax(f1_scores))
    best_threshold = float(thresholds[best_index])
    best_snapshot = evaluate_at_threshold(y_true, y_prob, best_threshold)
    best_snapshot["f1_from_pr_curve"] = float(f1_scores[best_index])
    return best_snapshot


def main():
    args = parse_args()

    csv_path = Path(args.csv)
    model_path = Path(args.model)
    meta_path = Path(args.meta)

    if not csv_path.exists():
        raise FileNotFoundError("Dataset not found: {}".format(csv_path))

    print("--> [1/6] Loading dataset")
    raw_df = pd.read_csv(csv_path)
    df = prepare_dataframe(raw_df)
    df = build_feature_frame(df)

    print("--> [2/6] Splitting dataset")
    train_df, test_df = split_dataframe(
        df,
        split_mode=args.split_mode,
        test_size=args.test_size,
        random_state=args.random_state,
    )

    print("--> [3/6] Aligning categorical columns")
    train_df, test_df = align_categorical_columns(train_df, test_df)

    x_train = train_df[FEATURE_COLUMNS]
    x_test = test_df[FEATURE_COLUMNS]
    y_train = train_df["is_fraud"].values
    y_test = test_df["is_fraud"].values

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

    print("Split Mode      : {}".format(args.split_mode))
    print("ROC-AUC         : {:.6f}".format(metrics["roc_auc"]))
    print("PR-AUC          : {:.6f}".format(metrics["pr_auc"]))
    print("Fraud Precision : {:.6f}".format(metrics["fraud_precision"]))
    print("Fraud Recall    : {:.6f}".format(metrics["fraud_recall"]))
    print("Fraud F1        : {:.6f}".format(metrics["fraud_f1"]))
    print(
        "Best F1 Threshold: {:.6f} -> Precision {:.6f}, Recall {:.6f}, F1 {:.6f}".format(
            best_f1_threshold["threshold"],
            best_f1_threshold["fraud_precision"],
            best_f1_threshold["fraud_recall"],
            best_f1_threshold["fraud_f1"],
        )
    )

    print("--> [6/6] Exporting artifacts")
    model_path.parent.mkdir(parents=True, exist_ok=True)
    meta_path.parent.mkdir(parents=True, exist_ok=True)

    booster = model.get_booster()
    booster.save_model(model_path)

    meta = {
        "model_name": "cargo_risk_model_transactions_v1",
        "model_family": "XGBoost Native Booster (offline transactions dataset experiment)",
        "data_source": str(csv_path),
        "split_mode": args.split_mode,
        "feature_order": FEATURE_COLUMNS,
        "feature_semantics": FEATURE_SEMANTICS,
        "sample_count": int(len(df)),
        "train_count": int(len(train_df)),
        "test_count": int(len(test_df)),
        "fraud_rate_all": float(df["is_fraud"].mean()),
        "fraud_rate_train": float(train_df["is_fraud"].mean()),
        "fraud_rate_test": float(test_df["is_fraud"].mean()),
        "scale_pos_weight": float(scale_pos_weight),
        "best_iteration": int(getattr(model, "best_iteration", -1)),
        "training_params": {
            **TUNED_XGB_PARAMS,
            "scale_pos_weight": float(scale_pos_weight),
            "random_state": int(args.random_state),
        },
        "metrics": metrics,
        "threshold_snapshots": threshold_snapshots,
        "best_f1_threshold": best_f1_threshold,
        "notes": [
            "This experiment is fully offline and does not change the current frontend or backend integration chain.",
            "The group_user split is the safer evaluation because it prevents the same user from appearing in both train and test.",
            "Some provided user-level aggregates may be stronger than strict online-only features, so production use should re-check feature freshness if deployment is considered later.",
        ],
    }

    with meta_path.open("w", encoding="utf-8") as file:
        json.dump(meta, file, ensure_ascii=False, indent=2)

    print("Saved model: {}".format(model_path))
    print("Saved meta : {}".format(meta_path))


if __name__ == "__main__":
    main()
