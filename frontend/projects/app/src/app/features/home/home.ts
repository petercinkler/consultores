import { Component } from '@angular/core';
import { MatCardModule } from '@angular/material/card';

@Component({
  selector: 'app-home',
  imports: [MatCardModule],
  template: `
    <h1 i18n="@@home.heading">Horas y facturación para consultores</h1>
    <p i18n="@@home.intro">
      Registra horas, apruébalas y emite facturas o boletas de honorarios con IVA, retención y
      montos en CLP o UF.
    </p>
  `,
})
export class Home {}
