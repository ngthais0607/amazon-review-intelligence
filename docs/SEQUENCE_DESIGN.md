# SEQUENCE DESIGN – Sequential Pattern Mining

## 1. Overview

Module Sequential Pattern Mining thuộc Task E của dự án Amazon Review Intelligence, có nhiệm vụ khai thác các mẫu tuần tự từ lịch sử đánh giá sản phẩm của người dùng trong tập dữ liệu Amazon Video Games.

Module đáp ứng hai yêu cầu chính:

| Requirement | Description |
|---|---|
| R14 | Implement PrefixSpan from scratch, user-based support and brute-force verification |
| R15 | Parameter sweep and shuffled baseline evaluation |

Mục tiêu là xác định các chuỗi đánh giá theo nền tảng sản phẩm và sentiment, đồng thời đánh giá mức độ ảnh hưởng của thứ tự thời gian đến sự xuất hiện của các frequent patterns.

## 2. Module Architecture

| Component | Responsibility |
|---|---|
| SequenceBuilder.java | Xây dựng chuỗi đánh giá theo từng người dùng |
| PrefixSpanMiner.java | Khai thác frequent sequential patterns |
| ShuffleBaseline.java | Đánh giá patterns trên dữ liệu xáo trộn |
| SequenceExperiments.java | Thực hiện parameter sweep |
| SequenceMiner.java | Interface tích hợp với hệ thống |
| Pattern.java | Biểu diễn pattern và absolute support |

Các implementation của Task E nằm trong package `ari.sequence`.

PrefixSpanMiner implements interface SequenceMiner và được đăng ký thông qua Java ServiceLoader để tích hợp với CLI hiện tại.

## 3. Data Processing

### 3.1. Input Data

Input được cung cấp bởi Task B tại:

`output/data/seq_reviews.jsonl`

Các trường dữ liệu được sử dụng:

| Field | Description |
|---|---|
| user_id | User identifier |
| parent_asin | Product identifier |
| timestamp | Review timestamp |
| rating | User rating |
| platform_group | Platform category |

### 3.2. Sentiment Mapping

Sentiment được xác định từ rating:

| Rating | Sentiment |
|---|---|
| 4–5 stars | POS |
| 1–3 stars | NEG |

Các rating hợp lệ trong dataset được chuyển thành hai nhóm sentiment. Mỗi review tương ứng với một event.

### 3.3. Token Encoding

Mỗi event được biểu diễn dưới dạng Platform:Sentiment và ánh xạ sang một integer token.

| Token ID | Token |
|---|---|
| 1 | PlayStation:POS |
| 2 | PlayStation:NEG |
| 3 | Nintendo:POS |
| 4 | PC:NEG |
| 5 | Nintendo:NEG |
| 6 | PC:POS |
| 7 | Xbox:POS |
| 8 | Xbox:NEG |
| 9 | Legacy:POS |
| 10 | Legacy:NEG |
| 11 | Accessories:POS |
| 12 | Accessories:NEG |
| 13 | Other:POS |
| 14 | Other:NEG |

Token mapping được giữ cố định nhằm đảm bảo tính nhất quán và khả năng tái lập kết quả.

### 3.4. Sequence Construction

Quá trình xây dựng sequence gồm các bước:

1. Đọc dữ liệu JSONL.
2. Kiểm tra các trường dữ liệu bắt buộc.
3. Group các reviews theo user_id.
4. Sắp xếp reviews theo timestamp tăng dần.
5. Sử dụng parent_asin để xác định thứ tự khi timestamp bằng nhau.
6. Chuyển đổi từng review thành integer token.
7. Loại bỏ user có số events nhỏ hơn minEvents.
8. Giữ lại maxEvents events gần nhất nếu sequence vượt quá giới hạn.
9. Xuất sequences.txt và token_map.csv.

Default configuration:

| Parameter | Value |
|---|---:|
| minEvents | 3 |
| maxEvents | 50 |
| Token vocabulary | 14 |

Các token lặp lại được giữ nguyên vì mỗi token đại diện cho một review event riêng biệt.

### 3.5. Output Format

File `output/data/sequences.txt` chứa một user sequence trên mỗi dòng. Các token được phân cách bằng khoảng trắng.

Example:

    7 7 7 6 6 7 7
    6 14 7 7 7
    3 3 3 3 7 1 3 3

File `output/data/token_map.csv` lưu ánh xạ giữa token ID và token name.

## 4. PrefixSpan Algorithm

### 4.1. Sequential Pattern Definition

Một sequential pattern là một ordered subsequence xuất hiện trong một hoặc nhiều user sequences.

Các phần tử của pattern không bắt buộc phải xuất hiện liên tiếp, nhưng phải giữ đúng thứ tự.

Ví dụ:

Sequence: [1, 2, 3, 4, 5]

Pattern: [1, 3, 5]

Pattern trên là một subsequence hợp lệ.

### 4.2. Support Definition

Absolute support là số lượng user sequences chứa pattern.

Mỗi user chỉ đóng góp tối đa một đơn vị support, bất kể pattern xuất hiện bao nhiêu lần trong sequence.

Relative support được tính bằng:

Support relative = Support absolute / Total users

Minimum absolute support được xác định từ relative minimum support bằng phép làm tròn lên.

### 4.3. PrefixSpan Implementation

PrefixSpan được cài đặt trực tiếp bằng Java, không sử dụng thư viện sequential pattern mining bên ngoài.

Implementation sử dụng prefix projection và recursive pattern growth.

Các bước chính:

1. Xác định frequent single-item patterns.
2. Xây dựng projected database cho từng prefix.
3. Tìm các frequent extensions trong projected database.
4. Mở rộng prefix bằng các token hợp lệ.
5. Tiếp tục đệ quy cho đến khi đạt maxLength hoặc không còn frequent extension.

Pseudo-projection được sử dụng nhằm tránh sao chép toàn bộ sequence. Mỗi projected entry tham chiếu đến sequence gốc và vị trí bắt đầu tìm kiếm tiếp theo.

Trong mỗi projected sequence, một token extension chỉ được tính support một lần cho mỗi user.

### 4.4. Default Mining Configuration

| Parameter | Value |
|---|---:|
| Minimum relative support | 0.10 |
| Maximum pattern length | 3 |

Với 5,000 user sequences, minimum absolute support tương ứng là 500 users.

## 5. Shuffle Baseline

### 5.1. Objective

Shuffle Baseline được sử dụng để đánh giá liệu support của một sequential pattern có phụ thuộc vào thứ tự thời gian hay chủ yếu được giải thích bởi thành phần token của từng user sequence.

### 5.2. Shuffling Method

Fisher–Yates Shuffle được áp dụng độc lập trên từng user sequence.

Phương pháp đảm bảo:

- Sequence length được giữ nguyên.
- Token frequencies được giữ nguyên.
- Không trao đổi token giữa các users.
- Dữ liệu gốc không bị thay đổi.
- Kết quả có thể tái lập bằng random seed cố định.

### 5.3. Shuffle Ratio

Mean shuffled support được tính bằng trung bình absolute support của pattern qua các lần shuffle.

Shuffle Ratio = Original Support / Mean Shuffled Support

| Shuffle Ratio | Interpretation |
|---|---|
| Greater than 1 | Original support is higher than shuffled support |
| Equal to 1 | Original support equals shuffled support |
| Less than 1 | Original support is lower than shuffled support |

Các original patterns được kiểm tra trực tiếp trên shuffled sequences, kể cả khi shuffled support thấp hơn minimum support.

Khi mean shuffled support bằng 0 và original support lớn hơn 0, ratio được biểu diễn bằng Infinity. Trường hợp cả hai bằng 0 được xem là undefined.

### 5.4. Baseline Configuration

| Parameter | Value |
|---|---:|
| Shuffle repetitions | 10 |
| Random seed | 42 |

Shuffle ratio là chỉ số so sánh mô tả, không phải statistical significance test.

## 6. Experiment Design

| Experiment ID | Description |
|---|---|
| SEQ-01 | Default PrefixSpan experiment |
| SEQ-02 | Minimum support and maximum length sweep |
| SEQ-03 | Shuffle baseline evaluation |

SEQ-02 sử dụng các mức minimum support 5%, 10%, 15% và 20%, kết hợp với maximum pattern length 2, 3 và 4.

Tổng cộng có 12 configurations.

## 7. Output Contracts

| Output File | Description |
|---|---|
| output/data/sequences.txt | Encoded user sequences |
| output/data/token_map.csv | Token mapping |
| output/sequence/patterns.csv | Final frequent patterns |
| output/sequence/shuffle_baseline.csv | Detailed baseline results |
| output/sequence/sweep_results.csv | Parameter sweep results |

Final patterns.csv tuân thủ contract:

    pattern,length,support_abs,support_rel,shuffle_ratio

ShuffleBaseline bổ sung shuffle_ratio vào kết quả cuối cùng mà không thay đổi Pattern.java, ResultFiles.java hoặc CLI interface hiện tại.

## 8. Verification Strategy

| Test Suite | Number of Tests |
|---|---:|
| PrefixSpanMinerTest | 7 |
| SequenceBuilderTest | 6 |
| ShuffleBaselineTest | 10 |
| Total Task E tests | 23 |

PrefixSpan được kiểm chứng bằng brute-force miner và toy fixture.

SequenceBuilder được kiểm tra về chronological ordering, timestamp tie-breaking, token encoding, sentiment boundary, filtering và truncation.

ShuffleBaseline được kiểm tra về input preservation, token frequency preservation, reproducibility, subsequence matching và user-based support.

## 9. Reproduction Instructions

Yêu cầu Java 11 và Maven.

Build project:

    mvn clean package

Build user sequences:

    java -cp target/datamining.jar ari.sequence.SequenceBuilder output/data/seq_reviews.jsonl output/data 3 50

Run SEQ-01:

    java -jar target/datamining.jar mine --sequences output/data/sequences.txt --min-support 0.10 --max-length 3

Run SEQ-02:

    java -cp target/datamining.jar ari.sequence.SequenceExperiments output/data/sequences.txt output/sequence/sweep_results.csv

Run SEQ-03:

    java -cp target/datamining.jar ari.sequence.ShuffleBaseline output/data/sequences.txt output/data/token_map.csv output/sequence/shuffle_baseline.csv 500 3 10 42

Run regression tests:

    mvn clean test

SEQ-03 phải được chạy sau lệnh mine để đảm bảo patterns.csv chứa đầy đủ shuffle_ratio.

## 10. Design Limitations

- Dataset phản ánh lịch sử review, không phải toàn bộ lịch sử mua hàng.
- Sequence truncation có thể loại bỏ các hành vi cũ của user.
- Token encoding làm giảm mức độ chi tiết của dữ liệu review.
- Shuffle ratio chưa cung cấp bằng chứng về statistical significance.
- Execution time được đo một lần cho mỗi configuration, không phải benchmark chuyên sâu.
- Các mức parameter sweep và số lần shuffle là cấu hình được lựa chọn cho Task E.