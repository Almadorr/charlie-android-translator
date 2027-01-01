#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
output=$(mktemp)
trap 'rm -f -- "$output"' EXIT
detect-secrets scan --all-files --exclude-files '(^|/)\.git/|(^|/)build/|(^|/)\.gradle/' > "$output"
python3 - "$output" <<'PY'
import json,sys
r=json.load(open(sys.argv[1])); findings=r['results']
for name,rows in findings.items():
 for row in rows: print(f"{name}:{row['line_number']}: {row['type']}")
print(f"Secret findings: {sum(map(len,findings.values()))}")
raise SystemExit(bool(findings))
PY
