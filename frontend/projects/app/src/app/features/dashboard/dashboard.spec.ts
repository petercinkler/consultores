import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEsCl from '@angular/common/locales/es-CL';
import { computed, LOCALE_ID, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Role } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth-store';
import { Dashboard } from './dashboard';
import { DashboardFigures } from './dashboard.api';

describe('Dashboard', () => {
  beforeAll(() => registerLocaleData(localeEsCl));

  async function render(roles: Role[], body: DashboardFigures) {
    const user = signal({ displayName: 'Ana Pérez', roles });
    TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'es-CL' },
        {
          provide: AuthStore,
          useValue: {
            user,
            roles: computed(() => user().roles),
            hasAnyRole: (wanted: readonly Role[]) => wanted.some((r) => roles.includes(r)),
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/dashboard').flush(body);
    TestBed.tick();
    http
      .expectOne('/api/v1/indicators')
      .flush({ date: '2026-12-15', uf: null, iva: 19, retencionHonorarios: 15.25 });
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
  }

  it("shows a contractor's week and last document", async () => {
    const text = await render(['CONTRACTOR'], {
      today: '2026-12-15',
      invoicing: null,
      contractor: {
        weekStart: '2026-12-14',
        hoursThisWeek: 12.5,
        weekStatus: 'DRAFT',
        weeksAwaitingApproval: 2,
        lastDocument: {
          id: 4,
          number: 1001,
          documentType: 'FACTURA',
          issueDate: '2026-12-15',
          status: 'PAID',
          siiStatus: 'ACEPTADO',
          amountClp: 262514,
        },
      },
    });
    expect(text).toContain('Hola, Ana');
    expect(text).toContain('12,5 h esta semana');
    expect(text).toContain('Borrador');
    expect(text).toContain('2 semanas esperando aprobación');
    expect(text).toContain('N.º 1001');
    expect(text).toContain('Pagada');
    expect(text).toContain('$262.514');
  });

  it("shows a manager's queue and uninvoiced hours in pesos", async () => {
    const text = await render(['MANAGER'], {
      today: '2026-12-15',
      contractor: null,
      invoicing: {
        weeksToApprove: 1,
        unbilledHours: 86,
        unbilledClp: 3086528,
        ufDate: '2026-12-15',
      },
    });
    expect(text).toContain('1 semana por aprobar');
    expect(text).toContain('86 h aprobadas sin facturar');
    expect(text).toContain('Unos $3.086.528 a las tarifas actuales');
    expect(text).not.toContain('Mis horas');
  });

  it('says when everything is invoiced', async () => {
    const text = await render(['ADMIN'], {
      today: '2026-12-15',
      contractor: null,
      invoicing: { weeksToApprove: null, unbilledHours: 0, unbilledClp: 0, ufDate: null },
    });
    expect(text).toContain('Todas las horas aprobadas están facturadas');
    expect(text).not.toContain('por aprobar');
  });
});
