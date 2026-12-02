# Phần B — Dữ liệu: thu thập, làm sạch, tạo subset và EDA

Người thực hiện: Người B. Code: package `ari.data`; lệnh `profile` và `preprocess` của `datamining.jar`. Số liệu đo ngày 2026-12-02 trên dữ liệu thật, config mặc định (`config/config.json`), seed 42.

## 1. Nguồn dữ liệu

Bộ **Amazon Reviews 2023** (McAuley Lab, UCSD), danh mục **Video_Games**, bản raw đầy đủ (không dùng bản 5-core, vì bản đó đã lọc user theo số review và làm lệch phân bố).

| File | Kích thước | Số bản ghi |
| --- | --- | --- |
| `Video_Games.jsonl.gz` (review) | 814,206,092 byte | 4,624,615 |
| `meta_Video_Games.jsonl.gz` (sản phẩm) | 103,096,082 byte | 137,269 |

Mỗi dòng là một object JSON. Review có các trường `rating`, `title`, `text`, `asin`, `parent_asin`, `user_id`, `timestamp` (epoch millisecond, UTC), `helpful_vote`, `verified_purchase`. Metadata được join qua `parent_asin`, và chỉ dùng trường `categories` (đường dẫn danh mục). URL và lệnh tải nằm trong `data/data_sources.md`. File raw không được đưa vào gói nộp.

## 2. Pipeline

Hai lệnh, đều đọc thẳng file `.gz` theo kiểu streaming (từng dòng, không giải nén ra đĩa, không nạp cả file vào RAM):

- **`profile`** (lượt khảo sát): thống kê toàn bộ file → `data_profile.json`. Mất 21 giây; chạy được với heap 256 MB.
- **`preprocess`** (2 lượt đọc raw): lượt 1 làm sạch và đếm số review sạch của mỗi user; lượt 2 làm sạch lại theo cùng luật, lấy mẫu subset CLS và gom subset SEQ. Mất 60 giây với heap 512 MB.

Những điểm thiết kế chính:

- **Nhận dạng gzip theo nội dung**, bằng 2 byte đầu `1F 8B`, không dựa vào đuôi file. File gzip hỏng hoặc bị cắt cụt thì báo lỗi rõ ràng (mã thoát 2), không âm thầm bỏ qua.
- **Dòng JSON hỏng** thì bỏ qua và đếm; log chỉ ghi số dòng và loại lỗi, không ghi nội dung review.
- **Đếm review mỗi user** (2,77 triệu user) bằng bảng băm trên mảng số nguyên với khóa là hash 64-bit của `user_id`, tốn khoảng 12–24 byte mỗi khóa thay vì khoảng 130 byte như `HashMap<String,Integer>`. Xác suất trùng hash khoảng n²/2⁶⁵ ≈ 2·10⁻⁷, không ảnh hưởng tới thống kê.
- **Tất định:** cùng file raw và cùng seed thì `train.arff`, `test.arff`, `seq_reviews.jsonl` giống hệt từng byte (đã chạy lại để kiểm; checksum ở mục 7).

## 3. Chất lượng dữ liệu raw (`data_profile.json`)

- 4,624,615 dòng, **0 dòng JSON hỏng**, cả 10 trường đều không thiếu và không sai kiểu ở bất kỳ bản ghi nào.
- Timestamp từ 1998-11-17 đến 2023-09-12, không có giá trị ngoài khoảng 1996–2023.
- Không review nào rỗng cả title lẫn text; 3,618 review chỉ có title (`text` rỗng).
- 2,766,656 user; 117,742 user có ≥ 5 review. Phân bố rất lệch: phần lớn user chỉ viết 1 review, user viết nhiều nhất có 664 review.
- 53,653 bản ghi trùng khóa `(user_id, parent_asin, timestamp)`.
- HTML lẫn trong text: khoảng 15,6% review có thẻ `<br />`, ngoài ra có entity như `&#34;`, `&quot;`, `&amp;` (đo trên 300 nghìn dòng đầu).

## 4. Làm sạch (audit)

Luật áp dụng chung cho cả hai subset, theo thứ tự; mỗi bản ghi chỉ tính vào lý do đầu tiên nó vi phạm. Số bản ghi bị loại ghi trong `cls_manifest.json` và `seq_manifest.json`.

| # | Luật | Bị loại | Còn lại |
| --- | --- | --- | --- |
| 0 | Dòng JSON hỏng hoặc không phải object | 0 | 4,624,615 |
| 1 | Thiếu hoặc sai `rating` ∈ [1,5], `user_id`, `parent_asin`, `timestamp`, `verified_purchase` | 0 | 4,624,615 |
| 2 | `timestamp` ngoài [1996-01-01, 2024-01-01) UTC | 0 | 4,624,615 |
| 3 | Title và text đều rỗng sau khi làm sạch | 0 | 4,624,615 |
| 4 | Trùng `(user_id, parent_asin, timestamp)`, giữ bản đầu | 53,653 | **4,570,962** |

Làm sạch text: bỏ thẻ `<br>`, giải mã entity HTML, bỏ ký tự điều khiển, gộp khoảng trắng; giữ nguyên chữ hoa/thường (bộ lọc của Weka sẽ chuyển về chữ thường). Trên dữ liệu này chỉ luật 4 thực sự loại bản ghi, nhưng các luật 0–3 vẫn được giữ vì đã kiểm trên fixture có bản ghi lỗi cố ý.

## 5. Leakage audit: title tự sinh lộ rating

Bản subset CLS đầu tiên ghép `title + text`. Khi kiểm tra thì thấy **2,076/16,000 review train (13%) bắt đầu bằng title tự sinh** "One Star" … "Five Stars". Amazon tự điền title này từ số sao khi người dùng không đặt title, nên trong 2,076 trường hợp có tới 2,073 trường hợp title đoán đúng nhãn. Nếu giữ lại, model sẽ học số sao qua chữ "five"/"one" thay vì học sentiment.

Quyết định (thống nhất với C): **`review_text` của CLS chỉ lấy `text`, bỏ hẳn title**; `text_length` tính lại theo nội dung đó; 3,564 review chỉ có title bị loại khỏi CLS. Sau khi sửa, số dòng bắt đầu bằng "N Stars" là 0 ở train và 1 ở test (review mà chính người dùng gõ "Five Stars" vào phần text; đây là nội dung thật nên giữ). Các trường `rating`, `helpful_vote`, `user_id` không có trong ARFF. Việc filter chỉ được fit bên trong từng fold thuộc pipeline của C.

## 6. Subset

### 6.1 CLS (phân loại sentiment, cho C và D)

- Tập đủ điều kiện: 4,567,398 bản ghi sạch có text khác rỗng (3,403,192 Positive, 1,164,206 NonPositive). Nhãn: Positive nếu rating ≥ 4, NonPositive nếu rating ≤ 3.
- **Lấy mẫu phân tầng 20,000 bản ghi** (reservoir sampling riêng cho mỗi nhãn, hạn mức theo tỷ lệ thật): 14,902 Positive + 5,098 NonPositive. Giữ tỷ lệ lệch tự nhiên 74,5/25,5; việc cân bằng lớp, nếu cần, do `ClassBalancer` trong pipeline của C đảm nhận.
- **Tách 80/20 phân tầng**: train 16,000 (11,922 / 4,078), test 4,000 (2,980 / 1,020).
- ARFF xuất bằng `ArffSaver`: `review_text` (string), `verified_purchase` {true,false}, `text_length` (numeric), `label` {Positive,NonPositive}.

![Phân bố rating và tỷ lệ nhãn](figures/fig_b1_rating_label.png)

*Hình B1. Bên trái: phân bố rating trên toàn bộ dữ liệu, tô màu theo nhãn; 5★ chiếm 61,1%. Bên phải: tỷ lệ nhãn của toàn bộ dữ liệu, train và test trùng nhau ở mức 74,5/25,5, cho thấy cả bước lấy mẫu lẫn bước tách đều giữ phân tầng.*

![Độ dài review theo nhãn](figures/fig_b2_text_length.png)

*Hình B2. Độ dài review (số token) trên tập train. Review NonPositive dài hơn rõ rệt: trung vị 37 token so với 21, p90 là 164 so với 116. Review Positive tập trung ở rất ngắn ("Great game", "Works great"). `text_length` vì vậy có thể là một đặc trưng hữu ích; phân bố có đuôi dài (max 5,915), cột cuối gộp mọi giá trị > 400.*

### 6.2 SEQ (khai phá mẫu tuần tự, cho E)

- User có ≥ 5 review sạch: 114,872. Chọn ngẫu nhiên, tất định theo seed, **5,000 user** → 44,375 review, sắp theo user rồi theo thời gian.
- `platform_group` lấy từ `categories` của metadata theo bảng E đã chốt (mục "platform_group (E chốt)" trong `data/data_sources.md`). Nguyên tắc: ưu tiên platform cụ thể; phụ kiện đi theo platform của nó; máy đời cũ của PlayStation/Nintendo/Xbox vào đúng hãng; Mac và Linux vào PC; VR, danh mục rỗng hoặc chung chung vào Other. Mọi `parent_asin` trong SEQ đều có metadata. Không sản phẩm nào có đường dẫn danh mục nhắc tới hai platform.

![Độ dài sequence](figures/fig_b3_sequence_length.png)

*Hình B3. Số review mỗi user trong subset SEQ: trung vị 6, p90 là 14, tối đa 596. Đa số sequence ngắn (32% user có đúng 5 review). Có 31 user vượt 50 review; E cắt các sequence này theo `sequence.maxEvents = 50`.*

![platform_group](figures/fig_b4_platform_group.png)

*Hình B4. Phân bố `platform_group` trong SEQ. Bốn hệ sinh thái lớn chiếm 93,8%. Nếu dùng bảng đề xuất ban đầu (xếp mọi máy đời cũ vào Legacy) thì Legacy chiếm 45% và che mất thông tin hãng; bảng của E giảm Legacy xuống 1,7%.*

## 7. Tái lập

```
java -Xmx512m -jar datamining.jar profile    --raw data/raw/Video_Games.jsonl.gz
java -Xmx512m -jar datamining.jar preprocess --raw data/raw/Video_Games.jsonl.gz --meta data/raw/meta_Video_Games.jsonl.gz
python3 scripts/eda_charts.py --data output/data --out docs/report/figures   # cần matplotlib
```

| File | SHA-256 |
| --- | --- |
| `train.arff` | `e777459d8fa6c85bfb82b92e4533852177bac32105093733f2c61e82b8329690` |
| `test.arff` | `fe3783dc79562d4391cdbc14df187d1b08d2b92759192f7f5ae8974f0f881ebf` |
| `seq_reviews.jsonl` | `a8c57e2dcd77b439e699376edc292fdf591acfebff622f78fb5114baa082b4d2` |

Kiểm thử tự động: 80 test JUnit. Đáng chú ý nhất là test so khớp từng dòng subset CLS trên fixture với một cài đặt độc lập của các luật làm sạch, và test so phân bố `platform_group` với kết quả tính bằng Python.

## 8. Hạn chế

- Chỉ một danh mục (Video_Games); kết luận không tự động mở rộng sang danh mục khác.
- Bỏ title làm mất một phần thông tin thật (title do người dùng tự viết, ví dụ "Disappointing"). Đây là cái giá có chủ đích để loại leakage, vì không phân biệt chắc chắn được title tự sinh với title tự viết.
- Khóa trùng chỉ bắt bản ghi trùng tuyệt đối theo `(user_id, parent_asin, timestamp)`; review gần giống nhau (đăng lại, sai lệch vài giây) không bị loại.
- 4,5% review SEQ thuộc Other, chủ yếu do `categories` rỗng (1,201 review); các review này không gắn được platform.
- Đếm user dựa trên hash 64-bit; về lý thuyết hai user có thể trùng hash, nhưng xác suất không đáng kể (mục 2).
