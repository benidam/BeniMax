package com.abencar.benimax;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.TextKeyListener;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.function.Consumer;
import java.util.function.IntPredicate;

final class DialogoPeso {
    private DialogoPeso() {}

    static AlertDialog mostrar(AppCompatActivity pantalla, String borrador,
                                Consumer<String> recordar, IntPredicate guardar) {
        View contenido = pantalla.getLayoutInflater().inflate(R.layout.dialogo_peso, null);
        EditText entrada = contenido.findViewById(R.id.pesoCorporal);
        // Pedimos teclado decimal sin filtrar el texto pegado: así se validan
        // la coma, el punto y también los valores incorrectos íntegramente.
        entrada.setKeyListener(TextKeyListener.getInstance());
        entrada.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        entrada.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        entrada.setText(borrador);
        entrada.setSelection(entrada.length());
        entrada.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                recordar.accept(s.toString());
            }
            public void afterTextChanged(Editable s) {}
        });

        AlertDialog dialogo = new AlertDialog.Builder(pantalla)
                .setTitle(R.string.peso_nuevo)
                .setView(contenido)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.registrar_peso, null)
                .create();
        Runnable confirmar = () -> {
            int gramos;
            try {
                gramos = RegistroPeso.leerGramos(entrada.getText().toString());
            } catch (IllegalArgumentException error) {
                entrada.setError(pantalla.getString(R.string.peso_invalido));
                return;
            }
            if (guardar.test(gramos)) dialogo.dismiss();
            else entrada.setError(pantalla.getString(R.string.peso_cargando));
        };
        dialogo.setOnShowListener(d -> {
            entrada.requestFocus();
            if (dialogo.getWindow() != null) {
                // Solo se adapta la ventana del formulario, no la lista de Progreso.
                dialogo.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                        | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
                entrada.post(() -> {
                    if (dialogo.isShowing() && dialogo.getWindow() != null)
                        WindowCompat.getInsetsController(dialogo.getWindow(), entrada)
                                .show(WindowInsetsCompat.Type.ime());
                });
            }
        });
        entrada.setOnEditorActionListener((v, accion, evento) -> {
            if (accion != EditorInfo.IME_ACTION_DONE) return false;
            confirmar.run();
            return true;
        });
        dialogo.show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> confirmar.run());
        return dialogo;
    }
}
