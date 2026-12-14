import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { applyServerErrors } from '../../core/api/form-errors';
import { Contractor } from '../profile/contractor.api';
import { AdminApi, Client, Project, UserSummary } from './admin.api';

export interface ProjectDialogData {
  project: Project | null;
  clients: Client[];
  managers: UserSummary[];
  contractors: Contractor[];
}

/** Create or edit a project: client, manager (who approves its hours) and assigned contractors. */
@Component({
  selector: 'app-project-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>
      @if (data.project) {
        <ng-container i18n="@@project.edit">Editar proyecto</ng-container>
      } @else {
        <ng-container i18n="@@project.new">Nuevo proyecto</ng-container>
      }
    </h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content class="fields">
        <mat-form-field appearance="outline">
          <mat-label i18n="@@project.name">Nombre</mat-label>
          <input matInput formControlName="name" maxlength="150" />
          <mat-error i18n="@@common.required">Este campo es obligatorio.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@project.client">Cliente</mat-label>
          <mat-select formControlName="clientId">
            @for (c of data.clients; track c.id) {
              <mat-option [value]="c.id">{{ c.razonSocial }}</mat-option>
            }
          </mat-select>
          <mat-error i18n="@@common.required">Este campo es obligatorio.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@project.manager">Jefe de proyecto</mat-label>
          <mat-select formControlName="managerId">
            @for (m of data.managers; track m.id) {
              <mat-option [value]="m.id">{{ m.displayName }}</mat-option>
            }
          </mat-select>
          <mat-hint i18n="@@project.managerHint">Aprueba las horas de este proyecto</mat-hint>
          <mat-error i18n="@@common.required">Este campo es obligatorio.</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label i18n="@@project.contractors">Consultores asignados</mat-label>
          <mat-select formControlName="contractorIds" multiple>
            @for (c of data.contractors; track c.id) {
              <mat-option [value]="c.id">{{ c.displayName }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-checkbox formControlName="active" i18n="@@project.active"
          >Activo (acepta horas)</mat-checkbox
        >
        @if (error(); as error) {
          <p class="error-text" role="alert">{{ error }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close i18n="@@common.cancel">Cancelar</button>
        <button mat-flat-button type="submit" [disabled]="saving()" i18n="@@common.save">
          Guardar
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .fields {
      display: grid;
      gap: 0.25rem;
    }
  `,
})
export class ProjectDialog {
  private readonly api = inject(AdminApi);
  private readonly ref = inject<MatDialogRef<ProjectDialog, Project>>(MatDialogRef);
  protected readonly data = inject<ProjectDialogData>(MAT_DIALOG_DATA);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly p = this.data.project;
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: [this.p?.name ?? '', [Validators.required, Validators.maxLength(150)]],
    clientId: [this.p?.clientId ?? (null as unknown as number), Validators.required],
    managerId: [this.p?.managerId ?? (null as unknown as number), Validators.required],
    contractorIds: [this.p?.contractors.map((c) => c.id) ?? ([] as number[])],
    active: [this.p?.active ?? true],
  });

  protected async save(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    try {
      const saved = await this.api.saveProject(this.p?.id ?? null, {
        ...this.form.getRawValue(),
        version: this.p?.version,
      });
      this.ref.close(saved);
    } catch (e) {
      this.error.set(applyServerErrors(this.form, e));
    } finally {
      this.saving.set(false);
    }
  }
}
