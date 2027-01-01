package se.sisyphus.rpg;
import android.app.Activity;import android.os.Bundle;import android.widget.*;
public class HealthPrivacyActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b);ScrollView sc=new ScrollView(this);TextView t=new TextView(this);t.setPadding(32,32,32,32);t.setTextSize(17);t.setText("SISYPHUS – Health Connect och integritet\n\nAppen läser träningssessioner, distans och (om tillåtet) puls för löppass från Strava och Garmin Connect. Uppgifterna används för din personliga träningsöversikt och sparas lokalt på din telefon. Inga uppgifter skickas till någon server. SISYPHUS skriver inte till Health Connect. Du kan neka eller återkalla behörigheter i Health Connect och radera lokalt importerade pass i SISYPHUS. Exportera endast säkerhetskopior till platser som du själv litar på. FitNotes-data läses enbart från filer som du uttryckligen väljer eller placerar i vald synkmapp.");sc.addView(t);setContentView(sc);}
}
