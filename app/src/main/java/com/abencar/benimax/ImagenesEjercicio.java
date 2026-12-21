package com.abencar.benimax;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.storage.FirebaseStorage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Solo descarga imágenes pequeñas. Los vídeos nunca pasan por aquí.
final class ImagenesEjercicio {
    private static final int LIMITE = 2 * 1024 * 1024;
    private final ExecutorService tareas = Executors.newFixedThreadPool(2);
    private static final LruCache<String, Bitmap> memoria = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String clave, Bitmap imagen) {
            return imagen.getByteCount();
        }
    };

    void mostrar(ImageView vista, EjercicioCatalogo ejercicio) {
        String foto = ejercicio == null ? "" : ejercicio.imagen;
        String portada = ejercicio == null ? "" : ejercicio.miniatura();
        cargar(vista, foto.isEmpty() ? portada : foto, foto.isEmpty() ? "" : portada);
    }

    private void cargar(ImageView vista, String url, String alternativa) {
        // El adaptador puede pedir la misma vista varias veces mientras se descarga.
        if (!url.isEmpty() && url.equals(vista.getTag())) return;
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
            Bitmap foto = obtener(url);
            if (tareas.isShutdown()) return;
            vista.post(() -> {
                // Una fila reciclada ya puede corresponder a otro ejercicio.
                if (!url.equals(vista.getTag()) || tareas.isShutdown()) return;
                if (foto != null) colocar(vista, foto);
                else if (!alternativa.isEmpty()) cargar(vista, alternativa, "");
                else vista.setTag(null);
            });
        });
    }

    private Bitmap obtener(String url) {
        Bitmap foto = memoria.get(url);
        if (foto != null) return foto;
        try {
            byte[] bytes = descargar(url);
            if (bytes == null || tareas.isShutdown()) return null;
            foto = decodificar(bytes);
            if (foto != null) memoria.put(url, foto);
            return foto;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } catch (IOException | ExecutionException | IllegalArgumentException ignorado) {
            // Si falla la foto propia, se intenta la miniatura del mismo ejercicio.
        }
        return null;
    }

    private void colocar(ImageView vista, Bitmap foto) {
        vista.setImageTintList(null);
        vista.setScaleType(vista.getId() != R.id.imagenFicha
                ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        vista.setImageBitmap(foto);
    }

    private byte[] descargar(String url) throws IOException, ExecutionException, InterruptedException {
        // La espera solo ocurre en los dos hilos de carga, nunca en el hilo de la interfaz.
        if (url.startsWith("gs://")) {
            return Tasks.await(FirebaseStorage.getInstance().getReferenceFromUrl(url).getBytes(LIMITE));
        }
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
                return datos.toByteArray();
            }
        } finally {
            conexion.disconnect();
        }
    }

    private Bitmap decodificar(byte[] bytes) {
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

    void cerrar() {
        tareas.shutdownNow();
    }
}
