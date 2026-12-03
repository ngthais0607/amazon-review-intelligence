# Phương pháp J48

J48 là bản cài đặt C4.5 có cắt tỉa trong Weka 3.8.6. Đầu vào là `review_text`, `verified_purchase` và `text_length`. Trên bộ ARFF B-9/B-10, `review_text` chỉ gồm nội dung review đã làm sạch. Việc bỏ tiêu đề ngăn các mẫu như "Five Stars" trong tiêu đề tự sinh làm lộ nhãn. Nhãn đích gồm `Positive` (từ 4 sao) và `NonPositive` (tối đa 3 sao). Cấu hình mặc định dùng `confidenceFactor=0.25` và `minNumObj=2`.

`StringToWordVector` chuyển chữ về dạng thường, bỏ từ dừng tiếng Anh theo danh sách Rainbow và tính TF-IDF. Pipeline đặt `wordsToKeep=1500` cho từ vựng chung và bỏ từ xuất hiện dưới 5 lần. `InfoGainAttributeEval` và `Ranker` giữ tối đa 400 thuộc tính từ cả các đặc trưng văn bản và hai thuộc tính có sẵn. `ClassBalancer` tùy chọn cân bằng tổng trọng số giữa các lớp trên tập huấn luyện. Mặc định bước này tắt.

J48 và các bước tiền xử lý nằm cùng trong `FilteredClassifier`. Mỗi lần huấn luyện hoặc mỗi fold tự xây từ vựng, tính IDF và chọn thuộc tính trên phần train của lần đó. Khi dự đoán, model dùng lại các biến đổi đã học. `ReviewClassifier.save` ghi `output/models/DECISIONTREE`, gồm cả cây và pipeline đã fit để dự đoán trên ARFF theo cùng schema.

Fixture kiểm tra hành vi của pipeline và khả năng tái tạo dự đoán khi nạp model. Chạy EXP-02, EXP-03 và EXP-06 trên `output/data/train.arff` bản B-9/B-10 (16.000 dòng). Tách riêng `output/data/test.arff` (4.000 dòng) để đánh giá cấu hình đã chọn. Các điểm số chạy trên bản ARFF có tiêu đề đã hết hiệu lực.

Xem [kết quả thực nghiệm của C](report/C_classification.md) để tái lập tuning, ablation và đối chiếu holdout.

Macro-F1 là chỉ số chính khi chọn cấu hình. Lớp `Positive` chiếm khoảng 74,5% dữ liệu, vì vậy accuracy được báo cùng macro-F1 để thấy hiệu quả trên cả hai lớp.
