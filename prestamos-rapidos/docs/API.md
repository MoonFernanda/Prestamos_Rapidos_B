# API REST – Plataforma de préstamos rápidos (académica)

Base: `http://localhost:8080`  ·  Formato: JSON  ·  Autenticación: `Authorization: Bearer <token>`

> SBS, Buró y Pasarela de pagos son **simulados** con datos ficticios.
> El resultado del motor de riesgo es una simulación académica.

## Usuarios de prueba (contraseña: `Demo2026!`)

| Correo | DNI | Rol | Resultado esperado al evaluar |
|---|---|---|---|
| cliente@demo.com | 12345678 | Cliente | RIESGO_BAJO → APTO |
| maria@demo.com | 23456789 | Cliente | RIESGO_MEDIO (CPP, 15 días) |
| carlos@demo.com | 34567890 | Cliente | RIESGO_ALTO (DEF, 75 días) |
| ana@demo.com | 45678901 | Cliente | RIESGO_MEDIO (ratio 34 %) |
| luis@demo.com | 56789012 | Cliente | Error 404: sin reporte en el Buró |
| analista@demo.com | 40000001 | Analista | — |
| aprobador@demo.com | 40000002 | Aprobador | — |
| admin@demo.com | 40000003 | Administrador | — |

## Errores (formato único)

```json
{ "error": "Mensaje legible", "codigo": "CODIGO_ESTABLE", "detalles": [], "fecha": "..." }
```
400 datos inválidos · 401 sin token/expirado · 403 rol no autorizado · 404 no existe ·
409 transición inválida / duplicado / cuota ya pagada · 502 JSON simulado inválido

## Endpoints

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| GET | /api/health | Público | `{"status":"UP"}` |
| POST | /api/auth/login | Público | `{usuario, password}` → `{token, rutaInicio, usuario}` |
| POST | /api/auth/registro | Público | Registro de cliente |
| GET | /api/auth/me | Todos | Usuario autenticado |
| GET / PUT | /api/clientes/me | Cliente | Ver / actualizar perfil (celular, dirección, ocupación, ingreso) |
| GET | /api/clientes/dni/{dni} | Analista, Aprobador, Admin | Datos del cliente |
| GET | /api/clientes/dni/{dni}/consulta | Analista, Aprobador, Admin | Cliente + SBS + Buró + solicitudes |
| GET | /api/sbs/{dni} | Analista, Aprobador, Admin | Reporte SBS simulado |
| GET | /api/buro/{dni} | Analista, Aprobador, Admin | Reporte Buró simulado |
| GET | /api/solicitudes?estado=X | Todos | Cliente: las suyas. Personal: todas o por estado |
| POST | /api/solicitudes | Cliente | **multipart/form-data**: `datos` (JSON `{monto, plazoMeses, motivo, ingresoMensual, consentimientoConsulta}`), `boletaPago` y `reciboServicio` (PDF/JPG/PNG, máx. 5 MB c/u); opcionales `datosBoleta` y `datosRecibo` (JSON) |
| GET | /api/solicitudes/simular?monto=&plazo= | Cliente | Cuota estimada |
| GET | /api/solicitudes/{id} | Todos (cliente solo la suya) | Expediente: evaluación, análisis, decisión, préstamo, `accionesPermitidas` |
| GET | /api/evaluaciones/{solicitudId} | Analista, Aprobador, Admin | Última evaluación |
| POST | /api/evaluaciones/{solicitudId}?dni= | Analista | Ejecuta SBS + Buró + motor de riesgo |
| POST | /api/solicitudes/{id}/analisis | Analista | `{recomendacion: RECOMENDAR|NO_RECOMENDAR|OBSERVAR, observaciones}` |
| GET | /api/solicitudes/{id}/documentos | Todos (cliente solo los suyos) | Boleta de pago y recibo de luz con su estado de verificación |
| GET | /api/documentos/{id}/archivo | Todos (cliente solo los suyos) | Contenido del archivo (PDF/imagen) |
| PUT | /api/documentos/{id}/verificacion | Analista, Admin | `{estado: VALIDADO|RECHAZADO|REQUIERE_INFORMACION, observacion, datos}` (ver docs/verificacion.md) |
| POST | /api/solicitudes/{id}/documentos/{BOLETA_PAGO|RECIBO_SERVICIO} | Cliente | multipart `archivo` (+ `datos` opcional): reemplaza un documento RECHAZADO o con REQUIERE_INFORMACION |
| POST | /api/solicitudes/{id}/decision | Aprobador | `{decision: APROBADA|RECHAZADA, justificacion (30-500)}` |
| POST | /api/solicitudes/{id}/desembolso | Admin | Crea préstamo + pasarela simulada + cronograma |
| GET | /api/prestamos | Cliente, Admin | Préstamos |
| GET | /api/prestamos/{id} | Cliente, Admin | Préstamo con cuotas |
| POST | /api/cuotas/{id}/pago | Cliente, Admin | `{medioPago}` opcional. Paga la siguiente cuota pendiente |
| GET | /api/pagos | Cliente, Admin | Pagos |
| GET | /api/admin/resumen | Admin | Indicadores |
| GET / POST | /api/admin/usuarios | Admin | Listar / crear usuarios internos |
| PUT | /api/admin/usuarios/{id} | Admin | Editar usuario / asignar rol |
| GET | /api/admin/roles | Admin | Roles y cantidad de usuarios |
| GET | /api/admin/auditoria?usuario=&pagina=&tamanio= | Admin | Auditoría paginada |

## Flujo de estados

PENDIENTE → EN_EVALUACION → OBSERVADA / RECOMENDADA / NO_RECOMENDADA →
APROBADA / RECHAZADA → DESEMBOLSADA
(NO_RECOMENDADA solo puede terminar en RECHAZADA)

## Motor de riesgo (5 reglas, umbrales en application.properties)

| Regla | Favorable | Intermedio | Desfavorable | Peso |
|---|---|---|---|---|
| R1 Calificación SBS | NOR | CPP | DEF / DUD / PER | 30 |
| R2 Días de atraso | 0 | 1 – 30 | > 30 | 25 |
| R3 Ratio cuota/ingreso | ≤ 30 % | ≤ 50 % | > 50 % | 20 |
| R4 Capacidad de pago | cuota ≤ capacidad | capacidad insuficiente | sin capacidad | 15 |
| R5 Score Buró | ≥ 700 | ≥ 400 | < 400 | 10 |

Capacidad de pago = ingreso × 40 % − deuda total SBS / 24.
Nivel: alguna desfavorable → RIESGO_ALTO (NO APTO); alguna intermedia → RIESGO_MEDIO
(REQUIERE REVISIÓN); todas favorables → RIESGO_BAJO (APTO).
Puntaje 0–100 (informativo): favorable 0, intermedio mitad del peso, desfavorable peso completo.


## Documentos de sustento (RF29-RF31)

- Toda solicitud nueva exige **boleta de pago** (sustenta el ingreso) y **recibo de luz** (sustenta el domicilio).
- El tipo se valida por el contenido del archivo (firma PDF/JPG/PNG), no por la extensión. Máximo 5 MB por archivo.
- Los archivos se guardan en `almacenamiento/documentos/solicitud-{id}/` con nombre UUID; la tabla
  `documentos_solicitud` guarda los metadatos, la huella SHA-256 y la verificación del analista.
- El analista los marca como VALIDADO o RECHAZADO. **No puede RECOMENDAR** la solicitud si ambos no están
  VALIDADOS (`409 DOCUMENTOS_NO_VALIDADOS`). Si rechaza uno, lo normal es registrar OBSERVAR para que el
  cliente lo reemplace.
- Las solicitudes en curso creadas antes de esta función reciben documentos de DEMOSTRACIÓN (PDF ficticios)
  al arrancar el backend.

Errores: `400 DOCUMENTO_REQUERIDO`, `400 DOCUMENTO_FORMATO_INVALIDO`, `400 OBSERVACION_REQUERIDA`,
`409 DOCUMENTO_NO_REEMPLAZABLE`, `409 DOCUMENTOS_NO_VALIDADOS`, `413 DOCUMENTO_DEMASIADO_GRANDE`.

Ver también **docs/verificacion.md** (identidad, ingresos y domicilio).

**Filtros validados** (ver docs/validaciones.md): `GET /api/solicitudes?estado=&dni=&texto=&desde=&hasta=&montoMin=&montoMax=&riesgo=` y `GET /api/admin/usuarios?texto=&rol=&activo=`.

## Cambios: política de crédito, automatización y registro verificado (ver docs/politica-credito.md)
| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| POST | /api/auth/registro | Público | Paso 1: valida y envía el código al correo (202). No crea la cuenta |
| POST | /api/auth/registro/verificar | Público | Paso 2: `{registroId, codigo}` → crea la cuenta y devuelve la sesión (201) |
| POST | /api/auth/registro/reenviar | Público | `{registroId}` → código nuevo |
| GET | /api/catalogos/politica-credito | Público | Tope por sueldo, rango del comité y reglas automáticas |
| GET | /api/catalogos/roles | Público | Funciones de cada rol |
| GET | /api/catalogos/declaracion-jurada | Público | Texto vigente de la declaración jurada |
| GET | /api/solicitudes/{id}/declaracion-jurada | Cliente dueño / personal | PDF de la declaración aceptada |
| POST | /api/solicitudes/{id}/decision | Aprobador (rango del comité) o Admin (sobre el rango) | Decisión según el monto |

`POST /api/solicitudes` exige ahora `declaracionJurada: true` en `datos` y devuelve la solicitud ya evaluada
(puede llegar como APROBADA o RECHAZADA por decisión automática).

## Identidad (DNI)
| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| PUT | /api/clientes/{id}/identidad/manual | Analista, Admin | `{resultado: VERIFICADO|RECHAZADO, observacion}`: verificación manual (queda como "MANUAL (analista)") |

`POST /api/auth/login` acepta como `usuario` un correo o un DNI de 8 dígitos (400 en otro caso) y, al emitir la
sesión, reintenta la verificación de identidad pendiente (ver docs/verificacion.md).

## Cuota máxima y cobro con Yape / cuenta
| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| GET | /api/solicitudes/simular?monto=&plazo=&ingresoMensual= | Cliente | Cuota estimada + `cuotaMaximaPermitida` y `dentroDelLimite` (el ingreso es opcional) |
| GET | /api/pagos/identidad-bancaria | Cliente, Admin | Datos de Crédito Ágil para pagar (ficticios) |
| GET | /api/cuotas/{id}/qr-yape | Cliente (su cuota), Admin | PNG con el QR de referencia de la cuota |

`POST /api/solicitudes` responde `400 CUOTA_SUPERA_INGRESO` si la cuota excede el máximo (1/3 del ingreso por defecto).


## Mejoras de experiencia: simulador, notificaciones, etapas y reportes

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| GET | /api/catalogos/simulacion?monto=&plazo=&ingreso= | Público | Simulación con la TEA base: `cuota`, `totalIntereses`, `totalPagar` y `cronograma` (capital, interés, cuota y saldo por mes). `ingreso` es opcional; si se envía valida la cuota contra 1/3 del sueldo. Rechaza monto/plazo fuera de rango (400) |
| GET | /api/solicitudes/simular?monto=&plazo=&ingresoMensual= | Cliente | Igual, pero con la TEA personal del cliente (baja por préstamos cancelados). Ahora también devuelve `cronograma` |

Cuota, total y cronograma se calculan en un único lugar (`CalculadoraFinanciera`), por lo que el simulador y el cronograma real del préstamo no pueden diferir.

**Sin endpoints nuevos para el resto:** las notificaciones, las etapas del seguimiento, el resumen del analista y los reportes gerenciales se construyen en el frontend con endpoints que cada rol ya podía consultar (`/api/solicitudes`, `/api/prestamos`), de modo que no se amplía ningún permiso. Los reportes filtran por fecha, estado y riesgo en el navegador y exportan CSV (con protección contra fórmulas) o imprimen a PDF.

## Autocompletado de nombres por DNI (registro)

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| GET | /api/auth/dni/{dni} | Público | Devuelve `{dni, nombres, apellidos, fuente}` consultando al proveedor de identidad configurado (Factiliza, no oficial de RENIEC). Solo nombres: no devuelve dirección ni ubicación. 409 si el DNI ya tiene cuenta, 404 si no se encuentra, 429 por exceso de consultas desde la misma IP, 503 si el servicio no está disponible o el cupo está reservado |

Protecciones: formato de 8 dígitos, DNI ya registrado (no gasta cupo), 6 consultas por IP y minuto (`app.identidad.autocompletar.max-por-ip-minuto`), caché de 10 minutos, respeto de `app.identidad.cupo-reserva` y apagado con `app.identidad.autocompletar.habilitado=false`. Cada consulta cuenta contra el cupo del plan del proveedor. Los nombres no se guardan: el registro sigue comparándolos con el proveedor en la verificación de identidad.

**Nombres oficiales en el registro (backend):** en `POST /api/auth/registro` el backend consulta el DNI (usa la caché del autocompletado, sin gastar otra consulta) y, si el proveedor responde, guarda los nombres y apellidos DEL PROVEEDOR en lugar de los enviados por el cliente. Si el proveedor no responde, no encuentra el DNI o el cupo está reservado, el registro continúa con los datos enviados y la verificación de identidad los compara después.

## Ganancias del negocio

| Método | Ruta | Rol | Descripción |
|---|---|---|---|
| GET | /api/admin/ganancias?desde=&hasta= | Administrador | Intereses cobrados, por cobrar y vencidos; capital desembolsado, recuperado y por recuperar; ganancia proyectada, rentabilidad (% del capital), tasa de recuperación y serie mensual. Considera solo préstamos VIGENTES o CANCELADOS desembolsados dentro del rango (fechas opcionales, inclusive). 400 si `desde` > `hasta` |

La ganancia es **bruta (solo intereses)** y simulada: no descuenta costos operativos, mora ni provisiones. Se muestra en `admin/reportes.html`, con los mismos filtros de fecha.
