package com.abencar.benimax;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.auth.FirebaseAuth;
import org.json.*;
import java.util.*;

final class Objetivos {
    private final MiProgresoActivity pantalla;
    private final LinearLayout panel;
    private final SharedPreferences archivo;
    private final String uid = FirebaseAuth.getInstance().getUid();
    private final String[] tipos = {"Días esta semana", "Carga máxima (kg)", "Sesiones totales"};
    private final String clave = uid + "/metas";
    private JSONArray metas;
    private final Set<String> ejercicios = new TreeSet<>();
    private ResumenPeriodo completo, semanal;

    Objetivos(MiProgresoActivity pantalla, View vista) {
        this.pantalla = pantalla;
        panel = vista.findViewById(R.id.metas);
        archivo = pantalla.getSharedPreferences("perfil", 0);
        try {
            metas = new JSONArray(archivo.getString(clave, "[]"));
        } catch (JSONException error) {
            ((TextView) vista.findViewById(R.id.tituloMetas)).setText("No se pudieron leer tus objetivos");
        }
        pintar();
        vista.findViewById(R.id.nuevaMeta).setOnClickListener(v -> {
            if (metas == null) return;
            new AlertDialog.Builder(pantalla).setTitle("Nuevo objetivo")
                    .setItems(tipos, (d, tipo) -> {
                        if (tipo != 1) editar(-1, tipo, "");
                        else elegir();
                    }).show();
        });
    }

    private void elegir() {
        String[] lista = ejercicios.toArray(new String[0]);
        if (lista.length == 0) {
            Toast.makeText(pantalla, "Espera a que se cargue el catálogo", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(pantalla).setTitle("Ejercicio")
                .setItems(lista, (d, i) -> editar(-1, 1, lista[i])).show();
    }

    void mostrar(List<SesionGuardada> sesiones, Set<String> nombres) {
        long ahora = System.currentTimeMillis();
        completo = new ResumenPeriodo(sesiones, Collections.emptyMap(), 0, ahora);
        semanal = new ResumenPeriodo(sesiones, Collections.emptyMap(), new Semana(ahora).limites[0], ahora);
        ejercicios.addAll(nombres);
        ejercicios.addAll(completo.marcas.keySet());
        pintar();
    }

    private void pintar() {
        if (metas == null || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
        panel.removeAllViews();
        for (int i = 0; i < metas.length(); i++) {
            final int posicion = i;
            JSONArray meta = metas.optJSONArray(i);
            int tipo = meta.optInt(0);
            String nombre = meta.optString(1);
            double limite = meta.optDouble(2);
            String titulo = tipo == 1 ? nombre + " (kg)" : tipos[tipo];
            TextView texto = new TextView(pantalla);
            texto.setMinHeight((int) (48 * pantalla.getResources().getDisplayMetrics().density));
            texto.setGravity(android.view.Gravity.CENTER_VERTICAL);
            texto.setTextColor(pantalla.getColor(R.color.ink));
            texto.setText(titulo + " · " + numero(limite) + "   ✎");
            texto.setOnClickListener(v -> editar(posicion, tipo, nombre));
            panel.addView(texto);
            if (completo == null) continue;
            double actual = tipo == 0 ? semanal.dias.size() : tipo == 1
                    ? completo.marcas.getOrDefault(nombre, 0d) : completo.sesiones.size();
            texto.setText(titulo + " · " + numero(actual) + " / " + numero(limite) + "   ✎");
            ProgressBar barra = new ProgressBar(pantalla, null, android.R.attr.progressBarStyleHorizontal);
            barra.setProgressTintList(android.content.res.ColorStateList.valueOf(pantalla.getColor(R.color.lima)));
            barra.setProgress((int) Math.min(100, actual * 100 / limite));
            panel.addView(barra);
        }
    }

    private String numero(double n) {
        return java.text.NumberFormat.getInstance().format(n);
    }

    private void editar(int indice, int tipo, String nombre) {
        EditText cantidad = new EditText(pantalla);
        cantidad.setInputType(android.text.InputType.TYPE_CLASS_NUMBER |
                (tipo == 1 ? android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        if (indice >= 0) cantidad.setText(java.math.BigDecimal.valueOf(metas.optJSONArray(indice).optDouble(2)).stripTrailingZeros().toPlainString());
        AlertDialog.Builder builder = new AlertDialog.Builder(pantalla)
                .setTitle(tipos[tipo] + (nombre.isEmpty() ? "" : " · " + nombre)).setView(cantidad)
                .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null);
        if (indice >= 0) builder.setNeutralButton("Eliminar", (d, i) ->
                new AlertDialog.Builder(pantalla).setMessage("¿Eliminar este objetivo?")
                        .setNegativeButton("Cancelar", null).setPositiveButton("Eliminar", (a, b) -> {
                            metas.remove(indice);
                            guardar();
                        }).show());
        AlertDialog dialogo = builder.show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                double n = Entrenamiento.leerPeso(cantidad.getText().toString());
                if (n <= 0 || (tipo != 1 && n != Math.floor(n)) || (tipo == 0 && n > 7))
                    throw new IllegalArgumentException();
                JSONArray meta = new JSONArray().put(tipo).put(nombre).put(n);
                metas.put(indice < 0 ? metas.length() : indice, meta);
                guardar();
                dialogo.dismiss();
            } catch (IllegalArgumentException | JSONException error) {
                cantidad.setError(tipo == 0 ? "De 1 a 7 días" : "Revisa la cantidad");
            }
        });
    }

    private void guardar() {
        if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
        archivo.edit().putString(clave, metas.toString()).apply();
        pintar();
    }
}
