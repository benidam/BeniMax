package com.abencar.benimax;

import android.content.res.Resources;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.PopupMenu;

// El selector solo muestra la flecha. El gestor y el editor añaden acciones al menú.
final class TarjetaRutina {
    private final View tarjeta;
    private PopupMenu menu;

    TarjetaRutina(LinearLayout contenedor, String titulo, String detalle, Runnable pulsar) {
        tarjeta = LayoutInflater.from(contenedor.getContext()).inflate(R.layout.item_rutina, contenedor, false);
        ((TextView) tarjeta.findViewById(R.id.nombreRutina)).setText(titulo);
        ((TextView) tarjeta.findViewById(R.id.detalleRutina)).setText(detalle);
        if (pulsar == null) {
            tarjeta.setClickable(false);
            tarjeta.setFocusable(false);
            tarjeta.findViewById(R.id.flechaRutina).setVisibility(View.GONE);
        } else tarjeta.setOnClickListener(v -> pulsar.run());
        View boton = tarjeta.findViewById(R.id.opcionesRutina);
        boton.setContentDescription(tarjeta.getResources().getString(R.string.opciones_de, titulo));
        contenedor.addView(tarjeta);
    }

    void miniatura(ImagenesEjercicio imagenes, EjercicioCatalogo ejercicio) {
        android.widget.ImageView foto = tarjeta.findViewById(R.id.miniaturaRutina);
        foto.setVisibility(View.VISIBLE);
        imagenes.mostrar(foto, ejercicio);
    }

    void opcion(int texto, Runnable accion) {
        if (menu == null) {
            tarjeta.findViewById(R.id.flechaRutina).setVisibility(View.GONE);
            View boton = tarjeta.findViewById(R.id.opcionesRutina);
            boton.setVisibility(View.VISIBLE);
            menu = new PopupMenu(tarjeta.getContext(), boton);
            boton.setOnClickListener(v -> menu.show());
        }
        menu.getMenu().add(texto).setOnMenuItemClickListener(item -> {
            accion.run();
            return true;
        });
    }

    static String objetivo(Resources recursos, Rutina.Paso paso) {
        String series = recursos.getQuantityString(R.plurals.rutina_series, paso.series, paso.series);
        String objetivo = paso.repeticiones.isEmpty() ? series : recursos.getString(R.string.rutina_reps, series, paso.repeticiones);
        if (paso.tipo == TipoSerie.TIEMPO) objetivo = series + (paso.repeticiones.isEmpty()
                ? " · Por tiempo" : " × " + paso.repeticiones + " s");
        if (paso.tipo == TipoSerie.LIBRE) objetivo += " · Sin peso";
        return objetivo + (paso.descanso == 0 ? " · Sin descanso" : " · " + paso.descanso + " s de descanso");
    }
}