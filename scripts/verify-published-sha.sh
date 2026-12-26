#!/usr/bin/env bash
# بوابة النشر: بتتأكد إن البصمة اللي في ملف الإصدارات على الموقع مطابقة للملف اللي اللينك بيسلّمه فعلًا.
# لو أي بصمة مختلفة (أو ناقصة) بترجع بكود فشل، والنشر مايتعدّش ناجح.
#
# الاستخدام:
#   verify-published-sha.sh                 # افحص الأربعة
#   verify-published-sha.sh --wait 15       # استنى لحد ١٥ دقيقة لحد ما كلهم يطابقوا
#   verify-published-sha.sh --app nur       # تطبيق واحد
#   verify-published-sha.sh --self-test     # يثبت إن الفحص بيمسك البصمة الغلط وبيعدّي الصح
#   verify-published-sha.sh --repo-json .   # قارن كمان JSON الموقع بالنسخة اللي في الريبو (مجلد public/downloads)
#   verify-published-sha.sh --json-dir DIR  # اقرا الـJSON من مجلد محلي (للاختبار)

set -uo pipefail

SITE="${SITE:-https://elgonady.com/downloads}"
APPS_DEFAULT="platform nur watr lamha"
WAIT_MIN=0
ONLY_APP=""
SELF_TEST=0
REPO_DIR=""
JSON_DIR=""

while [ $# -gt 0 ]; do
  case "$1" in
    --wait) WAIT_MIN="${2:-0}"; shift 2 ;;
    --app) ONLY_APP="${2:-}"; shift 2 ;;
    --self-test) SELF_TEST=1; shift ;;
    --repo-json) REPO_DIR="${2:-}"; shift 2 ;;
    --json-dir) JSON_DIR="${2:-}"; shift 2 ;;
    -h|--help) sed -n '1,15p' "$0"; exit 0 ;;
    *) echo "خيار غير معروف: $1" >&2; exit 2 ;;
  esac
done

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

fetch_json() { # $1 = app
  if [ -n "$JSON_DIR" ]; then
    cat "$JSON_DIR/$1-version.json"
    return $?
  fi
  curl -fsS --max-time 25 -H 'Cache-Control: no-cache' "$SITE/$1-version.json?t=$(date +%s%N)"
}

# بيطبع سطور: <المفتاح>\t<اللينك>\t<البصمة>\t<الحجم أو ->
entries() { # $1 = app, $2 = مسار ملف الـjson
  python3 - "$1" "$2" <<'PY'
import json, sys
app = sys.argv[1]
d = json.load(open(sys.argv[2], encoding='utf-8'))

def norm(v):
    if not isinstance(v, str):
        return None
    v = v.strip().lower()
    if v.startswith('sha256:'):
        v = v[7:]
    return v if len(v) == 64 and all(c in '0123456789abcdef' for c in v) else None

rows = []
for kind in ('android', 'windows'):
    o = d.get(kind)
    if not isinstance(o, dict):
        continue
    url = o.get('url')
    sha = norm(o.get('sha256'))
    size = o.get('size')
    rows.append((kind, url, sha, size))
    if kind == 'windows' and o.get('portableUrl'):
        rows.append(('windows-portable', o.get('portableUrl'), norm(o.get('portableSha256')), o.get('portableSize')))
for kind, url, sha, size in rows:
    print('%s\t%s\t%s\t%s' % (kind, url or '', sha or '', size if size is not None else '-'))
PY
}

check_app() { # $1 = app -> 0 ok, 1 fail
  local app="$1" json ok=0
  if ! json="$(fetch_json "$app")"; then
    echo "  ✗ $app: ملف الإصدارات مش راضي ينزل من $SITE/$app-version.json"
    return 1
  fi
  printf '%s' "$json" > "$TMP/$app.json"

  if [ -n "$REPO_DIR" ]; then
    local repo_file="$REPO_DIR/$app-version.json"
    if [ -f "$repo_file" ]; then
      if ! python3 -c '
import json,sys
a=json.loads(sys.argv[1]); b=json.load(open(sys.argv[2]))
def flat(d,p=""):
    out={}
    if isinstance(d,dict):
        for k,v in d.items(): out.update(flat(v,p+"/"+k))
    elif isinstance(d,list):
        for i,v in enumerate(d): out.update(flat(v,p+"/%d"%i))
    else: out[p]=d
    return out
fa,fb=flat(a),flat(b)
bad=[k for k in fa if k in fb and fa[k]!=fb[k]]
print("\n".join(bad[:5]))
sys.exit(1 if bad else 0)
' "$json" "$repo_file"; then
        echo "  ✗ $app: الـJSON اللي على الموقع مختلف عن اللي في الريبو (كاش أو نشر لسه ماخلصش)"
        ok=1
      fi
    fi
  fi

  local kind url sha size got
  while IFS=$'\t' read -r kind url sha size; do
    [ -z "$kind" ] && continue
    if [ -z "$sha" ]; then
      echo "  ✗ $app/$kind: مفيش بصمة sha256 في ملف الإصدارات — التحديث هيترفض عند المستخدم"
      ok=1; continue
    fi
    if [ -z "$url" ]; then
      echo "  ✗ $app/$kind: مفيش لينك"
      ok=1; continue
    fi
    local file="$TMP/$app-$kind"
    if ! curl -fsSL --max-time 300 -o "$file" "$url"; then
      echo "  ✗ $app/$kind: التحميل فشل — $url"
      ok=1; continue
    fi
    got="$(sha256sum "$file" | cut -d' ' -f1)"
    local bytes; bytes="$(stat -c %s "$file")"
    if [ "$got" != "$sha" ]; then
      echo "  ✗ $app/$kind: البصمة مش مطابقة"
      echo "      في الملف:  $sha"
      echo "      للملف اللي نزل: $got  ($bytes بايت) — $url"
      ok=1
    elif [ "$size" != "-" ] && [ "$size" != "$bytes" ]; then
      echo "  ✗ $app/$kind: الحجم مش مطابق (الملف $bytes بايت، الملف بيقول $size) — $url"
      ok=1
    else
      echo "  ✓ $app/$kind: ${got:0:16}… ($bytes بايت)"
    fi
    rm -f "$file"
  done < <(entries "$app" "$TMP/$app.json")

  return $ok
}

self_test() {
  echo "== اختبار البوابة نفسها"
  local json url sha file got rc_ok rc_bad badsha
  json="$(fetch_json platform)" || { echo "✗ مش قادر أنزّل platform-version.json"; return 1; }
  url="$(printf '%s' "$json" | python3 -c 'import json,sys; print(json.load(sys.stdin)["android"]["url"])')"
  sha="$(printf '%s' "$json" | python3 -c 'import json,sys; print(json.load(sys.stdin)["android"]["sha256"])')"
  file="$TMP/selftest.apk"
  curl -fsSL --max-time 300 -o "$file" "$url" || { echo "✗ التحميل فشل"; return 1; }
  got="$(sha256sum "$file" | cut -d' ' -f1)"
  [ "$got" = "$sha" ] && rc_ok=0 || rc_ok=1
  # بصمة غلط: نقلب أول حرف
  if [ "${sha:0:1}" = "a" ]; then badsha="b${sha:1}"; else badsha="a${sha:1}"; fi
  [ "$got" = "$badsha" ] && rc_bad=0 || rc_bad=1
  echo "  بالبصمة الصح: $([ $rc_ok -eq 0 ] && echo 'عدّت ✓' || echo 'فشلت ✗ (المفروض تعدّي)')"
  echo "  ببصمة غلط:   $([ $rc_bad -ne 0 ] && echo 'فشلت ✓ (المفروض تفشل)' || echo 'عدّت ✗ (مشكلة)')"
  if [ $rc_ok -eq 0 ] && [ $rc_bad -ne 0 ]; then echo "== البوابة سليمة"; return 0; fi
  echo "== البوابة مش سليمة"; return 1
}

if [ "$SELF_TEST" = "1" ]; then self_test; exit $?; fi

APPS="$APPS_DEFAULT"
[ -n "$ONLY_APP" ] && APPS="$ONLY_APP"

deadline=$(( $(date +%s) + WAIT_MIN * 60 ))
attempt=0
while :; do
  attempt=$((attempt + 1))
  echo "== فحص البصمات (محاولة $attempt) — $(date -u +%H:%M:%SZ)"
  fail=0
  for app in $APPS; do
    check_app "$app" || fail=1
  done
  if [ $fail -eq 0 ]; then
    echo "== كل البصمات مطابقة"
    exit 0
  fi
  if [ "$(date +%s)" -ge "$deadline" ]; then
    echo "== فشل: فيه بصمة مش مطابقة أو ناقصة — النشر مايتعدّش ناجح"
    exit 1
  fi
  echo "   … هستنى 30 ثانية وأعيد (فاضل $(( (deadline - $(date +%s)) / 60 )) دقيقة)"
  sleep 30
done
