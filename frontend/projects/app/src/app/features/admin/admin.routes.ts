import { Routes } from '@angular/router';
import { ComingSoon } from '../placeholder/coming-soon';

const title = (page: string) => `${page} · Consultores`;
const tax = $localize`:@@nav.tax:Impuestos y UF`;

export default [
  { path: '', pathMatch: 'full', redirectTo: 'clients' },
  {
    path: 'clients',
    title: title($localize`:@@nav.clients:Clientes`),
    loadComponent: () => import('./clients-page').then((m) => m.ClientsPage),
  },
  {
    path: 'contractors',
    title: title($localize`:@@nav.contractors:Consultores`),
    loadComponent: () => import('./contractors-page').then((m) => m.ContractorsPage),
  },
  {
    path: 'projects',
    title: title($localize`:@@nav.projects:Proyectos`),
    loadComponent: () => import('./projects-page').then((m) => m.ProjectsPage),
  },
  { path: 'tax', title: title(tax), component: ComingSoon, data: { heading: tax, phase: 4 } },
] satisfies Routes;
