#!/usr/bin/env python3
"""Hook PreToolUse: thuc thi 3 tang quy tac trong .claude/rules/agent-workflow.md.

  deny  (Tang 3): git ghi, sua code cua nguoi khac.
  ask   (Tang 3 can nguoi dong y): sua ari.core, pom.xml, .claude/ (chinh harness).
  allow (Tang 2): moi thu con lai.

Vai tro nguoi dung lay tu bien moi truong ARI_ROLE (A-E, mac dinh A). Package cua chinh
vai tro do duoc sua; package cua nguoi khac bi chan. Moi may dat ARI_ROLE trong
.claude/settings.local.json (khong commit), vi du: ARI_ROLE=B python3 .../guard.py

Doc JSON tu stdin (tool_name, tool_input). Chan bang exit 2 + stderr; hoi bang JSON
permissionDecision "ask". Loi cua chinh hook khong duoc phep chan cong viec: moi ngoai le
deu cho qua (exit 0).
"""
import json
import os
import re
import sys

# Vai tro cua nguoi dang dung may nay; package cua vai tro nay khong bi chan.
ROLE = (os.environ.get("ARI_ROLE") or "A").strip().upper()

# Package cua nguoi khac (CLAUDE.md, bang "Nguoi / Phan / Package").
OTHER_OWNERS = {
    "ari/data/": "B",
    "ari/classify/j48/": "C",
    "ari/classify/rf/": "D",
    "ari/eval/": "D",
    "ari/sequence/": "E",
}

# Sua duoc nhung phai hoi nguoi dung truoc.
ASK_PATHS = {
    "src/main/java/ari/core/": "interface chung ari.core: doi phai cap nhat docs/CONTRACTS.md va bao ca nhom",
    "/pom.xml": "pom.xml: Weka khoa cung 3.8.6, chi doi khi mvn khong resolve duoc",
    "/.claude/": "chinh harness/rules cua agent",
}

GIT_WRITE = re.compile(
    r"(^|[;&|(`]|\s)git\s+(-[Cc]\s+\S+\s+)*"
    r"(init|add|commit|push|pull|checkout|switch|restore|reset|rebase|merge|cherry-pick|"
    r"revert|stash|clean|branch|tag|rm|mv|remote|am|apply)\b"
)


def deny(message):
    sys.stderr.write(message + "\n")
    sys.exit(2)


def ask(reason):
    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": "ask",
            "permissionDecisionReason": reason,
        }
    }))
    sys.exit(0)


def check_command(command):
    if GIT_WRITE.search(command):
        deny("TANG 3: khong chay lenh git ghi (init/add/commit/push/checkout/...). "
             "Git la viec cua nguoi dung tren may nay; chi duoc dung git status/diff/log. "
             "Xem .claude/rules/agent-workflow.md.")


def check_path(path):
    p = path.replace("\\", "/").lower()
    for marker, owner in OTHER_OWNERS.items():
        if owner == ROLE:
            continue
        if "src/main/java/" + marker in p or "src/test/java/" + marker in p:
            deny("TANG 3: " + path + " thuoc code cua nguoi " + owner + ". "
                 "Khong tu sua; hay bao loi cho nguoi " + owner + ". "
                 "Gan module vao CLI chi qua META-INF/services, khong sua Cli.java.")
    for marker, why in ASK_PATHS.items():
        if marker in p or p.endswith(marker.lstrip("/")):
            ask("Sua " + path + " can nguoi dong y (" + why + ").")


def main():
    try:
        data = json.load(sys.stdin)
        tool = data.get("tool_name", "")
        tool_input = data.get("tool_input") or {}
    except Exception:
        sys.exit(0)

    if tool in ("Bash", "PowerShell"):
        check_command(tool_input.get("command", ""))
    elif tool in ("Edit", "Write", "NotebookEdit", "MultiEdit"):
        path = tool_input.get("file_path") or tool_input.get("notebook_path") or ""
        if path:
            check_path(path)
    sys.exit(0)


if __name__ == "__main__":
    try:
        main()
    except SystemExit:
        raise
    except Exception:
        sys.exit(0)
