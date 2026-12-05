# D. Text Classification with Random Forest

## 1. Model Design and Pipeline
For the binary sentiment classification task on Amazon product reviews (`Positive` vs. `NonPositive`), an ensemble classifier based on **Random Forest** (`ari.classify.rf.RandomForestClassifier`) was implemented using Weka:

* **Feature Extraction (`TextPipelineFactory`):** Reuses the `StringToWordVector` transformation wrapped inside a `FilteredClassifier` to ensure consistent vocabulary representation and prevent data leakage between training and test splits.
* **Ensemble Learning (`RandomForestClassifier`):** Constructs an ensemble of unpruned decision trees trained on bootstrap samples (bagging) with random feature subset selection at each split, reducing variance and mitigating overfitting on high-dimensional sparse text features.

## 2. Experimental Results (`EXP-04`)
The Random Forest model (`EXP-04`) was evaluated under both **10-fold Cross-Validation** (`seed = 42`) and **Holdout** (`seed = 42`), benchmarked against the **J48** decision tree (`EXP-02`):

| Experiment | Model | Evaluation | Accuracy | Macro-F1 | Weighted-F1 | Kappa | ROC-AUC | Train Time (ms) |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `EXP-04` | **Random Forest** | 10-fold CV | **0.8339** | **0.7479** | **0.8201** | **0.5025** | **0.8685** | 611,960 |
| `EXP-04` | **Random Forest** | Holdout | **0.8380** | **0.7557** | **0.8252** | **0.5173** | **0.8658** | 71,139 |
| `EXP-02` | Decision Tree (J48) | 10-fold CV | 0.8082 | 0.7277 | 0.8003 | 0.4577 | 0.7626 | 1,770,619 |
| `EXP-02` | Decision Tree (J48) | Holdout | 0.8030 | 0.7236 | 0.7962 | 0.4488 | 0.7562 | 288,760 |

### Per-Class Performance on Holdout Split (`EXP-04`)
* **`Positive` class:** Precision = **0.8489**, Recall = **0.9520**, F1-score = **0.8975** (2,837 true positives / 143 false negatives).
* **`NonPositive` class:** Precision = **0.7827**, Recall = **0.5049**, F1-score = **0.6138** (515 true negatives / 505 false positives).

## 3. Discussion and Key Findings
1. **Substantial Gain over Single Decision Tree:** On the holdout set, Random Forest achieves **83.80% Accuracy** (+3.50% over J48), **0.7557 Macro-F1** (+0.0321), and **0.8658 ROC-AUC** (+0.1096), demonstrating stronger class separation via majority voting across randomized trees.
2. **Faster Training Throughput:** By evaluating only a random subset of candidate tokens at each split rather than scanning the full vocabulary at every node like J48, Random Forest trains approximately **2.9x faster** in 10-fold CV and **4.1x faster** on the holdout split.
3. **Generalization Stability and Minority Class Recall:** Performance remains consistent between 10-fold CV and Holdout (`83.39%` vs. `83.80%` accuracy). While `NonPositive` predictions achieve strong precision (`0.7827`), recall (`0.5049`) remains constrained by class imbalance in the underlying review distribution.
