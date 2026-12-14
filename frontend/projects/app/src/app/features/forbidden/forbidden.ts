import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden',
  imports: [RouterLink, MatButtonModule],
  template: `
    <h1 i18n="@@forbidden.heading">No tienes acceso a esta página</h1>
    <p i18n="@@forbidden.body">
      Tu rol no permite abrir esta sección. Si crees que es un error, habla con un administrador.
    </p>
    <a mat-flat-button routerLink="/" i18n="@@forbidden.back">Volver al inicio</a>
  `,
})
export class Forbidden {}
