#!/usr/bin/env bash
# Use two NEW throwaway shops, never your existing test shops. This writes to the database.
# Required env: SHOP_A SHOP_B TOKEN_A TOKEN_B C2B_WEBHOOK_SECRET DB_USER
set -euo pipefail
: "${SHOP_A:?}" "${SHOP_B:?}" "${TOKEN_A:?}" "${TOKEN_B:?}" "${C2B_WEBHOOK_SECRET:?}" "${DB_USER:?}"
BASE=${BASE:-http://localhost:8080}
HOOK="$BASE/api/v1/payments/c2b/$C2B_WEBHOOK_SECRET/confirmation"
STORE_A=7$((10000 + RANDOM % 80000)); STORE_B=$((STORE_A + 1)); RUN=$(date +%s)

settings() { # shop token store till
  curl -fsS -X PUT "$BASE/api/v1/businesses/$1/mpesa-settings" \
    -H "Authorization: Bearer $2" -H 'Content-Type: application/json' \
    -d "{\"mpesaStoreNumber\":\"$3\",\"mpesaTillNumber\":\"$4\"}" >/dev/null
}
pay() { # transId shortcode
  curl -fsS -X POST "$HOOK" -H 'Content-Type: application/json' \
    -d "{\"TransID\":\"$1\",\"TransTime\":\"$(TZ=EAT-3 date +%Y%m%d%H%M%S)\",\"TransAmount\":\"10.00\",\"BusinessShortCode\":\"$2\",\"MSISDN\":\"254700000000\",\"FirstName\":\"Test\"}"
  echo
}
seen() { # shop token
  curl -fsS "$BASE/api/v1/businesses/$1/mpesa/transactions/unmatched?includeAll=true" \
    -H "Authorization: Bearer $2"
}

# Shop B also enters A's store number as its TILL: that must not capture A's money.
settings "$SHOP_A" "$TOKEN_A" "$STORE_A" 300100
settings "$SHOP_B" "$TOKEN_B" "$STORE_B" "$STORE_A"

# Stand-in for the registerUrl step, for these two test shops only.
docker exec duka_postgres psql -U "$DB_USER" -d duka_pos -v ON_ERROR_STOP=1 -c \
  "UPDATE businesses SET mpesa_c2b_status='ACTIVE' WHERE id IN ('$SHOP_A','$SHOP_B');"

pay "TA$RUN" "$STORE_A"
pay "TB$RUN" "$STORE_B"
pay "TX$RUN" 999999999   # unknown code: still a clean ack

A=$(seen "$SHOP_A" "$TOKEN_A"); B=$(seen "$SHOP_B" "$TOKEN_B")
grep -q "TA$RUN" <<<"$A" && ! grep -qE "T[BX]$RUN" <<<"$A" || { echo "FAIL: shop A"; exit 1; }
grep -q "TB$RUN" <<<"$B" && ! grep -qE "T[AX]$RUN" <<<"$B" || { echo "FAIL: shop B"; exit 1; }
echo "PASS: each shop sees only its own payment"