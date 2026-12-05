"""Genera el par de claves RS256 en los volúmenes compartidos.

Se ejecuta una vez como servicio `claves` de docker compose. La clave privada
solo se monta en svc-identidad; la pública en el gateway y en los servicios que
verifican tokens. Ninguna de las dos se versiona.
"""

from __future__ import annotations

import os
import sys

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa


def generar(destino_publico: str, destino_privado: str | None = None) -> None:
    destino_privado = destino_privado or destino_publico
    os.makedirs(destino_publico, exist_ok=True)
    os.makedirs(destino_privado, exist_ok=True)
    privada = os.path.join(destino_privado, "jwt_private.pem")
    publica = os.path.join(destino_publico, "jwt_public.pem")
    if os.path.exists(privada) and os.path.exists(publica):
        print("claves ya existentes")
        return
    clave = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    with open(privada, "wb") as fh:
        fh.write(
            clave.private_bytes(
                encoding=serialization.Encoding.PEM,
                format=serialization.PrivateFormat.PKCS8,
                encryption_algorithm=serialization.NoEncryption(),
            )
        )
    with open(publica, "wb") as fh:
        fh.write(
            clave.public_key().public_bytes(
                encoding=serialization.Encoding.PEM,
                format=serialization.PublicFormat.SubjectPublicKeyInfo,
            )
        )
    os.chmod(privada, 0o644)
    os.chmod(publica, 0o644)
    print(f"claves generadas: pública={publica} privada={privada}")


if __name__ == "__main__":
    generar(
        sys.argv[1] if len(sys.argv) > 1 else "/run/claves",
        sys.argv[2] if len(sys.argv) > 2 else None,
    )
