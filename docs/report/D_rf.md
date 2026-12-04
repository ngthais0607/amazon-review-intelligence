# D. Phân lớp văn bản bằng Random Forest

## 1. Thiết kế mô hình và đường ống xử lý (Pipeline)
Trong bài toán phân loại cảm xúc đánh giá sản phẩm Amazon thành hai nhãn (`Positive` và `NonPositive`), nhóm xây dựng mô hình phân lớp tổ hợp **Random Forest** (`ari.classify.rf.RandomForestClassifier`) trên nền tảng thư viện Weka:

* **Biểu diễn đặc trưng (`TextPipelineFactory`):** Sử dụng lại bộ lọc chuyển đổi văn bản sang không gian vector (`StringToWordVector`) được đóng gói trong `FilteredClassifier` để đảm bảo tính nhất quán đặc trưng và ngăn chặn rò rỉ dữ liệu (data leakage) giữa tập huấn luyện và tập kiểm thử.
* **Cơ chế học tổ hợp (`RandomForestClassifier`):** Xây dựng rừng gồm nhiều cây quyết định không tỉa cành trên các tập mẫu bootstrap (bagging) và lựa chọn ngẫu nhiên tập con thuộc tính từ vựng tại mỗi nút chia nhằm giảm phương sai (variance) và khắc phục hiện tượng quá khớp (overfitting) của cây quyết định đơn lẻ trên dữ liệu văn bản nhiều chiều.

## 2. Kết quả thực nghiệm (`EXP-04`)
Mô hình Random Forest (`EXP-04`) được đánh giá trên hai kịch bản: **10-fold Cross-Validation** (`seed = 42`) và **Holdout** (`seed = 42`), đối chiếu trực tiếp với mô hình cây quyết định **J48** (`EXP-02`):

| Thí nghiệm | Mô hình | Đánh giá | Accuracy | Macro-F1 | Weighted-F1 | Kappa | ROC-AUC | Thời gian huấn luyện (ms) |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `EXP-04` | **Random Forest** | 10-fold CV | **0.8339** | **0.7479** | **0.8201** | **0.5025** | **0.8685** | 611,960 |
| `EXP-04` | **Random Forest** | Holdout | **0.8380** | **0.7557** | **0.8252** | **0.5173** | **0.8658** | 71,139 |
| `EXP-02` | Decision Tree (J48) | 10-fold CV | 0.8082 | 0.7277 | 0.8003 | 0.4577 | 0.7626 | 1,770,619 |
| `EXP-02` | Decision Tree (J48) | Holdout | 0.8030 | 0.7236 | 0.7962 | 0.4488 | 0.7562 | 288,760 |

### Hiệu năng chi tiết theo từng lớp trên tập Holdout (`EXP-04`)
* **Lớp `Positive`:** Precision = **0.8489**, Recall = **0.9520**, F1-score = **0.8975** (2,837 dự đoán đúng / 143 dự đoán sai).
* **Lớp `NonPositive`:** Precision = **0.7827**, Recall = **0.5049**, F1-score = **0.6138** (515 dự đoán đúng / 505 dự đoán sai).

## 3. Phân tích và nhận xét
1. **Cải thiện vượt trội so với cây quyết định đơn lẻ:** Trên tập Holdout, Random Forest đạt **Accuracy = 83.80%** (+3.50% so với J48), **Macro-F1 = 0.7557** (+0.0321) và **ROC-AUC = 0.8658** (+0.1096), cho thấy khả năng phân tách xác suất giữa hai lớp tốt hơn rõ rệt nhờ cơ chế lấy phiếu bầu đa số từ nhiều cây con.
2. **Tốc độ huấn luyện nhanh hơn:** Nhờ chỉ xét một tập con ngẫu nhiên các từ khóa ứng viên tại mỗi điểm chia thay vì duyệt toàn bộ từ điển ở mọi nút như J48, thời gian huấn luyện của Random Forest nhanh hơn khoảng **2.9 lần** trên 10-fold CV và **4.1 lần** trên Holdout.
3. **Độ ổn định cao và hạn chế ở lớp thiểu số:** Kết quả giữa 10-fold CV và Holdout gần như tương đồng (`Accuracy`: 83.39% so với 83.80%). Lớp `NonPositive` đạt độ chính xác dự đoán cao (`Precision = 0.7827`), tuy nhiên độ phủ (`Recall = 0.5049`) vẫn chịu ảnh hưởng bởi sự mất cân bằng tỷ lệ nhãn của tập dữ liệu gốc.
