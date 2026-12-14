import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ReviewStatus, TimesheetStatus } from '../../core/api/status-labels';
import { Cell } from '../timesheets/timesheet.api';

/** One project's part of one contractor's week. */
export interface Approval {
  id: number;
  status: ReviewStatus;
  weekStart: string;
  contractorName: string;
  projectName: string;
  clientName: string;
  hours: number;
  submittedAt: string | null;
}

export interface ApprovalDetail {
  approval: Approval;
  comment: string | null;
  decidedBy: string | null;
  decidedAt: string | null;
  timesheetStatus: TimesheetStatus;
  cells: Cell[];
}

@Injectable({ providedIn: 'root' })
export class ApprovalsApi {
  private readonly http = inject(HttpClient);

  queue(pendingOnly: boolean): Promise<Approval[]> {
    return firstValueFrom(
      this.http.get<Approval[]>('/api/v1/approvals', {
        params: { status: pendingOnly ? 'pending' : 'all' },
      }),
    );
  }

  detail(id: number): Promise<ApprovalDetail> {
    return firstValueFrom(this.http.get<ApprovalDetail>(`/api/v1/approvals/${id}`));
  }

  approve(id: number): Promise<ApprovalDetail> {
    return firstValueFrom(this.http.post<ApprovalDetail>(`/api/v1/approvals/${id}/approve`, null));
  }

  reject(id: number, comment: string): Promise<ApprovalDetail> {
    return firstValueFrom(
      this.http.post<ApprovalDetail>(`/api/v1/approvals/${id}/reject`, { comment }),
    );
  }
}
