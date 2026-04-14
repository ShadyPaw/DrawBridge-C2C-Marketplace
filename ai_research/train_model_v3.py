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
    precision_recall_fscore_support,
    roc_auc_score,
)
from sklearn.model_selection import GroupShuffleSplit
from sklearn.preprocessing import StandardScaler


REQUIRED_COLUMNS = [
    "Customer ID",
    "IP Address",
    "Account Age Days",
    "Transaction Amount",
    "Is Fraudulent",
]

FEATURE_ORDER = [
    "registerDays",
    "tradeCount",
    "reportCount",
    "scaledAmount",
]

FEATURE_SEMANTICS = {
    "registerDays": "Mapped from Account Age Days.",
    "tradeCount": "Transaction-count proxy grouped by Customer ID within the current split.",
    "reportCount": "IP-frequency proxy grouped by IP Address within the current split; not a real platform report count.",
    "scaledAmount": "Standardized Transaction Amount fitted with StandardScaler on the train split only.",
}

DEFAULT_THRESHOLD_SNAPSHOTS = [0.8, 0.85, 0.9]

TUNED_XGB_PARAMS = {
    "objective": "binary:logistic",
    "eval_metric": "aucpr",
    "tree_method": "hist",
    "n_estimators": 1500,
    "early_stopping_rounds": 80,
    "learning_rate": 0.04,
    "max_depth": 4,
    "min_child_weight": 6,
    "gamma": 0.15,
    "subsample": 0.8,
    "colsample_bytree": 0.8,
    "reg_alpha": 0.15,
    "reg_lambda": 3.0,
    "max_delta_step": 2,
    "max_bin": 512,
}


def parse_args():
    base_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Train CargoCO risk model v3 for native XGBoost inference."
    )
    parser.add_argument(
        "--csv",
        type=str,
        default=r"E:\GoogleDownload\archive\Fraudulent_E-Commerce_Transaction_Data.csv",
        help="Path to the raw training CSV dataset.",
    )
    parser.add_argument(
        "--model",
        type=str,
        default=str(base_dir / "cargo_risk_model_v3.json"),
        help="Output path for the native XGBoost model json.",
    )
    parser.add_argument(
        "--scaler",
        type=str,
        default=str(base_dir / "cargo_risk_model_v3_scaler.pkl"),
        help="Output path for the fitted StandardScaler pickle.",
    )
    parser.add_argument(
        "--meta",
        type=str,
        default=str(base_dir / "cargo_risk_model_v3_meta.json"),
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


def validate_columns(df: pd.DataFrame):
    missing = [column for column in REQUIRED_COLUMNS if column not in df.columns]
    if missing:
        raise ValueError("Dataset is missing required columns: {}".format(missing))


def prepare_dataframe(df: pd.DataFrame) -> pd.DataFrame:
    validate_columns(df)
    df = df[REQUIRED_COLUMNS].dropna().copy()
    df["Customer ID"] = df["Customer ID"].astype(str)
    df["IP Address"] = df["IP Address"].astype(str)
    df["Account Age Days"] = pd.to_numeric(df["Account Age Days"], errors="coerce")
    df["Transaction Amount"] = pd.to_numeric(df["Transaction Amount"], errors="coerce")
    df["Is Fraudulent"] = pd.to_numeric(df["Is Fraudulent"], errors="coerce")
    df = df.dropna().copy()
    df["Is Fraudulent"] = df["Is Fraudulent"].astype(int)
    return df.reset_index(drop=True)


def build_feature_frame(df: pd.DataFrame) -> pd.DataFrame:
    feature_df = pd.DataFrame(index=df.index)
    feature_df["registerDays"] = df["Account Age Days"].astype(np.float32)
    feature_df["tradeCount"] = (
        df.groupby("Customer ID")["Customer ID"].transform("count").astype(np.float32)
    )
    feature_df["reportCount"] = (
        df.groupby("IP Address")["IP Address"].transform("count").astype(np.float32)
    )
    feature_df["amount"] = df["Transaction Amount"].astype(np.float32)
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


def make_xy(feature_df: pd.DataFrame, labels: pd.Series):
    x = feature_df[FEATURE_ORDER].values.astype(np.float32)
    y = labels.astype(int).values
    return x, y


def collect_metrics(y_true, y_pred, y_prob):
    precision, recall, f1, _ = precision_recall_fscore_support(
        y_true, y_pred, average="binary", zero_division=0
    )
    return {
        "roc_auc": float(roc_auc_score(y_true, y_prob)),
        "pr_auc": float(average_precision_score(y_true, y_prob)),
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
        y_pred = (y_prob >= threshold).astype(int)
        precision, recall, f1, _ = precision_recall_fscore_support(
            y_true, y_pred, average="binary", zero_division=0
        )
        snapshots["{:.2f}".format(threshold)] = {
            "accuracy": float(np.mean(y_pred == y_true)),
            "fraud_precision": float(precision),
            "fraud_recall": float(recall),
            "fraud_f1": float(f1),
        }
    return snapshots


def main():
    args = parse_args()

    csv_path = Path(args.csv)
    model_path = Path(args.model)
    scaler_path = Path(args.scaler)
    meta_path = Path(args.meta)

    if not csv_path.exists():
        raise FileNotFoundError("Dataset not found: {}".format(csv_path))

    print("--> [1/6] Loading dataset")
    raw_df = pd.read_csv(csv_path)
    df = prepare_dataframe(raw_df)

    print("--> [2/6] GroupShuffleSplit by Customer ID")
    groups = df["Customer ID"].values
    splitter = GroupShuffleSplit(
        n_splits=1,
        test_size=args.test_size,
        random_state=args.random_state,
    )
    train_idx, test_idx = next(splitter.split(df, df["Is Fraudulent"], groups=groups))

    train_df = df.iloc[train_idx].reset_index(drop=True)
    test_df = df.iloc[test_idx].reset_index(drop=True)

    print("--> [3/6] Building 4D feature contract")
    train_feature_df = build_feature_frame(train_df)
    test_feature_df = build_feature_frame(test_df)
    train_feature_df, test_feature_df, scaler = scale_amount(train_feature_df, test_feature_df)

    x_train, y_train = make_xy(train_feature_df, train_df["Is Fraudulent"])
    x_test, y_test = make_xy(test_feature_df, test_df["Is Fraudulent"])

    positive_count = float(np.sum(y_train == 1))
    negative_count = float(np.sum(y_train == 0))
    if positive_count == 0:
        raise ValueError("No positive samples in training split.")
    scale_pos_weight = negative_count / positive_count

    print("--> [4/6] Training native XGBoost model")
    model = xgb.XGBClassifier(
        scale_pos_weight=scale_pos_weight,
        random_state=args.random_state,
        n_jobs=-1,
        **TUNED_XGB_PARAMS,
    )
    model.fit(x_train, y_train, eval_set=[(x_test, y_test)], verbose=False)

    print("--> [5/6] Evaluating")
    y_pred = model.predict(x_test)
    y_prob = model.predict_proba(x_test)[:, 1]
    metrics = collect_metrics(y_test, y_pred, y_prob)
    threshold_snapshots = collect_threshold_snapshots(y_test, y_prob)

    print("Confusion Matrix:")
    print(np.array(metrics["confusion_matrix"]))
    print("ROC-AUC        : {:.6f}".format(metrics["roc_auc"]))
    print("PR-AUC         : {:.6f}".format(metrics["pr_auc"]))
    print("Fraud Precision: {:.6f}".format(metrics["fraud_precision"]))
    print("Fraud Recall   : {:.6f}".format(metrics["fraud_recall"]))
    print("Fraud F1       : {:.6f}".format(metrics["fraud_f1"]))
    for threshold, snapshot in threshold_snapshots.items():
        print(
            "Threshold {} -> Precision: {:.6f}, Recall: {:.6f}, F1: {:.6f}, Accuracy: {:.6f}".format(
                threshold,
                snapshot["fraud_precision"],
                snapshot["fraud_recall"],
                snapshot["fraud_f1"],
                snapshot["accuracy"],
            )
        )
    print(classification_report(y_test, y_pred, zero_division=0))

    print("--> [6/6] Exporting native model artifacts")
    model_path.parent.mkdir(parents=True, exist_ok=True)
    scaler_path.parent.mkdir(parents=True, exist_ok=True)
    meta_path.parent.mkdir(parents=True, exist_ok=True)

    booster = model.get_booster()
    booster.save_model(model_path)

    with open(scaler_path, "wb") as scaler_file:
        pickle.dump(scaler, scaler_file)

    meta = {
        "model_name": "cargo_risk_model_v3",
        "model_family": "XGBoost Native Booster",
        "positive_class": "fraudulent_transaction",
        "feature_order": FEATURE_ORDER,
        "feature_semantics": FEATURE_SEMANTICS,
        "data_source": str(csv_path),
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
        "scaler": {
            "type": "StandardScaler",
            "feature": "Transaction Amount",
            "mean": float(scaler.mean_[0]),
            "scale": float(scaler.scale_[0]),
            "var": float(scaler.var_[0]),
            "n_features_in": int(scaler.n_features_in_),
        },
        "metrics": metrics,
        "threshold_snapshots": threshold_snapshots,
        "split_strategy": {
            "type": "GroupShuffleSplit",
            "group_column": "Customer ID",
            "test_size": float(args.test_size),
            "random_state": int(args.random_state),
        },
        "source_column_mapping": {
            "registerDays": "Account Age Days",
            "tradeCount": "Customer ID grouped transaction count",
            "reportCount": "IP Address grouped frequency proxy",
            "scaledAmount": "Standardized Transaction Amount",
        },
        "notes": [
            "This export is intended for FastAPI + native Python XGBoost inference.",
            "The online contract remains 4D to minimize Java-side changes.",
            "The dataset is a public proxy and does not equal platform-native behavioral data.",
        ],
    }

    with open(meta_path, "w", encoding="utf-8") as meta_file:
        json.dump(meta, meta_file, ensure_ascii=False, indent=2)

    print("Model saved  : {}".format(model_path))
    print("Scaler saved : {}".format(scaler_path))
    print("Meta saved   : {}".format(meta_path))


if __name__ == "__main__":
    main()
