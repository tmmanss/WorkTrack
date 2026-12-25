# EXP-2: geofence decisions under simulated GPS error

Plan: [09-verification-plan.md](../09-verification-plan.md), section 4.4. Date: 2026-12-25. Code base: commit `1727418`.
Script: [exp2_geofence_simulation.py](/tests/experiments/exp2_geofence_simulation.py), Python 3.13, numpy 2.5, seed 20261225.
Data: [summary.csv](exp2/summary.csv), [detail.csv](exp2/detail.csv). Two runs give identical files.

## Question

Does policy P1 (status NEEDS_REVIEW) reject fewer honest employees than a naive geofence B1 (accept if the distance is within
the radius, otherwise reject)?

## Setup

Radius 100 m, threshold `A_max` 50 m, 10,000 points per combination of accuracy and true distance (5 inside, 5 outside the zone).
The error is a circular Gaussian with 68% of the points within the reported accuracy. This matches the Android definition of accuracy
([Location.getAccuracy](https://developer.android.com/reference/android/location/Location), accessed 2026-12-25).
The second model makes 10% of the errors 3 times larger.

## Results

FRR: share of points inside the zone that are rejected. FAR: share of points outside that are accepted (the same for P1 and B1 up to 50 m).

| Error model | Accuracy, m | FRR B1 | FRR P1 | FAR | Review inside, P1 | Review outside, P1 |
|---|---|---|---|---|---|---|
| Gaussian | 5 | 0.02% | 0.00% | 0.02% | 0.02% | 1.27% |
| Gaussian | 10 | 1.31% | 0.04% | 1.23% | 1.27% | 8.51% |
| Gaussian | 20 | 5.16% | 0.28% | 4.11% | 4.87% | 15.23% |
| Gaussian | 35 | 10.62% | 0.74% | 7.76% | 9.87% | 24.52% |
| Gaussian | 50 | 16.72% | 1.23% | 10.43% | 15.49% | 30.82% |
| Gaussian | 100 | 43.50% | 0.00% | B1 14.57%, P1 0% | 100% | 100% |
| Outliers | 5 | 0.41% | 0.14% | 0.29% | 0.27% | 1.39% |
| Outliers | 10 | 2.29% | 0.50% | 1.73% | 1.79% | 8.28% |
| Outliers | 20 | 6.97% | 1.35% | 4.88% | 5.62% | 14.69% |
| Outliers | 35 | 13.99% | 3.11% | 8.54% | 10.88% | 23.32% |
| Outliers | 50 | 21.56% | 4.87% | 10.93% | 16.69% | 29.03% |
| Outliers | 100 | 47.89% | 0.00% | B1 13.75%, P1 0% | 100% | 100% |

![](exp2/frr.png)

## Conclusions

| Target | Result |
|---|---|
| FRR of P1 below FRR of B1 for accuracy of 20 m and worse | Met in both models |
| FRR of P1 at most 2% up to `A_max` | Met for the Gaussian error (1.23%); **not met** with outliers at 35 m (3.11%) and 50 m (4.87%) |
| Review rate at most 10% of marks | For honest marks met up to 35 m (Gaussian) and 20 m (outliers); **exceeded** at 50 m (15 to 17%) |

- P1 does not lower the false acceptance rate: a point measured inside the zone is accepted by both policies.
- P1 moves most wrong rejections into the review queue. The price is work for the administrator.
- The threshold stays 50 m for now. It is reconsidered after the field test (EXP-3).

## Limits

The simulation repeats the rule in Python; the server rule itself is covered by `GeofencePolicyTests`. Points are spread evenly over ten
distances, real employees are not, so the rates are not a forecast for a real site. Real indoor errors can be biased in one direction.
