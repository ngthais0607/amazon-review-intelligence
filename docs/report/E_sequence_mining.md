# Task E – Sequential Pattern Mining Report

## 1. Objective

Task E thực hiện khai thác các frequent sequential patterns trên lịch sử đánh giá của người dùng Amazon Video Games bằng thuật toán PrefixSpan tự cài đặt.

Các mục tiêu chính:

- Xây dựng user sequences từ dữ liệu review.
- Khai thác frequent sequential patterns.
- Kiểm chứng thuật toán bằng brute-force.
- Đánh giá ảnh hưởng của minimum support và maximum pattern length.
- So sánh original patterns với shuffled baseline.

## 2. Dataset Preparation

### 2.1. Sequence Construction Results

| Metric | Value |
|---|---:|
| Input users | 5,000 |
| Input review events | 44,375 |
| Retained users | 5,000 |
| Skipped users | 0 |
| Truncated users | 31 |
| Retained events | 42,580 |
| Removed events | 1,795 |
| Event retention rate | 95.95% |
| Token vocabulary | 14 |
| Minimum sequence length | 5 |
| Maximum sequence length | 50 |
| Average sequence length | 8.516 |

SequenceBuilder giữ lại toàn bộ 5,000 users. Có 31 users bị giới hạn sequence length xuống tối đa 50 events.

Sau quá trình xử lý, 95.95% tổng số review events được giữ lại.

## 3. Algorithm Verification – R14

PrefixSpan được kiểm chứng trên toy dataset gồm 8 user sequences.

| Parameter | Value |
|---|---:|
| Number of users | 8 |
| Minimum absolute support | 2 |
| Maximum pattern length | 3 |
| Expected patterns | 18 |
| Actual patterns | 18 |
| Pattern and support differences | 0 |
| Verification result | PASS |

Kết quả được đối chiếu với brute-force miner và fixture toy_expected_patterns.csv.

Do fixture sử dụng integer tokens trong khi CLI sử dụng decoded token names, pattern representation được chuẩn hóa trước khi so sánh.

Toàn bộ 18 patterns và absolute supports đều khớp với expected results.

## 4. SEQ-01 – Default PrefixSpan Experiment

### 4.1. Configuration

| Parameter | Value |
|---|---:|
| Number of users | 5,000 |
| Number of events | 42,580 |
| Minimum relative support | 0.10 |
| Minimum absolute support | 500 |
| Maximum pattern length | 3 |

### 4.2. Results

| Pattern Length | Number of Patterns |
|---|---:|
| 1 | 9 |
| 2 | 29 |
| 3 | 24 |
| Total | 62 |

Execution time observed from CLI: 23 ms.

Tất cả 62 patterns đều có absolute support lớn hơn hoặc bằng 500.

### 4.3. Top Frequent Patterns

| Pattern | Absolute Support | Relative Support |
|---|---:|---:|
| PlayStation:POS | 3,114 | 62.28% |
| Nintendo:POS | 2,886 | 57.72% |
| PC:POS | 2,668 | 53.36% |
| Xbox:POS | 2,529 | 50.58% |
| Nintendo:POS → Nintendo:POS | 2,035 | 40.70% |
| PlayStation:POS → PlayStation:POS | 2,014 | 40.28% |
| PC:POS → PC:POS | 1,498 | 29.96% |
| Nintendo:POS → Nintendo:POS → Nintendo:POS | 1,468 | 29.36% |
| Xbox:POS → Xbox:POS | 1,401 | 28.02% |
| PlayStation:POS → Nintendo:POS | 1,380 | 27.60% |

### 4.4. Analysis

PlayStation:POS là single-item pattern có support cao nhất, xuất hiện trong 62.28% user sequences.

Nintendo có repeated positive patterns nổi bật, với support 40.70% cho pattern độ dài 2 và 29.36% cho pattern độ dài 3.

Các cross-platform patterns cho thấy nhiều người dùng có lịch sử đánh giá tích cực trên nhiều nền tảng khác nhau.

Tuy nhiên, frequent patterns không trực tiếp chứng minh brand loyalty hoặc quan hệ nhân quả giữa các review events.

## 5. SEQ-02 – Parameter Sensitivity Analysis

### 5.1. Experiment Configuration

Minimum support:

- 5%
- 10%
- 15%
- 20%

Maximum pattern length:

- 2
- 3
- 4

Tổng cộng 12 configurations được thực hiện trên cùng dataset.

### 5.2. Pattern Count Results

| Minimum Support | Absolute Support | MaxLength = 2 | MaxLength = 3 | MaxLength = 4 |
|---|---:|---:|---:|---:|
| 5% | 250 | 75 | 165 | 218 |
| 10% | 500 | 38 | 62 | 65 |
| 15% | 750 | 25 | 32 | 34 |
| 20% | 1,000 | 20 | 22 | 23 |

### 5.3. Detailed Results

| Experiment | MinSupport | MaxLength | L1 | L2 | L3 | L4 | Total | Time (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| SEQ-02-01 | 5% | 2 | 11 | 64 | 0 | 0 | 75 | 23.549 |
| SEQ-02-02 | 5% | 3 | 11 | 64 | 90 | 0 | 165 | 20.810 |
| SEQ-02-03 | 5% | 4 | 11 | 64 | 90 | 53 | 218 | 27.249 |
| SEQ-02-04 | 10% | 2 | 9 | 29 | 0 | 0 | 38 | 8.136 |
| SEQ-02-05 | 10% | 3 | 9 | 29 | 24 | 0 | 62 | 15.258 |
| SEQ-02-06 | 10% | 4 | 9 | 29 | 24 | 3 | 65 | 18.778 |
| SEQ-02-07 | 15% | 2 | 9 | 16 | 0 | 0 | 25 | 5.707 |
| SEQ-02-08 | 15% | 3 | 9 | 16 | 7 | 0 | 32 | 10.584 |
| SEQ-02-09 | 15% | 4 | 9 | 16 | 7 | 2 | 34 | 10.701 |
| SEQ-02-10 | 20% | 2 | 9 | 11 | 0 | 0 | 20 | 4.558 |
| SEQ-02-11 | 20% | 3 | 9 | 11 | 2 | 0 | 22 | 9.800 |
| SEQ-02-12 | 20% | 4 | 9 | 11 | 2 | 1 | 23 | 7.440 |

### 5.4. Analysis

Kết quả phù hợp với các đặc tính của frequent sequential pattern mining:

- Khi minimum support tăng, số lượng frequent patterns không tăng.
- Khi maximum pattern length tăng, số lượng frequent patterns không giảm.
- Cấu hình mặc định trong SEQ-02 tạo ra đúng 62 patterns, nhất quán với SEQ-01.

Với maximum length bằng 3, tăng minimum support từ 5% lên 20% làm số lượng patterns giảm từ 165 xuống 22, tương ứng giảm 86.67%.

Với minimum support bằng 10%, tăng maximum length từ 3 lên 4 chỉ tạo thêm 3 patterns.

Do đó, cấu hình minimum support 10% và maximum length 3 được giữ làm cấu hình mặc định để cân bằng số lượng patterns và khả năng diễn giải.

### 5.5. Execution Time

Execution time quan sát được nằm trong khoảng 4.558–27.249 ms.

Các giá trị thời gian được đo một lần cho mỗi configuration và có thể chịu ảnh hưởng của JVM warm-up, garbage collection và môi trường thực thi. Vì vậy, kết quả chỉ được sử dụng như số liệu thực nghiệm tham khảo.

## 6. SEQ-03 – Shuffle Baseline Evaluation

### 6.1. Configuration

| Parameter | Value |
|---|---:|
| Number of users | 5,000 |
| Original patterns | 62 |
| Shuffle repetitions | 10 |
| Random seed | 42 |
| Minimum absolute support | 500 |
| Maximum pattern length | 3 |

Fisher–Yates Shuffle được áp dụng độc lập trên từng user sequence.

### 6.2. Top Patterns by Shuffle Ratio

| Pattern | Original Support | Mean Shuffled Support | Shuffle Ratio |
|---|---:|---:|---:|
| PlayStation:POS → PlayStation:POS → PC:POS | 653 | 630.9 | 1.035029 |
| Xbox:POS → PlayStation:NEG | 514 | 498.8 | 1.030473 |
| Other:POS → PlayStation:POS | 611 | 594.8 | 1.027236 |
| PlayStation:POS → PC:POS → PC:POS | 522 | 512.5 | 1.018537 |
| Xbox:POS → PC:POS | 1,031 | 1,015.8 | 1.014964 |

### 6.3. Analysis

Shuffle ratio cao nhất đạt 1.035029. Điều này tương ứng với original support cao hơn mean shuffled support khoảng 3.50%.

Các patterns đứng đầu theo shuffle ratio chỉ có mức tăng support tương đối nhỏ so với shuffled baseline.

Kết quả gợi ý rằng thành phần và tần suất token trong từng user sequence có thể giải thích phần lớn support của các patterns đứng đầu, thay vì sự phụ thuộc mạnh vào chronological ordering.

Các single-token patterns và patterns chỉ chứa các token giống nhau giữ nguyên support khi shuffle, vì số lần xuất hiện của mỗi token trong từng user sequence không thay đổi.

Shuffle ratio không phải significance test. Vì vậy, không thể kết luận các chronological patterns có ý nghĩa thống kê chỉ từ kết quả này.

## 7. Software Testing

### 7.1. Task E Unit Tests

| Test Suite | Tests | Status |
|---|---:|---|
| PrefixSpanMinerTest | 7 | PASS |
| SequenceBuilderTest | 6 | PASS |
| ShuffleBaselineTest | 10 | PASS |
| Total | 23 | PASS |

### 7.2. Final Regression Test

| Metric | Result |
|---|---:|
| Total tests | 109 |
| Passed | 108 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 1 |
| Build status | BUILD SUCCESS |
| Total execution time | 19.504 s |

Toàn bộ project hoàn thành regression test mà không phát sinh failure hoặc error.

## 8. Requirement Traceability

| Requirement | Evidence | Status |
|---|---|---|
| R14 – PrefixSpan from scratch | PrefixSpanMiner.java | Verified |
| R14 – User-based support | PrefixSpanMinerTest.java | Verified |
| R14 – Brute-force comparison | Unit tests and toy fixture | Verified |
| R15 – Default experiment | patterns.csv | Verified |
| R15 – Parameter sweep | sweep_results.csv | Verified |
| R15 – Shuffle baseline | shuffle_baseline.csv | Verified |
| R15 – Final output contract | patterns.csv | Verified |

## 9. Limitations

- Dữ liệu review không đại diện cho toàn bộ hành vi mua hàng.
- Sentiment được xác định trực tiếp từ rating.
- Sequence truncation có thể làm mất một phần lịch sử review.
- Shuffle baseline chỉ cung cấp đánh giá mô tả về chronological ordering.
- Chưa thực hiện statistical significance testing.
- Runtime chưa được đánh giá bằng repeated performance benchmark.
- Các thông số sweep và shuffle được lựa chọn trong phạm vi triển khai Task E.

## 10. Conclusion

Task E đã triển khai thành công PrefixSpan từ đầu bằng Java, tích hợp với kiến trúc hiện tại của Amazon Review Intelligence.

Từ 5,000 user sequences và 42,580 review events, thuật toán khai thác được 62 frequent sequential patterns với minimum support 10% và maximum pattern length 3.

Parameter sweep trên 12 configurations cho thấy số lượng frequent patterns thay đổi phù hợp với các đặc tính lý thuyết của thuật toán.

Shuffle baseline cho thấy mức tăng support cao nhất so với shuffled sequences chỉ khoảng 3.50%. Kết quả này nhấn mạnh sự khác biệt giữa frequent patterns và patterns có bằng chứng rõ ràng về chronological dependency.

Thuật toán được xác minh trên toy dataset và toàn bộ project vượt qua regression test với 109 tests, không có failures hoặc errors.

Các yêu cầu R14 và R15 đã được thực hiện và kiểm chứng theo cấu hình thí nghiệm của Task E.