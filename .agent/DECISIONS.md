# DECISIONS.md — Quyết định kỹ thuật và lý do

Chỉ thêm vào cuối, không sửa lịch sử. Đổi quyết định cũ: thêm mục mới ghi `Thay thế D-0xx` và đổi trạng thái mục cũ thành `Bị thay thế`. Trạng thái: `Đã chốt`, `Đề xuất` (chờ người dùng đồng ý), `Bị thay thế`.

Mẫu: `D-0xx | Tiêu đề | Trạng thái | Ngày` → Bối cảnh, Quyết định, Lý do, Hệ quả.

Các mục D-001 đến D-009 ghi lại quyết định **đã có sẵn trong code/tài liệu** lúc lập hệ thống này (2026-12-01); lý do lấy từ `CLAUDE.md`, `docs/REQUIREMENTS.md` và code, không phải bổ sung mới.

---

## D-001 | Dùng Weka như framework, không tự cài classifier | Đã chốt (giả định chờ instructor)
- Quyết định: J48 và Random Forest gọi Weka; chỉ PrefixSpan tự cài.
- Lý do: giả định mặc định của Master Plan (`docs/REQUIREMENTS.md`, hàng "From scratch").
- Hệ quả: nếu instructor trả lời khác, họp lại scope; tự cài cây đơn giản, Weka làm đối chứng.

## D-002 | Gắn module B–E bằng ServiceLoader | Đã chốt
- Quyết định: `ari.core.Modules` tìm cài đặt qua `ServiceLoader`; thành viên thêm một dòng vào `META-INF/services/ari.core.<Interface>`. Không sửa `Cli.java`.
- Lý do: 5 người làm song song, CLI không phụ thuộc compile-time vào code của B–E; thiếu module chỉ báo mã 3 rõ ràng.
- Hệ quả: khi có cả module giả (test) và thật, `Modules` lấy cài đặt đầu tiên khớp; xem bẫy trong `HANDOFF.md`.

## D-003 | Parser tham số tự viết (`ari.cli.Args`) | Đã chốt
- Lý do: tránh thêm thư viện vào fat jar; hành vi lỗi kiểm soát được (mã thoát 1, message rõ).

## D-004 | Mục tiêu biên dịch Java 11 | Đã chốt (giả định về máy chấm)
- Quyết định: `maven.compiler.release` = 11 dù máy dev dùng JDK 21.
- Lý do: giả định máy chấm dùng Java 11; đổi một dòng trong `pom.xml` nếu khác.

## D-005 | Khóa cứng Weka `weka-stable` 3.8.6 | Đã chốt
- Lý do: kết quả tái lập được; chỉ đổi khi `mvn` không resolve, và khi đó khóa lại một phiên bản duy nhất.
- Đã xác minh: `mvn clean verify` resolve được 3.8.6 (2026-12-01).

## D-006 | Tên file model không đuôi: `DECISIONTREE`, `RANDOMFOREST` | Đã chốt
- Nơi định nghĩa: `ModelKind.fileName`. Đổi thì sửa một chỗ đó và `docs/CONTRACTS.md`.

## D-007 | Config: gộp lên mặc định, từ chối khóa lạ | Đã chốt
- Quyết định: `ConfigLoader` bật FAIL_ON_UNKNOWN_PROPERTIES; `--set khóa=giá trị` và `--seed` ghi đè.
- Lý do: gõ sai khóa phải lỗi to (mã 1) thay vì bị bỏ qua âm thầm, vì kết quả thí nghiệm phụ thuộc config.
- Hệ quả: `AppConfig` và `config/config.json` phải đồng bộ (`ConfigLoaderTest.projectConfigMatchesDefaults`).

## D-008 | Mã thoát 0/1/2/3 và `AppException` | Đã chốt
- 1 tham số/config, 2 file/schema, 3 runtime (gồm "module chưa có"). Message tiếng Anh không dấu vì console Windows.

## D-009 | `A` ghi `metrics.csv` / `predictions.csv` / `patterns.csv` | Đã chốt
- Quyết định: `ari.io.ResultFiles` ghi các file kết quả; D chỉ điền `EvalResult`; `metrics.csv` ghi nối thêm.
- Lý do: một chỗ giữ đúng cột contract, D không phải viết exporter riêng.

## D-010 | Hệ thống tài liệu bàn giao cho agent | Bị thay thế bởi D-013 | 2026-12-01
- Quyết định: `AGENTS.md` ở gốc (điểm vào); ngữ cảnh ổn định ở `.agent/` (ARCHITECTURE, PLAN, DECISIONS); trạng thái thay đổi mỗi phiên ở `.agent/` (TASKS, PROGRESS, HANDOFF). `docs/CONTRACTS.md` và `docs/REQUIREMENTS.md` giữ nguyên chỗ cũ. Xem cây thư mục ở `.agent/README.md`.
- Lý do: tách file ít đổi khỏi file đổi mỗi phiên để agent biết file nào phải cập nhật, diff gọn; gốc repo không bị rối.
- Hệ quả: `CLAUDE.md` và `.claude/rules/agent-workflow.md` trỏ tới đây; Tầng 1 của rules không còn giữ bảng trạng thái riêng (chỉ một nguồn sự thật: `.agent/`).

## D-011 | Harness thực thi ba tầng bằng hook | Đã chốt (theo yêu cầu người dùng) | 2026-12-01
- Quyết định: `.claude/settings.json` + `.claude/hooks/guard.py` (chặn git ghi và sửa code B–E, hỏi trước khi sửa `ari.core`, `pom.xml`, `.claude/`), `status.py` in `HANDOFF.md` đầu phiên, `scripts/verify.sh` kiểm một lệnh.
- Hạn chế đã biết: regex git ghi cũng chặn lệnh shell chỉ *nhắc* tới lệnh git ghi trong văn bản (dương tính giả). Hook lỗi thì cho qua, không chặn việc.
- Kiểm: `python scripts/test_guard.py` (19 ca).

## D-012 | Agent không chạy git ghi | Đã chốt (CLAUDE.md) 
- Người dùng làm mọi thao tác ghi (commit, push, tạo nhánh, gộp PR). Agent chỉ đọc (`status`, `diff`, `log`). Cập nhật 2026-12-02: repo đã là git repository, có remote trên GitHub.

## D-013 | Gom toàn bộ tài liệu agent vào thư mục `.agent/` | Đã chốt (theo yêu cầu người dùng) | 2026-12-01
- Thay thế D-010 (bố cục `docs/context/` + `docs/state/` + `AGENTS.md` ở gốc, hiện sai nơi).
- Quyết định: 8 file phẳng trong `.agent/`: `AGENTS`, `README` (mục lục), `ARCHITECTURE`, `PLAN`, `DECISIONS` (ổn định), `TASKS`, `PROGRESS`, `HANDOFF` (đổi mỗi phiên). `docs/CONTRACTS.md` và `docs/REQUIREMENTS.md` giữ nguyên. Ở gốc chỉ còn `AGENTS.md` ngắn trỏ vào `.agent/AGENTS.md`.
- Lý do: người dùng muốn một thư mục duy nhất; gốc repo gọn. Giữ `AGENTS.md` mỏng ở gốc vì nhiều công cụ agent chỉ tự tìm file đó ở gốc.
- Hệ quả: không còn phân thư mục theo "ổn định/đổi mỗi phiên"; phân biệt bằng mục lục trong `.agent/README.md`. Hook `status.py` đọc `.agent/HANDOFF.md`.

## D-014 | Commit thư mục `output/` (dữ liệu đã xử lý của B) | Đã chốt (theo quyết định người dùng) | 2026-12-02
- Bối cảnh: nhánh TaskB-Hann của B (commit `1b6c80f`) bỏ `output/` khỏi `.gitignore` và commit `output/data/*` (`train.arff`, `test.arff`, `seq_reviews.jsonl`, manifest, `data_profile.json`) cùng `output/logs/config.used.json`. Tầng 3 của `.claude/rules/agent-workflow.md` ghi "không commit `target/`, `output/`".
- Quyết định: người dùng chọn giữ. `output/` được commit; `target/` vẫn không commit; file raw (`data/raw/`) vẫn không commit và không vào gói nộp.
- Lý do: C, D, E cần đúng bộ dữ liệu B đã sinh (checksum trong `data/data_sources.md`) mà không phải tải raw (~800 MB) và chạy lại `preprocess`.
- Hệ quả: các lần chạy CLI ghi vào `output/` (`run.log`, `config.used.json`, model, `metrics.csv`) sẽ hiện trong `git status`; chỉ commit file kết quả chủ đích. Câu Tầng 3 trong `.claude/rules/agent-workflow.md` cần sửa thành "không commit `target/`, file raw" (sửa `.claude/` cần người dùng xác nhận, chưa làm).

## D-015 | Giữ nguyên byte (LF) cho `output/data/` bằng `.gitattributes` | Đã chốt (theo yêu cầu người dùng) | 2026-12-02
- Bối cảnh: sau D-014, `output/data/*` nằm trong repo dạng LF, khớp SHA-256 trong `data/data_sources.md`. Git trên Windows (`core.autocrlf=true`) checkout ra CRLF nên checksum lệch; Weka đọc hai bản ra cùng dữ liệu.
- Quyết định: `.gitattributes` ở gốc có `output/data/** -text`: Git không đổi line ending cho các file này trên mọi máy.
- Lý do: checksum là bằng chứng tái lập (B-6, freeze M2); một quy tắc trong repo thay vì nhắc từng người chỉnh `core.autocrlf`.
- Hệ quả: máy đã checkout trước khi có `.gitattributes` phải lấy lại `output/data` một lần. Phạm vi chỉ `output/data/`; `fixtures/` và mã nguồn giữ hành vi cũ.
