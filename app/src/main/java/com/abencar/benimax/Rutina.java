package com.abencar.benimax;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Cada aparición de un ejercicio lleva sus propios objetivos, incluso si se repite el nombre.
final class Rutina implements Serializable {
    private static final long serialVersionUID = 1L;
    static final String EXTRA = "com.abencar.benimax.RUTINA";
    final String uid, id;
    final boolean archivada;
    final List<Paso> pasos = new ArrayList<>();
    String nombre = "";
    Date fecha;

    Rutina(String uid, String id, boolean archivada) {
        this.uid = uid;
        this.id = id;
        this.archivada = archivada;
    }

    static final class Paso implements Serializable {
        private static final long serialVersionUID = 1L;
        final String nombre;
        final int series, descanso, tipo;
        final String repeticiones;

        Paso(String nombre, int series, String repeticiones) {
            this(nombre, series, repeticiones, 120);
        }

        Paso(String nombre, int series, String repeticiones, int descanso) {
            this(nombre, series, repeticiones, descanso, TipoSerie.CARGA);
        }

        Paso(String nombre, int series, String repeticiones, int descanso, int tipo) {
            this.tipo = tipo;
            if (descanso < 0 || descanso > 3600) throw new IllegalArgumentException();
            this.descanso = descanso;
            if (nombre.trim().isEmpty() || series < 1 || series > 99) throw new IllegalArgumentException();
            this.nombre = nombre;
            this.series = series;
            if (repeticiones.isEmpty()) {
                this.repeticiones = "";
            } else {
                int reps = Integer.parseInt(repeticiones);
                if (reps < 1 || reps > 99999) throw new IllegalArgumentException();
                this.repeticiones = String.valueOf(reps);
            }
        }

        static Paso leer(String nombre, Object objetivo) {
            if (!(objetivo instanceof Map)) throw new IllegalArgumentException();
            Map<?, ?> datos = (Map<?, ?>) objetivo;
            Object cantidad = datos.get("series");
            int tipo = TipoSerie.leer(datos);
            Object reps = datos.get(tipo == TipoSerie.TIEMPO ? "segundos" : "repeticiones");
            if (!(cantidad instanceof Long) || (long) cantidad < 1 || (long) cantidad > 99
                    || (reps != null && !(reps instanceof Long))) throw new IllegalArgumentException();
            Object segundos = datos.containsKey("descanso") ? datos.get("descanso") : 120L;
            if (!(segundos instanceof Long) || (long) segundos < 0 || (long) segundos > 3600)
                throw new IllegalArgumentException();
            return new Paso(nombre, ((Long) cantidad).intValue(), reps == null ? "" : reps.toString(),
                    ((Long) segundos).intValue(), tipo);
        }

        Map<String, Object> objetivo() {
            Map<String, Object> datos = new HashMap<>();
            datos.put("series", (long) series);
            if (descanso != 120) datos.put("descanso", (long) descanso);
            TipoSerie.escribir(datos, tipo);
            if (!repeticiones.isEmpty()) datos.put(tipo == TipoSerie.TIEMPO ? "segundos" : "repeticiones", Long.parseLong(repeticiones));
            return datos;
        }
    }

    static Rutina leer(String uid, String id, Map<String, Object> datos) {
        // Las rutinas anteriores a la fase 5 no tienen archivada ni objetivos.
        Rutina rutina = new Rutina(uid, id, Boolean.TRUE.equals(datos.get("archivada")));
        if (datos.get("nombre") instanceof String) rutina.nombre = (String) datos.get("nombre");
        Object nombres = datos.get("ejercicios");
        Object objetivos = datos.get("objetivos");
        if (!(nombres instanceof List)) throw new IllegalArgumentException();
        List<?> lista = (List<?>) nombres;
        if (objetivos != null && (!(objetivos instanceof List)
                || ((List<?>) objetivos).size() != lista.size())) throw new IllegalArgumentException();
        for (int i = 0; i < lista.size(); i++) {
            if (!(lista.get(i) instanceof String)) throw new IllegalArgumentException();
            String nombre = (String) lista.get(i);
            rutina.pasos.add(objetivos == null ? new Paso(nombre, 3, "")
                    : Paso.leer(nombre, ((List<?>) objetivos).get(i)));
        }
        return rutina;
    }

    Rutina duplicar() {
        Rutina copia = new Rutina(uid, null, false);
        copia.nombre = nombre + " (copia)";
        // Los pasos son inmutables. La lista sí pertenece a la nueva rutina.
        copia.pasos.addAll(pasos);
        return copia;
    }

    Rutina borrador() {
        Rutina copia = new Rutina(uid, id, archivada);
        copia.nombre = nombre;
        copia.pasos.addAll(pasos);
        return copia;
    }

    void anadirEjercicio(String nombre) {
        anadirEjercicio(nombre, 120);
    }

    void anadirEjercicio(String nombre, int descanso) {
        if (!archivada && nombre != null && !nombre.trim().isEmpty()) {
            boolean plancha = nombre.equals("Plancha Frontal") || nombre.equals("Plancha Lateral");
            pasos.add(new Paso(nombre.trim(), 3, "", descanso, plancha ? TipoSerie.TIEMPO : TipoSerie.CARGA));
        }
    }

    void mover(int posicion, int desplazamiento) {
        int destino = posicion + desplazamiento;
        if (destino >= 0 && destino < pasos.size()) Collections.swap(pasos, posicion, destino);
    }

    int totalSeries() {
        int total = 0;
        for (Paso paso : pasos) total += paso.series;
        return total;
    }

    boolean sePuedeEntrenar() {
        return !archivada && id != null && !id.isEmpty() && !pasos.isEmpty();
    }

    Entrenamiento iniciar(long ahora) {
        if (!sePuedeEntrenar()) throw new IllegalStateException();
        Entrenamiento sesion = new Entrenamiento(uid, id, nombres(), ahora);
        sesion.plan = borrador();
        for (int i = 0; i < pasos.size(); i++) {
            Paso paso = pasos.get(i);
            Entrenamiento.Ejercicio ejercicio = sesion.ejercicios.get(i);
            ejercicio.tipo = paso.tipo;
            ejercicio.configurar(paso.series, "", paso.repeticiones, paso.descanso);
        }
        return sesion;
    }

    private List<String> nombres() {
        List<String> nombres = new ArrayList<>();
        for (Paso paso : pasos) nombres.add(paso.nombre);
        return nombres;
    }

    // Los dos arrays se construyen juntos. El campo ejercicios sigue siendo una lista de nombres.
    Map<String, Object> datosPlan() {
        List<Map<String, Object>> objetivos = new ArrayList<>();
        for (Paso paso : pasos) objetivos.add(paso.objetivo());
        Map<String, Object> datos = new HashMap<>();
        datos.put("nombre", nombre);
        datos.put("ejercicios", nombres());
        datos.put("objetivos", objetivos);
        return datos;
    }

    boolean mismaVersion(Rutina otra) {
        return otra != null && uid.equals(otra.uid) && id != null && id.equals(otra.id)
                && archivada == otra.archivada && datosPlan().equals(otra.datosPlan());
    }
}
