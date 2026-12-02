# HANDOFF.md — Bàn giao cho phiên sau

Viết lại hoàn toàn cuối mỗi phiên (không nối thêm). Hook `SessionStart` in file này vào đầu phiên. Cập nhật lần cuối: 2026-12-02.

## Đang ở đâu

Người A (khung, CLI, config, output, đóng gói). Khung **xong và đã xác minh**. Nhánh làm việc chung là **`dev`** (tách từ `main` ở `511213a`). `main` có PR #1, #2 của C. Nhánh `TaskB-Hann` của B **đã gộp vào `dev`** (`5de53b7`, đã push): `VERIFY OK`, 84 test, 0 lỗi, 1 bỏ qua có chủ đích (A-25). Số liệu: `PROGRESS.md`; từng việc: `TASKS.md`.

Module thật trên cây đã gộp: `PipelineFactory` (C, `TextPipelineFactory`), `DataPipeline` (B, `AmazonDataPipeline`: `profile` và `preprocess` mã 0). PR #3 đăng ký `ReviewClassifier` cho J48. Các module còn thiếu trên bản tích hợp PR là `Evaluator`, RF (D) và `SequenceMiner` (E). Vì vậy `run`/`mine` vẫn mã 3.

Dữ liệu thật của B nằm ở `output/data/` và **được commit** (người dùng quyết giữ, D-014), checksum trong `data/data_sources.md`. Report của B: `docs/report/B_data.md` + `docs/report/figures/`.

## Làm gì tiếp (theo thứ tự)

1. Hai khoảng trống phát hiện khi rà `dev`: A-26 (`shuffle_ratio` không có đường điền), A-27 (chưa có gì dựng `sequences.txt`). Cần người dùng quyết, bàn với E. A-28 (CRLF) đã sửa bằng `.gitattributes`, chờ commit.
2. **PR #3 (J48):** đích là `dev`. Đã đồng bộ và chạy `bash scripts/verify.sh` với J48 thật: 85 test qua, 1 bỏ qua trên Windows. Việc chính là A-14: `Modules.classifier` lấy cài đặt **đầu tiên** trong ServiceLoader; `target/classes` (module thật) thường đứng trước `target/test-classes` (module giả), nên `CliTest` có thể chạy J48 thật. Kiểm test còn đúng và còn nhanh không.
3. Nhắc C, D dùng ARFF mới của B (đã bỏ title khỏi `review_text`, B-9); số liệu thí nghiệm cũ trên ARFF cũ không dùng được.
4. Chờ D, E. Khi có code: `verify.sh`, đối chiếu `META-INF/services`, rồi A-14, A-20, A-21.
5. Day 3–4: xem `.agent/PLAN.md`. A-32 (`data_sources.md`) phần lớn B đã viết ở `data/data_sources.md`; A chỉ cần rà lại.

## Việc của người dùng (agent không làm được)

- Gửi lưu ý cho C, D, E (bản tóm tắt trong tin nhắn phiên 2026-12-02): dùng `dev` làm gốc, ARFF mới, file service `ReviewClassifier` dùng chung C/D, không commit `output/logs`, `output/models`, `output/classification`.
- Rà tab Files changed của PR #3 trước khi gộp vào `dev`.
- Gửi `docs/CONTRACTS.md` cho nhóm (A-09); lưu ý mục ARFF đã đổi (bỏ title) và mục `data_profile.json` mới.
- Nhắc E chốt `Xbox 360 Kinect` (37 review, đang vào `Other`) và viết `docs/SEQUENCE_DESIGN.md` (CONTRACTS còn nhắc file này).
- Nhắc C, B: ghi việc của mình vào `TASKS.md`/`PROGRESS.md` theo mục riêng, không chèn giữa bảng của A (B đã làm đúng).

## Việc của Người C (để người ghép biết)

- C-01 pipeline và C-02 ZeroR đã gộp vào `main` và đã xác minh. Lệnh chạy ZeroR: `java -cp target/datamining.jar ari.classify.j48.ZeroRBaseline fixtures/train.arff`.
- Phần J48 dùng cặp ARFF B-9/B-10 đã bỏ title. Chọn cấu hình theo macro-F1. Khi gộp RF, giữ cả hai dòng đăng ký J48 và RF trong `META-INF/services/ari.core.ReviewClassifier`.
- `ZeroRBaseline.main` dùng `new AppConfig()` (mặc định), không đọc `config/config.json`; `--set`, `--seed` không có tác dụng với nó.
- `TextPipelineFactory` ép `config.seed` từ `long` sang `int` khi `setSeed`; chỉ cần để ý nếu seed lớn.

## Lỗi và rủi ro tồn đọng

| Mục | Mô tả |
| --- | --- |
| Bẫy ServiceLoader (A-14) | Xem bước 2. Muốn test luôn dùng module giả phải đổi `ari.core.Modules` (hỏi người dùng, đụng `ari.core`) |
| `output/` được commit | Trái câu cũ ở Tầng 3; người dùng quyết giữ (D-014). Câu trong `.claude/rules/agent-workflow.md` chưa sửa (sửa `.claude/` cần người dùng xác nhận). Gói nộp vẫn không được có file raw (`data/raw/`) |
| Line ending `output/data` | `.gitattributes` giữ LF. Máy Windows đã checkout trước khi có file này vẫn giữ bản CRLF: xóa các file trong `output/data` rồi checkout lại thư mục đó (người dùng làm) |
| Test bỏ qua trên Windows | `JsonlReaderTest` kiểm file không có quyền đọc tự bỏ qua vì Windows không đặt được; 84 test = 83 qua + 1 bỏ qua |
| Dương tính giả của hook | Lệnh Bash chỉ chứa chữ của một lệnh git ghi cũng bị chặn; chỉ `status`/`diff`/`log` được dùng. Đưa chuỗi vào file script rồi chạy |
| Link gãy | `docs/CONTRACTS.md` nhắc `docs/SEQUENCE_DESIGN.md` (E sẽ viết); bảng `platform_group` tạm ghi ở `data/data_sources.md` |
| Java 11 | Jar mới chạy thử với JDK 21; chưa thử Java 11 |
| Giả định chưa có xác nhận | Sequence Mining bắt buộc; Weka là framework hợp lệ (`docs/REQUIREMENTS.md`) |

## Bẫy môi trường

- `mvn` không có trên PATH: dùng `bash scripts/verify.sh` (tự tìm wrapper trong `~/.m2/wrapper`).
- `gh` chưa cài, agent không đọc được PR trên GitHub; người dùng gửi ảnh chụp.
- Sửa file trong `.claude/`, `pom.xml`, `src/main/java/ari/core/` bật hộp hỏi xác nhận. Sửa code B–E bị chặn hẳn (máy A, `ARI_ROLE` mặc định A).
- Console Windows: message in ra phải ASCII.

## Kiểm lại đầu phiên (đối chiếu tài liệu với code)

```
bash scripts/verify.sh
python scripts/test_guard.py
```
Kỳ vọng trên `dev` sau khi gộp B: `VERIFY OK`, 84 test (0 lỗi, 1 bỏ qua trên Windows), `profile` mã 0, `run`/`mine` mã 3 do thiếu module; `GUARD OK` (25 ca). Khác đi nghĩa là tài liệu đã cũ hoặc có thêm PR đã gộp: ghi vào `PROGRESS.md` rồi cập nhật `TASKS.md`.
