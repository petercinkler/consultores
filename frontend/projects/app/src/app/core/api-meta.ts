import { httpResource } from '@angular/common/http';
import { Injectable } from '@angular/core';

export interface ApiMeta {
  name: string;
  version: string;
  environment: string;
  /** True when the API runs with seeded demo accounts. */
  demo: boolean;
  locales: string[];
  currency: string;
}

/** Public metadata from the back end; doubles as a connectivity check for the footer. */
@Injectable({ providedIn: 'root' })
export class ApiMetaService {
  readonly meta = httpResource<ApiMeta>(() => '/api/v1/meta');
}
