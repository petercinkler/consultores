import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { DocumentType, RateCurrency } from '../../core/api/document-type';
import { Role } from '../../core/auth/auth.models';
import { Contractor } from '../profile/contractor.api';

export interface Client {
  id: number;
  rut: string;
  razonSocial: string;
  giro: string | null;
  direccion: string | null;
  comuna: string | null;
  active: boolean;
  version: number;
}

export type ClientInput = Omit<Client, 'id' | 'version'> & { version?: number };

export type TaxKind = 'IVA' | 'RETENCION_HONORARIOS';

export interface TaxRate {
  id: number;
  kind: TaxKind;
  /** Percent, e.g. 15.25. */
  rate: number;
  validFrom: string;
  /** Exclusive; null while in force until further notice. */
  validTo: string | null;
  legalBasis: string | null;
}

export type TaxRateInput = Omit<TaxRate, 'id'>;

export interface UfValue {
  date: string;
  value: number;
  source: 'CMF' | 'MINDICADOR' | 'DEMO';
}

export interface Project {
  id: number;
  clientId: number;
  clientName: string;
  name: string;
  managerId: number;
  managerName: string;
  active: boolean;
  contractors: { id: number; name: string }[];
  version: number;
}

export interface ProjectInput {
  clientId: number;
  name: string;
  managerId: number;
  active: boolean;
  contractorIds: number[];
  version?: number;
}

export interface ContractorCreate {
  email: string;
  displayName: string;
  initialPassword: string;
  rut: string;
  documentType: DocumentType;
  rateCurrency: RateCurrency;
  hourlyRate: number;
}

export interface ContractorUpdate {
  displayName: string;
  enabled: boolean;
  rut: string;
  documentType: DocumentType;
  rateCurrency: RateCurrency;
  hourlyRate: number;
  version: number;
}

export interface UserSummary {
  id: number;
  email: string;
  displayName: string;
  roles: Role[];
  enabled: boolean;
}

/** The admin area's REST calls. Each list reloads after a save, so there is no client cache. */
@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);

  clients(): Promise<Client[]> {
    return this.get('/api/v1/admin/clients');
  }

  saveClient(id: number | null, body: ClientInput): Promise<Client> {
    return this.write('/api/v1/admin/clients', id, body);
  }

  contractors(): Promise<Contractor[]> {
    return this.get('/api/v1/admin/contractors');
  }

  createContractor(body: ContractorCreate): Promise<Contractor> {
    return this.write('/api/v1/admin/contractors', null, body);
  }

  updateContractor(id: number, body: ContractorUpdate): Promise<Contractor> {
    return this.write('/api/v1/admin/contractors', id, body);
  }

  projects(): Promise<Project[]> {
    return this.get('/api/v1/admin/projects');
  }

  saveProject(id: number | null, body: ProjectInput): Promise<Project> {
    return this.write('/api/v1/admin/projects', id, body);
  }

  users(): Promise<UserSummary[]> {
    return this.get('/api/v1/admin/users');
  }

  taxRates(): Promise<TaxRate[]> {
    return this.get('/api/v1/tax-rates');
  }

  createTaxRate(body: TaxRateInput): Promise<TaxRate> {
    return firstValueFrom(this.http.post<TaxRate>('/api/v1/admin/tax-rates', body));
  }

  deleteTaxRate(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/api/v1/admin/tax-rates/${id}`));
  }

  recentUf(): Promise<UfValue[]> {
    return this.get('/api/v1/uf');
  }

  private get<T>(url: string): Promise<T> {
    return firstValueFrom(this.http.get<T>(url));
  }

  private write<T>(url: string, id: number | null, body: unknown): Promise<T> {
    return firstValueFrom(
      id === null ? this.http.post<T>(url, body) : this.http.put<T>(`${url}/${id}`, body),
    );
  }
}
