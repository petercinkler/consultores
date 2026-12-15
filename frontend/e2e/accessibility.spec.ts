import { expect, test } from '@playwright/test';
import { expectAccessible, open, prefix, settle, signIn } from './support';

/** Every main page, in both languages, with each role's demo account. */

test('public pages', async ({ page }, info) => {
  await page.goto(`${prefix(info)}/login`);
  await expect(page.locator('h1').first()).toBeVisible();
  await expectAccessible(page, info, 'login');

  await signIn(page, info, 'contractor@demo.cl');
  await open(page, info, '/does-not-exist');
  await expectAccessible(page, info, 'not-found');
});

test('contractor pages', async ({ page }, info) => {
  await signIn(page, info, 'contractor@demo.cl');
  for (const path of ['/', '/timesheets', '/documents', '/profile']) {
    await open(page, info, path);
    await expectAccessible(page, info, `contractor ${path}`);
  }
  await open(page, info, '/timesheets');
  await page.locator('main a[href*="/timesheets/"]').first().click();
  await settle(page);
  await expect(page.locator('main table')).toBeVisible();
  await expectAccessible(page, info, 'contractor week grid');
});

test('manager pages', async ({ page }, info) => {
  await signIn(page, info, 'manager@demo.cl');
  for (const path of ['/', '/approvals', '/invoices', '/invoices/new']) {
    await open(page, info, path);
    await expectAccessible(page, info, `manager ${path}`);
  }
  await open(page, info, '/approvals');
  const review = page.locator('main a[href*="/approvals/"]').first();
  if (await review.count()) {
    await review.click();
    await settle(page);
    await expectAccessible(page, info, 'manager week review');
  }
});

test('admin pages', async ({ page }, info) => {
  await signIn(page, info, 'admin@demo.cl');
  for (const path of [
    '/',
    '/admin/clients',
    '/admin/contractors',
    '/admin/projects',
    '/admin/tax',
    '/invoices',
  ]) {
    await open(page, info, path);
    await expectAccessible(page, info, `admin ${path}`);
  }
});
