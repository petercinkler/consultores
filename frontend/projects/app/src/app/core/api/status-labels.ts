/** Status names shown in chips, translated once here. */
export type TimesheetStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'REJECTED';
export type ReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export function timesheetStatusLabel(status: TimesheetStatus): string {
  switch (status) {
    case 'DRAFT':
      return $localize`:@@status.draft:Borrador`;
    case 'SUBMITTED':
      return $localize`:@@status.submitted:Enviada`;
    case 'APPROVED':
      return $localize`:@@status.approved:Aprobada`;
    case 'REJECTED':
      return $localize`:@@status.rejected:Rechazada`;
  }
}

export function reviewStatusLabel(status: ReviewStatus): string {
  return status === 'PENDING'
    ? $localize`:@@status.pending:Pendiente`
    : timesheetStatusLabel(status);
}

export type InvoiceStatus = 'ISSUED' | 'PAID' | 'VOID';
export type SiiStatus = 'ENVIADO' | 'ACEPTADO' | 'RECHAZADO';

export function invoiceStatusLabel(status: InvoiceStatus): string {
  switch (status) {
    case 'ISSUED':
      return $localize`:@@status.issued:Emitida`;
    case 'PAID':
      return $localize`:@@status.paid:Pagada`;
    case 'VOID':
      return $localize`:@@status.void:Anulada`;
  }
}

/** The simulated SII's verdict. */
export function siiStatusLabel(status: SiiStatus): string {
  switch (status) {
    case 'ENVIADO':
      return $localize`:@@status.siiSent:Enviada al SII`;
    case 'ACEPTADO':
      return $localize`:@@status.siiAccepted:Aceptada por el SII`;
    case 'RECHAZADO':
      return $localize`:@@status.siiRejected:Rechazada por el SII`;
  }
}
