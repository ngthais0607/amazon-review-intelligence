# Nguồn dữ liệu — Task B (Người B)

Dataset: **Amazon Reviews 2023** (McAuley Lab, UCSD), danh mục **Video_Games**.
Trang chủ: https://amazon-reviews-2023.github.io/

File raw **không** đưa vào repo (`data/raw/` nằm trong `.gitignore`) và không đưa vào ZIP nộp bài.

## File đã tải

| File | URL | Kích thước (byte) | Số dòng (record) |
| --- | --- | --- | --- |
| `data/raw/Video_Games.jsonl.gz` | https://mcauleylab.ucsd.edu/public_datasets/data/amazon_2023/raw/review_categories/Video_Games.jsonl.gz | 814,206,092 | 4,624,615 |
| `data/raw/meta_Video_Games.jsonl.gz` | https://mcauleylab.ucsd.edu/public_datasets/data/amazon_2023/raw/meta_categories/meta_Video_Games.jsonl.gz | 103,096,082 | 137,269 |

- Ngày tải: 2026-12-02. Toàn vẹn: `gzip -t` qua cả hai file.
- Lệnh tải (tải tiếp được khi bị ngắt):
  `curl -L --http1.1 -C - --retry 5 -o data/raw/<file> <URL>`
- Định dạng: JSON Lines nén gzip, mỗi dòng một object. Pipeline đọc trực tiếp file `.gz` (streaming), không giải nén ra đĩa.

## Schema review (đo trên 10,000 dòng đầu)

| Trường | Kiểu JSON | Có mặt | Ví dụ | Dùng trong Task B |
| --- | --- | --- | --- | --- |
| `rating` | number (float) | 10000/10000 | `4.0` | Chỉ để tạo `label`; trường `rating` của SEQ |
| `title` | string | 10000/10000 | `"It's pretty sexual. Not my fav"` | Không dùng |
| `text` | string | 10000/10000 | `"I'm playing on ps5 and ..."` | → `review_text`, `text_length` |
| `images` | array | 10000/10000 | `[]` | Không dùng |
| `asin` | string | 10000/10000 | `"B07DJWBYKP"` | Không dùng (biến thể sản phẩm) |
| `parent_asin` | string | 10000/10000 | `"B07DK1H3H5"` | Khóa join với metadata; SEQ |
| `user_id` | string | 10000/10000 | `"AGCI7FAH4GL5FI65HYLKWTMFZ2CQ"` | Gom chuỗi SEQ; **không** làm feature |
| `timestamp` | number (int) | 10000/10000 | `1608186804795` | Lọc 1996–2023; thứ tự SEQ |
| `helpful_vote` | number (int) | 10000/10000 | `0` | **Không** làm feature |
| `verified_purchase` | boolean | 10000/10000 | `true` | → `verified_purchase` {true,false} |

Missing value và kiểu lệch trên **toàn bộ** file đo bằng `profile` (`data_profile.json`, 2026-12-02, 21 giây, chạy được với `-Xmx256m`):

- 4,624,615 dòng, 0 dòng JSON hỏng, 0 trường thiếu hoặc sai kiểu ở cả 10 trường.
- Rating: 1★ 589,519 · 2★ 249,878 · 3★ 340,086 · 4★ 617,251 · 5★ 2,827,881 → Positive 3,445,132 (74.5%), NonPositive 1,179,483.
- Token của `text` đã làm sạch (= `text_length`, không title): min 0, trung vị 24, p90 127, p99 530, max 5,931, trung bình 56.24. Không review nào rỗng cả title lẫn text; 3,618 review có `text` rỗng (chỉ có title).
- Timestamp: 1998-11-17 → 2023-09-12, không có giá trị ngoài 1996–2023.
- 2,766,656 user; 117,742 user có ≥ 5 review (tổng 1,030,529 review), nhiều nhất 664 review/user.
- 53,653 bản ghi trùng khóa `user_id + parent_asin + timestamp`.

### Timestamp

Số nguyên **13 chữ số = Unix epoch millisecond (UTC)**. Ví dụ `1608186804795` → 2020-12-17 06:33:24.795 UTC.
Có giá trị tròn giây (`1490877431000`), là dữ liệu cũ chỉ lưu đến giây rồi nhân 1000.
Ngưỡng lọc 1996–2023 vì vậy so sánh theo millisecond:
`[1996-01-01T00:00:00Z, 2024-01-01T00:00:00Z)` = `[820454400000, 1704067200000)`.

## Schema metadata (đo trên toàn bộ 137,269 dòng)

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `parent_asin` | string | Có ở mọi dòng; khóa join |
| `categories` | array of string | Có ở mọi dòng nhưng **12,637 dòng (9.2%) là mảng rỗng** |
| `main_category` | string / null | 11,035 null; 81,255 là "Video Games", phần còn lại là danh mục khác (Computers, All Electronics, ...) |
| `title`, `average_rating`, `rating_number`, `features`, `description`, `images`, `videos`, `details`, `bought_together` | — | Không dùng trong Task B |
| `price` | float / null / **string** (36 dòng) | Không dùng; ghi lại vì kiểu không nhất quán |
| `store`, `author`, `subtitle` | có null | Không dùng |

## Giá trị thực tế của `categories` (gửi E để chốt ánh xạ `platform_group`)

`categories` là đường dẫn cây danh mục, phần tử đầu là gốc.

- Cấp 1: `Video Games` 124,619; rỗng 12,637; `Purchase Circles` 13.
- Cấp 2 (số sản phẩm): Legacy Systems 50,925 · PC 37,500 · Nintendo Switch 12,352 · PlayStation 4 10,145 · Xbox One 6,916 · PlayStation 5 2,001 · Mac 1,356 · PlayStation Digital Content 908 · Xbox Series X & S 646 · Game Genre of the Month 426 · Virtual Reality 349 · Online Game Services 210 · Value Games Under $20/$30/$10 376 · Video Games Accessories 110 · ~40 nhánh khuyến mãi/nhà phát hành nhỏ (< 100 mỗi nhánh).
- Cấp 3 dưới `Legacy Systems`: Nintendo Systems 23,525 · PlayStation Systems 14,987 · Xbox Systems 8,282 · Sega Systems 2,153 · Microconsoles 554 · Atari 389 · Commodore 101 · Handheld 95 · 3DO 45 · Intellivision 43 · ColecoVision 34 · Linux Games 11.
- Cấp sâu hơn có nhánh `Accessories` dưới hầu hết platform (ví dụ `Video Games > Nintendo Switch > Accessories > Controllers`).

Ánh xạ đã chốt: xem mục "platform_group (E chốt, 2026-12-02)" bên dưới.

## platform_group (E chốt, 2026-12-02)

Bảng đề xuất ban đầu của B đã được thay bằng quyết định của E. Cài ở `ari.data.PlatformMapper` (`MAPPING_VERSION` = `E-2026-12-02`). Nguyên tắc: **ưu tiên platform cụ thể trước danh mục chung**; luật theo `categories[2]` xét trước luật theo `categories[1]`.

| Điều kiện | platform_group |
| --- | --- |
| `categories[1]` ∈ {PlayStation 4, PlayStation 5, PlayStation Digital Content}, kể cả phụ kiện bên dưới | PlayStation |
| `categories[1]` ∈ {Xbox One, Xbox Series X & S, Xbox Digital Content}, kể cả phụ kiện | Xbox |
| `categories[1]` = Nintendo Switch, kể cả phụ kiện | Nintendo |
| `categories[1]` ∈ {PC, Mac} | PC |
| Legacy Systems > PlayStation Systems / Nintendo Systems / Xbox Systems | PlayStation / Nintendo / Xbox |
| Legacy Systems > Linux Games | PC |
| Legacy Systems còn lại (Sega, Atari, Commodore, Microconsoles, Handheld Game Systems, 3DO, Intellivision, ColecoVision, không có cấp 3) | Legacy |
| Online Game Services > PlayStation Network / Xbox Live / Nintendo eShop | PlayStation / Xbox / Nintendo |
| `categories[1]` = Video Games Accessories (trên dữ liệu thật không có danh mục con) | Accessories |
| `categories[1]` = Virtual Reality (chỉ có nhánh Standalone Hardware) | Other |
| Danh mục rỗng, chỉ có gốc, không khớp luật nào, hoặc không có metadata | Other |

Ghi chú:
- Luật Online Game Services do B áp nguyên tắc "platform cụ thể trước" của E (210 sản phẩm); E giữ nguyên.
- Nhiều platform: mỗi sản phẩm chỉ có một đường dẫn danh mục, và trên 137,269 sản phẩm không đường dẫn nào nhắc tới hai họ platform (kiểm bằng regex PlayStation/PS, Xbox, Nintendo/Wii/Game Boy/DS, PC/Mac/Linux). Không cần luật cho trường hợp này.
- Phân bố theo sản phẩm (toàn bộ metadata): PC 38,867 · Nintendo 35,892 · PlayStation 28,177 · Xbox 15,918 · Other 14,185 · Legacy 4,120 · Accessories 110.
- E xác nhận ngày 2026-12-02: giữ nguyên bảng này, kể cả luật Online Game Services. `SEQUENCE_DESIGN.md` của E (mục 3.2) đã sửa cho khớp; bản nháp cũ (Accessories và Legacy ưu tiên trước platform) bị bỏ.
- **Chưa chốt (E quyết):** `Video Games - Xbox 360 Kinect` (37 review trong SEQ) đang vào Other. Nếu chuyển sang Xbox: thêm luật vào `PlatformMapper`, chạy lại `preprocess`, cập nhật checksum `seq_reviews.jsonl` và hình B4.
- Fixture: `fixtures/meta.jsonl` có 3 sản phẩm `["Video Games", "Accessories", ...]` (khác `Video Games Accessories` của dữ liệu thật) nên vào Other; `PreprocessorTest` kỳ vọng Accessories 0, Other 51 và đang qua.

## Kết quả preprocess (2026-12-02, config mặc định, seed 42)

Lệnh: `java -Xmx512m -jar target/datamining.jar preprocess --raw data/raw/Video_Games.jsonl.gz --meta data/raw/meta_Video_Games.jsonl.gz` (60 giây, 2 lượt đọc raw). Chạy lại cho `train.arff` giống hệt từng byte.

- Cleaning: 4,624,615 → 4,570,962 bản ghi sạch; chỉ loại 53,653 bản ghi trùng khóa (các luật khác loại 0).
- CLS (sau leakage audit với C, 2026-12-02): `review_text` chỉ lấy `text`, bỏ title; loại thêm 3,564 review chỉ có title. Lấy mẫu phân tầng: 3,403,192 Positive + 1,164,206 NonPositive đủ điều kiện → 14,902 + 5,098. Train 16,000 (Positive 11,922 / NonPositive 4,078), test 4,000 (2,980 / 1,020). Số dòng bắt đầu bằng "N Stars": train 2,076 → 0, test 490 → 1 (dòng còn lại là người dùng tự gõ "Five Stars" vào text, giữ nguyên).
- SEQ: 114,872 user có ≥ 5 review sạch; chọn 5,000 user, 44,375 review. Mọi `parent_asin` đều có metadata.
- `platform_group` của SEQ (bảng của E): Nintendo 12,226 · PlayStation 12,055 · PC 9,405 · Xbox 7,931 · Other 2,000 · Legacy 734 · Accessories 24. Khớp chính xác với phép tính độc lập bằng Python. (Bảng đề xuất cũ cho Legacy 20,039 = 45%.)
- Other 2,000 gồm: `categories` rỗng 1,201 · Game Genre of the Month 294 · Virtual Reality 76 · còn lại là danh mục khuyến mãi/nhà phát hành (Kids and Family 49, Value Games 77, Disney 41, Xbox 360 Kinect 37, ...).

### File giao cho C, D, E (B-6)

Sinh ở `output/data/` (được commit theo quyết định của nhóm, D-014), từ thư mục gốc project, config mặc định, seed 42. Ai chạy lại lệnh trên cũng phải ra đúng checksum này; khác là sai phiên bản code hoặc file raw.

| File | Cho ai | Byte | SHA-256 |
| --- | --- | --- | --- |
| `train.arff` | C, D | 5,325,476 | `e777459d8fa6c85bfb82b92e4533852177bac32105093733f2c61e82b8329690` |
| `test.arff` | C, D | 1,341,095 | `fe3783dc79562d4391cdbc14df187d1b08d2b92759192f7f5ae8974f0f881ebf` |
| `seq_reviews.jsonl` | E | 6,019,792 | `a8c57e2dcd77b439e699376edc292fdf591acfebff622f78fb5114baa082b4d2` |

`seq_reviews.jsonl` sinh theo bảng `platform_group` của E (`E-2026-12-02`); đổi bảng thì sinh lại và cập nhật checksum. `train.arff`/`test.arff` không phụ thuộc bảng này. Bản ARFF ngày 2026-12-02 sau leakage audit (text không title, lấy mẫu phân tầng) **thay thế** bản đầu tiên (`093265a6…`/`b8a17898…`); C, D phải dùng bản mới.

Máy A đối chiếu ngày 2026-12-03: byte và SHA-256 của ba file trên khớp bảng; số trong `cls_manifest.json` và `data_profile.json` khớp các mục ở trên. Máy A không có `data/raw/` nên chưa chạy lại `profile`/`preprocess` từ raw.

## Dữ liệu trong gói nộp (A)

Theo kế hoạch nộp, thư mục `code/` của ZIP chứa dữ liệu đã xử lý, **không** chứa file raw:

| File | Nguồn | Vai trò |
| --- | --- | --- |
| `train.arff`, `test.arff` | `output/data/` (B) | Đầu vào lệnh `run`, `train`, `evaluate`, `predict` |
| `cls_manifest.json`, `seq_manifest.json` | `output/data/` (B) | Ghi lại bộ lọc, seed, số bản ghi của từng subset |
| `sequences.txt`, `token_map.csv` | E dựng từ `seq_reviews.jsonl` | Đầu vào lệnh `mine` |

Người chấm tái tạo từ raw bằng cách tải hai file ở mục "File đã tải" vào `data/raw/` rồi chạy lệnh `preprocess` ở mục "Kết quả preprocess"; kết quả phải trùng checksum ở bảng trên.

