import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guards';
import { ComingSoon } from './features/placeholder/coming-soon';

const title = (page: string) => `${page} · Consultores`;
const documents = $localize`:@@nav.documents:Mis documentos`;
const profile = $localize`:@@nav.profile:Mi perfil`;

/**
 * Every feature area is lazy and sits behind a CanMatch role guard: a contractor's browser never
 * downloads the invoicing or admin code. Keep in step with core/layout/nav-items.ts.
 */
export const routes: Routes = [
  {
    path: 'login',
    canMatch: [guestGuard],
    title: title($localize`:@@route.login.title:Iniciar sesión`),
    loadComponent: () => import('./features/login/login').then((m) => m.Login),
  },
  {
    path: '',
    loadComponent: () => import('./core/layout/shell').then((m) => m.Shell),
    canMatch: [authGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: title($localize`:@@route.home.title:Inicio`),
        loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'timesheets',
        canMatch: [roleGuard('CONTRACTOR')],
        loadChildren: () => import('./features/timesheets/timesheets.routes'),
      },
      {
        path: 'documents',
        canMatch: [roleGuard('CONTRACTOR')],
        title: title(documents),
        component: ComingSoon,
        data: { heading: documents, phase: 4 },
      },
      {
        path: 'profile',
        canMatch: [roleGuard('CONTRACTOR')],
        title: title(profile),
        loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
      },
      {
        path: 'approvals',
        canMatch: [roleGuard('MANAGER')],
        loadChildren: () => import('./features/approvals/approvals.routes'),
      },
      {
        path: 'invoices',
        canMatch: [roleGuard('MANAGER', 'ADMIN')],
        loadChildren: () => import('./features/invoices/invoices.routes'),
      },
      {
        path: 'admin',
        canMatch: [roleGuard('ADMIN')],
        loadChildren: () => import('./features/admin/admin.routes'),
      },
      {
        path: 'forbidden',
        title: title($localize`:@@route.forbidden.title:Sin acceso`),
        loadComponent: () => import('./features/forbidden/forbidden').then((m) => m.Forbidden),
      },
      {
        path: '**',
        title: title($localize`:@@route.notFound.title:Página no encontrada`),
        loadComponent: () => import('./features/not-found/not-found').then((m) => m.NotFound),
      },
    ],
  },
];
