#!/usr/bin/env bash
# Kiem tra mot lenh: build + toan bo test + smoke test jar trong thu muc co dau cach.
# Dung: bash scripts/verify.sh        (chay tu bat ky dau, tu tim goc project)
# Thoat 0 neu moi thu dat; in dong "VERIFY OK" hoac "VERIFY FAIL: <ly do>".
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT" || exit 1

fail() { echo "VERIFY FAIL: $*"; exit 1; }

# --- tim mvn: PATH truoc, roi Maven wrapper trong ~/.m2
MVN="$(command -v mvn || true)"
if [ -z "$MVN" ]; then
  MVN="$(find "$HOME/.m2/wrapper/dists" -maxdepth 4 \( -name mvn -o -name mvn.cmd \) 2>/dev/null | head -1)"
fi
[ -n "$MVN" ] || fail "khong tim thay mvn (them vao PATH hoac cai Maven)"

echo "== mvn clean verify ($MVN)"
"$MVN" -B -q clean verify || fail "mvn clean verify loi"

JAR="$ROOT/target/datamining.jar"
[ -f "$JAR" ] || fail "khong co $JAR"

# --- thu muc co dau cach, giong clean-room test
WORK="$(mktemp -d)/thu muc lam viec"
mkdir -p "$WORK" && cd "$WORK" || fail "khong tao duoc thu muc tam"

expect_code() {  # expect_code <ten> <ma mong doi, cach nhau dau cach> <lenh...>
  local name="$1" allowed="$2"; shift 2
  local out code
  out="$("$@" 2>&1)"; code=$?
  case " $allowed " in
    *" $code "*) echo "ok   $name (exit $code)" ;;
    *) echo "$out" | head -5; fail "$name thoat $code, mong doi: $allowed" ;;
  esac
  LAST_OUT="$out"
}

echo "== smoke test jar tai: $WORK"
expect_code "--help" "0" java -jar "$JAR" --help
expect_code "lenh sai" "1" java -jar "$JAR" fly
expect_code "thieu --test" "1" java -jar "$JAR" run --train "$ROOT/fixtures/train.arff"
expect_code "thieu file" "2" java -jar "$JAR" run --train nope.arff --test "$ROOT/fixtures/test.arff"
expect_code "khoa config sai" "1" java -jar "$JAR" train --model j48 --train "$ROOT/fixtures/train.arff" --set j48.nope=1

# Cac lenh can module that: 0 neu da gop, 3 + "No ... implementation yet" neu chua.
# Tham so truyen thang tung cai (khong tach chuoi), nen $ROOT co dau cach van dung (A-15).
module_cmd() {  # module_cmd <ten> <tham so cua jar...>
  local name="$1"; shift
  expect_code "$name" "0 3" java -jar "$JAR" "$@"
  if echo "$LAST_OUT" | grep -q "implementation yet"; then
    echo "     (chua co module that: $(echo "$LAST_OUT" | grep -o 'No [A-Za-z]* implementation yet'))"
  fi
}
module_cmd run run --train "$ROOT/fixtures/train.arff" --test "$ROOT/fixtures/test.arff"
module_cmd mine mine --sequences "$ROOT/fixtures/toy_sequences.txt" --min-support 2
# Co module that thi kiem ca ket qua: fixtures/toy_expected_patterns.csv co 18 pattern
# (minSupport=2, maxLength=3 la mac dinh cua config/config.json).
if ! echo "$LAST_OUT" | grep -q "implementation yet"; then
  echo "$LAST_OUT" | grep -q ": 18 patterns" \
    || fail "mine tren toy khong ra 18 pattern nhu fixtures/toy_expected_patterns.csv: $(echo "$LAST_OUT" | tail -1)"
  echo "     (toy: 18 pattern, khop dap an brute-force)"
fi
module_cmd profile profile --raw "$ROOT/fixtures/reviews_300.jsonl"

echo "VERIFY OK"
