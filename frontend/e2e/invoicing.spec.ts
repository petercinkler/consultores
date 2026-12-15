import { expect, test } from '@playwright/test';
import { expectAccessible, prefix, settle, signIn } from './support';

/**
 * Issue a boleta to the client the simulated SII always rejects, then void it. Voiding frees the
 * hours, so the test leaves the demo data as it found it and can run again.
 */
test('issue, SII rejects, void', async ({ page }, info) => {
  test.slow(); // the simulated SII answers after a few seconds
  await signIn(page, info, 'manager@demo.cl');
  await page.goto(`${prefix(info)}/invoices/new`);
  await settle(page);

  // 1. Client and period (the default period covers the demo's approved weeks).
  await page.locator('mat-select[formcontrolname=clientId]').click();
  await page.locator('mat-option', { hasText: 'Comercial Rechazo Demo' }).click();
  await page.locator('button[matStepperNext]:visible').click();

  // 2. Document: boleta de honorarios.
  await page.locator('mat-radio-button[value=BOLETA_HONORARIOS] label').click();
  await page.locator('button[matStepperNext]:visible').click();

  // 3. Hours as loaded.
  await expect(page.locator('.lines li').first()).toBeVisible();
  await expectAccessible(page, info, 'wizard hours step');
  await page.locator('button[matStepperNext]:visible').click();

  // 4. Review and issue.
  await expect(page.locator('app-invoice-totals')).toBeVisible();
  await expectAccessible(page, info, 'wizard review step');
  await page.locator('[data-testid=issue]').click();

  await expect(page).toHaveURL(/\/invoices\/\d+$/);
  await expect(page.locator('[data-testid=sii-status]')).toHaveAttribute(
    'data-status',
    'RECHAZADO',
    {
      timeout: 30_000,
    },
  );
  await expectAccessible(page, info, 'invoice detail');

  // The PDF downloads with a file name in the page's language.
  const download = page.waitForEvent('download');
  await page.locator('[data-testid=pdf]').click();
  expect((await download).suggestedFilename()).toMatch(
    info.project.name === 'en' ? /^fee-receipt-\d+\.pdf$/ : /^boleta-\d+\.pdf$/,
  );

  await page.locator('[data-testid=void]').click();
  await page.locator('mat-dialog-container textarea').fill('Rechazada por el SII (prueba e2e)');
  await page.locator('mat-dialog-container [data-testid=confirm]').click();
  await expect(page.locator('[data-testid=invoice-status]')).toHaveAttribute('data-status', 'VOID');
});
