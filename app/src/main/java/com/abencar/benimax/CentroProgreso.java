package com.abencar.benimax;

import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import java.text.SimpleDateFormat;
import java.util.*;

final class CentroProgreso {
    private final MiProgresoActivity pantalla;
    private final Objetivos objetivos;
    private final HistorialSesiones historial;
    private final TextView total, datos;
    private final Button cargas, calendario, periodo;
    private final Map<String, String> grupos = new TreeMap<>();
    private final String[] opciones = {"Últimos 7 días", "Últimos 30 días", "Últimos 90 días", "Histórico completo"};
    private final int[] dias = {7, 30, 90, 0};
    private int filtro;
    private ResumenPeriodo resumen;

    CentroProgreso(MiProgresoActivity pantalla, View vista, int filtro) {
        this.pantalla = pantalla;
        this.filtro = filtro;
        historial = new ViewModelProvider(pantalla).get(HistorialSesiones.class);
        objetivos = new Objetivos(pantalla, vista);
        total = vista.findViewById(R.id.totalCentro);
        datos = vista.findViewById(R.id.datosCentro);
        periodo = vista.findViewById(R.id.periodoCentro);
        cargas = vista.findViewById(R.id.cargasCentro);
        calendario = vista.findViewById(R.id.calendarioCentro);
        periodo.setText(opciones[filtro] + " ▾");
        periodo.setOnClickListener(v -> new AlertDialog.Builder(pantalla).setTitle("Periodo")
                .setItems(opciones, (d, i) -> {
                    this.filtro = i;
                    periodo.setText(opciones[i] + " ▾");
                    actualizar();
                    pantalla.filtrarPeso();
                }).show());
        calendario.setOnClickListener(v -> mes(Calendar.getInstance()));
        cargas.setOnClickListener(v -> elegir());
        total.setOnClickListener(v -> { if (!listo()) historial.cargar(); });
        historial.mensaje.observe(pantalla, estado -> actualizar());
        if (historial.mensaje.getValue() == null) historial.cargar();
        CatalogoEjercicios.cargar((lista, cache, error) -> {
            if (!historial.esTitular() || pantalla.isDestroyed()) return;
            for (EjercicioCatalogo e : lista) grupos.put(e.nombre, e.grupo);
            actualizar();
        });
    }

    int filtro() { return filtro; }
    long desde() { return ResumenPeriodo.desde(System.currentTimeMillis(), dias[filtro]); }

    private boolean listo() {
        Integer estado = historial.mensaje.getValue();
        return estado != null && (estado == 0 || estado == R.string.historial_vacio);
    }

    private void actualizar() {
        if (!historial.esTitular()) return;
        if (listo() && historial.hayMas) { historial.cargar(); return; }
        boolean ok = listo();
        calendario.setEnabled(ok);
        cargas.setEnabled(ok);
        if (!ok) {
            Integer estado = historial.mensaje.getValue();
            total.setText(estado == null || estado == R.string.historial_cargando
                    ? "Consultando actividad…" : "Toca para reintentar");
            datos.setText(estado == null ? "" : pantalla.getString(estado));
            return;
        }
        objetivos.mostrar(historial.sesiones, grupos.keySet());
        resumen = new ResumenPeriodo(historial.sesiones, grupos, desde(), System.currentTimeMillis());
        long s = resumen.duracion / 1000;
        total.setText(resumen.sesiones.size() + " sesiones · " + resumen.dias.size() + " días");
        StringBuilder texto = new StringBuilder(String.format(Locale.getDefault(),
                "%02d:%02d:%02d entrenado · %,.1f kg de volumen\n", s/3600, s/60%60, s%60, resumen.volumen));
        if (!resumen.grupos.isEmpty()) texto.append("\nSeries por grupo principal\n");
        resumen.grupos.forEach((grupo, n) -> texto.append(grupo).append("   ").append(n).append("\n"));
        datos.setText(texto.append("\nVolumen = kg × repeticiones con carga. Cada serie cuenta en un solo grupo."));
    }

    private void elegir() {
        String[] ejercicios = resumen.marcas.keySet().toArray(new String[0]);
        if (ejercicios.length == 0) {
            Toast.makeText(pantalla, "Sin cargas positivas en este periodo", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(pantalla).setTitle("Carga máxima por ejercicio")
                .setItems(ejercicios, (d, i) -> evolucion(ejercicios[i])).show();
    }

    private void evolucion(String nombre) {
        SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yy · HH:mm", Locale.getDefault());
        StringBuilder texto = new StringBuilder("Mejor carga del periodo · " + resumen.marcas.get(nombre) + " kg\n");
        SesionGuardada mejor = Estadisticas.maxima(historial.sesiones, nombre, false);
        if (mejor != null) texto.append("Récord histórico · ").append(mejor.cargas.get(nombre)).append(" kg\n");
        List<RegistroPeso> puntos = new ArrayList<>();
        for (SesionGuardada s : resumen.sesiones) {
            Double carga = s.cargas.get(nombre);
            if (carga == null) continue;
            // Reutilizamos la escala en gramos de la gráfica sin guardar pesos corporales.
            puntos.add(new RegistroPeso((int) Math.round(carga * 1000), s.fin));
            texto.append("\n").append(fecha.format(new Date(s.fin))).append("    ").append(carga).append(" kg");
        }
        AlertDialog.Builder dialogo = new AlertDialog.Builder(pantalla).setTitle(nombre)
                .setMessage(texto).setPositiveButton("Cerrar", null);
        if (puntos.size() > 1) {
            GraficaPeso grafica = new GraficaPeso(pantalla, null);
            grafica.setMinimumHeight((int) (156 * pantalla.getResources().getDisplayMetrics().density));
            grafica.mostrar(puntos);
            grafica.setContentDescription("Carga máxima de cada sesión en kg");
            dialogo.setView(grafica);
        }
        dialogo.show();
    }

    private void mes(Calendar c) {
        c.set(Calendar.DAY_OF_MONTH, 1);
        String titulo = new SimpleDateFormat("MMMM yyyy", new Locale("es", "ES")).format(c.getTime());
        TableLayout tabla = new TableLayout(pantalla);
        tabla.setStretchAllColumns(true);
        TableRow fila = new TableRow(pantalla);
        tabla.addView(fila);
        for (String dia : "L M X J V S D".split(" ")) celda(fila, dia, false);
        int huecos = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        for (int i = 0; i < huecos + c.getActualMaximum(Calendar.DAY_OF_MONTH); i++) {
            if (i % 7 == 0) {
                fila = new TableRow(pantalla);
                tabla.addView(fila);
            }
            int dia = i - huecos + 1;
            if (dia > 0) c.set(Calendar.DAY_OF_MONTH, dia);
            boolean entreno = dia > 0 && resumen.dias.contains(ResumenPeriodo.desde(c.getTimeInMillis(), 1));
            celda(fila, dia > 0 ? String.valueOf(dia) : "", entreno);
        }
        AlertDialog.Builder dialogo = new AlertDialog.Builder(pantalla).setTitle(titulo)
                .setMessage("En verde, días entrenados del periodo").setView(tabla).setPositiveButton("Cerrar", null);
        c.set(Calendar.DAY_OF_MONTH, 1);
        if (!resumen.dias.isEmpty() && ResumenPeriodo.desde(c.getTimeInMillis(), 1) > Collections.min(resumen.dias))
            dialogo.setNegativeButton("Anterior", (d, i) -> { c.add(Calendar.MONTH, -1); mes(c); });
        Calendar ahora = Calendar.getInstance();
        ahora.set(Calendar.DAY_OF_MONTH, 1);
        if (ResumenPeriodo.desde(c.getTimeInMillis(), 1) < ResumenPeriodo.desde(ahora.getTimeInMillis(), 1))
            dialogo.setNeutralButton("Siguiente", (d, i) -> { c.add(Calendar.MONTH, 1); mes(c); });
        dialogo.show();
    }

    private void celda(TableRow fila, String texto, boolean activo) {
        TextView v = new TextView(pantalla);
        v.setText(texto);
        v.setGravity(android.view.Gravity.CENTER);
        v.setMinHeight((int) (36 * pantalla.getResources().getDisplayMetrics().density));
        if (activo) {
            v.setBackgroundResource(R.color.lima);
            v.setTextColor(pantalla.getColor(R.color.canvas));
        }
        fila.addView(v);
    }
}
