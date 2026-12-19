# Dónde aparqué

App nativa de Android para guardar las coordenadas GPS de donde aparcas el
coche y volver a por él al día siguiente sin olvidar dónde lo dejaste.

**Versión 2.0 (14/12/2026):** coches compartidos del grupo: estando en un
grupo, la lista de coches es del grupo y la ve todo el mundo; altas,
ediciones y borrados se propagan (cualquiera puede borrar, con aviso de que
desaparece para todo el grupo). Al crear un grupo o unirse a uno teniendo
coches propios, la app pregunta si compartirlos, sin mezclar directamente y
sin duplicar nombres que ya existan en el grupo. Al salir del grupo, el
móvil se queda una copia local de los coches. Sin conexión, los cambios
quedan en cola y se suben al recuperar red. Backend con tabla y endpoints
de coches (`/api/groups/{code}/cars`); requiere redeploy del backend en
Coolify (sin tocar el volumen) para que la sincronización funcione; los
clientes antiguos siguen funcionando contra el backend nuevo.

**Versión 1.9 (10/12/2026):** las posiciones del grupo se ven en Inicio y
se sincronizan entre móviles.

**Versión 1.8 (09/12/2026):** Inicio ya no lleva las secciones «Mis coches»
ni «Grupo»: los coches y el grupo se gestionan solo desde el menú hamburguesa
(☰). La lista de aparcamientos del grupo ahora se ve dentro de la pantalla
«Grupo», bajo los datos del grupo. Sin cambios de backend.

**Versión 1.7 (09/12/2026):** menú hamburguesa (☰) arriba a la derecha con
«Añadir Coche» y «Grupo». «Añadir Coche» abre la gestión de coches (lista,
alta y edición de nombre y marca; el borrado sigue con confirmación). «Grupo»
muestra los datos del grupo si ya hay uno (código con botones «Copiar código»
y «Compartir» para enviarlo por WhatsApp u otro medio) o crear/unirse si no
lo hay. Ambas pantallas tienen «Volver a Inicio» (y el botón «atrás» del
sistema también vuelve a Inicio). La sección «Mis coches» de Inicio sigue
como resumen y su botón abre la gestión de coches; lo mismo la sección
«Grupo». Sin cambios de backend.

**Versión 1.6 (09/12/2026):** coches: cada usuario da de alta sus coches
en «Mis coches» (nombre obligatorio, marca opcional) y al guardar dónde
aparca tiene que elegir uno obligatoriamente; el coche queda en la
posición (local y grupo), así el grupo ve qué coche está aparcado dónde.
Las posiciones guardadas antes de la 1.6 no tienen coche y se muestran
sin coche. El backend (`backend/`) acepta, guarda y devuelve el campo
coche en los spots; los clientes antiguos que no lo envían siguen
funcionando.

**Versión 1.5 (04/12/2026):** cada miembro del grupo puede eliminar de su
propia vista las posiciones del grupo (papelera en cada tarjeta; solo se
oculta en ese móvil, los demás la siguen viendo).

**Versión 1.4 (03/12/2026):** foto opcional por aparcamiento, visible para
el grupo (cámara o galería, máx. 1280 px JPEG ~80); backend con endpoints
de foto en `backend/`.

**Versión 1.3 (03/12/2026):** sincronización offline: al entrar o pulsar
«Actualizar», los aparcamientos guardados sin conexión se suben al grupo.

**Versión 1.2 (03/12/2026):** grupos: varios teléfonos se unen con un
código de 6 caracteres y ven dónde ha aparcado cada uno; sin cuentas ni
registro. Backend propio en `backend/` (Python + SQLite, desplegado en
Coolify).

**Versión 1.1 (26/11/2026):** nuevo icono (pin blanco con coche sobre
degradado turquesa → azul profundo) y toda la app recoloreada con esos
colores: botón principal con el degradado del icono, barra superior y
acentos en azul medio/profundo. Sin cambios de funcionamiento.

## Qué hace

- **Botón grande «Guardar dónde aparco»**: guarda tu posición GPS actual
  (primero GPS, si no hay cobertura usa la red; si no hay fix en 15 segundos,
  usa la última posición conocida). Al guardar tienes que elegir con qué
  coche aparcas (da de alta tus coches en «Mis coches»: nombre obligatorio,
  marca opcional; si no tienes ninguno, la app te pide dar de alta uno
  antes de guardar).
- Al guardar puedes añadir una **nota opcional** («planta −1, columna C4…»).
- **Tarjeta del aparcamiento actual**: dirección (si se puede resolver) o
  coordenadas, fecha y hora, **distancia desde donde estás** («a 350 m de ti»,
  con botón «Actualizar distancia») y botones **«Cómo llegar»** (abre
  Google Maps con la ruta) y **«Borrar»**.
- **Historial** de aparcamientos anteriores (se guardan los últimos 20),
  cada uno con su botón «Ir» y «✕» para borrarlo.
- Todo se guarda **solo en el móvil** (SharedPreferences, sin cuentas,
  sin servidores, sin registro) cuando no estás en un grupo. Funciona
  **sin internet**; solo la dirección (geocodificación) y la navegación
  necesitan conexión o la app de Google Maps.
- **Menú (arriba a la derecha)**: «Añadir Coche» abre la gestión de coches
  (lista, alta y edición de nombre y marca) y «Grupo» muestra los datos del
  grupo si ya hay uno (código con «Copiar código» y «Compartir» para enviarlo
  por WhatsApp u otro medio) o permite crear uno o unirse si no lo hay.
  Ambas pantallas tienen «Volver a Inicio».
- **Grupos**: crea un grupo o únete con un código de 6 caracteres y comparte
  dónde aparcas con los demás miembros; cada uno ve los aparcamientos del
  grupo (con foto si la tiene) y puede ocultar de su vista los que no quiera
  ver. Los aparcamientos del grupo se guardan en el servidor propio
  (ver `backend/`); sin grupo, todo sigue siendo solo local.

## Permisos

- `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION` (ubicación).
- `CAMERA` (opcional, solo si haces foto al aparcar).
- Internet (solo para los grupos y la dirección; sin grupo funciona offline).

## Datos técnicos

- Package: `es.insiteweb.dondeaparque`
- Kotlin + Jetpack Compose (Material3), Gradle 8.7, AGP 8.5.2, Kotlin 2.0.20
- `minSdk 24` (Android 7.0), `targetSdk 34`, `compileSdk 34`
- Ubicación con `android.location.LocationManager` (sin Google Play Services,
  para que el build sea ligero y funcione offline)
- Guardado local: SharedPreferences `spots` con un array JSON (org.json)
- Icono adaptativo vectorial (coche + pin), sin imágenes raster

## Instalar el APK en el móvil

1. Copia `donde-aparque-debug.apk` al móvil (por WhatsApp, correo, cable…).
2. Toca el archivo en el móvil y acepta instalar.
3. Si Android pregunta, permite **«Instalar apps desconocidas»** para la
   app desde la que lo abres (es el permiso normal para instalar un APK
   fuera de Play Store; solo afecta a esa app).
4. Abre «Dónde aparqué» y concede el **permiso de ubicación** cuando lo
   pida (elige «Mientras la app está en uso» o «Solo esta vez»).

> Es un build de **depuración** (debug): no está firmado para Play Store
> ni optimizado. Para publicar haría falta una clave de firma y un build
> release; aquí no se necesita.

## Abrir el proyecto en Android Studio

1. Android Studio → **Open** → elige la carpeta `donde-aparque/`.
2. Deja que Gradle sincronice (descarga las dependencias la primera vez).
3. Pulsa **Run ▶** con un móvil conectado por USB (depuración USB activada)
   o un emulador.

## Compilar desde la terminal

Requisitos: JDK 17 y Android SDK con `platforms;android-34` y
`build-tools;34.0.0`. Con la variable `ANDROID_HOME` apuntando al SDK:

```bash
cd donde-aparque
./gradlew assembleDebug
```

El APK sale en `app/build/outputs/apk/debug/app-debug.apk`.

En Windows es igual con `gradlew.bat assembleDebug` (o desde Android
Studio con Run ▶, sin tocar la terminal).

## Nota sobre el build en esta VM

En la máquina Linux donde se compiló este APK, la red pasa por un proxy
con autenticación y el daemon de Gradle no puede arrancar (su comunicación
interna usa TCP local y está bloqueada), así que el build se hizo con
`./gradlew --no-daemon` y `kotlin.compiler.execution.strategy=in-process`
(ya está en `gradle.properties`). En un PC normal con Android Studio no
hace falta nada de eso: basta abrir el proyecto y pulsar Run.
