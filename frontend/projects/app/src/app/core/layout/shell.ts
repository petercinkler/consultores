import { BreakpointObserver, Breakpoints } from '@angular/cdk/layout';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { ApiMetaService } from '../api-meta';
import { AuthStore } from '../auth/auth-store';
import { roleLabel } from '../auth/role-label';
import { LanguageMenu } from './language-menu';
import { NAV_ITEMS } from './nav-items';

/** Layout for signed-in pages: toolbar, role-filtered side menu, content and footer. */
@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatToolbarModule,
    MatSidenavModule,
    MatListModule,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatDividerModule,
    LanguageMenu,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly auth = inject(AuthStore);
  protected readonly apiMeta = inject(ApiMetaService).meta;
  protected readonly year = new Date().getFullYear();

  protected readonly isHandset = toSignal(
    inject(BreakpointObserver)
      .observe([Breakpoints.XSmall, Breakpoints.Small])
      .pipe(map((state) => state.matches)),
    { initialValue: false },
  );
  /** Only used on small screens, where the menu is an overlay. */
  protected readonly menuOpen = signal(false);

  protected readonly items = computed(() =>
    NAV_ITEMS.filter((item) => this.auth.hasAnyRole(item.roles)),
  );
  protected readonly mainItems = computed(() => this.items().filter((item) => !item.admin));
  protected readonly adminItems = computed(() => this.items().filter((item) => item.admin));
  protected readonly roleText = computed(() => this.auth.roles().map(roleLabel).join(', '));

  protected closeMenuOnHandset(): void {
    if (this.isHandset()) {
      this.menuOpen.set(false);
    }
  }

  protected logout(): void {
    void this.auth.logout();
  }
}
