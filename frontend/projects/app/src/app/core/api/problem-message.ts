import { HttpErrorResponse } from '@angular/common/http';

/** RFC 9457 body sent by the API. `code` is stable and is what we translate. */
export interface ApiProblem {
  status: number;
  title?: string;
  detail?: string;
  code?: string;
  errors?: { field: string; code: string; message: string }[];
}

export function problemOf(error: unknown): ApiProblem | null {
  if (error instanceof HttpErrorResponse && error.error && typeof error.error === 'object') {
    return { status: error.status, ...(error.error as Omit<ApiProblem, 'status'>) };
  }
  return null;
}

/** A user-facing, translated message for an API failure. */
export function problemMessage(error: unknown): string {
  const problem = problemOf(error);
  switch (problem?.code) {
    case 'auth.invalid-credentials':
      return $localize`:@@problem.invalidCredentials:Correo o contraseña incorrectos.`;
    case 'auth.forbidden':
      return $localize`:@@problem.forbidden:Tu rol no permite esta acción.`;
    case 'auth.unauthorized':
    case 'auth.invalid-refresh-token':
      return $localize`:@@problem.unauthorized:Tu sesión terminó. Inicia sesión de nuevo.`;
    case 'uf.unavailable':
      return $localize`:@@problem.ufUnavailable:No hay valor de la UF para esa fecha.`;
    case 'tax.rate-missing':
      return $localize`:@@problem.taxRateMissing:No hay una tasa de impuesto vigente para esa fecha.`;
    case 'validation':
      return $localize`:@@problem.validation:Revisa los campos marcados.`;
  }
  if (error instanceof HttpErrorResponse && error.status === 0) {
    return $localize`:@@problem.network:No hay conexión con el servidor.`;
  }
  return $localize`:@@problem.unexpected:Ocurrió un error inesperado. Inténtalo de nuevo.`;
}
