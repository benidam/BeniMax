package com.abencar.benimax;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Estado de un entrenamiento abierto. La rutina guardada nunca se modifica.
final class Entrenamiento implements Serializable {
    final String uid;
    final String rutinaId;
    final String id = UUID.randomUUID().toString();
    private static final long serialVersionUID = 1L;
    Rutina plan;
    long inicio;
    private long ultimoReloj, ultimaFecha;
    private int arranque;

    void guardarReloj(long ahora, long fecha) {
        ultimoReloj = ahora;
        ultimaFecha = fecha;
    }

    void guardarReloj(long ahora, long fecha, int arranque) {
        guardarReloj(ahora, fecha);
        this.arranque = arranque;
    }

    void ajustarReloj(long ahora, long fecha) {
        ajustarReloj(ahora, fecha, 0);
    }

    void ajustarReloj(long ahora, long fecha, int arranqueActual) {
        if (ultimaFecha == 0) return;
        boolean mismoArranque = arranque != 0 && arranqueActual != 0
                ? arranque == arranqueActual
                : Math.abs((fecha - ultimaFecha) - (ahora - ultimoReloj)) < 3000;
        if (mismoArranque) return;
        long fuera = Math.max(0, fecha - ultimaFecha);
        inicio = ahora - (ultimoReloj - inicio) - fuera;
        if (descanso.activo()) descanso.iniciar(Math.max(0, descanso.restante(ultimoReloj) - fuera), ahora);
        for (Ejercicio e : ejercicios) {
            if (e.finTrabajo != 0) e.finTrabajo = ahora + Math.max(0, e.restanteTrabajo(ultimoReloj) - fuera);
        }
        guardarReloj(ahora, fecha, arranqueActual);
    }
    // El reloj del dispositivo da la fecha. El reloj monotónico mide el tiempo transcurrido.
    final long fechaInicio = System.currentTimeMillis();
    long fechaFin;
    final List<Ejercicio> ejercicios = new ArrayList<>();
    Descanso descanso = new Descanso();
    int indice;
    Serie pendiente;

    Entrenamiento(String uid, String rutinaId, List<String> nombres, long inicio) {
        this.uid = uid;
        this.rutinaId = rutinaId;
        this.inicio = inicio;
        // Dos apariciones del mismo ejercicio tienen registros independientes.
        for (String nombre : nombres) ejercicios.add(new Ejercicio(nombre));
    }

    static final class Ejercicio implements Serializable {
        private static final long serialVersionUID = 1L;
        String nombre;
        boolean calentamiento;
        final List<Serie> series = new ArrayList<>();
        int objetivo = 3;
        int tipo;
        long finTrabajo, pausaTrabajo;

        long restanteTrabajo(long ahora) {
            return finTrabajo == 0 ? pausaTrabajo : Math.max(0, finTrabajo - ahora);
        }
        int segundos = 120;
        String peso = "", reps = "", rir = "";
        String pesoPrevisto = "", repsPrevistas = "";

        Ejercicio(String nombre) {
            this.nombre = nombre;
        }

        int efectivas() {
            int n = 0;
            for (Serie s : series) if (!s.desmarcada && !s.calentamiento) n++;
            return n;
        }

        boolean completo() {
            return efectivas() >= objetivo;
        }

        int filasPlan() {
            return series.size() + Math.max(0, objetivo - filasEfectivasGuardadas());
        }

        int filasEfectivasGuardadas() {
            int cantidad = 0;
            for (Serie serie : series) if (!serie.calentamiento) cantidad++;
            return cantidad;
        }

        Serie fila(int posicion) {
            return posicion < series.size() ? series.get(posicion) : null;
        }

        void escribirFila(int posicion, Serie serie) {
            while (series.size() <= posicion) series.add(new Serie(nombre, tipo));
            series.set(posicion, serie);
        }

        void configurar(int cantidad, String carga, String repeticiones, int descanso) {
            if (cantidad < 1 || cantidad < efectivas() || cantidad > 99
                    || descanso < 0 || descanso > 3600) throw new IllegalArgumentException();
            if (!carga.isEmpty()) leerPeso(carga);
            if (!repeticiones.isEmpty() && Integer.parseInt(repeticiones) <= 0) {
                throw new IllegalArgumentException();
            }
            if (peso.isEmpty() || peso.equals(pesoPrevisto)) peso = carga;
            if (reps.isEmpty() || reps.equals(repsPrevistas)) reps = repeticiones;
            objetivo = cantidad;
            pesoPrevisto = carga;
            repsPrevistas = repeticiones;
            segundos = descanso;
        }
    }

    static double leerPeso(String valor) {
        double peso = Double.parseDouble(valor.replace(',', '.'));
        if (!Double.isFinite(peso) || peso < 0 || peso > 99999) throw new IllegalArgumentException();
        return peso;
    }

    static final class Serie implements Serializable {
        private static final long serialVersionUID = 1L;
        final double peso;
        final boolean calentamiento;
        final String ejercicioReal;
        final int reps, rir, tipo, segundos;
        // Los borradores anteriores se leen con todas sus series marcadas.
        boolean desmarcada;

        Serie(Ejercicio ejercicio) {
            this(ejercicio.tipo, ejercicio.calentamiento, ejercicio.nombre,
                    ejercicio.peso, ejercicio.reps, ejercicio.rir);
        }

        Serie corregir(String carga, String cantidad, String reserva) {
            Serie corregida = new Serie(tipo, calentamiento, ejercicioReal, carga, cantidad, reserva);
            corregida.desmarcada = desmarcada;
            return corregida;
        }

        // Una serie puede confirmarse antes que las anteriores.
        private Serie(String ejercicioReal, int tipo) {
            this.ejercicioReal = ejercicioReal;
            this.tipo = tipo;
            calentamiento = false;
            desmarcada = true;
            peso = reps = rir = segundos = 0;
        }

        boolean vacia() {
            return reps == 0 && segundos == 0;
        }

        private Serie(int tipo, boolean calentamiento, String ejercicioReal,
                      String carga, String repeticiones, String reserva) {
            this.tipo = tipo;
            this.calentamiento = calentamiento;
            this.ejercicioReal = ejercicioReal;
            int cantidad = Integer.parseInt(repeticiones);
            peso = tipo == TipoSerie.CARGA ? leerPeso(carga) : 0;
            reps = tipo == TipoSerie.TIEMPO ? 0 : cantidad;
            segundos = tipo == TipoSerie.TIEMPO ? cantidad : 0;
            rir = tipo == TipoSerie.TIEMPO ? 0 : Integer.parseInt(reserva);
            if (cantidad <= 0 || rir < 0) throw new IllegalArgumentException();
        }
        void escribir(java.util.Map<String, Object> datos) {
            TipoSerie.escribir(datos, tipo);
            if (calentamiento) datos.put("calentamiento", true);
            if (tipo == TipoSerie.TIEMPO) {
                datos.put("segundos", (long) segundos);
                return;
            }
            if (tipo == TipoSerie.CARGA) datos.put("peso", peso);
            datos.put("reps", (long) reps);
            datos.put("rir", (long) rir);
        }
    }

    Ejercicio actual() {
        return ejercicios.get(indice);
    }

    boolean mover(int paso) {
        return seleccionar(indice + paso);
    }

    boolean seleccionEditable() {
        return pendiente == null && fechaFin == 0;
    }

    boolean seleccionar(int destino) {
        if (!seleccionEditable() || destino < 0 || destino >= ejercicios.size()) return false;
        indice = destino;
        return true;
    }

    boolean marcar(Ejercicio ejercicio, Serie serie, boolean marcada) {
        if (!seleccionEditable() || !ejercicio.series.contains(serie) || serie.vacia()
                || (marcada && serie.desmarcada && !serie.calentamiento && ejercicio.completo())) return false;
        serie.desmarcada = !marcada;
        return true;
    }

    long duracion(long ahora) {
        return fechaFin == 0 ? Math.max(0, ahora - inicio) : fechaFin - fechaInicio;
    }

    // Reintentar una serie siempre apunta al mismo documento, incluso tras un giro.
    String claveSerie() {
        return id + "_" + indice + "_" + (actual().series.size() + 1);
    }

    boolean prepararSerie() {
        if (fechaFin != 0 || pendiente != null || actual().completo()) return false;
        pendiente = new Serie(actual());
        return true;
    }

    boolean cerrar(long ahora) {
        if (pendiente != null || registradas() == 0 || ahora < inicio) return false;
        // Los reintentos conservan el instante del primer cierre.
        if (fechaFin == 0) fechaFin = fechaInicio + (ahora - inicio);
        return true;
    }

    void resolver(boolean guardada, long ahora) {
        if (pendiente == null) return;
        Ejercicio ejercicio = actual();
        if (guardada) {
            ejercicio.series.add(pendiente);
            ejercicio.reps = ejercicio.repsPrevistas;
            ejercicio.rir = "";
            if (!ejercicio.pesoPrevisto.isEmpty()) ejercicio.peso = ejercicio.pesoPrevisto;
            descanso.iniciar(ejercicio.segundos * 1000L, ahora);
        }
        pendiente = null;
    }

    int totalSeries() {
        int total = 0;
        for (Ejercicio e : ejercicios) total += e.objetivo;
        return total;
    }

    int realizadas() {
        int total = 0;
        for (Ejercicio e : ejercicios) total += e.efectivas();
        return total;
    }

    int registradas() {
        int n = 0;
        for (Ejercicio e : ejercicios) for (Serie serie : e.series) if (!serie.desmarcada) n++;
        return n;
    }

    boolean sustituir(String nombre, int tipo, long ahora) {
        Ejercicio e = actual();
        if (pendiente != null || fechaFin != 0 || e.completo() || e.restanteTrabajo(ahora) > 0) return false;
        // Los registros anteriores de borradores antiguos no contienen el nombre individual.
        for (Serie s : e.series) if (s.ejercicioReal == null) return false;
        e.nombre = nombre;
        if (e.tipo != tipo) { e.repsPrevistas = ""; }
        e.tipo = tipo;
        e.peso = e.pesoPrevisto = e.rir = "";
        e.reps = e.repsPrevistas;
        e.finTrabajo = e.pausaTrabajo = 0;
        return true;
    }

    int completados() {
        int total = 0;
        for (Ejercicio e : ejercicios) if (e.completo()) total++;
        return total;
    }

    // Los ejercicios que se saltan siguen pendientes aunque se llegue al último.
    int ejerciciosPendientes() {
        return ejercicios.size() - completados();
    }

    int seriesPendientes() {
        return totalSeries() - realizadas();
    }

    double volumen() {
        double total = 0;
        for (Ejercicio e : ejercicios) {
            for (Serie serie : e.series) {
                if (!serie.desmarcada && !serie.calentamiento) total += serie.peso * serie.reps;
            }
        }
        return total;
    }

    static final class Descanso implements Serializable {
        private static final long serialVersionUID = 1L;
        private long fin;
        private long pausa;

        void iniciar(long duracion, long ahora) {
            pausa = 0;
            fin = duracion > 0 ? ahora + duracion : 0;
        }

        boolean activo() {
            return fin != 0;
        }

        long vencimiento() { return fin; }

        long restante(long ahora) {
            return activo() ? Math.max(0, fin - ahora) : pausa;
        }

        void pausar(long ahora) {
            pausa = restante(ahora);
            fin = 0;
        }

        void ampliar(long ahora) {
            if (pausa > 0) pausa += 30000;
            else iniciar(restante(ahora) + 30000, ahora);
        }

        void reducir(long ahora) {
            long tiempo = Math.max(0, restante(ahora) - 30000);
            if (activo()) iniciar(tiempo, ahora);
            else pausa = tiempo;
        }

        void saltar() {
            pausa = 0;
            fin = 0;
        }
    }
}
