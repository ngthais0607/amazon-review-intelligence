# Phân loại review bằng J48

## Dữ liệu và cách đánh giá

Thí nghiệm dùng mẫu CLS Video Games 20.000 review do B bàn giao sau B-9/B-10. Tập train có 16.000 dòng (11.922 Positive, 4.078 NonPositive), tập holdout có 4.000 dòng (2.980 Positive, 1.020 NonPositive). Tiêu đề đã được bỏ khỏi `review_text`. Rating dùng để xác định nhãn và nhận diện các dòng 3 sao cho ablation. Đặc trưng của mô hình là nội dung review, trạng thái mua hàng xác thực và độ dài review. [Nguồn dữ liệu và checksum](../../data/data_sources.md)

J48 dùng pipeline TF-IDF và chọn thuộc tính bằng InfoGain/Ranker. Trong mỗi fold, `WekaEvaluator` tạo một classifier mới. Từ vựng, IDF và thuộc tính được học từ phần train của fold. EXP-02 và EXP-06 dùng 10-fold phân tầng. EXP-03 dùng 3-fold phân tầng để chọn siêu tham số. Cả hai dùng seed 42. Macro-F1 là chỉ số chính vì Positive chiếm khoảng 74,5% và accuracy cao có thể đi kèm recall thấp ở lớp NonPositive. [Phương pháp J48](../J48_METHOD.md), [Protocol đánh giá](../EXPERIMENTS.md)

## Kết quả

| Thí nghiệm | Dòng | Fold | Macro-F1 | Accuracy | Recall NonPositive |
| --- | ---: | ---: | ---: | ---: | ---: |
| EXP-01 ZeroR | 16.000 | 10 | 0,4270 | 74,51% | 0,000000 |
| EXP-02 J48 mặc định | 16.000 | 10 | 0,727748 | 80,82% | 0,519127 |
| EXP-06 J48 chỉ dùng text | 16.000 | 10 | 0,727946 | 80,98% | 0,512506 |
| EXP-06 J48 bật ClassBalancer | 16.000 | 10 | 0,729885 | 77,68% | 0,706229 |
| EXP-06 J48 bỏ review 3 sao | 14.815 | 10 | 0,750308 | 85,85% | 0,512962 |

ClassBalancer tăng recall NonPositive từ 51,91% lên 70,62% và macro-F1 từ 0,727748 lên 0,729885. Accuracy giảm từ 80,82% xuống 77,68%. Lượt chỉ dùng text có macro-F1 gần bằng lượt đầy đủ đặc trưng.

Lượt bỏ 3 sao loại 1.185 dòng NonPositive. Tập còn 11.922 Positive và 2.893 NonPositive.

### EXP-03 — chọn siêu tham số trên train

| Confidence factor | MinNumObj | Macro-F1 | Accuracy |
| ---: | ---: | ---: | ---: |
| 0.10 | 2 | 0,714999 | 81,07% |
| 0.10 | 10 | 0,709588 | 81,16% |
| 0.10 | 50 | 0,706895 | 80,87% |
| 0.25 | 2 | **0,723485** | 80,72% |
| 0.25 | 10 | 0,718225 | 81,04% |
| 0.25 | 50 | 0,710637 | 80,98% |
| 0.40 | 2 | 0,721696 | 80,30% |
| 0.40 | 10 | 0,718427 | 80,88% |
| 0.40 | 50 | 0,708905 | 80,92% |

Chọn cấu hình có macro-F1 lớn nhất trong lưới 9 cấu hình. Các lượt ablation được chạy riêng để đo tác động của đặc trưng, trọng số và tập dữ liệu.

### Holdout

Cấu hình J48 chốt từ train dùng `confidenceFactor=0.25`, `minNumObj=2`, đầy đủ đặc trưng và tắt ClassBalancer. Trên 4.000 dòng holdout, J48 đạt macro-F1 **0,723588**, accuracy **80,30%**, weighted-F1 **0,796185**, Kappa **0,448812** và ROC-AUC **0,756216**. Bản chạy của D ghi `train_ms` 288.760 và `predict_ms` 353. Báo cáo dùng kết quả holdout đã lưu của D trên cùng ARFF và cấu hình. [CSV đánh giá của D](../../output/classification/metrics.csv)

| Nhãn | Precision | Recall | F1 |
| --- | ---: | ---: | ---: |
| Positive | 0,846397 | 0,898658 | 0,871745 |
| NonPositive | 0,638756 | 0,523529 | 0,575431 |

| Nhãn thật / nhãn dự đoán | Positive | NonPositive |
| --- | ---: | ---: |
| Positive | 2.678 | 302 |
| NonPositive | 486 | 534 |

Random Forest mặc định của D đạt macro-F1 0,755663 và accuracy 83,80% trên cùng holdout. Recall NonPositive là 0,504902 ở Random Forest và 0,523529 ở J48. [CSV đánh giá của D](../../output/classification/metrics.csv)

`ReviewClassifier.save` ghi `output/models/DECISIONTREE` (563.981 byte) chứa cây J48 và pipeline đã fit. Lệnh `predict` nạp lại model và khớp 4.000/4.000 nhãn với dự đoán đã lưu. Xác suất khớp trong sai số làm tròn của CSV. Việc đối chiếu này xác nhận khả năng lưu/nạp. Phép chọn cấu hình chỉ dùng train.

Tách tập theo review nên cùng một người dùng có thể xuất hiện ở cả train và holdout. Lượt bỏ 3 sao thay đổi tỷ lệ nhãn và độ khó của tập đánh giá CV. Chênh lệch điểm ở lượt đó phản ánh thay đổi tập dữ liệu.

## Tái lập

Từ gốc repo, build `target/datamining.jar` bằng `bash scripts/verify.sh`. Các lệnh dùng Java 11+ và Python 3. Các thư mục output trong ví dụ phải là thư mục mới.

```sh
java -cp target/datamining.jar ari.classify.j48.ZeroRBaseline output/data/train.arff
python scripts/j48_replay_ratings.py target/datamining.jar output/data data/raw/Video_Games.jsonl.gz data/raw/meta_Video_Games.jsonl.gz output/c-j48-3star-replay
java -Xmx3500m --add-opens=java.base/java.lang=ALL-UNNAMED -cp target/datamining.jar scripts/J48Study.java output/data/train.arff output/c-j48-3star-replay/train-without-3-stars.arff output/c-j48-evaluation 5
```

Script replay bổ sung bước ghi chỉ số dòng 3 sao vào bản sao tạm của bộ tiền xử lý B. Script kiểm tra hai ARFF tái tạo khớp bản bàn giao sau khi chuẩn hóa CRLF sang LF, rồi bỏ đúng các dòng 3 sao khỏi bản sao train. Giữ rating ngoài ARFF đầu vào. Điểm chèn phải xuất hiện đúng một lần trong `Preprocessor.java` tại `saver.writeBatch();`. Nếu B đổi dòng này, script báo lỗi trước khi tạo đầu ra.

J48Study ghi `tuning.csv` và `cv.csv` theo cột metrics của dự án. Giảm số worker ở cuối lệnh nếu máy cần ít bộ nhớ hơn.
