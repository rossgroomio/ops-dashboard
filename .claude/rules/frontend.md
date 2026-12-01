---
paths:
  - "src/main/resources/static/**"
  - "src/test/javascript/**"
---

# Frontend rules

- `app.js` is plain ES5 with no build step: `var` and `function` only, no arrow functions, `const`, `let`, modules or npm packages. The Jest tests may use modern syntax.
- All page code lives inside `initApp(document, fetchImpl)` so the same file runs in the browser and in Jest against the fake API in `src/test/javascript/setup/loadApp.js`. Never call `fetch` or `window` directly; use the `fetchImpl` and `document` passed in.
- Every new element id in `index.html` must be added to `REGISTERED_IDS` in `loadApp.js`, or `harness.test.js` fails.
- Colours live only in `style.css`, as CSS variables defined in both the `:root[data-theme="light"]` and `:root[data-theme="dark"]` blocks (`theme.test.js` checks they match). No colour values in JS.
- Wrap every `localStorage` read and write in try/catch; the page must still work when storage is blocked.
- Buttons outside the range form need `type="button"` so they do not submit it.
