import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { todayIso } from '../../core/time/week';
import { DRAFT_KEY, InvoiceWizard } from './invoice-wizard';
import { BillableGroup, InvoicesApi } from './invoices.api';

const GROUPS: BillableGroup[] = [
  {
    projectId: 1,
    projectName: 'API de pagos',
    contractorId: 1,
    contractorName: 'María',
    hours: 10,
    entries: 5,
    firstDate: '2026-11-23',
    lastDate: '2026-11-27',
    rate: 35000,
    rateCurrency: 'CLP',
  },
  {
    projectId: 1,
    projectName: 'API de pagos',
    contractorId: 2,
    contractorName: 'Felipe',
    hours: 20,
    entries: 5,
    firstDate: '2026-11-23',
    lastDate: '2026-11-27',
    rate: 0.9,
    rateCurrency: 'UF',
  },
];

describe('InvoiceWizard', () => {
  const today = todayIso();
  let api: Record<keyof InvoicesApi, ReturnType<typeof vi.fn>>;

  beforeEach(() => sessionStorage.clear());

  async function render() {
    api = {
      clients: vi
        .fn()
        .mockResolvedValue([{ id: 7, rut: '77123456-9', razonSocial: 'Fintech', active: true }]),
      billable: vi.fn().mockResolvedValue(GROUPS),
      overlapping: vi.fn().mockResolvedValue([]),
      preview: vi.fn(),
      issue: vi.fn().mockResolvedValue({ id: 99 }),
      list: vi.fn(),
      detail: vi.fn(),
      pay: vi.fn(),
      pdf: vi.fn(),
      void: vi.fn(),
      myDocuments: vi.fn(),
    };
    TestBed.configureTestingModule({
      imports: [InvoiceWizard],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: InvoicesApi, useValue: api },
      ],
    });
    const fixture = TestBed.createComponent(InvoiceWizard);
    const wizard = fixture.componentInstance;
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.tick();
    // A CLP invoice converts UF rates with today's UF.
    TestBed.inject(HttpTestingController)
      .expectOne(`/api/v1/uf/${today}`)
      .flush({ date: today, value: 40000 });
    await fixture.whenStable();
    return { fixture, wizard, navigate };
  }

  it('builds one line per contractor and project, in the invoice currency', async () => {
    const { fixture, wizard } = await render();
    wizard.form.controls.client.patchValue({ clientId: 7 });

    await wizard['loadLines']();
    fixture.detectChanges();

    expect(api.billable).toHaveBeenCalledWith(7, expect.any(String), today);
    const lines = wizard.form.controls.lines.getRawValue();
    expect(lines.map((l) => l.rate)).toEqual([35000, 36000]); // Felipe: 0,9 UF × 40.000
    expect(lines[0].description).toBe('API de pagos — María (23/11–27/11)');
    expect(wizard.form.controls.lines.valid).toBe(true);
  });

  it('refuses hours above the approved ones or off the quarter hour', async () => {
    const { wizard } = await render();
    wizard.form.controls.client.patchValue({ clientId: 7 });
    await wizard['loadLines']();
    const hours = wizard.form.controls.lines.at(0).controls.hours;

    hours.setValue(10.5);
    expect(hours.hasError('max')).toBe(true);
    hours.setValue(7.3);
    expect(hours.hasError('quarter')).toBe(true);
    hours.setValue(7.75);
    expect(hours.valid).toBe(true);
  });

  it('issues only the included lines, then forgets the draft', async () => {
    const { wizard, navigate } = await render();
    wizard.form.controls.client.patchValue({ clientId: 7 });
    await wizard['loadLines']();
    wizard.form.controls.lines.at(0).controls.include.setValue(false);
    wizard['toggle'](0);
    sessionStorage.setItem(DRAFT_KEY, '{}');

    await wizard['issue']();

    expect(api.issue).toHaveBeenCalledWith(
      expect.objectContaining({
        clientId: 7,
        documentType: 'FACTURA',
        currency: 'CLP',
        ufDate: null,
        lines: [expect.objectContaining({ contractorId: 2, hours: 20, rate: 36000 })],
      }),
    );
    expect(sessionStorage.getItem(DRAFT_KEY)).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/invoices', 99]);
    expect(wizard.canLeave()).toBe(true);
  });

  it('restores a draft after a reload, keeping rates typed by hand', async () => {
    sessionStorage.setItem(
      DRAFT_KEY,
      JSON.stringify({
        client: { clientId: 7, periodFrom: '2026-11-01', periodTo: '2026-11-30' },
        document: { documentType: 'BOLETA_HONORARIOS', currency: 'CLP', ufDate: today },
        groups: GROUPS,
        groupsKey: '7|2026-11-01|2026-11-30',
        lines: [
          { include: true, description: 'Texto propio', hours: 8, rate: 30000, rateEdited: true },
          { include: false, description: 'Felipe', hours: 20, rate: 0, rateEdited: false },
        ],
      }),
    );
    const { wizard } = await render();

    expect(wizard.form.controls.document.getRawValue().documentType).toBe('BOLETA_HONORARIOS');
    const lines = wizard.form.controls.lines.getRawValue();
    expect(lines[0]).toEqual({ include: true, description: 'Texto propio', hours: 8, rate: 30000 });
    // Not typed: follows today's UF once it arrives.
    expect(lines[1].rate).toBe(36000);
    expect(wizard.form.controls.lines.at(1).controls.hours.disabled).toBe(true);
    expect(wizard.canLeave()).toBe(false);
    expect(api.billable).not.toHaveBeenCalled();
  });

  it('restores a UF draft with untyped rates still in UF', async () => {
    sessionStorage.setItem(
      DRAFT_KEY,
      JSON.stringify({
        client: { clientId: 7, periodFrom: '2026-11-01', periodTo: '2026-11-30' },
        document: { documentType: 'FACTURA', currency: 'UF', ufDate: today },
        groups: GROUPS,
        groupsKey: '7|2026-11-01|2026-11-30',
        lines: [
          { include: true, description: 'María', hours: 7.5, rate: 0.875, rateEdited: false },
          { include: true, description: 'Felipe', hours: 20, rate: 0.9, rateEdited: false },
        ],
      }),
    );
    const { wizard } = await render();

    // 35.000 CLP at 40.000 per UF, not 35.000 UF.
    expect(wizard.form.controls.lines.getRawValue().map((l) => [l.hours, l.rate])).toEqual([
      [7.5, 0.875],
      [20, 0.9],
    ]);
  });
});
