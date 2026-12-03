#!/usr/bin/env python3
"""Tu kiem tra .claude/hooks/guard.py: moi ca mong doi allow (0), ask (0 + JSON), deny (2).
Chay: python scripts/test_guard.py"""
import json
import os
import subprocess
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
GUARD = os.path.join(ROOT, ".claude", "hooks", "guard.py")
SRC = ROOT.replace("\\", "/") + "/src/"

CASES = [
    # (ten, tool, input, mong doi)
    ("git ghi: commit", "Bash", {"command": "git " + "commit -m x"}, "deny"),
    ("git ghi: push (PowerShell)", "PowerShell", {"command": "git " + "push origin develop"}, "deny"),
    ("git ghi: noi chuoi", "Bash", {"command": "mvn test && git " + "add ."}, "deny"),
    ("git doc: status/diff/log", "Bash", {"command": "git status && git diff && git log -3"}, "allow"),
    ("mvn", "Bash", {"command": "mvn -q clean verify"}, "allow"),
    ("sua ari.data (B)", "Edit", {"file_path": SRC + "main/java/ari/data/X.java"}, "deny"),
    ("sua ari.classify.j48 (C)", "Write", {"file_path": SRC + "main/java/ari/classify/j48/J.java"}, "deny"),
    ("sua ari.classify.rf (D)", "Edit", {"file_path": SRC + "main/java/ari/classify/rf/R.java"}, "deny"),
    ("sua ari.eval test (D)", "Edit", {"file_path": SRC + "test/java/ari/eval/T.java"}, "deny"),
    ("sua ari.sequence (E)", "Edit", {"file_path": SRC + "main/java/ari/sequence/P.java"}, "deny"),
    ("duong dan kieu Windows", "Edit",
     {"file_path": (SRC + "main/java/ari/data/X.java").replace("/", "\\")}, "deny"),
    ("sua ari.core", "Edit", {"file_path": SRC + "main/java/ari/core/Modules.java"}, "ask"),
    ("sua pom.xml", "Edit", {"file_path": ROOT.replace("\\", "/") + "/pom.xml"}, "ask"),
    ("sua .claude/", "Write", {"file_path": ROOT.replace("\\", "/") + "/.claude/rules/x.md"}, "ask"),
    ("sua ari.cli", "Edit", {"file_path": SRC + "main/java/ari/cli/Cli.java"}, "allow"),
    ("sua ari.io", "Edit", {"file_path": SRC + "main/java/ari/io/ResultFiles.java"}, "allow"),
    ("sua docs", "Edit", {"file_path": ROOT.replace("\\", "/") + "/docs/CONTRACTS.md"}, "allow"),
    ("dang ky services", "Edit",
     {"file_path": SRC + "main/resources/META-INF/services/ari.core.Evaluator"}, "allow"),
]

# Ca theo vai tro (ARI_ROLE): nguoi B sua duoc ari.data, van bi chan code cua C-E.
ROLE_CASES = [
    ("B", "B sua ari.data", "Write", {"file_path": SRC + "main/java/ari/data/X.java"}, "allow"),
    ("B", "B sua test ari.data", "Edit", {"file_path": SRC + "test/java/ari/data/XTest.java"}, "allow"),
    ("B", "B sua ari.sequence (E)", "Edit", {"file_path": SRC + "main/java/ari/sequence/P.java"}, "deny"),
    ("B", "B sua ari.eval (D)", "Edit", {"file_path": SRC + "main/java/ari/eval/E.java"}, "deny"),
    ("B", "B van khong git ghi", "Bash", {"command": "git " + "push"}, "deny"),
    ("b", "ARI_ROLE chu thuong", "Edit", {"file_path": SRC + "main/java/ari/data/X.java"}, "allow"),
]


def classify(proc):
    if proc.returncode == 2:
        return "deny"
    if proc.returncode == 0 and proc.stdout.strip():
        try:
            decision = json.loads(proc.stdout)["hookSpecificOutput"]["permissionDecision"]
            return "ask" if decision == "ask" else "?" + decision
        except Exception:
            return "?json"
    return "allow" if proc.returncode == 0 else "?exit%d" % proc.returncode


def run_guard(payload, role):
    env = dict(os.environ)
    env.pop("ARI_ROLE", None)  # CASES kiem hanh vi mac dinh (vai tro A)
    if role:
        env["ARI_ROLE"] = role
    return subprocess.run([sys.executable, GUARD], input=payload, env=env,
                          capture_output=True, text=True, encoding="utf-8")


def main():
    bad = 0
    cases = [(None,) + c for c in CASES] + ROLE_CASES
    for role, name, tool, tool_input, expected in cases:
        if role:
            name = "[ARI_ROLE=%s] %s" % (role, name)
        payload = json.dumps({"tool_name": tool, "tool_input": tool_input})
        proc = run_guard(payload, role)
        got = classify(proc)
        ok = got == expected
        bad += 0 if ok else 1
        print(("ok   " if ok else "FAIL ") + name + ("" if ok else " (got %s, want %s)" % (got, expected)))

    proc = subprocess.run([sys.executable, GUARD], input="not json", capture_output=True, text=True)
    ok = proc.returncode == 0
    bad += 0 if ok else 1
    print(("ok   " if ok else "FAIL ") + "input hong khong duoc chan viec")

    print("GUARD OK" if bad == 0 else "GUARD FAIL: %d ca sai" % bad)
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
