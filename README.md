# Consultores

Registro de horas y facturación para consultores externos, construido sobre las reglas de negocio chilenas: validación de RUT, montos en CLP y UF, IVA del 19% en facturas, y boletas de honorarios con una tasa de retención que cambia cada año. Stack completo: **Angular 22 + Angular Material** en el front end y **Spring Boot 4 / Java 25** en el back end, con PostgreSQL.

> Estado: fase 5 (pulido). La hoja de ruta está en [PLAN.md](PLAN.md).

![Emitir una factura: elegir el cliente, cotizar en UF, ajustar las horas, revisar los totales del servidor y emitir; el SII simulado la acepta y queda marcada como pagada](docs/demo.gif)

| | | |
|---|---|---|
| <img src="docs/screenshots/02-timesheet-week.png" alt="La semana de un consultor: horas por proyecto y día, con totales" width="260"> | <img src="docs/screenshots/03-home-manager.png" alt="Inicio de un jefe de proyecto: semanas por aprobar y horas aprobadas aún sin facturar" width="260"> | <img src="docs/screenshots/05-invoice-wizard-hours.png" alt="Asistente de facturación, paso de horas: una línea por consultor y proyecto, tarifas en UF" width="260"> |
| <img src="docs/screenshots/07-invoice-detail.png" alt="Una factura: cliente, UF fijada, líneas, totales y la respuesta del SII simulado" width="260"> | <img src="docs/screenshots/08-invoice-pdf.png" alt="El PDF de la factura, con marca de agua de documento simulado" width="260"> | <img src="docs/screenshots/09-admin-tax.png" alt="Administración: tasas de IVA y retención con su vigencia, y valores recientes de la UF" width="260"> |

Más en [docs/screenshots](docs/screenshots): la página de inicio de sesión, una semana en revisión, el paso de revisión del asistente, la factura en inglés y la página de inicio en un teléfono.

## Arquitectura

```mermaid
flowchart LR
    browser["Navegador<br/>Angular 22 + Material<br/>un build por idioma"]
    subgraph web["web · nginx"]
        static["/es/ y /en/<br/>builds estáticos"]
        proxy["proxy /api"]
    end
    subgraph api["api · Spring Boot 4, Java 25"]
        direction TB
        rest["REST /api/v1<br/>auth · horas · facturas<br/>inicio · PDF"]
        uf["UfService<br/>caché diaria"]
        port["SiiDteGateway<br/>(puerto)"]
        mock["MockSiiDteGateway<br/>respuestas simuladas"]
        poll["SiiStatusPoller"]
        rest --> uf
        rest --> port
        poll --> port
        port -.-> mock
    end
    db[("PostgreSQL 18<br/>migraciones Flyway")]
    cmf["API CMF /<br/>mindicador.cl"]

    browser --> static
    browser -- "JSON + JWT" --> proxy --> rest
    api --> db
    uf -- "UF del día" --> cmf
```

La API revisa cada solicitud dos veces: primero las reglas de URL y `@PreAuthorize` según el rol, y luego la propiedad en el servicio (un consultor solo llega a sus propias semanas, un jefe de proyecto solo a sus proyectos). Los montos y las fechas siguen lo descrito en [Reglas de negocio chilenas](#reglas-de-negocio-chilenas); ningún DTE real sale jamás del sistema.

## Cómo ejecutarlo

Hay dos formas. Ambas llegan a la misma página de inicio de sesión con las [cuentas demo](#cuentas-demo) de más abajo.

| | Qué necesitas | Ideal para |
|---|---|---|
| [A. Docker Compose](#a-docker-compose-un-solo-comando) | Docker con el plugin Compose | Probar la aplicación; lo más parecido a producción |
| [B. Modo desarrollo](#b-modo-desarrollo-recarga-en-caliente) | JDK 25, Node 24, PostgreSQL (local o en Docker) | Trabajar en el código |

### A. Docker Compose (un solo comando)

```bash
docker compose up --build
```

El primer build tarda unos minutos, porque descarga las dependencias de Maven y npm dentro de las imágenes. Luego abre **http://localhost:8080**. Llegas a `/es/` o `/en/` según el idioma de tu navegador, y el menú de idioma cambia entre ambos.

| URL | Qué es |
|---|---|
| http://localhost:8080/es/ · /en/ | La aplicación en español (es-CL) e inglés |
| http://localhost:8080/api/docs | Swagger UI. Inicia sesión con `POST /api/v1/auth/login` y pega el `accessToken` en **Authorize** |
| http://localhost:8080/api/v1/meta | Metadatos de la API (versión, modo demo) |

Para detenerlo, usa `Ctrl+C`. Para borrar además la base de datos, ejecuta `docker compose down -v`; el siguiente arranque vuelve a crear las tablas y los usuarios demo.

Los ajustes opcionales van en un archivo `.env` junto a `docker-compose.yml` (copia [`.env.example`](.env.example)):

- `WEB_PORT` y `DB_PORT` cambian los puertos publicados si 8080 o 5432 están ocupados.
- `JWT_PRIVATE_KEY` y `JWT_PUBLIC_KEY` fijan las claves de firma, para que las sesiones sobrevivan a un reinicio de la API.

#### Base de datos (PostgreSQL en Docker)

No hace falta instalar PostgreSQL: el servicio `db` de `docker-compose.yml` lo ejecuta en su propio contenedor (imagen `postgres:18-alpine`).

- **Base y usuario:** ambos se llaman `consultores`, con contraseña `consultores`. La contraseña se cambia con `DB_PASSWORD` en `.env`.
- **Tablas y datos:** al arrancar, la API crea las tablas con Flyway, y el perfil `demo` agrega los usuarios y datos de ejemplo.
- **Persistencia:** los datos se guardan en el volumen de Docker `db-data`, así que sobreviven a `docker compose down` y a los reinicios. `docker compose down -v` borra el volumen, y el siguiente arranque parte con una base nueva.
- **Conexión desde tu equipo:** el puerto 5432 del contenedor se publica en `localhost:5432` (o en el valor de `DB_PORT`), para conectarse con psql, DBeaver o un IDE:
  ```bash
  psql -h localhost -p 5432 -U consultores consultores
  ```
  Si ya tienes un PostgreSQL local usando el puerto 5432, define otro, por ejemplo `DB_PORT=55432`.

Para instalar Docker en Ubuntu, si no lo tienes:

```bash
sudo apt install docker.io docker-compose-v2
sudo usermod -aG docker $USER     # luego cierra sesión y vuelve a entrar
```

### B. Modo desarrollo (recarga en caliente)

Requisitos:

- **JDK 25** en tu `PATH` (o con `JAVA_HOME` definido). No necesitas Maven; el wrapper `./mvnw` lo descarga.
- **Node 24.** Con nvm, ejecuta `nvm install` y `nvm use` en la raíz del repositorio; ambos leen `.nvmrc`.
- **PostgreSQL** con una base de datos y un usuario `consultores` (contraseña `consultores`). Elige una opción:
  ```bash
  # En Docker: solo el servicio de base de datos de docker-compose.yml
  docker compose up -d db

  # O una instalación local (Ubuntu)
  sudo apt install postgresql
  sudo -u postgres psql -c "CREATE USER consultores PASSWORD 'consultores';" \
                        -c "CREATE DATABASE consultores OWNER consultores;"
  ```

**1. API**, en su propia terminal:

```bash
cd backend
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

Queda disponible en http://localhost:8080. En el primer arranque Flyway crea las tablas, y el perfil `demo` agrega los usuarios demo; sin ese perfil no se crea ningún usuario. Para usar otra base de datos, define `DB_URL`, `DB_USER` y `DB_PASSWORD` (los valores por defecto son `jdbc:postgresql://localhost:5432/consultores`, `consultores` y `consultores`).

**2. Front end**, en una segunda terminal:

```bash
cd frontend
npm ci              # solo la primera vez
npm start           # español, http://localhost:4200
npm run start:en    # o inglés
```

El servidor de desarrollo reenvía `/api` a la API en el puerto 8080. Compila un solo idioma a la vez, así que el enlace del menú de idioma al otro idioma solo funciona con Docker.

### Solución de problemas

- **El puerto 8080 o 5432 ya está en uso:** define `WEB_PORT` o `DB_PORT` en `.env` (Docker), o detén el otro programa.
- **El pie de página dice "API no disponible":** la API no está corriendo o no se puede alcanzar. En modo desarrollo, revisa la terminal 1.
- **Se cerró la sesión al reiniciar la API:** es lo esperado si no hay claves JWT configuradas. En `.env.example` se explica cómo generar un par estable.
- **`ng` reclama por la versión de Node.js:** ejecuta `nvm use` en la raíz del repositorio.

## Cuentas demo

El perfil `demo` (activo por defecto en Docker Compose; en modo desarrollo define `SPRING_PROFILES_ACTIVE=demo`) crea estos usuarios. Todas las contraseñas son `demo1234`, y la página de inicio de sesión los ofrece como botones de un clic.

| Correo | Rol |
|---|---|
| admin@demo.cl | Administrador |
| manager@demo.cl | Jefe de proyecto |
| contractor@demo.cl | Consultor (emite facturas) |
| contractor.boleta@demo.cl | Consultor (emite boletas de honorarios) |

Los datos de ejemplo incluyen además cuatro clientes (a uno de ellos el SII simulado siempre lo rechaza), cuatro proyectos a cargo de `manager@demo.cl`, una semana aprobada hace tres semanas y una semana enviada la semana pasada, con fechas calculadas desde el día en que se crea la base de datos. La semana actual queda vacía para que la completes.

**Un recorrido de dos minutos:** inicia sesión como María (`contractor@demo.cl`) y registra las horas de esta semana en *Mis horas*. Escribe `7,5` o `7:30`, muévete con las flechas y envía. Luego inicia sesión como Rodrigo (`manager@demo.cl`), abre *Aprobaciones* y rechaza un proyecto con un comentario. De vuelta como María, el comentario aparece sobre la grilla y la semana se puede editar de nuevo.

**Facturación:** como Rodrigo, abre *Facturas → Nueva factura*, elige *Fintech Demo SpA* y sigue los cuatro pasos. La semana aprobada factura a María (tarifa en CLP) y a Felipe (tarifa en UF) en una sola factura. Después de *Emitir*, el SII simulado responde en pocos segundos y la factura se puede marcar como pagada. Una factura para *Comercial Rechazo Demo Ltda.* siempre es rechazada; anúlala para liberar sus horas. Luego María encuentra ambas en *Mis documentos*.

## Reglas de negocio chilenas

- **RUT:** el dígito verificador se valida en ambos lados con las mismas reglas. El front end usa el campo `<ngx-chile-rut>` de la biblioteca `ngx-chile`; el back end usa un value object `Rut` y la restricción `@ValidRut`. Ambas suites de pruebas ejecutan los casos compartidos de [`test-vectors/rut.json`](test-vectors/rut.json).
- **CLP y UF:** los pesos son números enteros y se muestran como `$1.234.567` (es-CL) o `$1,234,567` (en). Los montos en UF se muestran como `UF 12,50`. El valor de la UF de cada día viene de la CMF o de mindicador.cl y se guarda en caché en la base de datos; ver `.env.example`. **El perfil demo carga valores sintéticos de la UF para 2026–2027, marcados "DEMO" en la API y en la interfaz. No son cifras oficiales.**
- **Impuestos:** el IVA (19%) y la retención de las boletas de honorarios son filas de `tax_rate` con fechas de vigencia, cargadas con el calendario de la Ley 21.133: 14,5% en 2025, 15,25% en 2026, 16% en 2027 y 17% desde 2028. La tasa se elige por fecha, y una restricción de la base de datos rechaza períodos que se traslapen.
- **Cálculo de facturas:** `InvoiceCalculator` es una función pura. Una factura suma el IVA al neto. Una boleta no lleva IVA: el cliente retiene el impuesto y le paga al consultor el líquido. Las líneas en CLP se redondean a pesos enteros, y cada impuesto se redondea una sola vez, sobre el subtotal.

## Cómo funciona el inicio de sesión

- `POST /api/v1/auth/login` devuelve en el cuerpo un token de acceso RS256 de 15 minutos. El front end lo guarda solo en memoria.
- El refresh token es un valor aleatorio que viaja solo como cookie `HttpOnly; Secure; SameSite=Strict` limitada a `/api/v1/auth`. La base de datos guarda solo su hash SHA-256.
- Cada renovación rota la cookie. Si vuelve un refresh token ya usado, la API lo trata como robado y revoca toda esa sesión.
- Los roles (`ADMIN`, `MANAGER`, `CONTRACTOR`) viajan en el claim `roles` del token. La API los revisa con reglas de URL y `@PreAuthorize`. Las rutas de Angular los revisan con guards `CanMatch`, así que un rol nunca descarga el código de páginas que no puede abrir.
- Cada error es un problem RFC 9457 con un `code` estable (por ejemplo `auth.invalid-credentials`), que la interfaz traduce.

## Cómo funcionan las horas

- Una hoja de horas por consultor y semana (lunes a domingo). Las horas van en pasos de un cuarto de hora, con un máximo de 24 por día sumando proyectos, y solo en proyectos a los que el consultor está asignado.
- Al enviar, las horas de cada proyecto van al jefe de ese proyecto. La semana queda aprobada cuando todos los jefes aprueban, y vuelve al consultor apenas uno rechaza, siempre con un comentario.
- La grilla se guarda sola poco después de que dejas de escribir. Si editas la misma semana en dos pestañas, el segundo guardado recibe un 409 y recarga en vez de sobrescribir el primero (bloqueo optimista con `@Version`).
- Un consultor solo llega a sus propias semanas; la API toma al consultor del token, nunca de la URL. Un jefe de proyecto que pide una revisión de un proyecto ajeno recibe un 404.

## Cómo funciona la facturación

- Una factura va de la empresa a un cliente por un período. Puede incluir a varios consultores: una línea por consultor y proyecto, armada con horas de semanas completamente **aprobadas** que ninguna factura vigente haya cobrado todavía. Las horas se pueden bajar (no subir) y las tarifas se pueden cambiar por línea; las tarifas se expresan en la moneda de la factura, convirtiendo la tarifa en CLP o UF del consultor al valor de la UF del día.
- Las cifras del asistente son una vista previa. El paso de revisión muestra el cálculo del servidor, y al emitir se guarda una foto fija: valor y fecha de la UF, porcentaje de impuesto y cada total. Los cambios posteriores de tarifa o de UF nunca alteran una factura emitida.
- Una hora se cobra como máximo una vez: un índice único sobre `invoice_line_entry.time_entry_id` hace que una segunda factura por las mismas horas falle con un 409, incluso si ambas se emiten en el mismo instante. Anular una factura libera sus horas.
- **El SII es simulado.** `MockSiiDteGateway`, detrás del puerto `SiiDteGateway`, responde después de unos segundos (`SII_MOCK_DELAY`) y rechaza los RUT receptores listados en `app.sii.mock.reject-ruts`. Cada una de esas respuestas lleva la etiqueta *SIMULADO* en la interfaz. **Nunca se emite un DTE real.**
- Solo una factura aceptada por el SII se puede marcar como pagada; solo una emitida y no pagada se puede anular.
- **PDF:** *Descargar PDF* en la página de la factura (`GET /api/v1/invoices/{id}/pdf?lang=es|en`, generado con OpenPDF) la imprime en el idioma de la página. Cada página lleva la marca de agua *SIMULADO · SIN VALIDEZ TRIBUTARIA* e indica que no es un DTE. La empresa emisora sale de `ISSUER_NAME` e `ISSUER_RUT`, y por defecto es una empresa demo ficticia.
- Los jefes de proyecto facturan y ven solo horas y facturas de los proyectos que dirigen (los demás responden 404); los administradores ven todo. Los consultores ven las facturas que incluyen sus horas, solo con sus propias líneas.
- Los administradores agregan tasas de IVA y de retención en *Impuestos y UF*. Una tasa nueva cierra, en su primer día, la tasa sin fecha de término del mismo tipo; las tasas que aún no entran en vigencia se pueden eliminar.

## Pruebas y otras tareas

| Tarea | Comando |
|---|---|
| Pruebas del back end (Testcontainers necesita Docker) | `cd backend && ./mvnw verify` |
| Pruebas unitarias del front end | `cd frontend && npm test` |
| Pruebas en navegador: axe (WCAG 2.2 AA) en cada página principal en ambos idiomas, más el flujo de facturación | levanta el stack con `docker compose up` y luego `cd frontend && npx playwright install chromium && npm run e2e` (otra URL: `E2E_BASE_URL`) |
| Lint y formato (en `frontend/`) | `npm run lint` · `npm run format` |
| Actualizar el origen de traducciones después de cambiar textos de la interfaz (en `frontend/`) | `npm run i18n:extract` y luego traduce las unidades nuevas en `projects/app/src/locale/messages.en.xlf` |
| Build de producción de ambos idiomas | `cd frontend && npm run build` (salida en `dist/app/browser/es` y `/en`) |

## Estructura

```
backend/    API Spring Boot (migraciones Flyway en src/main/resources/db)
frontend/   workspace de Angular
  projects/app/        la aplicación
  projects/ngx-chile/  biblioteca reutilizable: utilidades de RUT, CLP y UF (fase 2)
  e2e/                 pruebas en navegador con Playwright + axe
docs/       capturas de pantalla y GIF demo del README
docker-compose.yml     db + api + web (nginx)
```
