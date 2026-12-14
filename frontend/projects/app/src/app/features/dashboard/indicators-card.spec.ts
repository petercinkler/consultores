import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEsCl from '@angular/common/locales/es-CL';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Indicators } from '../../core/api/indicators';
import { IndicatorsCard } from './indicators-card';

describe('IndicatorsCard', () => {
  beforeAll(() => registerLocaleData(localeEsCl));

  async function render(body: Indicators) {
    TestBed.configureTestingModule({
      imports: [IndicatorsCard],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: LOCALE_ID, useValue: 'es-CL' },
      ],
    });
    const fixture = TestBed.createComponent(IndicatorsCard);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/indicators').flush(body);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
  }

  it('shows the UF, the rates in force and what the retention means', async () => {
    const text = await render({
      date: '2026-12-14',
      uf: { value: 41042.13, source: 'CMF' },
      iva: 19,
      retencionHonorarios: 15.25,
    });
    expect(text).toContain('$41.042,13');
    expect(text).toContain('19%');
    expect(text).toContain('15,25%');
    expect(text).toContain('$1.000.000');
    expect(text).toContain('$847.500');
    expect(text).not.toContain('demostración');
  });

  it('flags synthetic demo UF values and missing ones', async () => {
    expect(
      await render({
        date: '2026-12-14',
        uf: { value: 40000, source: 'DEMO' },
        iva: 19,
        retencionHonorarios: 15.25,
      }),
    ).toContain('valor de demostración');
    TestBed.resetTestingModule();
    expect(
      await render({ date: '2030-01-01', uf: null, iva: 19, retencionHonorarios: 17 }),
    ).toContain('sin valor publicado');
  });
});
