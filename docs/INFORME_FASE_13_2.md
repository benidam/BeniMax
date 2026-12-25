# BeniMax · Fase 13.2

## Alcance

La revisión empezó en `main`, con el árbol limpio y el commit `8b7a794` de la fase 13.1. El proyecto ya tenía registro y acceso por correo y Google, recuperación, verificación y cambio de contraseña. El flujo nuevo reutiliza el estado de carga de esa fase y el selector de Google. Las pantallas y la lógica de la app siguen en Java y XML.

## Eliminación y privacidad

- **Configuración → Privacidad y gestión de datos → Eliminar cuenta** informa de los datos afectados y pide una confirmación explícita. Luego la app reautentica con la contraseña actual o con la misma cuenta de Google. El servidor exige un token con una autenticación de hace cinco minutos como máximo.
- La función deriva el UID del token verificado. Guarda una solicitud idempotente y responde cuando queda registrada. La app distingue esa aceptación de la finalización del borrado. Un fallo de conexión permite reintentar o recuperar la solicitud registrada.
- La función de procesamiento borra los documentos y descendientes en `usuarios/{uid}`, incluidas rutinas, series, sesiones, peso, favoritos y ejercicios personales. También borra códigos de amistad, relaciones, invitaciones emitidas, vínculos de entrenador y sus propuestas y sesiones compartidas. Si otro usuario aceptó una rutina, conserva su copia editable y se elimina la referencia al vínculo de origen.
- El trabajador elimina la cuenta de Firebase Authentication después de retirar los datos de Firestore. Los fallos del trabajador se reintentan y la raíz de un vínculo se conserva mientras queden descendientes por borrar. Una solicitud completada conserva un marcador temporal para bloquear tokens anteriores al borrado durante su vigencia.
- En el dispositivo solicitante, cuando el servidor acepta, se retiran el borrador, la foto, el plan semanal, los objetivos, las notas y las preferencias de ese UID. Se intenta limpiar la caché compartida de Firestore y se cierra la sesión. La app comunica por separado si no pudo confirmar la limpieza local. En otros dispositivos, las reglas bloquean el acceso al servidor mientras se procesa la solicitud.
- Las reglas conservan la separación entre el catálogo, las colecciones privadas y las comparticiones explícitas. Solo el titular puede consultar su solicitud por ID. Los clientes carecen de permisos para crear, cambiar o listar solicitudes, y la cuenta pendiente no puede volver a escribir sus datos privados.

El historial Git muestra una colección raíz antigua `series` cuyos documentos se escribían sin UID. La implementación cubre las series privadas en `usuarios/{uid}/rutinas/.../series`. La revisión de cualquier registro legado, copia externa o respaldo requiere conocer su origen, plazo y titularidad antes de afirmar que está cubierto. Storage se usa para consultar recursos del catálogo y la foto de Perfil es local.

## Archivos

| Bloque | Archivos |
|---|---|
| Android | `PrivacidadActivity.java`, `BorradoCuenta.java`, `CredencialGoogle.java`, `OperacionesCuenta.java`, `LoginActivity.java`, `ConfiguracionActivity.java`, `VistaCuenta.java`, `ErroresCuenta.java`, `BorradorEntreno.java`, `AndroidManifest.xml` |
| Interfaz | `activity_privacidad.xml`, `dialogo_reautenticar_cuenta.xml`, `activity_configuracion.xml`, `privacidad.xml` |
| Firebase y dependencias | `firestore.rules`, `firebase.json`, `gradle/libs.versions.toml`, `app/build.gradle`, `functions/index.js`, `functions/borrado.js`, `functions/package.json`, `functions/package-lock.json`, `functions/.gitignore` |
| Pruebas | `BorradoCuentaTest.java`, `functions/borrado.test.js`, `docs/pruebas_seguridad_fase13_2.py`, `docs/prueba_borrado_fase13_2.cjs` |
| Correcciones de Lint previas | `styles.xml`, `EntrenadorActivity.java`, `ExplorarRutinasActivity.java`, `activity_mi_progreso.xml`, `item_biblioteca.xml`, `item_ejercicio.xml`, `item_rutina.xml` |

## Resultados

- `assembleDebug` y `assembleDebugAndroidTest` compilaron. **79 pruebas unitarias Android** y **2 del servidor** pasaron.
- `lintDebug` pasó con **0 errores y 182 avisos**. En el punto de partida fallaba con 8 errores y 179 avisos. Se corrigieron los errores de compatibilidad de XML, tintado y constantes de orientación.
- La suite de reglas en el emulador pasó **160 comprobaciones**. Incluye la regresión de las fases previas y comprueba el bloqueo de la identidad pendiente y la privacidad de la solicitud.
- La integración de Firebase Emulator Suite pasó con cuentas sintéticas. Verificó la eliminación en Authentication y Firestore, la conservación de una copia de rutina ajena y del catálogo, el aislamiento de la otra cuenta, y el rechazo de solicitudes anónimas o sin confirmación. [Firebase Emulator Suite](https://firebase.google.com/docs/emulator-suite)
- Pasaron **3 pruebas por ADB** en una instalación aislada con Firebase emulado. Se comprobó el diálogo de cancelación, la reautenticación por contraseña y la limpieza de preferencias de la cuenta solicitante, y se repitieron las dos pruebas anteriores del registro de peso. La compatibilidad con Google conserva el selector existente. La reautenticación de Google con una cuenta real queda pendiente de prueba con la firma de lanzamiento.

## Antes de publicar

1. **Firebase.** Obtener autorización para habilitar Blaze y desplegar las reglas y las dos funciones. Verificar la región de Firestore y los permisos de la identidad del trabajador, habilitar TTL en el campo `expira` de `borrados_cuenta` y probar la firma de lanzamiento en un entorno autorizado. El campo se establece dos horas después de completar el borrado. La retirada física por TTL es asíncrona. Configurar el seguimiento de solicitudes que sigan pendientes si se agotan los reintentos. [Requisitos de Cloud Functions](https://firebase.google.com/docs/functions/get-started) · [Retención con TTL](https://firebase.google.com/docs/firestore/ttl)
2. **Google Play.** Publicar una página web accesible sin reinstalar BeniMax desde la que el usuario pueda solicitar el borrado. La página debe identificar BeniMax o a su desarrollador, explicar el procedimiento y detallar los datos que se eliminan y cualquier retención. Registrar esa URL en Play Console y completar el apartado de eliminación de datos de Seguridad de datos. [Requisitos de eliminación de Google Play](https://support.google.com/googleplay/android-developer/answer/13327111)
3. **Política de privacidad.** Publicar la política completa, enlazarla desde la app y Play Console, y validar qué ocurre con copias de seguridad, registros operativos y datos legados. El apartado actual describe la gestión dentro de la app. [Política de datos de usuario de Google Play](https://support.google.com/googleplay/android-developer/answer/10144311)

La fase se verificó en local. Firebase de producción y los datos reales quedan fuera de estas pruebas. La fase 14 queda fuera del trabajo realizado.

**Avance estimado de BeniMax · 90 %.** Es una estimación de desarrollo, no una medida de cumplimiento de Play. Quedan la publicación autorizada, la validación con la firma final, la página externa y la revisión de privacidad y del formulario de Play Console.
