import { Routes } from '@angular/router';
import { ComingSoon } from '../placeholder/coming-soon';

const heading = $localize`:@@nav.invoices:Facturas`;

export default [
  {
    path: '',
    title: `${heading} · Consultores`,
    component: ComingSoon,
    data: { heading, phase: 4 },
  },
] satisfies Routes;
