import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { ClpPipe } from 'ngx-chile';
import { Role } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth-store';
import { roleLabel } from '../../core/auth/role-label';
import { documentTypeLabel } from '../../core/api/document-type';
import { StatusChip } from '../../shared/status-chip';
import { DashboardFigures } from './dashboard.api';
import { IndicatorsCard } from './indicators-card';

type CardKey = 'timesheets' | 'documents' | 'approvals' | 'invoices';

interface DashboardCard {
  key: CardKey;
  icon: string;
  title: string;
  body: string;
  link: string;
  roles: readonly Role[];
}

/** Role-specific landing page. Each card shows its live figure, or its description while loading. */
const CARDS: readonly DashboardCard[] = [
  {
    key: 'timesheets',
    icon: 'schedule',
    title: $localize`:@@dashboard.card.timesheets.title:Mis horas`,
    body: $localize`:@@dashboard.card.timesheets.body:Registra las horas de la semana y envíalas a aprobación.`,
    link: '/timesheets',
    roles: ['CONTRACTOR'],
  },
  {
    key: 'documents',
    icon: 'description',
    title: $localize`:@@dashboard.card.documents.title:Mis documentos`,
    body: $localize`:@@dashboard.card.documents.body:Revisa las facturas y boletas emitidas a tu nombre.`,
    link: '/documents',
    roles: ['CONTRACTOR'],
  },
  {
    key: 'approvals',
    icon: 'task_alt',
    title: $localize`:@@dashboard.card.approvals.title:Aprobaciones`,
    body: $localize`:@@dashboard.card.approvals.body:Semanas enviadas por los consultores de tus proyectos.`,
    link: '/approvals',
    roles: ['MANAGER'],
  },
  {
    key: 'invoices',
    icon: 'receipt_long',
    title: $localize`:@@dashboard.card.invoices.title:Facturas`,
    body: $localize`:@@dashboard.card.invoices.body:Emite facturas o boletas de honorarios a partir de horas aprobadas.`,
    link: '/invoices',
    roles: ['MANAGER', 'ADMIN'],
  },
];

@Component({
  selector: 'app-dashboard',
  imports: [
    MatCardModule,
    MatButtonModule,
    MatIconModule,
    RouterLink,
    IndicatorsCard,
    StatusChip,
    ClpPipe,
    DecimalPipe,
    DatePipe,
  ],
  template: `
    <h1 i18n="@@dashboard.greeting">Hola, {{ firstName() }}</h1>
    <p class="role">{{ roleText() }}</p>

    <ul class="cards">
      <li><app-indicators-card /></li>
      @for (card of cards(); track card.link) {
        <li>
          <mat-card appearance="outlined">
            <mat-card-header>
              <mat-icon mat-card-avatar aria-hidden="true">{{ card.icon }}</mat-icon>
              <mat-card-title>
                <h2>{{ card.title }}</h2>
              </mat-card-title>
            </mat-card-header>
            <mat-card-content aria-live="polite">
              @let f = figures.hasValue() ? figures.value() : null;
              @switch (card.key) {
                @case ('timesheets') {
                  @if (f?.contractor; as c) {
                    <p class="figure">
                      <span i18n="@@dashboard.week.hours">
                        {{ c.hoursThisWeek | number: '1.0-2' }} h esta semana
                      </span>
                      @if (c.weekStatus) {
                        <app-status-chip [status]="c.weekStatus" />
                      }
                    </p>
                    <p>
                      @switch (c.weeksAwaitingApproval) {
                        @case (0) {
                          <span i18n="@@dashboard.week.awaiting.none"
                            >Ninguna semana esperando aprobación.</span
                          >
                        }
                        @case (1) {
                          <span i18n="@@dashboard.week.awaiting.one"
                            >1 semana esperando aprobación.</span
                          >
                        }
                        @default {
                          <span i18n="@@dashboard.week.awaiting.many">
                            {{ c.weeksAwaitingApproval }} semanas esperando aprobación.
                          </span>
                        }
                      }
                    </p>
                  } @else {
                    <p>{{ card.body }}</p>
                  }
                }
                @case ('documents') {
                  @if (f?.contractor?.lastDocument; as d) {
                    <p class="figure">
                      <span i18n="@@dashboard.documents.title"
                        >{{ typeLabel(d.documentType) }} N.º {{ d.number }}</span
                      >
                      <app-status-chip [status]="d.status" />
                    </p>
                    <p i18n="@@dashboard.documents.last">
                      Tus horas: {{ d.amountClp | clp }} · emitida el
                      {{ d.issueDate | date: 'longDate' }}
                    </p>
                  } @else if (f?.contractor) {
                    <p i18n="@@dashboard.documents.none">Aún no hay documentos con tus horas.</p>
                  } @else {
                    <p>{{ card.body }}</p>
                  }
                }
                @case ('approvals') {
                  @if (f?.invoicing?.weeksToApprove; as n) {
                    <p class="figure">
                      @if (n === 1) {
                        <span i18n="@@dashboard.approvals.one">1 semana por aprobar</span>
                      } @else {
                        <span i18n="@@dashboard.approvals.many">{{ n }} semanas por aprobar</span>
                      }
                    </p>
                  } @else if (f?.invoicing?.weeksToApprove === 0) {
                    <p class="figure" i18n="@@dashboard.approvals.none">Nada por aprobar</p>
                  }
                  <p>{{ card.body }}</p>
                }
                @case ('invoices') {
                  @if (f?.invoicing; as inv) {
                    @if (inv.unbilledHours > 0) {
                      <p class="figure" i18n="@@dashboard.unbilled.hours">
                        {{ inv.unbilledHours | number: '1.0-2' }} h aprobadas sin facturar
                      </p>
                      @if (inv.unbilledClp !== null) {
                        <p>
                          <span i18n="@@dashboard.unbilled.clp"
                            >Unos {{ inv.unbilledClp | clp }} a las tarifas actuales</span
                          >
                          @if (inv.ufDate) {
                            <span i18n="@@dashboard.unbilled.uf">
                              (UF del {{ inv.ufDate | date: 'shortDate' }})</span
                            >
                          }
                        </p>
                      }
                    } @else {
                      <p class="figure" i18n="@@dashboard.unbilled.none">
                        Todas las horas aprobadas están facturadas
                      </p>
                    }
                  } @else {
                    <p>{{ card.body }}</p>
                  }
                }
              }
            </mat-card-content>
            <mat-card-actions>
              <a mat-button [routerLink]="card.link">
                <span i18n="@@dashboard.card.open">Abrir</span>
                <span class="cdk-visually-hidden">{{ card.title }}</span>
              </a>
            </mat-card-actions>
          </mat-card>
        </li>
      }
    </ul>
  `,
  styles: `
    h1 {
      margin: 0;
      font: var(--mat-sys-headline-medium);
    }
    .role {
      margin: 0.25rem 0 1.5rem;
      color: var(--mat-sys-on-surface-variant);
    }
    .cards {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(16rem, 1fr));
      gap: 1rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    mat-card {
      height: 100%;
    }
    .figure {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem;
      font: var(--mat-sys-title-large);
      color: var(--mat-sys-on-surface);
    }
    h2 {
      margin: 0;
      font: var(--mat-sys-title-medium);
    }
    [mat-card-avatar] {
      display: grid;
      place-items: center;
      background: var(--mat-sys-secondary-container);
      color: var(--mat-sys-on-secondary-container);
    }
  `,
})
export class Dashboard {
  private readonly auth = inject(AuthStore);
  protected readonly firstName = computed(() => this.auth.user()?.displayName.split(' ')[0] ?? '');
  protected readonly roleText = computed(() => this.auth.roles().map(roleLabel).join(', '));
  protected readonly figures = httpResource<DashboardFigures>(() => '/api/v1/dashboard');
  protected readonly typeLabel = documentTypeLabel;
  protected readonly cards = computed(() =>
    CARDS.filter((card) => this.auth.hasAnyRole(card.roles)),
  );
}
