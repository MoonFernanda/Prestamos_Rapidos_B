# Módulo de verificación de identidad, ingresos y domicilio

## Estados separados
| Verificación | Fuente | Estados |
|---|---|---|
| Identidad | Proveedor autorizado de identidad (RENIEC por convenio) | PENDIENTE, VERIFICADO, RECHAZADO, ERROR_CONSULTA |
| Ingresos | Boleta de pago revisada por Analista/Administrador | DECLARADO → EN_REVISION → VERIFICADO / OBSERVADO |
| Domicilio | Recibo de luz, agua o gas revisado por Analista/Administrador | DECLARADO → EN_REVISION → VERIFICADO / OBSERVADO |

Que una verificación esté aprobada **no** marca las otras. La identidad consultada **no** certifica el domicilio:
el domicilio solo pasa a VERIFICADO cuando un revisor valida un recibo vigente.

## Identidad: RENIEC
RENIEC no ofrece una API pública. Su servicio de consultas en línea (vía internet o línea dedicada) requiere
**convenio y autorización previa de RENIEC**, empresa con RUC vigente, requisitos técnicos y pago por consulta;
desde la R.J. N.° 000082-2025/JNAC/RENIEC se entrega solo la información del nivel de acceso autorizado.
Las entidades públicas acceden mediante convenio interinstitucional.

Por eso el sistema no trae ningún endpoint: el adaptador `ProveedorIdentidadHttp` se configura con los datos
que entregue el proveedor contratado.

| `IDENTIDAD_PROVEEDOR` | Comportamiento |
|---|---|
| `reniec` | **RENIEC por convenio** (consulta en línea vía internet, línea dedicada o *web service* de datos). RENIEC solo lo entrega a notarías, entidades públicas y **personas jurídicas constituidas en el Perú**, con convenio de suministro de información firmado, requisitos técnicos y pago por consulta. Mismo adaptador que `http`, presentado como "RENIEC (convenio)"; la URL, el token y los campos de la respuesta los fija el contrato (`IDENTIDAD_URL`, `IDENTIDAD_TOKEN`, `IDENTIDAD_CAMPO_*`). Sin esas variables queda PENDIENTE. Es la única fuente que el sistema trata como **oficial**: un "no encontrado" sí rechaza. |
| `factiliza` | **Factiliza** (`GET https://api.factiliza.com/v1/dni/info/{dni}`, cabecera `Authorization: Bearer`, token en `FACTILIZA_TOKEN`). Proveedor **privado**: su documentación no declara que consulte RENIEC directamente, así que se trata como fuente **no oficial** (un "no encontrado" deja la identidad PENDIENTE, no la rechaza). No devuelve dígito verificador: solo se comparan nombres y apellidos. De su respuesta solo se usan los nombres (la dirección y la ubicación no se guardan). |
| `apiperu` | **ApiPeruDev** (`POST https://api.apiperu.dev/dni`, token en `APIPERU_TOKEN`). Fuente: padrón reducido SUNAT y otras fuentes públicas, **no RENIEC**. Compara nombres y, si el cliente lo ingresa, el **dígito verificador** del DNI. Si no encuentra el DNI → PENDIENTE (no rechaza), porque la fuente no incluye a todas las personas. Resultado mostrado como "coincide con fuentes públicas (no RENIEC)". |
| `ninguno` (defecto) | No consulta. Identidad = PENDIENTE. Nunca se marca verificada sin fuente autorizada. |
| `http` | Proveedor autorizado. Requiere `IDENTIDAD_URL` (con `{dni}`), `IDENTIDAD_TOKEN`, `IDENTIDAD_CAMPO_NOMBRES`, `IDENTIDAD_CAMPO_PATERNO` (JSON Pointer). Si falta alguno → PENDIENTE. |
| `pruebas` | Solo entorno académico: `data/identidad_pruebas.json` (ficticio). Cada resultado queda con `modo_prueba = true` y se muestra como "PRUEBA". Se niega a arrancar con el perfil `prod`. |

Manejo de errores del proveedor: tiempo de espera → `TIEMPO_ESPERA`; 401/403 → `CREDENCIALES_INVALIDAS`;
429 o límite local (`IDENTIDAD_MAX_POR_MINUTO`) → `LIMITE_CONSULTAS`; 5xx → `PROVEEDOR_NO_DISPONIBLE`;
JSON inválido o sin campos → `RESPUESTA_INVALIDA`. Todos quedan como ERROR_CONSULTA y se pueden reintentar.

Minimización: no se guarda la respuesta del proveedor; solo estado, proveedor, id de operación y un detalle
sin datos personales. Los logs y la auditoría muestran el DNI enmascarado (`****5678`).

### Dónde va el token (configuración local)
El token y el proveedor están en `src/main/resources/secretos-locales.properties` (está en el `.gitignore`; hay una plantilla
`secretos-locales.properties.example`). Se lee desde el **classpath**, así que no depende de la carpeta de trabajo de IntelliJ.
También se acepta `./config/application.properties` y las variables `IDENTIDAD_PROVEEDOR` / `FACTILIZA_TOKEN`.
**No subas ese archivo ni lo compartas.**

### Si la identidad dice «pendiente» y el detalle indica `NO_CONFIGURADO`
Significa que al hacer la verificación la aplicación **no tenía ningún proveedor activo** (no se consultó a nadie).
1. Mira la consola al arrancar: con proveedor activo verás `Verificación de identidad: Factiliza (...)`; sin él, un
   aviso grande «VERIFICACIÓN DE IDENTIDAD NO CONFIGURADA» con la carpeta de trabajo que se está usando.
2. Comprueba que existe `src/main/resources/secretos-locales.properties` con `app.identidad.proveedor=factiliza` y el token,
   y **vuelve a compilar/ejecutar** (IntelliJ copia el archivo a `target/classes`).
3. Como administrador, abre *Auditoría e integraciones*: la tarjeta «Verificación de identidad» muestra el proveedor y las
   consultas que quedan (o una alerta roja si no está configurado). Endpoint: `GET /api/admin/identidad/estado`.
4. El cliente pulsa **«Reintentar identidad»** o simplemente vuelve a iniciar sesión: un resultado `NO_CONFIGURADO` se
   reintenta de inmediato (no espera 24 h y no gasta cupo).

### Qué detecta y qué no (antifraude)
Comparar el DNI con **nombres y apellidos** detecta DNI inventados o que no corresponden al nombre declarado. **No** prueba que
la persona sea la dueña del DNI (una identidad robada con sus datos pasaría); para eso haría falta biometría o la validación
oficial de RENIEC. Por eso el sistema además exige boleta y recibo validados, y cuenta en soles a nombre del cliente.

### Cómo activar ApiPeruDev
1. Registrarse en https://app.apiperu.dev y generar un token en **Api Tokens** (la consulta de DNI está disponible desde el plan gratuito y consume 1 consulta del plan).
2. En IntelliJ → Run → Edit Configurations → Environment variables: `IDENTIDAD_PROVEEDOR=apiperu;APIPERU_TOKEN=<tu token>`.
3. El token vive solo en el backend; el frontend nunca llama a ApiPeruDev.
4. Al registrarse, el cliente escribe su DNI y el dígito verificador; el sistema solo le responde si coincide o no
   (no se muestran nombres de terceros, para evitar que la página pública sirva para consultar DNI ajenos).

## Dónde se verifica el DNI
| Momento | Qué pasa |
|---|---|
| **Formulario de acceso** | El usuario es un correo o un DNI de 8 dígitos; cualquier otra cosa se rechaza antes de consultar la base (`LoginRequest`) |
| **Registro** | Tras verificar el correo y crear la cuenta se consulta al proveedor (nombres + dígito verificador) |
| **Iniciar sesión** | Si la identidad del cliente sigue **PENDIENTE** o con **ERROR_CONSULTA**, se reintenta al iniciar sesión, como máximo cada `IDENTIDAD_REINTENTO_HORAS` (24 h). No reintenta si ya está verificada o rechazada, si el proveedor no está configurado, ni para el personal. Un fallo nunca impide entrar |
| **Perfil del cliente** | Puede reintentar con su dígito verificador |
| **Ficha del analista** | *Consultar proveedor* o **Verificar manualmente** |
| **Pasarela (desembolso)** | La identidad **VERIFICADA** es un requisito (`IDENTIDAD_VERIFICADA`) |

### Verificación manual
Sin proveedor autorizado, un analista o administrador compara el DNI original con el cliente y registra el
resultado (`PUT /api/clientes/{id}/identidad/manual {resultado: VERIFICADO|RECHAZADO, observacion}`). Queda
guardada como **"MANUAL (analista)"**, con su responsable, fecha y motivo, y auditada
(`IDENTIDAD_MANUAL_VERIFICADO` / `_RECHAZADO`). Nunca se presenta como una consulta a RENIEC.

### Entorno académico
`IDENTIDAD_ACEPTAR_PRUEBA=true` permite que una verificación del proveedor de PRUEBAS (ficticia) cumpla el
requisito del desembolso; en producción debe ser `false`. Los clientes `@demo.com` reciben una verificación
precargada marcada como PRUEBA. `IDENTIDAD_EXIGIR_DESEMBOLSO=false` quita el requisito.

## Documentos
- PDF, JPG o PNG, máx. 5 MB. El tipo se detecta por la firma del contenido (un ejecutable renombrado a `.pdf` se rechaza).
- Archivos fuera de carpetas públicas (`almacenamiento/documentos/solicitud-{id}/{uuid}.ext`), solo accesibles
  por `/api/documentos/{id}/archivo` con control de rol; cada consulta del personal queda auditada.
- **Bloqueos** (impiden validar): datos clave faltantes, documento con más de 3 meses desde su **fecha de emisión**,
  fecha futura, boleta de otra persona, recibo de tercero sin parentesco (o si la política no lo permite).
- **Alertas** (exigen justificación escrita para validar): dirección PARCIAL / NO_COINCIDE, recibo de tercero,
  ingreso declarado mayor al neto de la boleta (+10 %), empleador o titular no registrados.
- La comparación de direcciones normaliza abreviaturas (Av., Jr., Mz., Lt., Dpto., Urb., AA.HH.) y trata como
  discrepancia cualquier diferencia de numeración (número, manzana, lote, departamento).
- El sistema **no afirma autenticidad**: no hay OCR ni validación con el emisor; un revisor decide.
- Historial completo en `revisiones_documento`. Conservación: archivos de solicitudes RECHAZADAS se eliminan de
  forma segura a los 180 días (`DOCUMENTOS_RETENCION_DIAS`); se conservan metadatos e historial.

## Endpoints nuevos
| Método | Ruta | Rol |
|---|---|---|
| GET | /api/clientes/me/verificaciones | Cliente |
| POST | /api/clientes/me/identidad/verificar | Cliente (reintento) |
| GET | /api/clientes/{id}/verificaciones | Analista, Aprobador, Admin |
| POST | /api/clientes/{id}/identidad/verificar | Analista, Admin |
| PUT | /api/solicitudes/{id}/documentos/{BOLETA_PAGO\|RECIBO_SERVICIO}/datos | Cliente |
| GET | /api/documentos/{id}/revisiones | Todos (cliente solo los suyos) |
| PUT | /api/documentos/{id}/verificacion | Analista, Admin — `{estado: VALIDADO\|RECHAZADO\|REQUIERE_INFORMACION, observacion, datos}` |

## Integraciones externas que requieren contratación o autorización
1. **RENIEC – Consultas en línea** (vía internet o línea dedicada): convenio, autorización y tarifa por consulta.
2. **Validación de boletas con el empleador o con fuentes laborales/tributarias**: no implementada; requiere un
   proveedor formal y el consentimiento del titular. La arquitectura (EvaluadorDocumentos + revisión) lo permite.
3. **Validación de recibos con empresas de servicios** (luz, agua, gas): no implementada; requiere convenio.
4. **OCR**: no implementado. Si se agrega, solo debe precargar datos para el revisor, nunca aprobar.

## Factiliza: cuota del plan Free (100 consultas en total)
Consumen 1 consulta: cada **registro nuevo**, cada pulsación de **«Consultar proveedor»** del analista y cada
**reintento automático al iniciar sesión**. Para que el cupo alcance:

- **Login:** un cliente cuya identidad sigue PENDIENTE o con error se vuelve a consultar como máximo **1 vez cada 24 h**
  (`app.identidad.reintento-login-horas=24`). Si ya está VERIFICADA o RECHAZADA no se consulta, y un DNI que la fuente
  ya dijo no tener (`SIN_DATOS_EN_FUENTE`) **no se reconsulta solo**: lo resuelve un analista.
- **Reserva:** `cupo-restante-inicial=99` (lo que mostraba el panel al configurarlo) y `cupo-reserva=25`. Cuando quedan
  25 o menos, el login deja de consultar y esas consultas quedan para registros nuevos y para el analista.
  El conteo sale de la tabla `verificaciones_identidad`; no cuenta los fallos que no llegaron al proveedor
  (`TIEMPO_ESPERA`, `CREDENCIALES_INVALIDAS`, etc.). El panel de Factiliza es la cifra oficial: si consultas ahí por
  tu cuenta, baja `cupo-restante-inicial` en la misma cantidad.
- **Ritmo:** `max-consultas-por-minuto=5`.

Errores en pantalla: `CREDENCIALES_INVALIDAS` (token mal escrito o regenerado), `LIMITE_CONSULTAS` (cupo agotado),
`TIEMPO_ESPERA` (sin respuesta) y `ERROR_PROVEEDOR` (el servicio rechazó la solicitud; se muestra su motivo).
Para los clientes de demostración conviene la **verificación manual**.
