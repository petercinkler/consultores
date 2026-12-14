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
