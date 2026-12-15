import { DatePipe, DecimalPipe, DOCUMENT } from '@angular/common';
import {
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  LOCALE_ID,
  signal,
  untracked,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { ClpPipe, RutPipe, UfPipe } from 'ngx-chile';
import { firstValueFrom } from 'rxjs';
import { documentTypeLabel } from '../../core/api/document-type';
import { problemMessage, problemOf } from '../../core/api/problem-message';
import { displayDate, todayIso } from '../../core/time/week';
import { StatusChip } from '../../shared/status-chip';
import { InvoiceActionData, InvoiceActionDialog } from './invoice-action-dialog';
import { InvoiceTotals } from './invoice-totals';
import { InvoiceDetail as Detail, InvoicesApi } from './invoices.api';
import { SimulatedBadge } from './simulated-badge';

/** How often, and how long, to ask for the simulated SII's verdict while the page is open. */
const SII_POLL_MS = 2000;
const SII_POLL_MAX = 30;

/** One invoice: lines, totals, UF snapshot, the simulated SII's answer, pay and void. */
@Component({
  selector: 'app-invoice-detail',
  imports: [
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    ClpPipe,
    RutPipe,
    UfPipe,
    StatusChip,
    InvoiceTotals,
    SimulatedBadge,
  ],
  template: `
    @if (loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    } @else if (error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
      <a mat-button routerLink="/invoices" i18n="@@wizard.back">← Todas las facturas</a>
    } @else if (detail(); as d) {
      <header class="page-header">
        <h1>
          {{ typeLabel(d.documentType) }}
          <ng-container i18n="@@invoice.number">N.º {{ d.number }}</ng-container>
        </h1>
        <app-status-chip
          [status]="d.status"
          data-testid="invoice-status"
          [attr.data-status]="d.status"
        />
        <span class="spacer"></span>
        <button
          mat-stroked-button
          type="button"
          [disabled]="downloading()"
          (click)="downloadPdf(d)"
          data-testid="pdf"
        >
          <mat-icon>download</mat-icon>
          <ng-container i18n="@@invoice.pdf">Descargar PDF</ng-container>
        </button>
        @if (d.status === 'ISSUED') {
          <button
            mat-stroked-button
            type="button"
            [disabled]="d.sii.status !== 'ACEPTADO' || busy()"
            (click)="act('pay')"
          >
            <mat-icon>paid</mat-icon>
            <ng-container i18n="@@invoice.markPaid">Marcar como pagada</ng-container>
          </button>
          <button
            mat-stroked-button
            type="button"
            [disabled]="busy()"
            (click)="act('void')"
            data-testid="void"
          >
            <mat-icon>block</mat-icon>
            <ng-container i18n="@@invoice.void">Anular</ng-container>
          </button>
        }
      </header>
      @if (actionError(); as e) {
        <p class="error-text" role="alert">{{ e }}</p>
      }

      <div class="columns">
        <section aria-labelledby="client-h">
          <h2 id="client-h" i18n="@@invoices.client">Cliente</h2>
          <p class="client">
            <strong>{{ d.client.razonSocial }}</strong><br />
            RUT {{ d.client.rut | rut }}<br />
            @if (d.client.giro) {
              {{ d.client.giro }}<br />
            }
            @if (address(d); as a) {
              {{ a }}
            }
          </p>
        </section>
        <section aria-labelledby="doc-h">
          <h2 id="doc-h" i18n="@@wizard.step.document">Documento</h2>
          <dl class="facts">
            <dt i18n="@@invoices.col.period">Período</dt>
            <dd>
              {{ displayDate(d.periodFrom) | date: 'd MMM' : 'UTC' }} –
              {{ displayDate(d.periodTo) | date: 'd MMM y' : 'UTC' }}
            </dd>
            <dt i18n="@@wizard.issueDateLabel">Emisión</dt>
            <dd>
              {{ displayDate(d.issueDate) | date: 'longDate' : 'UTC' }}
              <span class="muted">· {{ d.issuedBy }}</span>
            </dd>
            <dt i18n="@@wizard.currency">Moneda de las tarifas</dt>
            <dd>{{ d.currency }}</dd>
            @if (d.paidOn) {
              <dt i18n="@@invoice.paidOn">Fecha de pago</dt>
              <dd>{{ displayDate(d.paidOn) | date: 'longDate' : 'UTC' }}</dd>
            }
            @if (d.voidedAt) {
              <dt i18n="@@invoice.voidedAt">Anulada</dt>
              <dd>{{ d.voidedAt | date: 'medium' }} · {{ d.voidReason }}</dd>
            }
          </dl>
        </section>
        <section aria-labelledby="sii-h" class="sii">
          <h2 id="sii-h">
            <ng-container i18n="@@invoice.sii">SII</ng-container>
            <app-simulated-badge />
          </h2>
          <p aria-live="polite">
            <app-status-chip
              [status]="d.sii.status"
              data-testid="sii-status"
              [attr.data-status]="d.sii.status"
            />
            @if (d.sii.status === 'ENVIADO') {
              <span class="muted" i18n="@@invoice.siiWaiting">esperando respuesta…</span>
            }
          </p>
          <dl class="facts">
            <dt i18n="@@invoice.folio">Folio</dt>
            <dd>{{ d.sii.folio }}</dd>
            <dt i18n="@@invoice.trackId">Track ID</dt>
            <dd>
              <code>{{ d.sii.trackId }}</code>
            </dd>
            @if (d.sii.message) {
              <dt i18n="@@invoice.siiMessage">Respuesta</dt>
              <dd>{{ d.sii.message }}</dd>
            }
          </dl>
          @if (d.sii.status === 'RECHAZADO' && d.status === 'ISSUED') {
            <p class="muted" i18n="@@invoice.rejectedHint">
              Anula esta factura para liberar sus horas y emite una nueva.
            </p>
          }
        </section>
      </div>

      <h2 i18n="@@invoice.lines">Detalle</h2>
      <div class="table-scroll">
        <table class="lines">
          <caption class="visually-hidden" i18n="@@wizard.reviewCaption">
            Líneas de la factura
          </caption>
          <thead>
            <tr>
              <th scope="col" i18n="@@wizard.description">Descripción</th>
              <th scope="col" class="num" i18n="@@timesheets.col.hours">Horas</th>
              <th scope="col" class="num" i18n="@@invoice.rate">Tarifa</th>
              <th scope="col" class="num" i18n="@@wizard.amount">Monto</th>
            </tr>
          </thead>
          <tbody>
            @for (l of d.lines; track $index) {
              <tr>
                <td>
                  {{ l.description }}
                  <div class="muted">{{ l.projectName }} · {{ l.contractorName }}</div>
                </td>
                <td class="num">{{ l.hours | number: '1.0-2' }}</td>
                <td class="num">
                  @if (d.currency === 'UF') {
                    {{ l.rate | uf: 4 }}
                  } @else {
                    {{ l.rate | clp }}
                  }
                </td>
                <td class="num">
                  {{ l.amountClp | clp }}
                  @if (d.currency === 'UF') {
                    <div class="muted">{{ l.amount | uf: 4 }}</div>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-invoice-totals [totals]="d" />

      <p><a mat-button routerLink="/invoices" i18n="@@wizard.back">← Todas las facturas</a></p>
    }
  `,
  styles: `
    .columns {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr));
      gap: 1.5rem;
      margin-bottom: 1.5rem;
    }
    h2 {
      font: var(--mat-sys-title-medium);
      display: flex;
      align-items: center;
      gap: 0.5rem;
    }
    .client {
      margin: 0;
      line-height: 1.6;
    }
    .facts {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: 0.25rem 1rem;
      margin: 0;
    }
    .facts dt {
      color: var(--mat-sys-on-surface-variant);
    }
    .facts dd {
      margin: 0;
    }
    .lines {
      width: 100%;
      border-collapse: collapse;
      margin-bottom: 1rem;
    }
    .lines th,
    .lines td {
      padding: 0.5rem;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      text-align: start;
      vertical-align: top;
    }
    .num {
      text-align: end !important;
      font-variant-numeric: tabular-nums;
      white-space: nowrap;
    }
  `,
})
export class InvoiceDetail {
  private readonly api = inject(InvoicesApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);
  private readonly locale = inject(LOCALE_ID);
  private readonly document = inject(DOCUMENT);
  protected readonly downloading = signal(false);

  /** From the route, through withComponentInputBinding. */
  readonly id = input.required<string>();

  protected readonly typeLabel = documentTypeLabel;
  protected readonly displayDate = displayDate;
  protected readonly detail = signal<Detail | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly busy = signal(false);
  private readonly waitingForSii = computed(() => this.detail()?.sii.status === 'ENVIADO');
  private pollTimer: ReturnType<typeof setTimeout> | undefined;
  private polls = 0;

  constructor() {
    effect(() => {
      const id = Number(this.id());
      untracked(() => void this.load(id));
    });
    effect(() => {
      if (this.waitingForSii()) {
        untracked(() => this.scheduleSiiPoll());
      }
    });
    inject(DestroyRef).onDestroy(() => clearTimeout(this.pollTimer));
  }

  protected async act(kind: 'pay' | 'void'): Promise<void> {
    const d = this.detail();
    if (!d) {
      return;
    }
    const data: InvoiceActionData = {
      kind,
      number: d.number,
      minDate: d.issueDate,
      maxDate: todayIso(),
    };
    const value = await firstValueFrom(
      this.dialog
        .open<InvoiceActionDialog, InvoiceActionData, string>(InvoiceActionDialog, { data })
        .afterClosed(),
    );
    if (!value) {
      return;
    }
    this.busy.set(true);
    this.actionError.set(null);
    try {
      const updated =
        kind === 'pay'
          ? await this.api.pay(d.id, d.version, value)
          : await this.api.void(d.id, d.version, value);
      this.detail.set(updated);
      this.snackBar.open(
        kind === 'pay'
          ? $localize`:@@invoice.paidDone:Factura marcada como pagada.`
          : $localize`:@@invoice.voidDone:Factura anulada. Sus horas se pueden facturar otra vez.`,
        undefined,
        { duration: 4000 },
      );
    } catch (e) {
      this.actionError.set(problemMessage(e));
      if (problemOf(e)?.code === 'conflict.stale') {
        await this.load(d.id);
      }
    } finally {
      this.busy.set(false);
    }
  }

  protected async downloadPdf(d: Detail): Promise<void> {
    this.downloading.set(true);
    this.actionError.set(null);
    try {
      const { blob, filename } = await this.api.pdf(
        d.id,
        this.locale.startsWith('en') ? 'en' : 'es',
      );
      const url = URL.createObjectURL(blob);
      const link = this.document.createElement('a');
      link.href = url;
      link.download = filename;
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 10_000);
    } catch (e) {
      this.actionError.set(problemMessage(e));
    } finally {
      this.downloading.set(false);
    }
  }

  protected address(d: Detail): string {
    return [d.client.direccion, d.client.comuna].filter(Boolean).join(', ');
  }

  private async load(id: number): Promise<void> {
    this.loading.set(this.detail() === null);
    try {
      this.detail.set(await this.api.detail(id));
      this.error.set(null);
    } catch (e) {
      this.error.set(problemMessage(e));
    } finally {
      this.loading.set(false);
    }
  }

  private scheduleSiiPoll(): void {
    clearTimeout(this.pollTimer);
    if (this.polls >= SII_POLL_MAX) {
      return;
    }
    this.pollTimer = setTimeout(async () => {
      this.polls++;
      const d = this.detail();
      if (!d) {
        return;
      }
      try {
        const fresh = await this.api.detail(d.id);
        this.detail.set(fresh);
        if (fresh.sii.status === 'ENVIADO') {
          this.scheduleSiiPoll();
        }
      } catch {
        this.scheduleSiiPoll();
      }
    }, SII_POLL_MS);
  }
}
