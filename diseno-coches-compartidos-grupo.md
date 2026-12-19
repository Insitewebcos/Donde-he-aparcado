# Dónde aparqué — Coches compartidos en el grupo (diseño cerrado 14/12/2026)

## Idea
El coche deja de ser de cada móvil y pasa a ser del grupo: quien está en un
grupo ve la misma lista de coches, y altas, ediciones y borrados se propagan
a todos los miembros.

## Decisiones de Marcos (14/12/2026)
1. Al unirse a un grupo teniendo coches propios: la app PREGUNTA si añadirlos
   al grupo; no se mezclan directamente.
2. Al salir del grupo: el móvil se queda una COPIA LOCAL de los coches
   (sin sincronizar); los coches siguen en el grupo para los demás.
3. Puede editar y borrar CUALQUIERA del grupo, no solo quien creó el coche.

## Reglas de funcionamiento
- Sin grupo: coches locales en el móvil, como hasta ahora.
- Con grupo: coches en el servidor del grupo; misma lista para todos.
- Alta estando en grupo: se guarda en el grupo y lo ven todos.
- Borrado estando en grupo: desaparece para todos, con confirmación
  «Este coche desaparecerá para todo el grupo».
- Crear un grupo teniendo coches: preguntar «¿Compartir tus X coches con
  el grupo?»; si acepta, suben al servidor y quien se una los ve.
- Unirse a un grupo con coches: se descarga y se ve la lista del grupo.
- Unirse teniendo coches propios: preguntar si añadirlos; si un coche propio
  se llama igual que uno del grupo, avisar para no duplicar.
- Salir del grupo: copia local sin sincronizar en el móvil; el grupo
  conserva sus coches.
- Aparcamientos de un coche borrado: se conservan (cada aparcamiento guarda
  nombre y marca del coche al aparcar).
- Sin conexión: cambios en cola local y subida al recuperar red, como los
  aparcamientos.

## Técnica
- Backend: tabla de coches del grupo (id único, grupo, nombre, marca,
  creado por, fechas, borrado suave/tombstone para propagar eliminaciones).
- App: sincronizar al abrir «Mis coches», al volver a primer plano y tras
  cada alta/edición/borrado; caché local de la lista del grupo.
- Migración: primera apertura de la versión nueva estando en grupo, los
  coches locales suben una sola vez, con control de duplicados por nombre.
- Nombre único por grupo: avisar si ya existe un coche con ese nombre.
- Mostrar «añadido por» si se guarda el nombre del miembro (opcional).

## Momento de implementarlo
No subir versión nueva a la prueba cerrada mientras la 1.9 está en revisión
de Google; preparar y probar en canal interno, y publicar en la cerrada
cuando la 1.9 esté aprobada. Antes, asegurar que el código de la 1.9
(arreglo de grupo de Marcos en Cursor) está en GitHub.
