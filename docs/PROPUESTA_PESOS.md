# Mi progreso · Propuesta de permisos para Firestore

**Propuesta histórica.** La versión integrada en [firestore.rules](../firestore.rules) también limita las lecturas a 31 mediciones por petición. Consulta la [verificación de Firestore](VERIFICACION_FIRESTORE.md) para conocer las pruebas posteriores.

## Datos y motivo

Cada medición pertenece a `usuarios/{uid}/pesos/{registroId}`. El UID procede de Firebase Authentication. La ruta mantiene el peso corporal independiente de los kilos utilizados en las series de fuerza. Cada alta genera un identificador nuevo, incluso si hay dos registros el mismo día.

| Campo | Tipo | Significado |
|---|---|---|
| `pesoGramos` | Entero de 1 a 999999 | La app muestra kilos y admite hasta tres decimales. Este es un límite técnico de entrada. |
| `fecha` | Timestamp del servidor | Momento de confirmación. La app muestra la hora local del dispositivo. |

## Fragmento propuesto

Para una futura activación, este bloque iría dentro de `match /databases/{database}/documents`, al mismo nivel que el bloque de rutinas. Reutiliza la función `esTitular(uid)` de la copia local. Antes de publicar habría que contrastarla con las reglas desplegadas y revisar si alguna otra regla permite un acceso más amplio.

```javascript
match /usuarios/{uid}/pesos/{registroId} {
  allow list: if esTitular(uid);

  allow create: if esTitular(uid)
    && request.resource.data.keys().hasAll(['pesoGramos', 'fecha'])
    && request.resource.data.keys().hasOnly(['pesoGramos', 'fecha'])
    && request.resource.data.pesoGramos is int
    && request.resource.data.pesoGramos > 0
    && request.resource.data.pesoGramos <= 999999
    && request.resource.data.fecha == request.time;
}
```

La pantalla consulta una colección ordenada por fecha, por eso necesita `list`. Para registrar una medición necesita `create`. No solicita lectura de un documento suelto, modificación o borrado. Cada consulta trae hasta 31 documentos para mostrar 30 y detectar si hay otra página.

## Pruebas pendientes antes de activar

| Comprobación | Resultado esperado |
|---|---|
| Usuario A consulta su colección y crea un registro válido con fecha del servidor | Permitido |
| Usuario B intenta consultar o crear datos en la ruta de A | Denegado |
| Petición sin sesión | Denegada |
| Peso negativo, cero, decimal en gramos, fuera de rango o campos adicionales | Denegado |
| Fecha manual anterior o posterior a la petición | Denegado |
| Cambiar o borrar un registro existente | Denegado |
| Dos o más páginas con fechas coincidentes | Se recuperan en orden sin perder ni repetir documentos |
| Rutinas, series y catálogo | Se mantienen los permisos anteriores |

Probar primero con el emulador de Firestore o con cuentas de prueba autorizadas. Mantener el bloqueo de guardado de la app hasta recibir una lectura válida del servidor.

## Referencias

- [Jerarquía de documentos y subcolecciones](https://firebase.google.com/docs/firestore/security/rules-structure)
- [Validación de campos y tipos de datos](https://firebase.google.com/docs/firestore/security/rules-fields)
- [Hora del servidor en las reglas](https://firebase.google.com/docs/reference/rules/rules.firestore.Request#time)
