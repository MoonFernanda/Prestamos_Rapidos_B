# Clientes de prueba adicionales (datos 100% ficticios)

Estas personas existen en `reporte_sbs.json` y `buro_credito.json`, pero **no tienen cuenta**:
se registran desde `registro.html` (ahora también con departamento, provincia y distrito del Perú) (celular: cualquiera de 9 dígitos que empiece con 9;
contraseña sugerida `Demo2026!`). Luego, con esa cuenta, se crea la solicitud indicada.

El resultado esperado supone que se usan exactamente el ingreso, monto y plazo de la tabla
(TEA 28.50 %). Si cambias el ingreso o el monto, cambian las reglas R3 y R4.

| DNI | Nombres | Apellidos | Ingreso | Ocupación | Monto | Plazo | Resultado esperado | Motivo |
|---|---|---|---|---|---|---|---|---|
| 61234501 | Rosa Elvira | Huamán Castillo | 3000 | Contadora | 4000 | 12 | APTO | Todo favorable |
| 61234502 | Jorge Luis | Mendoza Ríos | 5000 | Ingeniero civil | 10000 | 24 | APTO | Todo favorable |
| 61234503 | Lucía Fernanda | Paredes Flores | 2800 | Docente | 3000 | 12 | REQUIERE REVISIÓN | Score Buró 650 |
| 61234504 | Pedro Pablo | Salazar Núñez | 3200 | Mecánico | 4000 | 18 | REQUIERE REVISIÓN | CPP, 20 días de atraso, score 520 |
| 61234505 | Carmen Rosa | Rojas Díaz | 2500 | Enfermera | 5000 | 12 | NO APTO | Buen historial pero sobreendeudada (deuda S/ 30,000 → sin capacidad de pago) |
| 61234506 | Miguel Ángel | Vargas Cruz | 2200 | Vendedor | 3000 | 12 | NO APTO | Dudoso, 120 días, score 190 |
| 61234507 | Sofía Isabel | Castro Medina | 1800 | Cajera | 2000 | 12 | NO APTO | Pérdida, 365 días, score 120 |
| 61234508 | Ricardo Andrés | Flores Chávez | 2000 | Estudiante practicante | 1500 | 12 | REQUIERE REVISIÓN | Sin historial crediticio (score 500) |
| 61234509 | Valeria Nicole | Gutiérrez León | 3500 | Diseñadora gráfica | 5000 | 24 | REQUIERE REVISIÓN | CPP, 5 días, score 690 |
| 61234510 | Fernando José | Ortiz Rengifo | 2600 | Agricultor | 3000 | 12 | NO APTO | Deficiente, 45 días, score 380 |
| 61234511 | Diana Carolina | Reyes Palomino | 3000 | Abogada | 3000 | 12 | Error controlado | No existe en la SBS (404) |
| 61234512 | Hugo Martín | Campos Ibarra | 3000 | Chef | 3000 | 12 | Error controlado | Calificación "XYZ" inválida en el JSON (502, RF26) |


Para desembolsar, cada cliente nuevo debe registrar su **cuenta CCI** en *Mi perfil* (por ejemplo `00219100123456789012`, ficticio) y tener la boleta y el recibo validados.

Sin un proveedor de identidad configurado, la identidad de un cliente nuevo queda PENDIENTE y el desembolso se
bloquea (`IDENTIDAD_VERIFICADA`). Un analista la confirma desde *Buscar cliente → Verificar manualmente*.
Los clientes `@demo.com` ya traen una verificación de PRUEBA precargada.

Todos los casos de esta tabla cumplen las reglas vigentes: monto ≤ 2 veces el ingreso y cuota ≤ 1/3 del ingreso.
