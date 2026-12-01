/*
 * TODO-231: light/dark theme toggle.
 *
 * AC-1 a #theme-toggle button in the header switches theme; its label names the theme you get.
 * AC-2 the theme is a data-theme attribute on <html> plus CSS variables; no colours in JavaScript.
 * AC-3 the choice is kept in localStorage and restored on load.
 * AC-4 with nothing stored, the theme is dark, whatever the OS setting.
 */
const fs = require('fs');
const path = require('path');
const { loadApp, requireApp, createFakeApi, readIndexHtml, APP_PATH, HTML_PATH } = require('./setup/loadApp');

const STORAGE_KEY = 'ops-dashboard.theme';
const COLOUR_LITERAL = /#[0-9a-f]{3,8}\b|rgba?\(|hsla?\(/i;
const CSS_PATH = path.join(path.dirname(HTML_PATH), 'style.css');

function theme(document) {
  return document.documentElement.getAttribute('data-theme');
}

/** The custom properties declared in the first CSS block whose selector matches `selector`. */
function variablesIn(css, selector) {
  const start = css.indexOf(selector);
  if (start === -1) {
    return [];
  }
  const body = css.slice(css.indexOf('{', start) + 1, css.indexOf('}', start));
  return (body.match(/--[\w-]+(?=\s*:)/g) || []).sort();
}

beforeEach(() => {
  window.localStorage.clear();
  document.documentElement.removeAttribute('data-theme');
});

describe('theme toggle (TODO-231)', () => {
  test('AC-4: defaults to dark when nothing is stored, and index.html starts dark too', async () => {
    const { document } = await loadApp();
    expect(theme(document)).toBe('dark');
    expect(readIndexHtml()).toMatch(/<html[^>]*\sdata-theme="dark"/);
  });

  test('AC-4: ignores the OS colour-scheme preference', async () => {
    // An OS that prefers light: answer each query truthfully, so code asking either
    // "prefers dark?" or "prefers light?" would be steered to light.
    const original = window.matchMedia;
    window.matchMedia = jest.fn((query) => ({ matches: /prefers-color-scheme:\s*light/.test(query), media: query }));
    try {
      const { document } = await loadApp();
      expect(theme(document)).toBe('dark');
    } finally {
      window.matchMedia = original;
    }
  });

  test('AC-1: the button switches theme and its label names the theme you will get', async () => {
    const { document } = await loadApp();
    const button = document.getElementById('theme-toggle');
    expect(button.getAttribute('type')).toBe('button');
    expect(button.textContent).toMatch(/light/i);

    button.click();
    expect(theme(document)).toBe('light');
    expect(button.textContent).toMatch(/dark/i);

    button.click();
    expect(theme(document)).toBe('dark');
    expect(button.textContent).toMatch(/light/i);
  });

  test('AC-3: the choice is saved in localStorage and restored on the next load', async () => {
    const first = await loadApp();
    first.document.getElementById('theme-toggle').click();
    expect(window.localStorage.getItem(STORAGE_KEY)).toBe('light');

    document.documentElement.removeAttribute('data-theme');
    const second = await loadApp();
    expect(theme(second.document)).toBe('light');
    expect(second.document.getElementById('theme-toggle').textContent).toMatch(/dark/i);
  });

  test('AC-3: an unrecognised stored value falls back to dark', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'purple');
    const { document } = await loadApp();
    expect(theme(document)).toBe('dark');
  });

  test('the toggle still works when the API is down', async () => {
    const { document } = await loadApp({ failing: ['/api/health'] });
    document.getElementById('theme-toggle').click();
    expect(theme(document)).toBe('light');
  });

  test('AC-3: with storage blocked the page still opens dark and the toggle still switches', async () => {
    const blocked = () => { throw new Error('SecurityError: storage is blocked'); };
    const getItem = jest.spyOn(Storage.prototype, 'getItem').mockImplementation(blocked);
    const setItem = jest.spyOn(Storage.prototype, 'setItem').mockImplementation(blocked);
    try {
      const { document } = await loadApp();
      expect(theme(document)).toBe('dark');
      document.getElementById('theme-toggle').click();
      expect(theme(document)).toBe('light');
      expect(getItem).toHaveBeenCalled();
      expect(setItem).toHaveBeenCalled();
    } finally {
      getItem.mockRestore();
      setItem.mockRestore();
    }
  });

  test('a cached index.html without the toggle still starts the dashboard', async () => {
    window.localStorage.setItem(STORAGE_KEY, 'light');
    const html = readIndexHtml().match(/<body>([\s\S]*)<\/body>/)[1];
    document.body.innerHTML = html
      .replace(/<script[^>]*><\/script>/g, '')
      .replace(/<button id="theme-toggle"[^>]*>[^<]*<\/button>/, '');
    expect(document.getElementById('theme-toggle')).toBeNull();

    const app = requireApp().initApp(document, createFakeApi().fetchImpl);
    await app.ready;
    expect(theme(document)).toBe('light');
    expect(document.querySelector('#kpi-on-time .kpi-value').textContent).toBe('93.7%');
  });

  test('AC-2: app.js contains no colour values', () => {
    const source = fs.readFileSync(APP_PATH, 'utf8');
    expect(source).not.toMatch(COLOUR_LITERAL);
  });

  test('AC-2: the dark theme defines every colour variable the light theme does', () => {
    const css = fs.readFileSync(CSS_PATH, 'utf8');
    const light = variablesIn(css, ':root[data-theme="light"]');
    const dark = variablesIn(css, ':root[data-theme="dark"]');
    expect(light.length).toBeGreaterThan(0);
    expect(dark).toEqual(light);
    for (const name of ['--bar', '--bar-warn', '--bar-label', '--bar-value']) {
      expect(light).toContain(name);
    }
  });

  test('AC-2: every var() used in style.css is declared, and no colour literal sits outside the theme blocks', () => {
    const css = fs.readFileSync(CSS_PATH, 'utf8');
    const declared = variablesIn(css, ':root[data-theme="light"]');
    const used = new Set((css.match(/var\(\s*(--[\w-]+)/g) || []).map((m) => m.replace(/var\(\s*/, '')));
    expect(used.size).toBeGreaterThan(0);
    for (const name of used) {
      expect(declared).toContain(name);
    }

    const outsideThemes = css
      .replace(/\/\*[\s\S]*?\*\//g, '')
      .replace(/[^{}]*\[data-theme="(light|dark)"\]\s*\{[^}]*\}/g, '');
    expect(outsideThemes).not.toMatch(COLOUR_LITERAL);
  });

  test('AC-4: the bare :root (no data-theme attribute) is the dark block', () => {
    const css = fs.readFileSync(CSS_PATH, 'utf8');
    expect(css).toMatch(/:root,\s*:root\[data-theme="dark"\]\s*\{/);
    expect(css).not.toMatch(/:root,\s*:root\[data-theme="light"\]/);
  });
});
