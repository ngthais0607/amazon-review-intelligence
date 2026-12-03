# AGENTS.md — Quy tắc và hướng dẫn cho AI Coding Agent

Dành cho mọi agent làm việc trên repo này (Claude Code, Codex, Cursor, ...). Người dùng đóng vai **Người A** của đồ án 5 người; phạm vi của A và ranh giới với B–E nằm ở `.agent/ARCHITECTURE.md`.

`CLAUDE.md` là bản gốc quy ước của repo và vẫn đúng. File này **không thay thế** nó mà bổ sung quy trình giữ ngữ cảnh giữa các phiên. Nếu hai file mâu thuẫn, dừng lại và hỏi người dùng.

Bố cục (chi tiết ở `.agent/README.md`): toàn bộ tài liệu cho agent nằm trong `.agent/`; `docs/CONTRACTS.md` và `docs/REQUIREMENTS.md` là tài liệu của dự án, giữ nguyên chỗ cũ. Subagent: `.claude/agents/` (`ari-dev`, `ari-reviewer`, `ari-verifier`).

## 1. Đầu mỗi phiên (bắt buộc, theo thứ tự)

1. Đọc `.agent/HANDOFF.md`: trạng thái bàn giao, lỗi tồn đọng, việc tiếp theo.
2. Đọc `.agent/PROGRESS.md` (tiến độ thật, bằng chứng) và `.agent/TASKS.md` (việc nào đã xác minh, việc nào chưa).
3. Đọc `.agent/ARCHITECTURE.md` và `.agent/DECISIONS.md` trước khi đụng vào cấu trúc hoặc interface. `.agent/PLAN.md` cho lộ trình và mốc.
4. **Đối chiếu với source code hiện tại**, không tin tài liệu một cách mù quáng:
   - `bash scripts/verify.sh` (build, 39 test, smoke test jar). Nếu kết quả khác `.agent/PROGRESS.md`, tài liệu đã cũ: sửa tài liệu trước khi làm việc khác.
   - `src/main/resources/META-INF/services/*`: xem B–E đã đăng ký module thật chưa.
   - `git status` và `git diff` nếu repo đã có git (hiện chưa; xem `.agent/HANDOFF.md`).
5. Ghi một dòng "phiên bắt đầu" vào `.agent/PROGRESS.md` (nhật ký phiên) kèm kết quả đối chiếu: khớp hay lệch.

## 2. Trong phiên

- Một việc một lần, theo `.agent/TASKS.md`. Việc không có trong `.agent/TASKS.md` thì thêm vào trước khi làm.
- Sửa code theo "Quy ước code" bên dưới và ranh giới ba tầng ở `.claude/rules/agent-workflow.md` (hook trong `.claude/settings.json` thực thi: chặn git ghi và code của B–E, hỏi trước khi sửa `ari.core`, `pom.xml`, `.claude/`).
- **Không tự ý thay đổi kiến trúc.** Kiến trúc hiện tại là `.agent/ARCHITECTURE.md` + `.agent/DECISIONS.md`. Muốn đổi: viết đề xuất vào `.agent/DECISIONS.md` (trạng thái `Đề xuất`), nêu lý do và tác động, rồi **hỏi người dùng**; chỉ làm khi được đồng ý.
- Đổi interface `ari.core`, schema ARFF, cột CSV, tên file output: cập nhật `docs/CONTRACTS.md` trong cùng thay đổi và ghi `.agent/DECISIONS.md`.

## 3. Cuối mỗi việc (bắt buộc)

Chạy kiểm chứng rồi cập nhật tài liệu **trước khi báo xong**:

| File | Cập nhật gì |
| --- | --- |
| `.agent/TASKS.md` | Trạng thái việc vừa làm, kèm bằng chứng (lệnh đã chạy, kết quả) |
| `.agent/PROGRESS.md` | Thay đổi đã làm (file nào), kết quả kiểm thử thật (số test, lệnh), việc tiếp theo |
| `.agent/HANDOFF.md` | Viết lại cho đúng hiện tại: lỗi tồn đọng, bước kế tiếp, bẫy cần tránh |
| `.agent/DECISIONS.md` | Mọi quyết định kỹ thuật mới hoặc đổi hướng, kèm lý do |
| `.agent/ARCHITECTURE.md` | Chỉ khi cấu trúc thật sự đổi (và đã được người dùng đồng ý) |

Nếu phiên bị ngắt giữa chừng, `.agent/HANDOFF.md` phải đủ để agent khác làm tiếp mà không hỏi lại.

## 4. Định nghĩa "hoàn thành" (không đánh dấu khống)

Một việc chỉ được đánh dấu `Xong` khi **đã xác minh bằng chạy thật** trong phiên này hoặc có bằng chứng ghi rõ ngày:

- Code: `mvn clean verify` qua, không bỏ test, không nới test cho qua.
- Hành vi CLI: đã chạy `java -jar target/datamining.jar ...` và quan sát đúng mã thoát và output.
- Tài liệu hoặc thiết kế: đã đối chiếu với source.

Dùng đúng các trạng thái trong `.agent/TASKS.md`: `Xong (đã xác minh)`, `Đã viết, chưa xác minh`, `Đang làm`, `Chưa làm`, `Bị chặn`. Chức năng cần module của B–E mà module chưa có thì **không** được tính là xong, kể cả khi test dùng module giả qua.

Không bịa kết quả: không ghi số test, độ chính xác, thời gian chạy mà mình chưa chạy ra. Không tìm được bằng chứng thì ghi "chưa xác minh".

## 5. Quy ước code (rút từ CLAUDE.md)

- Java 11 (`maven.compiler.release` = 11), Weka `weka-stable` 3.8.6 khóa cứng, Jackson 2.17.2, JUnit 5. Không thêm thư viện ngoài khi chưa được đồng ý (parser tham số tự viết là có chủ đích).
- Module B–E nối vào CLI qua `ServiceLoader` (thêm một dòng vào `META-INF/services/ari.core.<Interface>`). Không sửa `Cli.java` để gắn module.
- Thêm khóa config: thêm field vào `AppConfig` **và** `config/config.json`; `ConfigLoaderTest.projectConfigMatchesDefaults` bắt hai nơi lệch.
- Thông báo ra console (exception, help) viết tiếng Anh không dấu. Comment và tài liệu viết tiếng Việt.
- Lỗi có chủ đích ném `ari.AppException` với `ExitCode` (1 tham số, 2 file/schema, 3 runtime); message nêu file và thuộc tính gây lỗi.
- Đường dẫn từ người dùng luôn qua `PathResolver`. Test chạy với thư mục làm việc là gốc project, fixture đọc bằng `Paths.get("fixtures/...")`.

## 6. Môi trường máy này (Windows)

- `mvn` **không có trên PATH**. `scripts/verify.sh` tự tìm Maven wrapper trong `~/.m2/wrapper`; chạy tay thì dùng đường dẫn đó và `JAVA_HOME` của JDK 21.
- Không dùng git ghi (init/add/commit/push/...). Git là việc của người dùng.
- Hook cần `python` trên PATH. `python scripts/test_guard.py` kiểm hook.
- Console Windows không hiển thị tiếng Việt: giữ thông báo console ASCII.

## 7. Khi không chắc

Hỏi người dùng thay vì đoán, nhất là với: đổi kiến trúc, đổi contract, đụng code của B–E, đổi phiên bản phụ thuộc, bất cứ việc gì không đảo ngược được.
