package com.abencar.benimax;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Una sesión es una foto independiente de lo realizado, aunque la rutina cambie después.
final class SesionGuardada {
    final String id, rutinaId, nombre;
    final long inicio, fin, duracion;
    final List<Serie> series = new ArrayList<>();
    final Map<String, Double> cargas = new LinkedHashMap<>();
    double volumen;

    static Map<String, Object> documento(Entrenamiento sesion, String nombre) {
        if (sesion.fechaFin == 0 || sesion.pendiente != null || sesion.registradas() == 0) {
            throw new IllegalStateException("La sesión no está cerrada");
        }
        Map<String, Object> datos = new HashMap<>();
        datos.put("uid", sesion.uid);
        datos.put("rutinaId", sesion.rutinaId);
        datos.put("nombreRutina", nombre);
        datos.put("inicioMs", sesion.fechaInicio);
        datos.put("finMs", sesion.fechaFin);
        datos.put("duracionMs", sesion.fechaFin - sesion.fechaInicio);

        List<Map<String, Object>> series = new ArrayList<>();
        for (int i = 0; i < sesion.ejercicios.size(); i++) {
            Entrenamiento.Ejercicio ejercicio = sesion.ejercicios.get(i);
            for (Entrenamiento.Serie serie : ejercicio.series) {
                if (serie.desmarcada) continue;
                Map<String, Object> fila = new HashMap<>();
                fila.put("posicion", (long) i);
                fila.put("ejercicio", serie.ejercicioReal == null ? ejercicio.nombre : serie.ejercicioReal);
                serie.escribir(fila);
                series.add(fila);
            }
        }
        datos.put("series", series);
        return datos;
    }

    SesionGuardada(String id, String uid, Map<String, Object> datos) {
        this.id = id;
        if (!uid.equals(datos.get("uid"))) throw new IllegalArgumentException();
        rutinaId = texto(datos.get("rutinaId"));
        nombre = texto(datos.get("nombreRutina"));
        inicio = entero(datos.get("inicioMs"));
        fin = entero(datos.get("finMs"));
        duracion = entero(datos.get("duracionMs"));
        if (inicio <= 0 || fin < inicio || duracion != fin - inicio) throw new IllegalArgumentException();

        // Nunca calcular estadísticas parciales a partir de una sesión dañada.
        Object filas = datos.get("series");
        if (!(filas instanceof List) || ((List<?>) filas).isEmpty()) throw new IllegalArgumentException();
        for (Object fila : (List<?>) filas) {
            if (!(fila instanceof Map)) throw new IllegalArgumentException();
            Serie serie = new Serie((Map<?, ?>) fila);
            series.add(serie);
            if (serie.calentamiento) continue;
            volumen += serie.peso * serie.reps;
            if (serie.tipo == TipoSerie.CARGA) cargas.merge(serie.ejercicio, serie.peso, Math::max);
        }
    }

    int efectivas() {
        int n = 0;
        for (Serie s : series) if (!s.calentamiento) n++;
        return n;
    }

    // La consulta del historial ya viene ordenada por fecha de fin descendente.
    static List<Serie> anteriores(List<SesionGuardada> historial, String movimiento, String excluir) {
        return anteriores(historial, movimiento, excluir, -1);
    }

    static List<Serie> anteriores(List<SesionGuardada> historial, String movimiento, String excluir, int tipo) {
        List<Serie> filas = new ArrayList<>();
        for (SesionGuardada sesion : historial) {
            if (sesion.id.equals(excluir)) continue;
            for (Serie serie : sesion.series) if (!serie.calentamiento && movimiento.equals(serie.ejercicio) && (tipo < 0 || tipo == serie.tipo)) filas.add(serie);
            if (!filas.isEmpty()) break;
        }
        return filas;
    }

    static final class Serie {
        final String ejercicio;
        final long posicion, reps, rir, segundos;
        final int tipo;
        final boolean calentamiento;
        final double peso;

        Serie(Map<?, ?> fila) {
            ejercicio = texto(fila.get("ejercicio"));
            posicion = entero(fila.get("posicion"));
            calentamiento = Boolean.TRUE.equals(fila.get("calentamiento"));
            tipo = TipoSerie.leer(fila);
            if (tipo == TipoSerie.TIEMPO) {
                segundos = entero(fila.get("segundos"));
                if (posicion < 0 || segundos <= 0 || segundos > Integer.MAX_VALUE
                        || fila.containsKey("reps") || fila.containsKey("peso")) throw new IllegalArgumentException();
                reps = rir = 0;
                peso = 0;
                return;
            }
            segundos = 0;
            if (fila.containsKey("segundos") || (tipo == TipoSerie.LIBRE && fila.containsKey("peso")))
                throw new IllegalArgumentException();
            reps = entero(fila.get("reps"));
            rir = entero(fila.get("rir"));
            Object carga = tipo == TipoSerie.LIBRE ? 0L : fila.get("peso");
            if (!(carga instanceof Number)) throw new IllegalArgumentException();
            peso = ((Number) carga).doubleValue();
            if (posicion < 0 || reps <= 0 || reps > Integer.MAX_VALUE || rir < 0 || rir > Integer.MAX_VALUE
                    || !Double.isFinite(peso) || peso < 0 || peso > 99999) throw new IllegalArgumentException();
        }
    }

    private static String texto(Object valor) {
        if (!(valor instanceof String) || ((String) valor).trim().isEmpty()) throw new IllegalArgumentException();
        return (String) valor;
    }

    private static long entero(Object valor) {
        if (!(valor instanceof Long)) throw new IllegalArgumentException();
        return (Long) valor;
    }
}
