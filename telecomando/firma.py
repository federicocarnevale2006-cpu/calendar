"""Firma l'exe del Telecomando (Ed25519, stessa chiave segreta di Calendario.exe). Uso: firma.py <build> <file.exe>
Stampa SOLO la firma. Il messaggio e' «TelecomandoPC|<build>|<sha256>», diverso da quello del Calendario."""
import base64, hashlib, os, sys
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

chiave = os.environ.get("CAL_UPD_KEY", "")
if not chiave:
    sys.exit("manca la chiave di firma (Secret CAL_UPD_KEY)")
k = Ed25519PrivateKey.from_private_bytes(base64.b64decode(chiave.strip()))
with open(sys.argv[2], "rb") as f:
    impronta = hashlib.sha256(f.read()).hexdigest()
print(base64.b64encode(k.sign(f"TelecomandoPC|{int(sys.argv[1])}|{impronta}".encode())).decode())
