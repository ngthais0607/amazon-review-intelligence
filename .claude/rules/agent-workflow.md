# Quy tắc cho agent — 3 tầng

Đọc file này trước khi sửa bất cứ thứ gì. Quy trình đầu/cuối phiên ở `.agent/AGENTS.md`; quy ước chi tiết ở `CLAUDE.md` và `docs/CONTRACTS.md`; mục lục tài liệu ở `.agent/README.md`.

## Tầng 1 — Đang ở bước nào

Trạng thái **không** ghi ở đây nữa (tránh hai nguồn sự thật lệch nhau). Đọc theo thứ tự:

1. `.agent/HANDOFF.md`: đang ở đâu, làm gì tiếp, lỗi tồn đọng. Hook `SessionStart` đã in file này vào đầu phiên.
2. `.agent/TASKS.md`: từng việc, trạng thái, bằng chứng.
3. `.agent/PROGRESS.md`: số liệu đo được, nhật ký phiên.

Rồi đối chiếu với code: `bash scripts/verify.sh`. Hoàn thành hoặc đổi trạng thái một việc thì cập nhật ba file trên trong cùng thay đổi. Không ghi `Xong` khi chưa xác minh (`.agent/AGENTS.md` mục 4).

## Tầng 2 — Được làm (không cần hỏi)

- Sửa code trong `ari.cli`, `ari.config`, `ari.io`, `ari.Main`, `ari.AppException`, `ari.ExitCode` và test tương ứng.
- Thêm khóa config: thêm field vào `AppConfig` **và** `config/config.json` trong cùng thay đổi.
- Thêm test (JUnit 5, chạy với thư mục làm việc là gốc project, fixture đọc bằng `Paths.get("fixtures/...")`).
- Chạy `mvn clean verify`, chạy jar trong thư mục tạm có dấu cách để kiểm tra.
- Cập nhật `README.md`, `docs/`, `.agent/`, `CLAUDE.md` mục trạng thái; viết comment và tài liệu bằng tiếng Việt.
- Thông báo ra console (exception message, help) viết tiếng Anh không dấu. Lỗi có chủ đích ném `AppException` với `ExitCode` phù hợp (1 tham số, 2 file/schema, 3 runtime), message nêu file và thuộc tính gây lỗi.
- Đường dẫn từ người dùng luôn đi qua `PathResolver`.

## Tầng 3 — Không được làm

- Không chạy `git init`, `git commit`, `git push` hay đổi nhánh; máy này không dùng git qua agent.
- Không sửa code của người khác: `ari.data` (B), `ari.classify.j48` (C), `ari.classify.rf`, `ari.eval` (D), `ari.sequence` (E). Lỗi ở đó thì báo, không tự sửa. "Người khác" tính theo vai trò của máy đang dùng: biến `ARI_ROLE` (A–E, mặc định A) đặt trong `.claude/settings.local.json` (không commit); package của chính vai trò đó được sửa. Ví dụ máy của B: `ARI_ROLE=B`, được sửa `ari.data`.
- Không sửa `Cli.java` để gắn module. Module nối vào CLI chỉ qua `ServiceLoader`: thêm một dòng tên lớp vào `src/main/resources/META-INF/services/ari.core.<Interface>`.
- Không đổi interface trong `ari.core`, schema ARFF, cột CSV hay tên file output nếu chưa cập nhật `docs/CONTRACTS.md` trong cùng thay đổi và báo cả nhóm.
- Không tự ý đổi kiến trúc: muốn đổi thì ghi đề xuất vào `.agent/DECISIONS.md` và hỏi người dùng trước.
- Không đổi phiên bản Weka (khóa cứng 3.8.6) trừ khi `mvn` không resolve được; khi đó chỉ chỉnh tối thiểu và khóa lại một phiên bản duy nhất.
- Không đưa file raw dữ liệu vào gói nộp; không commit `target/`, `output/`.
- Không in tiếng Việt có dấu ra console, không dùng đường dẫn tuyệt đối cứng trong code.
- Không xóa hay làm yếu test để cho build qua (ngoại lệ duy nhất: `missingModuleIsRuntimeError` khi B đã đăng ký `DataPipeline`).
- Không đánh dấu việc `Xong` khi chưa chạy kiểm chứng thật.
