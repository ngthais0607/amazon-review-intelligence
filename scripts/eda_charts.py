#!/usr/bin/env python3
"""EDA charts cho phần report của Người B (Task B, B-7).

Đọc output của `profile` và `preprocess` (không đọc file raw):
  <data>/data_profile.json, cls_manifest.json, seq_manifest.json,
  <data>/train.arff, test.arff, seq_reviews.jsonl
Ghi PNG vào <out>:
  fig_b1_rating_label.png    phân bố rating và nhãn (toàn bộ dữ liệu) + nhãn của train/test
  fig_b2_text_length.png     phân bố độ dài review (text_length) theo nhãn, tập train
  fig_b3_sequence_length.png histogram độ dài sequence (số review mỗi user) của subset SEQ
  fig_b4_platform_group.png  phân bố platform_group trong subset SEQ

Cần matplotlib (pip install matplotlib). Chạy từ gốc project:
  python3 scripts/eda_charts.py --data output/data --out docs/report/figures
In ra số liệu tóm tắt dùng trong docs/report/B_data.md.
"""
import argparse
import json
import statistics
from collections import Counter
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402

# Bảng màu chuẩn (dataviz skill, references/palette.md), chế độ sáng cho report in.
POS = "#257de0"        # categorical slot 1: Positive
NEG = "#f47230"        # categorical slot 2: NonPositive
SINGLE = "#257de0"     # biểu đồ một chuỗi
INK = "#191919"
INK_2 = "#666666"
GRID = "#e6e6e6"

plt.rcParams.update({
    "font.size": 9,
    "axes.edgecolor": INK_2,
    "axes.labelcolor": INK_2,
    "xtick.color": INK_2,
    "ytick.color": INK_2,
    "axes.spines.top": False,
    "axes.spines.right": False,
    "axes.grid": True,
    "axes.grid.axis": "y",
    "grid.color": GRID,
    "grid.linewidth": 0.8,
    "axes.axisbelow": True,
    "axes.titlesize": 10,
    "axes.titlecolor": INK,
    "axes.titlelocation": "left",
    "legend.frameon": False,
    "savefig.dpi": 200,
    "savefig.bbox": "tight",
})


def thousands(x, _pos=None):
    return f"{int(x):,}"


def read_arff_rows(path):
    """Trả về [(text_length, label)] từ ARFF do ArffSaver ghi (label, length ở cuối dòng)."""
    rows, in_data = [], False
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not in_data:
                in_data = line.strip().lower() == "@data"
                continue
            if line:
                _rest, length, label = line.rsplit(",", 2)
                rows.append((int(float(length)), label))
    return rows


def fig_rating_label(profile, cls, out):
    dist = profile["rating"]["distribution"]
    stars = ["1.0", "2.0", "3.0", "4.0", "5.0"]
    counts = [dist.get(s, 0) for s in stars]
    total = sum(counts)

    fig, (ax, ax2) = plt.subplots(1, 2, figsize=(8, 3.2), gridspec_kw={"width_ratios": [3, 2]})
    colors = [NEG, NEG, NEG, POS, POS]
    bars = ax.bar([f"{int(float(s))}★" for s in stars], counts, color=colors, width=0.72)
    for b, c in zip(bars, counts):
        ax.text(b.get_x() + b.get_width() / 2, c, f"{c / total:.1%}", ha="center", va="bottom",
                color=INK, fontsize=8)
    ax.yaxis.set_major_formatter(thousands)
    ax.set_title(f"Rating distribution, all {total:,} reviews")
    ax.set_ylabel("Reviews")
    ax.bar([0], [0], color=POS, label="Positive (≥ 4★)")
    ax.bar([0], [0], color=NEG, label="NonPositive (≤ 3★)")
    ax.legend(loc="upper left", fontsize=8)

    # Nhãn của train/test: thanh 100% chồng, chứng minh tách phân tầng giữ tỷ lệ.
    lc = cls["label_counts"]
    sets = [("All data", profile["label"]["Positive"], profile["label"]["NonPositive"]),
            ("Train", lc["train"]["Positive"], lc["train"]["NonPositive"]),
            ("Test", lc["test"]["Positive"], lc["test"]["NonPositive"])]
    names = [s[0] for s in sets]
    pos_share = [s[1] / (s[1] + s[2]) for s in sets]
    ax2.barh(names, pos_share, color=POS, height=0.55, edgecolor="white", linewidth=2)
    ax2.barh(names, [1 - p for p in pos_share], left=pos_share, color=NEG, height=0.55,
             edgecolor="white", linewidth=2)
    for i, (name, p, n) in enumerate(sets):
        ax2.text(pos_share[i] / 2, i, f"{pos_share[i]:.1%}", ha="center", va="center", color="white", fontsize=8)
        ax2.text(pos_share[i] + (1 - pos_share[i]) / 2, i, f"{1 - pos_share[i]:.1%}", ha="center",
                 va="center", color="white", fontsize=8)
    ax2.set_xlim(0, 1)
    ax2.invert_yaxis()
    ax2.grid(False)
    ax2.set_xticks([])
    ax2.spines["bottom"].set_visible(False)
    ax2.spines["left"].set_visible(False)
    ax2.tick_params(left=False)
    ax2.set_title("Label ratio: all data vs. train/test")
    fig.tight_layout()
    fig.savefig(out)
    plt.close(fig)


def fig_text_length(rows, out, cap=400, step=10):
    pos = [n for n, l in rows if l == "Positive"]
    neg = [n for n, l in rows if l == "NonPositive"]
    bins = list(range(0, cap + step, step))
    fig, ax = plt.subplots(figsize=(8, 3.4))
    for vals, color, name in ((pos, POS, "Positive"), (neg, NEG, "NonPositive")):
        clipped = [min(v, cap) for v in vals]
        ax.hist(clipped, bins=bins, density=True, histtype="step", linewidth=2, color=color,
                label=f"{name} (n={len(vals):,}, median {statistics.median(vals):.0f})")
        med = statistics.median(vals)
        ax.axvline(med, color=color, linewidth=1, linestyle=(0, (3, 3)))
    ax.set_xlim(0, cap)
    ax.set_xlabel(f"text_length (tokens); values > {cap} are counted in the last bin")
    ax.set_ylabel("Density")
    ax.set_title(f"Review length by label, training set ({len(rows):,} reviews)")
    ax.legend(loc="upper right", fontsize=8)
    fig.tight_layout()
    fig.savefig(out)
    plt.close(fig)


def fig_sequence_length(per_user, min_reviews, out, cap=50):
    lengths = list(per_user.values())
    c = Counter(min(v, cap + 1) for v in lengths)
    xs = list(range(min_reviews, cap + 1))
    ys = [c.get(x, 0) for x in xs]
    overflow_x = cap + 4   # cột "> cap" tách riêng một khoảng để nhãn không đè lên "50"
    fig, ax = plt.subplots(figsize=(8, 3.2))
    ax.bar(xs, ys, color=SINGLE, width=0.8)
    ax.bar([overflow_x], [c.get(cap + 1, 0)], color=SINGLE, width=0.8)
    ax.text(overflow_x, c.get(cap + 1, 0), f"{c.get(cap + 1, 0)}", ha="center", va="bottom", color=INK, fontsize=8)
    ax.set_xticks([min_reviews, 10, 20, 30, 40, 50, overflow_x])
    ax.set_xticklabels([str(min_reviews), "10", "20", "30", "40", "50", f">{cap}"])
    ax.yaxis.set_major_formatter(thousands)
    ax.set_xlabel(f"Reviews per user (sequence length before capping at {cap} events)")
    ax.set_ylabel("Users")
    ax.set_title(f"Reviews per user, sequence subset ({len(lengths):,} users, median {statistics.median(lengths):.0f})")
    fig.tight_layout()
    fig.savefig(out)
    plt.close(fig)


def fig_platform(seq, out):
    counts = seq["platform_group_counts"]
    items = sorted(counts.items(), key=lambda kv: kv[1])
    total = sum(counts.values())
    fig, ax = plt.subplots(figsize=(8, 3.0))
    names = [k for k, _ in items]
    vals = [v for _, v in items]
    bars = ax.barh(names, vals, color=SINGLE, height=0.62)
    for b, v in zip(bars, vals):
        ax.text(v, b.get_y() + b.get_height() / 2, f"  {v:,} ({v / total:.1%})", va="center",
                color=INK, fontsize=8)
    ax.grid(axis="x")
    ax.grid(axis="y", visible=False)
    ax.xaxis.set_major_formatter(thousands)
    ax.set_xlim(0, max(vals) * 1.22)
    ax.set_xlabel("Reviews")
    ax.set_title(f"Platform group, sequence subset ({total:,} reviews)")
    fig.tight_layout()
    fig.savefig(out)
    plt.close(fig)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--data", default="output/data")
    ap.add_argument("--out", default="docs/report/figures")
    args = ap.parse_args()
    data, out = Path(args.data), Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    profile = json.loads((data / "data_profile.json").read_text(encoding="utf-8"))
    cls = json.loads((data / "cls_manifest.json").read_text(encoding="utf-8"))
    seq = json.loads((data / "seq_manifest.json").read_text(encoding="utf-8"))
    train = read_arff_rows(data / "train.arff")
    test = read_arff_rows(data / "test.arff")
    per_user = Counter()
    with open(data / "seq_reviews.jsonl", encoding="utf-8") as f:
        for line in f:
            per_user[json.loads(line)["user_id"]] += 1
    min_reviews = profile["users"]["withAtLeastMinReviews"]["minReviews"]

    fig_rating_label(profile, cls, out / "fig_b1_rating_label.png")
    fig_text_length(train, out / "fig_b2_text_length.png")
    fig_sequence_length(per_user, min_reviews, out / "fig_b3_sequence_length.png")
    fig_platform(seq, out / "fig_b4_platform_group.png")

    # Số liệu tóm tắt cho report
    def describe(vals):
        s = sorted(vals)
        q = lambda p: s[min(len(s) - 1, int(p * len(s)))]
        return (f"n={len(s):,} min={s[0]} p25={q(.25)} median={statistics.median(s):.0f} "
                f"p75={q(.75)} p90={q(.9)} max={s[-1]} mean={statistics.mean(s):.1f}")
    lengths = list(per_user.values())
    print("train text_length Positive   :", describe([n for n, l in train if l == "Positive"]))
    print("train text_length NonPositive:", describe([n for n, l in train if l == "NonPositive"]))
    print("test  text_length all        :", describe([n for n, _ in test]))
    print("SEQ reviews per user         :", describe(lengths))
    print("SEQ users with > 50 reviews  :", sum(1 for v in lengths if v > 50))
    print("figures written to", out)


if __name__ == "__main__":
    main()
