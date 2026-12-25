# BeniMax · Fase 14.2

## Auditoría inicial

La revisión partió del commit `c968581`, que cerró la fase 14.1. El descanso ya se iniciaba al marcar una serie y guardaba su vencimiento monotónico y el tiempo en pausa en el borrador privado de la cuenta. La pantalla reanudaba la cuenta al volver, pero cancelaba su contador visual al pasar a segundo plano. El sonido se emitía desde el fin de ese contador. Por eso, bloquear la pantalla, abrir otra app o perder el proceso podía dejar al usuario sin un aviso puntual.

## Cambios implementados

- **Temporizador.** El tiempo visible se calcula a partir del vencimiento monotónico guardado. Conserva pausa, reanudación, ampliación de 30 segundos y salto del descanso. Añade el control de −30 segundos, limitado a cero. La app conserva el vencimiento al recrear la pantalla y al reabrir el borrador. En un mismo arranque, cambiar la hora del teléfono no modifica el tiempo restante.
- **Avisos.** Android recibe una única alarma y publica una única notificación de descanso. El aviso activo muestra una cuenta atrás silenciosa y el de fin permite retomar el entrenamiento. La pantalla y la alarma consultan el mismo estado persistido antes de emitir el aviso para evitar duplicados. El trabajo en segundo plano se limita a atender la alarma. No hay un servicio ejecutándose continuamente.
- **Permisos.** Configuración permite solicitar notificaciones desde Android 13. En Android 12 o superior el acceso a alarmas precisas es opcional. Con las notificaciones denegadas se conserva el temporizador visual. Con las notificaciones habilitadas y sin acceso a alarmas exactas se programa una alarma aproximada. [Permiso de notificaciones en Android](https://developer.android.com/develop/ui/views/notifications/notification-permission) · [Planificación de alarmas en Android](https://developer.android.com/develop/background-work/services/alarms)
- **Sonido y vibración.** En Configuración se pueden elegir por separado. Ambos se guardan por UID. El valor inicial mantiene el aviso sonoro y deja la vibración desactivada. El sonido procede del tono de notificación del sistema. Android aplica el modo No molestar y sus ajustes de canal. [Canales de notificación](https://developer.android.com/develop/ui/views/notifications/channels)
- **Privacidad.** El aviso valida el UID y el borrador antes de notificarse. Se cancela al saltar o pausar el descanso, finalizar o descartar el entrenamiento, cerrar sesión o eliminar la cuenta. Guardar para continuar mantiene el descanso. El estado del aviso se excluye de las copias automáticas.

## Archivos

| Área | Archivos |
| --- | --- |
| Reloj, borrador y entrenamiento | `Entrenamiento.java`, `BorradorEntreno.java`, `EntrenamientoActivity.java`, `activity_entrenamiento.xml` |
| Alarmas, notificaciones y permisos | `AvisosDescanso.java`, `AndroidManifest.xml`, `descanso_avisos.xml` |
| Preferencias de entrenamiento | `ConfiguracionActivity.java`, `activity_configuracion.xml` |
| Inicio, finalización y eliminación de cuenta | `MainActivity.java`, `RegistroSeries.java`, `BorradoCuenta.java` |
| Exclusiones de copia | `backup_rules.xml`, `data_extraction_rules.xml` |
| Pruebas | `DescansoTest.java`, `AvisosDescansoEmuladorTest.java` |

## Resultados de validación

| Comprobación | Resultado |
| --- | --- |
| `testDebugUnitTest` | 86 aprobadas, incluidas 4 nuevas. Cero fallos y cero omisiones. |
| `assembleDebug` y `assembleDebugAndroidTest` | Ambas compilaciones correctas. |
| `lintDebug` | 0 errores y 185 advertencias. |
| Firebase Emulator Suite | 160 comprobaciones de reglas y la integración del borrado aprobadas. |
| Functions | 2 pruebas unitarias aprobadas. |
| ADB en Pixel 7 virtual con Android 17, API 37 | 5 pruebas de descanso y notificaciones aprobadas. |
| Regresión por ADB | 2 pruebas offline y sincronización de la fase 14.1 y 2 pruebas de teclado de peso aprobadas. |

Las pruebas de descanso cubren la recreación de la pantalla, pausa, ampliación, reducción, cancelación, permiso concedido y denegado, y las preferencias por cuenta. Se verificó el aviso con la pantalla bloqueada tras ir al inicio de Android, así como el aviso silencioso en primer plano sin acceso a alarmas precisas. Se envió el enlace de retorno de la notificación, se comprobó que la notificación no se duplica y se recuperó el mismo vencimiento después de un cierre forzado con Firestore deshabilitado. La rotación física se representó recreando la actividad.

En la prueba offline, las comprobaciones del cliente pasaron, pero Functions registró un error `CANCELLED` del emulador de Firestore al ejecutar el borrado recursivo de esa cuenta. Esa prueba valida la limpieza local. El borrado remoto completo sí se verificó en la prueba de integración separada.

Para repetir las pruebas instrumentadas, usa el montaje local de la [fase 14.1](INFORME_FASE_14_1.md) y ejecuta los métodos de `AvisosDescansoEmuladorTest` con `-e descanso142 true`. La prueba sin permisos requiere revocar `POST_NOTIFICATIONS`. Las demás requieren concederlo. La prueba con pantalla bloqueada requiere permitir `SCHEDULE_EXACT_ALARM` y la de primer plano requiere denegarlo. Entre `prepararCierreDeProceso` y `recuperarTrasCerrarProceso`, usa `adb shell am force-stop` sobre el paquete de prueba.

## Limitaciones y tareas pendientes

- Android puede retrasar los avisos en reposo y con el ahorro de batería. El aviso aproximado puede retrasarse más. BeniMax descarta un aviso que llegue con más de dos minutos de retraso para evitar que suene fuera de contexto. El tiempo restante que muestra la app se calcula de forma independiente.
- Al forzar la detención o reiniciar el teléfono, Android elimina las alarmas programadas. Al volver a abrir BeniMax se recupera el borrador y se programa de nuevo el aviso si queda tiempo.
- Falta comprobar en hardware físico el sonido, la vibración y No molestar, así como ampliar la matriz de versiones y fabricantes. La prueba automatizada valida los canales y sus opciones en el emulador.
- **Avance estimado de BeniMax hacia el lanzamiento: 90 %.** Es una estimación del estado funcional conocido, con la validación en más dispositivos y la revisión de publicación todavía pendientes.

Se mantuvieron Java, XML y las reglas de Firebase. Las pruebas usaron el proyecto local `demo-benimax`. No hubo despliegue, commit ni push.
