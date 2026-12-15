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
    case 'conflict.stale':
      return $localize`:@@problem.stale:Alguien más modificó estos datos. Se cargó la versión actual.`;
    case 'client.rut-taken':
      return $localize`:@@problem.clientRutTaken:Ya existe un cliente con ese RUT.`;
    case 'contractor.rut-taken':
      return $localize`:@@problem.contractorRutTaken:Ese RUT ya pertenece a otro consultor.`;
    case 'user.email-taken':
      return $localize`:@@problem.emailTaken:Ya existe un usuario con ese correo.`;
    case 'contractor.no-profile':
      return $localize`:@@problem.noProfile:Tu perfil de consultor aún no está creado. Contacta al administrador.`;
    case 'timesheet.not-editable':
      return $localize`:@@problem.notEditable:Esta semana ya fue enviada y no se puede modificar.`;
    case 'timesheet.empty':
      return $localize`:@@problem.emptyWeek:No puedes enviar una semana sin horas.`;
    case 'timesheet.day-over-24':
      return $localize`:@@problem.dayOver24:Un día no puede sumar más de 24 horas.`;
    case 'timesheet.hours-invalid':
      return $localize`:@@problem.hoursInvalid:Las horas van en cuartos de hora, entre 0 y 24.`;
    case 'timesheet.project-not-assigned':
      return $localize`:@@problem.projectNotAssigned:No estás asignado a ese proyecto.`;
    case 'timesheet.week-future':
      return $localize`:@@problem.weekFuture:Solo puedes registrar horas hasta la próxima semana.`;
    case 'timesheet.review-closed':
      return $localize`:@@problem.reviewClosed:Esta revisión ya fue resuelta.`;
    case 'timesheet.comment-required':
      return $localize`:@@problem.commentRequired:Para rechazar, escribe un comentario.`;
    case 'invoice.period-invalid':
      return $localize`:@@problem.periodInvalid:El período debe empezar antes de terminar.`;
    case 'invoice.hours-not-billable':
      return $localize`:@@problem.hoursNotBillable:Algunas de esas horas ya no se pueden facturar. Vuelve a cargar las horas del período.`;
    case 'invoice.hours-taken':
      return $localize`:@@problem.hoursTaken:Otra persona facturó algunas de estas horas mientras tanto.`;
    case 'invoice.hours-exceed':
      return $localize`:@@problem.hoursExceed:No puedes facturar más horas de las aprobadas.`;
    case 'invoice.hours-invalid':
      return $localize`:@@problem.invoiceHoursInvalid:Las horas van en cuartos de hora.`;
    case 'invoice.line-duplicate':
      return $localize`:@@problem.lineDuplicate:Cada consultor y proyecto puede aparecer una sola vez.`;
    case 'invoice.uf-date-required':
      return $localize`:@@problem.ufDateRequired:Una factura en UF necesita la fecha de la UF.`;
    case 'invoice.not-payable':
      return $localize`:@@problem.notPayable:Solo se puede marcar como pagada una factura emitida que el SII aceptó.`;
    case 'invoice.paid-on-invalid':
      return $localize`:@@problem.paidOnInvalid:La fecha de pago debe estar entre la emisión y hoy.`;
    case 'invoice.not-voidable':
      return $localize`:@@problem.notVoidable:Solo se puede anular una factura emitida y no pagada.`;
    case 'tax.rate-overlap':
      return $localize`:@@problem.rateOverlap:Ese período se cruza con otra tasa del mismo tipo.`;
    case 'tax.period-invalid':
      return $localize`:@@problem.ratePeriodInvalid:La fecha de término debe ser posterior a la de inicio.`;
    case 'tax.rate-not-deletable':
      return $localize`:@@problem.rateNotDeletable:Solo se pueden eliminar tasas que aún no entran en vigencia.`;
    case 'review.not-found':
    case 'invoice.not-found':
    case 'tax.rate-not-found':
    case 'client.not-found':
    case 'contractor.not-found':
    case 'project.not-found':
      return $localize`:@@problem.notFound:No se encontró el registro.`;
    case 'project.manager-invalid':
      return $localize`:@@problem.managerInvalid:El jefe de proyecto debe tener rol de jefe.`;
    case 'validation':
      return $localize`:@@problem.validation:Revisa los campos marcados.`;
  }
  if (error instanceof HttpErrorResponse && error.status === 0) {
    return $localize`:@@problem.network:No hay conexión con el servidor.`;
  }
  return $localize`:@@problem.unexpected:Ocurrió un error inesperado. Inténtalo de nuevo.`;
}
