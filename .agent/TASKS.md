# TASKS.md — Danh sách công việc của Người A

Trạng thái hợp lệ: `Xong (đã xác minh)`, `Đã viết, chưa xác minh`, `Đang làm`, `Chưa làm`, `Bị chặn`. Chỉ ghi `Xong` khi có bằng chứng ở cột cuối (xem định nghĩa ở `.agent/AGENTS.md` mục 4). Cập nhật lần cuối: 2026-12-02.

Chú thích bằng chứng: **V1** = `bash scripts/verify.sh` → `VERIFY OK` (2026-12-01, gồm `mvn clean verify` và smoke test jar trong thư mục có dấu cách); **S** = `target/surefire-reports`: 84 test, 0 lỗi, 1 bỏ qua có chủ đích trên Windows (2026-12-02, `dev` đã gộp C #1, #2 và nhánh B; trước đó 39 trên `main`, 35 lúc sửa A-12).

## Day 1 — Khung

| ID | Việc | Trạng thái | Bằng chứng / ghi chú |
| --- | --- | --- | --- |
| A-01 | `pom.xml` (Java 11, Weka 3.8.6, Jackson, JUnit 5, shade) | Xong (đã xác minh) | V1; jar `target/datamining.jar` 29.766.714 byte (~28 MiB, 2026-12-02) |
| A-02 | Interface và kiểu dữ liệu `ari.core`, `Modules` | Xong (đã xác minh) | V1, S (CliTest dùng qua module giả) |
| A-03 | `ari.config` (AppConfig, ConfigLoader, `--set`, `--seed`) | Xong (đã xác minh) | S: `ConfigLoaderTest`; V1: khóa config sai → mã 1 |
| A-04 | `ari.cli` (Args, Cli 7 lệnh, Help) | Xong (đã xác minh) với module giả | S: `ArgsTest`, `CliTest`; V1: `--help` 0, lệnh sai 1, thiếu `--test` 1, thiếu file 2. Lệnh chạy thật cần B–E (xem A-20) |
| A-05 | `ari.io` (PathResolver, OutputLayout, ArffData, ResultFiles, SequenceFiles, RunLog) | Xong (đã xác minh) | S: `PathResolverTest`, `ArffDataTest`, `CliTest` |
| A-06 | `fixtures/` + `scripts/make_fixtures.py` | Đã viết, chưa xác minh | Fixture được test dùng (S) nhưng chưa chạy lại `make_fixtures.py` để so tính tất định |
| A-07 | Tài liệu: README, CONTRACTS, REQUIREMENTS, fixtures/README | Đã viết, chưa xác minh | Chưa đối chiếu từng dòng với code ở phiên này |
| A-08 | Khởi tạo repo, nhánh `develop`, push | Đang làm | Repo đã có và đã push (log: commit `ee39bb1` rồi các merge của C). Còn lại: chọn nhánh mặc định, tạo `develop` nếu cần. Việc của người dùng; agent không làm git |
| A-09 | Gửi `docs/CONTRACTS.md` cho nhóm | Chưa làm | Việc của người dùng |
| A-10 | Harness: hook, settings, verify.sh, test_guard.py | Xong (đã xác minh) | `python scripts/test_guard.py` → `GUARD OK` (25 ca sau khi B thêm `ARI_ROLE`, 2026-12-02); V1 |
| A-11 | Hệ thống tài liệu bàn giao (thư mục `.agent/`) | Xong (đã xác minh) | Gom về `.agent/` (D-013); `status.py` in đúng HANDOFF; không còn tham chiếu `docs/context`/`docs/state` ngoài lịch sử D-010 |

## Lỗi và việc kỹ thuật đang mở

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-12 | **Lỗi (đã sửa):** `Cli.mine` ghi đè `sequence.minSupport`/`maxLength` sau khi `RunLog.start` đã ghi `config.used.json` | Xong (đã xác minh) | Sửa: `Cli.applyMineOverrides` gọi trong `execute()` trước `log.start`. Test mới `CliTest.mineWritesEffectiveOverridesToConfigUsed`. Bằng chứng: V1 + S (35 test, 0 lỗi) ngày 2026-12-01 |
| A-13 | Xóa `CliTest.missingModuleIsRuntimeError` | Xong (đã xác minh) | B xóa khi đăng ký `AmazonDataPipeline` (B-3, nhánh TaskB-Hann); thay bằng `AmazonDataPipelineTest.cliProfileUsesRegisteredPipeline`. Gộp vào `dev` 2026-12-02 |
| A-14 | Kiểm `CliTest` khi C, D, E có module thật cùng module giả | Bị chặn | `PipelineFactory` của C và `DataPipeline` của B đã có, test vẫn qua; chờ `ReviewClassifier` (PR #3), D, E. `Modules` lấy cài đặt đầu tiên; nếu cần, cho chọn theo system property (cần hỏi vì là đổi hành vi `ari.core`) |

## Việc của Người C (theo dõi, không phải việc của A)

| ID | Việc | Trạng thái | Bằng chứng |
| --- | --- | --- | --- |
| C-01 | Pipeline text → feature, đăng ký `PipelineFactory` | Xong (đã xác minh) | PR #2 đã gộp vào `main`; `TextPipelineFactoryTest` 2 test; V1, S (39 test) 2026-12-02 |
| C-02 | ZeroR EXP-01 trên fixture | Xong (đã xác minh) | PR #1 đã gộp; `ZeroRBaselineTest` 2 test; chạy lại lệnh jar: accuracy 73,31%, macro-F1 0,4230 (2026-12-02) |
| C-03 | J48 và lưu/nạp `DECISIONTREE` | Xong (đã xác minh trên PR #3) | PR nhắm `dev`, đăng ký `J48Classifier`, `VERIFY OK`, 85 test qua và 1 bỏ qua trên Windows |

## Day 2 — Gộp M1

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-20 | `run --train fixtures/train.arff --test fixtures/test.arff` bằng module thật | Bị chặn | Hiện thoát mã 3 `No Evaluator implementation yet` (V1) |
| A-21 | `mine` bằng module thật (E) | Bị chặn | Hiện mã 3 `No SequenceMiner implementation yet` (V1) |
| A-22 | `profile`/`preprocess` bằng module thật (B) | Xong (đã xác minh) | Cả hai mã 0 qua CLI (B-3, B-4; `PreprocessorTest.cliPreprocessWritesAllContractFiles`) |
| A-24 | Xem Files changed của PR #3 (J48) trước khi gộp; chạy lại `verify.sh` sau khi gộp | Chưa làm | Chờ người dùng gửi ảnh và gộp |
| A-25 | Gộp nhánh TaskB-Hann của B vào `dev`, gỡ conflict tài liệu `.agent/` | Xong (đã xác minh) | Cây gộp `VERIFY OK`, 84 test, `GUARD OK`; người dùng commit `5de53b7`, đã lên `origin/dev` (git log, 2026-12-02) |
| A-26 | Cột `shuffle_ratio` của `patterns.csv` luôn trống: `Pattern` (ari.core) không có trường này, `ResultFiles.writePatterns` ghi rỗng, E không có đường nào để điền qua CLI | Chưa làm | Cần quyết: thêm trường vào `Pattern` (đụng `ari.core` + `CONTRACTS.md`, hỏi người dùng và báo nhóm) hay E ghi file baseline riêng |
| A-27 | Không có lệnh CLI dựng `sequences.txt`/`token_map.csv` từ `seq_reviews.jsonl`; `mine` chỉ đọc `--sequences` | Chưa làm | Thống nhất với E: E viết lớp `main` riêng (như `ZeroRBaseline` của C) hay A thêm lệnh. Khóa `sequence.minEvents`/`maxEvents` do builder của E dùng |
| A-28 | Line ending của `output/data/*` trên Windows | Xong (đã xác minh) | Thêm `.gitattributes` (`output/data/** -text`, D-015); ghi lại 6 file từ `HEAD`: `git ls-files --eol` → `w/lf attr/-text`, SHA-256 `train.arff`/`test.arff`/`seq_reviews.jsonl` khớp `data/data_sources.md`, `git diff` rỗng (2026-12-02). Máy Windows khác sau khi pull phải checkout lại `output/data` một lần |
| A-23 | Test robustness CLI nếu gộp phát sinh lỗi | Chưa làm | Tùy kết quả A-20..22 |

## Day 3 — Đóng gói, freeze M2

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-30 | `mvn clean package`; chạy `run`, `predict`, `mine` qua jar: đường dẫn tương đối, tuyệt đối, dấu cách | Chưa làm | Smoke test hiện có chỉ phủ `--help`, lỗi tham số, `run`/`mine`/`profile` ở mức báo thiếu module |
| A-31 | Kiểm dung lượng model `RANDOMFOREST` | Bị chặn | Cần RF thật (D) |
| A-32 | `data_sources.md` (cùng B) | Đang làm | B đã viết `data/data_sources.md` (nguồn, checksum, bảng `platform_group`); A còn rà lại |
| A-33 | Phần report: kiến trúc, CLI | Chưa làm | Nguồn: `.agent/ARCHITECTURE.md` |
| A-34 | Freeze: đối chiếu `metrics.csv` với `config.used.json` | Bị chặn | Cần kết quả thật của B–E (A-12 đã xong) |

## Day 4 — Nộp

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-40 | Ghép report từ 5 phần | Chưa làm | |
| A-41 | Clean-room test trên máy khác (Java đúng máy chấm) | Chưa làm | Chưa kiểm jar với Java 11 thật; máy này chỉ có JDK 21 |
| A-42 | ZIP `MemberIDs_Names/` (không file raw) | Chưa làm | |
| A-43 | Mock demo, nộp | Chưa làm | |

## Việc của Người B (máy B, nhánh TaskB-Hann; gộp vào `dev` 2026-12-02)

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

## Việc của Người D (nhánh TaskD-Phong-part2)

| ID | Việc | Trạng thái | Bằng chứng / ghi chú |
| --- | --- | --- | --- |
| D-01 | Cài đặt `RandomForestClassifier` (`ari.classify.rf`), hỗ trợ lưu/nạp model `RANDOMFOREST` và đăng ký `ServiceLoader` | Xong (đã xác minh) | `RandomForestClassifierTest` pass; `scripts/verify.sh` → `VERIFY OK` (2026-12-05) |
| D-02 | Chạy thực nghiệm `EXP-04` (`RANDOMFOREST`) trên dữ liệu thật (10-fold CV & Holdout, `seed=42`) | Xong (đã xác minh) | `output/classification/metrics.csv` & `predictions.csv`: CV Accuracy 83,39% (Macro-F1 0,7479, AUC 0,8685); Holdout Accuracy 83,80% (Macro-F1 0,7557, AUC 0,8658) |
| D-03 | Viết phần báo cáo của D (`docs/report/D_rf.md`) | Xong (đã xác minh) | Đã đối chiếu số liệu `EXP-04` từ `metrics.csv` và so sánh với `EXP-02` (J48) |
