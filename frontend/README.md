# StockPulse console

The merchandising console for StockPulse. A merchandiser reviews each price or reorder suggestion, sees why it was made,
and accepts or rejects it. Nothing changes until they do.

It needs the StockPulse backend in [`/backend`](../README.md). Design decisions are in [ADR.md](ADR.md).

## Run it (under 5 minutes)

Needs Node 22.12 or newer.

1. Start the backend (see the [main README](../README.md)), so its API answers at http://localhost:8080.
2. In this folder:

```
npm install
npm run dev
```

3. Open http://localhost:5173. Use this exact address: the backend's CORS rule allows no other, so the dev server stops
   with an error if port 5173 is taken.

The backend address is the `BASE` constant in `src/api.js`.

## Demo (restart the backend first so the numbers match)

1. **Low stock.** On Ceramic Pour-Over Set (PRD-005), enter 13 and choose **Simulate sale**. Stock falls from 22 to 9,
   below the threshold of 10. Within a few seconds a price and a reorder suggestion appear, marked `Low stock`.
2. **Accept both.** The price changes in the table, then the stock goes up.
3. **Demand spike.** On Hoodie (PRD-008), simulate 7 sales of 1. `Demand spike` suggestions appear. The hoodie also shows
   `Low stock`, because it starts below its threshold.
4. **Conflict.** Simulate a sale on LED Desk Lamp (PRD-006), which has no stock. The console shows the backend's reason.

## What the badges mean

| Badge | Meaning |
|---|---|
| Low stock | Stock fell below the reorder threshold |
| Demand spike | Orders are far above similar products |
| Manual | Someone chose Suggest price or Suggest reorder |
| Initial | The product was created with low stock |
| AI / Rule | Who wrote the suggestion. With AI selected, `Rule` means the AI was unavailable and the backend fell back |

## Where things are

| File | Job |
|---|---|
| `src/App.jsx` | The page: loading, polling, actions, suggestions and the product table |
| `src/api.js` | Every HTTP call, with timeouts and readable errors |
| `src/suggestions.js` | Groups suggestions by product |
| `src/styles.css` | All styling; colours and fonts are CSS variables at the top |

Tests: `npm test`. Production build: `npm run build`.
