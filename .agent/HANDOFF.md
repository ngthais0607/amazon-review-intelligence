# HANDOFF.md — Bàn giao cho phiên sau

Viết lại hoàn toàn cuối mỗi phiên (không nối thêm). Hook `SessionStart` in file này vào đầu phiên. Cập nhật lần cuối: 2026-12-03.

## Người C — C-04 đã xác minh

`TaskC-An` đã tích hợp J48, Random Forest và `WekaEvaluator` từ `dev`. C đã chạy ZeroR, J48 mặc định, lưới 9 cấu hình và các lượt ablation trên ARFF B-9/B-10. Dùng cấu hình J48 `confidenceFactor=0.25`, `minNumObj=2`, đầy đủ đặc trưng và tắt ClassBalancer. Holdout đã lưu đạt macro-F1 0,723588. Model nạp lại khớp 4.000/4.000 nhãn.

Phần bàn giao cho báo cáo tổng hợp và lệnh tái lập ở [báo cáo C](../docs/report/C_classification.md). Nhánh C-04 là `feature/c-evaluation`, PR nhắm `dev`. Các kết quả dùng ARFF còn title đã hết hiệu lực.

## Đang ở đâu

Người A (khung, CLI, config, output, đóng gói). Khung **xong và đã xác minh**. Nhánh làm việc chung là **`dev`**. `origin/dev` = `cd6f173` (PR #8 của C), gồm: B (`TaskB-Hann`), J48 của C (PR #3, vào thẳng `dev`), RF + `WekaEvaluator` của D (PR #6, vào nhầm `main` rồi về `dev` qua PR #7), sửa A-15/A-16 (`566d1a1`), C-04 report và script đánh giá của C (PR #8, đã rà, không đụng `src/`). Sau đó: Day 3 của A (`cc816a3`, `0c538e1`) và PR #9 của B (B-12: 4 hình EDA tiếng Anh, không đụng `src/`).

Trên `dev`: `VERIFY OK`, 86 test (0 lỗi, 1 bỏ qua có chủ đích trên Windows), `run` **mã 0** bằng module thật (A-20 xong, mốc gộp 1 phần phân loại), `predict` chạy được, `mine` mã 3 (chưa có E). Số liệu: `PROGRESS.md`; từng việc: `TASKS.md`.

Dữ liệu thật của B nằm ở `output/data/` và **được commit** (D-014), checksum trong `data/data_sources.md`. Kết quả EXP-02/EXP-04 của D nằm ở `output/classification/metrics.csv` (D commit).

## Làm gì tiếp (theo thứ tự)

1. Day 3 của A đã commit và push (`cc816a3`). Bản nháp report tổng `docs/report/report.docx` (A-40) **không lên git** (người dùng quyết 2026-12-03, đã thêm vào `.gitignore`); gửi file trực tiếp cho nhóm: mỗi người điền khung vàng `TODO — Owner: <mình>`. Day 3 của A xong trừ phần dính E: A-30 (`mine`), A-34 (sequence).
2. Quyết định đóng gói (A-42): model RF nặng 52,7 MB. Gói nộp có kèm `output/models/` không, hay người chấm tự chạy `run` (295 s) để sinh model? Hỏi người dùng/nhóm.
3. A-26, A-27 (`shuffle_ratio`, ai dựng `sequences.txt`): cần người dùng quyết, bàn với E. Khi E gộp: `verify.sh`, A-21, kiểm lại A-14.
4. Day 4: xem `.agent/PLAN.md` (ghép report, clean-room Java 11, ZIP, demo). Thư mục giả lập gói nộp để thử lại: dựng như mục A-30 trong `TASKS.md`.

## Việc của người dùng (agent không làm được)

- Báo D: viết unit test cho `RandomForestClassifier` và `WekaEvaluator`; không commit `output/classification` (file chỉ nối thêm, sẽ phình); `model_bytes` trống vì chạy qua `evaluate`, lấy dung lượng bằng `run`/`train`; EXP-05 còn thiếu (C đã chạy EXP-03); recall NonPositive của RF chỉ 0,505.
- Báo C: `scripts/j48_replay_ratings.py` mô tả `--help` tiếng Việt có dấu, lỗi `UnicodeEncodeError` khi output là pipe/file (quy ước: console ASCII). Báo B: script này chèn code vào một dòng cố định của `Preprocessor.java`; sửa dòng đó thì script dừng.
- Báo B: commit `c30437e` (PR #9) xóa docstring đầu `scripts/eda_charts.py` (input, output, lệnh chạy); nên đưa lại.
- Báo D, nhóm về bảng nghĩa cột thời gian mới trong `CONTRACTS.md` (A-16).
- Nhắc cả nhóm: PR chọn base `dev`, không phải `main` (PR #8 của C đã làm đúng).
- Gửi `docs/CONTRACTS.md` cho nhóm (A-09); lưu ý mục ARFF đã đổi (bỏ title) và mục `data_profile.json`.
- Nhắc E chốt `Xbox 360 Kinect` (37 review, đang vào `Other`) và gộp `SequenceMiner` qua PR vào `dev`.
- Nhắc C, D: ghi việc của mình vào `TASKS.md`/`PROGRESS.md` theo mục riêng, không chèn giữa bảng của A.

## Việc còn lại của C, D, E (rà 2026-12-03, theo `docs/REQUIREMENTS.md` và doc phân công)

**C** (C-01…C-04 xong, report `docs/report/C_classification.md` xong):
- Sửa `scripts/j48_replay_ratings.py`: mô tả `--help` tiếng Việt có dấu gây `UnicodeEncodeError` khi output là pipe/file.
- Tùy chọn: EXP-06 cho thấy ClassBalancer tăng macro-F1 (0,7299 so với 0,7277) và recall NonPositive (0,71 so với 0,52), nhưng cấu hình chốt vẫn tắt ClassBalancer. Report nên nói rõ lý do giữ hay đổi.

**D** (RF, `WekaEvaluator`, EXP-02/EXP-04 đã có):
- R11: EXP-05, tinh chỉnh RF `numIterations` × `maxDepth` trên 3-fold (theo `docs/EXPERIMENTS.md`), rồi chạy 10-fold cho cấu hình chọn.
- R13 phần RF: ablation có/không ClassBalancer, bỏ 3 sao (C đã làm cho J48).
- Error analysis trên holdout (doc phân công): ví dụ review bị đoán sai, nhất là NonPositive (recall RF chỉ 0,505).
- Phần report của D (`docs/report/` chưa có file của D).
- Unit test cho `RandomForestClassifier` và `WekaEvaluator`.
- Cập nhật R11, R12 trong `docs/REQUIREMENTS.md` (đang ghi "Chưa làm").
- Không commit `output/classification/` (file chỉ nối thêm).

**E** (chưa có gì trên `dev`):
- Chốt với A: A-26 (`shuffle_ratio` điền bằng cách nào) và A-27 (ai dựng `sequences.txt`/`token_map.csv` từ `output/data/seq_reviews.jsonl`).
- Chốt `Xbox 360 Kinect` (37 review đang vào Other); nếu đổi thì B chạy lại `preprocess`.
- R14: `SequenceMiner` (PrefixSpan tự cài, support theo user), đăng ký `META-INF/services/ari.core.SequenceMiner`, khớp `fixtures/toy_expected_patterns.csv` (18 pattern).
- R15: sweep `minSupport` × `maxLength` và baseline xáo trộn (SEQ-01..03).
- Đưa `docs/SEQUENCE_DESIGN.md` vào repo (CONTRACTS đang trỏ tới file này) và viết phần report của E.
- PR chọn base `dev`.

## Việc của Người C, D (để người ghép biết)

- C: lệnh ZeroR `java -cp target/datamining.jar ari.classify.j48.ZeroRBaseline fixtures/train.arff`; `ZeroRBaseline.main` dùng `new AppConfig()`, không đọc config. `TextPipelineFactory` và `RandomForestClassifier` ép `config.seed` từ `long` sang `int`.
- D: `WekaEvaluator.crossValidate` bỏ qua đối tượng classifier truyền vào, tạo mới mỗi fold qua `Modules.classifier(kind, config)`. `holdout` gọi `predict` 3 lần để lấy thời gian trung bình (tốn gấp 3).

## Lỗi và rủi ro tồn đọng

| Mục | Mô tả |
| --- | --- |
| D chưa có test | RF và Evaluator chỉ được kiểm gián tiếp qua `verify.sh` (`run` mã 0 trên fixture) |
| Nghĩa cột thời gian | Đã ghi vào `CONTRACTS.md` (A-16); report vẫn phải nhớ: `train_ms` dòng CV là tổng mọi fold, không so thẳng với holdout |
| `output/` được commit | Người dùng quyết giữ (D-014). Câu trong `.claude/rules/agent-workflow.md` chưa sửa (cần người dùng xác nhận). Gói nộp vẫn không có file raw (`data/raw/`) |
| Line ending `output/data` | `.gitattributes` giữ LF. Máy Windows checkout trước khi có file này: xóa `output/data` rồi checkout lại |
| Test bỏ qua trên Windows | `JsonlReaderTest` kiểm quyền đọc file tự bỏ qua; 86 test = 85 qua + 1 bỏ qua |
| Dương tính giả của hook | Lệnh Bash chứa chữ của lệnh git ghi (kể cả `git branch -a`) bị chặn; chỉ `status`/`diff`/`log`/`show`/`archive` dùng được |
| Link gãy | `docs/CONTRACTS.md` nhắc `docs/SEQUENCE_DESIGN.md` (E viết) |
| Java 11 | Jar chỉ chạy thử với JDK 21 |
| Giả định chưa có xác nhận | Sequence Mining bắt buộc; Weka là framework hợp lệ (`docs/REQUIREMENTS.md`) |

## Bẫy môi trường

- `mvn` không có trên PATH: dùng `verify.sh`, script tự tìm wrapper trong `~/.m2/wrapper`.
- **Trong PowerShell, `bash` là WSL** (`C:\WINDOWS\system32` đứng trước Git trong PATH máy), không thấy `~/.m2` nên báo `khong tim thay mvn`. Từ PowerShell gọi: `& "C:\Program Files\Git\bin\bash.exe" scripts/verify.sh`. Công cụ Bash của agent đã là Git Bash.
- `verify.sh` đã chạy được khi thư mục gốc project có dấu cách (A-15, 2026-12-03).
- **Luôn `git fetch origin` trước khi kết luận nhánh nào có gì** (ref `origin/*` trên máy có thể cũ; phiên 2026-12-03 đã kết luận sai vì vậy). `git fetch` không bị hook chặn.
- Kiểm một commit chưa checkout: `git archive <commit> | tar -x -C <thư mục tạm không dấu cách>` rồi chạy `verify.sh` ở đó.
- `gh` chưa cài, agent không đọc được PR trên GitHub; người dùng gửi ảnh chụp.
- Sửa file trong `.claude/`, `pom.xml`, `src/main/java/ari/core/` bật hộp hỏi xác nhận. Sửa code B–E bị chặn hẳn (máy A).
- Console Windows: message in ra phải ASCII.

## Kiểm lại đầu phiên (đối chiếu tài liệu với code)

```
bash scripts/verify.sh
python scripts/test_guard.py
```
Kỳ vọng trên `dev` (`cd6f173`): `VERIFY OK`, 86 test (0 lỗi, 1 bỏ qua trên Windows), `profile` 0, `run` 0, `mine` 3 do thiếu E; `GUARD OK` (25 ca). Khác đi nghĩa là tài liệu đã cũ hoặc có thêm PR đã gộp: ghi vào `PROGRESS.md` rồi cập nhật `TASKS.md`.
