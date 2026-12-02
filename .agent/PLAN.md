# PLAN.md — Lộ trình phát triển

Nguồn: Master Plan v1.1 và doc "Phân công 5 người" (tóm tắt trong `CLAUDE.md`, `docs/REQUIREMENTS.md`). Kế hoạch 4 ngày, 5 người. Trạng thái từng việc nằm ở `.agent/TASKS.md`, không lặp lại ở đây. Ngày thực tế của Day 1–4 do nhóm chốt; file này chỉ giữ thứ tự và mốc.

## Mốc

| Mốc | Khi nào | Điều kiện đạt | Chủ |
| --- | --- | --- | --- |
| M0 Khung | Day 1 | Build, CLI, config, output, interface `ari.core`, fixtures, `docs/CONTRACTS.md` | A |
| M1 Gộp 1 | Day 2 | B–E đăng ký module thật; `run --train fixtures/train.arff --test fixtures/test.arff` chạy bằng module thật | A gộp, B–E cung cấp |
| M2 Gộp 2 / freeze | Day 3 | `mvn clean package`; `metrics.csv` khớp `config.used.json`; số liệu đóng băng | A + cả nhóm |
| M3 Nộp | Day 4 | Report ghép, clean-room test, ZIP, mock demo | A + cả nhóm |

## Theo ngày (phần của A)

**Day 1 — Khung.** Xong về code (xem `PROGRESS.md`). Còn: `git init`, nhánh `develop`, push (người dùng làm); gửi `docs/CONTRACTS.md` cho nhóm.

**Day 2 — Gộp M1.**
1. Sửa lỗi `Cli.mine` / `config.used.json` (nên làm sớm, trước khi E đo sweep).
2. Khi B đăng ký `DataPipeline`: xóa `CliTest.missingModuleIsRuntimeError`.
3. Nhận code B–E; kiểm `CliTest` khi cả module giả và thật cùng có trong classpath (`Modules` lấy cài đặt đầu tiên).
4. Chạy `run` bằng module thật; thêm test robustness CLI nếu gộp phát sinh lỗi.

**Day 3 — Đóng gói và freeze M2.**
1. `mvn clean package`; chạy `run`, `predict`, `mine` qua jar với đường dẫn tương đối, tuyệt đối, có dấu cách; kiểm dung lượng model `RANDOMFOREST`.
2. Viết `data_sources.md` (cùng B); phần report về kiến trúc và CLI.
3. Freeze: đối chiếu `metrics.csv` với `config.used.json`.

**Day 4 — Nộp M3.**
1. Ghép report từ 5 phần.
2. Clean-room test trên máy khác (thư mục có dấu cách, đúng Java của máy chấm).
3. ZIP `MemberIDs_Names/`: `report.pdf` + `code/` (jar, source, fixtures, `train.arff`/`test.arff`, `sequences.txt`, manifest, README, `config/config.json`); **không** có file raw.
4. Mock demo; nộp.

## Phần của B–E (để A biết điểm nối)

| Người | Giao cho A | Điểm nối |
| --- | --- | --- |
| B | `DataPipeline`, `train.arff`/`test.arff`, `seq_reviews.jsonl`, manifest, phần report dữ liệu (`docs/report/B_data.md`) | `ari.core.DataPipeline`; schema ARFF và subset SEQ trong `CONTRACTS.md` |
| C | `PipelineFactory`, J48 `ReviewClassifier` (`DECISIONTREE`) | `ari.core.PipelineFactory`, `ReviewClassifier` |
| D | RF `ReviewClassifier` (`RANDOMFOREST`), `Evaluator` | `ari.core.Evaluator`, `EvalResult` (tên cột metric) |
| E | `SequenceMiner` (PrefixSpan + baseline xáo trộn), `sequences.txt`, `token_map.csv` (từ `seq_reviews.jsonl` của B; nhóm chốt 2026-12-02) | `ari.core.SequenceMiner`, `Pattern` |

Mỗi người thêm một dòng vào `META-INF/services/ari.core.<Interface>`; A không sửa `Cli.java`.

## Ngoài phạm vi

Theo `docs/REQUIREMENTS.md`: đánh giá tách theo user, PR-AUC, nhiều seed, stability, scalability, memory benchmark, CI, branch protection, checksum.

## Rủi ro đã biết

- Weka đòi `Add-Opens` trên Java 17+: đã đặt trong manifest jar; máy chấm dùng Java 11 theo giả định, chưa xác minh.
- Kích thước model `RANDOMFOREST` có thể lớn, chưa đo (cần RF thật).
- Giả định "Sequence Mining bắt buộc", "framework không phải tự cài classifier" chưa có xác nhận của instructor (`docs/REQUIREMENTS.md`).
