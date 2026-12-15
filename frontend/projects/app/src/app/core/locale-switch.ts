import { DOCUMENT } from '@angular/common';
import { inject, Injectable, LOCALE_ID } from '@angular/core';

export interface AppLanguage {
  /** Angular locale id of the build. */
  locale: string;
  /** URL prefix the build is served under (see angular.json i18n.subPath). */
  subPath: string;
  /** Name of the language written in that language. */
  label: string;
}

export const LANGUAGES: readonly AppLanguage[] = [
  { locale: 'es-CL', subPath: 'es', label: 'Español' },
  { locale: 'en', subPath: 'en', label: 'English' },
];

/**
 * Each language is a separate compile-time build, so switching language is a full
 * page load to the same route under the other prefix (/es/... ↔ /en/...).
 */
@Injectable({ providedIn: 'root' })
export class LocaleSwitch {
  private readonly document = inject(DOCUMENT);
  readonly current: AppLanguage =
    LANGUAGES.find((l) => l.locale === inject(LOCALE_ID)) ?? LANGUAGES[0];

  hrefFor(target: AppLanguage, routerUrl: string): string {
    const base = this.document.querySelector('base')?.getAttribute('href') ?? '/';
    const root = base.replace(new RegExp(`${this.current.subPath}/$`), '');
    return `${root}${target.subPath}${stripLanguagePrefixes(routerUrl)}`;
  }
}

/**
 * `ng serve` serves one build at "/", so after a switch the router sees "/en/…" as part of the
 * route. Dropping any leading language segments keeps repeated switches from nesting them
 * (/en/es/en/…).
 */
export function stripLanguagePrefixes(routerUrl: string): string {
  const prefixes = LANGUAGES.map((l) => l.subPath).join('|');
  const stripped = routerUrl.replace(new RegExp(`^(/(${prefixes}))+(?=/|\\?|#|$)`), '');
  return stripped.startsWith('/') ? stripped : `/${stripped}`;
}
