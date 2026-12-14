import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { Role } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth-store';
import { roleLabel } from '../../core/auth/role-label';

interface DashboardCard {
  icon: string;
  title: string;
  body: string;
  link: string;
  roles: readonly Role[];
}

/** Role-specific landing page. Cards gain live figures as their features ship (phases 3–4). */
const CARDS: readonly DashboardCard[] = [
  {
    icon: 'schedule',
    title: $localize`:@@dashboard.card.timesheets.title:Mis horas`,
    body: $localize`:@@dashboard.card.timesheets.body:Registra las horas de la semana y envíalas a aprobación.`,
    link: '/timesheets',
    roles: ['CONTRACTOR'],
  },
  {
    icon: 'description',
    title: $localize`:@@dashboard.card.documents.title:Mis documentos`,
    body: $localize`:@@dashboard.card.documents.body:Revisa las facturas y boletas emitidas a tu nombre.`,
    link: '/documents',
    roles: ['CONTRACTOR'],
  },
  {
    icon: 'task_alt',
    title: $localize`:@@dashboard.card.approvals.title:Aprobaciones`,
    body: $localize`:@@dashboard.card.approvals.body:Semanas enviadas por los consultores de tus proyectos.`,
    link: '/approvals',
    roles: ['MANAGER'],
  },
  {
    icon: 'receipt_long',
    title: $localize`:@@dashboard.card.invoices.title:Facturas`,
    body: $localize`:@@dashboard.card.invoices.body:Emite facturas o boletas de honorarios a partir de horas aprobadas.`,
    link: '/invoices',
    roles: ['MANAGER', 'ADMIN'],
  },
  {
    icon: 'percent',
    title: $localize`:@@dashboard.card.tax.title:Impuestos y UF`,
    body: $localize`:@@dashboard.card.tax.body:Tasas de IVA y retención vigentes, y valores de la UF.`,
    link: '/admin/tax',
    roles: ['ADMIN'],
  },
];

@Component({
  selector: 'app-dashboard',
  imports: [MatCardModule, MatButtonModule, MatIconModule, RouterLink],
  template: `
    <h1 i18n="@@dashboard.greeting">Hola, {{ firstName() }}</h1>
    <p class="role">{{ roleText() }}</p>

    <ul class="cards">
      @for (card of cards(); track card.link) {
        <li>
          <mat-card appearance="outlined">
            <mat-card-header>
              <mat-icon mat-card-avatar aria-hidden="true">{{ card.icon }}</mat-icon>
              <mat-card-title>
                <h2>{{ card.title }}</h2>
              </mat-card-title>
            </mat-card-header>
            <mat-card-content>
              <p>{{ card.body }}</p>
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
  protected readonly cards = computed(() =>
    CARDS.filter((card) => this.auth.hasAnyRole(card.roles)),
  );
}
