import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { problemMessage } from '../../core/api/problem-message';
import { AdminApi, Project } from './admin.api';
import { listState } from './list-state';
import { ProjectDialog, ProjectDialogData } from './project-dialog';

@Component({
  selector: 'app-projects-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, MatTableModule],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.projects">Proyectos</h1>
      <span class="spacer"></span>
      <button mat-flat-button type="button" (click)="edit(null)">
        <mat-icon>add</mat-icon>
        <ng-container i18n="@@project.new">Nuevo proyecto</ng-container>
      </button>
    </header>
    @if (list.loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    }
    @if (list.error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    }
    <div class="table-scroll">
      <table mat-table [dataSource]="list.rows()">
        <caption class="visually-hidden" i18n="@@nav.projects">
          Proyectos
        </caption>
        <ng-container matColumnDef="name">
          <th mat-header-cell *matHeaderCellDef i18n="@@project.name">Nombre</th>
          <td mat-cell *matCellDef="let p">
            {{ p.name }}
            @if (!p.active) {
              <span class="muted" i18n="@@common.inactive">(inactivo)</span>
            }
          </td>
        </ng-container>
        <ng-container matColumnDef="client">
          <th mat-header-cell *matHeaderCellDef i18n="@@project.client">Cliente</th>
          <td mat-cell *matCellDef="let p">{{ p.clientName }}</td>
        </ng-container>
        <ng-container matColumnDef="manager">
          <th mat-header-cell *matHeaderCellDef i18n="@@project.manager">Jefe de proyecto</th>
          <td mat-cell *matCellDef="let p">{{ p.managerName }}</td>
        </ng-container>
        <ng-container matColumnDef="contractors">
          <th mat-header-cell *matHeaderCellDef i18n="@@project.contractors">
            Consultores asignados
          </th>
          <td mat-cell *matCellDef="let p">{{ names(p) }}</td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef>
            <span class="visually-hidden" i18n="@@common.actions">Acciones</span>
          </th>
          <td mat-cell *matCellDef="let p">
            <button
              mat-icon-button
              type="button"
              (click)="edit(p)"
              [attr.aria-label]="editLabel + ' ' + p.name"
            >
              <mat-icon>edit</mat-icon>
            </button>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns"></tr>
      </table>
    </div>
  `,
})
export class ProjectsPage {
  private readonly api = inject(AdminApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly columns = ['name', 'client', 'manager', 'contractors', 'actions'];
  protected readonly editLabel = $localize`:@@common.edit:Editar`;
  protected readonly list = listState(() => this.api.projects());

  protected names(project: Project): string {
    return project.contractors.map((c) => c.name).join(', ');
  }

  /** The dialog's pick lists are loaded on open, so they are never stale. */
  protected async edit(project: Project | null): Promise<void> {
    let data: ProjectDialogData;
    try {
      const [clients, users, contractors] = await Promise.all([
        this.api.clients(),
        this.api.users(),
        this.api.contractors(),
      ]);
      data = {
        project,
        clients: clients.filter((c) => c.active || c.id === project?.clientId),
        managers: users.filter((u) => u.roles.includes('MANAGER') && u.enabled),
        contractors,
      };
    } catch (e) {
      this.snackBar.open(problemMessage(e), undefined, { duration: 6000 });
      return;
    }
    this.dialog
      .open(ProjectDialog, { data, width: '36rem' })
      .afterClosed()
      .subscribe((saved) => saved && this.list.reload());
  }
}
