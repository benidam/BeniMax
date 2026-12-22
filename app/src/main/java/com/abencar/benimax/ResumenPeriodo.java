package com.abencar.benimax;

import java.util.*;

final class ResumenPeriodo {
    final List<SesionGuardada> sesiones = new ArrayList<>();
    final Map<String, Integer> grupos = new TreeMap<>();
    final Map<String, Double> marcas = new TreeMap<>();
    final Set<Long> dias = new TreeSet<>();
    long duracion;
    double volumen;

    static long desde(long ahora, int dias) {
        if (dias == 0) return 0;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ahora);
        c.add(Calendar.DATE, 1 - dias);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    ResumenPeriodo(List<SesionGuardada> historial, Map<String, String> catalogo, long inicio, long ahora) {
        Set<String> vistos = new HashSet<>();
        for (SesionGuardada s : historial) {
            if (s.fin < inicio || s.fin > ahora || !vistos.add(s.id)) continue;
            sesiones.add(s);
            dias.add(desde(s.fin, 1));
            duracion += s.duracion;
            volumen += s.volumen;
            for (SesionGuardada.Serie serie : s.series) {
                if (serie.calentamiento) continue;
                // Se asigna una sola vez, únicamente al grupo principal.
                String grupo = catalogo.get(serie.ejercicio);
                grupos.merge(grupo == null || grupo.isEmpty() ? "Sin clasificar" : grupo, 1, Integer::sum);
            }
            s.cargas.forEach((nombre, kg) -> {
                if (kg > 0) marcas.merge(nombre, kg, Math::max);
            });
        }
    }
}
