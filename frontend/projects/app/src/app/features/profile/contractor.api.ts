import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { DocumentType, RateCurrency } from '../../core/api/document-type';

/** A contractor's billing profile, as both the contractor and the admin see it. */
export interface Contractor {
  id: number;
  userId: number;
  email: string;
  displayName: string;
  enabled: boolean;
  rut: string;
  documentType: DocumentType;
  rateCurrency: RateCurrency;
  hourlyRate: number;
  version: number;
}

@Injectable({ providedIn: 'root' })
export class MyProfileApi {
  private readonly http = inject(HttpClient);

  get(): Promise<Contractor> {
    return firstValueFrom(this.http.get<Contractor>('/api/v1/me/contractor'));
  }

  update(rut: string, documentType: DocumentType, version: number): Promise<Contractor> {
    return firstValueFrom(
      this.http.put<Contractor>('/api/v1/me/contractor', { rut, documentType, version }),
    );
  }
}
