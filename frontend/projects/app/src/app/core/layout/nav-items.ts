import { Role } from '../auth/auth.models';

export interface NavItem {
  path: string;
  label: string;
  icon: string;
  roles: readonly Role[];
  /** Grouped under the "Administración" heading. */
  admin?: boolean;
}

const ALL: readonly Role[] = ['ADMIN', 'MANAGER', 'CONTRACTOR'];

/** Side menu, filtered by role. Keep in step with the roleGuard() calls in app.routes.ts. */
export const NAV_ITEMS: readonly NavItem[] = [
  { path: '/', label: $localize`:@@nav.home:Inicio`, icon: 'home', roles: ALL },
  {
    path: '/timesheets',
    label: $localize`:@@nav.timesheets:Mis horas`,
    icon: 'schedule',
    roles: ['CONTRACTOR'],
  },
  {
    path: '/documents',
    label: $localize`:@@nav.documents:Mis documentos`,
    icon: 'description',
    roles: ['CONTRACTOR'],
  },
  {
    path: '/approvals',
    label: $localize`:@@nav.approvals:Aprobaciones`,
    icon: 'task_alt',
    roles: ['MANAGER'],
  },
  {
    path: '/invoices',
    label: $localize`:@@nav.invoices:Facturas`,
    icon: 'receipt_long',
    roles: ['MANAGER', 'ADMIN'],
  },
  {
    path: '/admin/clients',
    label: $localize`:@@nav.clients:Clientes`,
    icon: 'business',
    roles: ['ADMIN'],
    admin: true,
  },
  {
    path: '/admin/contractors',
    label: $localize`:@@nav.contractors:Consultores`,
    icon: 'badge',
    roles: ['ADMIN'],
    admin: true,
  },
  {
    path: '/admin/projects',
    label: $localize`:@@nav.projects:Proyectos`,
    icon: 'folder',
    roles: ['ADMIN'],
    admin: true,
  },
  {
    path: '/admin/tax',
    label: $localize`:@@nav.tax:Impuestos y UF`,
    icon: 'percent',
    roles: ['ADMIN'],
    admin: true,
  },
];
