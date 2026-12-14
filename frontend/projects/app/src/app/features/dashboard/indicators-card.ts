import { CurrencyPipe, DatePipe, PercentPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { ClpPipe } from 'ngx-chile';
import { IndicatorsService } from '../../core/api/indicators';
import { problemMessage } from '../../core/api/problem-message';

/** A sample boleta, to show what the retention means in pesos. */
const SAMPLE_BRUTO = 1_000_000;

@Component({
  selector: 'app-indicators-card',
  imports: [MatCardModule, MatIconModule, CurrencyPipe, PercentPipe, DatePipe, ClpPipe],
  template: `
    <mat-card appearance="outlined" class="indicators">
      <mat-card-header>
        <mat-icon mat-card-avatar aria-hidden="true">monitoring</mat-icon>
        <mat-card-title>
          <h2 i18n="@@indicators.heading">Indicadores de hoy</h2>
        </mat-card-title>
        @if (indicators.hasValue()) {
          <mat-card-subtitle>{{ indicators.value().date | date: 'longDate' }}</mat-card-subtitle>
        }
      </mat-card-header>
      <mat-card-content aria-live="polite">
        @if (indicators.hasValue()) {
          @let ind = indicators.value();
          <dl>
            <div>
              <dt>UF</dt>
              <dd>
                @if (ind.uf) {
                  {{ ind.uf.value | currency: 'CLP' : 'symbol-narrow' : '1.2-2' }}
                  @if (ind.uf.source === 'DEMO') {
                    <span class="badge" i18n="@@indicators.uf.demo">valor de demostración</span>
                  }
                } @else {
                  <span i18n="@@indicators.uf.none">sin valor publicado</span>
                }
              </dd>
            </div>
            <div>
              <dt i18n="@@indicators.iva">IVA (facturas)</dt>
              <dd>{{ ind.iva / 100 | percent: '1.0-2' }}</dd>
            </div>
            <div>
              <dt i18n="@@indicators.retention">Retención boletas de honorarios</dt>
              <dd>{{ ind.retencionHonorarios / 100 | percent: '1.0-2' }}</dd>
            </div>
          </dl>
          <p class="example" i18n="@@indicators.example">
            Ejemplo: una boleta de {{ sampleBruto | clp }} paga un líquido de
            {{ sampleLiquido() | clp }}.
          </p>
        } @else if (indicators.error()) {
          <p role="alert">{{ errorText() }}</p>
        } @else {
          <p i18n="@@indicators.loading">Cargando…</p>
        }
      </mat-card-content>
    </mat-card>
  `,
  styles: `
    h2 {
      margin: 0;
      font: var(--mat-sys-title-medium);
    }
    [mat-card-avatar] {
      display: grid;
      place-items: center;
      background: var(--mat-sys-tertiary-container);
      color: var(--mat-sys-on-tertiary-container);
    }
    dl {
      display: grid;
      gap: 0.5rem;
      margin: 0.5rem 0 0;
    }
    dl > div {
      display: flex;
      justify-content: space-between;
      gap: 1rem;
    }
    dt {
      color: var(--mat-sys-on-surface-variant);
    }
    dd {
      margin: 0;
      font: var(--mat-sys-title-small);
      text-align: right;
    }
    .badge {
      display: block;
      font: var(--mat-sys-label-small);
      color: var(--mat-sys-on-surface-variant);
    }
    .example {
      margin: 1rem 0 0;
      font: var(--mat-sys-body-small);
      color: var(--mat-sys-on-surface-variant);
    }
  `,
})
export class IndicatorsCard {
  protected readonly indicators = inject(IndicatorsService).today;
  protected readonly sampleBruto = SAMPLE_BRUTO;
  protected readonly sampleLiquido = computed(() => {
    const rate = this.indicators.hasValue() ? this.indicators.value().retencionHonorarios : 0;
    return SAMPLE_BRUTO - Math.round((SAMPLE_BRUTO * rate) / 100);
  });
  protected readonly errorText = computed(() => problemMessage(this.indicators.error()));
}
