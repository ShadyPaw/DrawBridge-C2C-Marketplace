import argparse
from pathlib import Path

import numpy as np
import pandas as pd


def parse_args():
    base_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Generate a softer, system-aligned fraud-risk simulation dataset for thesis experiments."
    )
    parser.add_argument(
        "--rows",
        type=int,
        default=60000,
        help="Number of simulated samples to generate.",
    )
    parser.add_argument(
        "--seed",
        type=int,
        default=42,
        help="Random seed.",
    )
    parser.add_argument(
        "--output",
        type=str,
        default=str(base_dir / "train_data_v2.csv"),
        help="Output CSV path.",
    )
    return parser.parse_args()


def sigmoid(value):
    return 1.0 / (1.0 + np.exp(-value))


def generate_dataset(num_rows: int, seed: int) -> pd.DataFrame:
    rng = np.random.default_rng(seed)

    register_days = np.clip(rng.gamma(shape=2.0, scale=85, size=num_rows).astype(int) + 1, 1, 1000)
    trade_base = np.maximum(1, (register_days / 30).astype(int))
    trade_count = np.clip(
        rng.poisson(lam=np.clip(trade_base, 1, 70)) + rng.integers(0, 8, size=num_rows),
        1,
        350,
    )
    report_count = np.clip(rng.poisson(lam=0.35, size=num_rows), 0, 15)
    avg_reply_hours = np.clip(rng.lognormal(mean=1.45, sigma=0.68, size=num_rows), 0.2, 72.0)
    public_credit_score = np.clip(rng.normal(loc=86, scale=13, size=num_rows).round(), 25, 100)
    transaction_amount = np.clip(rng.lognormal(mean=4.9, sigma=0.95, size=num_rows), 10, 20000)

    # Inject overlap-heavy risky behavior rather than perfectly separable rules.
    risky_profile = rng.random(num_rows) < 0.16
    report_count[risky_profile] += rng.integers(1, 6, size=risky_profile.sum())
    avg_reply_hours[risky_profile] *= rng.uniform(1.4, 3.0, size=risky_profile.sum())
    public_credit_score[risky_profile] -= rng.integers(10, 30, size=risky_profile.sum())
    transaction_amount[risky_profile] *= rng.uniform(1.3, 2.8, size=risky_profile.sum())
    register_days[risky_profile] = np.maximum(
        1,
        register_days[risky_profile] - rng.integers(0, 150, size=risky_profile.sum()),
    )
    trade_count[risky_profile] += rng.integers(0, 35, size=risky_profile.sum())

    public_credit_score = np.clip(public_credit_score, 20, 100)
    avg_reply_hours = np.clip(avg_reply_hours, 0.2, 72.0)
    transaction_amount = np.clip(transaction_amount, 10, 30000)
    trade_count = np.clip(trade_count, 1, 500)
    report_count = np.clip(report_count, 0, 20)

    # Probability-based labeling keeps the task learnable but not trivial.
    noise_rng = np.random.default_rng(seed + 7)
    score = (
        -4.75
        + 1.0 * (register_days < 7)
        + 0.55 * np.maximum(report_count - 1, 0)
        + 0.06 * np.maximum(avg_reply_hours - 10, 0)
        + 0.0045 * np.maximum(transaction_amount - 180, 0)
        - 0.055 * (public_credit_score - 72)
        + 0.014 * np.maximum(trade_count - 35, 0)
        + 1.2 * ((register_days < 14) & (trade_count > 25))
        + 0.9 * ((report_count > 2) & (avg_reply_hours > 18))
        + noise_rng.normal(0, 1.05, size=num_rows)
    )
    fraud_probability = sigmoid(score)
    is_violation = rng.binomial(1, fraud_probability, size=num_rows)

    return pd.DataFrame(
        {
            "user_id": np.arange(1, num_rows + 1),
            "register_days": register_days,
            "trade_count": trade_count,
            "report_count": report_count,
            "avg_reply_hours": avg_reply_hours.round(2),
            "public_credit_score": public_credit_score.astype(int),
            "transaction_amount": transaction_amount.round(2),
            "fraud_probability_seed": fraud_probability.round(6),
            "is_violation": is_violation.astype(int),
        }
    )


def main():
    args = parse_args()
    output_path = Path(args.output)
    output_path.parent.mkdir(parents=True, exist_ok=True)

    df = generate_dataset(args.rows, args.seed)
    df.to_csv(output_path, index=False, encoding="utf-8")

    print("Saved dataset: {}".format(output_path))
    print("Rows         : {}".format(len(df)))
    print("Fraud rate   : {:.4f}".format(float(df["is_violation"].mean())))
    print("Positive cnt : {}".format(int(df["is_violation"].sum())))
    print("Negative cnt : {}".format(int((df["is_violation"] == 0).sum())))


if __name__ == "__main__":
    main()
