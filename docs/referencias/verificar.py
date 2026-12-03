#!/usr/bin/env python3
"""Verifica referencias.bib contra Crossref.

Uso:
    python docs/referencias/verificar.py            # verifica con la caché local
    python docs/referencias/verificar.py --refrescar  # vuelve a consultar Crossref

Para cada entrada con campo ``doi`` descarga (o lee de ``crossref/``) el
registro de https://api.crossref.org/works/<DOI> y compara título, primer
autor, año, volumen, número y páginas. Si algo no coincide, termina con
código 1 y muestra la diferencia.

El objetivo es que ninguna referencia se transcriba a mano: los datos del
.bib salen de la misma respuesta de Crossref que se guarda como evidencia.
"""

from __future__ import annotations

import argparse
import html
import json
import os
import re
import sys
import unicodedata
import urllib.parse
import urllib.request

AQUI = os.path.dirname(os.path.abspath(__file__))
BIB = os.path.join(os.path.dirname(AQUI), "referencias.bib")
CACHE = os.path.join(AQUI, "crossref")
AGENTE = "sgiri-e2/1.0 (mailto:amendozab5@uteq.edu.ec)"


def normalizar(texto: str) -> str:
    """Deja solo letras y dígitos, sin acentos ni marcas de LaTeX."""
    texto = texto.replace(r"\&", "&").replace("{", "").replace("}", "")
    texto = texto.replace("--", "-").replace("\\", " ")
    texto = unicodedata.normalize("NFKD", texto)
    texto = "".join(c for c in texto if not unicodedata.combining(c))
    texto = re.sub(r"[^0-9a-zA-Z]+", " ", texto)
    return re.sub(r"\s+", " ", texto).strip().lower()


def leer_bib(ruta: str) -> list[dict[str, str]]:
    """Parser mínimo: una entrada por bloque @tipo{clave, campo = {valor}, ...}.

    En este .bib cada campo ocupa una sola línea, de modo que basta con
    reconocer la cabecera y las líneas ``campo = {valor},``.
    """
    with open(ruta, encoding="utf-8") as fh:
        lineas = fh.readlines()

    entradas: list[dict[str, str]] = []
    actual: dict[str, str] | None = None

    for linea in lineas:
        limpia = linea.strip()
        if limpia.startswith("@"):
            if actual is not None:
                entradas.append(actual)
            cabecera = re.match(r"@(\w+)\{([^,]+),", limpia)
            actual = (
                {"_tipo": cabecera.group(1).lower(), "_clave": cabecera.group(2).strip()}
                if cabecera
                else None
            )
            continue
        if actual is None:
            continue
        coincidencia = re.match(r"(\w+)\s*=\s*\{(.*)\},?\s*$", limpia)
        if coincidencia:
            actual[coincidencia.group(1).lower()] = coincidencia.group(2)

    if actual is not None:
        entradas.append(actual)
    return entradas


def consultar(doi: str, refrescar: bool) -> dict:
    os.makedirs(CACHE, exist_ok=True)
    ruta = os.path.join(CACHE, doi.replace("/", "_") + ".json")
    if refrescar or not os.path.exists(ruta):
        url = "https://api.crossref.org/works/" + urllib.parse.quote(doi)
        peticion = urllib.request.Request(url, headers={"User-Agent": AGENTE})
        with urllib.request.urlopen(peticion, timeout=60) as respuesta:
            crudo = respuesta.read()
        with open(ruta, "wb") as fh:
            fh.write(crudo)
    with open(ruta, encoding="utf-8") as fh:
        return json.load(fh)["message"]


def comparar(entrada: dict[str, str], registro: dict) -> list[str]:
    fallos: list[str] = []
    esperado_titulo = normalizar(entrada.get("title", ""))
    real_titulo = normalizar(html.unescape((registro.get("title") or [""])[0]))
    if esperado_titulo != real_titulo:
        fallos.append(f"título: .bib={esperado_titulo!r} crossref={real_titulo!r}")

    autores = registro.get("author") or []
    if autores:
        familia = normalizar(autores[0].get("family", ""))
        esperado_autor = normalizar(entrada.get("author", "").split(" and ")[0].split(",")[0])
        if familia != esperado_autor:
            fallos.append(f"primer autor: .bib={esperado_autor!r} crossref={familia!r}")

    anio_bib = re.search(r"\d{4}", entrada.get("date", ""))
    anio_real = registro.get("issued", {}).get("date-parts", [[None]])[0][0]
    if anio_bib and anio_real and int(anio_bib.group()) != int(anio_real):
        fallos.append(f"año: .bib={anio_bib.group()} crossref={anio_real}")

    for campo, clave in (("volume", "volume"), ("number", "issue"), ("pages", "page")):
        valor_bib = entrada.get(campo)
        valor_real = registro.get(clave)
        if valor_bib and valor_real:
            if normalizar(valor_bib) != normalizar(str(valor_real)):
                fallos.append(f"{campo}: .bib={valor_bib!r} crossref={valor_real!r}")

    contenedor_bib = entrada.get("journaltitle") or entrada.get("booktitle")
    contenedor_real = html.unescape((registro.get("container-title") or [""])[0])
    if contenedor_bib and contenedor_real:
        if normalizar(contenedor_bib) != normalizar(contenedor_real):
            fallos.append(
                f"revista/libro: .bib={contenedor_bib!r} crossref={contenedor_real!r}"
            )
    return fallos


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--refrescar", action="store_true", help="ignora la caché y consulta Crossref")
    args = parser.parse_args()

    entradas = [e for e in leer_bib(BIB) if e.get("doi")]
    if not entradas:
        print("No se encontraron entradas con DOI.", file=sys.stderr)
        return 1

    con_fallos = 0
    for entrada in entradas:
        doi = entrada["doi"].strip()
        try:
            registro = consultar(doi, args.refrescar)
        except Exception as exc:  # noqa: BLE001
            print(f"[ERROR]  {entrada['_clave']:<20} {doi}  ->  {exc}")
            con_fallos += 1
            continue
        fallos = comparar(entrada, registro)
        if fallos:
            con_fallos += 1
            print(f"[FALLA]  {entrada['_clave']:<20} {doi}")
            for fallo in fallos:
                print(f"         - {fallo}")
        else:
            print(f"[OK]     {entrada['_clave']:<20} {doi}")

    print()
    print(f"{len(entradas) - con_fallos}/{len(entradas)} entradas coinciden con Crossref.")
    if con_fallos:
        print("Corrija el .bib o el DOI antes de compilar: un DOI con datos distintos anula la entrega.")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
