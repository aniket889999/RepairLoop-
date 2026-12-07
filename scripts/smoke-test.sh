#!/usr/bin/env bash
# End-to-end smoke test of the RepairLoop REST API.
# Walks a repair through its full lifecycle against a running backend.
# Usage: scripts/smoke-test.sh [base-url]      (needs curl and jq)
set -euo pipefail

BASE="${1:-${API_URL:-http://localhost:8080}}"
RUN="$(date +%s)$RANDOM"
PASS=0

green() { printf '\033[32m✔ %s\033[0m\n' "$1"; PASS=$((PASS + 1)); }
fail() { printf '\033[31m✘ %s\033[0m\n' "$1"; exit 1; }
call() { # method path token [json]
  local method=$1 path=$2 token=${3:-} body=${4:-}
  local args=(-sS -X "$method" "$BASE$path" -H 'Content-Type: application/json' -w '\n%{http_code}')
  [[ -n $token ]] && args+=(-H "Authorization: Bearer $token")
  [[ -n $body ]] && args+=(-d "$body")
  local out; out=$(curl "${args[@]}")
  STATUS=$(tail -n1 <<<"$out"); BODY=$(sed '$d' <<<"$out")
}
expect() { [[ $STATUS == "$1" ]] || fail "$2 (HTTP $STATUS: $BODY)"; green "$2"; }

echo "RepairLoop smoke test against $BASE"
for i in $(seq 1 60); do
  curl -fsS "$BASE/actuator/health" >/dev/null 2>&1 && break
  [[ $i == 60 ]] && fail "backend did not become healthy"; sleep 2
done
green "backend is healthy"

call POST /api/auth/register "" "{\"fullName\":\"Smoke Customer\",\"email\":\"c$RUN@smoke.test\",\"password\":\"Password@1\",\"role\":\"CUSTOMER\"}"
expect 201 "customer registered"; CUST=$(jq -r .token <<<"$BODY")
call POST /api/auth/register "" "{\"fullName\":\"Smoke Tech\",\"email\":\"t$RUN@smoke.test\",\"password\":\"Password@1\",\"role\":\"TECHNICIAN\",\"businessName\":\"Smoke Fixers $RUN\",\"latitude\":12.93,\"longitude\":77.62,\"yearsExperience\":7,\"labourRate\":400,\"skills\":[\"SCREEN\",\"BATTERY\"],\"deviceCategories\":[\"SMARTPHONE\"]}"
expect 201 "technician registered"; TECH=$(jq -r .token <<<"$BODY")

call GET "/api/catalog/models?category=SMARTPHONE&brand=Apple"
expect 200 "catalogue lookup"; MODEL=$(jq -r '.[] | select(.modelName=="iPhone 13") | .id' <<<"$BODY")
call POST /api/devices "$CUST" "{\"deviceModelId\":$MODEL,\"nickname\":\"Smoke phone\",\"purchaseYear\":2023}"
expect 201 "device registered"; DEVICE=$(jq -r .id <<<"$BODY")

call POST /api/diagnosis/preview "" "{\"deviceModelId\":$MODEL,\"symptoms\":[\"CRACKED_SCREEN\"]}"
expect 200 "diagnosis preview"; [[ $(jq -r '.[0].category' <<<"$BODY") == SCREEN ]] || fail "diagnosis should be SCREEN"

call POST /api/repairs "$CUST" "{\"deviceId\":$DEVICE,\"title\":\"Cracked screen\",\"description\":\"Dropped it, glass shattered\",\"symptoms\":[\"CRACKED_SCREEN\"],\"latitude\":12.92,\"longitude\":77.61}"
expect 201 "repair submitted"; REPAIR=$(jq -r .summary.id <<<"$BODY")
[[ $(jq -r .summary.status <<<"$BODY") == DIAGNOSED ]] && green "auto-diagnosed on submit" || fail "expected DIAGNOSED"

call GET "/api/repairs/$REPAIR/compatible-parts" "$CUST"
expect 200 "compatible parts found"; PART=$(jq -r '.[0].part.id' <<<"$BODY")
call POST "/api/repairs/$REPAIR/estimates" "$TECH" "{\"labourCost\":1000,\"partId\":$PART,\"estimatedDays\":1,\"warrantyDays\":90}"
expect 201 "technician quoted"; EST=$(jq -r .id <<<"$BODY")

call GET "/api/repairs/$REPAIR/recommendations" "$CUST"; expect 200 "technician recommendations"
call GET "/api/repairs/$REPAIR/repair-vs-replace" "$CUST"; expect 200 "repair vs replace: $(jq -r .analysis.recommendation <<<"$BODY")"

call POST "/api/repairs/$REPAIR/estimates/$EST/accept" "$CUST"; expect 200 "quotation accepted"
call POST "/api/repairs/$REPAIR/start" "$TECH"; expect 200 "repair started"
call POST "/api/repairs/$REPAIR/complete" "$TECH"; expect 200 "repair completed"
call POST "/api/repairs/$REPAIR/review" "$CUST" '{"rating":5,"comment":"Smoke test"}'; expect 201 "review submitted"

call GET "/api/repairs/$REPAIR" "$CUST"; expect 200 "repair detail"
STEPS=$(jq -r '[.tracking[].toStatus] | join(",")' <<<"$BODY")
[[ $STEPS == "SUBMITTED,DIAGNOSED,ESTIMATE_PROVIDED,ESTIMATE_APPROVED,IN_PROGRESS,COMPLETED" ]] \
  && green "full lifecycle tracked" || fail "unexpected tracking: $STEPS"

call GET /api/admin/stats "$CUST"; expect 403 "admin API is protected"

# Account security
call POST /api/auth/forgot-password "" "{\"email\":\"c$RUN@smoke.test\"}"; expect 202 "password reset requested"
call POST /api/auth/reset-password "" '{"token":"not-a-real-token","newPassword":"Whatever@123"}'
expect 400 "bogus reset token rejected"
call POST /api/auth/logout-all "$CUST"; expect 204 "signed out everywhere"
call GET /api/auth/me "$CUST"; expect 401 "revoked token no longer works"
echo "All $PASS checks passed."
