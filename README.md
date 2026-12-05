# Amazon Review Intelligence

Phân loại sentiment review Amazon (Video_Games) bằng J48 và Random Forest, và khai phá sequential pattern bằng PrefixSpan tự cài. Java 11, Maven, Weka 3.8.6, Jackson.

## Build

```
mvn clean package
```

Kết quả: `target/datamining.jar` (fat jar, chạy không cần Maven). `mvn test` chạy riêng phần test. `bash scripts/verify.sh` làm một lượt: build, toàn bộ test, rồi chạy thử jar trong thư mục có dấu cách (tự tìm Maven wrapper trong `~/.m2` nếu `mvn` không có trên PATH; trên Windows gọi bằng Git Bash).

## Chạy

Lệnh cho người chấm:

```
java -jar datamining.jar run --train <train.arff> --test <test.arff>
```

Lệnh này train cả J48 và Random Forest, đánh giá trên file test, in bảng so sánh và ghi `output/models/DECISIONTREE`, `output/models/RANDOMFOREST`. Với `train.arff`/`test.arff` 20.000 review đi kèm, lệnh chạy khoảng 5 phút và đủ với heap 1 GB (đã thử `-Xmx1g`); máy ít RAM có thể đặt `java -Xmx1g -jar datamining.jar ...`.

Các lệnh khác (`java -jar datamining.jar --help` để xem chi tiết):

| Lệnh | Việc |
| --- | --- |
| `profile --raw <reviews.jsonl>` | Thống kê file raw |
| `preprocess --raw <reviews.jsonl> --meta <meta.jsonl>` | Lọc, làm sạch, xuất subset CLS/SEQ và ARFF |
| `train --model j48\|rf --train <arff>` | Train một model |
| `evaluate --train <arff> [--test <arff>] [--model j48\|rf\|all] [--folds k] [--exp EXP-02]` | k-fold CV, cộng holdout nếu có `--test` |
| `predict --model <file> --test <arff> [--kind j48\|rf]` | Nạp model đã lưu và dự đoán (`--kind` khi tên file model không phải `DECISIONTREE`/`RANDOMFOREST`) |
| `mine --sequences <sequences.txt> [--token-map <token_map.csv>] [--min-support r] [--max-length n]` | PrefixSpan |

Tùy chọn chung: `--config <file>` (mặc định `./config/config.json` nếu có), `--out <dir>` (mặc định `./output`), `--seed <n>`, `--set khóa=giá trị`.

Đường dẫn tương đối được tính theo thư mục đang đứng khi gọi lệnh, không theo vị trí file jar.

Mã thoát: 0 thành công, 1 sai tham số, 2 thiếu file hoặc sai schema, 3 lỗi khi chạy.

## Tái tạo dữ liệu từ raw

1. Tải `Video_Games.jsonl.gz` và `meta_Video_Games.jsonl.gz` của Amazon Reviews 2023 vào `data/raw/` (URL và lệnh tải trong `data/data_sources.md`). Không cần giải nén: pipeline đọc thẳng file `.gz`.
2. `java -Xmx512m -jar datamining.jar preprocess --raw data/raw/Video_Games.jsonl.gz --meta data/raw/meta_Video_Games.jsonl.gz --seed 42`

Kết quả nằm ở `output/data/` và phải trùng checksum ghi trong `data/data_sources.md`. Seed và điều kiện lọc của từng subset nằm trong manifest đi kèm (`cls_manifest.json`, `seq_manifest.json`). File raw không nằm trong repo và gói nộp.

## Đóng gói bài nộp

```
python scripts/package.py --name "<MSSV1_MSSV2_..._Ten>" --report <report.pdf>
```

Tạo `dist/<name>/` và `dist/<name>.zip`: `report.pdf` và `code/` (jar, mã nguồn, fixtures, `config/config.json`, `train.arff`/`test.arff`, `seq_reviews.jsonl`, manifest, `sequences.txt`/`token_map.csv` của E ở `output/data/`, `PACKAGE_MANIFEST.txt` ghi byte và SHA-256 từng file). Không có file raw. Cần build jar trước (`mvn clean package`). Script kiểm: jar biên dịch cho Java 11, checksum dữ liệu khớp `data/data_sources.md`. `--models <thư mục>` kèm model đã train; `--strict` báo lỗi nếu thiếu `report.pdf` hoặc file sequence (dùng khi đóng gói nộp thật).

## Cấu trúc

```
config/config.json        cấu hình mặc định
data/data_sources.md      nguồn dữ liệu, schema, checksum file đã xử lý
docs/CONTRACTS.md         format file trao đổi, interface, quy ước đăng ký module
docs/REQUIREMENTS.md      giả định và requirement matrix
docs/report/              phần report của từng người (A_architecture, B_data, C_classification, ...)
fixtures/                 dữ liệu giả để code và test (xem fixtures/README.md)
output/data/              train.arff, test.arff, seq_reviews.jsonl, manifest (B sinh từ raw)
                          sequences.txt, token_map.csv (E dựng bằng ari.sequence.SequenceBuilder)
scripts/verify.sh         build + test + chạy thử jar
scripts/package.py        đóng gói ZIP nộp bài
scripts/make_fixtures.py  sinh lại fixtures
src/main/java/ari/        cli, config, io, core (A); data (B); classify.j48 (C);
                          classify.rf, eval (D); sequence (E)
```
## Sequential Pattern Mining (Task E)

Module Sequential Pattern Mining sử dụng thuật toán PrefixSpan tự cài đặt để khai thác các mẫu tuần tự từ lịch sử đánh giá của người dùng Amazon Video Games.

### Build project

```bash
mvn clean package
```

### Step 1 – Build user sequences

Input: `output/data/seq_reviews.jsonl` (được cung cấp bởi Task B).

```bash
java -cp target/datamining.jar ari.sequence.SequenceBuilder output/data/seq_reviews.jsonl output/data 3 50
```

Generated files:

- `output/data/sequences.txt`
- `output/data/token_map.csv`

### Step 2 – SEQ-01: Default PrefixSpan experiment

```bash
java -jar target/datamining.jar mine --sequences output/data/sequences.txt --min-support 0.10 --max-length 3
```

Default configuration:

- Minimum support: 10%.
- Maximum pattern length: 3.

### Step 3 – SEQ-02: Parameter sweep

```bash
java -cp target/datamining.jar ari.sequence.SequenceExperiments output/data/sequences.txt output/sequence/sweep_results.csv
```

The experiment evaluates 12 configurations:

- Minimum support: 5%, 10%, 15%, 20%.
- Maximum pattern length: 2, 3, 4.

### Step 4 – SEQ-03: Shuffle baseline

```bash
java -cp target/datamining.jar ari.sequence.ShuffleBaseline output/data/sequences.txt output/data/token_map.csv output/sequence/shuffle_baseline.csv 500 3 10 42
```

Configuration for the 5,000-user dataset:

- Absolute minimum support: 500.
- Maximum pattern length: 3.
- Shuffle repetitions: 10.
- Random seed: 42.

Run this step after the `mine` command to populate the final `shuffle_ratio` column in `patterns.csv`.

For datasets with a different number of users, adjust the absolute minimum support accordingly.

### Expected Results

| Metric | Value |
|---|---:|
| User sequences | 5,000 |
| Review events | 42,580 |
| Token vocabulary | 14 |
| Frequent patterns | 62 |
| Parameter sweep configurations | 12 |
| Maximum shuffle ratio | 1.035029 |

### Output Files

| File | Description |
|---|---|
| `output/data/sequences.txt` | Encoded chronological user sequences |
| `output/data/token_map.csv` | Token ID mapping |
| `output/sequence/patterns.csv` | Frequent patterns with shuffle ratios |
| `output/sequence/sweep_results.csv` | Parameter sensitivity results |
| `output/sequence/shuffle_baseline.csv` | Detailed shuffled baseline results |

### Testing

```bash
mvn clean test
```

Task E adds 23 unit tests covering PrefixSpan, sequence construction and shuffle baseline.

The observed full regression result is 109 tests, 0 failures, 0 errors and 1 skipped test.

### Documentation

- [Sequential Pattern Mining Design](docs/SEQUENCE_DESIGN.md)
- [Task E Experiment Report](docs/report/E_sequence_mining.md)
