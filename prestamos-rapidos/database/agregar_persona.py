#!/usr/bin/env python3
"""
Agrega (o reemplaza) a una persona en los tres JSON simulados del backend:
  - reporte_sbs.json       (SBS · Central de Riesgos, SIMULADO)
  - buro_credito.json      (Buró de crédito, SIMULADO)
  - identidad_pruebas.json (solo lo usa el proveedor "pruebas")

Uso (desde la carpeta prestamos-rapidos):
  python database/agregar_persona.py DNI "NOMBRES" "APELLIDO PATERNO" "APELLIDO MATERNO" PERFIL [--deuda 1500] [--reemplazar]

Perfiles: excelente | bueno | regular | atraso_leve | moroso | muy_moroso | perdida | sin_historial
Ejemplo:  python database/agregar_persona.py 70633741 "JOSE WILLIAM" "PALOMINO" "CAMARENA" bueno --reemplazar

Todo es FICTICIO (proyecto académico). Después de cambiar los JSON, reinicia el backend.
"""
import argparse, json, sys
from pathlib import Path

DATOS = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "data"
ENT = ["BANCO ANDINO (FICTICIO)", "CAJA PACIFICO (FICTICIA)", "FINANCIERA SOL (FICTICIA)", "COOPERATIVA CUMBRE (FICTICIA)"]

# calificación SBS, distribución, días de atraso, score, nivel, semáforo actual, semáforos 12 m, créditos, % impago
PERFILES = {
    "excelente":    ("NOR", {"NOR": 100}, 0,   850, "Puntaje alto",     "V", "VVVVVVVVVVVV", 1, 0.00, 600.0),
    "bueno":        ("NOR", {"NOR": 100}, 0,   740, "Puntaje alto",     "V", "VVVVVVVVVVVV", 2, 0.00, 2400.0),
    "regular":      ("NOR", {"NOR": 100}, 0,   620, "Puntaje regular",  "V", "VVVVVVVVVVAV", 2, 0.00, 3200.0),
    "atraso_leve":  ("CPP", {"NOR": 50, "CPP": 50}, 20, 540, "Puntaje regular", "A", "VVVVVVVVVVVA", 3, 0.10, 4800.0),
    "moroso":       ("DEF", {"NOR": 40, "DEF": 60}, 45, 380, "Puntaje bajo", "R", "VVVVVVVVVARR", 3, 0.10, 7600.0),
    "muy_moroso":   ("DUD", {"NOR": 40, "DUD": 60}, 120, 190, "Puntaje bajo", "R", "VVVVVVVVARRR", 4, 0.10, 18500.0),
    "perdida":      ("PER", {"NOR": 40, "PER": 60}, 365, 120, "Puntaje muy bajo", "R", "AARRRRRRRRRR", 2, 0.10, 9800.0),
    "sin_historial": ("NOR", {"NOR": 100}, 0,  500, "Puntaje regular",  "V", "VVVVVVVVVVVV", 0, 0.00, 0.0),
}
MORA = {"NOR": 0, "CPP": 1, "DEF": 2, "DUD": 3, "PER": 4}


def cargar(nombre):
    return json.loads((DATOS / nombre).read_text(encoding="utf-8"))


def guardar(nombre, datos):
    (DATOS / nombre).write_text(json.dumps(datos, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def poner(lista, clave, registro, reemplazar):
    for i, x in enumerate(lista):
        if x.get(clave) == registro[clave]:
            if not reemplazar:
                return "ya existía (usa --reemplazar)"
            lista[i] = registro
            return "reemplazado"
    lista.append(registro)
    return "agregado"


def digito(dni):
    return str(sum(int(c) for c in dni) % 10)   # dígito ficticio; no es el real de RENIEC


def armar(dni, nombres, paterno, materno, perfil, deuda):
    calif, dist, atraso, score, nivel, sem, sem12, creditos, pct_impago, deuda_base = PERFILES[perfil]
    deuda = float(deuda if deuda is not None else deuda_base)
    completo = f"{nombres} {paterno} {materno}".strip()
    distribucion = {k: dist.get(k, 0) for k in ("NOR", "CPP", "DEF", "DUD", "PER")}
    detalle = []
    if creditos:
        resto, cuota = deuda, round(deuda / creditos, 2)
        for i in range(creditos):
            saldo = round(resto if i == creditos - 1 else cuota, 2)
            resto -= saldo
            mala = i == 0 and calif != "NOR"            # el primer crédito lleva la mala calificación
            detalle.append({"entidad": ENT[i % len(ENT)], "calificacion": calif if mala else "NOR",
                            "saldoDeuda": saldo, "diasVencidos": atraso if mala else 0})
    sbs = {"dni": dni, "nombres": completo, "calificacion": calif, "distribucion": distribucion,
           "deudaTotal": deuda, "creditosActivos": creditos, "diasAtraso": atraso, "detalle": detalle}
    impaga = round(deuda * pct_impago, 2)
    hist = [{"periodo": p, "semaforo": s, "deuda": round(deuda * f, 2)}
            for p, s, f in (("2026-08", sem, 1.0), ("2026-07", sem12[-2], 1.08), ("2026-06", sem12[-3], 1.15))]
    buro = {"dni": dni, "nombres": completo, "score": score, "nivelScore": nivel, "semaforoActual": sem,
            "semaforos12m": sem12, "deudaTotal": deuda, "deudaImpaga": impaga, "creditosActivos": creditos,
            "diasAtraso": atraso, "historialPagos": hist}
    ident = {"dni": dni, "nombres": nombres, "apellidoPaterno": paterno, "apellidoMaterno": materno,
             "codigoVerificacion": digito(dni)}
    return sbs, buro, ident


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("dni"); ap.add_argument("nombres"); ap.add_argument("paterno"); ap.add_argument("materno")
    ap.add_argument("perfil", choices=sorted(PERFILES))
    ap.add_argument("--deuda", type=float, help="deuda total en soles (opcional)")
    ap.add_argument("--reemplazar", action="store_true")
    a = ap.parse_args()
    if not (a.dni.isdigit() and len(a.dni) == 8):
        sys.exit("El DNI debe tener 8 dígitos.")
    sbs, buro, ident = armar(a.dni, a.nombres.upper(), a.paterno.upper(), a.materno.upper(), a.perfil, a.deuda)
    for archivo, lista_clave, reg in (("reporte_sbs.json", "clientes", sbs), ("buro_credito.json", "clientes", buro),
                                      ("identidad_pruebas.json", "personas", ident)):
        d = cargar(archivo)
        print(f"{archivo}: {poner(d[lista_clave], 'dni', reg, a.reemplazar)}")
        guardar(archivo, d)


if __name__ == "__main__":
    main()
