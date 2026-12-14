import { Component, computed, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { ApiMetaService } from '../../core/api-meta';
import { problemMessage } from '../../core/api/problem-message';
import { Role } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth-store';
import { roleLabel } from '../../core/auth/role-label';
import { LanguageMenu } from '../../core/layout/language-menu';

interface DemoAccount {
  email: string;
  name: string;
  role: Role;
  note?: string;
}

/** Seeded by backend/src/main/resources/db/demo. Shown only when the API reports demo mode. */
export const DEMO_PASSWORD = 'demo1234';
export const DEMO_ACCOUNTS: readonly DemoAccount[] = [
  { email: 'admin@demo.cl', name: 'Carolina Muñoz', role: 'ADMIN' },
  { email: 'manager@demo.cl', name: 'Rodrigo Soto', role: 'MANAGER' },
  {
    email: 'contractor@demo.cl',
    name: 'María González',
    role: 'CONTRACTOR',
    note: $localize`:@@login.demo.factura:emite facturas`,
  },
  {
    email: 'contractor.boleta@demo.cl',
    name: 'Felipe Rojas',
    role: 'CONTRACTOR',
    note: $localize`:@@login.demo.boleta:emite boletas de honorarios`,
  },
];

/** Only same-app paths: an open redirect through ?returnUrl=https://evil.example is refused. */
export function safeReturnUrl(url: string | undefined): string {
  return url && url.startsWith('/') && !url.startsWith('//') ? url : '/';
}

@Component({
  selector: 'app-login',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    LanguageMenu,
  ],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);
  private readonly apiMeta = inject(ApiMetaService).meta;

  /** Bound from the query string by withComponentInputBinding(). */
  readonly returnUrl = input<string>();
  readonly expired = input<string>();

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly showDemo = computed(
    () => this.apiMeta.hasValue() && this.apiMeta.value().demo,
  );
  protected readonly demoAccounts = DEMO_ACCOUNTS;
  protected readonly roleLabel = roleLabel;

  protected async submit(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { email, password } = this.form.getRawValue();
    this.pending.set(true);
    this.error.set(null);
    try {
      await this.auth.login(email, password);
      await this.router.navigateByUrl(safeReturnUrl(this.returnUrl()));
    } catch (e) {
      this.error.set(problemMessage(e));
    } finally {
      this.pending.set(false);
    }
  }

  protected loginAs(account: DemoAccount): void {
    this.form.setValue({ email: account.email, password: DEMO_PASSWORD });
    void this.submit();
  }
}
