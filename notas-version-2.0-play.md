# Notas de la versión 2.0 para Google Play (prueba cerrada)

Listas para pegar al subir el AAB de la v2.0 (versionCode 11) a la prueba cerrada de «Dónde aparqué».

## Texto para pegar (es-ES)

```
Novedad: coches compartidos del grupo. Si estás en un grupo, los coches que des de alta los verá todo el grupo, y si eliminas uno desaparecerá para todos. Al crear un grupo o unirte a uno, la app te preguntará si quieres compartir tus coches. Al salir del grupo te quedas una copia en tu móvil.
```

## Antes de subirla

1. Push de la v2.0 a `main` en GitHub (orden de Marcos pendiente a 14/12).
2. Redeploy del backend en Coolify sin tocar el volumen: la tabla `cars` se crea sola al arrancar. Sin este paso, la 2.0 funciona pero los coches del grupo no sincronizan.
3. Generar el AAB firmado en Android Studio con la clave de siempre.
4. Subir a Pruebas → Prueba cerrada como actualización; los testers que ya aceptaron la reciben solos, sin reinstalar.
5. Probar con dos móviles: alta en uno visible en el otro, borrado para todos, unirse preguntando antes de mezclar y salir con copia local.
