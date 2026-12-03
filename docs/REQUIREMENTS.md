# Requirements — Amazon Review Intelligence

Kế hoạch 4 ngày, 5 người. Nguồn: Master Plan v1.1, Thiết kế kỹ thuật và doc "Phân công 5 người". Không chờ Lab Instructor trả lời; mọi giả định dưới đây đi theo cột "Mặc định" của Master Plan và sẽ sửa nếu instructor trả lời khác.

## Giả định đang dùng

| Câu hỏi cho instructor | Giả định | Nếu trả lời khác |
| --- | --- | --- |
| Sequence Mining có bắt buộc và chấm riêng? | Có; Module B là P0 | Module B xuống P1, E hỗ trợ D và report |
| "From scratch" là framework hay tự cài classifier? | Framework; J48 và RF gọi Weka | Họp lại scope ngay; tự cài một cây quyết định đơn giản, Weka làm đối chứng |
| Một hay nhiều dataset? | Một: Amazon Reviews 2023, Video_Games | Thêm một danh mục nhỏ cùng schema, chạy lại pipeline |
| Weka package API có đủ? | Đủ | Cập nhật bảng requirement bên dưới |
| Deadline, slide, điều kiện demo? | 4 ngày | Dịch các mốc gộp |
| Giới hạn trang report, dung lượng ZIP? | Không giới hạn; ZIP chỉ chứa sample | Áp giới hạn khi kiểm ZIP ở Day 4 |
| Java của máy chấm? | Java 11 (`maven.compiler.release` = 11) | Đổi `maven.compiler.release` trong pom.xml |
| Tên file model có đuôi .model? | Không đuôi: `DECISIONTREE`, `RANDOMFOREST` | Đổi `ModelKind.fileName` |

## Requirement matrix

| Mã | Yêu cầu | Chủ | Cách kiểm | Trạng thái |
| --- | --- | --- | --- | --- |
| R1 | Một lệnh cho người chấm: `java -jar datamining.jar run --train <path> --test <path>` train J48 + RF, đánh giá trên test, in bảng so sánh, ghi hai model | A | `CliTest.runEndToEndWithRelativePaths` (với module giả) | Khung xong, chờ C, D |
| R2 | Đủ 7 lệnh: run, profile, preprocess, train, evaluate, predict, mine | A | `--help`, CliTest | Khung xong |
| R3 | Đường dẫn tương đối theo thư mục đang đứng; chạy được với đường dẫn có dấu cách, tuyệt đối, ngoài project | A | `PathResolverTest`, CliTest dùng thư mục có dấu cách | Xong |
| R4 | Mã thoát 0/1/2/3, thông báo nêu rõ file và thuộc tính | A | CliTest, ArffDataTest | Xong |
| R5 | Config JSON đọc bằng Jackson, cờ dòng lệnh ghi đè, ghi config thực dùng | A | ConfigLoaderTest | Xong |
| R6 | Fat jar chạy trên máy không có Maven; khóa phiên bản Weka trong pom.xml | A | `mvn package`, clean-room test Day 4 | pom xong, chưa clean-room |
| R7 | Lọc 2 lượt trực tiếp từ raw (không 5-core); audit log; hai subset CLS/SEQ + manifest | B | `PreprocessorTest`; chạy thật trên Video_Games | Xong (`platform_group` chờ E chốt) |
| R8 | ARFF đúng contract, xuất bằng ArffSaver | B | `ArffData.load`; khớp từng dòng với fixture Python | Xong |
| R9 | Vector hóa text bên trong FilteredClassifier (StringToWordVector → InfoGain/Ranker → ClassBalancer tùy chọn) | C | `TextPipelineFactoryTest`, `WekaEvaluator` | Xong |
| R10 | J48 (EXP-02, EXP-03), lưu/nạp model khớp 100% dự đoán | C | [Báo cáo J48](report/C_classification.md) | Xong, nạp lại khớp 4.000/4.000 nhãn |
| R11 | Random Forest (EXP-04, EXP-05), lưu/nạp model | D | — | Chưa làm |
| R12 | 10-fold stratified cùng seed, holdout một lần, macro-F1 là metric chính, metric P0 đủ | D | — | Chưa làm |
| R13 | ZeroR baseline (EXP-01), ablation (EXP-06), có/không ClassBalancer, lượt bỏ 3 sao | C, D | [Báo cáo J48](report/C_classification.md) | Đã xác minh ZeroR và các lượt ablation J48 |
| R14 | PrefixSpan tự cài, support theo user, khớp brute-force trên toy data | E | [Báo cáo Task E](report/E_sequence_mining.md) | Đã xác minh: 18/18 patterns và support khớp brute-force |
| R15 | Sweep minSupport × maxLength, baseline xáo trộn (SEQ-01..03) | E | [Báo cáo Task E](report/E_sequence_mining.md) | Đã xác minh: 12 cấu hình sweep, 62 patterns và shuffle baseline |
| R16 | Report, README, ZIP chỉ sample + lệnh tái tạo từ raw | A + cả nhóm | Kiểm ZIP Day 4 | Chưa làm |

## Ngoài phạm vi (P1, đã bỏ cho kế hoạch 4 ngày)

Đánh giá tách theo user, PR-AUC, nhiều seed, stability, scalability, memory benchmark, CI, branch protection, checksum.
