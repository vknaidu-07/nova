import {chromium} from 'playwright';
import AxeBuilder from '@axe-core/playwright';
import assert from 'node:assert/strict';
import {mkdirSync, writeFileSync} from 'node:fs';
import {resolve} from 'node:path';

const base = process.env.NOVA_SITE_URL || 'http://127.0.0.1:4173';
const output = resolve('../artifacts/evidence/setup-story');
mkdirSync(output, {recursive: true});
const browser = await chromium.launch({executablePath: process.env.NOVA_CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args: ['--enable-unsafe-swiftshader']});
const results = [];
const errors = [];
const opacity = (page, selector) => page.locator(selector).first().evaluate(el => Number(getComputedStyle(el).opacity));
const seek = async (page, step) => {
  await page.evaluate(step => {
    const root = document.querySelector('#setup');
    const start = root.getBoundingClientRect().top + scrollY;
    window.scrollTo({top: start + (root.offsetHeight - innerHeight) * step / 4, behavior: 'instant'});
  }, step);
  await page.waitForFunction(step => document.querySelector('#setup').dataset.setupStep === String(step), step);
  await page.waitForTimeout(500);
};

try {
  for (const viewport of [{width: 1440, height: 1000}, {width: 1280, height: 720}, {width: 390, height: 844}, {width: 320, height: 740}]) {
    const context = await browser.newContext({viewport, isMobile: viewport.width < 500, hasTouch: viewport.width < 500});
    const page = await context.newPage();
    page.on('pageerror', e => errors.push(e.message));
    await page.goto(base);
    await page.locator('#setup.is-scroll-story').waitFor();
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(350);
    for (let i = 0; i < 5; i++) {
      await seek(page, i);
      assert.equal(await page.locator('#setup [aria-current=step]').count(), 1);
      assert.equal(await page.locator(`#setup [data-step="${i}"]`).getAttribute('aria-pressed'), 'true');
      assert.ok(await opacity(page, `[data-setup-screen="${i}"]`) > .99, `screen ${i} at ${viewport.width}`);
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), `reflow at ${viewport.width}`);
      const bounds = await page.locator('.setup-story-controls').boundingBox();
      assert.ok(bounds.y >= 0 && bounds.y + bounds.height <= viewport.height + 1, `visible controls at ${viewport.width}`);
      if (i > 0) {
        assert.ok(await opacity(page, '[data-setup-network]') > .99, 'shared network persists');
        for (const offset of await page.locator('.setup-network-path').evaluateAll(els => els.map(el => parseFloat(getComputedStyle(el).strokeDashoffset)))) assert.ok(offset < .001);
      }
      const accessibility = await new AxeBuilder({page}).include('#setup').withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa']).analyze();
      assert.deepEqual(accessibility.violations.map(v => ({id: v.id, targets: v.nodes.map(n => n.target)})), []);
      await page.locator('.setup-stage').screenshot({path: resolve(output, `${viewport.width}-step-${i}.png`)});
    }
    await page.locator('[data-step="3"]').click();
    await page.waitForFunction(() => document.querySelector('#setup').dataset.setupStep === '3');
    assert.match(await page.locator('#setup-description').textContent(), /Approve the phone/);
    await page.locator('[data-step="0"]').focus();
    await page.keyboard.press('Enter');
    await page.waitForFunction(() => document.querySelector('#setup').dataset.setupStep === '0');
    assert.equal(await page.locator('[data-step="0"]').evaluate(el => el === document.activeElement), true);
    for (const i of [4, 1, 3, 0, 2, 0]) await seek(page, i);
    assert.ok(await opacity(page, '[data-setup-network]') < .001);
    assert.ok(await opacity(page, '[data-setup-screen="4"]') < .001);
    results.push(`${viewport.width}×${viewport.height}: five scroll states, cumulative Wi-Fi, reverse/rapid jumps, buttons, keyboard focus, visible controls and accessibility`);
    await context.close();
  }

  for (const options of [{viewport: {width: 390, height: 844}, reducedMotion: 'reduce', isMobile: true, hasTouch: true}, {viewport: {width: 844, height: 390}}, {viewport: {width: 320, height: 568}, isMobile: true, hasTouch: true}]) {
    const context = await browser.newContext(options);
    const page = await context.newPage();
    page.on('pageerror', e => errors.push(e.message));
    await page.goto(base);
    await page.locator('#setup').scrollIntoViewIfNeeded();
    assert.equal(await page.locator('#setup').evaluate(el => el.classList.contains('is-scroll-story')), false);
    for (const i of [1, 2, 3, 4, 0]) {
      await page.locator(`[data-step="${i}"]`).click();
      assert.equal(await page.locator('#setup').getAttribute('data-setup-step'), String(i));
      await page.waitForFunction(i => Number(getComputedStyle(document.querySelector(`[data-setup-screen="${i}"]`)).opacity) > .99, i, {timeout: 1500});
    }
    const accessibility = await new AxeBuilder({page}).include('#setup').withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa']).analyze();
    assert.deepEqual(accessibility.violations.map(v => v.id), []);
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    results.push(`${options.reducedMotion ? 'Reduced motion' : 'Short viewport'} (${options.viewport.width}×${options.viewport.height}): no pinning, five usable step frames, reverse navigation, reflow and accessibility`);
    await context.close();
  }
  const context = await browser.newContext({viewport: {width: 1280, height: 800}});
  const page = await context.newPage();
  await page.goto(base);
  await seek(page, 3);
  for (let i = 0; i < 2; i++) {
    await page.locator('#motion-toggle').click({force: true});
    assert.equal(await page.locator('#setup').evaluate(el => el.classList.contains('is-scroll-story')), false);
    await page.locator('[data-step="4"]').click();
    assert.equal(await page.locator('#setup').getAttribute('data-setup-step'), '4');
    await page.locator('#motion-toggle').click({force: true});
    await page.locator('#setup.is-scroll-story').waitFor();
    await seek(page, 1);
    assert.equal(await page.locator('#setup [aria-current=step]').count(), 1);
  }
  const cdp = await context.newCDPSession(page);
  await cdp.send('Emulation.setCPUThrottlingRate', {rate: 4});
  for (const i of [4, 0, 3, 1, 4, 2, 0]) {
    await page.evaluate(step => {
      const root = document.querySelector('#setup');
      scrollTo({top: root.getBoundingClientRect().top + scrollY + (root.offsetHeight - innerHeight) * step / 4, behavior: 'instant'});
    }, i);
    await page.waitForTimeout(35);
  }
  await seek(page, 4);
  assert.ok(await opacity(page, '[data-setup-screen="4"]') > .99);
  await seek(page, 0);
  assert.ok(await opacity(page, '[data-setup-network]') < .001);
  await cdp.send('Emulation.setCPUThrottlingRate', {rate: 1});
  await page.setViewportSize({width: 390, height: 844});
  await page.waitForTimeout(400);
  await seek(page, 2);
  assert.equal(await page.locator('#setup [aria-current=step]').count(), 1);
  await context.close();
  results.push('Repeated motion-mode changes, resize and rapid reverse scrolling under 4× CPU throttling preserve the correct setup state');
  assert.deepEqual(errors, []);
  writeFileSync(resolve(output, 'checks.json'), JSON.stringify({date: new Date().toISOString(), results, errors}, null, 2));
  console.log(results.map(result => `PASS ${result}`).join('\n'));
} finally {
  await browser.close();
}
