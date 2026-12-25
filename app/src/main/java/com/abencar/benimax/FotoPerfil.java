package com.abencar.benimax;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class FotoPerfil {
    static AtomicFile archivo(Context c, String uid) {
        String id = Base64.encodeToString(uid.getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE | Base64.NO_WRAP);
        return new AtomicFile(new File(c.getNoBackupFilesDir(), "avatar_" + id + ".jpg"));
    }

    static Bitmap guardar(Context c, String uid, Uri uri) throws IOException {
        BitmapFactory.Options opciones = new BitmapFactory.Options();
        opciones.inJustDecodeBounds = true;
        try (InputStream entrada = c.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(entrada, null, opciones);
        }
        opciones.inSampleSize = 1;
        while (Math.max(opciones.outWidth, opciones.outHeight) / opciones.inSampleSize > 768) {
            opciones.inSampleSize *= 2;
        }
        opciones.inJustDecodeBounds = false;
        Bitmap foto;
        try (InputStream entrada = c.getContentResolver().openInputStream(uri)) {
            foto = BitmapFactory.decodeStream(entrada, null, opciones);
        }
        if (foto == null) throw new IOException("Imagen ilegible");
        try (InputStream entrada = c.getContentResolver().openInputStream(uri)) {
            if (entrada != null) {
                int orientacion = new ExifInterface(entrada).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                Matrix matriz = new Matrix();
                if (orientacion == 2 || orientacion == 5 || orientacion == 7) matriz.postScale(-1, 1);
                if (orientacion == 4) matriz.postScale(1, -1);
                if (orientacion == 3) matriz.postRotate(180);
                if (orientacion == 5 || orientacion == 6) matriz.postRotate(90);
                if (orientacion == 7 || orientacion == 8) matriz.postRotate(-90);
                if (!matriz.isIdentity())
                    foto = Bitmap.createBitmap(foto, 0, 0, foto.getWidth(), foto.getHeight(), matriz, true);
            }
        } catch (IOException ignorada) {
            // Algunos formatos no incluyen EXIF.
        }
        AtomicFile archivo = archivo(c, uid);
        FileOutputStream salida = archivo.startWrite();
        try {
            if (!foto.compress(Bitmap.CompressFormat.JPEG, 88, salida)) throw new IOException("Imagen ilegible");
            archivo.finishWrite(salida);
            return foto;
        } catch (IOException | RuntimeException error) {
            archivo.failWrite(salida);
            throw error;
        }
    }

    private FotoPerfil() {}
}
