package com.abencar.benimax;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.List;
import java.util.function.Function;

final class ListaEjerciciosEntreno {
    interface Acciones {
        void opciones(int ejercicio);
        void editar(int ejercicio, int fila, boolean marcar);
        void marcar(int ejercicio, int fila, boolean marcada);
        void anadir(int ejercicio);
    }

    private final ScrollView pantalla;
    private final LinearLayout tarjetas;
    private final LayoutInflater inflater;
    private final Entrenamiento sesion;
    private final ImagenesEjercicio imagenes;
    private final Acciones acciones;

    ListaEjerciciosEntreno(ScrollView pantalla, Entrenamiento sesion, String rutina,
                          ImagenesEjercicio imagenes, Acciones acciones) {
        this.pantalla = pantalla;
        this.sesion = sesion;
        this.imagenes = imagenes;
        this.acciones = acciones;
        tarjetas = pantalla.findViewById(R.id.tarjetasEjerciciosEntreno);
        inflater = LayoutInflater.from(pantalla.getContext());
        texto(pantalla, R.id.listaNombreRutina, rutina);
    }

    void mostrar(List<SesionGuardada> historial, Function<String, EjercicioCatalogo> catalogo) {
        int desplazamiento = pantalla.getScrollY();
        tarjetas.removeAllViews();
        ProgressBar barra = pantalla.findViewById(R.id.listaBarraEntreno);
        barra.setMax(sesion.totalSeries());
        barra.setProgress(sesion.realizadas());
        texto(pantalla, R.id.listaProgresoEntreno, cadena(R.string.progreso_lista_entreno,
                sesion.realizadas(), sesion.totalSeries(), sesion.ejerciciosPendientes()));
        for (int i = 0; i < sesion.ejercicios.size(); i++) mostrarTarjeta(i, historial, catalogo);
        pantalla.post(() -> pantalla.scrollTo(0, desplazamiento));
    }

    private void mostrarTarjeta(int indice, List<SesionGuardada> historial,
                                Function<String, EjercicioCatalogo> catalogo) {
        Entrenamiento.Ejercicio ejercicio = sesion.ejercicios.get(indice);
        View tarjeta = inflater.inflate(R.layout.tarjeta_ejercicio_entreno, tarjetas, false);
        // Las tarjetas repiten IDs. Al recrear la Activity, las marcas salen del borrador.
        tarjeta.setSaveFromParentEnabled(false);
        texto(tarjeta, R.id.nombreTarjetaEntreno, ejercicio.nombre);
        texto(tarjeta, R.id.objetivoTarjetaEntreno, cadena(R.string.objetivo_tarjeta_entreno,
                ejercicio.efectivas(), ejercicio.objetivo, ejercicio.segundos));
        imagenes.mostrar(tarjeta.findViewById(R.id.fotoTarjetaEntreno), catalogo.apply(ejercicio.nombre));
        View opciones = tarjeta.findViewById(R.id.opcionesTarjetaEntreno);
        opciones.setContentDescription(cadena(R.string.opciones_ejercicio_entreno, ejercicio.nombre));
        opciones.setOnClickListener(v -> acciones.opciones(indice));
        View anadir = tarjeta.findViewById(R.id.anadirFilaEntreno);
        anadir.setEnabled(sesion.seleccionEditable() && ejercicio.objetivo < 99
                && ejercicio.filasEfectivasGuardadas() < 99);
        anadir.setOnClickListener(v -> acciones.anadir(indice));

        LinearLayout filas = tarjeta.findViewById(R.id.filasTarjetaEntreno);
        boolean peso = ejercicio.tipo == TipoSerie.CARGA;
        boolean tiempo = ejercicio.tipo == TipoSerie.TIEMPO;
        boolean reps = ejercicio.tipo != TipoSerie.TIEMPO;
        for (Entrenamiento.Serie serie : ejercicio.series) {
            if (serie.vacia()) continue;
            peso |= serie.tipo == TipoSerie.CARGA;
            tiempo |= serie.tipo == TipoSerie.TIEMPO;
            reps |= serie.tipo != TipoSerie.TIEMPO;
        }
        View cabecera = crearFila(filas, peso, reps);
        texto(cabecera, R.id.filaNumeroSerie, cadena(R.string.cabecera_serie_entreno));
        texto(cabecera, R.id.filaSeriePrevia, cadena(R.string.cabecera_previo_entreno));
        texto(cabecera, R.id.filaPesoSerie, "Kg");
        texto(cabecera, R.id.filaRepsSerie, reps ? (tiempo ? "Rep./s" : "Reps") :
                cadena(R.string.cabecera_segundos_entreno));
        texto(cabecera, R.id.filaRirSerie, "RIR");
        cabecera.findViewById(R.id.filaMarcaSerie).setVisibility(View.INVISIBLE);
        for (int id : new int[]{R.id.filaPesoSerie, R.id.filaRepsSerie, R.id.filaRirSerie}) {
            TextView celda = cabecera.findViewById(id);
            celda.setBackground(null);
            celda.setMinHeight(0);
            celda.setTextColor(pantalla.getContext().getColor(R.color.muted));
        }

        List<SesionGuardada.Serie> anteriores = SesionGuardada.anteriores(
                historial, ejercicio.nombre, sesion.id, ejercicio.tipo);
        int efectiva = 0;
        for (int i = 0; i < ejercicio.filasPlan(); i++) {
            Entrenamiento.Serie serie = ejercicio.fila(i);
            boolean calentamiento = serie != null && serie.calentamiento;
            SesionGuardada.Serie anterior = !calentamiento && efectiva < anteriores.size()
                    ? anteriores.get(efectiva) : null;
            String numero = calentamiento ? "C" : String.valueOf(++efectiva);
            pintarFila(crearFila(filas, peso, reps), indice, i, numero, ejercicio, serie, anterior);
        }
        tarjetas.addView(tarjeta);
    }

    private View crearFila(LinearLayout contenedor, boolean peso, boolean rir) {
        View fila = inflater.inflate(R.layout.fila_serie_entreno, contenedor, false);
        fila.findViewById(R.id.filaPesoSerie).setVisibility(peso ? View.VISIBLE : View.GONE);
        fila.findViewById(R.id.filaRirSerie).setVisibility(rir ? View.VISIBLE : View.GONE);
        contenedor.addView(fila);
        return fila;
    }

    private void pintarFila(View fila, int indice, int posicion, String numero,
                            Entrenamiento.Ejercicio ejercicio, Entrenamiento.Serie serie,
                            SesionGuardada.Serie anterior) {
        boolean tieneDatos = serie != null && !serie.vacia();
        int tipo = tieneDatos ? serie.tipo : ejercicio.tipo;
        String nombre = tieneDatos && serie.ejercicioReal != null ? serie.ejercicioReal : ejercicio.nombre;
        if (!ejercicio.nombre.equals(nombre)) {
            anterior = null;
            fila.setContentDescription(nombre);
        }
        String guion = cadena(R.string.dash);
        String peso = tipo != TipoSerie.CARGA ? guion : tieneDatos ? numero(serie.peso)
                : valor(ejercicio.peso, anterior == null ? guion : numero(anterior.peso));
        String cantidad = tieneDatos ? String.valueOf(tipo == TipoSerie.TIEMPO ? serie.segundos : serie.reps)
                : valor(ejercicio.reps, anterior == null ? guion
                : String.valueOf(tipo == TipoSerie.TIEMPO ? anterior.segundos : anterior.reps));
        String rir = tipo == TipoSerie.TIEMPO ? guion : tieneDatos ? String.valueOf(serie.rir)
                : valor(ejercicio.rir, anterior == null ? "0" : String.valueOf(anterior.rir));

        texto(fila, R.id.filaNumeroSerie, numero);
        texto(fila, R.id.filaSeriePrevia, anterior == null ? guion : previo(anterior));
        celda(fila, R.id.filaPesoSerie, "Kg", peso, numero, nombre,
                indice, posicion, tipo == TipoSerie.CARGA);
        celda(fila, R.id.filaRepsSerie, tipo == TipoSerie.TIEMPO ? "Segundos" : "Repeticiones",
                cantidad, numero, nombre, indice, posicion, true);
        celda(fila, R.id.filaRirSerie, "RIR", rir, numero, nombre,
                indice, posicion, tipo != TipoSerie.TIEMPO);
        CheckBox marca = fila.findViewById(R.id.filaMarcaSerie);
        boolean marcada = tieneDatos && !serie.desmarcada;
        marca.setChecked(marcada);
        marca.setEnabled(sesion.seleccionEditable());
        marca.setContentDescription(cadena(R.string.marca_serie_entreno, numero, nombre));
        marca.setOnClickListener(v -> {
            marca.setChecked(marcada);
            if (tieneDatos) acciones.marcar(indice, posicion, !marcada);
            else acciones.editar(indice, posicion, true);
        });
    }

    private void celda(View fila, int id, String etiqueta, String valor, String numero,
                       String nombre, int ejercicio, int posicion, boolean aplica) {
        TextView celda = fila.findViewById(id);
        celda.setText(valor);
        if (!aplica || !sesion.seleccionEditable()) return;
        celda.setContentDescription(cadena(R.string.celda_serie_entreno, etiqueta, numero, nombre, valor));
        celda.setOnClickListener(v -> acciones.editar(ejercicio, posicion, false));
    }

    private String previo(SesionGuardada.Serie serie) {
        if (serie.tipo == TipoSerie.CARGA)
            return cadena(R.string.previo_peso_entreno, numero(serie.peso), serie.reps);
        return serie.tipo == TipoSerie.TIEMPO ? serie.segundos + " s" : String.valueOf(serie.reps);
    }

    private String numero(double valor) {
        return NumberFormat.getInstance().format(valor);
    }

    private String valor(String actual, String alternativa) {
        return actual.isEmpty() ? alternativa : actual;
    }

    private String cadena(int id, Object... args) {
        return pantalla.getResources().getString(id, args);
    }

    private void texto(View padre, int id, String valor) {
        ((TextView) padre.findViewById(id)).setText(valor);
    }
}
