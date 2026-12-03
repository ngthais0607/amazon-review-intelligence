#!/usr/bin/env python3
"""Đóng gói bài nộp (A-42): dựng thư mục MemberIDs_Names/ rồi nén ZIP.

Cấu trúc (theo .agent/PLAN.md, Day 4):
  <name>/report.pdf                    report cuối (--report)
  <name>/code/datamining.jar           jar đã build (mvn clean package hoặc scripts/verify.sh)
  <name>/code/README.md, pom.xml, src/, scripts/, fixtures/, docs/, config/config.json,
             data/data_sources.md     mã nguồn và tài liệu
  <name>/code/train.arff, test.arff, seq_reviews.jsonl, *_manifest.json, data_profile.json
                                       dữ liệu đã xử lý của B (output/data)
  <name>/code/sequences.txt, token_map.csv
                                       đầu vào lệnh mine, do ari.sequence.SequenceBuilder
                                       của E dựng vào output/data (--sequences-dir)
  <name>/code/output/models/           model đã train, chỉ khi có --models
  <name>/code/PACKAGE_MANIFEST.txt     danh sách file, byte, SHA-256

Không đưa vào: file raw (data/raw, *Video_Games.jsonl*), target/ (trừ jar), output/
khác, .git, .agent, .claude, report.docx.

Kiểm trước khi nén: jar có và biên dịch cho Java 11 (class major 55), SHA-256 của
train.arff/test.arff/seq_reviews.jsonl có trong bảng của data/data_sources.md, không có
file raw. Thiếu thứ không bắt buộc (report.pdf, sequences.txt) thì in WARN và vẫn đóng gói;
--strict biến WARN thành lỗi (dùng cho lần đóng gói nộp thật).

Chạy từ gốc project, chỉ cần Python 3 (không thư viện ngoài):
  python scripts/package.py --name "ITITIU001_ITITIU002_Nguyen_Tran" --report report.pdf
  python scripts/package.py --name test_pkg --out dist          # bản thử
Mã thoát: 0 xong, 1 sai tham số, 2 thiếu file bắt buộc hoặc kiểm tra không qua.
"""
import argparse
import hashlib
import os
import re
import shutil
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Mã nguồn và tài liệu chép nguyên cây (đường dẫn tương đối theo ROOT)
SOURCE_ITEMS = ["README.md", "pom.xml", "src", "scripts", "fixtures", "docs",
                "config/config.json", "data/data_sources.md"]
# Dữ liệu đã xử lý của B: output/data/<tên> -> code/<tên>
DATA_FILES = ["train.arff", "test.arff", "seq_reviews.jsonl",
              "cls_manifest.json", "seq_manifest.json", "data_profile.json"]
CHECKSUM_FILES = ["train.arff", "test.arff", "seq_reviews.jsonl"]
SEQUENCE_FILES = ["sequences.txt", "token_map.csv"]
# Tên file/thư mục bỏ qua khi chép cây
SKIP_NAMES = {"__pycache__", ".DS_Store", "Thumbs.db", "report.docx"}
RAW_PATTERN = re.compile(r"(^|/)data/raw/|Video_Games\.jsonl", re.IGNORECASE)


class PackError(Exception):
    def __init__(self, code, message):
        super().__init__(message)
        self.code = code


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def skip(path):
    name = path.name
    return name in SKIP_NAMES or name.startswith("~$") or name.endswith(".pyc")


def copy_item(src, dst):
    if src.is_dir():
        for p in sorted(src.rglob("*")):
            if p.is_file() and not any(skip(part) for part in [p, *p.relative_to(src).parents]
                                       if part.name):
                target = dst / p.relative_to(src)
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(p, target)
    else:
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)


def class_major(jar):
    """Major version của ari/Main.class trong jar (55 = Java 11)."""
    with zipfile.ZipFile(jar) as z:
        data = z.read("ari/Main.class")
    return int.from_bytes(data[6:8], "big")


def build(args):
    warns = []
    name = args.name.strip()
    if not name or re.search(r'[\\/:*?"<>|]', name):
        raise PackError(1, "Invalid --name '%s': must be a folder name without \\ / : * ? \" < > |"
                        % args.name)

    jar = ROOT / "target" / "datamining.jar"
    if not jar.is_file():
        raise PackError(2, "Missing %s: run 'mvn clean package' or 'bash scripts/verify.sh' first"
                        % jar)
    major = class_major(jar)
    if major != 55:
        raise PackError(2, "%s: ari/Main.class has class major %d, expected 55 (Java 11)"
                        % (jar, major))

    data_dir = ROOT / "output" / "data"
    missing = [f for f in DATA_FILES if not (data_dir / f).is_file()]
    if missing:
        raise PackError(2, "Missing processed data in %s: %s" % (data_dir, ", ".join(missing)))
    sources_md = (ROOT / "data" / "data_sources.md").read_text(encoding="utf-8")
    for f in CHECKSUM_FILES:
        digest = sha256(data_dir / f)
        if digest not in sources_md:
            raise PackError(2, "%s: SHA-256 %s not found in data/data_sources.md (data changed?)"
                            % (data_dir / f, digest))

    report = None
    if args.report:
        report = Path(args.report).expanduser()
        if not report.is_absolute():
            report = Path.cwd() / report
        if not report.is_file():
            raise PackError(2, "Missing report file: %s" % report)
        if report.suffix.lower() != ".pdf":
            raise PackError(1, "--report must be a .pdf file: %s" % report)
    else:
        warns.append("no --report: report.pdf is not in the package")

    seq_dir = Path(args.sequences_dir) if args.sequences_dir else ROOT / "output" / "data"
    if not seq_dir.is_absolute():
        seq_dir = Path.cwd() / seq_dir
    seq_found = [f for f in SEQUENCE_FILES if (seq_dir / f).is_file()]
    if len(seq_found) < len(SEQUENCE_FILES):
        warns.append("sequences.txt/token_map.csv not found in %s (owner: E)" % seq_dir)

    models = None
    if args.models:
        models = Path(args.models)
        if not models.is_absolute():
            models = Path.cwd() / models
        have = [m for m in ("DECISIONTREE", "RANDOMFOREST") if (models / m).is_file()]
        if len(have) < 2:
            raise PackError(2, "--models %s must contain DECISIONTREE and RANDOMFOREST" % models)

    if args.strict and warns:
        raise PackError(2, "--strict: " + "; ".join(warns))

    out = Path(args.out)
    if not out.is_absolute():
        out = Path.cwd() / out
    stage = out / name
    if stage.exists():
        shutil.rmtree(stage)
    code = stage / "code"
    code.mkdir(parents=True)

    if report:
        shutil.copy2(report, stage / "report.pdf")
    shutil.copy2(jar, code / "datamining.jar")
    for item in SOURCE_ITEMS:
        src = ROOT / item
        if not src.exists():
            raise PackError(2, "Missing project item: %s" % src)
        copy_item(src, code / item)
    for f in DATA_FILES:
        shutil.copy2(data_dir / f, code / f)
    for f in seq_found:
        shutil.copy2(seq_dir / f, code / f)
    if models:
        for m in ("DECISIONTREE", "RANDOMFOREST"):
            dst = code / "output" / "models" / m
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(models / m, dst)

    files = sorted(p for p in stage.rglob("*") if p.is_file())
    rels = [p.relative_to(stage).as_posix() for p in files]
    raw = [r for r in rels if RAW_PATTERN.search(r)]
    if raw:
        raise PackError(2, "Raw data must not be packaged: " + ", ".join(raw))

    manifest = code / "PACKAGE_MANIFEST.txt"
    with open(manifest, "w", encoding="utf-8", newline="\n") as m:
        m.write("# path\tbytes\tsha256 (paths relative to %s/)\n" % name)
        for p, r in zip(files, rels):
            m.write("%s\t%d\t%s\n" % (r, p.stat().st_size, sha256(p)))
    files.append(manifest)
    rels.append(manifest.relative_to(stage).as_posix())

    zpath = out / (name + ".zip")
    if zpath.exists():
        zpath.unlink()
    with zipfile.ZipFile(zpath, "w", zipfile.ZIP_DEFLATED) as z:
        for p, r in zip(files, rels):
            z.write(p, name + "/" + r)

    total = sum(p.stat().st_size for p in files)
    print("Package: %s" % zpath)
    print("  folder %s/: %d files, %.1f MB unpacked, %.1f MB zipped"
          % (name, len(files), total / 1e6, zpath.stat().st_size / 1e6))
    print("  jar: class major %d (Java 11); data checksums match data/data_sources.md" % major)
    print("  report.pdf: %s" % ("yes" if report else "NO"))
    print("  sequences.txt/token_map.csv: %s" % ("yes" if len(seq_found) == 2 else "NO"))
    print("  trained models: %s" % ("yes" if models else "no (grader runs 'run' to train)"))
    for w in warns:
        print("WARN: " + w)
    return 0


def main():
    ap = argparse.ArgumentParser(description="Build the submission folder MemberIDs_Names/ and its ZIP.")
    ap.add_argument("--name", required=True, help="Folder/ZIP name, e.g. ITITIU001_ITITIU002_Nguyen_Tran")
    ap.add_argument("--report", help="Final report PDF to include as report.pdf")
    ap.add_argument("--sequences-dir", help="Folder with sequences.txt and token_map.csv "
                    "(default: output/data)")
    ap.add_argument("--models", help="Folder with trained DECISIONTREE and RANDOMFOREST to include")
    ap.add_argument("--out", default="dist", help="Output folder (default: dist)")
    ap.add_argument("--strict", action="store_true", help="Fail instead of warn when report.pdf "
                    "or sequence files are missing")
    args = ap.parse_args()
    try:
        return build(args)
    except PackError as e:
        print("ERROR: " + str(e), file=sys.stderr)
        return e.code


if __name__ == "__main__":
    sys.exit(main())
