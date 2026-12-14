import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ApiMetaService } from '../../core/api-meta';
import { AuthStore } from '../../core/auth/auth-store';
import { testUser } from '../../core/auth/test-fixtures';
import { Login, safeReturnUrl } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let login: ReturnType<typeof vi.fn>;
  let navigate: ReturnType<typeof vi.spyOn>;
  const demo = signal(true);

  beforeEach(async () => {
    login = vi.fn().mockResolvedValue(testUser('MANAGER'));
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [
        provideRouter([]),
        { provide: AuthStore, useValue: { login } },
        {
          provide: ApiMetaService,
          useValue: { meta: { hasValue: () => true, value: () => ({ demo: demo() }) } },
        },
      ],
    }).compileComponents();
    navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
  });

  const el = () => fixture.nativeElement as HTMLElement;
  const type = (selector: string, value: string) => {
    const input = el().querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  };
  const submit = async () => {
    el().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  };

  it('shows validation errors instead of calling the API', async () => {
    await submit();
    expect(login).not.toHaveBeenCalled();
    expect(el().querySelectorAll('mat-error').length).toBe(2);
  });

  it('signs in and returns to the requested page', async () => {
    fixture.componentRef.setInput('returnUrl', '/invoices');
    type('input[type=email]', 'manager@demo.cl');
    type('input[type=password]', 'demo1234');
    await submit();

    expect(login).toHaveBeenCalledWith('manager@demo.cl', 'demo1234');
    expect(navigate).toHaveBeenCalledWith('/invoices');
  });

  it('announces a translated error when the credentials are wrong', async () => {
    login.mockRejectedValue(
      new HttpErrorResponse({ status: 401, error: { code: 'auth.invalid-credentials' } }),
    );
    type('input[type=email]', 'manager@demo.cl');
    type('input[type=password]', 'wrong');
    await submit();

    const alert = el().querySelector('[role=alert]');
    expect(alert?.textContent).toContain('Correo o contraseña incorrectos.');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('offers one-click demo accounts in demo mode', async () => {
    const buttons = el().querySelectorAll<HTMLButtonElement>('.demo button');
    expect(buttons.length).toBe(4);
    buttons[1].click();
    await fixture.whenStable();
    expect(login).toHaveBeenCalledWith('manager@demo.cl', 'demo1234');
  });
});

describe('safeReturnUrl', () => {
  it('accepts in-app paths and rejects anything that leaves the app', () => {
    expect(safeReturnUrl('/invoices/new')).toBe('/invoices/new');
    expect(safeReturnUrl(undefined)).toBe('/');
    expect(safeReturnUrl('https://evil.example')).toBe('/');
    expect(safeReturnUrl('//evil.example')).toBe('/');
  });
});
