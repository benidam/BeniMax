package com.abencar.benimax;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.credentials.*;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.*;
import com.google.firebase.auth.*;

public class LoginActivity extends AppCompatActivity {
    private EditText correo, clave;
    private FirebaseAuth auth;
    private boolean ocupado;
    @Override protected void onCreate(Bundle estado){
        super.onCreate(estado);auth=FirebaseAuth.getInstance();
        if(auth.getCurrentUser()!=null){entrar();return;}
        setContentView(R.layout.activity_login);
        correo=findViewById(R.id.etCorreo);clave=findViewById(R.id.etContra);
        findViewById(R.id.btnValidarlog).setOnClickListener(v->correo(false));
        findViewById(R.id.btnRegistrarse).setOnClickListener(v->correo(true));
        findViewById(R.id.btnGoogle).setOnClickListener(v->google());
    }
    private void entrar(){startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();}
    private void correo(boolean registro){
        if(ocupado)return;String e=correo.getText().toString().trim(),p=clave.getText().toString();
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()||p.isEmpty()){aviso("Introduce correo y contraseña.");return;}
        ocupado=true;
        (registro?auth.createUserWithEmailAndPassword(e,p):auth.signInWithEmailAndPassword(e,p)).addOnCompleteListener(this,t->{ocupado=false;if(t.isSuccessful())entrar();else aviso("No se pudo acceder. Revisa las credenciales y la conexión.");});
    }
    private void google(){
        if(ocupado)return;
        int id=getResources().getIdentifier("default_web_client_id","string",getPackageName());
        if(id==0){aviso("Google aún no está configurado. Puedes entrar con tu correo.");return;}
        ocupado=true;
        GetGoogleIdOption opcion=new GetGoogleIdOption.Builder().setServerClientId(getString(id)).setFilterByAuthorizedAccounts(false).build();
        GetCredentialRequest solicitud=new GetCredentialRequest.Builder().addCredentialOption(opcion).build();
        CredentialManager.create(this).getCredentialAsync(this,solicitud,new CancellationSignal(),androidx.core.content.ContextCompat.getMainExecutor(this),new CredentialManagerCallback<GetCredentialResponse,GetCredentialException>(){
            @Override public void onResult(GetCredentialResponse r){
                try{
                    Credential c=r.getCredential();
                    if(!(c instanceof CustomCredential)||!GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType()))throw new IllegalArgumentException();
                    String token=GoogleIdTokenCredential.createFrom(c.getData()).getIdToken();
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token,null)).addOnCompleteListener(LoginActivity.this,t->{ocupado=false;if(t.isSuccessful())entrar();else aviso("No se pudo acceder con Google.");});
                }catch(Exception e){ocupado=false;aviso("No se pudo obtener la identidad de Google.");}
            }
            @Override public void onError(GetCredentialException e){ocupado=false;aviso("Inicio con Google no completado.");}
        });
    }
    private void aviso(String t){Toast.makeText(this,t,Toast.LENGTH_LONG).show();}
}
