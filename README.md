# StockPulse

Watches stock and demand, suggests price changes and reorders, and waits for a person to approve them.

The backend is in `/backend` and the merchandising console in `/frontend`. Design decisions are in
[ADR.md](ADR.md), and the console has its own [README](frontend/README.md) and [ADR](frontend/ADR.md).

## Run it (under 5 minutes)

Needs JDK 17 or newer and Maven 3.9. No database to install: H2 runs in memory and resets on every restart.

```
cd backend
mvn spring-boot:run
```

The API is at http://localhost:8080 with 8 seed products. CORS is open for http://localhost:5173.

For the console (needs Node 22.12 or newer), in a second terminal: `cd frontend`, `npm install`, `npm run dev`, then open http://localhost:5173.

### Turn on the AI

Without a key the app still works: every suggestion falls back to the rules and is marked `"source":"RULE"`.
Set the key in your terminal before starting. Never commit it.

PowerShell: `$env:LLM_API_KEY = "your-key"`   |   bash: `export LLM_API_KEY=your-key`

The default is a private LiteLLM proxy. To use your own key, also set these three variables:

| Provider | `LLM_PROVIDER` | `LLM_MODEL` | `LLM_BASE_URL` |
|---|---|---|---|
| Gemini | `gemini` | `gemini-3.6-flash` | `https://generativelanguage.googleapis.com` |
| Groq | `groq` | `openai/gpt-oss-20b` | `https://api.groq.com` |

For a LiteLLM proxy, or to keep the key between restarts, create `backend/.env` (git-ignored):

```
llm.provider=litellm
llm.base-url=https://your-litellm-host
llm.model=your-model
llm.product=your-product-code
LLM_API_KEY=your-key
```

## Demo (bash; restart the app first so the numbers match)

```bash
# 1. Inventory low: one sale on the T-shirt (stock 8, threshold 15). The response returns at once.
curl -X POST localhost:8080/products/PRD-003/orders -H "Content-Type: application/json" -d '{"quantity":1}'

# 2. A few seconds later both suggestions are waiting, and the product is PRICE_REVIEW_PENDING
curl "localhost:8080/pricing-suggestions?status=PENDING"
curl "localhost:8080/reorder-suggestions?status=PENDING"

# 3. Accept the price (use the id from step 2). currentPrice changes only now.
curl -X PATCH localhost:8080/pricing-suggestions/1 -H "Content-Type: application/json" -d '{"status":"ACCEPTED"}'
curl "localhost:8080/products?category=APPAREL"

# 4. Demand spike: 8 sales on the hoodie take its velocity from 15 to 23, above 3x the average of its peers (7.5)
for i in 1 2 3 4 5 6 7 8; do curl -s -X POST localhost:8080/products/PRD-008/orders -H "Content-Type: application/json" -d '{"quantity":1}'; done
curl "localhost:8080/pricing-suggestions?status=PENDING"

# 5. Switch strategy without a restart
curl -X PUT localhost:8080/config/strategy -H "Content-Type: application/json" -d '{"strategy":"rule"}'
```

The hoodie also starts below its threshold, so it gets `INVENTORY_LOW` suggestions as well as `DEMAND_SPIKE` ones.

## API

| Call | Body |
|---|---|
| `GET /products?status=&category=` | |
| `POST /products` | `sku, name, category, currentPrice, stockLevel, reorderThreshold` |
| `PATCH /products/{id}/stock` | `{"stockLevel":5}` |
| `POST /products/{id}/orders` | `{"quantity":1}` |
| `POST /products/{id}/suggest-pricing` | |
| `POST /products/{id}/suggest-reorder` | |
| `GET /pricing-suggestions?status=PENDING` | |
| `GET /reorder-suggestions?status=PENDING` | |
| `PATCH /pricing-suggestions/{id}` | `{"status":"ACCEPTED"}` or `"REJECTED"` |
| `PATCH /reorder-suggestions/{id}` | `{"status":"ACCEPTED"}` or `"REJECTED"` |
| `GET /config/strategy`, `PUT /config/strategy` | `{"strategy":"rule"}` or `"ai"` |

Errors are `{"error":"message"}` with 400, 404 or 409.

## Where things are

| Package | Job |
|---|---|
| `web` | HTTP, validation, error format |
| `service` | Stock and orders (`ProductService`); saving and deciding suggestions (`SuggestionService`) |
| `strategy` | The two contracts, the rules, and `CommerceAdvisor`, which picks the active strategy and falls back |
| `ai` | LLM call, prompts, reply validation |
| `loop` | Spike detection and the async listener |
| `domain` | Entities and repositories |

Tests: `mvn test`
