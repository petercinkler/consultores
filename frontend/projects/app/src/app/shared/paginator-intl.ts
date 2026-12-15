import { Injectable } from '@angular/core';
import { MatPaginatorIntl } from '@angular/material/paginator';

/** Paginator texts in the build's language (Material ships them in English only). */
@Injectable()
export class LocalizedPaginatorIntl extends MatPaginatorIntl {
  override itemsPerPageLabel = $localize`:@@paginator.perPage:Por página:`;
  override nextPageLabel = $localize`:@@paginator.next:Página siguiente`;
  override previousPageLabel = $localize`:@@paginator.previous:Página anterior`;
  override firstPageLabel = $localize`:@@paginator.first:Primera página`;
  override lastPageLabel = $localize`:@@paginator.last:Última página`;

  override getRangeLabel = (page: number, pageSize: number, length: number): string => {
    if (length === 0) {
      return $localize`:@@paginator.empty:0 de 0`;
    }
    const from = page * pageSize + 1;
    const to = Math.min(length, (page + 1) * pageSize);
    return $localize`:@@paginator.range:${from}:from:–${to}:to: de ${length}:total:`;
  };
}
