package com.abencar.benimax;
import android.content.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import com.google.android.gms.tasks.Tasks;
import org.junit.Test;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static org.junit.Assert.*;
import java.util.concurrent.TimeUnit;
public class Fase9MovilTest {
 @Test public void rutinasSeriesNotas() throws Exception {
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
  FirebaseAuth auth=FirebaseAuth.getInstance(); FirebaseFirestore db=FirebaseFirestore.getInstance();
  assertEquals("demo-benimax",db.getApp().getOptions().getProjectId());
  auth.useEmulator("127.0.0.1",18999); db.useEmulator("127.0.0.1",18666);
  auth.signOut(); Tasks.await(auth.signInAnonymously(),12,TimeUnit.SECONDS);
  String uid=auth.getUid();
  assertEquals("uidFase8A",uid);
  CollectionReference rutinas=db.collection("usuarios").document(uid).collection("rutinas");
  try(ActivityScenario<ExplorarRutinasActivity> e=ActivityScenario.launch(ExplorarRutinasActivity.class)){
    Thread.sleep(800);
    onView(withText("Full Body · 3 días")).perform(click());
    onView(withText("Día 1 · 5 ejercicios")).inRoot(isDialog()).perform(click());
    onView(withText("Añadir a mis rutinas")).inRoot(isDialog()).perform(click());
    Thread.sleep(500);
    onView(withId(R.id.etNombreRutina)).perform(replaceText("Prueba fase 9 copia final dos"),closeSoftKeyboard());
    InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{for(android.app.Activity x:androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)) if(x instanceof CrearRutinaActivity) assertTrue(x.findViewById(R.id.btnGuardarRutina).performClick());});
    Thread.sleep(1000);
  }
  QuerySnapshot q=Tasks.await(rutinas.whereEqualTo("nombre","Prueba fase 9 copia final dos").get(Source.SERVER),10,TimeUnit.SECONDS);
  assertFalse(q.isEmpty());
  Rutina r=Rutina.leer(uid,q.getDocuments().get(0).getId(),q.getDocuments().get(0).getData());
  assertEquals(5,r.pasos.size()); assertEquals(90,r.pasos.get(0).descanso);
  Intent i=new Intent(c,EntrenamientoActivity.class).putExtra(Rutina.EXTRA,r).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  BorradorEntreno b=new BorradorEntreno(c,uid);
  try(ActivityScenario<EntrenamientoActivity> a=ActivityScenario.launch(i)){
    Thread.sleep(700);
    a.onActivity(x->{ ((EditText)x.findViewById(R.id.etPeso)).setText("20"); ((EditText)x.findViewById(R.id.etReps)).setText("10"); ((EditText)x.findViewById(R.id.etRir)).setText("2"); x.findViewById(R.id.calentar).performClick(); x.findViewById(R.id.btnGuardarSerie).performClick(); });
    Thread.sleep(1200);
    assertEquals(1,b.leer().registradas()); assertEquals(0,b.leer().realizadas());
    a.onActivity(x->{x.findViewById(R.id.btnSaltar).performClick(); x.findViewById(R.id.notasEjercicio).performClick();});
    onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(replaceText("Nota de prueba"),closeSoftKeyboard());
    onView(withText("Guardar")).inRoot(isDialog()).perform(click());
    a.onActivity(x->x.findViewById(R.id.cambiarEjercicio).performClick());
    androidx.test.espresso.Espresso.onData(org.hamcrest.Matchers.equalTo("Sentadilla Goblet · Mancuerna")).inRoot(isDialog()).perform(click());
    Thread.sleep(1200); onView(withText("Solo esta sesión")).inRoot(isDialog()).perform(click());
    Thread.sleep(500);
    assertEquals("Sentadilla Goblet",b.leer().actual().nombre);
    assertEquals("Sentadilla Libre",b.leer().actual().series.get(0).ejercicioReal);
  }
  assertNull(new BorradorEntreno(c,"otro").leer());
  assertEquals("Nota de prueba",c.getSharedPreferences("perfil",0).getString(uid+"/nota/Sentadilla Libre", ""));
  assertFalse(c.getSharedPreferences("perfil",0).contains("otro/nota/Sentadilla Libre"));
  try(ActivityScenario<MiProgresoActivity> a=ActivityScenario.launch(MiProgresoActivity.class)){
    Thread.sleep(1000);a.onActivity(x->assertNotNull(x.findViewById(R.id.comparacionCentro)));
  }
 }
}



