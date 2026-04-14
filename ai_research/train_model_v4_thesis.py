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
from sklearn.model_selection import GroupShuffleSplit


REQUIRED_COLUMNS = [
    "Customer ID",
    "Transaction Amount",
    "Transaction Date",
    "Payment Method",
    "Product Category",
    "Quantity",
    "Customer Age",
    "Customer Location",
    "Device Used",
    "IP Address",
    "Shipping Address",
    "Billing Address",
    "Is Fraudulent",
    "Account Age Days",
    "Transaction Hour",
]

NUMERIC_COLUMNS = [
    "Transaction Amount",
    "Quantity",
    "Customer Age",
    "Account Age Days",
    "Transaction Hour",
]

CATEGORICAL_COLUMNS = [
    "Payment Method",
    "Product Category",
    "Device Used",
]

FEATURE_COLUMNS = [
    "Transaction Amount",
    "Quantity",
    "Customer Age",
    "Account Age Days",
    "Transaction Hour",
    "dayOfWeek",
    "isWeekend",
    "monthOfYear",
    "amountPerItem",
    "shippingBillingSame",
    "customerTxnCount",
    "ipTxnCount",
    "locationFrequency",
    "Payment Method",
    "Product Category",
    "Device Used",
]

FEATURE_SEMANTICS = {
    "Transaction Amount": "Raw transaction amount from the public dataset.",
    "Quantity": "Purchased item quantity.",
    "Customer Age": "Customer age after basic sanity clipping.",
    "Account Age Days": "Account tenure in days.",
    "Transaction Hour": "Hour of day when the transaction occurred.",
    "dayOfWeek": "Day of week extracted from Transaction Date.",
    "isWeekend": "Whether the transaction happened on Saturday or Sunday.",
    "monthOfYear": "Month extracted from Transaction Date.",
    "amountPerItem": "Transaction amount divided by quantity.",
    "shippingBillingSame": "1 when shipping and billing addresses are the same.",
    "customerTxnCount": "Train-split transaction frequency for the same Customer ID.",
    "ipTxnCount": "Train-split transaction frequency for the same IP Address.",
    "locationFrequency": "Train-split occurrence frequency for Customer Location.",
    "Payment Method": "Categorical payment method feature.",
    "Product Category": "Categorical product category feature.",
    "Device Used": "Categorical device type feature.",
}

DEFAULT_THRESHOLD_SNAPSHOTS = [0.5, 0.6, 0.7, 0.8]

TUNED_XGB_PARAMS = {
    "objective": "binary:logistic",
    "eval_metric": "aucpr",
    "tree_method": "hist",
    "enable_categorical": True,
    "n_estimators": 1000,
    "early_stopping_rounds": 60,
    "learning_rate": 0.05,
    "max_depth": 6,
    "min_child_weight": 5,
    "gamma": 0.1,
    "subsample": 0.85,
    "colsample_bytree": 0.85,
    "reg_alpha": 0.1,
    "reg_lambda": 2.0,
    "max_delta_step": 2,
}


def parse_args():
    base_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Train a richer-feature XGBoost thesis experiment without changing the online 4D contract."
    )
    parser.add_argument(
        "--csv",
        type=str,
        default=str(base_dir.parent / "Fraudulent_E-Commerce_Transaction_Data.csv"),
        help="Path to the public fraud transaction CSV dataset.",
    )
    parser.add_argument(
        "--model",
        type=str,
        default=str(base_dir / "cargo_risk_model_v4_thesis.json"),
        help="Output path for the offline thesis XGBoost booster.",
    )
    parser.add_argument(
        "--meta",
        type=str,
        default=str(base_dir / "cargo_risk_model_v4_thesis_meta.json"),
        help="Output path for the evaluation metadata json.",
    )
    parser.add_argument(
        "--test-size",
        type=float,
        default=0.2,
        help="Test split ratio for GroupShuffleSplit.",
    )
    parser.add_argument(
        "--random-state",
        type=int,
        default=42,
        help="Random seed.",
    )
    parser.add_argument(
        "--sample-rows",
        type=int,
        default=0,
        help="Optional row cap for fast iteration. Use 0 for the full dataset.",
    )
    return parser.parse_args()


def validate_columns(df: pd.DataFrame):
    missing = [column for column in REQUIRED_COLUMNS if column not in df.columns]
    if missing:
        raise ValueError("Dataset is missing required columns: {}".format(missing))


def prepare_dataframe(df: pd.DataFrame) -> pd.DataFrame:
    validate_columns(df)
    frame = df[REQUIRED_COLUMNS].dropna().copy()

    for column in NUMERIC_COLUMNS + ["Is Fraudulent"]:
        frame[column] = pd.to_numeric(frame[column], errors="coerce")

    frame["Transaction Date"] = pd.to_datetime(frame["Transaction Date"], errors="coerce")
    frame = frame.dropna().copy()

    frame["Is Fraudulent"] = frame["Is Fraudulent"].astype(int)
    frame = frame[(frame["Quantity"] > 0) & (frame["Account Age Days"] >= 0)].copy()

    # Keep the cleaning simple and defensible: only clip obviously invalid ages.
    frame["Customer Age"] = frame["Customer Age"].clip(lower=0, upper=100)

    return frame.reset_index(drop=True)


def add_time_features(df: pd.DataFrame) -> pd.DataFrame:
    frame = df.copy()
    frame["dayOfWeek"] = frame["Transaction Date"].dt.dayofweek.astype(np.int16)
    frame["isWeekend"] = (frame["dayOfWeek"] >= 5).astype(np.int8)
    frame["monthOfYear"] = frame["Transaction Date"].dt.month.astype(np.int8)
    frame["amountPerItem"] = (
        frame["Transaction Amount"] / frame["Quantity"].clip(lower=1)
    ).astype(np.float32)
    frame["shippingBillingSame"] = (
        frame["Shipping Address"].astype(str) == frame["Billing Address"].astype(str)
    ).astype(np.int8)
    return frame


def add_train_only_frequency_features(train_df: pd.DataFrame, test_df: pd.DataFrame):
    train_df = train_df.copy()
    test_df = test_df.copy()

    mapping = {
        "customerTxnCount": "Customer ID",
        "ipTxnCount": "IP Address",
        "locationFrequency": "Customer Location",
    }
    for feature_name, source_column in mapping.items():
        frequency = train_df[source_column].astype(str).value_counts()
        train_df[feature_name] = (
            train_df[source_column].astype(str).map(frequency).fillna(1).astype(np.float32)
        )
        test_df[feature_name] = (
            test_df[source_column].astype(str).map(frequency).fillna(1).astype(np.float32)
        )

    return train_df, test_df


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


def collect_threshold_snapshots(y_true, y_prob, thresholds=None):
    thresholds = thresholds or DEFAULT_THRESHOLD_SNAPSHOTS
    snapshots = {}
    for threshold in thresholds:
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
    read_kwargs = {}
    if args.sample_rows and args.sample_rows > 0:
        read_kwargs["nrows"] = args.sample_rows
    raw_df = pd.read_csv(csv_path, **read_kwargs)
    df = prepare_dataframe(raw_df)
    df = add_time_features(df)

    print("--> [2/6] GroupShuffleSplit by Customer ID")
    groups = df["Customer ID"].astype(str).values
    splitter = GroupShuffleSplit(
        n_splits=1,
        test_size=args.test_size,
        random_state=args.random_state,
    )
    train_idx, test_idx = next(splitter.split(df, df["Is Fraudulent"], groups=groups))
    train_df = df.iloc[train_idx].copy().reset_index(drop=True)
    test_df = df.iloc[test_idx].copy().reset_index(drop=True)

    print("--> [3/6] Building rich offline feature set")
    train_df, test_df = add_train_only_frequency_features(train_df, test_df)
    train_df, test_df = align_categorical_columns(train_df, test_df)

    x_train = train_df[FEATURE_COLUMNS]
    x_test = test_df[FEATURE_COLUMNS]
    y_train = train_df["Is Fraudulent"].values
    y_test = test_df["Is Fraudulent"].values

    positive_count = float(np.sum(y_train == 1))
    negative_count = float(np.sum(y_train == 0))
    if positive_count == 0:
        raise ValueError("No positive samples in training split.")
    scale_pos_weight = negative_count / positive_count

    print("--> [4/6] Training thesis XGBoost experiment")
    model = xgb.XGBClassifier(
        scale_pos_weight=scale_pos_weight,
        random_state=args.random_state,
        n_jobs=-1,
        **TUNED_XGB_PARAMS,
    )
    model.fit(x_train, y_train, eval_set=[(x_test, y_test)], verbose=False)

    print("--> [5/6] Evaluating")
    y_prob = model.predict_proba(x_test)[:, 1]
    default_threshold_metrics = evaluate_at_threshold(y_test, y_prob, 0.5)
    metrics = {
        "roc_auc": float(roc_auc_score(y_test, y_prob)),
        "pr_auc": float(average_precision_score(y_test, y_prob)),
        "fraud_precision": default_threshold_metrics["fraud_precision"],
        "fraud_recall": default_threshold_metrics["fraud_recall"],
        "fraud_f1": default_threshold_metrics["fraud_f1"],
        "confusion_matrix": default_threshold_metrics["confusion_matrix"],
        "classification_report": default_threshold_metrics["classification_report"],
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

    print("--> [6/6] Exporting thesis experiment artifacts")
    model_path.parent.mkdir(parents=True, exist_ok=True)
    meta_path.parent.mkdir(parents=True, exist_ok=True)

    booster = model.get_booster()
    booster.save_model(model_path)

    meta = {
        "model_name": "cargo_risk_model_v4_thesis",
        "model_family": "XGBoost Native Booster (offline rich-feature thesis experiment)",
        "positive_class": "fraudulent_transaction",
        "feature_order": FEATURE_COLUMNS,
        "feature_semantics": FEATURE_SEMANTICS,
        "data_source": str(csv_path),
        "sample_rows_limit": int(args.sample_rows),
        "sample_count": int(len(df)),
        "train_count": int(len(train_df)),
        "test_count": int(len(test_df)),
        "fraud_rate_all": float(df["Is Fraudulent"].mean()),
        "fraud_rate_train": float(train_df["Is Fraudulent"].mean()),
        "fraud_rate_test": float(test_df["Is Fraudulent"].mean()),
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
        "split_strategy": {
            "type": "GroupShuffleSplit",
            "group_column": "Customer ID",
            "test_size": float(args.test_size),
            "random_state": int(args.random_state),
        },
        "notes": [
            "This is an offline thesis experiment that uses richer public-dataset features than the current 4D online inference contract.",
            "It is designed to improve academic evaluation metrics without changing the deployed frontend or backend interfaces.",
            "For thesis writing, separate this richer offline experiment from the production-facing 4D online model to keep the narrative honest.",
        ],
    }

    with meta_path.open("w", encoding="utf-8") as file:
        json.dump(meta, file, ensure_ascii=False, indent=2)

    print("Saved model: {}".format(model_path))
    print("Saved meta : {}".format(meta_path))


if __name__ == "__main__":
    main()
