#!/usr/bin/env python3
"""Firma l'exe del PC (Ed25519). Uso: firma_aggiornamento.py <build> <file.exe>   (chiave privata base64 nella variabile CAL_UPD_KEY)
Stampa SOLO la firma (base64). Il messaggio firmato e' «Calendario|<build>|<sha256 dell'exe>»: lo stesso che controlla il programma."""
import base64, hashlib, os, sys
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

def firma(build: int, exe: bytes, chiave_b64: str) -> str:
    k = Ed25519PrivateKey.from_private_bytes(base64.b64decode(chiave_b64.strip()))
    return base64.b64encode(k.sign(f"Calendario|{build}|{hashlib.sha256(exe).hexdigest()}".encode())).decode()

if __name__ == "__main__":
    key = os.environ.get("CAL_UPD_KEY", "")
    if not key:
        sys.exit("manca la chiave di firma (Secret CAL_UPD_KEY)")
    print(firma(int(sys.argv[1]), open(sys.argv[2], "rb").read(), key))
