# ARCHITECTURE.md — Kiến trúc và luồng xử lý

Mô tả **hiện trạng đã có trong source** (kiểm lần cuối 2026-12-03, `dev` = `e207489`). Bản viết cho report: `docs/report/A_architecture.md`. Phần chưa có code đánh dấu rõ là "chưa có". Quy ước định dạng file trao đổi: `docs/CONTRACTS.md`. Đổi kiến trúc phải qua `.agent/DECISIONS.md` và được người dùng đồng ý (xem `.agent/AGENTS.md`).

## 1. Mục tiêu

Một fat jar `target/datamining.jar` với 7 lệnh: phân loại sentiment review Amazon (Video_Games) bằng J48 và Random Forest (Weka), khai phá sequential pattern bằng PrefixSpan tự cài. Lệnh cho người chấm:

```
java -jar datamining.jar run --train <train.arff> --test <test.arff>
```

## 2. Phân tầng và quyền sở hữu

```
            ari.Main  (System.exit(code))
                │
          ari.cli.Cli  ── Args, Help          [A]  điều phối, không chứa thuật toán
           │       │
   ari.config   ari.io                         [A]  AppConfig/ConfigLoader; PathResolver, OutputLayout,
           │       │                                ArffData, ResultFiles, SequenceFiles, RunLog
           └───┬───┘
         ari.core  (interface + kiểu dữ liệu)  [A sở hữu, B–E cài]
      ┌────────┼───────────┬──────────┬───────────┐
 DataPipeline  PipelineFactory  ReviewClassifier  Evaluator  SequenceMiner
   [B]            [C]         [C: J48, D: RF]      [D]          [E]
 ari.data   ari.classify.j48   ari.classify.rf   ari.eval    ari.sequence (chưa có)
```

| Package | Chủ | Trạng thái source |
| --- | --- | --- |
| `ari`, `ari.cli`, `ari.config`, `ari.io`, `ari.core` | A | Có, build và test qua |
| `ari.data` | B | Có: `AmazonDataPipeline` (đã đăng ký) |
| `ari.classify.j48` | C | Có: `TextPipelineFactory`, `J48Classifier`, `ZeroRBaseline` (đã đăng ký) |
| `ari.classify.rf`, `ari.eval` | D | Có: `RandomForestClassifier`, `WekaEvaluator` (đã đăng ký) |
| `ari.sequence` | E | Chưa có |

Phụ thuộc chỉ đi xuống: `cli` → `config`/`io`/`core`; module B–E chỉ phụ thuộc `core` (+ `config`). `core` không phụ thuộc `cli`.

## 3. Cơ chế gắn module (ServiceLoader)

`ari.core.Modules` tìm cài đặt bằng `ServiceLoader`:

- `dataPipeline()`, `pipelineFactory()`, `evaluator(config)`, `sequenceMiner()`: lấy cài đặt **đầu tiên** tìm thấy.
- `classifier(kind, config)`: lấy cài đặt **đầu tiên** có `kind()` khớp; gọi `configure(config)` một lần.
- Thiếu cài đặt: `AppException` mã 3, message `No <X> implementation yet (owner: member Y)`.

Mỗi thành viên thêm **một dòng** tên lớp đầy đủ vào `src/main/resources/META-INF/services/ari.core.<Interface>` (lớp có constructor không tham số). Hiện 4/5 file services đã có cài đặt thật; `ari.core.SequenceMiner` chỉ có dòng comment (chờ E). Shade plugin gộp các file services khi đóng jar (`ServicesResourceTransformer`).

Test đăng ký module giả ở `src/test/resources/META-INF/services` (`FakeClassifiers`, `FakeEvaluator`, `BruteForceMiner` trong `ari.testsupport`). ServiceLoader thấy cả module giả lẫn thật; surefire đặt `test-classes` trước `classes` nên test lấy module giả trước (A-14, kiểm 2026-12-03).

## 4. Luồng xử lý từng lệnh (`Cli.execute`)

Chung: `Args.parse` → kiểm lệnh/`--help` → `loadConfig` (file config rồi `--set`/`--seed`) → `OutputLayout` + `RunLog.start` (ghi `logs/run.log`, `logs/config.used.json`) → chạy lệnh → ghi `exit: <mã>`. `AppException` → in `Error: ...`, mã của nó; exception khác → `Runtime error: ...`, mã 3.

| Lệnh | Luồng | Cần module |
| --- | --- | --- |
| `run` | nạp train/test (`ArffData` kiểm schema) → kiểm cùng header → với mỗi `ModelKind`: `Modules.classifier` → train (đo ms) → `save` → `Evaluator.holdout` → gom `EvalResult` → ghi `metrics.csv` (nối thêm), `predictions.csv` → in bảng so sánh | C, D (classifier, evaluator) |
| `train` | nạp train → classifier → train → `save` vào `models/` | C hoặc D |
| `evaluate` | với mỗi model: `Evaluator.crossValidate` (+ train/`holdout` nếu có `--test`) → `metrics.csv` | C, D |
| `predict` | `load` model → `predict` → `predictions.csv` | C hoặc D |
| `profile` | `DataPipeline.profile(raw, outRoot, config)` | B |
| `preprocess` | `DataPipeline.preprocess(raw, meta, outRoot, config)` | B |
| `mine` | đọc `sequences.txt` (+ `token_map.csv` cạnh nó) → đổi `minSupport` sang số tuyệt đối → `SequenceMiner.mine` → `patterns.csv` | E |

Qua jar, mọi lệnh trừ `mine` đã chạy bằng module thật (`mine` báo mã 3 cho tới khi E gộp).

## 5. Dữ liệu và file

- **ARFF** (B → C, D): `review_text` (string), `verified_purchase` {true,false}, `text_length` (numeric), `label` {Positive,NonPositive} đặt cuối. `ArffData.load` kiểm đúng schema, sai là mã 2.
- **Nhãn**: Positive nếu rating ≥ 4; NonPositive nếu ≤ 3.
- **Sequence** (E): `sequences.txt` mỗi dòng một user, token số nguyên; `token_map.csv` header `id,token`.
- **Output** (`OutputLayout`, gốc `--out`, mặc định `./output`):

```
output/
  models/DECISIONTREE, RANDOMFOREST     (không đuôi)
  classification/metrics.csv            (nối thêm, cột cố định)
                 predictions.csv        (ghi đè: model,index,actual,predicted,prob_positive)
  sequence/patterns.csv                 (pattern,length,support_abs,support_rel,shuffle_ratio)
  data/                                 (B ghi: profile, train/test.arff, subset, manifest)
  logs/run.log, config.used.json
```

- **Cột `metrics.csv`**: `ResultFiles.METRIC_COLUMNS`, khớp `docs/CONTRACTS.md`.

## 6. Cấu hình

`AppConfig` (field public, giá trị mặc định) khớp `config/config.json`. `ConfigLoader`: gộp file lên mặc định, **từ chối khóa lạ**, ghi đè `--set khóa.con=giá trị` theo kiểu của giá trị hiện có. `sequence.minSupport` ≥ 1 là số user tuyệt đối, < 1 là tỷ lệ.

## 7. Mã thoát và lỗi

`ExitCode`: 0 OK, 1 `BAD_ARGUMENTS`, 2 `BAD_INPUT`, 3 `RUNTIME_ERROR`. Lỗi có chủ đích ném `AppException` (`badArgs`, `badInput`, `runtime`).

## 8. Build, đóng gói, kiểm thử

- Maven, Java 11 target, Weka 3.8.6, Jackson 2.17.2, JUnit 5.10.2. Shade plugin tạo `target/datamining.jar` (Main-Class `ari.Main`, `Add-Opens: java.base/java.lang` cho Weka).
- Test của A: `ArgsTest`, `ConfigLoaderTest`, `PathResolverTest`, `ArffDataTest`, `CliTest` (end-to-end trên `fixtures/`, thư mục có dấu cách, module giả). Cả nhóm: 86 test (2026-12-03).
- `scripts/verify.sh`: build + test + smoke test jar. `scripts/make_fixtures.py`: sinh fixtures tất định (seed 42). `scripts/test_guard.py`: kiểm hook của harness.

## 9. Harness cho agent (`.claude/`)

Hook `PreToolUse` (`guard.py`) thực thi ba tầng: chặn git ghi và sửa code của B–E, hỏi trước khi sửa `ari.core`, `pom.xml`, `.claude/`. Hook `SessionStart` (`status.py`) in `.agent/HANDOFF.md` vào ngữ cảnh. Chi tiết ở `.claude/rules/agent-workflow.md`.
