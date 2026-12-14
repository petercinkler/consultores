import { signal } from '@angular/core';
import { problemMessage } from '../../core/api/problem-message';

/** Loading, error and rows for a list page, refreshed on demand. */
export function listState<T>(load: () => Promise<T[]>) {
  const rows = signal<T[]>([]);
  const loading = signal(true);
  const error = signal<string | null>(null);
  const reload = () => {
    loading.set(true);
    return load()
      .then((r) => {
        rows.set(r);
        error.set(null);
      })
      .catch((e: unknown) => error.set(problemMessage(e)))
      .finally(() => loading.set(false));
  };
  void reload();
  return {
    rows: rows.asReadonly(),
    loading: loading.asReadonly(),
    error: error.asReadonly(),
    reload,
  };
}
