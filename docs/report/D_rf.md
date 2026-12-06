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

---

## 4. Hyperparameter Tuning and Ablation Study (Random Forest)

To optimize the Random Forest classifier (`ari.classify.rf.RandomForestClassifier`), a 3x3 grid search was conducted on the training set (N = 16,000, `seed = 42`) using **3-fold cross-validation** across ensemble size (`numIterations` in {50, 100, 200}) and maximum tree depth (`maxDepth` in {unlimited, 20, 40}).

#### Table 4.2a: Random Forest Grid Search Results (3-Fold CV, `seed = 42`)

| `numIterations` | `maxDepth` | Macro-F1 | Accuracy |
| :---: | :---: | :---: | :---: |
| 50 | `unlimited` | 0.7428 | 0.8308 |
| 50 | 20 | 0.5847 | 0.7854 |
| 50 | 40 | 0.6819 | 0.8156 |
| 100 | `unlimited` | 0.7454 | 0.8324 |
| 100 | 20 | 0.5800 | 0.7839 |
| 100 | 40 | 0.6869 | 0.8179 |
| **200** | **`unlimited`** | **0.7496** | **0.8354** |
| 200 | 20 | 0.5766 | 0.7834 |
| 200 | 40 | 0.6866 | 0.8186 |

**Key Observations from Grid Search:**
1. **Impact of Tree Depth (`maxDepth`):** Restricting tree depth severely degrades performance on high-dimensional sparse TF-IDF text features (`Macro-F1` drops from `0.7496` at `unlimited` to `0.6866` at `maxDepth = 40` and `0.5766` at `maxDepth = 20`). Because informative token combinations in review text require deep decision paths to isolate minority sentiment cues, unpruned trees (`maxDepth = 0`) are essential.
2. **Impact of Ensemble Size (`numIterations`):** Increasing the number of trees consistently improves both Macro-F1 and Accuracy (`0.7428` -> `0.7454` -> `0.7496`) by reducing prediction variance, with `numIterations = 200` and `maxDepth = unlimited` achieving the best 3-fold CV Macro-F1 (**0.7496**).

#### Table 4.2b: Ablation Study on Class Imbalance and Hyperparameter Tuning

| Experiment | Configuration | Split | Macro-F1 | Accuracy | Recall (`NonPositive`) |
| :--- | :--- | :---: | :---: | :---: | :---: |
| `EXP-04` (Baseline RF) | `numIterations=100, maxDepth=unlimited` | 10-fold CV | 0.7479 | 0.8339 | 0.4899 |
| `EXP-04` (Baseline RF) | `numIterations=100, maxDepth=unlimited` | Holdout | 0.7557 | 0.8380 | 0.5049 |
| `EXP-05` (Tuned RF) | `numIterations=200, maxDepth=unlimited` | 10-fold CV | 0.7515 | **0.8364** | 0.4941 |
| `EXP-06` (RF + `ClassBalancer`) | `numIterations=100, maxDepth=unlimited, classBalancer=true` | Holdout | **0.7742** | 0.8270 | **0.6735** |

**Ablation Findings:**
* **Hyperparameter Tuning (`EXP-05`):** Scaling the ensemble from 100 to 200 unpruned trees yields a consistent gain in 10-fold CV (`Macro-F1` improves from `0.7479` to `0.7515`, `Accuracy` from `0.8339` to `0.8364`), though `NonPositive` recall remains bounded around `0.4941` due to the 3:1 majority-class skew in the training distribution.
* **Cost-Sensitive Instance Reweighting (`EXP-06`):** Applying Weka's `ClassBalancer` filter prior to tree induction substantially boosts minority-class detection, raising `NonPositive` recall by **+16.86 percentage points** (`0.5049` -> `0.6735`) and increasing overall `Macro-F1` to **0.7742** (+0.0185 over baseline Holdout), at the expected trade-off of a minor `1.10%` drop in overall accuracy (`0.8380` -> `0.8270`).

---

## 5. Error Analysis on Holdout Predictions (Random Forest)

On the 4,000-instance holdout split (`EXP-04`), Random Forest achieved **83.80% accuracy** (3,352 correct predictions and 648 errors), consisting of **505 False Positives** (actual `NonPositive` predicted as `Positive`) and **143 False Negatives** (actual `Positive` predicted as `NonPositive`). Inspecting misclassified instances in `test.arff` reveals four primary error patterns:

1. **Mixed-Sentiment and Concession Clauses (False Positives):**
   Reviews containing strong positive praise followed by a critical defect often mislead bag-of-words token counts. For example, instance `idx=27` (*"While it has a perfect, original size fit on my PSP-3001 (snaps into place wonderfully), battery life is underwhelming (maybe 50-60% of expected)..."*, `prob_positive = 0.9000`) and `idx=28` (a 159-word review praising the Gameboy Advance SP's nostalgia before stating *"so dark it was unplayable. I had to return the item"*, `prob_positive = 0.5600`) were predicted as `Positive` because positive descriptors outnumber the decisive negative conclusion.
2. **Out-of-Vocabulary (OOV) Slang, Typos, and Short Negatives (False Positives):**
   Because `StringToWordVector` retains the top 1,500 tokens with `minTermFreq = 5` and strips Rainbow stopwords, ultra-short or misspelled negative reviews lose discriminative signals. For example, `idx=8` (*"Story sucked..."*, 2 words, `prob_positive = 0.9098`) and `idx=18` (*"Laser reader wasnt compatable"*, misspelled *"compatible"*, `prob_positive = 0.8710`) defaulted to the majority `Positive` prior (`prob_positive > 0.87`).
3. **Sarcasm and Subtle Qualification (False Positives):**
   Indirect criticism without explicit negative keywords—such as `idx=5` (*"Not as good as I was expecting. I would only recommend to the die hard Sega fans."*, `prob_positive = 0.7700`)—triggers positive predictions due to the presence of the high-weight token *"recommend"*.
4. **Constructive Criticism and Negation in Positive Reviews (False Negatives):**
   Satisfied customers who highlight minor caveats or use negated negative phrases are occasionally misclassified as `NonPositive` near the 0.50 decision boundary. Examples include `idx=75` (*"I was very happy at the price and fast shipping... You will not be disappointed!!!"*, `prob_positive = 0.4600`), `idx=285` (*"Great and cheap and they work as intended... The only complain I have is that the railing is made of plastic..."*, `prob_positive = 0.4800`), and `idx=1` (a 4-star/positive Quest 2 case review noting *"WILL NOT fit anything larger than the branded Elite Strap"*, `prob_positive = 0.4600`).

#### Summary of Representative Holdout Misclassifications (`EXP-04`)

| Holdout Index | Actual Label | Predicted Label | P(Positive) | Excerpt from Review Text | Root Cause |
| :---: | :---: | :---: | :---: | :--- | :--- |
| `idx=27` | `NonPositive` | `Positive` | 0.9000 | *"While it has a perfect, original size fit... battery life is underwhelming... I do doubt the 1200mAh rating."* | Mixed sentiment; positive praise outweighs defect |
| `idx=8` | `NonPositive` | `Positive` | 0.9098 | *"Story sucked..."* | Ultra-short text (2 tokens); low-frequency slang pruned |
| `idx=18` | `NonPositive` | `Positive` | 0.8710 | *"Laser reader wasnt compatable"* | Typo (*"compatable"*) causes OOV token miss |
| `idx=5` | `NonPositive` | `Positive` | 0.7700 | *"Not as good as I was expecting. I would only recommend to the die hard Sega fans."* | Qualified praise; *"recommend"* biases toward `Positive` |
| `idx=75` | `Positive` | `NonPositive` | 0.4600 | *"I was very happy at the price... You will not be disappointed!!!"* | Negated negative (*"not ... disappointed"*) uncaptured by unigrams |
| `idx=285` | `Positive` | `NonPositive` | 0.4800 | *"Great and cheap and they work as intended. The only complain I have is..."* | Minor caveat (*"complain"*, *"break"*) in an overall positive review |

**Improvement Direction:** Incorporating **word n-grams (bigrams/trigrams)** in `StringToWordVector` to preserve local negation phrases (e.g., *"not disappointed"*, *"not fit"*) and applying **subword/character n-grams** or lemmatization would directly mitigate both negation misclassifications and spelling variants like *"compatable"*.