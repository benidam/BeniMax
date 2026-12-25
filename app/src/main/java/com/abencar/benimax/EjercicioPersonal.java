package com.abencar.benimax;

import android.text.InputFilter;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

final class EjercicioPersonal {
    static void crear(AppCompatActivity activity, String uid, List<EjercicioCatalogo> catalogo,
                      Consumer<String> alGuardar) {
        LinearLayout formulario = new LinearLayout(activity);
        formulario.setOrientation(LinearLayout.VERTICAL);
        int margen = (int) (24 * activity.getResources().getDisplayMetrics().density);
        formulario.setPadding(margen, 0, margen, margen / 2);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(formulario);
        EditText nombre = campo(formulario, "Nombre del ejercicio", 100, false, false);
        EditText grupo = campo(formulario, "Grupo muscular", 60, false, false);
        EditText equipo = campo(formulario, "Equipamiento", 120, false, false);
        EditText guia = campo(formulario, "Cómo se realiza", 1200, true, false);
        EditText video = campo(formulario, "Vídeo de YouTube (opcional)", 250, false, true);
        AlertDialog dialogo = new MaterialAlertDialogBuilder(activity)
                .setTitle("Crear ejercicio personal").setView(scroll)
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton("Crear", null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
            if (!requerido(nombre) || !requerido(grupo) || !requerido(equipo) || !requerido(guia)) return;
            String normalizado = EjercicioCatalogo.normalizar(texto(nombre)).replaceAll("\\s+", " ");
            for (EjercicioCatalogo ejercicio : catalogo) {
                if (normalizado.equals(EjercicioCatalogo.normalizar(ejercicio.nombre).replaceAll("\\s+", " "))) {
                    nombre.setError("Ya hay un ejercicio con este nombre");
                    return;
                }
            }
            String enlace = EjercicioCatalogo.enlaceYoutube(texto(video));
            if (!texto(video).isEmpty() && enlace.isEmpty()) {
                video.setError("Introduce el enlace directo a un vídeo de YouTube");
                return;
            }
            Map<String, Object> datos = new HashMap<>();
            datos.put("nombre", texto(nombre));
            datos.put("grupoMuscular", texto(grupo));
            datos.put("equipamiento", texto(equipo));
            datos.put("instrucciones", texto(guia));
            datos.put("youtubeUrl", enlace);
            String id = "per_" + UUID.nameUUIDFromBytes(normalizado.getBytes(StandardCharsets.UTF_8));
            v.setEnabled(false);
            CatalogoEjercicios.personales(uid).document(id).set(datos).addOnCompleteListener(activity, tarea -> {
                v.setEnabled(true);
                if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
                if (!tarea.isSuccessful()) {
                    Toast.makeText(activity, "No se pudo crear. Comprueba la conexión o si el ejercicio ya existe.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                dialogo.dismiss();
                alGuardar.accept((String) datos.get("nombre"));
            });
        });
    }

    private static EditText campo(LinearLayout padre, String etiqueta, int limite,
                                  boolean multilinea, boolean enlace) {
        TextView titulo = new TextView(padre.getContext());
        titulo.setText(etiqueta);
        EditText campo = new EditText(padre.getContext());
        campo.setId(android.view.View.generateViewId());
        titulo.setLabelFor(campo.getId());
        campo.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limite)});
        campo.setInputType(InputType.TYPE_CLASS_TEXT | (multilinea ? InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : enlace ? InputType.TYPE_TEXT_VARIATION_URI : InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
        if (multilinea) campo.setMinLines(2);
        padre.addView(titulo);
        padre.addView(campo, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        return campo;
    }

    private static String texto(EditText campo) {
        return campo.getText().toString().trim();
    }

    private static boolean requerido(EditText campo) {
        if (!texto(campo).isEmpty()) return true;
        campo.setError("Completa este campo");
        campo.requestFocus();
        return false;
    }
}
