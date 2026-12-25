package com.abencar.benimax;

import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.google.firebase.auth.FirebaseAuth;

final class AvisoSincronizacion implements DefaultLifecycleObserver {
    private final AppCompatActivity pantalla;
    private final TextView vista;
    private final String uid;
    private final ColaSesiones cola;
    private final ConnectivityManager red;
    private final ConnectivityManager.NetworkCallback escucha = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities capacidades) {
            pantalla.runOnUiThread(() -> actualizar(true));
        }

        @Override public void onLost(Network n) {
            pantalla.runOnUiThread(() -> actualizar(false));
        }
    };
    private boolean visible;

    AvisoSincronizacion(AppCompatActivity pantalla, TextView vista, String uid) {
        this.pantalla = pantalla;
        this.vista = vista;
        this.uid = uid;
        cola = new ColaSesiones(pantalla, uid);
        red = pantalla.getSystemService(ConnectivityManager.class);
        pantalla.getLifecycle().addObserver(this);
        ColaSesiones.cambios().observe(pantalla, cambio -> {
            if (uid.equals(cambio.uid)) actualizar(false);
        });
    }

    @Override public void onStart(LifecycleOwner propietario) {
        visible = true;
        if (red != null) red.registerDefaultNetworkCallback(escucha);
        actualizar(true);
    }

    @Override public void onStop(LifecycleOwner propietario) {
        visible = false;
        if (red != null) red.unregisterNetworkCallback(escucha);
    }

    private void actualizar(boolean iniciar) {
        if (!visible || !uid.equals(FirebaseAuth.getInstance().getUid())) {
            vista.setVisibility(View.GONE);
            return;
        }
        boolean conectado = SincronizarSesiones.hayInternet(pantalla);
        int pendientes = cola.listar().size();
        String texto = conectado ? "" : pantalla.getString(R.string.entreno_sin_conexion);
        if (pendientes > 0) {
            String cantidad = pantalla.getResources().getQuantityString(
                    R.plurals.sesiones_por_sincronizar, pendientes, pendientes);
            texto = texto.isEmpty() ? cantidad : pantalla.getString(R.string.sincronizacion_conexion_y_pendientes, texto, cantidad);
            if (iniciar) SincronizarSesiones.activar(pantalla, uid);
        }
        vista.setText(texto);
        vista.setVisibility(texto.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
