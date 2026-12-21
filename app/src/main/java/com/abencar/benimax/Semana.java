package com.abencar.benimax;

import java.util.Calendar;
import java.util.List;

// Días locales. Sumar un día de calendario también funciona al cambiar la hora.
final class Semana {
    final long[] limites = new long[8];
    final int hoy;

    Semana(long ahora) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ahora);
        hoy = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        c.add(Calendar.DATE, -hoy);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < limites.length; i++) {
            limites[i] = c.getTimeInMillis();
            c.add(Calendar.DATE, 1);
        }
    }

    boolean completada(List<SesionGuardada> sesiones, int dia, String id) {
        for (SesionGuardada s : sesiones) {
            if (s.rutinaId.equals(id) && s.fin >= limites[dia] && s.fin < limites[dia + 1]) return true;
        }
        return false;
    }
}
