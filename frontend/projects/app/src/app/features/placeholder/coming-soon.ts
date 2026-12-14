import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

/**
 * Stand-in for a section whose feature ships in a later phase. The route, its role guard and its
 * lazy chunk are real already; only the page content is pending.
 */
@Component({
  selector: 'app-coming-soon',
  imports: [MatIconModule],
  template: `
    <h1>{{ heading() }}</h1>
    <p class="soon">
      <mat-icon aria-hidden="true">construction</mat-icon>
      <span i18n="@@comingSoon.body"
        >Esta sección se construye en la fase {{ phase() }} del proyecto.</span
      >
    </p>
  `,
  styles: `
    h1 {
      font: var(--mat-sys-headline-medium);
    }
    .soon {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      color: var(--mat-sys-on-surface-variant);
    }
  `,
})
export class ComingSoon {
  /** Route data, bound by withComponentInputBinding(). */
  readonly heading = input.required<string>();
  readonly phase = input.required<number>();
}
