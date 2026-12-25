"""EXP-2: geofence decisions under simulated GPS error, policy P1 against baseline B1 (docs/09, section 4.4).

Run: pip install numpy matplotlib
     python tests/experiments/exp2_geofence_simulation.py
Writes tables (CSV) and a plot to docs/evaluation/exp2/. The policy mirrors GeofencePolicy.java.
"""
import csv
from pathlib import Path

import matplotlib
import numpy as np

matplotlib.use("Agg")
import matplotlib.pyplot as plt

SEED = 20261225
POINTS = 10_000
RADIUS = 100.0
THRESHOLD = 50.0
INSIDE = [10, 30, 50, 70, 90]
OUTSIDE = [110, 130, 150, 200, 300]
ACCURACY = [5, 10, 20, 35, 50, 100]
OUT = Path(__file__).resolve().parents[2] / "docs" / "evaluation" / "exp2"


def measured_distance(rng, distance, accuracy, outliers):
    """68% of the points lie within `accuracy`; with outliers 10% of the errors are 3 times larger."""
    error = rng.normal(0, accuracy / 1.51, (POINTS, 2))
    if outliers:
        error[rng.random(POINTS) < 0.10] *= 3
    return np.hypot(distance + error[:, 0], error[:, 1])


def policy_p1(measured, accuracy):
    """Shares of ACCEPTED, NEEDS_REVIEW, REJECTED."""
    if accuracy > THRESHOLD:
        return 0.0, 1.0, 0.0
    accepted = measured <= RADIUS
    review = ~accepted & (measured - accuracy <= RADIUS)
    return accepted.mean(), review.mean(), (~accepted & ~review).mean()


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    rng = np.random.default_rng(SEED)
    detail, summary = [], []
    for model in ("gaussian", "outliers"):
        for accuracy in ACCURACY:
            rows = []
            for distance in INSIDE + OUTSIDE:
                measured = measured_distance(rng, distance, accuracy, model == "outliers")
                b1_accepted = (measured <= RADIUS).mean()
                rows.append((model, accuracy, distance, b1_accepted, 1 - b1_accepted, *policy_p1(measured, accuracy)))
            detail += rows
            inside, outside = rows[: len(INSIDE)], rows[len(INSIDE):]
            summary.append((model, accuracy,
                            np.mean([r[4] for r in inside]), np.mean([r[7] for r in inside]),
                            np.mean([r[3] for r in outside]), np.mean([r[5] for r in outside]),
                            np.mean([r[6] for r in inside]), np.mean([r[6] for r in outside])))
    write("detail.csv", ["model", "accuracy_m", "true_distance_m", "b1_accepted", "b1_rejected", "p1_accepted",
                         "p1_review", "p1_rejected"], detail)
    header = ["model", "accuracy_m", "b1_frr", "p1_frr", "b1_far", "p1_far", "p1_review_inside", "p1_review_outside"]
    write("summary.csv", header, summary)
    plot(summary)
    print(" ".join(header))
    for row in summary:
        print(row[0], row[1], *(f"{100 * value:.2f}%" for value in row[2:]))


def write(name, header, rows):
    with open(OUT / name, "w", newline="", encoding="utf-8") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(header)
        writer.writerows([[f"{v:.4f}" if isinstance(v, float) else v for v in row] for row in rows])


def plot(summary):
    figure, axes = plt.subplots(1, 2, figsize=(9, 3.4), sharey=True)
    for axis, model, title in zip(axes, ("gaussian", "outliers"), ("Gaussian error", "With 10% outliers")):
        rows = [r for r in summary if r[0] == model]
        x = [str(r[1]) for r in rows]
        axis.plot(x, [100 * r[2] for r in rows], "o-", color="#B45309", label="B1: wrongly rejected")
        axis.plot(x, [100 * r[3] for r in rows], "s-", color="#2456D6", label="P1: wrongly rejected")
        axis.plot(x, [100 * r[6] for r in rows], "^--", color="#64748B", label="P1: sent to review")
        axis.set_title(title)
        axis.set_xlabel("Reported accuracy, m")
        axis.grid(alpha=0.3)
    axes[0].set_ylabel("Honest marks inside the zone, %")
    axes[0].legend(frameon=False)
    figure.tight_layout()
    figure.savefig(OUT / "frr.png", dpi=170)


if __name__ == "__main__":
    main()
