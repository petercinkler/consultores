import { Routes } from '@angular/router';
import { unsavedInvoiceGuard } from './invoice-wizard';

const title = (page: string) => `${page} · Consultores`;

export default [
  {
    path: '',
    title: title($localize`:@@nav.invoices:Facturas`),
    loadComponent: () => import('./invoice-list').then((m) => m.InvoiceList),
  },
  {
    path: 'new',
    title: title($localize`:@@invoices.new:Nueva factura`),
    canDeactivate: [unsavedInvoiceGuard],
    loadComponent: () => import('./invoice-wizard').then((m) => m.InvoiceWizard),
  },
  {
    path: ':id',
    title: title($localize`:@@invoice.detailTitle:Detalle de factura`),
    loadComponent: () => import('./invoice-detail').then((m) => m.InvoiceDetail),
  },
] satisfies Routes;
