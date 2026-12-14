import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatRadioModule } from '@angular/material/radio';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ClpPipe, NgxChileRut, UfPipe } from 'ngx-chile';
import { DocumentType } from '../../core/api/document-type';
import { applyServerErrors } from '../../core/api/form-errors';
import { problemMessage } from '../../core/api/problem-message';
import { IndicatorsService } from '../../core/api/indicators';
import { AuthStore } from '../../core/auth/auth-store';
import { rutErrorText } from '../../shared/rut-errors';
import { Contractor, MyProfileApi } from './contractor.api';

/** The contractor's own billing data. The hourly rate is agreed with the admin, so it is read only. */
@Component({
  selector: 'app-profile',
  imports: [
    DecimalPipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatProgressBarModule,
    MatRadioModule,
    NgxChileRut,
    ClpPipe,
    UfPipe,
  ],
  templateUrl: './profile.html',
  styles: `
    form {
      display: grid;
      gap: 1rem;
      max-width: 32rem;
    }
    mat-radio-group {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
    }
    fieldset {
      border: 0;
      margin: 0;
      padding: 0;
    }
    legend {
      font: var(--mat-sys-title-small);
      margin-bottom: 0.25rem;
    }
    .facts {
      display: grid;
      grid-template-columns: max-content 1fr;
      gap: 0.25rem 1rem;
      margin: 0 0 1.5rem;
      dt {
        color: var(--mat-sys-on-surface-variant);
      }
      dd {
        margin: 0;
      }
    }
    .note {
      margin: 0;
      font: var(--mat-sys-body-small);
      color: var(--mat-sys-on-surface-variant);
    }
  `,
})
export class Profile {
  private readonly api = inject(MyProfileApi);
  private readonly snackBar = inject(MatSnackBar);
  protected readonly user = inject(AuthStore).user;
  protected readonly indicators = inject(IndicatorsService).today;

  protected readonly rutErrorText = rutErrorText;
  protected readonly profile = signal<Contractor | null>(null);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    rut: ['', Validators.required],
    documentType: ['FACTURA' as DocumentType, Validators.required],
  });

  constructor() {
    this.api
      .get()
      .then((p) => this.show(p))
      .catch((e: unknown) => this.error.set(problemMessage(e)))
      .finally(() => this.loading.set(false));
  }

  protected async save(): Promise<void> {
    const profile = this.profile();
    if (!profile || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    try {
      const { rut, documentType } = this.form.getRawValue();
      this.show(await this.api.update(rut, documentType, profile.version));
      this.snackBar.open($localize`:@@profile.saved:Perfil guardado.`, undefined, {
        duration: 4000,
      });
    } catch (e) {
      const message = applyServerErrors(this.form, e);
      if (message) {
        this.snackBar.open(message, undefined, { duration: 6000 });
      }
    } finally {
      this.saving.set(false);
    }
  }

  private show(profile: Contractor): void {
    this.profile.set(profile);
    this.form.reset({ rut: profile.rut, documentType: profile.documentType });
  }
}
