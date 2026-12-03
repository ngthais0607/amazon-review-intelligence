# Phần A — Kiến trúc, giao diện dòng lệnh và đóng gói

Người thực hiện: Người A. Code: package `ari`, `ari.cli`, `ari.config`, `ari.io` và các interface trong `ari.core`; `pom.xml`; `scripts/verify.sh`. Số liệu đo ngày 2026-12-03 trên nhánh `dev`, JDK 21, Windows 11, config mặc định (`config/config.json`), seed 42.

## 1. Mục tiêu và ràng buộc

Toàn bộ đồ án là **một file `datamining.jar`** chạy được trên máy không có Maven. Người chấm chỉ cần một lệnh:

```
java -jar datamining.jar run --train train.arff --test test.arff
```

Lệnh này huấn luyện J48 và Random Forest trên `--train`, đánh giá cả hai trên `--test`, in bảng so sánh và lưu hai model.

Ràng buộc thiết kế đến từ cách làm việc của nhóm: 5 người viết 5 phần **song song trong 4 ngày**. Vì vậy phần khung phải có sẵn ngay ngày đầu, để mỗi người viết và kiểm phần của mình trước khi các phần khác xong, và khi gộp không ai phải sửa code của người khác.

## 2. Kiến trúc phân tầng

```
                 ari.Main            (gọi System.exit với mã thoát)
                    │
              ari.cli.Cli            Args, Help          [A] điều phối, không chứa thuật toán
               │        │
        ari.config    ari.io                             [A] cấu hình; đường dẫn, ARFF, file kết quả, log
               └───┬────┘
               ari.core              interface + kiểu dữ liệu chung   [A định nghĩa, B–E cài]
   ┌──────────┬────┴─────┬───────────────┬────────────┐
DataPipeline PipelineFactory ReviewClassifier Evaluator SequenceMiner
   [B]          [C]        [C: J48, D: RF]    [D]         [E]
```

| Package | Người | Nội dung |
| --- | --- | --- |
| `ari`, `ari.cli` | A | `Main`, `Cli` (7 lệnh), `Args` (đọc tham số, không dùng thư viện ngoài), `Help`, `AppException`, `ExitCode` |
| `ari.config` | A | `AppConfig` (giá trị mặc định), `ConfigLoader` (đọc JSON bằng Jackson) |
| `ari.io` | A | `PathResolver`, `OutputLayout`, `ArffData` (nạp và kiểm schema ARFF), `ResultFiles`, `SequenceFiles`, `RunLog` |
| `ari.core` | A định nghĩa | 5 interface, các kiểu `ModelKind`, `EvalResult`, `Prediction`, `Pattern`, và `Modules` (tìm cài đặt) |
| `ari.data` | B | `AmazonDataPipeline`: lệnh `profile`, `preprocess` |
| `ari.classify.j48` | C | `TextPipelineFactory` (TF-IDF → InfoGain/Ranker → ClassBalancer tùy chọn), `J48Classifier` |
| `ari.classify.rf`, `ari.eval` | D | `RandomForestClassifier`, `WekaEvaluator` |
| `ari.sequence` | E | `SequenceMiner` (PrefixSpan) |

Phụ thuộc chỉ đi một chiều xuống dưới: `cli` dùng `config`, `io`, `core`; module của B–E chỉ dùng `core` (và `config`, `io` khi cần đọc ARFF). `core` không biết gì về `cli`. Nhờ vậy `Cli` chỉ làm việc điều phối: đọc tham số, nạp và kiểm file, gọi module qua interface, ghi kết quả. Mọi thuật toán nằm trong module của từng người.

## 3. Gắn module bằng ServiceLoader

`ari.core.Modules` tìm cài đặt của từng interface bằng `java.util.ServiceLoader` của Java. Mỗi thành viên đăng ký lớp của mình bằng **một dòng** trong `src/main/resources/META-INF/services/ari.core.<Interface>`. Hiện tại:

| Interface | Cài đặt đã đăng ký |
| --- | --- |
| `DataPipeline` | `ari.data.AmazonDataPipeline` |
| `PipelineFactory` | `ari.classify.j48.TextPipelineFactory` |
| `ReviewClassifier` | `ari.classify.j48.J48Classifier`, `ari.classify.rf.RandomForestClassifier` |
| `Evaluator` | `ari.eval.WekaEvaluator` |
| `SequenceMiner` | chưa có (E) |

Lý do chọn cách này thay vì gọi thẳng lớp của từng người trong `Cli`:

- **Không ai sửa `Cli.java` để gắn module.** Gộp code của B, C, D chỉ thêm dòng vào file services; chưa lần gộp nào phải đụng code của A.
- **Thiếu module vẫn build và chạy được.** Lệnh cần module chưa có thì báo `No <X> implementation yet (owner: member Y)` với mã thoát 3, thay vì lỗi biên dịch. Ngày đầu, khi chỉ có khung, cả 7 lệnh đã chạy được tới bước này.
- **Kiểm thử độc lập.** Test của A đăng ký module giả trong `src/test/resources/META-INF/services` (ZeroR, evaluator đơn giản, miner duyệt toàn bộ). Maven đặt thư mục test trước thư mục main trên classpath, nên test CLI luôn dùng module giả: chạy nhanh (khoảng 0,9 giây) và không phụ thuộc kết quả của model thật.

Khi đóng jar, maven-shade-plugin gộp các file services của mọi module (`ServicesResourceTransformer`), nên jar cuối cùng thấy đủ cài đặt.

## 4. Giao diện dòng lệnh

| Lệnh | Việc | Module dùng |
| --- | --- | --- |
| `run --train <f> --test <f>` | Huấn luyện J48 và RF, đánh giá holdout, in bảng so sánh, lưu hai model | C, D |
| `profile --raw <f>` | Thống kê file review raw | B |
| `preprocess --raw <f> --meta <f>` | Làm sạch, tạo subset CLS/SEQ, xuất ARFF | B |
| `train --model j48\|rf --train <f>` | Huấn luyện và lưu một model | C hoặc D |
| `evaluate --train <f> [--test <f>] [--model j48\|rf\|all] [--folds k] [--exp id]` | Cross-validation k-fold, thêm holdout nếu có `--test` | C, D |
| `predict --model <file> --test <f> [--kind j48\|rf]` | Nạp model đã lưu và dự đoán | C hoặc D |
| `mine --sequences <f> [--token-map <f>] [--min-support s] [--max-length n]` | Khai phá sequential pattern | E |

Tùy chọn chung cho mọi lệnh: `--config <file>`, `--out <dir>` (mặc định `./output`), `--seed <n>`, `--set khóa=giá trị`. `java -jar datamining.jar --help` và `<lệnh> --help` in hướng dẫn. Thông báo in ra console viết tiếng Anh không dấu, vì console Windows hiển thị sai tiếng Việt.

**Mã thoát.** Người chấm và script nhận biết loại lỗi qua mã thoát:

| Mã | Ý nghĩa | Ví dụ |
| --- | --- | --- |
| 0 | Thành công | |
| 1 | Sai tham số hoặc khóa cấu hình | Lệnh không tồn tại, thiếu `--test`, `--set j48.nope=1` |
| 2 | Thiếu file hoặc sai schema | `--train nope.arff`, ARFF có `label` không nằm cuối hoặc sai giá trị nhãn |
| 3 | Lỗi khi chạy | Module chưa có, lỗi trong Weka |

Lỗi có chủ đích luôn nêu tên file và thuộc tính gây lỗi, ví dụ `Header of test.arff differs from train.arff: ...`.

## 5. Đường dẫn, cấu hình và khả năng tái lập

**Đường dẫn.** Mọi đường dẫn người dùng đưa vào đều đi qua `PathResolver`: đường dẫn tương đối được hiểu theo **thư mục đang đứng khi gọi lệnh**, không theo vị trí của jar. Đường dẫn tuyệt đối và đường dẫn có dấu cách đều dùng được (xem mục 7).

**Cấu hình.** Mọi tham số của thí nghiệm nằm trong `config/config.json`: seed, kích thước subset, bộ lọc văn bản, tham số J48/RF, số fold, tham số sequence. `ConfigLoader` gộp file lên giá trị mặc định trong `AppConfig` và **từ chối khóa lạ**, để gõ sai tên khóa thì báo lỗi ngay chứ không âm thầm dùng giá trị mặc định. Có thể ghi đè từ dòng lệnh, ví dụ `--set rf.numIterations=200 --seed 7`. Không có `--config` thì CLI dùng `./config/config.json` nếu có, không thì dùng giá trị mặc định. Test `ConfigLoaderTest.projectConfigMatchesDefaults` bảo đảm file config và giá trị mặc định trong code không lệch nhau.

**Ghi lại mỗi lần chạy.** `RunLog` ghi vào `output/logs/`:

- `run.log`: thời điểm, lệnh đầy đủ, môi trường (phiên bản Java, Weka, hệ điều hành, số CPU, heap tối đa) và mã thoát; nếu lỗi thì kèm stack trace.
- `config.used.json`: cấu hình **thực dùng** sau khi đã áp `--set`, `--seed`.

Nhờ vậy mỗi dòng trong `metrics.csv` truy được về đúng cấu hình đã tạo ra nó. Cùng dữ liệu, cùng `config.used.json` thì chạy lại cho cùng kết quả.

## 6. Output

```
output/
  models/DECISIONTREE, RANDOMFOREST     model đã huấn luyện (Weka FilteredClassifier, gồm cả pipeline văn bản)
  classification/metrics.csv            mỗi lần chạy nối thêm dòng, cột cố định
                 predictions.csv        model,index,actual,predicted,prob_positive
  sequence/patterns.csv                 pattern,length,support_abs,support_rel,shuffle_ratio
  data/                                 file của B: data_profile.json, train/test.arff, subset, manifest
  logs/run.log, config.used.json
```

`metrics.csv` có 21 cột cố định: định danh lần chạy (`timestamp`, `experiment_id`, `model`, `split`, `folds`, `seed`), metric (macro-F1, accuracy, weighted-F1, Kappa, ROC-AUC, precision/recall/F1 từng lớp), chi phí (`train_ms`, `predict_ms`, `model_bytes`) và confusion matrix. Model lưu **cả pipeline văn bản** đã fit cùng classifier, nên `predict` trên file mới cho đúng kết quả như lúc đánh giá. Ý nghĩa chính xác từng cột, nhất là cột thời gian theo `split`, ghi ở `docs/CONTRACTS.md`.

## 7. Kiểm thử và đóng gói

**Build.** Maven, Java 11 (`--release 11`), Weka `weka-stable` 3.8.6 khóa cứng một phiên bản, Jackson 2.17.2, JUnit 5. maven-shade-plugin đóng toàn bộ vào `target/datamining.jar` (29.814.735 byte), có `Main-Class: ari.Main` và `Add-Opens: java.base/java.lang` trong manifest để Weka chạy được trên Java 17 trở lên mà người chấm không cần thêm cờ.

**Test tự động.** 86 test JUnit, 0 lỗi, 1 test bỏ qua có chủ đích trên Windows (test quyền đọc file của B). Phần của A gồm `ArgsTest`, `ConfigLoaderTest`, `PathResolverTest`, `ArffDataTest` và `CliTest`; `CliTest` chạy end-to-end `run`, `train`, `evaluate`, `predict`, `mine` trên `fixtures/` đặt trong thư mục có dấu cách (với module giả); `profile` và `preprocess` được kiểm qua CLI trong test của B (`AmazonDataPipelineTest`, `PreprocessorTest`).

**Kiểm một lệnh.** `bash scripts/verify.sh` build, chạy toàn bộ test rồi chạy jar trong một thư mục tạm có dấu cách, kiểm mã thoát của: `--help` (0), lệnh sai (1), thiếu `--test` (1), thiếu file (2), khóa config sai (1), `run` (0), `profile` (0). `mine` hiện trả 3 vì chưa có module của E. Script chạy được cả khi thư mục project có dấu cách.

**Fixture.** `fixtures/` có 300 review raw (gồm 5 bản ghi lỗi có chủ đích), metadata, cặp `train.arff`/`test.arff` (236/59 dòng) và chuỗi sequence nhỏ kèm đáp án duyệt toàn bộ. Fixture sinh tất định bằng `scripts/make_fixtures.py` (seed 42), để từng người kiểm phần của mình mà không cần dữ liệu thật.

**Chạy thật qua jar.** Để kiểm đúng tình huống của người chấm, jar được chạy trong một thư mục giả lập gói nộp có dấu cách trong tên (`goi nop thu/code/`), chỉ gồm `datamining.jar`, `config/config.json`, `train.arff` (16.000 dòng) và `test.arff` (4.000 dòng), với JDK 21, 8 CPU, heap mặc định 4 GB:

```
java -jar datamining.jar run --train train.arff --test test.arff
```

| Model | Macro-F1 | Accuracy | Kappa | ROC-AUC | Train (ms) | Predict (ms) | Model (byte) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| J48 (`DECISIONTREE`) | 0,7236 | 0,8030 | 0,4488 | 0,7562 | 219.483 | 313 | 563.981 |
| Random Forest (`RANDOMFOREST`) | 0,7557 | 0,8380 | 0,5173 | 0,8658 | 61.235 | 2.103 | 52.709.257 |

Cả lệnh mất 295 giây, mã thoát 0. Ba điểm rút ra:

- **Tái lập được.** Mọi metric và confusion matrix trùng từng chữ số với kết quả D chạy trên máy khác (`output/classification/metrics.csv`), và model J48 trùng đúng dung lượng C đo. `config.used.json` của lần chạy giống hệt `config/config.json` (seed 42).
- **Đường dẫn.** `run` chạy bằng đường dẫn tương đối ngay trong thư mục nộp. `predict` chạy được bằng đường dẫn tuyệt đối từ một thư mục khác không có `config/`, và bằng đường dẫn tương đối từ thư mục cha; cả hai cho đúng 4.000/4.000 nhãn và cùng xác suất như lúc `run`.
- **Bộ nhớ.** Chạy lại với `java -Xmx1g` (heap tối đa 1 GB): mã 0, 268 giây, metric và dung lượng model giống hệt lần chạy heap 4 GB. Máy chấm có 1 GB heap trống là đủ cho `run` trên tập 20.000 review.
- **Dung lượng.** Model Random Forest (100 cây, không giới hạn độ sâu) nặng khoảng 52,7 MB, gấp khoảng 93 lần J48, vì mỗi cây được lưu đầy đủ cùng pipeline văn bản. Cần tính tới khi đóng gói nếu nộp kèm model đã huấn luyện.

## 8. Hạn chế

- Jar mới chạy thử với JDK 21. Chưa thử trên Java 11 thật (dự kiến ở bước clean-room test).
- `Modules` lấy cài đặt **đầu tiên** của mỗi interface. Hiện mỗi interface chỉ có một cài đặt thật (`ReviewClassifier` có hai nhưng khác `kind`), nên không phát sinh nhập nhằng; nếu sau này có hai cài đặt cùng loại thì phải thêm cơ chế chọn.
- Lệnh `mine` và cột `shuffle_ratio` của `patterns.csv` phụ thuộc phần của E.
