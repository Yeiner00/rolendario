"""Genera las tablas de feriados nacionales que la app lleva dentro.

Rolendario no tiene permiso de Internet: los feriados viajan en el APK como
código Kotlin generado (utils/HolidayTables.kt). Este script los toma de la
biblioteca python-holidays (MIT), solo los nacionales, con nombres en español
(Estados Unidos, con los suyos en inglés).

Uso, una vez por versión anual (junto con las fechas de pago):

    python -m venv .venv-holidays
    .venv-holidays/Scripts/python -m pip install -r scripts/holidays-requirements.txt
    .venv-holidays/Scripts/python scripts/generate_holidays.py

Después: revisar el diff de HolidayTables.kt y correr las pruebas.
"""
from __future__ import annotations

import shutil
from pathlib import Path

import holidays

FIRST_YEAR = 2015
LAST_YEAR = 2035

# Latinoamérica de habla hispana, España y Estados Unidos. Puerto Rico queda
# fuera: la biblioteca solo lo trae con los feriados federales de EE. UU.
COUNTRIES = {
    "AR": "Argentina",
    "BO": "Bolivia",
    "CL": "Chile",
    "CO": "Colombia",
    "CR": "Costa Rica",
    "CU": "Cuba",
    "DO": "República Dominicana",
    "EC": "Ecuador",
    "SV": "El Salvador",
    "ES": "España",
    "US": "Estados Unidos",
    "GT": "Guatemala",
    "HN": "Honduras",
    "MX": "México",
    "NI": "Nicaragua",
    "PA": "Panamá",
    "PY": "Paraguay",
    "PE": "Perú",
    "UY": "Uruguay",
    "VE": "Venezuela",
}

# Idioma de los nombres; los demás países, en español.
LANGUAGES = {"US": "en_US"}

# Costa Rica: también los feriados de pago no obligatorio, como siempre mostró
# la app, y los nombres que ya conocen sus usuarios.
EXTRA_CATEGORIES = {"CR": ("optional",)}
RENAMES = {
    "CR": {
        "Día Internacional del Trabajo": "Día del Trabajo",
        "Anexión del Partido de Nicoya a Costa Rica": "Anexión del Partido de Nicoya",
        "Fiesta de Nuestra Señora de los Ángeles": "Virgen de los Ángeles",
        "Día de la Independencia": "Independencia de Costa Rica",
        "Día de la Abolición del Ejército": "Abolición del Ejército",
    }
}

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/java/io/github/yeiner00/rolendario/utils/HolidayTables.kt"
LICENSE_OUT = ROOT / "app/src/main/assets/licenses/holidays.txt"


def kotlin_string(text: str) -> str:
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


OBSERVED = " (observado)"


def rename(name: str, renames: dict[str, str]) -> str:
    # La traducción dice "(observado)", calco del inglés; aquí se dice "trasladado".
    moved = name.endswith(OBSERVED)
    base = name.removesuffix(OBSERVED)
    return renames.get(base, base) + (" (trasladado)" if moved else "")


def table(code: str) -> str:
    categories = ("public",) + EXTRA_CATEGORIES.get(code, ())
    days = holidays.country_holidays(
        code, years=range(FIRST_YEAR, LAST_YEAR + 1), categories=categories, language=LANGUAGES.get(code, "es")
    )
    renames = RENAMES.get(code, {})
    entries = []
    for date, name in sorted(days.items()):
        name = "; ".join(rename(part, renames) for part in name.split("; "))
        if "|" in name:
            raise ValueError(f"{code} {date}: el nombre no puede llevar '|'")
        entries.append(f"{date:%Y%m%d} {name}")
    return "|".join(entries)


def main() -> None:
    lines = [
        "// Generado por scripts/generate_holidays.py con python-holidays "
        f"{holidays.__version__} (MIT). No editar a mano.",
        "package io.github.yeiner00.rolendario.utils",
        "",
        f"internal const val HOLIDAY_FIRST_YEAR = {FIRST_YEAR}",
        f"internal const val HOLIDAY_LAST_YEAR = {LAST_YEAR}",
        "",
        "/** Código ISO del país → nombre en español, en orden alfabético por nombre. */",
        "internal val HOLIDAY_COUNTRIES: Map<String, String> = linkedMapOf(",
    ]
    ordered = sorted(COUNTRIES.items(), key=lambda item: item[1])
    lines += [f"    {kotlin_string(code)} to {kotlin_string(name)}," for code, name in ordered]
    lines += [
        ")",
        "",
        '/** Por país, "AAAAMMDD Nombre" separados por "|". Se lee al elegir el país. */',
        "internal fun holidayTable(country: String): String? = when (country) {",
    ]
    lines += [f"    {kotlin_string(code)} -> {kotlin_string(table(code))}" for code, _ in ordered]
    lines += ["    else -> null", "}", ""]
    OUT.write_text("\n".join(lines), encoding="utf-8", newline="\n")
    license_file = Path(holidays.__file__).parent.parent / f"holidays-{holidays.__version__}.dist-info/licenses/LICENSE"
    shutil.copyfile(license_file, LICENSE_OUT)
    print(f"{OUT.relative_to(ROOT)}: {len(COUNTRIES)} países, {FIRST_YEAR}–{LAST_YEAR}")


if __name__ == "__main__":
    main()
