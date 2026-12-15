import { DocumentType } from '../../core/api/document-type';
import { InvoiceStatus, SiiStatus, TimesheetStatus } from '../../core/api/status-labels';

/** GET /api/v1/dashboard: only the blocks the user's roles call for are set. */
export interface DashboardFigures {
  today: string;
  contractor: ContractorFigures | null;
  invoicing: InvoicingFigures | null;
}

export interface ContractorFigures {
  weekStart: string;
  hoursThisWeek: number;
  /** Null until this week's timesheet exists. */
  weekStatus: TimesheetStatus | null;
  weeksAwaitingApproval: number;
  lastDocument: {
    id: number;
    number: number;
    documentType: DocumentType;
    issueDate: string;
    status: InvoiceStatus;
    siiStatus: SiiStatus;
    /** The contractor's own lines only. */
    amountClp: number;
  } | null;
}

export interface InvoicingFigures {
  /** Null for admins, who don't review weeks. */
  weeksToApprove: number | null;
  unbilledHours: number;
  /** Estimate at current rates; UF rates at the UF of `ufDate`. Null without a UF value. */
  unbilledClp: number | null;
  ufDate: string | null;
}
