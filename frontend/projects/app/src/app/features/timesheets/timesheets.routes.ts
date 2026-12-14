import { Routes } from '@angular/router';

const title = (page: string) => `${page} · Consultores`;

export default [
  {
    path: '',
    title: title($localize`:@@nav.timesheets:Mis horas`),
    loadComponent: () => import('./timesheet-list').then((m) => m.TimesheetList),
  },
  {
    path: ':week',
    title: title($localize`:@@week.heading:Semana`),
    loadComponent: () => import('./timesheet-week').then((m) => m.TimesheetWeek),
  },
] satisfies Routes;
