import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { NavigationEnd, Router } from '@angular/router';
import { filter, map } from 'rxjs';
import { LANGUAGES, LocaleSwitch } from '../locale-switch';

/** Switches between the /es/ and /en/ builds while staying on the same page. */
@Component({
  selector: 'app-language-menu',
  imports: [MatButtonModule, MatIconModule, MatMenuModule],
  template: `
    <button
      mat-button
      [matMenuTriggerFor]="languageMenu"
      i18n-aria-label="@@shell.language.button"
      aria-label="Cambiar idioma"
    >
      <mat-icon aria-hidden="true">language</mat-icon>
      {{ localeSwitch.current.label }}
    </button>
    <mat-menu #languageMenu="matMenu">
      @for (language of languages; track language.locale) {
        <a
          mat-menu-item
          [href]="localeSwitch.hrefFor(language, url())"
          [attr.lang]="language.locale"
          [attr.aria-current]="language.locale === localeSwitch.current.locale ? 'true' : null"
        >
          {{ language.label }}
        </a>
      }
    </mat-menu>
  `,
})
export class LanguageMenu {
  private readonly router = inject(Router);
  protected readonly localeSwitch = inject(LocaleSwitch);
  protected readonly languages = LANGUAGES;
  protected readonly url = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map((e) => e.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );
}
