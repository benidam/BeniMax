package com.abencar.benimax;

import android.content.Intent;
import android.widget.FrameLayout;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

final class Navegacion {
    private static final Class<?>[] DESTINOS = {MainActivity.class, MisRutinasActivity.class,
            BibliotecaActivity.class, MiProgresoActivity.class, PerfilActivity.class};

    static void mostrar(AppCompatActivity pantalla, int layout, int actual) {
        if (actual < 0) {
            pantalla.setContentView(layout);
            return;
        }
        pantalla.setContentView(R.layout.con_navegacion);
        FrameLayout contenido = pantalla.findViewById(R.id.contenidoSeccion);
        pantalla.getLayoutInflater().inflate(layout, contenido, true);
        BottomNavigationView barra = pantalla.findViewById(R.id.barraSecciones);
        int[] iconos = {android.R.drawable.ic_menu_view, R.drawable.ic_barbell,
                R.drawable.ic_biblioteca, R.drawable.ic_progreso, android.R.drawable.ic_menu_myplaces};
        String[] nombres = {"Inicio", "Entrenar", "Biblioteca", "Progreso", "Perfil"};
        for (int i = 0; i < nombres.length; i++) {
            barra.getMenu().add(0, i + 1, i, nombres[i]).setIcon(iconos[i]);
        }
        barra.setSelectedItemId(actual + 1);
        barra.setOnItemSelectedListener(item -> {
            int destino = item.getItemId() - 1;
            if (destino == actual) return true;
            Intent intent = new Intent(pantalla, DESTINOS[destino]);
            if (destino == 1) intent.putExtra(MisRutinasActivity.EXTRA_ENTRENAR, true);
            if (destino == 0) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            pantalla.startActivity(intent);
            if (actual != 0) pantalla.finish();
            return false;
        });
    }
}
