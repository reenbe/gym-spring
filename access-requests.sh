#!/usr/bin/env bash
set -euo pipefail

BASE="${BASE:-http://127.0.0.1:8080}"
ADMIN="admin:${GYM_ADMIN_PASSWORD:?Укажите пароль администратора}"
suffix="$(date +%s)_$$"
alice="alice_$suffix"
bob="bob_$suffix"
password="$(openssl rand -hex 16)"
ALICE="$alice:$password"
BOB="$bob:$password"
body="$(mktemp)"
trap 'rm -f "$body"' EXIT

check() {
  local expected="$1" credentials="$2" method="$3" path="$4" status
  local options=(-sS -X "$method" -H 'Content-Type: application/json' -o "$body" -w '%{http_code}')
  if [[ -n "$credentials" ]]; then options+=(-u "$credentials"); fi
  if [[ $# -eq 5 ]]; then options+=(-d "$5"); fi
  status=$(curl "${options[@]}" "$BASE$path")
  echo "${credentials%%:*} $method $path -> $status $(cat "$body")"
  if [[ "$status" != "$expected" ]]; then
    echo "Ожидался HTTP $expected" >&2
    exit 1
  fi
}

id() { python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])' < "$body"; }

check 200 '' GET /ping
check 401 '' GET /members
check 200 "$ADMIN" GET /auth/me
for login in "$alice" "$bob"; do
  check 201 '' POST /auth/register "{\"login\":\"$login\",\"password\":\"$password\"}"
done
check 409 '' POST /auth/register "{\"login\":\"$alice\",\"password\":\"$password\"}"
check 400 '' POST /auth/register '{"login":"a","password":"short"}'
check 401 "$alice:wrong" GET /auth/me
check 200 "$ALICE" GET /auth/me

session='{"name":"Yoga","capacity":2}'
check 403 "$BOB" POST /sessions "$session"
check 201 "$ADMIN" POST /sessions "$session"
first=$(id)
check 201 "$ADMIN" POST /sessions '{"name":"Boxing","capacity":1}'
second=$(id)
check 403 "$ALICE" PUT "/sessions/$first" "$session"
check 403 "$BOB" DELETE "/sessions/$second"

card='{"type":"SILVER","name":"Alice","age":25}'
check 400 "$ALICE" POST /members '{"type":"SILVER","name":"Alice","age":120.9}'
check 201 "$ALICE" POST /members "$card"
member=$(id)
book="{\"memberId\":$member}"
transfer="{\"fromSessionId\":$first,\"toSessionId\":$second}"
check 404 "$BOB" GET "/members/$member"
check 404 "$BOB" PUT "/members/$member" "$card"
check 404 "$BOB" DELETE "/members/$member"
check 404 "$BOB" POST "/sessions/$first/book" "$book"
check 400 "$ALICE" POST "/sessions/$first/book" "{\"memberId\":$member.9}"
check 200 "$ALICE" POST "/sessions/$first/book" "$book"
check 409 "$ALICE" POST "/sessions/$first/book" "$book"
check 404 "$BOB" POST "/sessions/$first/cancel" "$book"
check 404 "$BOB" POST "/members/$member/transfer" "$transfer"
check 200 "$BOB" GET "/sessions/$first/members"
[[ "$(cat "$body")" == '[]' ]]
check 200 "$ADMIN" GET "/sessions/$first/members"
check 200 "$ALICE" GET "/members/$member/sessions"
check 200 "$ALICE" POST "/members/$member/transfer" "$transfer"
check 200 "$ALICE" POST "/sessions/$second/cancel" "$book"
check 204 "$ALICE" DELETE "/members/$member"
check 204 "$ADMIN" DELETE "/sessions/$first"
check 204 "$ADMIN" DELETE "/sessions/$second"
echo 'Все проверки доступа пройдены'
