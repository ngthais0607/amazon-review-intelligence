# Experiment Protocol — Amazon Review Intelligence (Member D)

## 1. Data Split & Leakage Prevention
- **Dataset:** Video_Games CLS subset (20,000 stratified reviews: `Positive` for rating ≥ 4, `NonPositive` for rating ≤ 3).
- **Train / Holdout Split:** Stratified 80% `train.arff` (16,000 instances) / 20% `test.arff` (4,000 instances) with fixed `seed = 42`.
- **Zero Data Leakage:** All feature transformations (`StringToWordVector` TF-IDF, `InfoGain` + `Ranker`, and optional `ClassBalancer`) are encapsulated inside Weka's `FilteredClassifier`. Inside each CV fold, filters are fitted strictly on `trainCV` and applied to `testCV`.
- **Known Limitation:** Splitting is stratified at the review level rather than grouped by `user_id`; therefore, multiple reviews from the same user may appear across both train and test splits.

## 2. Evaluation Protocol
- **Cross-Validation:** Stratified 10-fold CV (`folds = 10`, `seed = 42`) on `train.arff` for final model comparison (`EXP-01` to `EXP-05`).
- **Hyperparameter Tuning:** Stratified 3-fold CV (`tuningFolds = 3`, `seed = 42`) strictly on `train.arff`.
  - **J48 (`EXP-03`):** `confidenceFactor` ∈ {0.1, 0.25, 0.4} × `minNumObj` ∈ {2, 10, 50}.
  - **Random Forest (`EXP-05`):** `numIterations` ∈ {50, 100, 200} × `maxDepth` ∈ {0 (unlimited), 20, 40}, with `numExecutionSlots = availableProcessors()`.
- **Primary Selection Metric:** **Macro-F1** (unweighted average of `f1_Positive` and `f1_NonPositive`) to prevent majority-class bias. Secondary metrics: Accuracy, Weighted-F1, Cohen's Kappa, ROC-AUC, per-class P/R/F1, train/predict wall-clock time (ms), and serialized model size (bytes).
- **Holdout Evaluation:** Conducted **strictly once** on `test.arff` after locking the optimal hyperparameters from CV, outputting `output/classification/predictions.csv` and serialized models `DECISIONTREE` and `RANDOMFOREST`.