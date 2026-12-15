import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { DocumentType, RateCurrency } from '../../core/api/document-type';

import { InvoiceStatus, SiiStatus } from '../../core/api/status-labels';

export type { InvoiceStatus, SiiStatus };

export interface ClientOption {
  id: number;
  rut: string;
  razonSocial: string;
  active: boolean;
}

/** Approved, not yet invoiced hours of one contractor on one project: one candidate line. */
export interface BillableGroup {
  projectId: number;
  projectName: string;
  contractorId: number;
  contractorName: string;
  hours: number;
  entries: number;
  firstDate: string;
  lastDate: string;
  /** The contractor's agreed rate, in `rateCurrency`. */
  rate: number;
  rateCurrency: RateCurrency;
}

export interface OverlappingInvoice {
  id: number;
  number: number;
  periodFrom: string;
  periodTo: string;
  status: InvoiceStatus;
}

export interface DraftLine {
  projectId: number;
  contractorId: number;
  description: string;
  hours: number;
  /** Per hour, in the invoice currency. */
  rate: number;
}

export interface Draft {
  clientId: number;
  periodFrom: string;
  periodTo: string;
  documentType: DocumentType;
  currency: RateCurrency;
  ufDate: string | null;
  lines: DraftLine[];
}

interface Totals {
  documentType: DocumentType;
  currency: RateCurrency;
  ufDate: string | null;
  ufValue: number | null;
  taxPercent: number;
  /** In the invoice currency. */
  subtotal: number;
  subtotalClp: number;
  iva: number;
  retencion: number;
  total: number;
  payable: number;
}

export interface Preview extends Totals {
  issueDate: string;
  lines: (DraftLine & { amount: number; amountClp: number })[];
}

export interface InvoiceSummary {
  id: number;
  number: number;
  clientId: number;
  clientName: string;
  clientRut: string;
  periodFrom: string;
  periodTo: string;
  documentType: DocumentType;
  currency: RateCurrency;
  issueDate: string;
  total: number;
  payable: number;
  status: InvoiceStatus;
  siiStatus: SiiStatus;
}

export interface InvoiceLineView {
  projectId: number;
  projectName: string;
  contractorId: number;
  contractorName: string;
  description: string;
  hours: number;
  rate: number;
  amount: number;
  amountClp: number;
}

export interface InvoiceDetail extends Totals {
  id: number;
  number: number;
  client: {
    id: number;
    rut: string;
    razonSocial: string;
    giro: string | null;
    direccion: string | null;
    comuna: string | null;
  };
  periodFrom: string;
  periodTo: string;
  issueDate: string;
  lines: InvoiceLineView[];
  status: InvoiceStatus;
  issuedBy: string;
  issuedAt: string;
  paidOn: string | null;
  voidedAt: string | null;
  voidReason: string | null;
  sii: {
    status: SiiStatus;
    folio: number;
    trackId: string;
    sentAt: string;
    answeredAt: string | null;
    message: string | null;
    /** Always true: no real document is sent to SII. */
    simulated: boolean;
  };
  version: number;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface InvoiceFilter {
  clientId?: number | null;
  status?: InvoiceStatus | null;
  from?: string | null;
  to?: string | null;
  page: number;
  size: number;
}

/** A contractor's view of an invoice: only their own hours and amount. */
export interface ContractorDocument {
  id: number;
  number: number;
  clientName: string;
  clientRut: string;
  documentType: DocumentType;
  currency: RateCurrency;
  issueDate: string;
  periodFrom: string;
  periodTo: string;
  status: InvoiceStatus;
  siiStatus: SiiStatus;
  hours: number;
  amountClp: number;
  projects: string[];
}

@Injectable({ providedIn: 'root' })
export class InvoicesApi {
  private readonly http = inject(HttpClient);

  list(filter: InvoiceFilter): Promise<Page<InvoiceSummary>> {
    const params: Record<string, string | number> = { page: filter.page, size: filter.size };
    if (filter.clientId) params['clientId'] = filter.clientId;
    if (filter.status) params['status'] = filter.status;
    if (filter.from) params['from'] = filter.from;
    if (filter.to) params['to'] = filter.to;
    return firstValueFrom(this.http.get<Page<InvoiceSummary>>('/api/v1/invoices', { params }));
  }

  /** The invoice as a PDF in the given language, with the file name the server suggests. */
  async pdf(id: number, lang: 'es' | 'en'): Promise<{ blob: Blob; filename: string }> {
    const response = await firstValueFrom(
      this.http.get(`/api/v1/invoices/${id}/pdf`, {
        params: { lang },
        responseType: 'blob',
        observe: 'response',
      }),
    );
    const disposition = response.headers.get('Content-Disposition') ?? '';
    const filename = /filename="?([^";]+)"?/.exec(disposition)?.[1] ?? `${id}.pdf`;
    return { blob: response.body!, filename };
  }

  detail(id: number): Promise<InvoiceDetail> {
    return firstValueFrom(this.http.get<InvoiceDetail>(`/api/v1/invoices/${id}`));
  }

  clients(): Promise<ClientOption[]> {
    return firstValueFrom(this.http.get<ClientOption[]>('/api/v1/invoices/clients'));
  }

  billable(clientId: number, from: string, to: string): Promise<BillableGroup[]> {
    return firstValueFrom(
      this.http.get<BillableGroup[]>('/api/v1/invoices/billable', {
        params: { clientId, from, to },
      }),
    );
  }

  overlapping(clientId: number, from: string, to: string): Promise<OverlappingInvoice[]> {
    return firstValueFrom(
      this.http.get<OverlappingInvoice[]>('/api/v1/invoices/overlapping', {
        params: { clientId, from, to },
      }),
    );
  }

  preview(draft: Draft): Promise<Preview> {
    return firstValueFrom(this.http.post<Preview>('/api/v1/invoices/preview', draft));
  }

  issue(draft: Draft): Promise<InvoiceDetail> {
    return firstValueFrom(this.http.post<InvoiceDetail>('/api/v1/invoices', draft));
  }

  pay(id: number, version: number, paidOn: string): Promise<InvoiceDetail> {
    return firstValueFrom(
      this.http.post<InvoiceDetail>(`/api/v1/invoices/${id}/pay`, { version, paidOn }),
    );
  }

  void(id: number, version: number, reason: string): Promise<InvoiceDetail> {
    return firstValueFrom(
      this.http.post<InvoiceDetail>(`/api/v1/invoices/${id}/void`, { version, reason }),
    );
  }

  myDocuments(): Promise<ContractorDocument[]> {
    return firstValueFrom(this.http.get<ContractorDocument[]>('/api/v1/me/documents'));
  }
}
