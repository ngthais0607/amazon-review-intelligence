"""Create a training subset without 3-star reviews from Task B's original CLS sample."""

import argparse
import os
from pathlib import Path
import subprocess


# B ghi các dòng theo đúng thứ tự rows. Chỉ lưu chỉ số của dòng 3 sao;
# các thuộc tính đầu vào của classifier vẫn theo contract ARFF của B.
WRITE_ARFF = "            saver.writeBatch();"
WRITE_INDEX = """
            if (relation.equals("amazon_reviews_cls_train")) {
                java.nio.file.Files.write(file.resolveSibling("train-3-star-indices.txt"),
                        java.util.stream.IntStream.range(0, rows.size())
                                .filter(index -> rows.get(index).rating == 3.0)
                                .mapToObj(Integer::toString)
                                .collect(java.util.stream.Collectors.toList()));
            }"""


def normalized_bytes(path):
    return path.read_bytes().replace(b"\r\n", b"\n")


def replay(jar, data, raw, metadata, out):
    root = Path(__file__).resolve().parent.parent
    preprocessor = root / "src/main/java/ari/data/Preprocessor.java"
    source = preprocessor.read_text(encoding="utf-8")
    anchor_count = source.count(WRITE_ARFF)
    if anchor_count != 1:
        raise ValueError(
            f"Preprocessor.java: expected exactly one replay anchor {WRITE_ARFF.strip()!r} "
            f"(found {anchor_count}). Check Task B's ARFF writer before replaying."
        )

    out.mkdir()
    instrumented = out / preprocessor.name
    instrumented.write_text(source.replace(WRITE_ARFF, WRITE_ARFF + WRITE_INDEX), encoding="utf-8")
    classes = out / "classes"
    classes.mkdir()
    subprocess.run(
        ["javac", "--release", "11", "-encoding", "UTF-8", "-cp", str(jar),
         "-d", str(classes), str(instrumented)],
        check=True,
    )
    subprocess.run(
        ["java", "-Xmx512m", "--add-opens=java.base/java.lang=ALL-UNNAMED",
         "-cp", os.pathsep.join([str(classes), str(jar)]), "ari.Main", "preprocess",
         "--raw", str(raw), "--meta", str(metadata), "--out", str(out)],
        check=True,
    )
    for name in ("train.arff", "test.arff"):
        if normalized_bytes(out / "data" / name) != normalized_bytes(data / name):
            raise ValueError(f"Replayed {name} does not match the supplied Task B ARFF")

    header, marker, records = normalized_bytes(data / "train.arff").partition(b"\n@data\n")
    rows = [row for row in records.split(b"\n") if row.strip()]
    indices = [int(line) for line in (out / "data/train-3-star-indices.txt").read_text().splitlines()]
    if (not marker or not rows or not indices or indices != sorted(set(indices))
            or indices[0] < 0 or indices[-1] >= len(rows)):
        raise ValueError("Invalid ARFF or 3-star row indices")
    if any(not rows[index].endswith(b",NonPositive") for index in indices):
        raise ValueError("A 3-star row does not have the NonPositive label")

    excluded = set(indices)
    retained = [row for index, row in enumerate(rows) if index not in excluded]
    subset = out / "train-without-3-stars.arff"
    subset.write_bytes(header + marker + b"\n".join(retained) + b"\n")
    print(f"{subset}: {len(retained)} retained, {len(excluded)} 3-star rows removed")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("data", type=Path, help="directory containing the Task B train.arff and test.arff")
    parser.add_argument("raw", type=Path)
    parser.add_argument("metadata", type=Path)
    parser.add_argument("out", type=Path, help="new output directory")
    args = parser.parse_args()
    replay(args.jar, args.data, args.raw, args.metadata, args.out)


if __name__ == "__main__":
    main()
