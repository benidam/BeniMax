# BeniMax · Ampliación del catálogo de ejercicios

Proyecto `benimax` · Base predeterminada · Colección `catalogo_ejercicios`

## Resultado comprobado en Firestore

Se revisaron 23 documentos. Antes de la ampliación, 22 solo tenían nombre y el press inclinado en Smith tenía también material y nota. A los 23 les faltaban los ocho campos solicitados. El catálogo no incluía ningún ejercicio específico de abdomen.

Se ampliaron 15 fichas y se añadieron 115 campos. Diez fichas tienen los ocho campos y cinco tienen siete. Todas las ampliadas incluyen grupo muscular, equipamiento, descripción, instrucciones, consejos, errores habituales y un enlace de YouTube distinto. En cinco se omitió `musculosSecundarios` por falta de confirmación suficiente.

## Fichas ampliadas

| Ejercicio original | Grupo | Vídeo de YouTube por canal | Referencia técnica | Músculos secundarios |
|---|---|---|---|---|
| Curl Femoral Tumbado | Isquiotibiales | [Vitar Club](https://www.youtube.com/watch?v=9xbBr5Ytl8c) | [StrengthLog](https://www.strengthlog.com/lying-leg-curl/) | Pendientes |
| Dominadas | Espalda | [Jeremy Ethier en Español](https://www.youtube.com/watch?v=nO8pU3aujio) | [StrengthLog](https://www.strengthlog.com/pull-up/) | Incluidos |
| Jalón al Pecho | Espalda | [BioTechUSA España](https://www.youtube.com/watch?v=qPzIRmtxK24) | [StrengthLog](https://www.strengthlog.com/lat-pulldown-with-pronated-grip/) | Incluidos |
| Extensiones de Cuádriceps | Cuádriceps | [Paula Suárez](https://www.youtube.com/watch?v=OMy3yMefd1g) | [StrengthLog](https://www.strengthlog.com/leg-extension/) | Pendientes |
| Curl Martillo | Bíceps | [David Gomis Fitness](https://www.youtube.com/watch?v=C3F8SFpwckc) | [StrengthLog](https://www.strengthlog.com/hammer-curl/) | Incluidos |
| Press Militar con Mancuernas | Hombros | [Vivian Ngo / Team Evolve](https://www.youtube.com/watch?v=bmy7tIopNt4) | [StrengthLog](https://www.strengthlog.com/dumbbell-shoulder-press/) | Incluidos |
| Sentadilla Búlgara | Glúteos | [Max Euceda](https://www.youtube.com/watch?v=SkNsa3eBwLA) | [StrengthLog](https://www.strengthlog.com/bulgarian-split-squat/) | Pendientes |
| Press de Banca Plano | Pecho | [NASM](https://www.youtube.com/watch?v=CayG6UYqL8g) | [StrengthLog](https://www.strengthlog.com/bench-press/) | Incluidos |
| Extensión de Tríceps en Polea | Tríceps | [BuhoSalud](https://www.youtube.com/watch?v=mcae9hNQn50) | [StrengthLog](https://www.strengthlog.com/tricep-pushdown-with-bar/) | Pendientes |
| Prensa Inclinada | Cuádriceps | [Vitar Club](https://www.youtube.com/watch?v=KdT2g0iSdG0) | [StrengthLog](https://www.strengthlog.com/leg-press/) | Incluidos |
| Peso Muerto Rumano | Isquiotibiales | [APTA Vital Sport](https://www.youtube.com/watch?v=SOYfVYuZ_vQ) | [StrengthLog](https://www.strengthlog.com/romanian-deadlift/) | Incluidos |
| Curl de Bíceps con Barra | Bíceps | [Vitar Club](https://www.youtube.com/watch?v=s4at2zXX9Dk) | [StrengthLog](https://www.strengthlog.com/barbell-curl/) | Incluidos |
| Elevación de Talones de Pie | Gemelos | [Colossus Fitness](https://www.youtube.com/watch?v=VArtkSV3eN0) | [StrengthLog](https://www.strengthlog.com/standing-calf-raise/) | Pendientes |
| Press Inclinado con Mancuernas | Pecho | [Vitar Club](https://www.youtube.com/watch?v=o_jrAnrSkUc) | [StrengthLog](https://www.strengthlog.com/dumbbell-incline-press/) | Incluidos |
| Remo con Barra | Espalda | [Vitar Club](https://www.youtube.com/watch?v=CDpMyeaBT64) | [StrengthLog](https://www.strengthlog.com/barbell-row/) | Incluidos |

Cuando el nombre era genérico, la ficha describe la ejecución de referencia elegida, por ejemplo dominadas con agarre prono y press de banca plano con barra. El nombre original por sí solo no especificaba esos detalles.

## Sin demostración ni campos nuevos

Estas ocho fichas quedan fuera del primer lote. Siguen sin grupoMuscular, musculosSecundarios, equipamiento, descripcion, instrucciones, consejos, erroresHabituales y youtubeUrl. Se conservó la nota original del ejercicio en Smith.

- Pull-over en Polea
- Sentadilla Libre
- Aperturas en Polea
- Pájaros en Máquina
- Press de banca inclinado ( en máquina Smith )
- Press Francés
- Elevaciones Laterales
- Remo Unilateral en Máquina

## Alcance de las comprobaciones

- Se guardó la copia previa en `respaldo.json`. Se añadieron campos individuales desde la consola. Tras recargar, se contrastaron los 23 documentos, sus identificadores, los valores originales y los 115 campos nuevos con el lote preparado.
- Se contrastaron los movimientos con las guías enlazadas y la información publicada de los vídeos. YouTube devolvió metadatos para los 15 enlaces mediante oEmbed. No se revisó la reproducción íntegra de los vídeos ni se probó su apertura desde Android.
- No se crearon ni eliminaron documentos. No se modificaron las reglas, Storage, la facturación ni el código de la aplicación. No se realizaron operaciones Git.
- `actualizaciones.json` documenta los valores ya incorporados. No volver a importarlo. Podría sobrescribir ediciones posteriores de los mismos campos. El respaldo recoge el estado anterior y no debe usarse para sustituir documentos completos sin revisar cambios posteriores.
