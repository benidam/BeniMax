package com.abencar.benimax;

import android.os.CancellationSignal;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import java.util.function.Consumer;

final class CredencialGoogle {
    static int cliente(AppCompatActivity pantalla) {
        return pantalla.getResources().getIdentifier("default_web_client_id", "string", pantalla.getPackageName());
    }

    static void solicitar(AppCompatActivity pantalla, int cliente, CancellationSignal cancelar,
                          Consumer<String> token, Consumer<Exception> fallo) {
        try {
            GetCredentialRequest solicitud = new GetCredentialRequest.Builder()
                    .addCredentialOption(new GetSignInWithGoogleOption.Builder(pantalla.getString(cliente)).build())
                    .build();
            CredentialManager.create(pantalla).getCredentialAsync(pantalla, solicitud, cancelar,
                    ContextCompat.getMainExecutor(pantalla), new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse respuesta) {
                            if (pantalla.isDestroyed() || pantalla.isFinishing() || cancelar.isCanceled()) return;
                            try {
                                Credential c = respuesta.getCredential();
                                if (!(c instanceof CustomCredential)
                                        || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                                    throw new IllegalArgumentException();
                                }
                                token.accept(GoogleIdTokenCredential.createFrom(c.getData()).getIdToken());
                            } catch (Exception error) {
                                fallo.accept(error);
                            }
                        }

                        @Override public void onError(GetCredentialException error) {
                            if (!pantalla.isDestroyed() && !pantalla.isFinishing() && !cancelar.isCanceled()) fallo.accept(error);
                        }
                    });
        } catch (RuntimeException error) {
            fallo.accept(error);
        }
    }

    private CredencialGoogle() {}
}
