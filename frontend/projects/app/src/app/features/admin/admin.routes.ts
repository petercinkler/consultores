import { Routes } from '@angular/router';
import { ComingSoon } from '../placeholder/coming-soon';

const page = (path: string, heading: string, phase: number) => ({
  path,
  title: `${heading} · Consultores`,
  component: ComingSoon,
  data: { heading, phase },
});

export default [
  { path: '', pathMatch: 'full', redirectTo: 'clients' },
  page('clients', $localize`:@@nav.clients:Clientes`, 3),
  page('contractors', $localize`:@@nav.contractors:Consultores`, 3),
  page('projects', $localize`:@@nav.projects:Proyectos`, 3),
  page('tax', $localize`:@@nav.tax:Impuestos y UF`, 4),
] satisfies Routes;
