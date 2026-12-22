# Architecture decisions: frontend

The backend and the overall design are in the [main ADR](../ADR.md).

## 1. React with Vite, and nothing else

**Context.** The brief allows React 18 or Angular 17. The console is one page with one job.

**Options.** (a) Angular 17. (b) React with a router, a state library and a UI kit. (c) React and Vite only.

**Decision.** (c). There is one page, so no router. One component owns the data, so `useState` in `src/App.jsx` is enough.
One file, `src/styles.css`, holds the look.

**Tradeoffs.** No ready-made table sorting or dialogs. `App.jsx` holds most of the UI, and should be split when a second
page arrives.

## 2. Polling for new suggestions

**Context.** The backend creates suggestions in the background after a sale, so they must appear without a click.

**Options.** (a) A refresh button. (b) Server-sent events or WebSockets. (c) Poll every 3 seconds.

**Decision.** (c). It uses the existing endpoints, and recovers by itself after an outage. The page also reloads its data
straight after every action.

**Tradeoffs.** A suggestion can show up to 3 seconds late, and each open page sends four small requests per poll. With many
users, server-sent events would be the better choice.

## 3. Late replies never replace newer data

**Context.** A poll sent before an action can be answered after it, which would briefly bring back an accepted suggestion.

**Options.** (a) Ignore it, as the next poll corrects it. (b) Cancel running polls. (c) Number each load.

**Decision.** (c). `load` in `src/App.jsx` drops a reply if a newer load has already been answered.

**Tradeoffs.** A superseded request still runs to the end, and its result is thrown away.

## 4. The screen shows only what the server confirmed

**Context.** Accepting changes a real price or stock level. Two people may act on the same suggestion.

**Options.** (a) Update the screen at once and undo on failure. (b) Wait for the server, then reload.

**Decision.** (b). `run` in `src/App.jsx` handles every write the same way: disable the affected buttons, send, report the
result, reload, enable. A 409 shows the server's reason and the refreshed data. If polling fails, the last data stays on
screen, marked as out of date.

**Tradeoffs.** Each action feels slightly slower. A manual suggestion can take several seconds while the AI answers.

## 5. Designed for a careful decision

**Context.** A person's approval is the safety check on the AI, so it has to be an informed one.

**Options.** (a) A compact list with details on click. (b) Everything needed to decide, always visible.

**Decision.** (b). Each suggestion shows the current and recommended value, the confidence, the full reasoning, what
triggered it and whether AI or a rule wrote it. If the price or stock has moved since, it says so. Groups are ordered
oldest first (`src/suggestions.js`), so a new arrival does not push away the one being read. Every status is written in
words, never shown by colour alone.

**Tradeoffs.** Long reasoning makes long cards, and the newest suggestion is at the bottom.

## 6. Deliberate exclusions

**Context.** One goal: review a suggestion and decide.

**Options.** Cover every endpoint, or only what that job needs.

**Decision.** Only what the job needs. Left out:

- **Creating and filtering products.** The API supports both, but reviewing suggestions needs neither.
- **Sign-in.** The backend has none yet. Both need it before real use.
- **Configurable backend address.** It is one constant in `src/api.js`. Use a Vite environment variable once there is a
  second environment.
- **Component tests.** Only the grouping logic has an automated test. The rest was checked in a browser.

**Tradeoffs.** Prices are shown in US dollars, because the API does not send a currency.
