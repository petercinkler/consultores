import { httpResource } from '@angular/common/http';
import { Injectable } from '@angular/core';

export type UfSource = 'CMF' | 'MINDICADOR' | 'DEMO';

/** GET /api/v1/indicators: figures in force today (Chilean calendar). Rates are percents. */
export interface Indicators {
  date: string;
  uf: { value: number; source: UfSource } | null;
  iva: number;
  retencionHonorarios: number;
}

@Injectable({ providedIn: 'root' })
export class IndicatorsService {
  readonly today = httpResource<Indicators>(() => '/api/v1/indicators');
}
