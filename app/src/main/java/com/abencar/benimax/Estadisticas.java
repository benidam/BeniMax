package com.abencar.benimax;

import java.util.Calendar;
import java.util.List;

// La lista llega del servidor en orden de finalización, de más reciente a más antigua.
final class Estadisticas {
    int sesiones;
    int series;
    long duracion;
    double volumen;
    boolean semanaCompleta;

    static Estadisticas semana(List<SesionGuardada> historial, boolean hayMas, Calendar ahora) {
        Calendar lunes = (Calendar) ahora.clone();
        int dias = (lunes.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7;
        lunes.add(Calendar.DAY_OF_MONTH, -dias);
        lunes.set(Calendar.HOUR_OF_DAY, 0);
        lunes.set(Calendar.MINUTE, 0);
        lunes.set(Calendar.SECOND, 0);
        lunes.set(Calendar.MILLISECOND, 0);

        Estadisticas total = new Estadisticas();
        total.semanaCompleta = !hayMas;
        for (SesionGuardada sesion : historial) {
            if (sesion.fin < lunes.getTimeInMillis()) {
                total.semanaCompleta = true;
                break;
            }
            if (sesion.fin > ahora.getTimeInMillis()) continue;
            total.sesiones++;
            total.series += sesion.series.size();
            total.duracion += sesion.duracion;
            total.volumen += sesion.volumen;
        }
        return total;
    }

    static SesionGuardada anterior(List<SesionGuardada> historial, int posicion) {
        SesionGuardada actual = historial.get(posicion);
        for (int i = posicion + 1; i < historial.size(); i++) {
            SesionGuardada otra = historial.get(i);
            if (otra.rutinaId.equals(actual.rutinaId) && otra.fin < actual.fin) return otra;
        }
        return null;
    }

    // Con páginas pendientes la marca podría ser mayor. Una carga cero no es un récord.
    static SesionGuardada maxima(List<SesionGuardada> historial, String ejercicio, boolean hayMas) {
        if (hayMas) return null;
        double maximo = 0;
        SesionGuardada mejor = null;
        for (SesionGuardada sesion : historial) {
            Double carga = sesion.cargas.get(ejercicio);
            if (carga != null && carga > maximo) {
                maximo = carga;
                mejor = sesion;
            }
        }
        return mejor;
    }
}
