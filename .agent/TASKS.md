# TASKS.md — Danh sách công việc

Trạng thái hợp lệ: `Xong (đã xác minh)`, `Đã viết, chưa xác minh`, `Đang làm`, `Chưa làm`, `Bị chặn`. Chỉ ghi `Xong` khi có bằng chứng ở cột cuối (xem định nghĩa ở `.agent/AGENTS.md` mục 4). Cập nhật lần cuối: 2026-12-01.

Chú thích bằng chứng: **V1** = `bash scripts/verify.sh` → `VERIFY OK` (2026-12-01, gồm `mvn clean verify` và smoke test jar trong thư mục có dấu cách); **S** = `target/surefire-reports`: 35 test, 0 lỗi, 0 bỏ qua (2026-12-01, sau khi sửa A-12).

## Day 1 — Người C

| ID | Việc | Trạng thái | Bằng chứng |
| --- | --- | --- | --- |
| C-01 | Pipeline text → feature và đăng ký `PipelineFactory` | Xong (đã xác minh) | `bash scripts/verify.sh`, 37 test qua, gồm `TextPipelineFactoryTest` trên fixture |
| C-02 | ZeroR EXP-01 trên fixture | Xong (đã xác minh) | `ZeroRBaselineTest` và lệnh chạy từ jar qua, 10-fold trên 236 dòng |
| C-03 | J48, lưu/nạp `DECISIONTREE`, chạy CLI và viết phần phương pháp | Xong (đã xác minh) | `J48ClassifierTest`, `train`/`predict` từ jar, 59/59 dự đoán fixture giống nhau sau khi nạp |
| C-04 | EXP-02/03/06 và đánh giá chính thức | Bị chặn | ARFF bỏ title của B đã khớp checksum và audit trên `TaskC-An`; chờ `Evaluator` của D. Các điểm số từ ARFF cũ hết hiệu lực. |

## Day 1 — Khung

| ID | Việc | Trạng thái | Bằng chứng / ghi chú |
| --- | --- | --- | --- |
| A-01 | `pom.xml` (Java 11, Weka 3.8.6, Jackson, JUnit 5, shade) | Xong (đã xác minh) | V1; jar `target/datamining.jar` 29.762.401 byte (~28 MiB) |
| A-02 | Interface và kiểu dữ liệu `ari.core`, `Modules` | Xong (đã xác minh) | V1, S (CliTest dùng qua module giả) |
| A-03 | `ari.config` (AppConfig, ConfigLoader, `--set`, `--seed`) | Xong (đã xác minh) | S: `ConfigLoaderTest`; V1: khóa config sai → mã 1 |
| A-04 | `ari.cli` (Args, Cli 7 lệnh, Help) | Xong (đã xác minh) với module giả | S: `ArgsTest`, `CliTest`; V1: `--help` 0, lệnh sai 1, thiếu `--test` 1, thiếu file 2. Lệnh chạy thật cần B–E (xem A-20) |
| A-05 | `ari.io` (PathResolver, OutputLayout, ArffData, ResultFiles, SequenceFiles, RunLog) | Xong (đã xác minh) | S: `PathResolverTest`, `ArffDataTest`, `CliTest` |
| A-06 | `fixtures/` + `scripts/make_fixtures.py` | Đã viết, chưa xác minh | Fixture được test dùng (S) nhưng chưa chạy lại `make_fixtures.py` để so tính tất định |
| A-07 | Tài liệu: README, CONTRACTS, REQUIREMENTS, fixtures/README | Đã viết, chưa xác minh | Chưa đối chiếu từng dòng với code ở phiên này |
| A-08 | `git init`, nhánh `develop`, push | Chưa làm | Việc của người dùng; agent không làm git |
| A-09 | Gửi `docs/CONTRACTS.md` cho nhóm | Chưa làm | Việc của người dùng |
| A-10 | Harness: hook, settings, verify.sh, test_guard.py | Xong (đã xác minh) | `python scripts/test_guard.py` → `GUARD OK` (19 ca); V1 |
| A-11 | Hệ thống tài liệu bàn giao (thư mục `.agent/`) | Xong (đã xác minh) | Gom về `.agent/` (D-013); `status.py` in đúng HANDOFF; không còn tham chiếu `docs/context`/`docs/state` ngoài lịch sử D-010 |

## Lỗi và việc kỹ thuật đang mở

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-12 | **Lỗi (đã sửa):** `Cli.mine` ghi đè `sequence.minSupport`/`maxLength` sau khi `RunLog.start` đã ghi `config.used.json` | Xong (đã xác minh) | Sửa: `Cli.applyMineOverrides` gọi trong `execute()` trước `log.start`. Test mới `CliTest.mineWritesEffectiveOverridesToConfigUsed`. Bằng chứng: V1 + S (35 test, 0 lỗi) ngày 2026-12-01 |
| A-13 | Xóa `CliTest.missingModuleIsRuntimeError` | Xong (đã xác minh) | B xóa khi đăng ký `AmazonDataPipeline` (B-3, nhánh TaskB-Hann); thay bằng `AmazonDataPipelineTest.cliProfileUsesRegisteredPipeline` |
| A-14 | Kiểm `CliTest` khi C, D, E có module thật cùng module giả | Bị chặn | Chờ C, D, E. `Modules` lấy cài đặt đầu tiên; nếu cần, cho chọn theo system property (cần hỏi vì là đổi hành vi `ari.core`) |

## Day 2 — Gộp M1

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-20 | `run --train fixtures/train.arff --test fixtures/test.arff` bằng module thật | Bị chặn | Hiện thoát mã 3 `No Evaluator implementation yet` (V1) |
| A-21 | `mine` bằng module thật (E) | Bị chặn | Hiện mã 3 `No SequenceMiner implementation yet` (V1) |
| A-22 | `profile`/`preprocess` bằng module thật (B) | Xong (đã xác minh) | Cả hai mã 0 qua CLI (B-3, B-4; `PreprocessorTest.cliPreprocessWritesAllContractFiles`) |
| A-23 | Test robustness CLI nếu gộp phát sinh lỗi | Chưa làm | Tùy kết quả A-20..22 |

## Day 3 — Đóng gói, freeze M2

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-30 | `mvn clean package`; chạy `run`, `predict`, `mine` qua jar: đường dẫn tương đối, tuyệt đối, dấu cách | Chưa làm | Smoke test hiện có chỉ phủ `--help`, lỗi tham số, `run`/`mine`/`profile` ở mức báo thiếu module |
| A-31 | Kiểm dung lượng model `RANDOMFOREST` | Bị chặn | Cần RF thật (D) |
| A-32 | `data_sources.md` (cùng B) | Chưa làm | |
| A-33 | Phần report: kiến trúc, CLI | Chưa làm | Nguồn: `.agent/ARCHITECTURE.md` |
| A-34 | Freeze: đối chiếu `metrics.csv` với `config.used.json` | Bị chặn | Cần kết quả thật của B–E (A-12 đã xong) |

## Day 4 — Nộp

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-40 | Ghép report từ 5 phần | Chưa làm | |
| A-41 | Clean-room test trên máy khác (Java đúng máy chấm) | Chưa làm | Chưa kiểm jar với Java 11 thật; máy này chỉ có JDK 21 |
| A-42 | ZIP `MemberIDs_Names/` (không file raw) | Chưa làm | |
| A-43 | Mock demo, nộp | Chưa làm | |

## Task B (máy B, nhánh TaskB-Hann)

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| B-1 | Kiểm tra dataset Video_Games, `data/data_sources.md` | Xong (đã xác minh) | Commit `6180b60` |
| B-2 | `ari.data.JsonlReader`: đọc streaming `.jsonl`/`.jsonl.gz`, nhận dạng gzip bằng magic bytes, đếm và bỏ qua dòng hỏng | Xong (đã xác minh) | `JsonlReaderTest` 17/17; `verify.sh` → `VERIFY OK`, tổng 52 test (2026-12-02) |
| B-3 | `DataPipeline.profile` (`AmazonDataPipeline` + `DataProfiler` + `LongIntCounter`), đăng ký ServiceLoader, xóa `CliTest.missingModuleIsRuntimeError` | Xong (đã xác minh) | 60 test, 0 lỗi; `verify.sh` → `VERIFY OK`, `profile` mã 0; dữ liệu thật 4,624,615 dòng trong 21 s, chạy được `-Xmx256m` (2026-12-02) |
| B-4 | `DataPipeline.preprocess`: cleaning, subset CLS (ARFF) + SEQ, manifest | Xong (đã xác minh) | 76 test, 0 lỗi (CLS khớp từng dòng với fixture Python); `VERIFY OK`; dữ liệu thật 60 s, `-Xmx512m`, chạy lại giống hệt từng byte, ARFF qua `ArffData.load` (2026-12-02) |
| B-5 | Áp bảng `platform_group` của E vào `PlatformMapper`, sinh lại SEQ | Xong (đã xác minh) | 76 test; `VERIFY OK`; dữ liệu thật: phân bố 7 nhóm khớp chính xác Python, user/review/thứ tự không đổi, ARFF giữ checksum (2026-12-02). Còn hỏi E về `Xbox 360 Kinect` (37 review) |
| B-6 | Sinh `train.arff`/`test.arff` thật cho C, D (mốc gộp 1) | Xong (đã xác minh) | `output/data/` sinh 2026-12-02; SHA-256 trùng lần chạy trước, ghi trong `data/data_sources.md`. Người dùng đã gửi `train.arff`/`test.arff` cho C, D (2026-12-02) |
| B-7 | Phần report của B + EDA charts | Xong (đã xác minh) | `docs/report/B_data.md` + 4 hình `docs/report/figures/fig_b1..b4` (đã mở xem từng hình); sinh bằng `scripts/eda_charts.py` từ `output/data`; số liệu trong report đối chiếu lại bằng Python |
| B-9 | Leakage: bỏ title khỏi `review_text` của CLS (title tự sinh "Five Stars" lộ rating) | Xong (đã xác minh) | C đồng ý 2026-12-02. 80 test; `VERIFY OK`; dữ liệu thật: dòng bắt đầu "N Stars" train 2,076 → 0; ARFF sinh lại 2 lần giống hệt; SEQ không đổi. `CONTRACTS.md` cập nhật. Cần gửi lại ARFF cho C, D |
| B-10 | Lấy mẫu CLS 20k phân tầng chính xác theo nhãn | Xong (đã xác minh) | Reservoir riêng mỗi nhãn, hạn mức theo tỷ lệ thật: 14,902 / 5,098 (khớp 20000 × 3,403,192 / 4,567,398) |
| B-8 | Ai tạo `sequences.txt`/`token_map.csv` | Xong | Nhóm trả lời: E tạo (khớp `CONTRACTS.md`); đã sửa `.agent/PLAN.md` |
| B-11 | Đối chiếu `SEQUENCE_DESIGN.md` của E (mục 3.2) với bảng `platform_group` đang cài | Xong (đã xác minh) | Bản nháp đầu ngược bảng đã cài (theo nháp: Legacy 45.2%, Accessories 22.9%, 66% review SEQ đổi nhóm); E giữ bảng đã cài và gửi lại file với 3.2 khớp từng luật (2026-12-02). Không đổi code/dữ liệu. Còn `Xbox 360 Kinect` (37 review) E chưa chốt |
