# Contracts — Amazon Review Intelligence

Chốt sáng Day 1. Không ai tự đổi; muốn đổi phải báo cả nhóm và sửa file này trong cùng PR.

## Thành viên và module

| Người | Vai trò | Interface phải cài (package `ari.core`) | File service đăng ký |
| --- | --- | --- | --- |
| A | Khung, CLI, đóng gói | — (sở hữu `ari.cli`, `ari.config`, `ari.io`) | — |
| B | Dữ liệu | `DataPipeline` | `META-INF/services/ari.core.DataPipeline` |
| C | J48 + pipeline text → feature | `PipelineFactory`, `ReviewClassifier` với `kind() == J48` | `ari.core.PipelineFactory`, `ari.core.ReviewClassifier` |
| D | Random Forest + Evaluation | `ReviewClassifier` với `kind() == RANDOM_FOREST`, `Evaluator` | `ari.core.ReviewClassifier`, `ari.core.Evaluator` |
| E | Sequence Mining | `SequenceMiner` | `ari.core.SequenceMiner` |

## Đăng ký module

Mỗi người đặt code trong package riêng (`ari.data`, `ari.classify.j48`, `ari.classify.rf`, `ari.eval`, `ari.sequence`) và thêm **một dòng** tên lớp đầy đủ vào file tương ứng trong `src/main/resources/META-INF/services/`. CLI tìm cài đặt qua `ServiceLoader`, nên không ai phải sửa code của A khi gộp. Lớp cài đặt phải có constructor không tham số.

Ví dụ `src/main/resources/META-INF/services/ari.core.ReviewClassifier` sau khi C và D gộp:

```
ari.classify.j48.J48Classifier
ari.classify.rf.RandomForestClassifier
```

Thiếu cài đặt thì CLI báo `No <Interface> implementation yet (owner: member X)` và thoát mã 3.

## File ARFF (B → C, D)

```
@attribute review_text string
@attribute verified_purchase {true,false}
@attribute text_length numeric
@attribute label {Positive,NonPositive}
```

- Đúng tên, đúng thứ tự, `label` đặt cuối. Xuất bằng `ArffSaver`, không tự nối chuỗi.
- `review_text` = **chỉ trường `text`** đã làm sạch, **không có title**; giữ nguyên hoa/thường (filter của Weka lowercase). Đổi ngày 2026-12-02 sau leakage audit với C: title tự sinh kiểu "Five Stars"/"One Star" lộ rating (13% bản ghi train, khớp nhãn 2,073/2,076). Review chỉ có title (text rỗng) bị loại khỏi CLS.
- `fixtures/train.arff`/`test.arff` (A sinh) vẫn ghép title + text; chỉ dùng để test schema và pipeline, không phản ánh định nghĩa mới.
- `text_length` = số token (tách theo khoảng trắng).
- CLI kiểm schema khi nạp (`ari.io.ArffData`); sai schema là mã thoát 2.
- Vị trí khi chạy `preprocess`: `<out>/data/train.arff`, `<out>/data/test.arff`, `<out>/data/cls_manifest.json`.

## Nhãn (dùng chung cho B, C, D, E)

- `Positive` nếu rating ≥ 4; `NonPositive` nếu rating ≤ 3 (3 sao vào NonPositive).
- Sequence: `POS` nếu rating ≥ 4, `NEG` nếu ≤ 3.

## Subset SEQ (B → E)

`<out>/data/seq_reviews.jsonl`, mỗi dòng một review:

```json
{"user_id": "...", "parent_asin": "...", "timestamp": 1690000000000, "rating": 5.0, "platform_group": "PlayStation"}
```

`platform_group` ∈ {PlayStation, Xbox, Nintendo, PC, Legacy, Accessories, Other}; E chốt bảng ánh xạ cuối cùng trong `docs/SEQUENCE_DESIGN.md`. Kèm `<out>/data/seq_manifest.json`.

- Mỗi dòng đúng một object, khóa theo thứ tự trên; file sắp theo `user_id` rồi `timestamp` (cùng timestamp thì theo `parent_asin`). Mỗi user có ≥ `data.seqMinReviewsPerUser` review sạch.
- Chưa cắt theo `sequence.maxEvents`/`minEvents`: việc đó thuộc sequence builder của E.
- `platform_group` theo bảng E chốt ngày 2026-12-02, ghi ở `data/data_sources.md` mục "platform_group (E chốt)" và `docs/SEQUENCE_DESIGN.md`, cài ở `ari.data.PlatformMapper`; `seq_manifest.json` ghi `platform_mapping` để biết bảng nào đã dùng.

## sequences.txt và token_map.csv (E tạo)

- `sequences.txt`: mỗi dòng một user, token số nguyên cách nhau bằng dấu cách, theo thứ tự thời gian. Dòng bắt đầu bằng `#` bị bỏ qua.
- `token_map.csv`: header `id,token`, ví dụ `1,PlayStation:POS`. Nếu nằm cạnh `sequences.txt`, lệnh `mine` tự đọc để in tên token.
- Vị trí: `output/data/sequences.txt`, `output/data/token_map.csv`, cạnh `seq_reviews.jsonl`. Dựng bằng lớp `main` riêng của E (không phải lệnh CLI): `java -cp target/datamining.jar ari.sequence.SequenceBuilder output/data/seq_reviews.jsonl output/data 3 50` (hai số cuối là `sequence.minEvents`, `sequence.maxEvents` của `config/config.json`, truyền tay). Bảng 14 token cố định trong code, chi tiết ở `docs/SEQUENCE_DESIGN.md`.
- Cột `shuffle_ratio` của `patterns.csv`: lệnh `mine` để trống (`Pattern` không có trường này). Lớp `ari.sequence.ShuffleBaseline` của E (SEQ-03) đào lại pattern với support tuyệt đối truyền vào, rồi ghi đè `patterns.csv` cạnh file kết quả của nó, có điền `shuffle_ratio`. Vì vậy chạy `mine` **trước**, `ShuffleBaseline` **sau**; lệnh ở `docs/SEQUENCE_DESIGN.md`.

## Manifest (B)

```json
{"subset": "CLS", "seed": 42, "source": "Video_Games.jsonl", "filters": ["..."], "records_before": 0, "records_after": 0, "created": "ISO-8601"}
```

- `records_before`: số dòng không rỗng của file raw. `records_after`: số bản ghi của subset (CLS: train + test; SEQ: số dòng `seq_reviews.jsonl`).
- `filters`: mỗi bước lọc kèm số bản ghi bị loại hoặc giữ lại (audit). Cleaning chung cho hai subset, theo thứ tự, mỗi bản ghi chỉ tính vào lý do đầu tiên: JSON hỏng → thiếu/sai `rating` ∈ [1,5], `user_id`, `parent_asin`, `timestamp`, `verified_purchase` → timestamp ngoài [1996-01-01, 2024-01-01) UTC → title + text rỗng sau làm sạch → trùng `user_id + parent_asin + timestamp` (giữ bản đầu).
- Khóa thêm (chỉ để đọc, không module nào phụ thuộc): CLS có `train_records`, `test_records`, `label_counts`; SEQ có `users`, `metadata_source`, `metadata_products`, `platform_mapping`, `platform_group_counts`.
- Làm sạch `review_text`: bỏ thẻ `<br>`, giải mã entity HTML (`&#34;`, `&quot;`, `&amp;`...), gộp khoảng trắng. CLS lấy mẫu **phân tầng theo nhãn** `data.clsSize` bản ghi sạch có text khác rỗng (hạn mức mỗi nhãn = tỷ lệ nhãn thật, reservoir riêng mỗi nhãn), tách train/test phân tầng theo nhãn với `data.testRatio`. Cùng `seed` và cùng file raw cho ra file giống hệt từng byte.

## data_profile.json (B, lệnh `profile`)

`<out>/data/data_profile.json`, lượt đọc streaming đầu tiên trên file raw (`.jsonl` hoặc `.jsonl.gz`, nhận dạng gzip bằng magic bytes). Chỉ để EDA và report; không module nào khác đọc file này.

| Khóa | Nội dung |
| --- | --- |
| `source`, `created` | Tên file raw (không có đường dẫn), thời điểm ISO-8601 |
| `read` | `totalLines`, `validJsonRecords`, `malformedRecords` (JSON hỏng, bỏ qua), `emptyLines`, `invalidRecords` (JSON hợp lệ nhưng không phải object). Tổng bốn khóa sau = `totalLines` |
| `records` | Số object được thống kê (= `read.validJsonRecords`) |
| `fields.<tên>` | `expectedType`, `present`, `missing` (thiếu hoặc null), `wrongType` cho 10 trường review |
| `rating` | `distribution` (giá trị trong [1,5] → số bản ghi), `invalid` |
| `label` | `Positive`, `NonPositive` theo mục "Nhãn" |
| `reviewTextTokens` | Số token của `text` đã làm sạch (không title), cùng định nghĩa `text_length`: `min`, `max`, `mean`, `p50`, `p90`, `p99`; `emptyTitleAndText` đếm bản ghi rỗng cả title lẫn text |
| `timestamp` | `min`, `max`, `minIso`, `maxIso`, `outOfRange1996to2023`, `byYear` |
| `users` | `distinct`, `maxReviewsPerUser`, `reviewsPerUser` (1..50 và `>50`), `withAtLeastMinReviews` (`minReviews` = `data.seqMinReviewsPerUser`, `users`, `reviews`). Đếm qua hash 64-bit của `user_id` |
| `duplicates` | `records`: số bản ghi trùng khóa `user_id + parent_asin + timestamp` với một bản ghi trước đó |

Dòng JSON hỏng được ghi vào `<out>/logs/run.log` (số dòng, cột, loại lỗi; không ghi nội dung review). Lỗi mức file (không có, không có quyền, gzip hỏng/cụt) → mã 2.

## Config (A → tất cả)

`config/config.json`, đọc bằng `ari.config.ConfigLoader` thành `ari.config.AppConfig`. Thêm khóa mới thì thêm field vào `AppConfig` **và** `config/config.json` (test `projectConfigMatchesDefaults` bắt hai nơi lệch nhau). Ghi đè từ dòng lệnh: `--set j48.minNumObj=10`, `--seed 7`.

## Output (C, D, E → A)

| File | Ai ghi | Nội dung |
| --- | --- | --- |
| `output/models/DECISIONTREE` | CLI, qua `ReviewClassifier.save` của C | FilteredClassifier chứa J48 |
| `output/models/RANDOMFOREST` | CLI, qua `ReviewClassifier.save` của D | FilteredClassifier chứa Random Forest |
| `output/classification/metrics.csv` | CLI (`ResultFiles`), từ `EvalResult` của D | Nối thêm; cột cố định ở dưới |
| `output/classification/predictions.csv` | CLI | `model,index,actual,predicted,prob_positive` |
| `output/sequence/patterns.csv` | CLI, từ `Pattern` của E; `ShuffleBaseline` của E ghi đè để điền `shuffle_ratio` | `pattern,length,support_abs,support_rel,shuffle_ratio` |
| `output/sequence/shuffle_baseline.csv` | `ari.sequence.ShuffleBaseline` (E, SEQ-03) | `pattern,length,support_abs,support_rel,mean_shuffled_support,shuffle_ratio` |
| `output/sequence/sweep_results.csv` | `ari.sequence.SequenceExperiments` (E, SEQ-02) | `experiment_id,users,min_support_rel,min_support_abs,max_length,total_patterns,length_1,length_2,length_3,length_4,execution_ms` (ghi đè mỗi lần chạy) |
| `output/logs/run.log` | CLI | Lệnh, môi trường (Java, Weka, CPU, heap), mã thoát |
| `output/logs/config.used.json` | CLI | Cấu hình thực dùng của lần chạy gần nhất |

Cột của `metrics.csv`:

```
timestamp,experiment_id,model,split,folds,seed,macro_f1,accuracy,weighted_f1,kappa,roc_auc,
precision_Positive,recall_Positive,f1_Positive,precision_NonPositive,recall_NonPositive,f1_NonPositive,
train_ms,predict_ms,model_bytes,confusion
```

D điền `EvalResult.metrics` bằng đúng các tên này (hằng số trong `EvalResult` và `EvalResult.perClass(...)`). Confusion matrix theo thứ tự lớp {Positive, NonPositive}: hàng là nhãn thật, cột là nhãn dự đoán; ghi thành `a b|c d` (hàng Positive rồi hàng NonPositive).

Nghĩa của các cột đo thời gian và dung lượng, theo `split` (mô tả đúng code hiện có: `ari.cli.Cli` và `ari.eval.WekaEvaluator`):

| Cột | `split = cv` (lệnh `evaluate`) | `split = holdout` (lệnh `run`, `evaluate --test`) |
| --- | --- | --- |
| `train_ms` | **Tổng** thời gian fit qua tất cả `folds` fold (Evaluator đo) | Một lần fit trên toàn bộ train (CLI đo) |
| `predict_ms` | **Tổng** thời gian dự đoán qua tất cả fold | **Trung bình** của 3 lần dự đoán toàn bộ test, có thể là số lẻ |
| `model_bytes` | Trống (không lưu model) | Dung lượng file model với `run`; trống với `evaluate` (không lưu model) |

Hệ quả khi viết report: không so `train_ms` của dòng CV với dòng holdout. Muốn thời gian fit một model trên CV thì chia `train_ms` cho `folds`. Lấy dung lượng model từ dòng `run` hoặc từ thông báo của lệnh `train`.

## Mã thoát

| Mã | Ý nghĩa |
| --- | --- |
| 0 | Thành công |
| 1 | Sai tham số dòng lệnh hoặc khóa cấu hình |
| 2 | Thiếu file hoặc sai schema |
| 3 | Lỗi khi chạy, kể cả module chưa cài |

Module ném `ari.AppException` với mã phù hợp; exception khác được CLI đổi thành mã 3. Thông báo in ra console bằng tiếng Anh không dấu (console Windows không hiển thị đúng tiếng Việt).

## Fixture (A → tất cả)

Xem `fixtures/README.md`. Sinh lại bằng `python scripts/make_fixtures.py` (tất định, seed 42).
