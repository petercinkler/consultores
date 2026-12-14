import { Routes } from '@angular/router';
import { ComingSoon } from '../placeholder/coming-soon';

const heading = $localize`:@@nav.approvals:Aprobaciones`;

export default [
  {
    path: '',
    title: `${heading} · Consultores`,
    component: ComingSoon,
    data: { heading, phase: 3 },
  },
] satisfies Routes;
