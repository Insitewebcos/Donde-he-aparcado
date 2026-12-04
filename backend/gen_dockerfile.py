#!/usr/bin/env python3
"""Regenera Dockerfile.coolify desde app.py.

El base64 va troceado en líneas de 100 caracteres: la versión anterior
(una sola línea gigante) se corrompió dos veces al pegarla a mano en el
editor de Coolify a través del navegador (03/12/2026). La compilación
incluye `python3 -m py_compile /app/app.py` para que un pegado corrupto
falle en la compilación en vez de desplegar un contenedor roto.

Los trozos van TODOS en un solo RUN con continuaciones `&& \\`: Docker
cuenta capas por instrucción RUN, no por línea. Con un RUN por trozo la
v1.4 (169 trozos) superó el límite de profundidad de BuildKit ("max depth
exceeded" en el paso 130, despliegue fallido 03/12 22:40); en un solo RUN
el Dockerfile entero son ~8 capas.

Uso: python3 gen_dockerfile.py   (desde backend/)
Verifica al final que lo generado decodifica al app.py original.
"""
import base64
import py_compile
import re
import tempfile
import os

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = open(os.path.join(HERE, "app.py"), "rb").read()
b64 = base64.b64encode(SRC).decode()
chunks = [b64[i:i + 100] for i in range(0, len(b64), 100)]

lines = []
lines.append("FROM python:3.12-slim")
lines.append("")
lines.append("# Despliegue Coolify sin git: app.py va incrustado en base64, troceado")
lines.append("# en líneas cortas para que el pegado en el editor no lo corrompa.")
lines.append("# El original editable vive en app.py (misma carpeta).")
lines.append("RUN apt-get update && apt-get install -y --no-install-recommends curl \\")
lines.append("    && rm -rf /var/lib/apt/lists/* \\")
lines.append("    && mkdir -p /app /data")
lines.append("")
lines.append("WORKDIR /app")
# Un solo RUN para todos los trozos: una sola capa, líneas cortas.
for j, c in enumerate(chunks):
    op = ">" if j == 0 else ">>"
    cont = " \\" if j < len(chunks) - 1 else ""
    prefix = "RUN echo " if j == 0 else " && echo "
    lines.append(f"{prefix}'{c}' {op} /tmp/app.py.b64{cont}")
lines.append("RUN base64 -d /tmp/app.py.b64 > /app/app.py && python3 -m py_compile /app/app.py && rm /tmp/app.py.b64")
lines.append("")
lines.append("ENV PORT=8000")
lines.append("ENV DB_PATH=/data/dondeaparque.db")
lines.append("")
lines.append("EXPOSE 8000")
lines.append("")
lines.append("HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \\")
lines.append("    CMD curl -fsS http://127.0.0.1:8000/health || exit 1")
lines.append("")
lines.append('CMD ["python", "app.py"]')

out = os.path.join(HERE, "Dockerfile.coolify")
open(out, "w").write("\n".join(lines) + "\n")

# Verificación: simular los echo y compilar lo decodificado.
txt = open(out).read()
parts = re.findall(r"echo '([A-Za-z0-9+/=]+)' >>? /tmp/app.py.b64", txt)
decoded = base64.b64decode("".join(parts))
assert decoded == SRC, "lo generado no decodifica al app.py original"
with tempfile.NamedTemporaryFile("wb", suffix=".py", delete=False) as fh:
    fh.write(decoded)
    tmp = fh.name
py_compile.compile(tmp, doraise=True)
os.unlink(tmp)
print(f"OK: {out} ({len(chunks)} trozos, {len(b64)} caracteres base64, verificado)")
