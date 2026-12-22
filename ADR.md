# Architecture decisions

Paths are relative to `backend/src/main/java/com/stockpulse/`. The console decisions, including why React, are in
[frontend/ADR.md](frontend/ADR.md).

## 1. Where commerce logic lives

**Context.** Pricing, reordering, events and persistence could easily all end up in one service class.

**Options.** (a) Everything in a service. (b) Rules inside the `Product` entity. (c) Separate strategy components.

**Decision.** (c). A strategy receives a read-only `ProductContext` and returns advice. It cannot see a repository, so it
is tested with plain objects (`RuleStrategiesTest`). `service/ProductService` changes stock and announces it;
`service/SuggestionService` saves suggestions and applies decisions. `domain/Product.refreshStatus` is the only place
that sets a product's status.

**Tradeoffs.** More small classes to follow. `ProductContext` copies fields, so a strategy that needs new data means
adding a field there.

## 2. Two contracts and two AI calls

**Context.** The AI must suggest a price and a reorder quantity.

**Options.** (a) One `CommerceAdvisor` contract and one prompt returning both. (b) `PricingStrategy` and
`ReorderStrategy`, each with its own call.

**Decision.** (b). If the price reply is unusable, the reorder reply can still be a good AI answer. Each prompt has one
job, and a strategy may implement only one contract, as competitor pricing will. (`strategy/CommerceAdvisor` is just the
class that runs the active strategies, not a combined contract.)

**Tradeoffs.** Twice the calls, cost and quota. The two answers do not know about each other, so the AI could suggest a
clearance discount and a large reorder together. The person approving is the check on that.

## 3. Switching strategy at runtime

**Context.** The strategy must change without a restart, for both HTTP and async callers.

**Options.** (a) Spring profiles or `@ConditionalOnProperty`, which need a restart. (b) A database setting. (c) A map of
beans and an in-memory active name.

**Decision.** (c). `strategy/CommerceAdvisor` collects every strategy bean by `name()`. `PUT /config/strategy` sets a
`volatile` field, and unknown names get a 400. The starting value is in `application.properties`.

**Tradeoffs.** The choice is lost on restart and is per instance. With two servers it would have to move to the database.

## 4. When the LLM fails

**Context.** LLMs time out, hit quotas, return broken JSON or suggest $999,999. A silent drop is the worst outcome.

**Options.** (a) Return an error. (b) Retry. (c) Fall back to the rule.

**Decision.** (c). `ai/LLMGateway` has an 8 second limit. `ai/AiReplies` checks price (0.3x to 3x current), quantity
(1 to 10x threshold), confidence and reasoning. Any problem throws. `CommerceAdvisor.withFallback` catches it in one
place, logs why, and runs the rule, so HTTP and async callers behave the same. The suggestion is saved with
`source=RULE`, so the merchandiser can see the AI did not write it. `direction` is derived from the two prices, so it
cannot contradict them. No database transaction is open during the call: `SuggestionService.suggest` reads, asks, then
opens a short transaction to save.

**Tradeoffs.** No retry, so a brief glitch costs one AI answer. A manual request can take the full 8 seconds. The
suggestion is based on stock read before the call, which may have moved; it stores the price or stock it was based on.

## 5. The agentic loop and duplicates

**Context.** A sale must return at once, yet lead to suggestions. The same signal repeats on every sale.

**Options.** (a) Call the advisor inside the request. (b) A scheduled poller. (c) Events, handled asynchronously.
(d) A message broker.

**Decision.** (c). `ProductService` publishes a `loop/ProductSignal`. `loop/ProductSignalListener` runs `AFTER_COMMIT`,
so it reads saved stock, and `@Async`, so the caller does not wait. One listener serves both triggers: they differ only
in the reason, which selects the prompt. If both fire, both are saved, and accepting one rejects the other of that type.

*Spike rule:* velocity above 3x the average of the **other** products in the category. If a product counted towards its
own average, a category of three could never exceed 3x. With no peers to compare with, it needs velocity 10.

*Duplicates:* `Suggestion.pendingKey` (product + reason) is unique while pending and null once decided. The database
rejects a second insert even when two threads race, and the loser returns the existing row.

*Human checkpoint:* the loop only writes suggestions. A price or stock level changes from a suggestion only in
`SuggestionService.decide`, after a person accepts. That is what makes this safe to run unattended.

*Concurrency:* each write locks the product row (`ProductRepository.findForUpdate`), so simultaneous sales queue up.
`@Version` is a safety net for any future code that skips the lock.

**Tradeoffs.** Events live in memory: a normal shutdown waits for running work, but a crash loses it. A broker or outbox
table would fix that. Several quick sales can each start an LLM call before the first suggestion is saved; only one is
kept, but the extra calls use quota. After a decision, the next sale on a still-low product suggests again, until
sprint 2 adds a cooldown.

## 6. Extensibility

**Context.** Sprint 2 brings competitor prices, margin floors and suppliers.

**Options.** (a) Build the seams now. (b) Leave clear places to add them.

**Decision.** (b), at almost no cost:

- **Competitor pricing:** add a bean implementing `strategy/PricingStrategy` with `name()` returning `"competitor"`.
  `PUT /config/strategy` accepts it straight away, and reorder uses the rule until it has its own.
- **Margin floor:** `domain/Product` already has nullable `costPrice`, `marginFloor` and `supplierId`. The floor check
  belongs in `CommerceAdvisor.pricing`, after the fallback, so it covers every strategy, rules included.
- **Suppliers:** `leadTimeDays` is in `strategy/ReorderAdvice`, now fixed at 7 days.

**Tradeoffs.** Three unused columns. They are hidden from the API so nobody relies on them yet.

## 7. Deliberate exclusions

**Context.** One sprint, one goal: signal, recommendation, approval.

**Options.** Build a little of everything, or finish the loop and leave the rest out.

**Decision.** Finish the loop. Left out:

- **24-hour velocity window.** `demandVelocity` counts orders and never falls, so a product that spiked stays spiked.
  First thing to fix: store orders with timestamps.
- **`InventorySnapshot`.** Nothing reads stock history yet. Each suggestion already records the stock or price it saw.
- **SSE streaming.** It improves the wait, not the decision.
- **Authentication.** Needed before real use, since anyone who can reach the API can accept a price.
- **Auto-applying confident suggestions.** It would remove the human checkpoint.

**Tradeoffs.** The spike demo works once per product per run, and there is no record of who approved what.
