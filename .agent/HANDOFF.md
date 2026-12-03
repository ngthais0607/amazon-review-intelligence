# HANDOFF.md — Bàn giao cho phiên sau

Viết lại hoàn toàn cuối mỗi phiên (không nối thêm). Hook `SessionStart` in file này vào đầu phiên. Cập nhật lần cuối: 2026-12-01.

## Đang ở đâu

Người A (khung, CLI, config, output, đóng gói). Khung **xong và đã xác minh** (35 test qua, jar chạy, mã thoát đúng). Mọi lệnh cần module của B–E vẫn dừng ở mã 3 vì B–E chưa có code. Số liệu và bằng chứng: `PROGRESS.md`; từng việc: `TASKS.md`.

**Máy B (`ARI_ROLE=B`, nhánh TaskB-Hann), 2026-12-02:** Task B xong phần code và report: `ari.data` (`profile`, `preprocess`, 80 test), dữ liệu thật ở `output/data/` (checksum trong `data/data_sources.md`), report `docs/report/B_data.md` + hình `docs/report/figures/` (sinh lại bằng `scripts/eda_charts.py`, cần matplotlib). 2026-12-03 (B-12): 4 hình EDA đã vẽ lại bằng tiếng Anh cho report cuối (Hình 1, 2, 4, 5 = `fig_b1..b4`); A chèn lại ảnh. Còn treo: E chốt `Xbox 360 Kinect` (37 review, đang Other); `output/` đang bị commit (commit `1b6c80f`, trái Tầng 3, chờ người dùng/nhóm quyết); A ghép report. Xem `TASKS.md`.

## Làm gì tiếp (theo thứ tự)

1. Chờ B–E. Khi có code của ai đó trong `src/main/java/ari/...`: chạy `bash scripts/verify.sh`, đối chiếu `META-INF/services`, rồi xử lý A-13/A-14/A-20..22.
2. Day 3–4: xem `.agent/PLAN.md`.

## Việc của người dùng (agent không làm được)

- `git init`, commit đầu, nhánh `develop`, push.
- Gửi `docs/CONTRACTS.md` cho nhóm.

## Lỗi và rủi ro tồn đọng

| Mục | Mô tả |
| --- | --- |
| Bẫy ServiceLoader | Khi B–E có module thật, `Modules` lấy cài đặt **đầu tiên** thấy được; `CliTest` có thể chạy model thật (chậm hơn nhưng vẫn đúng). Muốn test luôn dùng module giả phải đổi `ari.core.Modules` (hỏi người dùng, đây là đụng `ari.core`) |
| Dương tính giả của hook | Lệnh Bash chỉ chứa chữ của một lệnh git ghi cũng bị chặn. Đưa chuỗi thử vào file và ghép chuỗi (xem `scripts/test_guard.py`) |
| Link gãy có sẵn | `docs/CONTRACTS.md` nhắc `docs/SEQUENCE_DESIGN.md` nhưng file không tồn tại (có vẻ là tài liệu E sẽ viết). Hỏi nhóm/E, đừng tự bịa nội dung |
| Java 11 | Jar mới chạy thử với JDK 21; chưa thử Java 11 |
| Giả định chưa có xác nhận | Sequence Mining bắt buộc; Weka là framework hợp lệ (`docs/REQUIREMENTS.md`) |

## Bẫy môi trường

- `mvn` không có trên PATH: dùng `bash scripts/verify.sh` (tự tìm wrapper trong `~/.m2/wrapper`), hoặc gọi `mvn.cmd` của wrapper với `JAVA_HOME` = JDK 21.
- Sửa file trong `.claude/`, `pom.xml`, `src/main/java/ari/core/` sẽ bật hộp hỏi xác nhận (đúng thiết kế). Sửa code B–E bị chặn hẳn.
- Console Windows: message in ra phải ASCII.

## Kiểm lại đầu phiên (đối chiếu tài liệu với code)

```
bash scripts/verify.sh
python scripts/test_guard.py
```
Kỳ vọng hiện tại: `VERIFY OK` (80 test trên nhánh TaskB-Hann, `profile` mã 0; 35 test và `profile` mã 3 nếu chưa gộp `ari.data`; `run`/`mine` mã 3 do thiếu module) và `GUARD OK`. Khác đi nghĩa là tài liệu đã cũ hoặc B–E đã gộp: ghi vào `PROGRESS.md` rồi cập nhật `TASKS.md`.
