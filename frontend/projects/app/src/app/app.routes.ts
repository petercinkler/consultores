import { Routes } from '@angular/router';

/**
 * Feature areas are lazy loaded. Role guards (CanMatchFn) are added in phase 1,
 * so code for routes a user may not open is never downloaded.
 */
export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: $localize`:@@route.home.title:Inicio · Consultores`,
    loadComponent: () => import('./features/home/home').then((m) => m.Home),
  },
  {
    path: '**',
    title: $localize`:@@route.notFound.title:Página no encontrada · Consultores`,
    loadComponent: () => import('./features/not-found/not-found').then((m) => m.NotFound),
  },
];
