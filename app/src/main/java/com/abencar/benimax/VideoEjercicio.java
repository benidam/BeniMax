package com.abencar.benimax;

import android.app.Dialog;
import android.net.Uri;
import android.view.View;
import android.widget.MediaController;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.storage.FirebaseStorage;

// La ficha no pide la URL de descarga hasta que el usuario pulsa reproducir.
final class VideoEjercicio {
    private final Dialog dialogo;
    private VideoView video;
    private View espera;
    private final Runnable tiempoAgotado = this::error;

    VideoEjercicio(AppCompatActivity pantalla, EjercicioCatalogo ejercicio) {
        this(pantalla, ejercicio, ejercicio.video.isEmpty());
    }

    VideoEjercicio(AppCompatActivity pantalla, EjercicioCatalogo ejercicio, boolean usarYoutube) {
        if (usarYoutube) {
            dialogo = new ReproductorYoutube(pantalla, ejercicio);
            dialogo.show();
            return;
        }
        View contenido = pantalla.getLayoutInflater().inflate(R.layout.video_ejercicio, null);
        video = contenido.findViewById(R.id.reproductorEjercicio);
        espera = contenido.findViewById(R.id.esperaVideo);
        dialogo = new MaterialAlertDialogBuilder(pantalla, R.style.DialogoRutina)
                .setTitle(ejercicio.nombre)
                .setView(contenido)
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        dialogo.setOnDismissListener(d -> {
            espera.removeCallbacks(tiempoAgotado);
            video.stopPlayback();
        });
        espera.postDelayed(tiempoAgotado, 30000);
        if (ejercicio.video.startsWith("gs://")) {
            FirebaseStorage.getInstance().getReferenceFromUrl(ejercicio.video)
                    .getDownloadUrl().addOnCompleteListener(pantalla, tarea -> {
                        if (tarea.isSuccessful()) reproducir(tarea.getResult());
                        else error();
                    });
        } else {
            reproducir(Uri.parse(ejercicio.video));
        }
    }

    private void reproducir(Uri uri) {
        if (!dialogo.isShowing()) return;
        video.setMediaController(new MediaController(video.getContext()));
        video.setOnPreparedListener(reproductor -> {
            espera.removeCallbacks(tiempoAgotado);
            espera.setVisibility(View.GONE);
            if (dialogo.isShowing()) video.start();
        });
        video.setOnErrorListener((reproductor, codigo, detalle) -> {
            error();
            return true;
        });
        video.setVideoURI(uri);
    }

    private void error() {
        if (!dialogo.isShowing()) return;
        cerrar();
        Toast.makeText(video.getContext(), R.string.video_error, Toast.LENGTH_LONG).show();
    }

    void cerrar() {
        dialogo.dismiss();
    }
}
