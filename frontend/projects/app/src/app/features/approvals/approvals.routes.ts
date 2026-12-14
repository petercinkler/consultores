import { Routes } from '@angular/router';

const title = (page: string) => `${page} · Consultores`;

export default [
  {
    path: '',
    title: title($localize`:@@nav.approvals:Aprobaciones`),
    loadComponent: () => import('./approval-list').then((m) => m.ApprovalList),
  },
  {
    path: ':id',
    title: title($localize`:@@review.heading:Revisión de semana`),
    loadComponent: () => import('./approval-detail').then((m) => m.ApprovalDetail),
  },
] satisfies Routes;
