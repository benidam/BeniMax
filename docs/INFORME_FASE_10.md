# Informe fase 10 — BeniMax

Fecha: 22/12/2026. Proyecto: benimax. Aplicación: com.abencar.benimax.

## Implementación

- Identidad: nuevo logo del PNG aportado, máscara alfa auténtica, variante lime sobre carbón, símbolo negro en fondo lima para launcher y recursos por densidad. Login/registro, Dashboard, Perfil, Configuración y splash Android 12+.
- Modo entrenador y cliente: invitación aleatoria de 32 caracteres hexadecimales, un solo uso, caduca a las 24 horas, consulta directa por código, aceptación atómica y revocación. Acceso desde Perfil.
- Asignación por propuesta de una rutina existente con día e indicaciones. Se usa el editor y las plantillas existentes. Aceptación guarda copia privada independiente con referencia a la propuesta. Rechazo disponible. Nueva versión = otra propuesta.
- Seguimiento: sesiones compartidas expresamente por el cliente, observación opcional, retirada individual, número de sesiones y propuestas, volumen, tiempo, fecha de última sesión, distribución y mejores cargas compartidas. No se exponen datos personales ni peso.
- La lectura profesional usa REST con token de Firebase, sin caché persistente de datos ajenos. Se comprueba el vínculo periódicamente y se limpia la interfaz al salir, perder acceso o retirarse una sesión. El servidor deniega el acceso en cuanto se revoca.
- Configuración: cuenta actual, permisos de notificaciones del sistema, Instagram, importación de JSON v1 y cierre de sesión. Firebase Auth conserva la sesión. Botón de acceso mediante Credential Manager de Google preparado.
- Importación de seis rutinas Liftoff: PUSH, PULL, Pierna, Empuje B, Tirón B, Puntos débiles. 42 entradas de ejercicio y 176 series de origen. Se conserva el dato original de repeticiones, carga en libras y conversión a kg, marcas de origen; las rutinas usan como objetivo la primera serie y 120 s de descanso inicial editable al no existir descanso verificable en el origen. Las cargas de fuente quedan como metadatos, no como sesiones históricas. Los nombres que no coinciden con el catálogo se conservan sin inventar equivalencias.

## Seguridad Firebase

Se inspeccionó la versión publicada (14/12/2026) y se conservó como docs/firestore.antes-fase10.rules. Se mantienen los permisos previos. Las nuevas rutas son invitaciones/{codigo}, vinculos/{id}, vinculos/{id}/propuestas/{propuesta} y vinculos/{id}/compartidas/{sesion}. Las relaciones no permiten acceso directo a usuarios ajenos. Solo se puede eliminar la copia compartida voluntariamente por su titular, no la sesión histórica original. La revocación es terminal en esta primera versión; no se reactiva silenciosamente ni recupera accesos antiguos.

Publicación autorizada y verificada en Brave, Firestore (default) del proyecto benimax el 22/12/2026 a las 10:41. La consola mostró la nueva versión activa y el plan Spark. Copia de las reglas publicadas: docs/firestore.publicadas-fase10.rules. No se activó Storage, Analytics adicional, funciones ni facturación.

## Verificación

- Compilación: gradlew.bat assembleDebug test assembleDebugAndroidTest --offline: BUILD SUCCESSFUL. 64 pruebas unitarias, 0 fallos, 0 errores. Se generó también el APK de instrumentación.
- Firestore emulado: 121 comprobaciones acumuladas con identidades distintas, incluidas 73 denegaciones, 47 respuestas correctas y una ausencia de documento esperada. Se cubren regresiones de fases anteriores, invitaciones, caducidad, rechazo, reintento, acceso indebido, aceptación atómica, inmutabilidad, compartición y revocación. No son pruebas en producción. El primer arranque del emulador dio error de localización del motor con es_ES, se reinició con en_US y se ejecutó correctamente.
- Dispositivo real: copia independiente instalada, sesión iniciada por el propietario; se comprobó la pantalla principal. Instrumentación de importación con la cuenta autorizada: 6 documentos verificados mediante Source.SERVER y reintento sin nuevas rutinas. El primer intento del test encontró las seis ya guardadas (0 nuevas). No se tocó la instalación original. Se retiró copia de prueba y su APK de tests al terminar.
- Logo: se comprobó la transparencia alfa PNG y una composición real sobre gris carbón. No se realizó una revisión exhaustiva de todas las pantallas en tamaños distintos.
- No se hicieron nuevas escrituras de peso, sesiones, notas ni favoritos en datos personales de producción. Las regresiones se comprobaron por pruebas unitarias y de reglas; no equivalen a recorrido funcional real de todas las pantallas.

## Pendientes y límites

- Google: la configuración Firebase local no contiene cliente OAuth web; falta habilitar proveedor, añadir huella y actualizar google-services.json. No se afirma que el acceso Google funcione en producción.
- Las notificaciones abren los permisos de Android; no hay recordatorios programados ni push. La importación admite el formato JSON v1, no archivos universales de otras apps.
- Un código de invitación es un secreto de posesión; debe enviarse solo a su destinatario. Nombre autodeclarado, no identidad profesional verificada. Revocación terminal por diseño; relink futuro requerirá una nueva generación de relación.
- El Dashboard profesional básico lista vínculos y la ficha muestra datos compartidos. Faltan agregación completa de todos los clientes, gráficas de evolución, adherencia, programa activo versionado como entidad multidía, y sincronización automática del planificador. La pantalla limita resultados a 50 por lista y 21 sesiones candidatas para compartir. No se reportan entrenamientos no compartidos como pendientes.
- Falta repetir el flujo entrenador-cliente en tres cuentas reales y verificarlo visualmente en móvil; las tres identidades se han ejercitado en el emulador de reglas. Faltan pruebas manuales de regresión de peso, sustitución permanente, notas y recuperación en producción. Las estadísticas profesionales no representan todos los entrenamientos, solo los compartidos.
- No se implementó autorización específica para compartir peso: permanece privado.

## Archivos

Nuevos:
- app/src/main/java/com/abencar/benimax/{DatosEntrenador,EntrenadorActivity,ConfiguracionActivity,ImportarRutinas}.java
- app/src/main/res/layout/{activity_entrenador,activity_configuracion}.xml
- app/src/main/res/values-v31/themes.xml
- docs/{firestore.antes-fase10.rules,firestore.publicadas-fase10.rules,reglas-entrenador-fase10.fragmento.txt,pruebas_seguridad_fase10.py,resultado_seguridad_fase10.txt,resultado_compilacion_fase10.txt,resultado_importacion_fase10.txt,rutinas-liftoff-fase10.json,INFORME_FASE_10.md}

Modificados:
- app/src/main/java/com/abencar/benimax/{LoginActivity,PerfilActivity}.java
- app/src/main/res/layout/{activity_login,activity_perfil}.xml
- app/src/main/res/drawable-nodpi/benimax_logo_alfa.png
- app/src/main/res/drawable-xxxhdpi/benimax_launcher_foreground.png
- app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_benimax.png
- app/src/main/res/values/benimax_launcher_colors.xml
- app/src/main/AndroidManifest.xml
- firestore.rules
- GUIA_BENIMAX.md

El archivo logo-fase10.png es la fuente aportada por el propietario. No se realizaron operaciones Git. El archivo JSON tiene rutinas personales: conviene decidir si debe permanecer fuera de una futura publicación del repositorio.
