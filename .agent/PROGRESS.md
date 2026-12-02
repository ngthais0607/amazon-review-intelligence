# PROGRESS.md — Tiến độ thực tế

Chỉ ghi điều đã xảy ra và đã đo. Thêm mục mới **ở đầu** phần Nhật ký phiên. Việc cụ thể và trạng thái từng việc: `TASKS.md`.

## Ảnh chụp Task A lúc bàn giao (2026-12-01)

| Hạng mục | Giá trị | Cách đo |
| --- | --- | --- |
| Build | `mvn clean verify` qua | `bash scripts/verify.sh` → `VERIFY OK` |
| Test | 35 chạy, 0 lỗi, 0 lỗi runtime, 0 bỏ qua | tổng `target/surefire-reports/*.txt` |
| Jar | `target/datamining.jar` 29.762.468 byte | `ls -la` |
| Smoke test jar (thư mục có dấu cách) | `--help` 0; lệnh sai 1; thiếu `--test` 1; thiếu file 2; khóa config sai 1; `run`/`mine`/`profile` mã 3 | `verify.sh` |
| Hook harness | 19/19 ca đúng | `python scripts/test_guard.py` → `GUARD OK` |
| Môi trường | JDK 21, Maven 3.9.11 (wrapper trong `~/.m2`), Python 3.13, Windows 11; không phải git repo | |
| Module thật | `ari.data`, `ari.classify.j48`, `ari.classify.rf`, `ari.eval`, `ari.sequence`: **chưa có** | 5 file `META-INF/services` chỉ có comment |

## Kiểm chứng riêng của Người C — ZeroR (2026-12-01)

`bash scripts/verify.sh` báo `VERIFY OK`, tổng cộng 37 test qua. Lệnh:

```
java -cp target/datamining.jar ari.classify.j48.ZeroRBaseline fixtures/train.arff
```

EXP-01 trên 236 dòng fixture, 10-fold, seed 42 cho accuracy 73,31% và macro-F1 0,4230. Đây là số liệu fixture. Lần chạy trên dữ liệu thật sẽ theo quy trình đánh giá chung.

Chưa xác minh: chạy với Java 11 thật; `run`/`mine`/`profile` bằng module thật; kích thước model RF; `make_fixtures.py` tái tạo đúng fixture.

## Nhật ký phiên

### 2026-12-02 — Người C, tích hợp ARFF sau leakage audit

Đầu phiên kiểm tra `TaskC-An` khớp nhánh nhóm. Gộp `TaskB-Hann` tại `5c51b8c`, giữ nhật ký của cả B và C. Dùng quy tắc LF của `dev` trong `.gitattributes` để checksum của dữ liệu đã bàn giao khớp trên Windows.

Dùng ARFF bỏ title của B-9/B-10 trong `output/data/`: train 16.000 dòng, SHA-256 `e777459d8fa6c85bfb82b92e4533852177bac32105093733f2c61e82b8329690`; test 4.000 dòng, SHA-256 `fe3783dc79562d4391cdbc14df187d1b08d2b92759192f7f5ae8974f0f881ebf`. Tái tạo bằng `preprocess` từ hai file raw và đối chiếu từng byte sau khi chuẩn hóa CRLF sang LF. Rà cụm số sao viết bằng chữ ở đầu review, thấy 0 dòng train và 2 dòng test theo regex bao gồm dấu gạch nối và cả dạng số ít. Các bản ARFF có title được lưu riêng local trong `output/archive/b-before-title-fix-093265a6/`. Kết quả thí nghiệm dùng bản đó hết hiệu lực và không đưa vào báo cáo.

Kiểm thử bản gộp: `scripts/verify.sh` → `VERIFY OK` (85 test qua, 1 bỏ qua), `python scripts/test_guard.py` → `GUARD OK`. PR #3 đã đổi đích sang `dev`. EXP-02/03/06 còn chờ `Evaluator` của D.

### 2026-12-02 (tiếp 8) — Người B: B-11, đối chiếu `SEQUENCE_DESIGN.md` của E

Bản nháp đầu của E (mục 3.2: Legacy, Accessories ưu tiên trước platform, so chuỗi con ở mọi cấp) ngược bảng đã cài. Đo trên SEQ thật: theo nháp thì Legacy 45.2%, Accessories 22.9%, 29,468/44,375 review đổi nhóm. Người dùng hỏi lại E; E giữ bảng đã cài, gửi lại file với 3.2 khớp từng luật. Không đổi code, dữ liệu, checksum.

Cập nhật: `data/data_sources.md` (E xác nhận; Kinect vẫn chưa chốt; ghi chú fixture `Accessories` → Other đã được `PreprocessorTest` xác nhận), `docs/report/B_data.md` mục Hạn chế (bỏ dòng "chờ E xác nhận").

Sự cố git (người dùng đã xử lý): commit B-7 lúc đầu nằm trên nhánh `temp` thay vì `TaskB-Hann`; người dùng cherry-pick thành `456624b`. Commit `1b6c80f` bỏ `output/` khỏi `.gitignore` và commit dữ liệu, trái Tầng 3; đã báo người dùng, chưa thấy quyết định.

### 2026-12-02 (tiếp 7) — Người B: B-7 report + EDA, đóng B-8

Đã làm: `scripts/eda_charts.py` (matplotlib, đọc `output/data`, không đọc raw) sinh 4 hình vào `docs/report/figures/`: B1 rating + tỷ lệ nhãn toàn bộ/train/test, B2 độ dài review theo nhãn, B3 độ dài sequence SEQ, B4 `platform_group`. Màu theo bảng chuẩn dataviz (Positive `#257de0`, NonPositive `#f47230`). Đã mở xem từng hình; sửa nhãn trục "50"/">50" bị đè ở B3. Viết `docs/report/B_data.md` (nguồn, pipeline, chất lượng raw, audit cleaning, leakage, subset CLS/SEQ, tái lập + checksum, hạn chế). B-8: nhóm xác nhận E tạo `sequences.txt`; sửa `.agent/PLAN.md`.

Kiểm: số liệu trong report đối chiếu bằng Python (user đúng 5 review 1,618 = 32%; 4 platform lớn 93.8%, đã sửa từ 93.9% do cộng số đã làm tròn). Máy không có matplotlib: cài vào venv trong thư mục tạm của phiên (không đụng Python hệ thống).

Số liệu EDA: train `text_length` trung vị Positive 21 / NonPositive 37, p90 116 / 164; SEQ trung vị 6 review/user, p90 14, max 596, 31 user > 50.

### 2026-12-02 (tiếp 6) — Người B: B-9 leakage + B-10 lấy mẫu phân tầng

Phát hiện khi tick checklist Day 3: 2,076/16,000 dòng train bắt đầu bằng title tự sinh "One Star".."Five Stars", khớp nhãn 2,073/2,076. C đồng ý: CLS chỉ lấy text đã làm sạch.

Đã làm: `ReviewCleaner` làm sạch title và text riêng (`cleanText`); `Review.clsText` = text không title; luật chung EMPTY_TEXT giữ nguyên (SEQ không đổi). `Preprocessor`: lượt 1 đếm bản ghi đủ điều kiện CLS mỗi nhãn, `stratifiedQuota`, reservoir riêng mỗi nhãn; loại riêng khỏi CLS bản ghi text rỗng (có audit). `DataProfiler` đo token của text đã làm sạch (= `text_length`). Test: thay so khớp với fixture Python bằng cài lại độc lập + kiểm mỗi dòng là dòng fixture bỏ title; thêm test leakage, quota.

Kiểm thử: 80 test, 0 lỗi; `VERIFY OK`. Dữ liệu thật: CLS 14,902 Positive + 5,098 NonPositive, train 16,000 / test 4,000; loại 3,564 review chỉ có title; "N Stars" đầu dòng train 0, test 1 (người dùng tự gõ); chạy lại train/test/SEQ giống hệt; SEQ giống hệt bản trước. Checksum mới ở `data/data_sources.md`.

Bẫy gặp: biến `J="java -jar ..."` rồi gọi `$J` trong zsh không tách từ → mã 127 và tưởng đã chạy; gọi lệnh đầy đủ.

### 2026-12-02 (tiếp 5) — Người B: B-5, bảng `platform_group` của E

Đã làm: `PlatformMapper` theo quyết định của E (phụ kiện theo platform; Legacy > PlayStation/Nintendo/Xbox Systems theo hãng; Linux Games → PC; Mac → PC; VR → Other), thêm tầng luật `categories[2]` ưu tiên hơn `categories[1]`; thêm Online Game Services > PSN/Xbox Live/eShop theo nguyên tắc "platform cụ thể trước". Test bảng ánh xạ viết lại theo từng điểm E quyết; số kỳ vọng fixture tính lại bằng Python (Nintendo 49, Legacy 0).

Kiểm trên dữ liệu thật trước khi sửa: không sản phẩm nào có đường dẫn danh mục nhắc hai họ platform; `Video Games Accessories` không có danh mục con; VR chỉ có Standalone Hardware.

Kiểm thử: `verify.sh` → `VERIFY OK`, 76 test, 0 lỗi. `preprocess` thật: phân bố SEQ Nintendo 12,226 · PlayStation 12,055 · PC 9,405 · Xbox 7,931 · Other 2,000 · Legacy 734 · Accessories 24, khớp chính xác phép tính Python độc lập; user, review, thứ tự giữ nguyên; `train.arff`/`test.arff` giữ checksum; checksum `seq_reviews.jsonl` mới ghi ở `data/data_sources.md`.

### 2026-12-02 (tiếp 4) — Người B: B-6, sinh dữ liệu thật

`java -Xmx512m -jar target/datamining.jar profile|preprocess` trên `data/raw/` → `output/data/` (6 file: `data_profile.json`, `train.arff`, `test.arff`, `cls_manifest.json`, `seq_reviews.jsonl`, `seq_manifest.json`), cả hai mã 0. SHA-256 của `train.arff` trùng lần chạy trong thư mục tạm → tái tạo được. Checksum ghi trong `data/data_sources.md`. `git status` không thấy `output/` (đã ignore).

Phát hiện: `.agent/PLAN.md` ghi B giao `sequences.txt`/`token_map.csv`, còn `docs/CONTRACTS.md` ghi E tạo (B-8, chờ nhóm).

### 2026-12-02 (tiếp 3) — Người B: B-4, `DataPipeline.preprocess`

Đã làm:
- `ari.data.ReviewCleaner`: luật cleaning chung (trường bắt buộc → timestamp → text rỗng → trùng khóa), đếm theo lý do; làm sạch `review_text` (bỏ `<br>`, giải mã entity HTML, gộp khoảng trắng; giống `make_fixtures.py` khi không có HTML).
- `ari.data.PlatformMapper`: `parent_asin` → `platform_group` theo bảng **đề xuất** (chờ E).
- `ari.data.Preprocessor`: lượt 1 đếm review sạch mỗi user; chọn `seqUsers` user tất định theo seed; lượt 2 reservoir sampling CLS + gom SEQ; tách train/test phân tầng; ARFF qua `ArffSaver`; `seq_reviews.jsonl` sắp theo user, thời gian; 2 manifest có audit. Kiểm config `data.*` (sai → mã 1).
- `LongIntCounter` thêm `get`, `keysWithCountAtLeast`.
- Docs: `CONTRACTS.md` (ghi rõ manifest, cleaning, SEQ), `data/data_sources.md` (kết quả thật), `REQUIREMENTS.md` (R7, R8).

Lỗi tìm thấy khi chạy thật và đã sửa: `seq_reviews.jsonl` có dấu cách đầu dòng từ dòng 2 (Jackson chèn root separator); test cũ không bắt được vì `readTree` bỏ qua khoảng trắng. Đã thêm kiểm tra mỗi dòng bắt đầu bằng `{"user_id":`.

Kiểm thử: `mvn -B -q test` → 76 test, 0 lỗi, 0 bỏ qua; train + test xuất ra khớp từng dòng với `fixtures/train.arff` + `test.arff` của Python; `bash scripts/verify.sh` → `VERIFY OK`. Jar trên dữ liệu thật, `-Xmx512m`: 60.4 s, RSS 741 MB; 4,570,962 bản ghi sạch (loại 53,653 trùng); CLS 16,000/4,000; SEQ 5,000 user, 44,375 review; chạy lại `train.arff` giống hệt; `ArffData.load` nạp được cả hai ARFF.

Việc tiếp theo: B-5 (chốt `platform_group` với E), B-6 (gửi ARFF thật cho C, D).

### 2026-12-02 (tiếp 2) — Người B: B-3, `DataPipeline.profile`

Đã làm:
- `ari.data.AmazonDataPipeline` (cài đặt `DataPipeline`), đăng ký trong `META-INF/services/ari.core.DataPipeline`. `profile` = `JsonlReader` → `DataProfiler` → `<out>/data/data_profile.json`; dòng lỗi ghi vào `run.log`. `preprocess` ném mã 3 "not implemented yet".
- `ari.data.DataProfiler`: thiếu/sai kiểu theo trường, rating/nhãn, token title+text (min/max/mean/p50/p90/p99), timestamp (min/max/ngoài 1996–2023/theo năm), phân bố review mỗi user, user có ≥ `seqMinReviewsPerUser` review, trùng `user_id+parent_asin+timestamp`.
- `ari.data.LongIntCounter`: bảng đếm `long→int` bằng mảng nguyên thủy, khóa là hash 64-bit, để đếm hàng triệu user mà không giữ `String`.
- Xóa `CliTest.missingModuleIsRuntimeError` (ngoại lệ được phép); thay bằng test CLI `profile` mã 0.
- Schema `data_profile.json` ghi vào `docs/CONTRACTS.md`; số liệu thật ghi vào `data/data_sources.md`.

Kiểm thử: `mvn -B -q test` → 60 test, 0 lỗi, 0 bỏ qua (số kỳ vọng trên fixture tính độc lập bằng Python); `bash scripts/verify.sh` → `VERIFY OK`, `profile` mã 0. Jar trên `data/raw/Video_Games.jsonl.gz`: 4,624,615 dòng, 0 hỏng, 21.4 s, RSS tối đa 436 MB; với `-Xmx256m` vẫn chạy, kết quả giống hệt (trừ `created`).

Phát hiện: fixture có 3 bản ghi trùng khóa (không phải 1), vì 2 dòng text rỗng chép từ review khác. Dữ liệu thật có 53,653 bản ghi trùng khóa.

Việc tiếp theo: B-4 (`preprocess`).

### 2026-12-02 (tiếp) — Người B: Phase 2, `JsonlReader`

Đã làm:
- `src/main/java/ari/data/JsonlReader.java`: đọc từng dòng (BufferedReader 64 KB + Jackson), nhận dạng gzip bằng 2 byte `1F 8B` (không theo đuôi file), giải nén trên stream. Bộ đếm `totalLines`, `validJsonRecords`, `malformedRecords`, `emptyLines`, `invalidRecords` (JSON hợp lệ nhưng không phải object); luôn có tổng = totalLines. Log dòng lỗi qua `Consumer<String>`: chỉ ghi số dòng, cột, loại lỗi (cắt trước dấu nháy để không lộ nội dung), tối đa 100 dòng rồi một dòng tổng. Lỗi mức file (không có, thư mục, không có quyền, I/O, gzip hỏng/cụt) → `AppException` mã 2.
- `src/test/java/ari/data/JsonlReaderTest.java`: 17 test.
- Phát hiện: 5 bản ghi lỗi của `reviews_300.jsonl` là lỗi cleaning, **không** phải JSON hỏng; reader đọc fixture ra 300/300 object. Test JSON hỏng dùng file tạm.

Kiểm thử: `mvn -B -q test -Dtest=JsonlReaderTest` → 17 chạy, 0 lỗi, 0 bỏ qua; `bash scripts/verify.sh` → `VERIFY OK`, tổng 52 test; `python3 scripts/test_guard.py` → `GUARD OK`.

Không đổi: `ari.core`, `docs/CONTRACTS.md`, `META-INF/services`, `pom.xml`.

Việc tiếp theo: B-3 (`DataPipeline.profile` dùng `JsonlReader`).

### 2026-12-01 — Nhánh chung TaskC-An

Gộp C-01, C-02 và C-03 lên nhánh `TaskC-An` từ `upstream/main`, cùng commit nền với `TaskA-Thai`. Nhánh này là điểm xuất phát cho các feature tiếp theo của C.

`bash scripts/verify.sh` báo `VERIFY OK` với 41 test, 0 lỗi và 0 bỏ qua. `python scripts/test_guard.py` báo `GUARD OK` với 19 ca. ZeroR chạy 10-fold trên 236 dòng fixture, accuracy 73,31% và macro-F1 0,4230. Jar chạy `train` và `predict` với J48, tạo `DECISIONTREE` và 59 dòng dự đoán. C-04 chờ dữ liệu thật của B và `Evaluator` của D.

### 2026-12-01 — Người C, J48 và DECISIONTREE

C-03 đăng ký `J48Classifier` qua ServiceLoader, dùng lại pipeline của C-01 và lưu toàn bộ `FilteredClassifier` bằng Weka. Phương pháp nằm trong `docs/J48_METHOD.md`.

`bash scripts/verify.sh` báo `VERIFY OK`, 39 test qua trên nhánh J48. `J48ClassifierTest` đối chiếu 59/59 nhãn và xác suất trước/sau khi nạp. Hai lệnh CLI `train --model j48` và `predict` chạy thành công trên fixture, ghi `DECISIONTREE` và 59 dòng dự đoán. Nhánh J48 dựa trên nhánh pipeline C-01.

Thí nghiệm trên dữ liệu thật còn chờ B và D.

### 2026-12-01 — Người C, pipeline text → feature

Đối chiếu đầu phiên ở `ee39bb1`: `scripts/verify.sh` và `scripts/test_guard.py` chạy qua. Fixture, giao diện và cấu hình khớp contract. Bản này đã là repo Git.

C-01 đăng ký `TextPipelineFactory` qua ServiceLoader. Weka học từ vựng TF-IDF từ phần train, xếp hạng bằng InfoGain và tùy cấu hình có thể cân bằng trọng số lớp. `bash scripts/verify.sh` báo `VERIFY OK`, 37 test qua. Test fixture kiểm tra từ vựng chỉ học từ train, ngưỡng thuộc tính và nhánh bật `ClassBalancer`.

### 2026-12-01 (tiếp) — Gom tài liệu về `.agent/`, sửa lỗi A-12

Đã làm:
- Gom toàn bộ tài liệu agent về `.agent/` (D-013); `AGENTS.md` ở gốc chỉ còn là con trỏ; cập nhật `status.py`, rules, 3 subagent, `CLAUDE.md`.
- Sửa A-12: thêm `Cli.applyMineOverrides`, gọi trước `log.start`; bỏ khối ghi đè trong `mine()`. Thêm test `mineWritesEffectiveOverridesToConfigUsed`.
- Các file trong `.claude/` được sửa bằng script Bash (không qua Edit/Write) nên không bật hộp hỏi của hook; làm có chủ đích theo yêu cầu gom thư mục.

Kiểm thử: `bash scripts/verify.sh` → `VERIFY OK`; 35 test, 0 lỗi, 0 lỗi runtime, 0 bỏ qua; `python scripts/test_guard.py` → `GUARD OK`; jar 29.762.468 byte.

Việc tiếp theo: xem `HANDOFF.md`.

### 2026-12-01 — Kiểm tra Task A, dựng harness, dựng hệ thống bàn giao

Đã làm:
- Rà soát toàn bộ Task A so với `CLAUDE.md` và `docs/REQUIREMENTS.md`: khung hoàn chỉnh, phát hiện một lỗi (A-12, ghi ở `TASKS.md`).
- Tạo `.claude/rules/agent-workflow.md` (3 tầng), `.claude/hooks/guard.py`, `.claude/hooks/status.py`, `.claude/settings.json`, `scripts/verify.sh`, `scripts/test_guard.py`.
- Tạo 3 subagent trong `.claude/agents/` (`ari-dev`, `ari-reviewer`, `ari-verifier`); chưa chạy thử từng subagent.
- `status.py` đổi sang in `.agent/HANDOFF.md` (đã chạy tay, in đúng); Tầng 1 của rules chỉ còn trỏ tới `.agent/`; `CLAUDE.md` có dòng trỏ tới `.agent/AGENTS.md`.
- Rà link trong các file `.md`: chỉ còn một link gãy có sẵn (`docs/SEQUENCE_DESIGN.md` trong `docs/CONTRACTS.md`), ghi ở `HANDOFF.md`.
- Tạo hệ thống bàn giao: `.agent/AGENTS.md`, `.agent/README.md`, `.agent/{ARCHITECTURE,PLAN,DECISIONS}.md`, `.agent/{TASKS,PROGRESS,HANDOFF}.md`.

Kiểm thử: `bash scripts/verify.sh` → `VERIFY OK`; `python scripts/test_guard.py` → `GUARD OK`.

Không đổi: code trong `src/`, `pom.xml`, `config/`, contract. 

Việc tiếp theo: xem `HANDOFF.md`.

### 2026-12-02 — Người B (nhánh TaskB-Hann), máy macOS

Phase 1 Task B: tải Video_Games (review 814,206,092 byte, 4,624,615 dòng; meta 103,096,082 byte, 137,269 dòng; `gzip -t` qua), đo schema, timestamp là epoch millisecond; ghi `data/data_sources.md` (đề xuất `platform_group` chờ E chốt).

Harness: `guard.py` đọc vai trò từ `ARI_ROLE` (mặc định A, hành vi cũ giữ nguyên); máy B đặt `ARI_ROLE=B` và `python3` trong `.claude/settings.local.json` (không commit). `scripts/test_guard.py` thêm 6 ca theo vai trò.

Kiểm thử: `python3 scripts/test_guard.py` → `GUARD OK` (25 ca); `mvn -B clean verify` với Maven 3.10.2 + JDK 27 (Homebrew) → 35 test, 0 lỗi, `BUILD SUCCESS`, jar chạy `--help`.

Việc tiếp theo: Phase 2 Task B — tạo `ari.data`, đọc streaming JSONL.gz bằng Jackson.
