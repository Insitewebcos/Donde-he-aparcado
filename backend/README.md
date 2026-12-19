# donde-aparque-backend

Backend de grupos para la app Android «Dónde aparqué» (`es.insiteweb.dondeaparque`).

API mínima en Python (solo stdlib) + SQLite. Sin cuentas ni registro: el código
de grupo de 6 caracteres es la única clave. Solo se guarda el nombre visible
que el usuario escribe al aparcar, la posición, la hora, la nota y la dirección.

## API

| Método | Ruta | Respuesta |
| ------ | ---- | --------- |
| POST | `/api/groups` | `201 {"code": "ABC123"}` |
| GET | `/api/groups/{code}` | `200 {"exists": true}` o `404` |
| POST | `/api/groups/{code}/spots` | `201` con el spot guardado |
| GET | `/api/groups/{code}/spots` | `200 {"spots": [...]}` más reciente primero |
| POST | `/api/groups/{code}/spots/{id}/photo` | `201 {"photo": true}` (bytes JPEG, máx. 5 MB) |
| GET | `/api/groups/{code}/spots/{id}/photo` | `200` la foto JPEG, o `404` si no hay |
| GET | `/api/groups/{code}/cars` | `200 {"cars": [...]}` coches del grupo |
| POST | `/api/groups/{code}/cars` | `201` con el coche creado (`409` si el nombre ya existe) |
| PUT | `/api/groups/{code}/cars/{id}` | `200` con el coche editado (`409` si el nombre ya existe) |
| DELETE | `/api/groups/{code}/cars/{id}` | `200 {"deleted": true}` (borrado suave, idempotente) |
| GET | `/health` | `200 {"status": "ok"}` |

Coches compartidos del grupo (v2.0): cuerpo `{name, brand, created_by}`;
nombre único por grupo entre coches no borrados (sin distinguir
mayúsculas). La tabla `cars` se crea sola al arrancar sobre la BD
existente; los clientes antiguos no llaman a estos endpoints.

Cuerpo de un spot (JSON): `{name, lat, lng, time, note, address}`.
Un spot con foto trae además `"photo_url": "/api/groups/{code}/spots/{id}/photo"`;
sin foto ese campo no aparece (los clientes antiguos lo ignoran). Las fotos se
guardan como ficheros `{id}.jpg` en `PHOTOS_DIR` (dentro del volumen persistente).
Un spot con coche (v1.6) trae además `"car_name"` y `"car_brand"` (la marca
solo si tiene); sin coche esos campos no aparecen (los clientes antiguos los
ignoran). Los spots guardados antes de la v1.6 no tienen coche y se devuelven
sin esos campos.

El código de grupo usa el alfabeto `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`
(sin `0`/`O`, `1`/`I`/`l` para que no se confundan al dictarlo).

## Variables de entorno

- `PORT` — puerto de escucha (por defecto `8000`).
- `DB_PATH` — ruta del SQLite (por defecto `/data/dondeaparque.db`).
  En Coolify `/data` es un volumen persistente, así los grupos sobreviven
  a los redespliegues.
- `PHOTOS_DIR` — carpeta de las fotos de los spots (por defecto
  `/data/photos`, también dentro del volumen persistente).

## Local

```sh
docker build -t donde-aparque-backend .
docker run --rm -p 8000:8000 -v "$PWD/data:/data" donde-aparque-backend
curl -X POST http://localhost:8000/api/groups
```

## Despliegue

Despliegue previsto con Coolify en el VPS COS, detrás de Traefik con HTTPS:
`https://donde-aparque.insiteweb.es`

### Vía sin git (lista para usar)

El token de API de Coolify disponible (`n8n-auto-update`) solo tiene permisos
Read + Deploy: crear proyectos y aplicaciones exige el permiso `write`
(verificado 03/12/2026: `POST /api/v1/projects` y
`POST /api/v1/applications/dockerfile` devuelven
`403 {"message":"Missing required permissions: write"}`).
Por eso el despliegue se hace con un Dockerfile autocontenido, sin repo Git:

- `Dockerfile.coolify` — el Dockerfile que se pega en Coolify
  («New Application → Dockerfile without git»); lleva `app.py` incrustado
  en base64. **Al cambiar `app.py`, regenerar este fichero** con
  `python3 gen_dockerfile.py` (mismo directorio; verifica que lo generado
  decodifica al `app.py` original). El base64 va troceado en líneas de
  100 caracteres y la compilación incluye `py_compile`: la versión
  anterior, de una sola línea gigante, se corrompió dos veces al pegarla
  a mano en el editor de Coolify a través del navegador (03/12/2026).

Pasos en el panel de Coolify (https://coolify.insiteweb.es):
1. Projects → New Project «Donde aparque» (environment `production`).
2. New Resource → Application → «Dockerfile» (without git) → pegar el
   contenido de `Dockerfile.coolify` → servidor VPS COS →
   `ports_exposes` 8000 → dominio `https://donde-aparque.insiteweb.es` →
   health check activado, path `/health`, puerto 8000.
3. En la app: Storages → Add persistent storage, nombre
   `donde-aparque-data`, mount path `/data` → redeploy.
   (Sin este volumen, los grupos se pierden en cada redespliegue.)

Alternativa: si se añade el permiso `write` al token de API de Coolify,
todo lo anterior se puede hacer por API (`POST /api/v1/projects`,
`POST /api/v1/applications/dockerfile`, `POST /applications/{uuid}/storages`,
`POST /api/v1/deploy`) y verificar con peticiones reales.

### Vía GitHub (no disponible hoy)

El token de GitHub disponible tampoco puede crear repos
(`POST /user/repos` → 403 «Resource not accessible by personal access
token»), así que no hay repo `Insitewebcos/donde-aparque-backend`.
Si Marcos crea el repo (o amplía el token), la app puede pasarse a
«Public repository» con build pack `dockerfile` y `Dockerfile` normal.

