# TASKS.md — Danh sách công việc của Người A

Trạng thái hợp lệ: `Xong (đã xác minh)`, `Đã viết, chưa xác minh`, `Đang làm`, `Chưa làm`, `Bị chặn`. Chỉ ghi `Xong` khi có bằng chứng ở cột cuối (xem định nghĩa ở `.agent/AGENTS.md` mục 4). Cập nhật lần cuối: 2026-12-03.

Chú thích bằng chứng: **V1** = `bash scripts/verify.sh` → `VERIFY OK` (2026-12-01, gồm `mvn clean verify` và smoke test jar trong thư mục có dấu cách); **S** = `target/surefire-reports`: 86 test, 0 lỗi, 1 bỏ qua có chủ đích trên Windows (2026-12-03, `dev` = `cd6f173` đã có J48 + C-04 của C và RF + Evaluator của D; trước đó 84 sau khi gộp B, 39 trên `main`, 35 lúc sửa A-12).

## Day 1 — Khung

| ID | Việc | Trạng thái | Bằng chứng / ghi chú |
| --- | --- | --- | --- |
| A-01 | `pom.xml` (Java 11, Weka 3.8.6, Jackson, JUnit 5, shade) | Xong (đã xác minh) | V1; jar `target/datamining.jar` 29.766.714 byte (~28 MiB, 2026-12-02) |
| A-02 | Interface và kiểu dữ liệu `ari.core`, `Modules` | Xong (đã xác minh) | V1, S (CliTest dùng qua module giả) |
| A-03 | `ari.config` (AppConfig, ConfigLoader, `--set`, `--seed`) | Xong (đã xác minh) | S: `ConfigLoaderTest`; V1: khóa config sai → mã 1 |
| A-04 | `ari.cli` (Args, Cli 7 lệnh, Help) | Xong (đã xác minh) với module giả | S: `ArgsTest`, `CliTest`; V1: `--help` 0, lệnh sai 1, thiếu `--test` 1, thiếu file 2. Lệnh chạy thật cần B–E (xem A-20) |
| A-05 | `ari.io` (PathResolver, OutputLayout, ArffData, ResultFiles, SequenceFiles, RunLog) | Xong (đã xác minh) | S: `PathResolverTest`, `ArffDataTest`, `CliTest` |
| A-06 | `fixtures/` + `scripts/make_fixtures.py` | Xong (đã xác minh) | 2026-12-03: chép script sang thư mục tạm, sinh lại; 7 file giống hệt `fixtures/` (so SHA-256 sau khi bỏ CR) |
| A-07 | Tài liệu: README, CONTRACTS, REQUIREMENTS, fixtures/README | Xong (đã xác minh) | 2026-12-03: README sửa cho khớp code (`predict --kind`, `mine --token-map`, lệnh tái tạo dùng `.jsonl.gz`, cấu trúc thư mục); CONTRACTS khớp `ArffData`, `OutputLayout`, `ResultFiles`; số trong `fixtures/README.md` khớp file |
| A-08 | Khởi tạo repo, nhánh `develop`, push | Đang làm | Repo đã có và đã push (log: commit `ee39bb1` rồi các merge của C). Còn lại: chọn nhánh mặc định, tạo `develop` nếu cần. Việc của người dùng; agent không làm git |
| A-09 | Gửi `docs/CONTRACTS.md` cho nhóm | Chưa làm | Việc của người dùng |
| A-10 | Harness: hook, settings, verify.sh, test_guard.py | Xong (đã xác minh) | `python scripts/test_guard.py` → `GUARD OK` (25 ca sau khi B thêm `ARI_ROLE`, 2026-12-02); V1 |
| A-11 | Hệ thống tài liệu bàn giao (thư mục `.agent/`) | Xong (đã xác minh) | Gom về `.agent/` (D-013); `status.py` in đúng HANDOFF; không còn tham chiếu `docs/context`/`docs/state` ngoài lịch sử D-010 |

## Lỗi và việc kỹ thuật đang mở

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-12 | **Lỗi (đã sửa):** `Cli.mine` ghi đè `sequence.minSupport`/`maxLength` sau khi `RunLog.start` đã ghi `config.used.json` | Xong (đã xác minh) | Sửa: `Cli.applyMineOverrides` gọi trong `execute()` trước `log.start`. Test mới `CliTest.mineWritesEffectiveOverridesToConfigUsed`. Bằng chứng: V1 + S (35 test, 0 lỗi) ngày 2026-12-01 |
| A-13 | Xóa `CliTest.missingModuleIsRuntimeError` | Xong (đã xác minh) | B xóa khi đăng ký `AmazonDataPipeline` (B-3, nhánh TaskB-Hann); thay bằng `AmazonDataPipelineTest.cliProfileUsesRegisteredPipeline`. Gộp vào `dev` 2026-12-02 |
| A-14 | Kiểm `CliTest` khi C, D, E có module thật cùng module giả | Xong (đã xác minh) | Trên `dev` có J48, RF, `WekaEvaluator` thật: S 86 test qua, `CliTest` 0,9 s (surefire đặt `test-classes` trước `classes` nên module giả đứng đầu ServiceLoader). Kiểm lại khi E gộp `SequenceMiner`. Sau khi gộp PR #10 (E, `9616701`): 109 test qua (1 bỏ qua), `BruteForceMiner` của test vẫn đứng trước `PrefixSpanMiner` trong ServiceLoader |
| A-15 | `verify.sh` hỏng khi chính thư mục gốc project có dấu cách: `$cmd` của vòng `run`/`mine`/`profile` bị tách theo dấu cách | Xong (đã xác minh) | Thay vòng tách chuỗi bằng hàm `module_cmd` truyền tham số nguyên vẹn. `VERIFY OK` ở gốc project và ở bản sao trong thư mục `goc co dau cach` (trước khi sửa: `Invalid argument`), 2026-12-03 |
| A-16 | `CONTRACTS.md` chưa định nghĩa `train_ms`/`predict_ms`/`model_bytes` theo `split` | Xong (đã xác minh) | Thêm bảng nghĩa cột theo `split` và chiều của `confusion` vào mục Output của `CONTRACTS.md`; đối chiếu với `Cli.run`/`evaluate`, `WekaEvaluator`, `ResultFiles.confusion` và `metrics.csv` của D. Chỉ ghi tài liệu, không đổi cột. Còn báo D và nhóm (người dùng) |

## Việc của Người C (theo dõi, không phải việc của A)

| ID | Việc | Trạng thái | Bằng chứng |
| --- | --- | --- | --- |
| C-01 | Pipeline text → feature, đăng ký `PipelineFactory` | Xong (đã xác minh) | PR #2 đã gộp vào `main`; `TextPipelineFactoryTest` 2 test; V1, S (39 test) 2026-12-02 |
| C-02 | ZeroR EXP-01 trên fixture | Xong (đã xác minh) | PR #1 đã gộp; `ZeroRBaselineTest` 2 test; chạy lại lệnh jar: accuracy 73,31%, macro-F1 0,4230 (2026-12-02) |
| C-03 | J48 và lưu/nạp `DECISIONTREE` | Xong (đã xác minh) | PR #3 gộp vào `dev` (`b921c27`); `predict` nạp model và khớp 4.000/4.000 nhãn trên ARFF mới của B |
| C-04 | EXP-01/02/03/06 trên dữ liệu thật và bàn giao kết quả | Xong (đã xác minh) | Dùng `WekaEvaluator` của D với ARFF B-9/B-10, chạy lưới 9 cấu hình và 10-fold ablation. Số liệu và lệnh tái lập ở [báo cáo C](../docs/report/C_classification.md). `VERIFY OK` (85 qua, 1 bỏ qua trên Windows), `GUARD OK` (25 ca). Máy A rà PR #8 (`cd6f173`): V1, S 86 test, `J48Study.java` biên dịch được; chưa chạy lại số liệu. Lỗi trợ giúp khi chuyển hướng được theo dõi ở C-05 |
| C-05 | Trợ giúp ASCII và thông báo điểm chèn của script replay | Xong (đã xác minh) | `--help` qua pipe và file với ASCII/CP1252, kiểm điểm chèn thiếu hoặc trùng. `VERIFY OK` (108 qua, 1 bỏ qua trên Windows), `GUARD OK` (25 ca) |

## Việc của Người D (theo dõi, không phải việc của A)

| ID | Việc | Trạng thái | Bằng chứng / ghi chú |
| --- | --- | --- | --- |
| D-RF | `RandomForestClassifier`, lưu/nạp `RANDOMFOREST` | Đã viết, chưa có test | PR #6 gộp vào `main` (`4eead09`), lên `dev` qua PR #7. Chạy được qua `run`, `predict` (máy A, fixture). **Không có unit test** |
| D-EV | `WekaEvaluator` (CV phân tầng, holdout, metric, confusion) | Đã viết, chưa có test | Tên cột đúng hằng `EvalResult`, confusion {Positive, NonPositive}; CV dựng lại model mỗi fold. **Không có unit test**. Nghĩa `train_ms`/`predict_ms` đã ghi vào `CONTRACTS.md` (A-16) |
| D-EXP | EXP-02 (J48), EXP-04 (RF) trên ARFF thật | Có số, máy A chưa chạy lại | `output/classification/metrics.csv` (D commit): holdout macro-F1 J48 0,7236, RF 0,7557. `model_bytes` trống (chạy qua `evaluate`, không lưu model). Tổng confusion 16.000/4.000 khớp. C đã chạy EXP-03 ở C-04. EXP-05 của D còn thiếu trong CSV đã commit |

## Day 2 — Gộp M1

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-20 | `run --train fixtures/train.arff --test fixtures/test.arff` bằng module thật | Xong (đã xác minh) | Mốc gộp 1 (phần phân loại). V1 trên `dev` 2026-12-03: `run` mã 0. Chạy tay jar trong thư mục có dấu cách: đủ `metrics.csv` (2 dòng, có `model_bytes`), `predictions.csv`, `DECISIONTREE`, `RANDOMFOREST`, log; `predict --model .../RANDOMFOREST` mã 0 |
| A-21 | `mine` bằng module thật (E) | Xong (đã xác minh) | 2026-12-04, cây `origin/dev` = `9616701` (PR #10), jar chạy trong thư mục có dấu cách: toy `--min-support 2` mã 0, 18 pattern, pattern và support khớp `fixtures/toy_expected_patterns.csv` 18/18; dữ liệu thật `--min-support 0.10 --max-length 3` mã 0, 5.000 user, 62 pattern, ~1 s. `verify.sh` nay kiểm luôn "18 patterns" |
| A-22 | `profile`/`preprocess` bằng module thật (B) | Xong (đã xác minh) | Cả hai mã 0 qua CLI (B-3, B-4; `PreprocessorTest.cliPreprocessWritesAllContractFiles`) |
| A-24 | Xem Files changed của PR #3 (J48) trước khi gộp; chạy lại `verify.sh` sau khi gộp | Xong (đã xác minh) | PR #3 vào thẳng `dev` (`b921c27`); PR #6 (D) bị gộp nhầm vào `main`, đưa về `dev` bằng PR #7 (`git log --first-parent`). Rà diff bằng `git diff f69bc4e 4eead09` (không đụng code A), V1 + S 86 test trên `dev` (2026-12-03) |
| A-25 | Gộp nhánh TaskB-Hann của B vào `dev`, gỡ conflict tài liệu `.agent/` | Xong (đã xác minh) | Cây gộp `VERIFY OK`, 84 test, `GUARD OK`; người dùng commit `5de53b7`, đã lên `origin/dev` (git log, 2026-12-02) |
| A-26 | Cột `shuffle_ratio` của `patterns.csv` luôn trống qua CLI | Xong (đã xác minh) | E giải quyết không đụng `ari.core`: `ari.sequence.ShuffleBaseline` (SEQ-03) đào lại pattern rồi ghi đè `output/sequence/patterns.csv` có điền `shuffle_ratio`, kèm `shuffle_baseline.csv`. Thứ tự chạy: `mine` trước, `ShuffleBaseline` sau. Đã ghi vào `CONTRACTS.md` (2026-12-04); chạy lại ra file trùng byte với file E commit |
| A-27 | Dựng `sequences.txt`/`token_map.csv` từ `seq_reviews.jsonl` | Xong (đã xác minh) | E viết lớp `main` riêng `ari.sequence.SequenceBuilder <jsonl> <thư mục ra> 3 50` (min/max events truyền tay, bằng `sequence.minEvents`/`maxEvents` của config), ghi vào `output/data/`. Chạy lại: 5.000 user, 42.580 event, 31 user bị cắt ở 50; hai file trùng byte với file E commit. Đã ghi vào `CONTRACTS.md`; `package.py` đổi mặc định `--sequences-dir` sang `output/data` |
| A-28 | Line ending của `output/data/*` trên Windows | Xong (đã xác minh) | Thêm `.gitattributes` (`output/data/** -text`, D-015); ghi lại 6 file từ `HEAD`: `git ls-files --eol` → `w/lf attr/-text`, SHA-256 `train.arff`/`test.arff`/`seq_reviews.jsonl` khớp `data/data_sources.md`, `git diff` rỗng (2026-12-02). Máy Windows khác sau khi pull phải checkout lại `output/data` một lần |
| A-23 | Test robustness CLI nếu gộp phát sinh lỗi | Chưa làm | Tùy kết quả A-20..22 |

## Day 3 — Đóng gói, freeze M2

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-30 | `mvn clean package`; chạy `run`, `predict`, `mine` qua jar: đường dẫn tương đối, tuyệt đối, dấu cách | Xong (đã xác minh) | 2026-12-03, jar build lại (`VERIFY OK`), thư mục giả lập gói nộp `goi nop thu/code` (jar + `config/` + 2 ARFF thật): `run` tương đối mã 0 (295 s); `predict` RF bằng đường dẫn tuyệt đối từ thư mục khác không có `config/` mã 0; `predict` J48 tương đối từ thư mục cha mã 0; cả hai trùng 4.000/4.000 nhãn và xác suất với `run`. 2026-12-04: `mine` trong gói thử giải nén (thư mục có dấu cách, `--sequences sequences.txt` tương đối) mã 0, 62 pattern, có tên token |
| A-31 | Kiểm dung lượng model `RANDOMFOREST` | Xong (đã xác minh) | ARFF thật, config mặc định (100 cây, không giới hạn độ sâu): RF **52.709.257 byte**, J48 563.981 byte (trùng số C). Fixture: RF 245.139, J48 38.069. Heap: mặc định 4 GB và `-Xmx1g` đều mã 0 (268 s), metric và dung lượng model giống hệt |
| A-32 | `data_sources.md` (cùng B) | Xong (đã xác minh) | 2026-12-03: byte + SHA-256 ba file `output/data` khớp bảng; số khớp `cls_manifest.json`, `data_profile.json`. Sửa câu "không commit" (trái D-014), thêm mục "Dữ liệu trong gói nộp". Máy A không có raw nên chưa chạy lại từ raw |
| A-33 | Phần report: kiến trúc, CLI | Xong (đã xác minh) | `docs/report/A_architecture.md`; câu về test đối chiếu `CliTest`, `ArffDataTest`; mục 7 dùng số chạy thật A-30/A-31. Phần sequence: E có `docs/report/E_sequence_mining.md` và `docs/SEQUENCE_DESIGN.md` (PR #10); chưa thêm vào `A_architecture.md` |
| A-34 | Freeze: đối chiếu `metrics.csv` với `config.used.json` | Xong (đã xác minh) | `config.used.json` = `config/config.json` (seed 42, J48 0.25/2, RF 100 cây). Metric và confusion holdout của máy A trùng từng chữ số với `output/classification/metrics.csv` của D (J48 0,723588; RF 0,755663). Sequence (2026-12-04): chạy lại cả chuỗi của E (SequenceBuilder → `mine` → SequenceExperiments → ShuffleBaseline, seed 42) ra `sequences.txt`, `token_map.csv`, `patterns.csv`, `shuffle_baseline.csv` trùng byte với file E commit; `sweep_results.csv` trùng trừ cột `execution_ms` |

## Day 4 — Nộp

| ID | Việc | Trạng thái | Ghi chú |
| --- | --- | --- | --- |
| A-40 | Ghép report từ 5 phần | Đang làm | Bản nháp tiếng Anh `docs/report/report.docx` (15 trang, theo template của môn) đã viết đủ 8 mục + Appendix + Checklist bằng số liệu thật của B, C, D, A; chỗ thiếu là khung vàng `TODO — Owner: X` và bảng Draft status ở đầu (A: ID/tên, PDF, ZIP; C: lý do tắt ClassBalancer; D: EXP-05, ablation RF, error analysis; E: nhóm platform của `Xbox 360 Kinect`). Đã mở bằng Word, xuất PDF kiểm bố cục. File không lên git (`.gitignore`), gửi nhóm trực tiếp. 2026-12-03: chèn 4 hình tiếng Anh của B (B-12, PR #9). 2026-12-04: ghép mục 6 từ `docs/report/E_sequence_mining.md`, mọi số tính lại từ `output/data/sequences.txt`, `output/sequence/*.csv` (khớp số của E); thêm diễn giải (28 pattern ratio < 0,99, ba thấp nhất dạng X → Y → X), kết luận sequence, 109 test, 4 lệnh sequence ở Appendix A (đã chạy thử trong gói giải nén, mã 0, `patterns.csv` trùng byte) |
| A-41 | Clean-room test trên máy khác (Java đúng máy chấm) | Chưa làm | Chưa kiểm jar với Java 11 thật; máy này chỉ có JDK 21. 2026-12-03: `scripts/package.py` kiểm `ari/Main.class` trong jar có class major 55 (bytecode Java 11); vẫn phải chạy thật trên Java 11 |
| A-42 | ZIP `MemberIDs_Names/` (không file raw) | Đang làm | Script xong: `python scripts/package.py --name <tên> --report <pdf>` dựng `dist/<tên>/` + ZIP, kiểm jar Java 11, checksum dữ liệu khớp `data_sources.md`, không file raw, ghi `PACKAGE_MANIFEST.txt`. Bản thử 2026-12-03 (tên có dấu cách): 98 file, 43,2 MB giải nén, 32,3 MB ZIP; giải nén vào thư mục có dấu cách, trong `code/`: `--help` 0, `profile` 0, `mine` 3 (chưa có E), `java -Xmx1g -jar datamining.jar run --train train.arff --test test.arff` mã 0, 177 s, J48 0,7236 / RF 0,7557, RF 52.709.257 byte (trùng A-30). 2026-12-04 trên cây có E: 109 file, 32,3 MB ZIP, có `sequences.txt`/`token_map.csv` (mặc định nay đọc từ `output/data`). Còn: tên thư mục thật (MSSV), `report.pdf`, quyết định kèm model (`--models`), chạy với `--strict` |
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
| B-12 | Report cuối (bản tiếng Anh, 2026-12-03): vẽ lại Hình 1, 2, 4, 5 (`fig_b1..b4`) với tiêu đề, nhãn trục, chú giải tiếng Anh | Xong (đã xác minh) | `scripts/eda_charts.py` đổi toàn bộ chuỗi trên hình sang tiếng Anh, sinh lại từ `output/data`; đã mở xem cả 4 hình; số in ra khớp report (trung vị 21/37, 6 review/user, 31 user > 50, 44,375 review SEQ) |

## Task D — Member D (`TaskD-Phong-part2`)

| ID | Task | Status | Evidence / Notes |
| --- | --- | --- | --- |
| D-01 | Implement `RandomForestClassifier` (`ari.classify.rf`), model serialization (`RANDOMFOREST`), and `ServiceLoader` registration | Done (verified) | `RandomForestClassifierTest` passed; `scripts/verify.sh` → `VERIFY OK` (2026-12-05) |
| D-02 | Run `EXP-04` (`RANDOMFOREST`) benchmarks on full dataset (10-fold CV & Holdout, `seed=42`) | Done (verified) | `output/classification/metrics.csv` & `predictions.csv`: CV Accuracy 83.39% (Macro-F1 0.7479, AUC 0.8685); Holdout Accuracy 83.80% (Macro-F1 0.7557, AUC 0.8658) |
| D-03 | Write Task D report section (`docs/report/D_rf.md`) | Done (verified) | Verified metrics against `EXP-04` in `metrics.csv` and benchmarked against `EXP-02` (J48) |
