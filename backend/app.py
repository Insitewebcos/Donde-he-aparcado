"""Backend de grupos para la app Android «Dónde aparqué».

API mínima, sin dependencias (solo stdlib de Python) + SQLite.
Sin cuentas ni registro: el código de grupo (6 caracteres) es la única clave.
Solo se guarda el nombre visible que el usuario escribe al aparcar.

Contrato:
  POST /api/groups                     -> {"code": "ABC123"}
  GET  /api/groups/{code}              -> {"exists": true} o 404
  POST /api/groups/{code}/spots        -> 201 con el spot guardado
  GET  /api/groups/{code}/spots        -> {"spots": [...]} más reciente primero
  POST /api/groups/{code}/spots/{id}/photo -> 201 {"photo": true} (bytes JPEG)
  GET  /api/groups/{code}/spots/{id}/photo -> la foto JPEG, o 404 si no hay
  GET  /api/groups/{code}/cars         -> {"cars": [...]} coches del grupo
  POST /api/groups/{code}/cars         -> 201 con el coche creado (409 si el nombre ya existe)
  PUT  /api/groups/{code}/cars/{id}    -> 200 con el coche editado (409 si el nombre ya existe)
  DELETE /api/groups/{code}/cars/{id}  -> 200 {"deleted": true} (borrado suave)
  GET  /health                         -> {"status": "ok"}

  Coches compartidos del grupo (v2.0): la lista de coches es del grupo, no
  de cada móvil. Nombre único por grupo (sin distinguir mayúsculas) entre
  los coches no borrados. El borrado es suave (deleted_at) para que la
  eliminación se propague; los spots ya guardados conservan nombre y marca
  del coche como texto, así que no se ven afectados. Los clientes antiguos
  (v1.9 y anteriores) no llaman a estos endpoints y siguen funcionando.

  La foto es opcional por spot. En la lista, un spot con foto trae
  "photo_url": "/api/groups/{code}/spots/{id}/photo"; sin foto ese campo
  no aparece (los clientes antiguos lo ignoran). Las fotos se guardan
  como ficheros en PHOTOS_DIR (dentro del volumen persistente).

  El coche es opcional por spot (v1.6): en la lista, un spot con coche
  trae "car_name" y "car_brand" (la marca solo si tiene); sin coche esos
  campos no aparecen (los clientes antiguos los ignoran). Los spots
  guardados antes de la v1.6 no tienen coche y siguen funcionando tal cual.

Variables de entorno:
  PORT       puerto de escucha (por defecto 8000)
  DB_PATH    ruta del SQLite (por defecto /data/dondeaparque.db)
  PHOTOS_DIR carpeta de las fotos (por defecto /data/photos)
"""

import json
import os
import re
import secrets
import sqlite3
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse

PORT = int(os.environ.get("PORT", "8000"))
DB_PATH = os.environ.get("DB_PATH", "/data/dondeaparque.db")
PHOTOS_DIR = os.environ.get("PHOTOS_DIR", "/data/photos")

# Sin caracteres que se confundan: sin 0/O, 1/I/l.
CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
CODE_LEN = 6
CODE_RE = re.compile(r"^[A-HJ-NP-Z2-9]{6}$")

MAX_BODY_BYTES = 64 * 1024
MAX_PHOTO_BYTES = 5 * 1024 * 1024
JPEG_MAGIC = b"\xff\xd8\xff"

_db_lock = threading.Lock()


def get_db():
    directory = os.path.dirname(DB_PATH)
    if directory:
        os.makedirs(directory, exist_ok=True)
    conn = sqlite3.connect(DB_PATH, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL")
    conn.execute("PRAGMA foreign_keys=ON")
    conn.execute(
        """CREATE TABLE IF NOT EXISTS groups (
               code TEXT PRIMARY KEY,
               created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
           )"""
    )
    conn.execute(
        """CREATE TABLE IF NOT EXISTS spots (
               id INTEGER PRIMARY KEY AUTOINCREMENT,
               group_code TEXT NOT NULL REFERENCES groups(code),
               name TEXT NOT NULL DEFAULT '',
               lat REAL NOT NULL,
               lng REAL NOT NULL,
               time TEXT NOT NULL DEFAULT '',
               note TEXT NOT NULL DEFAULT '',
               address TEXT NOT NULL DEFAULT ''
           )"""
    )
    conn.execute("CREATE INDEX IF NOT EXISTS idx_spots_group ON spots(group_code, id DESC)")
    # Migración v1.4: foto opcional por spot. Solo si la columna no existe:
    # las BD ya creadas (con spots sin foto) siguen funcionando tal cual.
    cols = [r[1] for r in conn.execute("PRAGMA table_info(spots)").fetchall()]
    if "photo" not in cols:
        conn.execute("ALTER TABLE spots ADD COLUMN photo TEXT NOT NULL DEFAULT ''")
    # Migración v1.6: coche opcional por spot. Solo si las columnas no
    # existen: los spots guardados antes de la v1.6 no tienen coche y
    # siguen funcionando tal cual.
    if "car_name" not in cols:
        conn.execute("ALTER TABLE spots ADD COLUMN car_name TEXT NOT NULL DEFAULT ''")
    if "car_brand" not in cols:
        conn.execute("ALTER TABLE spots ADD COLUMN car_brand TEXT NOT NULL DEFAULT ''")
    # Migración v2.3.1: tipo de vehículo por spot.
    if "car_type" not in cols:
        conn.execute(
            "ALTER TABLE spots ADD COLUMN car_type TEXT NOT NULL DEFAULT 'coche'"
        )
    # Migración v2.0: coches compartidos del grupo. Tabla nueva; las BD ya
    # creadas la ganan al arrancar y los clientes antiguos ni la tocan.
    conn.execute(
        """CREATE TABLE IF NOT EXISTS cars (
               id INTEGER PRIMARY KEY AUTOINCREMENT,
               group_code TEXT NOT NULL REFERENCES groups(code),
               name TEXT NOT NULL,
               brand TEXT NOT NULL DEFAULT '',
               created_by TEXT NOT NULL DEFAULT '',
               created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
               updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
               deleted_at TEXT NOT NULL DEFAULT ''
           )"""
    )
    conn.execute("CREATE INDEX IF NOT EXISTS idx_cars_group ON cars(group_code, id)")
    # Migración v2.3.1: tipo de vehículo en los coches del grupo.
    car_cols = [r[1] for r in conn.execute("PRAGMA table_info(cars)").fetchall()]
    if "type" not in car_cols:
        conn.execute(
            "ALTER TABLE cars ADD COLUMN type TEXT NOT NULL DEFAULT 'coche'"
        )
    # Nombre único por grupo entre coches vivos (sin distinguir mayúsculas).
    conn.execute(
        """CREATE UNIQUE INDEX IF NOT EXISTS idx_cars_group_name
           ON cars(group_code, lower(name)) WHERE deleted_at = ''"""
    )
    conn.commit()
    return conn


DB = get_db()


def new_code():
    """Genera e inserta un código libre en el mismo lock (evita duplicados)."""
    for _ in range(20):
        code = "".join(secrets.choice(CODE_ALPHABET) for _ in range(CODE_LEN))
        try:
            with _db_lock:
                DB.execute("INSERT INTO groups (code) VALUES (?)", (code,))
                DB.commit()
            return code
        except sqlite3.IntegrityError:
            continue
    raise RuntimeError("no se pudo generar un código libre")


def parse_time(value):
    """Normaliza el timestamp a milisegundos (int). Acepta int, float o string."""
    if value is None or value == "":
        return 0
    try:
        return int(float(str(value).strip()))
    except (TypeError, ValueError):
        return 0


def spot_to_dict(row):
    spot = {
        "id": row["id"],
        "name": row["name"],
        "lat": row["lat"],
        "lng": row["lng"],
        "time": parse_time(row["time"]),
        "note": row["note"],
        "address": row["address"],
    }
    # Solo si el spot tiene foto: los clientes antiguos ignoran el campo.
    if row["photo"]:
        spot["photo_url"] = (
            f"/api/groups/{row['group_code']}/spots/{row['id']}/photo"
        )
    # Solo si el spot tiene coche: los clientes antiguos ignoran los campos.
    if row["car_name"]:
        spot["car_name"] = row["car_name"]
        if row["car_brand"]:
            spot["car_brand"] = row["car_brand"]
        spot["car_type"] = row["car_type"] or "coche"
    return spot


def car_to_dict(row):
    car = {
        "id": row["id"],
        "name": row["name"],
        "brand": row["brand"],
        "type": row["type"] or "coche",
        "created_by": row["created_by"],
        "created_at": row["created_at"],
        "updated_at": row["updated_at"],
    }
    return car


def photo_path(spot_id):
    os.makedirs(PHOTOS_DIR, exist_ok=True)
    return os.path.join(PHOTOS_DIR, f"{spot_id}.jpg")


def store_photo(spot_id, body):
    """Guarda la foto de forma atómica: temporal en el mismo directorio
    y os.replace, para que un corte a mitad de escritura no deje un JPEG
    truncado en la ruta definitiva (ni pise la foto anterior si la había).
    """
    destino = photo_path(spot_id)
    fd, temporal = tempfile.mkstemp(dir=PHOTOS_DIR, prefix=".tmp-", suffix=".jpg")
    try:
        with os.fdopen(fd, "wb") as fh:
            fh.write(body)
            fh.flush()
            os.fsync(fh.fileno())
        os.replace(temporal, destino)
    except BaseException:
        try:
            os.unlink(temporal)
        except OSError:
            pass
        raise


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    # -- utilidades -----------------------------------------------------
    def log_message(self, *args):  # sin logs ruidosos
        pass

    def _content_length(self):
        """Content-Length como int, o None si no es numérico (petición mala).

        Sin esto, un Content-Length no numérico lanzaba ValueError sin
        capturar y tumbaba el hilo de la petición en vez de dar un 400.
        """
        raw = self.headers.get("Content-Length")
        if raw is None:
            return 0
        try:
            return int(raw.strip())
        except (ValueError, AttributeError):
            return None

    def _discard_unread_body(self):
        # HTTP/1.1 reutiliza la conexión: si una ruta responde sin leer el
        # cuerpo (p. ej. POST /api/groups), esos bytes se interpretarían como
        # el método de la siguiente petición («{}GET» -> 501) y romperían la
        # subida/descarga siguiente del grupo. Consumir siempre lo no leído.
        if getattr(self, "_body_done", True):
            return
        self._body_done = True
        length = self._content_length()
        if length is None or length < 0:
            # No se sabe cuánto cuerpo queda: no reutilizar la conexión.
            self.close_connection = True
            return
        if length <= 0:
            return
        if length > MAX_PHOTO_BYTES:
            self.close_connection = True
            return
        try:
            self.rfile.read(length)
        except OSError:
            self.close_connection = True

    def send_json(self, status, payload):
        self._discard_unread_body()
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(body)

    def send_bytes(self, status, body, content_type):
        self._discard_unread_body()
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(body)

    def read_json(self):
        length = self._content_length()
        if length is None or length <= 0 or length > MAX_BODY_BYTES:
            # None -> la ruta responde 400; el cuerpo no leído se descarta
            # (o se cierra la conexión si el Content-Length era inválido).
            return None
        self._body_done = True
        try:
            return json.loads(self.rfile.read(length).decode("utf-8"))
        except (ValueError, UnicodeDecodeError):
            return None

    def read_raw(self, max_bytes):
        length = self._content_length()
        if length is None or length <= 0 or length > max_bytes:
            return None
        self._body_done = True
        try:
            return self.rfile.read(length)
        except (OSError, ValueError):
            return None

    def group_exists(self, code):
        with _db_lock:
            return DB.execute("SELECT 1 FROM groups WHERE code = ?", (code,)).fetchone() is not None

    def valid_group(self, code):
        """True si el código tiene formato válido y el grupo existe."""
        return bool(CODE_RE.match(code)) and self.group_exists(code)

    def parse_car_body(self):
        """Lee {name, brand, created_by} del cuerpo; None si no es válido."""
        data = self.read_json()
        if not isinstance(data, dict):
            return None
        name = str(data.get("name") or "").strip()[:200]
        if not name:
            return None
        tipo = str(data.get("type") or "coche").strip().lower()
        if tipo not in ("coche", "moto", "furgoneta", "autocaravana", "camper", "camion"):
            tipo = "coche"
        return {
            "name": name,
            "brand": str(data.get("brand") or "").strip()[:200],
            "type": tipo,
            "created_by": str(data.get("created_by") or "").strip()[:200],
        }

    def car_name_taken(self, code, name, exclude_id=0):
        """Coche vivo del grupo con ese nombre (sin mayúsculas), o None."""
        with _db_lock:
            return DB.execute(
                """SELECT * FROM cars
                   WHERE group_code = ? AND deleted_at = ''
                     AND lower(name) = lower(?) AND id != ?""",
                (code, name, exclude_id),
            ).fetchone()

    # -- rutas ----------------------------------------------------------
    def do_GET(self):
        self._body_done = False
        path = urlparse(self.path).path.rstrip("/") or "/"
        if path == "/health":
            self.send_json(200, {"status": "ok"})
            return
        if path == "/":
            self.send_json(200, {"service": "donde-aparque-backend", "status": "ok"})
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)", path)
        if m:
            code = m.group(1).upper()
            if not CODE_RE.match(code):
                self.send_json(404, {"exists": False})
                return
            if self.group_exists(code):
                self.send_json(200, {"exists": True})
            else:
                self.send_json(404, {"exists": False})
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/spots/(\d+)/photo", path)
        if m:
            code = m.group(1).upper()
            spot_id = int(m.group(2))
            if not CODE_RE.match(code) or not self.group_exists(code):
                self.send_json(404, {"error": "group not found"})
                return
            with _db_lock:
                row = DB.execute(
                    "SELECT photo FROM spots WHERE id = ? AND group_code = ?",
                    (spot_id, code),
                ).fetchone()
            if row is None or not row["photo"]:
                self.send_json(404, {"error": "photo not found"})
                return
            try:
                with open(photo_path(spot_id), "rb") as fh:
                    body = fh.read()
            except OSError:
                self.send_json(404, {"error": "photo not found"})
                return
            self.send_bytes(200, body, "image/jpeg")
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/spots", path)
        if m:
            code = m.group(1).upper()
            if not CODE_RE.match(code) or not self.group_exists(code):
                self.send_json(404, {"error": "group not found"})
                return
            with _db_lock:
                rows = DB.execute(
                    "SELECT * FROM spots WHERE group_code = ? ORDER BY time DESC, id DESC",
                    (code,),
                ).fetchall()
            self.send_json(200, {"spots": [spot_to_dict(r) for r in rows]})
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/cars", path)
        if m:
            code = m.group(1).upper()
            if not self.valid_group(code):
                self.send_json(404, {"error": "group not found"})
                return
            with _db_lock:
                rows = DB.execute(
                    """SELECT * FROM cars
                       WHERE group_code = ? AND deleted_at = ''
                       ORDER BY lower(name), id""",
                    (code,),
                ).fetchall()
            self.send_json(200, {"cars": [car_to_dict(r) for r in rows]})
            return
        self.send_json(404, {"error": "not found"})

    def do_POST(self):
        self._body_done = False
        path = urlparse(self.path).path.rstrip("/") or "/"
        if path == "/api/groups":
            try:
                code = new_code()
            except RuntimeError:
                self.send_json(500, {"error": "could not generate code"})
                return
            self.send_json(201, {"code": code})
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/spots/(\d+)/photo", path)
        if m:
            code = m.group(1).upper()
            spot_id = int(m.group(2))
            if not CODE_RE.match(code) or not self.group_exists(code):
                self.send_json(404, {"error": "group not found"})
                return
            with _db_lock:
                row = DB.execute(
                    "SELECT id FROM spots WHERE id = ? AND group_code = ?",
                    (spot_id, code),
                ).fetchone()
            if row is None:
                self.send_json(404, {"error": "spot not found"})
                return
            body = self.read_raw(MAX_PHOTO_BYTES)
            if body is None or not body.startswith(JPEG_MAGIC):
                self.send_json(400, {"error": "jpeg body required (max 5 MB)"})
                return
            try:
                store_photo(spot_id, body)
            except OSError:
                self.send_json(500, {"error": "could not store photo"})
                return
            with _db_lock:
                DB.execute(
                    "UPDATE spots SET photo = ? WHERE id = ?",
                    (f"{spot_id}.jpg", spot_id),
                )
                DB.commit()
            self.send_json(201, {"photo": True})
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/spots", path)
        if m:
            code = m.group(1).upper()
            if not CODE_RE.match(code) or not self.group_exists(code):
                self.send_json(404, {"error": "group not found"})
                return
            data = self.read_json()
            if not isinstance(data, dict):
                self.send_json(400, {"error": "invalid json body"})
                return
            try:
                lat = float(data["lat"])
                lng = float(data["lng"])
            except (KeyError, TypeError, ValueError):
                self.send_json(400, {"error": "lat and lng are required numbers"})
                return
            if not (-90 <= lat <= 90 and -180 <= lng <= 180):
                self.send_json(400, {"error": "lat/lng out of range"})
                return
            spot = {
                "name": str(data.get("name") or "")[:200],
                "lat": lat,
                "lng": lng,
                "time": str(parse_time(data.get("time"))),
                "note": str(data.get("note") or "")[:1000],
                "address": str(data.get("address") or "")[:500],
                "car_name": str(data.get("car_name") or "")[:200],
                "car_brand": str(data.get("car_brand") or "")[:200],
                "car_type": (
                    str(data.get("car_type") or "coche").strip().lower()
                    if str(data.get("car_type") or "coche").strip().lower()
                    in ("coche", "moto", "furgoneta", "autocaravana", "camper", "camion")
                    else "coche"
                ),
            }
            with _db_lock:
                cur = DB.execute(
                    """INSERT INTO spots (group_code, name, lat, lng, time, note, address,
                                         car_name, car_brand, car_type)
                       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    (code, spot["name"], spot["lat"], spot["lng"], spot["time"], spot["note"], spot["address"],
                     spot["car_name"], spot["car_brand"], spot["car_type"]),
                )
                DB.commit()
                row = DB.execute("SELECT * FROM spots WHERE id = ?", (cur.lastrowid,)).fetchone()
            self.send_json(201, spot_to_dict(row))
            return
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/cars", path)
        if m:
            code = m.group(1).upper()
            if not self.valid_group(code):
                self.send_json(404, {"error": "group not found"})
                return
            car = self.parse_car_body()
            if car is None:
                self.send_json(400, {"error": "name is required"})
                return
            existing = self.car_name_taken(code, car["name"])
            if existing is not None:
                self.send_json(409, {"error": "car name already exists",
                                     "car": car_to_dict(existing)})
                return
            try:
                with _db_lock:
                    cur = DB.execute(
                        """INSERT INTO cars (group_code, name, brand, type, created_by)
                           VALUES (?, ?, ?, ?, ?)""",
                        (code, car["name"], car["brand"], car["type"], car["created_by"]),
                    )
                    DB.commit()
                    row = DB.execute("SELECT * FROM cars WHERE id = ?",
                                     (cur.lastrowid,)).fetchone()
            except sqlite3.IntegrityError:
                # Carrera con otro alta del mismo nombre: manda el índice único.
                existing = self.car_name_taken(code, car["name"])
                self.send_json(409, {"error": "car name already exists",
                                     "car": car_to_dict(existing) if existing else None})
                return
            self.send_json(201, car_to_dict(row))
            return
        self.send_json(404, {"error": "not found"})

    def do_PUT(self):
        self._body_done = False
        path = urlparse(self.path).path.rstrip("/") or "/"
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/cars/(\d+)", path)
        if not m:
            self.send_json(404, {"error": "not found"})
            return
        code = m.group(1).upper()
        car_id = int(m.group(2))
        if not self.valid_group(code):
            self.send_json(404, {"error": "group not found"})
            return
        car = self.parse_car_body()
        if car is None:
            self.send_json(400, {"error": "name is required"})
            return
        existing = self.car_name_taken(code, car["name"], exclude_id=car_id)
        if existing is not None:
            self.send_json(409, {"error": "car name already exists",
                                 "car": car_to_dict(existing)})
            return
        try:
            with _db_lock:
                cur = DB.execute(
                    """UPDATE cars
                       SET name = ?, brand = ?, type = ?,
                           updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
                       WHERE id = ? AND group_code = ? AND deleted_at = ''""",
                    (car["name"], car["brand"], car["type"], car_id, code),
                )
                DB.commit()
                row = DB.execute("SELECT * FROM cars WHERE id = ?", (car_id,)).fetchone()
        except sqlite3.IntegrityError:
            existing = self.car_name_taken(code, car["name"], exclude_id=car_id)
            self.send_json(409, {"error": "car name already exists",
                                 "car": car_to_dict(existing) if existing else None})
            return
        if cur.rowcount == 0 or row is None:
            self.send_json(404, {"error": "car not found"})
            return
        self.send_json(200, car_to_dict(row))

    def do_DELETE(self):
        self._body_done = False
        path = urlparse(self.path).path.rstrip("/") or "/"
        m = re.fullmatch(r"/api/groups/([A-Za-z0-9]+)/cars/(\d+)", path)
        if not m:
            self.send_json(404, {"error": "not found"})
            return
        code = m.group(1).upper()
        car_id = int(m.group(2))
        if not self.valid_group(code):
            self.send_json(404, {"error": "group not found"})
            return
        # Borrado suave e idempotente: si ya estaba borrado, también es 200
        # (otro miembro pudo borrarlo antes; el resultado es el mismo).
        with _db_lock:
            cur = DB.execute(
                """UPDATE cars
                   SET deleted_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now'),
                       updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
                   WHERE id = ? AND group_code = ? AND deleted_at = ''""",
                (car_id, code),
            )
            DB.commit()
            exists = DB.execute(
                "SELECT 1 FROM cars WHERE id = ? AND group_code = ?",
                (car_id, code),
            ).fetchone()
        if exists is None:
            self.send_json(404, {"error": "car not found"})
            return
        self.send_json(200, {"deleted": True, "already_deleted": cur.rowcount == 0})

    def do_OPTIONS(self):
        self._body_done = False
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.send_header("Content-Length", "0")
        self.end_headers()


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
    print(f"donde-aparque-backend escuchando en 0.0.0.0:{PORT} (DB: {DB_PATH})", flush=True)
    server.serve_forever()
