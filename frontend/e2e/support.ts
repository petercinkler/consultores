import AxeBuilder from '@axe-core/playwright';
import { expect, Page, TestInfo } from '@playwright/test';

export const DEMO_PASSWORD = 'demo1234';

/** The language prefix of the project being run: /es or /en. */
export function prefix(info: TestInfo): string {
  return (info.project.metadata as { prefix: string }).prefix;
}

export async function signIn(page: Page, info: TestInfo, email: string): Promise<void> {
  await page.goto(`${prefix(info)}/login`);
  await page.locator('input[formcontrolname=email]').fill(email);
  await page.locator('input[formcontrolname=password]').fill(DEMO_PASSWORD);
  await page.locator('button[type=submit]').click();
  await expect(page).not.toHaveURL(/\/login/);
}

/** Navigates inside the app and waits for the page heading and for its data to arrive. */
export async function open(page: Page, info: TestInfo, path: string): Promise<void> {
  await page.goto(`${prefix(info)}${path}`);
  await settle(page);
}

export async function settle(page: Page): Promise<void> {
  await expect(page.locator('main h1').first()).toBeVisible();
  // Pages load their data right after the heading shows; some keep polling, so cap the wait.
  await page.waitForLoadState('networkidle', { timeout: 5_000 }).catch(() => undefined);
}

/**
 * WCAG 2.2 A and AA rules. Serious and critical violations fail the test; the rest are attached
 * to the report.
 */
export async function expectAccessible(page: Page, info: TestInfo, name: string): Promise<void> {
  const results = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze();
  if (results.violations.length > 0) {
    await info.attach(`axe-${name}.json`, {
      body: JSON.stringify(results.violations, null, 2),
      contentType: 'application/json',
    });
  }
  const blocking = results.violations
    .filter((v) => v.impact === 'serious' || v.impact === 'critical')
    .map(
      (v) =>
        `${v.id} (${v.impact}): ${v.help}\n  ${v.nodes.map((n) => n.target.join(' ')).join('\n  ')}`,
    );
  expect.soft(blocking, `${name}: accessibility violations`).toEqual([]);
}
