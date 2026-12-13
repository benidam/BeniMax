package com.abencar.benimax;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Solo descarga imágenes pequeñas. Los vídeos nunca pasan por aquí.
final class ImagenesEjercicio {
    private static final int LIMITE = 2 * 1024 * 1024;
    private final ExecutorService tareas = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> memoria = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String clave, Bitmap imagen) {
            return imagen.getByteCount();
        }
    };

    void mostrar(ImageView vista, String url) {
        vista.setTag(url);
        vista.setScaleType(ImageView.ScaleType.CENTER);
        vista.setImageTintList(ColorStateList.valueOf(vista.getContext().getColor(R.color.lima)));
        vista.setImageResource(R.drawable.ic_barbell);
        if (url.isEmpty()) return;
        Bitmap guardada = memoria.get(url);
        if (guardada != null) {
            colocar(vista, guardada);
            return;
        }

        tareas.execute(() -> {
            try {
                Bitmap foto = descargar(url);
                if (foto == null || tareas.isShutdown()) return;
                memoria.put(url, foto);
                // Android puede reutilizar la fila para otro ejercicio mientras carga.
                vista.post(() -> {
                    if (url.equals(vista.getTag()) && !tareas.isShutdown()) colocar(vista, foto);
                });
            } catch (IOException ignorado) {
                // Si falla la red o caduca el enlace se mantiene la mancuerna.
            }
        });
    }

    private void colocar(ImageView vista, Bitmap foto) {
        vista.setImageTintList(null);
        vista.setScaleType(vista.getId() == R.id.imagenLista
                ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        vista.setImageBitmap(foto);
    }

    private Bitmap descargar(String url) throws IOException {
        HttpURLConnection conexion = (HttpURLConnection) new URL(url).openConnection();
        conexion.setConnectTimeout(5000);
        conexion.setReadTimeout(6000);
        conexion.setInstanceFollowRedirects(false);
        try {
            if (conexion.getResponseCode() != 200 || conexion.getContentLengthLong() > LIMITE) return null;
            try (InputStream entrada = conexion.getInputStream()) {
                ByteArrayOutputStream datos = new ByteArrayOutputStream();
                byte[] bloque = new byte[8192];
                int n;
                while ((n = entrada.read(bloque)) != -1) {
                    if (datos.size() + n > LIMITE || tareas.isShutdown()) return null;
                    datos.write(bloque, 0, n);
                }
                byte[] bytes = datos.toByteArray();
                BitmapFactory.Options opciones = new BitmapFactory.Options();
                opciones.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opciones);
                int lado = Math.max(opciones.outWidth, opciones.outHeight);
                if (lado <= 0 || lado > 10000) return null;
                opciones.inJustDecodeBounds = false;
                opciones.inSampleSize = 1;
                while (lado / opciones.inSampleSize > 768) opciones.inSampleSize *= 2;
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opciones);
            }
        } finally {
            conexion.disconnect();
        }
    }

    void cerrar() {
        tareas.shutdownNow();
        memoria.evictAll();
    }
}
