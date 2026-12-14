import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ApiMetaService } from '../api-meta';
import { Role, User } from '../auth/auth.models';
import { AuthStore } from '../auth/auth-store';
import { testUser } from '../auth/test-fixtures';
import { Shell } from './shell';

describe('Shell', () => {
  const user = signal<User | null>(null);

  async function render(role: Role): Promise<string[]> {
    user.set(testUser(role));
    const fixture = TestBed.createComponent(Shell);
    await fixture.whenStable();
    return Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('nav a[mat-list-item]'),
    ).map((a) => a.getAttribute('href') ?? '');
  }

  beforeEach(async () => {
    const roles = computed(() => user()?.roles ?? []);
    await TestBed.configureTestingModule({
      imports: [Shell],
      providers: [
        provideRouter([]),
        {
          provide: ApiMetaService,
          useValue: { meta: { hasValue: () => false, error: () => null } },
        },
        {
          provide: AuthStore,
          useValue: {
            user,
            roles,
            hasAnyRole: (wanted: Role[]) => wanted.some((r) => roles().includes(r)),
            logout: vi.fn(),
          },
        },
      ],
    }).compileComponents();
  });

  it('shows a contractor only their own sections', async () => {
    expect(await render('CONTRACTOR')).toEqual(['/', '/timesheets', '/documents']);
  });

  it('shows a manager approvals and invoices', async () => {
    expect(await render('MANAGER')).toEqual(['/', '/approvals', '/invoices']);
  });

  it('shows an admin the administration group', async () => {
    expect(await render('ADMIN')).toEqual([
      '/',
      '/invoices',
      '/admin/clients',
      '/admin/contractors',
      '/admin/projects',
      '/admin/tax',
    ]);
  });
});
