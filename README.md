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
