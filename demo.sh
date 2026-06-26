#!/usr/bin/env bash
# =============================================================================
# demo.sh - Generate observability traffic for the demo
# Calls POST /api/orders 20x, GET /api/products 10x, GET /api/users/{1..5} 5x
# =============================================================================

set -euo pipefail

GATEWAY="http://localhost:8080"
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m'

USERS=("user-1" "user-2" "user-3" "user-4" "user-5")
PRODUCTS=("prod-1" "prod-2" "prod-3" "prod-4" "prod-5" "prod-6")

echo -e "${GREEN}============================================================${NC}"
echo -e "${GREEN}  Observability Demo - Traffic Generator${NC}"
echo -e "${GREEN}============================================================${NC}"
echo ""

# ── Health check ─────────────────────────────────────────────────────────────
echo -e "${YELLOW}⏳ Waiting for gateway to be healthy...${NC}"
for i in $(seq 1 30); do
  if curl -sf "$GATEWAY/actuator/health" > /dev/null 2>&1; then
    echo -e "${GREEN}✅ Gateway is healthy!${NC}"
    break
  fi
  echo "   Attempt $i/30 - retrying in 3s..."
  sleep 3
done

echo ""

# ── POST /api/orders (20 times) ───────────────────────────────────────────────
echo -e "${YELLOW}📦 Creating 20 orders via POST /api/orders...${NC}"
USERS_LEN=${#USERS[@]}
PRODUCTS_LEN=${#PRODUCTS[@]}

for i in $(seq 1 20); do
  USER_IDX=$(( (RANDOM % USERS_LEN) ))
  PROD_IDX=$(( (RANDOM % PRODUCTS_LEN) ))
  QTY=$(( 1 + RANDOM % 5 ))
  USER="${USERS[$USER_IDX]}"
  PROD="${PRODUCTS[$PROD_IDX]}"

  PAYLOAD="{\"userId\":\"$USER\",\"productId\":\"$PROD\",\"quantity\":$QTY}"

  echo -n "   Order $i/20: userId=$USER productId=$PROD qty=$QTY → "
  STATUS=$(curl -s -o /tmp/order_resp.json -w "%{http_code}" \
    -X POST \
    -H "Content-Type: application/json" \
    -d "$PAYLOAD" \
    "$GATEWAY/api/orders" 2>/dev/null || echo "000")

  if [[ "$STATUS" == "200" ]]; then
    ORDER_ID=$(python3 -c "import json,sys; d=json.load(open('/tmp/order_resp.json')); print(d.get('id','?'))" 2>/dev/null || echo "?")
    echo -e "${GREEN}✅ HTTP $STATUS (orderId=$ORDER_ID)${NC}"
  elif [[ "$STATUS" == "500" ]]; then
    MSG=$(python3 -c "import json,sys; d=json.load(open('/tmp/order_resp.json')); print(d.get('error','?'))" 2>/dev/null || echo "?")
    echo -e "${RED}⚠️  HTTP $STATUS (simulated failure: $MSG)${NC}"
  else
    echo -e "${RED}❌ HTTP $STATUS${NC}"
  fi

  sleep 0.5
done

echo ""

# ── GET /api/products (10 times) ──────────────────────────────────────────────
echo -e "${YELLOW}🛒 Browsing products via GET /api/products...${NC}"
for i in $(seq 1 10); do
  PROD_IDX=$(( (RANDOM % PRODUCTS_LEN) ))
  PROD="${PRODUCTS[$PROD_IDX]}"

  echo -n "   Product $i/10: productId=$PROD → "
  STATUS=$(curl -s -o /dev/null -w "%{http_code}" "$GATEWAY/api/products/$PROD" 2>/dev/null || echo "000")

  if [[ "$STATUS" == "200" ]]; then
    echo -e "${GREEN}✅ HTTP $STATUS${NC}"
  else
    echo -e "${RED}❌ HTTP $STATUS${NC}"
  fi
  sleep 0.3
done

# Also fetch the full product list twice
for i in 1 2; do
  echo -n "   Product list ($i/2): GET /api/products → "
  STATUS=$(curl -s -o /dev/null -w "%{http_code}" "$GATEWAY/api/products" 2>/dev/null || echo "000")
  echo -e "${GREEN}✅ HTTP $STATUS${NC}"
  sleep 0.3
done

echo ""

# ── GET /api/users/{1..5} (5 times) ───────────────────────────────────────────
echo -e "${YELLOW}👤 Fetching user profiles via GET /api/users/...${NC}"
for i in $(seq 1 5); do
  USER="${USERS[$((i-1))]}"
  echo -n "   User $i/5: userId=$USER → "
  STATUS=$(curl -s -o /dev/null -w "%{http_code}" "$GATEWAY/api/users/$USER" 2>/dev/null || echo "000")
  if [[ "$STATUS" == "200" ]]; then
    echo -e "${GREEN}✅ HTTP $STATUS${NC}"
  else
    echo -e "${RED}❌ HTTP $STATUS${NC}"
  fi
  sleep 0.3
done

echo ""
echo -e "${GREEN}============================================================${NC}"
echo -e "${GREEN}  Traffic generation complete!${NC}"
echo -e "${GREEN}============================================================${NC}"
echo ""
echo "Now open Grafana to explore:"
echo "  📊 Dashboard:  http://localhost:3000  (admin/admin)"
echo "  📈 Prometheus: http://localhost:9090"
echo "  🔍 Traces:     Search in Grafana → Explore → Tempo"
echo "  📋 Logs:       Search in Grafana → Explore → Loki"
echo ""
echo "Query examples:"
echo "  Loki:   {service=\"order-service\"} |= \"orderId\""
echo "  PromQL: rate(http_server_requests_seconds_count[1m])"
echo "  Tempo:  {resource.service.name=\"order-service\"}"

