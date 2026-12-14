import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ReviewStatus, TimesheetStatus } from '../../core/api/status-labels';

export interface ProjectRow {
  id: number;
  name: string;
  clientName: string;
}

export interface Cell {
  projectId: number;
  date: string;
  hours: number;
}

export interface Review {
  id: number;
  projectId: number;
  projectName: string;
  status: ReviewStatus;
  comment: string | null;
  decidedBy: string | null;
  decidedAt: string | null;
}

/** GET /api/v1/timesheets/{weekStart}. `id` and `version` are null until the week is first saved. */
export interface Week {
  weekStart: string;
  id: number | null;
  status: TimesheetStatus;
  editable: boolean;
  version: number | null;
  submittedAt: string | null;
  projects: ProjectRow[];
  cells: Cell[];
  reviews: Review[];
}

export interface WeekSummary {
  weekStart: string;
  status: TimesheetStatus;
  totalHours: number;
}

@Injectable({ providedIn: 'root' })
export class TimesheetApi {
  private readonly http = inject(HttpClient);

  history(): Promise<WeekSummary[]> {
    return firstValueFrom(this.http.get<WeekSummary[]>('/api/v1/timesheets'));
  }

  week(weekStart: string): Promise<Week> {
    return firstValueFrom(this.http.get<Week>(`/api/v1/timesheets/${weekStart}`));
  }

  save(weekStart: string, cells: Cell[], version: number | null): Promise<Week> {
    return firstValueFrom(
      this.http.put<Week>(`/api/v1/timesheets/${weekStart}`, { cells, version }),
    );
  }

  submit(weekStart: string, version: number | null): Promise<Week> {
    return firstValueFrom(
      this.http.post<Week>(`/api/v1/timesheets/${weekStart}/submit`, { version }),
    );
  }
}
