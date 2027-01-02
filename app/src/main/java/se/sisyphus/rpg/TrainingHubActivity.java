package se.sisyphus.rpg;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.database.Cursor;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class TrainingHubActivity extends MainActivity {
    final List<FitNotesImport.SetRow> sets=new ArrayList<>();
    final Map<String,String> labels=new HashMap<>();
    final Map<String,Integer> rpes=new HashMap<>();
    final Map<String,RunAnalysis.Detail> details=new HashMap<>();
    final Map<String,JSONObject> fuelNotes=new HashMap<>();
    final Map<LocalDate,JSONObject> checkins=new TreeMap<>();
    final Map<String,JSONObject> stravaMeta=new HashMap<>();
    final LinkedHashSet<String> exerciseNames=new LinkedHashSet<>(Arrays.asList("Kettlebell swing","Goblet squat","Kettlebellrodd","Axelpress","Halo"));
    final List<FitNotesImport.SetRow> template=new ArrayList<>();
    final Map<String,Climb.Goal> strengthGoals=new LinkedHashMap<>(Climb.defaults());
    final Set<String> legacyGoals=new LinkedHashSet<>();
    double weeklyGoal=0, distanceGoal=60, aerobicGoal=6.0, speed5Goal=25, speed10Goal=50; int strengthWeekGoal=3;
    double[] aerobicTargets={6,6,6,6},speedDistances={1,2,3,5,10,15,21.0975,42.195},ultraWeights={25,25,20,15,10,5};
    int aerobicMin=125,aerobicMax=135; double speedPace=5,continuityGoal=1,durabilityHours=24,driftGoal=5,retainedPace=1,simulationGoal=6,carbGoal=90,giGoal=0;
    double[] readNumbers(JSONObject h,String key,double[] fallback,int size){JSONArray a=h.optJSONArray(key);if(a==null||a.length()==0||(size>0&&a.length()!=size))return fallback;double[] out=new double[a.length()];for(int i=0;i<out.length;i++){out[i]=a.optDouble(i,Double.NaN);if(!Double.isFinite(out[i])||out[i]<0)return fallback;}return out;}
    String journeyPeriod="All tid";
    StravaSync strava; String stravaStatus="Anslut Strava";
    String raceName="Backyard Ultra Vänge",raceDate="2027-05-30",syncFolder="",lastSync="Ingen import ännu";int workdays=5,tempoGoal=2,yardGoal=48;double longTarget=21;boolean syncBusy=false, healthBusy=false; HealthSync healthSync; String healthStatus="Health Connect inte synkat ännu";
    static final String[] TYPES={"Ej klassificerat","Pendling till jobbet – lugnt","Pendling hem – lugnt","Tempo/fartlek","Långpass","Backyard-simulering","Övrigt lugnt","Övrigt"};
    @Override public void onCreate(Bundle b){page="Översikt";super.onCreate(b);healthSync=new HealthSync(this);strava=new StravaSync(this);handleShare(getIntent());render();}
    @Override public void onResume(){super.onResume();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleShare(i);}
    @Override void render(){
        root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(14),dp(8),dp(14),dp(4));setContentView(root);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mountain=new ImageView(this);mountain.setImageResource(se.sisyphus.rpg.R.drawable.ic_sisyphus);header.addView(mountain,new LinearLayout.LayoutParams(dp(36),dp(36)));TextView title=txt("SISYPHUS",24,GOLD,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=txt("Inställningar",13,MUTED,true);settings.setPadding(dp(10),dp(10),dp(2),dp(10));settings.setOnClickListener(v->showSettings());header.addView(settings);root.addView(header);
        if(page.equals("Översikt")){
            Button sync=new Button(this);sync.setAllCaps(false);sync.setText(healthBusy||syncBusy||strava!=null&&strava.busy?"Synkar…":"Synka");sync.setTextSize(18);sync.setTextColor(BG);sync.setBackground(bg(GOLD,10));sync.setEnabled(!healthBusy&&!syncBusy&&(strava==null||!strava.busy));sync.setOnClickListener(v->syncAll());root.addView(sync,new LinearLayout.LayoutParams(-1,dp(48)));
            String status=stravaStatus;
            TextView syncText=txt(status,11,MUTED,false);syncText.setMaxLines(3);root.addView(syncText);
            Button workout=new Button(this);workout.setAllCaps(false);workout.setText("+ Registrera styrkepass");workout.setTextSize(15);workout.setTextColor(GOLD);workout.setBackground(bg(PANEL,10));workout.setOnClickListener(v->openWorkout(null));LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,dp(42));wp.setMargins(0,dp(5),0,dp(3));root.addView(workout,wp);

        }
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);body=vertical();sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        switch(page){case "Löpning"->running();case "Styrka"->strength();case "Ultra"->ultra();case "Logg"->journal();case "Data"->data();case "Utrustning"->equipment();case "Analys"->analysisPage();default->overview();}
        View divider=new View(this);divider.setBackgroundColor(0xff374044);root.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);
        String selected=page.equals("Ultra")||page.equals("Utrustning")?"Löpning":page.equals("Logg")||page.equals("Data")||page.equals("Analys")?"Översikt":page;
        for(String name:new String[]{"Översikt","Löpning","Styrka"}){
            TextView t=txt(name,15,name.equals(selected)?GOLD:MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(13),0,dp(13));if(name.equals(selected))t.setBackground(bg(PANEL,8));t.setOnClickListener(v->{page=name;render();});nav.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        }root.addView(nav);
    }
    void showSettings(){
        String[] options={"Strava – anslut konto","Datakällor och behörigheter","Veckoplan och tävlingsmål","Återhämtning – check-in","Kost, vikt och övrig logg","Utrustning","Styrkemål","Kapacitetsmål"};
        new AlertDialog.Builder(this).setTitle("Inställningar").setItems(options,(d,i)->{switch(i){case 0->stravaSettings();case 1-> {page="Data";render();}case 2->planDialog();case 3->checkinDialog();case 4->{page="Logg";render();}case 5->{page="Utrustning";render();}case 6->strengthGoalPicker();case 7->capacityGoals();}}).setNegativeButton("Stäng",null).show();
    }
    @Override public void onBackPressed(){if(!page.equals("Översikt")){page="Översikt";render();}else super.onBackPressed();}
    TrainingMetrics.Window window(LocalDate from,LocalDate to){return TrainingMetrics.window(events,sets,labels,rpes,from,to);}
    String duration(double min){long m=Math.round(min);return m/60+" h "+m%60+" min";}
    String signed(double x){return (x>=0?"+":"")+fmt(x);}
    void stravaSettings(){
        if(strava==null)return;
        if(strava.connected()){new AlertDialog.Builder(this).setTitle("Strava ansluten").setMessage("Synka hämtar dina egna löppass. Åtkomsten är endast läsning. Nycklar lagras krypterat på telefonen.").setPositiveButton("Synka",(d,w)->strava.sync()).setNeutralButton("Koppla från",(d,w)->new AlertDialog.Builder(this).setTitle("Koppla från Strava?").setMessage("Raderar lokala nycklar. Tidigare träningshistorik behålls. Du kan återkalla åtkomsten i Stravas inställningar.").setNegativeButton("Avbryt",null).setPositiveButton("Koppla från",(x,y)->strava.disconnect()).show()).setNegativeButton("Stäng",null).show();return;}
        LinearLayout l=vertical();l.setPadding(dp(18),0,dp(18),0);label(l,"Engångsinställning: skapa din personliga API-app hos Strava. Callback domain: localhost. Ange uppgifterna direkt här – dela dem inte i chatt eller GitHub.");
        button(l,"Öppna Stravas API-inställningar",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.strava.com/settings/api"))));
        EditText id=field(l,"Client ID","",true),secret=field(l,"Client Secret","",false);secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        label(l,"Efter godkännande i webbläsaren: gå tillbaka till SISYPHUS. Strava kan kräva abonnemang för att skapa en API-app.");
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Anslut Strava").setView(l).setNegativeButton("Avbryt",null).setPositiveButton("Anslut",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{String i=id.getText().toString().trim(),k=secret.getText().toString().trim();if(!i.matches("[0-9]+")||k.isEmpty()){toast("Ange båda uppgifterna.");return;}d.dismiss();strava.authorize(i,k);}));d.show();
    }
    void stravaDone(List<StravaSync.Run> imported,String message){
        int added=0,updated=0;for(var item:imported){Engine.Event e=item.event();Engine.Event match=null;
            for(Engine.Event old:events)if(SyncIdentity.sameSession(old,e)){match=old;break;}
            if(match==null){List<Engine.Event> candidates=new ArrayList<>();for(Engine.Event old:events)if(old.id().startsWith("shot:")&&ScreenshotParser.likelyDuplicate(old,e))candidates.add(old);if(candidates.size()==1)match=candidates.get(0);}
            if(match==null){events.add(e);added++;}
            else{String old=match.id();e=new Engine.Event(e.id(),e.day(),"run",e.km(),e.minutes(),e.hr()>0?e.hr():match.hr(),0,0,true,match.gear(),e.note());events.set(events.indexOf(match),e);
                if(!old.equals(e.id())){if(labels.containsKey(old))labels.put(e.id(),labels.remove(old));if(rpes.containsKey(old))rpes.put(e.id(),rpes.remove(old));if(fuelNotes.containsKey(old))fuelNotes.put(e.id(),fuelNotes.remove(old));if(details.containsKey(old))details.put(e.id(),details.remove(old));stravaMeta.remove(old);}updated++;
            }
            if(item.detail()!=null)details.put(e.id(),item.detail());
            try{JSONObject j=new JSONObject();j.put("moving",item.movingMinutes());j.put("title",item.title());if(Double.isFinite(item.elevation()))j.put("elevation",item.elevation());stravaMeta.put(e.id(),j);}catch(JSONException ignored){}
        }
        stravaStatus=message+(imported.isEmpty()?"":" · "+added+" nya");save();render();
    }
    double movingMinutes(Engine.Event e){JSONObject m=stravaMeta.get(e.id());double v=m==null?0:m.optDouble("moving",0);return v>0?v:e.minutes();}
    String dayWord(int n){return n==1?"dag":"dagar";}

    static final String[] CAP_NAMES={"Styrka","Aerob kapacitet","Snabbhet","Uthållighet","Durability","Ultraberedskap"};
    Map<String,Double> actualMoving(){Map<String,Double> m=new HashMap<>();for(var en:stravaMeta.entrySet()){double v=en.getValue().optDouble("moving",0);if(Double.isFinite(v)&&v>0)m.put(en.getKey(),v);}return m;}
    List<Capacity.Criterion> criteria(int i,LocalDate day){
        if(i==1){Map<String,Double> elevation=new HashMap<>();for(var en:stravaMeta.entrySet()){double v=en.getValue().optDouble("elevation",Double.NaN);if(Double.isFinite(v))elevation.put(en.getKey(),v);}return Capacity.aerobicCriteria(events,labels,actualMoving(),elevation,day,aerobicTargets,aerobicMin,aerobicMax);}
        if(i==2)return Capacity.speedCriteria(events,details,day,speedPace,speedDistances);
        if(i==3){var w=window(day.minusDays(27),day);var longw=window(day.minusDays(83),day);double continuity=0,target=Math.max(1,weeklyTarget());for(int j=0;j<4;j++){LocalDate end=day.minusDays(j*7);continuity+=Climb.clamp(window(end.minusDays(6),end).km()/target);}return Capacity.enduranceCriteria(w.km()/4,longw.longest(),target,distanceGoal,longw.runs(),continuity/4,continuityGoal);}
        if(i==4)return Capacity.durabilityCriteria(events,details,day,durabilityHours,driftGoal,retainedPace).rows();
        List<Capacity.Criterion> out=new ArrayList<>();for(var f:ultraFactors(day))out.add(new Capacity.Criterion(f.name(),f.fraction(),f.detail(),f.weight()));return out;
    }
    List<Capacity.Metric> baseCapacities(LocalDate day){
        double strength=Climb.totalStrength(sets,strengthGoals,day);int n=0;for(var en:strengthGoals.entrySet())if(Climb.strength(sets,en.getKey(),en.getValue(),day).latest()!=null)n++;
        return List.of(new Capacity.Metric(strength,n,n+"/"+strengthGoals.size()+" målövningar med data"),Capacity.aggregate(criteria(1,day),true),Capacity.aggregate(criteria(2,day),true),Capacity.aggregate(criteria(3,day),true),Capacity.durabilityCriteria(events,details,day,durabilityHours,driftGoal,retainedPace).metric());
    }
    List<Capacity.Metric> capacities(LocalDate day){
        var base=baseCapacities(day);var factors=ultraFactors(day,base);var out=new ArrayList<>(base);out.add(new Capacity.Metric(Capacity.knownScore(factors),(int)Math.round(100*Climb.coverage(factors)),"Underlag "+pct(Climb.coverage(factors))+" · minst 50 % vikt krävs · ej varvprognos"));return out;
    }
    void overview(){
        LocalDate now=LocalDate.now(),monday=now.with(DayOfWeek.MONDAY);
        LinearLayout goal=card(body);heading(goal,"THE MISSION");line(goal,raceName+" · "+yardGoal+" varv");label(goal,fmt(yardGoal*6.706)+" km"+(raceDate.isBlank()?"":" · "+Math.max(0,ChronoUnit.DAYS.between(now,LocalDate.parse(raceDate)))+" dagar kvar"));goal.setOnClickListener(v->planDialog());
        var values=capacities(now);var previous=capacities(now.minusDays(28));
        LinearLayout climb=card(body);heading(climb,"THE CLIMB");label(climb,"Tryck för detaljer eller förbättring · håll inne för analys");
        for(int i=0;i<CAP_NAMES.length;i++){final int index=i;var m=values.get(i);var old=previous.get(i);LinearLayout row=vertical();row.setPadding(0,dp(5),0,dp(5));LinearLayout title=new LinearLayout(this);title.setGravity(Gravity.CENTER_VERTICAL);title.addView(txt(CAP_NAMES[i],15,INK,true),new LinearLayout.LayoutParams(0,-2,1));if(Double.isFinite(m.value())&&Double.isFinite(old.value())){long delta=Math.round((m.value()-old.value())*100);TextView change=txt((delta>0?"+":"")+delta+"  ",13,delta>=0?GREEN:MUTED,false);title.addView(change);}title.addView(txt(Double.isFinite(m.value())?pct(m.value()):"—",19,GOLD,true));row.addView(title);if(Double.isFinite(m.value()))spark(row,"",m.value());else label(row,"Underlag saknas");climb.addView(row);row.setOnClickListener(v->capacityPopup(row,index,m,now));row.setOnLongClickListener(v->{capacityDetail(index,now);return true;});}
        label(climb,"Förändring mot för 28 dagar sedan · nuvarande mål");
        var factors=ultraFactors(now,values.subList(0,5));int weakest=Capacity.priority(factors);LinearLayout weak=card(body);heading(weak,"THE WEAKEST LINK");
        if(weakest<0)label(weak,"Ingen dokumenterad prioriterad brist.");else{var f=factors.get(weakest);line(weak,f.name()+" · "+pct(f.fraction()));label(weak,"Största viktade gap mot ultramålet · tryck för metod");weak.setOnClickListener(v->factorPopup(weak,f,now));}
        var w=window(monday,now);LinearLayout work=card(body);heading(work,"THE WORK · DENNA VECKA");LinearLayout r=new LinearLayout(this);metric(r,"LÖPNING",fmt(w.km())+" km","Mål "+fmt(weeklyTarget())+" km");metric(r,"STYRKA",w.strengthDays()+" / "+strengthWeekGoal,"träningsdagar");work.addView(r);line(work,"Tempo "+w.tempo()+"/"+tempoGoal+" · Långpass "+fmt(w.longest())+"/"+fmt(longTarget)+" km");
        label(work,"The mountain hasn't changed. You have.");
        button(body,"Analys, rekord och historik ›",()->{page="Analys";render();});
    }
    void analysisPage(){LocalDate now=LocalDate.now();button(body,"Tillbaka till översikt",()->{page="Översikt";render();});recordHighlight(body,now);journeyCard(body,now);volumeCharts(body,now);aerobicCard(body,now);strengthCard(body,now);climbCard(body,now);button(body,"Tävlingsstrategi och nutrition",()->{page="Ultra";render();});}
    String[] advice(int index,LocalDate now){
        switch(index){
            case 0:return new String[]{"Fortsätt ditt planerade kettlebellpass. Öka först repetitioner inom målintervallet eller vikten när nuvarande set är kontrollerade.","Progressiv belastning förbättrar neuromuskulär kapacitet och styrka. Jämför samma övning, utförande och vikt."};
            case 1:return new String[]{"Exempel inom ett planerat kvalitetspass: 4 × 4 min vid cirka 90–95 % av maxpuls, med 3 min aktiv vila. Behåll lugna pass lugna; ersätt inte återhämtning med intervaller.","Aeroba intervaller kan förbättra maximal syreupptagning. Mätaren här följer däremot tempo vid jämförbar puls, inte uppmätt VO₂max."};
            case 2:return new String[]{"Exempel på planerat fartpass: 5 × 3 min i kontrollerat hårt tempo, 2 min lugn jogg mellan. Följ dokumenterad 5 och 10 km-tid.","Intervaller kan förbättra aerob effekt och löpprestation. Anpassa farten till nuvarande kapacitet; exemplet är inte en extra ordination."};
            case 3:return new String[]{"Följ din planerade veckovolym och det långpassmål du själv valt. Öka först när tidigare belastning tolereras.","Upprepad aerob belastning förbättrar oxidativ kapacitet och uthållighet. Långpass och veckovolym är träningsmått, inte direkta kapacitetstest."};
            case 4:return new String[]{"Använd ett redan planerat långpass, exempelvis 90–120 min lugnt med jämn ansträngning. Registrera puls och GPS; jämför fart/puls i halvorna.","Det testar hur väl aerob prestation bibehålls under belastning. 24 h är referensen, inte ett krav på ett 24-timmarspass. Väder, terräng, vätska och pauser påverkar drift."};
            default:
                var factors=ultraFactors(now);int priority=Capacity.priority(factors);if(priority>=0)return factorAdvice(factors.get(priority).name(),now);return new String[]{"Dokumentera planerade backyardtester med varvtid, utrustning och nutrition.","Mer data behövs för en bedömning av förberedelsegraden."};
        }
    }
    void capacityPopup(View anchor,int i,Capacity.Metric m,LocalDate now){
        if(i==0){strengthInfo(now);return;}LinearLayout l=vertical();l.setPadding(dp(18),dp(14),dp(18),dp(14));l.setBackground(bg(PANEL,12));AlertDialog dialog=new AlertDialog.Builder(this).create();
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(txt(CAP_NAMES[i],19,INK,true),new LinearLayout.LayoutParams(0,-2,1));TextView close=txt("×",26,MUTED,true);close.setContentDescription("Stäng");close.setOnClickListener(v->dialog.dismiss());header.addView(close);l.addView(header);
        int completed=0;var rows=criteria(i,now);for(var x:rows){double f=x.fraction();if(f>=1)completed++;LinearLayout row=new LinearLayout(this);row.setPadding(0,dp(12),0,dp(4));row.addView(txt(x.name(),15,INK,true),new LinearLayout.LayoutParams(0,-2,1));row.addView(txt(strengthPct(f),15,f>=1?GREEN:INK,true));l.addView(row);strengthBar(l,Double.isFinite(f)?f:0,f>=1?GREEN:GOLD,8);label(l,x.detail()+(i==3||i==5?" · vikt "+fmt(x.weight())+" %":""));}
        label(l," ");line(l,"Totalt");l.addView(txt(strengthPct(m.value()),28,GOLD,true));if(Double.isFinite(m.value()))strengthBar(l,m.value(),m.value()>=1?GREEN:GOLD,12);label(l,completed+" / "+rows.size()+" uppnådda mål · "+m.detail());button(l,"Redigera mål",()->{dialog.dismiss();editCapacity(i);});
        ScrollView sc=new ScrollView(this);sc.addView(l);dialog.setView(sc);dialog.setCanceledOnTouchOutside(true);dialog.show();if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawable(bg(PANEL,12));dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(400)),-2);dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);dialog.getWindow().setDimAmount(.55f);}
    }
    void capacityDetail(int i,LocalDate now){capacityPopup(null,i,capacities(now).get(i),now);}
    void capacityGoals(){new AlertDialog.Builder(this).setTitle("Kapacitetsmål").setItems(CAP_NAMES,(d,i)->editCapacity(i)).setNegativeButton("Stäng",null).show();}
    double checked(EditText e,double min,double max){double x=num(e);if(!Double.isFinite(x)||x<min||x>max)throw new IllegalArgumentException();return x;}
    void editCapacity(int i){
        if(i==0){strengthGoalPicker();return;}LinearLayout l=vertical();l.setPadding(dp(16),dp(8),dp(16),dp(8));List<EditText> fields=new ArrayList<>();
        if(i==1){String[] names={"Kort","Medel","Lång","Ultra"};for(int j=0;j<4;j++)fields.add(field(l,names[j]+" · målfart min/km (decimal)",fmt(aerobicTargets[j]),true));fields.add(field(l,"Puls min",Integer.toString(aerobicMin),true));fields.add(field(l,"Puls max",Integer.toString(aerobicMax),true));}
        if(i==2){fields.add(field(l,"Målfart min/km (decimal, 5,5 = 5:30)",fmt(speedPace),true));StringJoiner sj=new StringJoiner("; ");for(double km:speedDistances)sj.add(Double.toString(km));fields.add(field(l,"Distanser i km (separera med semikolon)",sj.toString(),false));}
        if(i==3){fields.add(field(l,"Veckovolym km",fmt(weeklyTarget()),true));fields.add(field(l,"Långpassmål km",fmt(distanceGoal),true));fields.add(field(l,"Kontinuitetsmål %",fmt(continuityGoal*100),true));}
        if(i==4){fields.add(field(l,"Belastningstid timmar",fmt(durabilityHours),true));fields.add(field(l,"Maximal puls-/fartdrift %",fmt(driftGoal),true));fields.add(field(l,"Bibehållen fart %",fmt(retainedPace*100),true));}
        if(i==5){fields.add(field(l,"Backyard-simulering varv",fmt(simulationGoal),true));fields.add(field(l,"Kolhydrater g/h",fmt(carbGoal),true));fields.add(field(l,"Acceptabel magbesvärsnivå 0–10",fmt(giGoal),true));String[] names={"Durability","Uthållighet","Backyard-simulering","Nutrition","Aerob kapacitet","Styrka"};for(int j=0;j<6;j++)fields.add(field(l,names[j]+" vikt %",fmt(ultraWeights[j]),true));}
        ScrollView sc=new ScrollView(this);sc.addView(l);AlertDialog d=new AlertDialog.Builder(this).setTitle(CAP_NAMES[i]+" · mål").setView(sc).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{
        if(i==1){double[] a=new double[4];for(int j=0;j<4;j++)a[j]=checked(fields.get(j),2,20);int lo=(int)checked(fields.get(4),35,230),hi=(int)checked(fields.get(5),35,230);if(lo>hi)throw new IllegalArgumentException();aerobicTargets=a;aerobicGoal=a[0];aerobicMin=lo;aerobicMax=hi;}
        if(i==2){double pace=checked(fields.get(0),2,20);TreeSet<Double> ds=new TreeSet<>();for(String token:fields.get(1).getText().toString().split(";")){double km=Double.parseDouble(token.trim().replace(',','.'));if(!Double.isFinite(km)||km<.1||km>1000)throw new IllegalArgumentException();ds.add(km);}if(ds.isEmpty()||ds.size()>50)throw new IllegalArgumentException();speedPace=pace;speedDistances=ds.stream().mapToDouble(Double::doubleValue).toArray();}
        if(i==3){double a=checked(fields.get(0),1,1000),b=checked(fields.get(1),1,1000),c=checked(fields.get(2),1,100);weeklyGoal=a;distanceGoal=b;continuityGoal=c/100;}
        if(i==4){double a=checked(fields.get(0),1.5,168),b=checked(fields.get(1),0,50),c=checked(fields.get(2),1,100);durabilityHours=a;driftGoal=b;retainedPace=c/100;}
        if(i==5){double a=checked(fields.get(0),1,100),b=checked(fields.get(1),1,300),c=checked(fields.get(2),0,9);double[] w=new double[6];double sum=0;for(int j=0;j<6;j++){w[j]=checked(fields.get(j+3),0,100);sum+=w[j];}if(Math.abs(sum-100)>.001)throw new IllegalArgumentException();simulationGoal=a;carbGoal=b;giGoal=c;ultraWeights=w;}
        save();render();d.dismiss();capacityDetail(i,LocalDate.now());}catch(Exception ex){toast("Kontrollera målvärdena. Vikter ska summera till 100 %.");}}));d.show();
    }
    double weeklyTarget(){return weeklyGoal>0?weeklyGoal:TrainingMetrics.plannedKm(workdays,longTarget);}
    String pct(double f){return Math.round(100*Climb.clamp(f))+" %";}
    void rememberGoals(LocalDate now){
        for(var en:strengthGoals.entrySet()){var g=en.getValue();var st=Climb.strength(sets,en.getKey(),g,now);if(st.reached()!=null)legacyGoals.add(en.getKey()+" · "+fmt(g.kg())+" kg × "+g.reps()+" × "+g.sets()+" · "+st.reached());}
        for(Engine.Event e:events){if(e.day().isAfter(now))continue;if(e.kind().equals("race")&&e.amount()>=yardGoal)legacyGoals.add(yardGoal+" backyardvarv · "+e.day());if(e.kind().equals("run")&&e.km()>=distanceGoal)legacyGoals.add("Långpassmål "+fmt(distanceGoal)+" km");}
    }
    void strengthGoalPicker(){LinkedHashSet<String> names=new LinkedHashSet<>(exerciseNames);names.addAll(strengthGoals.keySet());for(var r:sets)names.add(r.exercise());ArrayList<String> a=new ArrayList<>(names);new AlertDialog.Builder(this).setTitle("Styrkemål").setItems(a.toArray(new String[0]),(d,i)->strengthGoalDialog(a.get(i))).setNegativeButton("Stäng",null).show();}
    void strengthGoalDialog(String name){
        var old=strengthGoals.getOrDefault(name,new Climb.Goal(20,5,4));LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);EditText kg=field(l,"Målvikt kg",fmt(old.kg()),true),rep=field(l,"Repetitioner per set",""+old.reps(),true),count=field(l,"Antal set",""+old.sets(),true);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(name+" · mål").setView(l).setNegativeButton("Avbryt",null).setNeutralButton("Utan mål",(x,y)->{rememberGoals(LocalDate.now());strengthGoals.remove(name);save();render();}).setPositiveButton("Spara",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{double k=num(kg),r=num(rep),n=num(count);if(k<=0||k>2000||r<1||r>1000||r!=Math.floor(r)||n<1||n>100||n!=Math.floor(n))throw new IllegalArgumentException();rememberGoals(LocalDate.now());strengthGoals.put(name,new Climb.Goal(k,(int)r,(int)n));save();render();d.dismiss();}catch(Exception ex){toast("Kontrollera målvärdena.");}}));d.show();
    }
    void progress(LinearLayout parent,String name,double f,String sub,Runnable tap){
        LinearLayout row=vertical();row.setPadding(0,dp(6),0,dp(8));parent.addView(row);line(row,name+" · "+(Double.isFinite(f)?pct(f):"Underlag saknas"));if(Double.isFinite(f))spark(row,"",Climb.clamp(f));label(row,sub+"  ›");row.setOnClickListener(v->tap.run());
    }
    List<Climb.Factor> ultraFactors(LocalDate now){return ultraFactors(now,baseCapacities(now));}
    List<Climb.Factor> ultraFactors(LocalDate now,List<Capacity.Metric> base){
        LocalDate from=now.minusDays(83);double sim=Double.NaN,fuel=Double.NaN;
        for(var e:runs()){
            if(e.day().isBefore(from)||e.day().isAfter(now))continue;
            JSONObject j=fuelNotes.get(e.id());if(j!=null){int yards=j.optInt("yards",0);if(yards>0){double v=Climb.clamp(yards/simulationGoal);sim=Double.isFinite(sim)?Math.max(sim,v):v;}if(e.minutes()>=90&&j.has("gi")&&j.optDouble("carbs",0)>0){double v=Climb.clamp(j.optDouble("carbs")/carbGoal)*Climb.clamp(1-Math.max(0,j.optInt("gi")-giGoal)/(10.0-giGoal));fuel=Double.isFinite(fuel)?Math.max(fuel,v):v;}}
        }
        return List.of(new Climb.Factor("Durability",ultraWeights[0],base.get(4).value(),base.get(4).detail()),new Climb.Factor("Uthållighet",ultraWeights[1],base.get(3).value(),base.get(3).detail()),new Climb.Factor("Backyard-simulering",ultraWeights[2],sim,"Upp till "+fmt(simulationGoal)+" dokumenterade testvarv"),new Climb.Factor("Nutrition",ultraWeights[3],fuel,"Dokumenterat intag och magtolerans · "+fmt(carbGoal)+" g/h referens"),new Climb.Factor("Aerob kapacitet",ultraWeights[4],base.get(1).value(),base.get(1).detail()),new Climb.Factor("Styrka",ultraWeights[5],base.get(0).value(),base.get(0).detail()));
    }
    String indexText(List<Climb.Factor> f){double v=Capacity.knownScore(f);return Double.isFinite(v)?pct(v):"Underlag saknas";}
    String[] factorAdvice(String name,LocalDate now){
        switch(name){case "Styrka":return advice(0,now);case "Aerob kapacitet":return advice(1,now);case "Uthållighet":return advice(3,now);case "Durability":return advice(4,now);case "Nutrition":return new String[]{"Testa planerat energiintag och vätska på ett redan planerat långpass. Öka gradvis mot tolererad nivå; dokumentera magbesvär.","Tillgänglig energi och magtolerans begränsar långvarig prestation."};default:return new String[]{"Simulera planerade backyardvarv med utrustning, varvtid, depå och energiintag. Dokumentera utfallet.","Tävlingsspecifika tester synliggör praktiska begränsningar och tolerans."};}
    }
    void factorPopup(View anchor,Climb.Factor f,LocalDate now){LinearLayout l=vertical();l.setPadding(dp(16),dp(12),dp(16),dp(12));l.setBackground(bg(PANEL,12));heading(l,f.name()+" · "+pct(f.fraction()));label(l,f.detail());String[] a=factorAdvice(f.name(),now);line(l,"HOW TO IMPROVE");line(l,a[0]);label(l,"VARFÖR?");label(l,a[1]);ScrollView sc=new ScrollView(this);sc.addView(l);PopupWindow p=new PopupWindow(sc,Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(360)),-2,true);p.setBackgroundDrawable(bg(PANEL,12));p.setOutsideTouchable(true);p.setElevation(dp(12));p.showAsDropDown(anchor,0,-anchor.getHeight(),Gravity.CENTER_HORIZONTAL);}
    void ultraInfo(LocalDate now){
        LinearLayout l=vertical();l.setPadding(dp(16),dp(8),dp(16),dp(8));var factors=ultraFactors(now);line(l,"Förberedelseindex "+indexText(factors)+" · underlag "+pct(Climb.coverage(factors)));
        for(var f:factors){line(l,f.name()+" ("+fmt(f.weight())+" %) · "+(Double.isFinite(f.fraction())?pct(f.fraction()):"Saknas"));label(l,f.detail());}
        label(l,"Indexet är forskningsinformerat, inte en validerad prognos för antal varv. Vikterna och referenserna är appens heuristik. Indexet är viktat över kända komponenter och visas först vid minst 50 % täckning. Saknade komponenter är inte noll. Durability mäter dokumenterad tid och fart/puls-drift mot 24 h, inte en validerad prognos. Inget krav på att träna mer eller nå 100 % före start.");
        ScrollView sc=new ScrollView(this);sc.addView(l);new AlertDialog.Builder(this).setTitle("Ultraberedskap · "+yardGoal+" varv").setView(sc).setNegativeButton("Stäng",null).setPositiveButton("Redigera mål",(d,i)->planDialog()).show();
    }
    void researchLink(LinearLayout l,String text,String url){button(l,text,()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))));}
    String strengthPct(double fraction){return Double.isFinite(fraction)?String.format(Locale.ROOT,"%.1f %%",100*fraction):"—";}
    void strengthBar(LinearLayout parent,double fraction,int color,int height){
        FrameLayout track=new FrameLayout(this);track.setBackground(bg(BG,5));parent.addView(track,new LinearLayout.LayoutParams(-1,dp(height)));
        View fill=new View(this);fill.setBackground(bg(color,5));track.addView(fill,new FrameLayout.LayoutParams(0,-1));
        track.post(()->{fill.getLayoutParams().width=(int)(track.getWidth()*Climb.clamp(fraction));fill.requestLayout();});
    }
    void strengthInfo(LocalDate now){
        LinearLayout l=vertical();l.setPadding(dp(18),dp(14),dp(18),dp(14));l.setBackground(bg(PANEL,12));
        AlertDialog dialog=new AlertDialog.Builder(this).create();
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(txt("Strength progression",19,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView close=txt("×",26,MUTED,true);close.setContentDescription("Stäng");close.setPadding(dp(12),0,dp(4),0);close.setOnClickListener(v->dialog.dismiss());header.addView(close);l.addView(header);
        int completed=0;for(var en:strengthGoals.entrySet()){
            var g=en.getValue();var st=Climb.strength(sets,en.getKey(),g,now);double f=st.current();if(f>=1)completed++;
            LinearLayout row=new LinearLayout(this);row.setPadding(0,dp(12),0,dp(4));row.addView(txt(en.getKey(),15,INK,true),new LinearLayout.LayoutParams(0,-2,1));row.addView(txt(strengthPct(f),15,f>=1?GREEN:INK,true));l.addView(row);
            strengthBar(l,f,f>=1?GREEN:GOLD,8);
            double dev=Climb.development(sets,en.getKey(),now,g.sets());label(l,"Mål "+fmt(g.kg())+" kg × "+g.reps()+" × "+g.sets()+" · utveckling "+(Double.isFinite(dev)?strengthPct(dev):"—"));
        }
        double total=Climb.totalStrength(sets,strengthGoals,now);label(l," ");line(l,"Total strength");l.addView(txt(strengthPct(total),28,GOLD,true));
        if(Double.isFinite(total))strengthBar(l,total,total>=1?GREEN:GOLD,12);
        label(l,strengthGoals.isEmpty()?"Inga aktiva styrkemål":completed+" / "+strengthGoals.size()+" uppnådda styrkemål");
        button(l,"Redigera mål",()->{dialog.dismiss();strengthGoalPicker();});
        ScrollView sc=new ScrollView(this);sc.addView(l);dialog.setView(sc);dialog.setCanceledOnTouchOutside(true);dialog.show();
        if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawable(bg(PANEL,12));dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(24),dp(400)),-2);dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);dialog.getWindow().setDimAmount(.55f);}
    }
    void climbCard(LinearLayout parent,LocalDate now){
        LinearLayout c=card(parent);heading(c,"THE CLIMB");label(c,"The mountain hasn't changed. You have.");
        double total=0,best=0;int logged=0;for(var en:strengthGoals.entrySet()){var x=Climb.strength(sets,en.getKey(),en.getValue(),now);total+=Climb.clamp(x.current());best+=Climb.clamp(x.best());if(x.latest()!=null)logged++;}
        int n=strengthGoals.size();progress(c,"Styrka",n>0?total/n:Double.NaN,n>0?"Historiskt bästa per övning "+pct(best/n)+" · "+logged+"/"+n+" övningar med data":"Inga aktiva styrkemål",()->strengthInfo(now));
        var factors=ultraFactors(now);progress(c,"Ultraberedskap",Capacity.knownScore(factors),"Mot "+yardGoal+" varv · underlag "+pct(Climb.coverage(factors))+" · ej resultatprognos",()->capacityDetail(5,now));
        double longest=runs().stream().mapToDouble(Engine.Event::km).max().orElse(0);progress(c,"Långpassmål",longest/distanceGoal,fmt(longest)+" / "+fmt(distanceGoal)+" km · historiskt rekord",()->planDialog());
        int yards=events.stream().filter(e->e.kind().equals("race")).mapToInt(e->(int)e.amount()).max().orElse(0);progress(c,"THE SUMMIT · Backyard",yards/(double)yardGoal,yards+" / "+yardGoal+" registrerade tävlingsvarv",()->{page="Ultra";render();});
        button(c,"Mål och beräkningar",()->new AlertDialog.Builder(this).setTitle("THE SUMMIT").setItems(new String[]{"Styrkemål","Löpmål","Ultramodell"},(d,i)->{if(i==0)strengthGoalPicker();else if(i==1)planDialog();else ultraInfo(now);}).setNegativeButton("Stäng",null).show());
    }
    void journeyCard(LinearLayout parent,LocalDate now){
        LinearLayout c=card(parent);heading(c,"THE LEGACY");label(c,"Dina registrerade prestationer · aldrig reducerade av vila");
        Spinner sp=new Spinner(this);String[] periods={"All tid","Detta år","Denna månad","Senaste 28 dagar"};sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,periods));sp.setSelection(Math.max(0,Arrays.asList(periods).indexOf(journeyPeriod)));c.addView(sp);LinearLayout panel=vertical();c.addView(panel);
        Runnable display=()->{panel.removeAllViews();LocalDate start=journeyPeriod.equals("Detta år")?now.withDayOfYear(1):journeyPeriod.equals("Denna månad")?now.withDayOfMonth(1):journeyPeriod.equals("Senaste 28 dagar")?now.minusDays(27):LocalDate.of(1900,1,1);var w=window(start,now);long reps=0;for(var r:sets)if(!r.day().isBefore(start)&&!r.day().isAfter(now)&&r.reps()>0)reps+=r.reps();LinearLayout metrics=new LinearLayout(this);metric(metrics,"LÖPNING",fmt(w.km())+" km",duration(w.minutes())+" · "+w.runs()+" pass");metric(metrics,"STYRKA",w.strengthDays()+" dagar",reps+" reps");panel.addView(metrics);line(panel,"Längsta pass "+fmt(w.longest())+" km");TreeMap<LocalDate,Double> weeks=new TreeMap<>();for(var e:runs())if(!e.day().isBefore(start)&&!e.day().isAfter(now))weeks.merge(e.day().with(DayOfWeek.MONDAY),e.km(),Double::sum);label(panel,"Högsta veckovolym i urvalet "+fmt(weeks.values().stream().mapToDouble(x->x).max().orElse(0))+" km");button(panel,"Personliga rekord ›",()->recordDialog(start,now));};display.run();
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int pos,long id){journeyPeriod=periods[pos];display.run();}public void onNothingSelected(AdapterView<?> a){}});
        rememberGoals(now);if(!legacyGoals.isEmpty())button(c,"Uppnådda mål · "+legacyGoals.size(),()->new AlertDialog.Builder(this).setTitle("THE LEGACY").setItems(legacyGoals.toArray(new String[0]),null).setPositiveButton("Stäng",null).show());
        double max=runs().stream().mapToDouble(Engine.Event::km).max().orElse(0);var next=TrainingMetrics.nextDistance(max);if(max<distanceGoal){double target=Math.min(distanceGoal,next.isPresent()?next.getAsInt():distanceGoal);progress(c,"Nästa milstolpe",max/target,fmt(max)+" / "+fmt(target)+" km",()->{page="Ultra";render();});}
        LinearLayout d=card(parent);heading(d,"THE JOURNEY · 28 DAGAR");var a=window(now.minusDays(27),now);var b=window(now.minusDays(55),now.minusDays(28));line(d,"Löpning "+fmt(a.km())+" km · "+signed(a.km()-b.km())+" km mot föregående period");label(d,"Styrka "+a.strengthDays()+" dagar · "+(a.strengthDays()-b.strengthDays()>=0?"+":"")+(a.strengthDays()-b.strengthDays())+" dagar");
        aerobicReport(d,now);
        int better=0,compared=0;for(var en:strengthGoals.entrySet()){var g=en.getValue();double x=0,y=0;Map<LocalDate,List<FitNotesImport.SetRow>> byDay=new HashMap<>();for(var r:sets)if(r.exercise().equalsIgnoreCase(en.getKey())&&!r.day().isBefore(now.minusDays(55))&&!r.day().isAfter(now))byDay.computeIfAbsent(r.day(),k->new ArrayList<>()).add(r);boolean recent=false,prior=false;for(var e:byDay.entrySet()){double z=Climb.session(e.getValue(),g);if(e.getKey().isBefore(now.minusDays(27))){y=Math.max(y,z);prior=true;}else{x=Math.max(x,z);recent=true;}}if(recent&&prior){compared++;if(x>y+.0001)better++;}}
        if(compared>0)label(d,"Förbättrad målprestation i "+better+" av "+compared+" jämförbara övningar.");else label(d,"Styrkejämförelse: mer historik behövs.");
        if(b.km()>0&&a.km()>b.km())label(d,"THE SYSTEM · The climb continues. Du har sprungit "+fmt(a.km()-b.km())+" km längre än föregående period.");else if(better>0)label(d,"THE SYSTEM · You are no longer who you were. "+better+" övningar har förbättrats.");
    }


    String recordTime(double minutes){long sec=Math.round(minutes*60);return sec>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,(sec/60)%60,sec%60):String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);}
    void recordHighlight(LinearLayout parent,LocalDate now){
        var records=LegacyRecords.summarize(events,sets,details,LocalDate.of(1900,1,1),now);
        ArrayList<String> recent=new ArrayList<>();LocalDate cutoff=now.minusDays(6);
        if(records.longest()!=null&&!records.longest().day().isBefore(cutoff))recent.add("Längsta löppass · "+fmt(records.longest().value())+" km");
        if(records.week()!=null&&!records.week().day().plusDays(6).isBefore(cutoff))recent.add("Högsta veckovolym · "+fmt(records.week().value())+" km"+(records.week().day().equals(now.with(DayOfWeek.MONDAY))?" hittills denna vecka":""));
        if(records.fiveKm()!=null&&!records.fiveKm().day().isBefore(cutoff))recent.add("5 km · "+recordTime(records.fiveKm().value())+" (GPS-underlag)");
        if(records.backyard()!=null&&!records.backyard().day().isBefore(cutoff))recent.add("Backyard · "+(int)records.backyard().value()+" varv");
        for(var r:records.strength())if(!r.day().isBefore(cutoff))recent.add(r.exercise()+" · "+fmt(r.kg())+" kg × "+r.reps());
        if(recent.isEmpty())return;
        LinearLayout c=card(parent);heading(c,"THE SYSTEM · REKORD");label(c,"The mountain hasn't changed. You have.");label(c,"Rekord med datum inom senaste 7 dagarna (registrerad historik).");int count=0;for(String x:recent){line(c,x);if(++count==3)break;}button(c,"Alla personliga rekord ›",()->recordDialog(LocalDate.of(1900,1,1),now));
    }
    void recordRow(LinearLayout parent,LegacyRecords.Record r,String name,String value){
        line(parent,name+" · "+value);if(r!=null)label(parent,r.day()+" · "+r.source());
        if(r!=null&&!r.eventId().isEmpty())for(Engine.Event e:events)if(e.id().equals(r.eventId())&&e.kind().equals("run")){button(parent,"Visa pass ›",()->runDialog(e));break;}
    }
    void recordDialog(LocalDate from,LocalDate now){
        var records=LegacyRecords.summarize(events,sets,details,from,now);LinearLayout l=vertical();l.setPadding(dp(16),dp(8),dp(16),dp(10));
        label(l,(from.getYear()==1900?"All registrerad historik":from+" – "+now)+". Rekord räknas om vid korrigering av data, aldrig av träningsuppehåll.");
        heading(l,"LÖPNING");
        var longest=records.longest();recordRow(l,longest,"Längsta löppass",longest==null?"Underlag saknas":fmt(longest.value())+" km");
        var week=records.week();recordRow(l,week,"Högsta veckovolym",week==null?"Underlag saknas":fmt(week.value())+" km");if(week!=null)label(l,"Vecka "+week.day()+" – "+week.day().plusDays(6)+". Dagar utanför valt urval räknas inte.");
        var five=records.fiveKm();recordRow(l,five,"Bästa dokumenterade 5 km",five==null?"Underlag saknas":recordTime(five.value()));
        label(l,"5 km använder helt GPS-pass på 5,00–5,05 km eller fem hela kilometersplitar med tidstäckning. Ingen extrapolering från medeltempo och ingen garanti att snabbaste rullande 5 km hittas.");
        var yards=records.backyard();recordRow(l,yards,"Backyardrekord",yards==null?"Inget registrerat tävlingsresultat":(int)yards.value()+" varv · "+fmt(yards.value()*6.706)+" km");
        heading(l,"STYRKA");
        if(records.strength().isEmpty())label(l,"Inga registrerade styrkeset i urvalet.");
        for(var r:records.strength()){line(l,r.exercise()+" · "+fmt(r.kg())+" kg × "+r.reps());label(l,"Tyngsta set · "+r.day());button(l,"Rekord vid varje vikt ›",()->weightRecords(r.exercise(),from,now));}
        heading(l,"UPPNÅDDA MÅL");if(legacyGoals.isEmpty())label(l,"Inga uppnådda mål arkiverade ännu.");else for(String g:legacyGoals)label(l,g);
        ScrollView sc=new ScrollView(this);sc.addView(l);new AlertDialog.Builder(this).setTitle("THE LEGACY · Personliga rekord").setView(sc).setPositiveButton("Stäng",null).show();
    }
    void weightRecords(String exercise,LocalDate from,LocalDate to){
        LinearLayout l=vertical();l.setPadding(dp(16),dp(8),dp(16),dp(8));label(l,"Flest repetitioner i ett set vid respektive vikt.");for(var r:LegacyRecords.atEachWeight(sets,exercise,from,to)){line(l,fmt(r.kg())+" kg × "+r.reps());label(l,r.day().toString());}
        ScrollView sc=new ScrollView(this);sc.addView(l);new AlertDialog.Builder(this).setTitle(exercise+" · rekord").setView(sc).setPositiveButton("Stäng",null).show();
    }
    void aerobicReport(LinearLayout parent,LocalDate now){
        Map<String,Double> moving=new HashMap<>();for(var en:stravaMeta.entrySet()){double m=en.getValue().optDouble("moving",0);if(Double.isFinite(m)&&m>0)moving.put(en.getKey(),m);}
        for(int i=0;i<2;i++){double km=i==0?4.4:5.7;var change=LegacyRecords.paceChange(events,labels,moving,now,km,TYPES[i+1]);if(change==null){label(parent,fmt(km)+" km · aerob jämförelse: minst tre jämförbara Stravapass per period behövs.");continue;}
            long sec=Math.round(change.seconds());label(parent,fmt(km)+" km vid 125–135 bpm: "+(sec==0?"oförändrat":Math.abs(sec)+" s/km "+(sec<0?"snabbare":"långsammare"))+" · "+change.recent()+"/"+change.previous()+" pass"+(change.distanceOnly()?" · distansurval":" · märkt pendling"));
        }
    }

    String shortDate(LocalDate d){return d.getDayOfMonth()+"/"+d.getMonthValue();}
    void chart(LinearLayout parent,List<PerformanceTrends.Sample> samples,LocalDate first,LocalDate last,boolean bars,boolean zero,int color,java.util.function.DoubleFunction<String> format,int height){
        TrendChart chart=new TrendChart(this,samples,first,last,bars,zero,color,format);chart.onSample=x->{String info=shortDate(x.day())+" · "+format.apply(x.value())+"\nExakt värde: "+fmt(x.value())+"\nUnderlag: "+x.count();if(bars){LocalDate to=x.day().plusDays(6);if(to.isAfter(LocalDate.now()))to=LocalDate.now();var w=window(x.day(),to);info=x.day()+" – "+to+"\nLöpning: "+fmt(w.km())+" km · "+duration(w.minutes())+" · "+w.runs()+" pass\nStyrka: "+w.strengthDays()+" dagar · "+strengthSetCount(x.day(),to)+" set";}new AlertDialog.Builder(this).setTitle("Grafdata").setMessage(info).setPositiveButton("Stäng",null).show();};parent.addView(chart,new LinearLayout.LayoutParams(-1,dp(height)));
    }
    void volumeCharts(LinearLayout parent,LocalDate now){
        LocalDate end=now.with(DayOfWeek.MONDAY),first=end.minusWeeks(11);
        List<PerformanceTrends.Sample> km=new ArrayList<>(),strength=new ArrayList<>();
        for(int i=0;i<12;i++){LocalDate d=first.plusWeeks(i);LocalDate to=d.plusDays(6).isAfter(now)?now:d.plusDays(6);var w=window(d,to);km.add(new PerformanceTrends.Sample(d,w.km(),w.runs()));strength.add(new PerformanceTrends.Sample(d,w.strengthDays(),strengthSetCount(d,to)));}
        LinearLayout c=card(parent);heading(c,"LÖPVOLYM · 12 VECKOR");chart(c,km,first,end,true,true,GREEN,v->String.format(Locale.ROOT,"%.0f",v)+" km",118);label(c,"Pågående vecka är ofullständig.");
        LinearLayout b=card(parent);heading(b,"STYRKEVOLYM · 12 VECKOR");chart(b,strength,first,end,true,true,GOLD,v->String.format(Locale.ROOT,"%.1f",v),105);label(b,"Träningsdagar per vecka. Noll kan betyda saknad historik.");
    }
    void aerobicCard(LinearLayout parent,LocalDate now){
        LinearLayout c=card(parent);heading(c,"AEROB PRESTATIONSUTVECKLING");label(c,"Tempo vid 125–135 bpm · 12 veckor");
        Map<String,Double> moving=new HashMap<>();for(Engine.Event e:events)if(e.kind().equals("run"))moving.put(e.id(),movingMinutes(e));
        LocalDate first=now.with(DayOfWeek.MONDAY).minusWeeks(11),end=now.with(DayOfWeek.MONDAY);
        for(int i=0;i<2;i++){
            double km=i==0?4.4:5.7;String name=i==0?TYPES[1]:TYPES[2];
            var trend=PerformanceTrends.aerobic(events,labels,moving,now,km,name);var values=trend.samples();
            line(c,fmt(km)+" km · "+(trend.distanceOnly()?"distansurval":name));
            if(values.isEmpty()){label(c,"Inga jämförbara pass med puls.");continue;}
            var latest=values.get(values.size()-1);line(c,pace(latest.value(),1)+" · "+trend.runs()+" pass totalt");
            if(values.size()>=2){double delta=(latest.value()-values.get(0).value())*60;label(c,"Första → senaste veckomedian: "+(delta>0?"+":"")+Math.round(delta)+" s/km");}
            else label(c,"En veckomedian ännu – för lite underlag för trend.");
            chart(c,values,first,end,false,false,GREEN,v->pace(v,1).replace("/km",""),112);
            if(trend.distanceOnly())label(c,"Distansbaserat urval, inte bekräftad pendelrutt.");
        }
        label(c,"Lägre tempo i min/km är snabbare. Väder, terräng, pauser och puls påverkar jämförelsen.");
    }
    String chosenExercise="Kettlebell swing";
    void strengthCard(LinearLayout parent,LocalDate now){
        LinearLayout c=card(parent);heading(c,"STYRKEPROGRESSION");LinkedHashSet<String> options=new LinkedHashSet<>();options.addAll(exerciseNames);for(var row:sets)if(row.reps()>0)options.add(row.exercise());
        ArrayList<String> names=new ArrayList<>(options);if(!names.contains(chosenExercise))chosenExercise=names.get(0);
        Spinner select=new Spinner(this);select.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));select.setSelection(names.indexOf(chosenExercise));c.addView(select);
        LinearLayout panel=vertical();c.addView(panel);Runnable display=()->{panel.removeAllViews();LocalDate first=now.minusDays(83);var trend=PerformanceTrends.strength(sets,chosenExercise,first,now);var weights=trend.weight();var reps=trend.reps();
            if(weights.isEmpty()){label(panel,"Inga set registrerade för övningen de senaste 12 veckorna.");return;}
            var latest=weights.get(weights.size()-1);line(panel,"Högsta vikt per träningsdag · "+fmt(latest.value())+" kg");chart(panel,weights,first,now,false,true,GOLD,v->fmt(v),108);
            line(panel,"Flest reps i ett set vid "+fmt(trend.referenceKg())+" kg");
            if(reps.size()>=2){var r=reps.get(reps.size()-1);label(panel,"Senast "+Math.round(r.value())+" reps · "+(Math.round(r.value()-reps.get(0).value())>0?"+":"")+Math.round(r.value()-reps.get(0).value())+" sedan första jämförbara passet");}
            else label(panel,"Ett jämförbart pass ännu.");
            chart(panel,reps,first,now,false,true,GREEN,v->String.format(Locale.ROOT,"%.1f",v),108);
            label(panel,"Jämför samma övning, vikt och utförande. Ingen uppskattad maxstyrka.");
        };display.run();
        select.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){String name=names.get(pos);if(!name.equals(chosenExercise)){chosenExercise=name;display.run();}}public void onNothingSelected(android.widget.AdapterView<?> a){}});
    }
    int strengthSetCount(LocalDate from,LocalDate to){int n=0;for(FitNotesImport.SetRow row:sets)if(row.reps()>0&&!row.day().isBefore(from)&&!row.day().isAfter(to))n++;return n;}
    void metric(LinearLayout parent,String name,String value,String foot){LinearLayout item=vertical();item.setPadding(0,dp(4),dp(8),dp(5));item.addView(txt(name,11,MUTED,true));item.addView(txt(value,26,GOLD,true));item.addView(txt(foot,12,INK,false));parent.addView(item,new LinearLayout.LayoutParams(0,-2,1));}
    void showRecovery(LinearLayout c,LocalDate now){
        JSONObject today=checkins.get(now);
        if(today!=null){line(c,"Idag: "+fmt(today.optDouble("sleep",0))+" h sömn · energi "+today.optInt("energy")+"/5 · bentrötthet "+today.optInt("legs")+"/10");if(today.optInt("pulse")>0)label(c,"Vilopuls "+today.optInt("pulse")+" bpm");}
        else label(c,"Ingen check-in idag.");
        double total=0,base=0,ps=0,pb=0;int n=0,b=0,np=0,nb=0;
        for(var en:checkins.entrySet()){long days=ChronoUnit.DAYS.between(en.getKey(),now);if(days<0||days>27)continue;JSONObject x=en.getValue();double sl=x.optDouble("sleep",0);int p=x.optInt("pulse",0);if(days<=6){if(sl>0){total+=sl;n++;}if(p>0){ps+=p;np++;}}else{if(sl>0){base+=sl;b++;}if(p>0){pb+=p;nb++;}}}
        if(n>0)line(c,"Sömn senaste 7 dagar: "+fmt(total/n)+" h ("+n+" loggade dagar)"+(b>=3?" · tidigare "+fmt(base/b)+" h":""));
        if(np>0)line(c,"Vilopuls senaste 7 dagar: "+fmt(ps/np)+" bpm"+(nb>=3?" · tidigare "+fmt(pb/nb)+" bpm":""));
        label(c,"Jämför din egen trend med känsla och prestation. Inga påhittade readiness-poäng. Saknade dagar räknas inte som noll.");
    }
    void checkinDialog(){
        LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);LocalDate now=LocalDate.now();JSONObject old=checkins.get(now);
        EditText day=field(l,"Datum ÅÅÅÅ-MM-DD",now.toString(),false),sleep=field(l,"Sömn timmar",old==null?"":String.valueOf(old.optDouble("sleep",0)),true),energy=field(l,"Energi 1–5",old==null?"":String.valueOf(old.optInt("energy")),true),legs=field(l,"Bentrötthet 0–10",old==null?"":String.valueOf(old.optInt("legs")),true),pulse=field(l,"Vilopuls (valfri)",old==null||old.optInt("pulse")==0?"":String.valueOf(old.optInt("pulse")),true),note=field(l,"Anteckning (valfri)",old==null?"":old.optString("note"),false);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Återhämtning").setView(l).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{LocalDate date=LocalDate.parse(day.getText().toString().trim());double s=num(sleep),e=num(energy),g=num(legs),p=num(pulse);if(date.isAfter(now)||s<=0||s>24||e<1||e>5||e!=Math.floor(e)||g>10||g!=Math.floor(g)||legs.getText().toString().trim().isEmpty()||p!=Math.floor(p)||p>220||p>0&&p<25)throw new IllegalArgumentException();JSONObject j=new JSONObject();j.put("sleep",s);j.put("energy",(int)e);j.put("legs",(int)g);j.put("pulse",(int)p);j.put("note",note.getText().toString());checkins.put(date,j);save();render();d.dismiss();}catch(Exception ex){toast("Kontrollera sömn, energi, bentrötthet och puls.");}}));d.show();
    }
    void spark(LinearLayout l,String text,double frac){if(!text.isEmpty()){TextView v=txt(text,12,INK,false);l.addView(v);}FrameLayout f=new FrameLayout(this);f.setBackground(bg(BG,4));l.addView(f,new LinearLayout.LayoutParams(-1,dp(6)));View fill=new View(this);fill.setBackground(bg(GREEN,4));f.addView(fill,new FrameLayout.LayoutParams(0,-1));f.post(()->{fill.getLayoutParams().width=(int)(f.getWidth()*Math.max(0,Math.min(1,frac)));fill.requestLayout();});}
    List<Engine.Event> runs(){ArrayList<Engine.Event> a=new ArrayList<>();for(Engine.Event e:events)if(e.kind().equals("run"))a.add(e);a.sort(Comparator.comparing(Engine.Event::day).reversed().thenComparing(Engine.Event::id));return a;}
    String type(Engine.Event e){return labels.getOrDefault(e.id(),TYPES[0]);}
    void running(){
        
        LocalDate today=LocalDate.now();TrainingMetrics.Window w=window(today.with(DayOfWeek.MONDAY),today);LinearLayout summary=card(body);heading(summary,"LÖPNING DENNA VECKA");summary.addView(txt(fmt(w.km())+" km",32,GOLD,true));line(summary,w.runs()+" pass · "+duration(w.minutes())+" · Längsta "+fmt(w.longest())+" km");button(summary,"Ultra · långpass och tävlingsmål",()->{page="Ultra";render();});aerobicCard(body,today);
        LinearLayout c=card(body);heading(c,"AEROB EFFEKTIVITET");label(c,"Fart vid liknande puls på samma pendlingssträcka. Ingen VO₂max- eller tröskelskattning från medelpuls.");
        for(String t:new String[]{TYPES[1],TYPES[2]}){line(c,t);List<Engine.Event> rr=new ArrayList<>();for(Engine.Event e:runs())if(type(e).equals(t)&&e.hr()>=100&&e.hr()<=200)rr.add(e);if(rr.isEmpty()){label(c,"Inga jämförbara märkta pass med puls.");continue;}Engine.Event newest=rr.get(0);line(c,"Senaste: "+pace(movingMinutes(newest),newest.km())+" · "+Math.round(newest.hr())+" bpm");List<Engine.Event> same=rr.stream().filter(e->Math.abs(e.hr()-newest.hr())<=5&&Math.abs(e.km()-newest.km())<=.3).limit(6).collect(java.util.stream.Collectors.toList());if(same.size()>=2){for(Engine.Event e:same)label(c,e.day()+" · "+pace(movingMinutes(e),e.km())+" · "+Math.round(e.hr())+" bpm");label(c,"Jämför endast liknande underlag, väder och ansträngning.");}}
        LinearLayout d=card(body);heading(d,"DURABILITY");label(d,"Första/andra halvan av GPX-pass över 90 min med tillräcklig puls- och GPS-täckning. Positiv procent = lägre fart per pulsslag. Detta är inte laboratoriemätt löpekonomi.");int count=0;for(Engine.Event e:runs()){RunAnalysis.Detail x=details.get(e.id());if(e.minutes()>=90&&x!=null&&Double.isFinite(x.decoupling())){line(d,e.day()+" · "+fmt(e.km())+" km · "+signed(x.decoupling())+" %");label(d,pace(x.firstPace(),1)+" → "+pace(x.secondPace(),1)+" · "+Math.round(x.firstHr())+" → "+Math.round(x.secondHr())+" bpm");if(++count==5)break;}}if(count==0)label(d,"Underlag saknas. Importera GPX med pulspunkter från ett längre pass.");
        
        int countRuns=0;for(Engine.Event e:runs()){LinearLayout p=card(body);heading(p,e.day()+" · "+fmt(e.km())+" km");line(p,pace(movingMinutes(e),e.km())+" · "+duration(movingMinutes(e))+(e.hr()>0?" · "+Math.round(e.hr())+" bpm":""));if(e.id().startsWith("strava|")){JSONObject meta=stravaMeta.get(e.id());if(meta!=null){label(p,meta.optString("title")+" · Total tid "+duration(e.minutes()));if(meta.has("elevation"))label(p,Math.round(meta.optDouble("elevation"))+" höjdmeter");}button(p,"View on Strava",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.strava.com/activities/"+e.id().split("\\|")[1]))));}label(p,type(e)+" · "+(e.id().startsWith("strava|")?"Strava":SyncIdentity.health(e)?e.note():e.sensor()?"GPS-fil":e.id().startsWith("shot:")?e.note():"Manuellt")+(rpes.containsKey(e.id())?" · RPE "+rpes.get(e.id()):""));RunAnalysis.Detail detail=details.get(e.id());if(detail!=null)label(p,detail.splits().size()+" delsträckor · GPS-tid "+duration(detail.sampledMinutes()));button(p,"Passdetaljer / märk pass",()->runDialog(e));if(++countRuns>=60){label(body,"Visar 60 senaste pass. All importerad historik ingår i beräkningarna.");break;}}
    }
    void runDialog(Engine.Event e){
        LinearLayout l=vertical();l.setPadding(dp(16),dp(6),dp(16),dp(6));Spinner sp=new Spinner(this);sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,TYPES));int selected=Arrays.asList(TYPES).indexOf(type(e));sp.setSelection(Math.max(0,selected));l.addView(sp);
        EditText r=field(l,"RPE 1–10, lämna tomt om okänt",rpes.containsKey(e.id())?""+rpes.get(e.id()):"",true);
        line(l,"Tid: "+duration(e.minutes())+" · "+fmt(e.km())+" km");
        RunAnalysis.Detail d=details.get(e.id());if(d!=null){if(Double.isFinite(d.decoupling()))line(l,"Fart/puls-drift "+signed(d.decoupling())+" % (terräng och pauser påverkar)");if(Double.isFinite(d.ascent()))label(l,"Rå GPS-höjdökning "+Math.round(d.ascent())+" m (kan vara brusig)");int i=0;for(RunAnalysis.Split s:d.splits()){label(l,"Km "+(++i)+" · "+pace(s.minutes(),s.km())+(s.hr()>0?" · "+Math.round(s.hr())+" bpm":""));if(i==150){label(l,"Fler delsträckor finns i säkerhetskopian.");break;}}}
        ScrollView scroll=new ScrollView(this);scroll.addView(l);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Passdetaljer").setView(scroll).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(x->{try{double val=num(r);if(val!=Math.floor(val)||val>10)throw new IllegalArgumentException();labels.put(e.id(),TYPES[sp.getSelectedItemPosition()]);if(val==0)rpes.remove(e.id());else rpes.put(e.id(),(int)val);save();render();dialog.dismiss();}catch(Exception ex){toast("RPE ska vara 1–10 eller tomt.");}}));dialog.show();
    }
    void strength(){
        LocalDate today=LocalDate.now(),week=today.with(DayOfWeek.MONDAY);TrainingMetrics.Window w=window(week,today);
        LinearLayout c=card(body);heading(c,"STYRKA DENNA VECKA");c.addView(txt(w.strengthDays()+" träningsdagar",28,GOLD,true));line(c,strengthSetCount(week,today)+" set");button(c,"Registrera pass",()->openWorkout(null));button(c,"Redigera styrkemål",()->strengthGoalPicker());strengthCard(body,today);
        LinearLayout history=card(body);heading(history,"SENASTE PASS");TreeSet<LocalDate> days=new TreeSet<>(Comparator.reverseOrder());for(var row:sets)if(row.reps()>0)days.add(row.day());int shown=0;for(LocalDate day:days){List<FitNotesImport.SetRow> rows=sets.stream().filter(x->x.day().equals(day)&&x.reps()>0).collect(java.util.stream.Collectors.toList());line(history,day+" · "+rows.size()+" set");LinkedHashMap<String,List<String>> groups=new LinkedHashMap<>();for(var row:rows)groups.computeIfAbsent(row.exercise(),k->new ArrayList<>()).add(fmt(row.kg())+"×"+row.reps());for(var x:groups.entrySet())label(history,x.getKey()+" · "+String.join(" / ",x.getValue()));button(history,"Redigera "+day,()->openWorkout(day));if(++shown==5)break;}
        if(days.isEmpty())label(history,"Inga registrerade styrkepass ännu.");
        LinearLayout library=card(body);heading(library,"ÖVNINGAR");for(var r:sets)if(r.reps()>0)exerciseNames.add(r.exercise());
        for(String name:exerciseNames){line(library,name);button(library,"Mål för "+name,()->strengthGoalDialog(name));List<FitNotesImport.SetRow> rows=sets.stream().filter(r->r.exercise().equals(name)&&r.reps()>0).collect(java.util.stream.Collectors.toList());if(!rows.isEmpty()){LocalDate last=rows.stream().map(FitNotesImport.SetRow::day).max(LocalDate::compareTo).orElse(today);double best=rows.stream().mapToDouble(FitNotesImport.SetRow::kg).max().orElse(0);label(library,"Senast "+last+" · högsta vikt "+fmt(best)+" kg");button(library,"Historik",()->exerciseHistory(name));}}
        button(library,"+ Ny övning",()->addExerciseName(()->{save();render();}));
    }
    void exerciseHistory(String name){LinearLayout l=vertical();l.setPadding(dp(16),dp(8),dp(16),dp(8));TreeMap<LocalDate,List<FitNotesImport.SetRow>> byDay=new TreeMap<>(Comparator.reverseOrder());for(var r:sets)if(r.exercise().equals(name)&&r.reps()>0)byDay.computeIfAbsent(r.day(),k->new ArrayList<>()).add(r);for(var en:byDay.entrySet()){heading(l,en.getKey().toString());for(var row:en.getValue())line(l,fmt(row.kg())+" kg × "+row.reps());}ScrollView sc=new ScrollView(this);sc.addView(l);new AlertDialog.Builder(this).setTitle(name).setView(sc).setPositiveButton("Stäng",null).show();}
    void addExerciseName(Runnable done){LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);EditText n=field(l,"Övningens namn","",false);new AlertDialog.Builder(this).setTitle("Ny övning").setView(l).setNegativeButton("Avbryt",null).setPositiveButton("Lägg till",(d,i)->{String name=n.getText().toString().trim();if(!name.isEmpty()&&name.length()<=100){exerciseNames.remove(name);exerciseNames.add(name);done.run();}}).show();}
    static class Draft {String name;double kg;int reps;Draft(String n,double k,int r){name=n;kg=k;reps=r;}}
    final class DraftRow {Draft draft;EditText kg,reps;DraftRow(Draft d,EditText k,EditText r){draft=d;kg=k;reps=r;}}
    void openWorkout(LocalDate editDay){
        LocalDate today=LocalDate.now();ArrayList<Draft> draft=new ArrayList<>();
        if(editDay!=null){for(var r:sets)if(r.day().equals(editDay)&&r.reps()>0)draft.add(new Draft(r.exercise(),r.kg(),r.reps()));}
        else {
            LocalDate last=sets.stream().filter(r->r.reps()>0).map(FitNotesImport.SetRow::day).max(LocalDate::compareTo).orElse(null);
            List<FitNotesImport.SetRow> source=last==null?template:sets.stream().filter(r->r.day().equals(last)&&r.reps()>0).collect(java.util.stream.Collectors.toList());
            for(var r:source)draft.add(new Draft(r.exercise(),r.kg(),r.reps()));
            if(draft.isEmpty())for(String name:new String[]{"Kettlebell swing","Axelpress","Goblet squat","Kettlebellrodd"})for(int i=0;i<4;i++)draft.add(new Draft(name,name.equals("Kettlebell swing")?12:8,name.equals("Kettlebell swing")||name.equals("Kettlebellrodd")?10:5));
        }
        LinearLayout l=vertical();l.setPadding(dp(12),0,dp(12),dp(8));EditText date=field(l,"Datum ÅÅÅÅ-MM-DD",(editDay==null?today:editDay).toString(),false);
        if(editDay!=null)date.setEnabled(false);else label(l,"Förifyllt från senaste passet, eller din startmall. Ändra det du faktiskt gjort.");
        LinearLayout rows=vertical();l.addView(rows);List<DraftRow> bindings=new ArrayList<>();
        Runnable capture=()->{for(var b:bindings){b.draft.kg=num(b.kg);double reps=num(b.reps);if(reps!=Math.floor(reps)||reps>10000||b.draft.kg>2000)throw new IllegalArgumentException("Ogiltigt set");b.draft.reps=(int)reps;}};
        Runnable[] draw=new Runnable[1];draw[0]=()->{rows.removeAllViews();bindings.clear();LinkedHashMap<String,List<Draft>> grouped=new LinkedHashMap<>();for(Draft d:draft)grouped.computeIfAbsent(d.name,k->new ArrayList<>()).add(d);
            for(var en:grouped.entrySet()){LinearLayout box=card(rows);heading(box,en.getKey());int count=0;for(Draft d:en.getValue()){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.addView(txt(""+(++count),13,MUTED,true),new LinearLayout.LayoutParams(dp(23),-2));
                EditText kg=new EditText(this);kg.setSingleLine(true);kg.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);kg.setText(Double.toString(d.kg));kg.setHint("kg");kg.setTextColor(INK);row.addView(kg,new LinearLayout.LayoutParams(0,-2,1));
                row.addView(txt("kg ×",12,MUTED,false));EditText reps=new EditText(this);reps.setSingleLine(true);reps.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);reps.setText(Integer.toString(d.reps));reps.setTextColor(INK);reps.setHint("reps");row.addView(reps,new LinearLayout.LayoutParams(0,-2,1));row.addView(txt("reps",12,MUTED,false));
                TextView remove=txt("−",23,GOLD,true);remove.setPadding(dp(12),dp(5),dp(8),dp(5));remove.setOnClickListener(v->{try{capture.run();draft.remove(d);draw[0].run();}catch(Exception ex){toast("Kontrollera värdena.");}});row.addView(remove);box.addView(row);bindings.add(new DraftRow(d,kg,reps));
            }button(box,"+ Set",()->{try{capture.run();Draft last=en.getValue().get(en.getValue().size()-1);draft.add(new Draft(last.name,last.kg,last.reps));draw[0].run();}catch(Exception ex){toast("Kontrollera värdena.");}});}
        };draw[0].run();
        button(l,"+ Lägg till övning",()->{try{capture.run();for(var r:sets)if(r.reps()>0)exerciseNames.add(r.exercise());ArrayList<String> names=new ArrayList<>(exerciseNames);names.add("+ Ny övning");new AlertDialog.Builder(this).setTitle("Välj övning").setItems(names.toArray(new String[0]),(d,i)->{if(i==names.size()-1){addExerciseName(()->{String name=new ArrayList<>(exerciseNames).get(exerciseNames.size()-1);draft.add(new Draft(name,0,1));save();draw[0].run();});}else{String name=names.get(i);FitNotesImport.SetRow last=null;for(var r:sets)if(r.exercise().equals(name)&&r.reps()>0&&(last==null||!r.day().isBefore(last.day())))last=r;draft.add(new Draft(name,last==null?0:last.kg(),last==null?1:last.reps()));draw[0].run();}}).setNegativeButton("Avbryt",null).show();}catch(Exception ex){toast("Kontrollera värdena.");}});
        ScrollView sc=new ScrollView(this);sc.addView(l);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(editDay==null?"Styrkepass":"Redigera pass").setView(sc).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();
        dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(x->{try{capture.run();LocalDate day=LocalDate.parse(date.getText().toString().trim());if(day.isAfter(today)||draft.isEmpty()&&editDay==null)throw new IllegalArgumentException("Kontrollera datum och set");ArrayList<FitNotesImport.SetRow> saved=new ArrayList<>();for(Draft d:draft){if(d.reps<=0)throw new IllegalArgumentException("Reps måste vara minst 1. Ta bort ej genomförda set med −.");saved.add(new FitNotesImport.SetRow(day,d.name,"",d.kg,d.reps,0,"","","SISYPHUS styrkelogg"));}
            Runnable apply=()->{if(editDay!=null)sets.removeIf(r->r.day().equals(editDay)&&r.reps()>0);sets.addAll(saved);template.clear();template.addAll(saved);for(var r:saved)exerciseNames.add(r.exercise());save();dialog.dismiss();page="Styrka";render();toast("Styrkepass sparat");};
            if(editDay==null&&sets.stream().anyMatch(r->r.day().equals(day)&&r.reps()>0))new AlertDialog.Builder(this).setTitle("Styrka finns redan detta datum").setMessage("Vill du lägga till ett separat pass? För att ändra dagens pass, välj Redigera i historiken.").setNegativeButton("Avbryt",null).setPositiveButton("Lägg till",(q,z)->apply.run()).show();else if(editDay!=null&&saved.isEmpty())new AlertDialog.Builder(this).setTitle("Radera dagens styrkeset?").setNegativeButton("Avbryt",null).setPositiveButton("Radera",(q,z)->apply.run()).show();else apply.run();
        }catch(Exception ex){toast("Kontrollera fälten: "+ex.getMessage());}}));dialog.show();
    }
    void ultra(){
        LinearLayout c=card(body);heading(c,raceName);if(!raceDate.isBlank()){long days=ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(raceDate));line(c,days>=0?days+" dagar till tävling": "Tävlingsdatum har passerat");}line(c,yardGoal+" varv · "+fmt(yardGoal*6.706)+" km");label(c,"Tävlingsmål är inte en prognos för nuvarande kapacitet.");button(c,"Tävlingsmål och veckoplan",()->planDialog());
        LinearLayout p=card(body);heading(p,"LÅNGPASS MOT "+fmt(distanceGoal)+" KM");double longest=runs().stream().mapToDouble(Engine.Event::km).max().orElse(0);line(p,"Längsta registrerade pass: "+fmt(longest)+" km");for(int d:TrainingMetrics.DISTANCES)line(p,(longest+.01>=d?"✓  ":"○  ")+d+" km");label(p,"Milstolpar utan tidskrav. Upprepa nivåer efter återhämtning. Inget krav på 60 km före loppet.");
        LinearLayout n=card(body);heading(n,"BACKYARD-SIMULERING");line(n,"42 min/varv = 6:16/km · 18 min återhämtning");line(n,"52 min/varv = 7:45/km · 8 min återhämtning");label(n,"Jämför verkliga pass med respektive strategi; ingen automatisk rekommendation av den snabbaste.");button(n,"Registrera depå- / nutritionsprov",()->fuelDialog());for(Engine.Event e:runs()){JSONObject j=fuelNotes.get(e.id());if(j!=null){line(n,e.day()+" · "+fmt(e.km())+" km · "+j.optInt("yards")+" varv");label(n,fmt(j.optDouble("carbs",0))+" g KH/h · "+fmt(j.optDouble("fluid",0))+" ml/h · GI "+j.optInt("gi")+"/10");label(n,j.optString("note"));}}
        button(n,"Registrera tävlingsresultat",()->entry("race"));for(Engine.Event e:events)if(e.kind().equals("race"))line(n,e.day()+" · "+(int)e.amount()+" varv");
    }
    void fuelDialog(){
        List<Engine.Event> rr=runs();if(rr.isEmpty()){toast("Importera ett löppass först.");return;}LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);Spinner sp=new Spinner(this);List<String> names=rr.stream().map(e->e.day()+" · "+fmt(e.km())+" km").collect(java.util.stream.Collectors.toList());sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));l.addView(sp);
        EditText yards=field(l,"Antal varv (0 om ej backyard)","",true),carbs=field(l,"Faktiskt KH-intag g/h","",true),fluid=field(l,"Faktiskt vätskeintag ml/h","",true),gi=field(l,"Magbesvär 0–10","",true),note=field(l,"Anteckning: väder, salt, depå, känsla","",false);AlertDialog d=new AlertDialog.Builder(this).setTitle("Nutritionstest").setView(l).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{double y=num(yards),g=num(gi);if(y!=Math.floor(y)||g!=Math.floor(g)||g>10||carbs.getText().toString().isBlank()||fluid.getText().toString().isBlank()||gi.getText().toString().isBlank())throw new IllegalArgumentException();JSONObject j=new JSONObject();j.put("yards",(int)y);j.put("carbs",num(carbs));j.put("fluid",num(fluid));j.put("gi",(int)g);j.put("note",note.getText().toString());fuelNotes.put(rr.get(sp.getSelectedItemPosition()).id(),j);save();render();d.dismiss();}catch(Exception ex){toast("Kontrollera fälten.");}}));d.show();
    }
    void planDialog(){
        rememberGoals(LocalDate.now());
        LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);EditText wd=field(l,"Arbetsdagar denna vecka",String.valueOf(workdays),true),tempo=field(l,"Planerade tempopass",String.valueOf(tempoGoal),true),longrun=field(l,"Planerat långpass km",String.valueOf(longTarget),true),name=field(l,"Tävling",raceName,false),date=field(l,"Tävlingsdatum ÅÅÅÅ-MM-DD",raceDate,false),yards=field(l,"Mål antal backyard-varv",String.valueOf(yardGoal),true),weekly=field(l,"Veckovolymmål km (0 = beräknad plan)",String.valueOf(weeklyGoal),true),distance=field(l,"Slutligt långpassmål km",String.valueOf(distanceGoal),true);ScrollView sc=new ScrollView(this);sc.addView(l);AlertDialog d=new AlertDialog.Builder(this).setTitle("Din plan").setView(sc).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{double w=num(wd),t=num(tempo),k=num(longrun),y=num(yards);String dt=date.getText().toString().trim();if(!dt.isEmpty())LocalDate.parse(dt);if(w!=Math.floor(w)||w>7||t!=Math.floor(t)||t>14||k>1000||y!=Math.floor(y)||y<1||y>10000)throw new IllegalArgumentException();double wk=num(weekly),dist=num(distance);if(wk>1000||dist<=0||dist>1000)throw new IllegalArgumentException();weeklyGoal=wk;distanceGoal=dist;workdays=(int)w;tempoGoal=(int)t;longTarget=k;yardGoal=(int)y;raceName=name.getText().toString().trim();raceDate=dt;save();render();d.dismiss();}catch(Exception ex){toast("Kontrollera fälten.");}}));d.show();
    }
    void journal(){LinearLayout c=card(body);heading(c,"KOMPLETTERANDE LOGG");button(c,"Vikt",()->entry("weight"));button(c,"Kost",()->entry("food"));button(c,"Planerad vila / anteckning",()->entry("rest"));button(c,"Utrustning",()->{page="Utrustning";render();});label(c,"Kost och vikt är frivilliga. Ingen bonus för viktminskning eller att äta mer.");ArrayList<Engine.Event> a=new ArrayList<>(events);a.sort(Comparator.comparing(Engine.Event::day).reversed());for(Engine.Event e:a){if(e.kind().equals("run"))continue;LinearLayout p=card(body);heading(p,e.day()+" · "+e.kind());line(p,switch(e.kind()){case "weight"->fmt(e.amount())+" kg";case "food"->fmt(e.amount())+" g protein · "+fmt(e.km())+" kcal";case "strength"->fmt(e.amount())+" reps × "+fmt(e.load())+" kg";case "race"->(int)e.amount()+" varv";case "fuel"->fmt(e.amount())+" g kolhydrat";default->e.note();});if(!e.note().isEmpty())label(p,e.note());}}
    @Override void data(){LinearLayout c=card(body);heading(c,"DATAKÄLLOR");line(c,runs().size()+" löppass · "+sets.size()+" FitNotes-rader");label(c,"Strava: exportera GPX eller TCX. FitNotes: Settings → Backup/Export → Spreadsheet Export (Workout). Dela filen till SISYPHUS eller lägg exporterna i en vald mapp.");line(c,healthStatus);button(c,"Synka",()->syncAll());button(c,"Health Connect – behörigheter",()->healthSync.settings());button(c,"Synka via Health Connect",()->{if(!healthBusy&&!syncBusy&&!strava.busy){healthBusy=true;healthSync.sync(true);}});button(c,"Importera skärmbild (alternativ)",()->chooseScreenshot());button(c,"Radera Health Connect-importer",()->new AlertDialog.Builder(this).setTitle("Radera lokalt importerade Health Connect-pass?").setMessage("GPX/TCX och FitNotes behålls. Koppla bort läsbehörigheten om du inte vill importera på nytt.").setNegativeButton("Avbryt",null).setPositiveButton("Radera",(d,w)->{events.removeIf(SyncIdentity::health);healthStatus="Health Connect-importer raderade";save();render();}).show());button(c,"Öppna FitNotes",()->openFitNotes());button(c,"Importera GPX, TCX eller CSV",()->pickMany());button(c,"Välj synkmapp",()->chooseFolder());if(!syncFolder.isEmpty()){button(c,"Synka mappen nu",()->scanFolder());button(c,"Koppla bort synkmapp",()->{syncFolder="";save();render();});}line(c,lastSync);label(c,"Synka läser Strava/Garmin Connect via Health Connect och den valda exportmappen. FitNotes måste fortfarande exportera CSV till mappen; appens privata databas är inte åtkomlig. FitNotes senaste CSV används per datum.");button(c,"Exportera säkerhetskopia",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"sisyphus-training-backup.json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,11);});button(c,"Återställ säkerhetskopia",()->pick(12,"application/json"));label(c,"Data sparas i appens privata lokala fil. Råa GPS-koordinater lagras inte, endast sammanfattningar och delsträckor. Originalfilerna finns kvar i din mapp.");}
    @Override protected void onDestroy(){if(healthSync!=null)healthSync.close();if(strava!=null)strava.close();super.onDestroy();}
    void openFitNotes(){try{Intent i=getPackageManager().getLaunchIntentForPackage("com.github.jamesgay.fitnotes");if(i==null)throw new IllegalStateException();startActivity(i);}catch(Exception e){toast("FitNotes Android hittades inte.");}}
    void syncAll(){if(healthBusy||syncBusy||strava.busy){toast("Synk pågår");return;}if(strava.connected())strava.sync();else stravaSettings();}
    void healthComplete(List<Engine.Event> imported,String message){
        if(isFinishing()||isDestroyed())return;int added=0,merged=0;
        for(Engine.Event e:imported){
            Engine.Event match=events.stream().filter(x->SyncIdentity.sameSession(x,e)).findFirst().orElse(null);
            if(match==null){events.add(e);added++;continue;}
            if(SyncIdentity.health(match)&&((e.note().startsWith("Garmin")&&!match.note().startsWith("Garmin"))||e.note().equals(match.note())||e.hr()>0&&match.hr()<=0)){
                Engine.Event update=new Engine.Event(match.id(),e.day(),"run",e.km(),e.minutes(),e.hr()>0?e.hr():match.hr(),0,0,true,match.gear(),e.note());events.set(events.indexOf(match),update);
            }merged++;
        }
        healthBusy=false;healthStatus=message+" · "+added+" nya · "+merged+" matchade befintliga";save();render();
        if(!syncFolder.isEmpty()&&!syncBusy)scanFolder();
    }
    void chooseScreenshot(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,22);
    }
    void scanScreenshot(Uri uri){
        if(syncBusy||healthBusy){toast("Synk/import pågår.");return;}
        try{
            com.google.mlkit.vision.common.InputImage image=com.google.mlkit.vision.common.InputImage.fromFilePath(this,uri);
            com.google.mlkit.vision.text.TextRecognizer recognizer=com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
            syncBusy=true;toast("Läser skärmbilden lokalt…");render();
            recognizer.process(image).addOnSuccessListener(this,result->{syncBusy=false;render();if(result.getText().isBlank()){toast("Ingen läsbar text. Välj en tydligare skärmbild.");return;}String raw=result.getText();
                // Use reading order by blocks first. For strength tables, horizontal line grouping can recover split columns.
                List<com.google.mlkit.vision.text.Text.Line> lines=new ArrayList<>();for(var b:result.getTextBlocks())lines.addAll(b.getLines());
                lines.sort(Comparator.comparingInt(x->x.getBoundingBox()==null?Integer.MAX_VALUE:x.getBoundingBox().centerY()));
                StringBuilder byRow=new StringBuilder();ArrayList<com.google.mlkit.vision.text.Text.Line> row=new ArrayList<>();int cy=Integer.MIN_VALUE, height=0;
                for(var line:lines){android.graphics.Rect rect=line.getBoundingBox();if(rect==null)continue;int y=rect.centerY();if(!row.isEmpty()&&Math.abs(y-cy)>Math.max(4,Math.min(height,rect.height())/2)){appendOcrRow(byRow,row);row.clear();}if(row.isEmpty()){cy=y;height=rect.height();}row.add(line);}appendOcrRow(byRow,row);
                chooseScanType(raw,byRow.toString());
            }).addOnFailureListener(this,e->{syncBusy=false;render();toast("Bildtolkning misslyckades: "+e.getMessage());}).addOnCompleteListener(t->recognizer.close());
        }catch(Exception e){syncBusy=false;render();toast("Kunde inte läsa bilden: "+e.getMessage());}
    }
    void appendOcrRow(StringBuilder out,List<com.google.mlkit.vision.text.Text.Line> lines){if(lines.isEmpty())return;lines.sort(Comparator.comparingInt(x->x.getBoundingBox().left));for(var l:lines)out.append(l.getText()).append(" ");out.append('\n');}
    void chooseScanType(String raw,String rows){
        var run=ScreenshotParser.run(raw);var alternate=ScreenshotParser.run(rows);var a=ScreenshotParser.strength(raw);var b=ScreenshotParser.strength(rows);
        var best=b.lifts().size()>a.lifts().size()?b:a;
        var r=new ScreenshotParser.Run(run.date().isEmpty()?alternate.date():run.date(),run.km().isEmpty()?alternate.km():run.km(),run.duration().isEmpty()?alternate.duration():run.duration(),run.hr().isEmpty()?alternate.hr():run.hr(),run.pace().isEmpty()?alternate.pace():run.pace(),run.duration().isEmpty()?alternate.timeType():run.timeType());
        new AlertDialog.Builder(this).setTitle("Vad visar bilden?").setItems(new String[]{"Löpning (Strava / Garmin)","Styrka (FitNotes)"},(d,i)->{if(i==0)reviewRun(r,raw);else reviewStrength(best,raw);}).setNegativeButton("Avbryt",null).show();
    }
    void rawPreview(LinearLayout l,String raw){button(l,"Visa avläst originaltext",()->{ScrollView sc=new ScrollView(this);TextView t=txt(raw,14,INK,false);t.setTextIsSelectable(true);t.setPadding(dp(16),dp(10),dp(16),dp(10));sc.addView(t);new AlertDialog.Builder(this).setTitle("Avläst text").setView(sc).setPositiveButton("Stäng",null).show();});}
    void reviewRun(ScreenshotParser.Run r,String raw){
        LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);label(l,"Kontrollera siffrorna mot bilden. Tomma fält betyder att appen inte kunde tolka värdet.");
        EditText day=field(l,"Datum ÅÅÅÅ-MM-DD",r.date(),false),km=field(l,"Distans km",r.km(),true),time=field(l,"Tid HH:MM:SS eller MM:SS",r.duration(),false),hr=field(l,"Medelpuls, valfri",r.hr(),true);
        if(!r.pace().isEmpty())label(l,"Avläst tempo: "+r.pace()+"/km (jämför med tid och distans)");
        Spinner basis=new Spinner(this);String[] types={"Tid i rörelse","Total tid","Okänd tidstyp"};basis.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,types));basis.setSelection(r.timeType().equals("Tid i rörelse")?0:r.timeType().equals("Total tid")?1:2);l.addView(basis);rawPreview(l,raw);ScrollView sc=new ScrollView(this);sc.addView(l);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Kontrollera löppass").setView(sc).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{
            LocalDate date=LocalDate.parse(day.getText().toString().trim());double k=num(km),m=ScreenshotParser.seconds(time.getText().toString())/60,h=num(hr);
            if(date.isAfter(LocalDate.now())||k<=0||k>1000||m<=0||m>30000||k/m>1||h>240||(h>0&&h<30)||h!=Math.floor(h))throw new IllegalArgumentException("Kontrollera datum, distans, tid och puls.");
            Engine.Event e=new Engine.Event("shot:"+UUID.randomUUID(),date,"run",k,m,h,0,0,false,"","Skärmbild · "+types[basis.getSelectedItemPosition()]);d.dismiss();confirmRun(e);
        }catch(Exception ex){toast("Kontrollera fälten: "+ex.getMessage());}}));d.show();
    }
    void confirmRun(Engine.Event e){
        List<Engine.Event> matches=events.stream().filter(x->ScreenshotParser.likelyDuplicate(x,e)).collect(java.util.stream.Collectors.toList());
        if(matches.isEmpty()){add(e);toast("Löppasset sparat.");return;}
        String[] choices=new String[matches.size()+1];for(int i=0;i<matches.size();i++){Engine.Event x=matches.get(i);choices[i]="Komplettera "+fmt(x.km())+" km · "+duration(x.minutes())+(x.hr()>0?" · "+Math.round(x.hr())+" bpm":"")+" · "+(x.sensor()?"synkat/GPS":"manuellt");}choices[matches.size()]="Spara som ett separat pass";
        new AlertDialog.Builder(this).setTitle("Liknande pass finns redan").setItems(choices,(d,i)->{if(i==matches.size())add(e);else{Engine.Event x=matches.get(i);events.set(events.indexOf(x),new Engine.Event(x.id(),x.day(),x.kind(),x.km(),x.minutes(),x.hr()>0?x.hr():e.hr(),x.amount(),x.load(),x.sensor(),x.gear(),x.note()));save();render();toast("Befintligt pass kompletterat utan dubblett.");}}).setNegativeButton("Avbryt",null).show();
    }
    void reviewStrength(ScreenshotParser.Strength r,String raw){
        LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);label(l,"En rad per set: övning; kg; reps. Kontrollera alla set mot bilden. 0 kg fungerar för kroppsvikt.");
        EditText day=field(l,"Datum ÅÅÅÅ-MM-DD",r.date(),false);EditText text=new EditText(this);text.setTextColor(INK);text.setHintTextColor(MUTED);text.setTextSize(15);text.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);text.setMinLines(4);text.setMaxLines(12);text.setGravity(Gravity.TOP);text.setHint("Övning; kg; reps");text.setText(ScreenshotParser.rows(r.lifts()));l.addView(text,new LinearLayout.LayoutParams(-1,-2));rawPreview(l,raw);
        CheckBox append=new CheckBox(this);append.setText("Lägg till som separata set även om likadana redan finns");append.setTextColor(INK);l.addView(append);label(l,"Normalt läggs bara saknade set till. CSV-import från FitNotes kan senare ersätta dagen.");
        ScrollView sc=new ScrollView(this);sc.addView(l);AlertDialog d=new AlertDialog.Builder(this).setTitle("Kontrollera styrkepass").setView(sc).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{LocalDate date=LocalDate.parse(day.getText().toString().trim());if(date.isAfter(LocalDate.now()))throw new IllegalArgumentException("Datum i framtiden");List<ScreenshotParser.Lift> lifts=ScreenshotParser.editedRows(text.getText().toString());
            List<FitNotesImport.SetRow> added=ScreenshotParser.missingSets(append.isChecked()?Collections.emptyList():sets,date,lifts);sets.addAll(added);save();render();d.dismiss();toast(added.size()+" set sparade · "+(lifts.size()-added.size())+" matchade tidigare set.");
        }catch(Exception e){toast("Kontrollera fälten: "+e.getMessage());}}));d.show();
    }
    void pickMany(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,20);}
    void chooseFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,21);}
    void handleShare(Intent i){if(i==null)return;List<Uri> uris=new ArrayList<>();if(Intent.ACTION_SEND.equals(i.getAction())){Uri u=i.getParcelableExtra(Intent.EXTRA_STREAM);if(u!=null)uris.add(u);}else if(Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())){ArrayList<Uri> v=i.getParcelableArrayListExtra(Intent.EXTRA_STREAM);if(v!=null)uris.addAll(v);}if(!uris.isEmpty()){i.setAction(Intent.ACTION_MAIN);if(i.getType()!=null&&i.getType().startsWith("image/")){if(uris.size()!=1)toast("Dela en skärmbild i taget.");else scanScreenshot(uris.get(0));}else importUris(uris,false);}}
    @Override protected void onActivityResult(int request,int status,Intent data){if(request==22){if(status==RESULT_OK&&data!=null&&data.getData()!=null)scanScreenshot(data.getData());return;}if(request!=20&&request!=21){super.onActivityResult(request,status,data);return;}if(status!=RESULT_OK||data==null)return;if(request==21){try{Uri u=data.getData();getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);syncFolder=u.toString();save();scanFolder();}catch(Exception ex){toast("Mappen kunde inte anslutas.");}return;}List<Uri> list=new ArrayList<>();if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)list.add(data.getClipData().getItemAt(i).getUri());else if(data.getData()!=null)list.add(data.getData());importUris(list,false);}
    void scanFolder(){if(syncBusy||syncFolder.isEmpty())return;try{Uri tree=Uri.parse(syncFolder);String root=DocumentsContract.getTreeDocumentId(tree);Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,root);List<Uri> uris=new ArrayList<>();Uri newest=null;long newestTime=-1;String newestName="";try(Cursor c=getContentResolver().query(children,new String[]{"document_id","_display_name","last_modified"},null,null,null)){if(c==null)throw new IOException("Mapp ej tillgänglig");while(c.moveToNext()){String name=c.getString(1).toLowerCase(Locale.ROOT);Uri u=DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0));if(name.endsWith(".gpx")||name.endsWith(".tcx"))uris.add(u);else if(name.endsWith(".csv")){long time=c.isNull(2)?0:c.getLong(2);if(time>newestTime||time==newestTime&&name.compareTo(newestName)>0){newestTime=time;newestName=name;newest=u;}}}}if(newest!=null)uris.add(newest);if(uris.isEmpty()){lastSync="Inga GPX/TCX/CSV-filer i vald mapp";save();render();return;}importUris(uris,true);}catch(Exception e){lastSync="Synkmapp ej tillgänglig: "+e.getMessage();save();render();}}
    record Imported(Engine.Event event,RunAnalysis.Detail detail){}
    void importUris(List<Uri> uris,boolean folder){if(syncBusy){toast("Import pågår redan");return;}if(uris.isEmpty())return;syncBusy=true;lastSync="Läser "+uris.size()+" filer…";render();Set<String> existing=new HashSet<>();for(Engine.Event e:events)if(e.sensor())existing.add(e.id());new Thread(()->{
        List<Imported> imported=new ArrayList<>();List<FitNotesImport.Export> exports=new ArrayList<>();List<String> errors=new ArrayList<>();
        for(Uri u:uris){try{byte[] bytes;try(InputStream in=getContentResolver().openInputStream(u)){bytes=readBytes(in);}String prefix=new String(bytes,0,Math.min(bytes.length,4096),StandardCharsets.UTF_8).replace("\ufeff","").stripLeading();if(prefix.startsWith("<")){Engine.Event e=GpsImport.parse(bytes);RunAnalysis.Detail detail=null;try{detail=RunAnalysis.gpx(bytes,e);}catch(Exception ignored){}imported.add(new Imported(e,detail));}else exports.add(FitNotesImport.parse(bytes));}catch(Exception e){errors.add(e.getMessage()==null?"Okänd fil":e.getMessage());}}
        runOnUiThread(()->{syncBusy=false;Runnable apply=()->{int added=0,updated=0,skipped=0;for(Imported x:imported){Engine.Event e=x.event();Engine.Event match=null;for(Engine.Event v:events)if(SyncIdentity.sameSession(v,e)){match=v;break;}if(match==null){events.add(e);added++;}else{skipped++;if(SyncIdentity.health(match)){events.set(events.indexOf(match),new Engine.Event(e.id(),e.day(),"run",e.km(),e.minutes(),e.hr()>0?e.hr():match.hr(),0,0,true,match.gear(),e.note()));if(labels.containsKey(match.id()))labels.put(e.id(),labels.remove(match.id()));if(rpes.containsKey(match.id()))rpes.put(e.id(),rpes.remove(match.id()));if(fuelNotes.containsKey(match.id()))fuelNotes.put(e.id(),fuelNotes.remove(match.id()));}else e=match;}if(x.detail()!=null)details.put(e.id(),x.detail());}for(FitNotesImport.Export ex:exports){if(ex.skipped()>0){errors.add("FitNotes: "+ex.skipped()+" avvisade rader. Ingen styrkehistorik ersatt från denna fil.");continue;}Map<LocalDate,List<FitNotesImport.SetRow>> byDay=new LinkedHashMap<>();for(var s:ex.sets())byDay.computeIfAbsent(s.day(),k->new ArrayList<>()).add(s);for(var g:byDay.entrySet()){List<FitNotesImport.SetRow> old=sets.stream().filter(s->s.day().equals(g.getKey())).collect(java.util.stream.Collectors.toList());if(!old.equals(g.getValue())){sets.removeIf(s->s.day().equals(g.getKey())&&!s.comment().equals("SISYPHUS styrkelogg"));List<FitNotesImport.SetRow> nativeRows=sets.stream().filter(s->s.day().equals(g.getKey())).collect(java.util.stream.Collectors.toList());ArrayList<FitNotesImport.SetRow> available=new ArrayList<>(nativeRows);for(FitNotesImport.SetRow row:g.getValue()){int ix=-1;for(int z=0;z<available.size();z++){var n=available.get(z);if(n.exercise().equalsIgnoreCase(row.exercise())&&Math.abs(n.kg()-row.kg())<.001&&n.reps()==row.reps()){ix=z;break;}}if(ix>=0)available.remove(ix);else sets.add(row);}updated+=g.getValue().size();}}}lastSync=LocalDateTime.now().withSecond(0).withNano(0)+" · "+added+" nya GPS-pass · "+skipped+" redan importerade · "+updated+" FitNotes-rader ändrade"+(errors.isEmpty()?"":" · "+errors.size()+" fel: "+String.join(" / ",errors.subList(0,Math.min(3,errors.size()))));save();render();};
            if(!folder&&!exports.isEmpty())new AlertDialog.Builder(this).setTitle("Importera FitNotes?").setMessage("Importerade set ersätter tidigare FitNotes-set på datum som förekommer i exporten. Använd en fullständig export för de datumen. Övrig historik bevaras. "+(errors.isEmpty()?"":"Vissa filer kunde inte läsas.")).setNegativeButton("Avbryt",(d,w)->{lastSync="Import avbruten";render();}).setPositiveButton("Importera",(d,w)->apply.run()).show();else apply.run();
        });
    }).start();}
    @Override JSONObject json()throws JSONException{
        rememberGoals(LocalDate.now());JSONObject j=super.json(),h=new JSONObject();JSONObject goals=new JSONObject();for(var en:strengthGoals.entrySet()){var g=en.getValue();goals.put(en.getKey(),new JSONArray().put(g.kg()).put(g.reps()).put(g.sets()));}h.put("strengthGoals",goals);h.put("aerobicTargets",new JSONArray(aerobicTargets));h.put("speedDistances",new JSONArray(speedDistances));h.put("ultraWeights",new JSONArray(ultraWeights));h.put("aerobicMin",aerobicMin);h.put("aerobicMax",aerobicMax);h.put("speedPace",speedPace);h.put("continuityGoal",continuityGoal);h.put("durabilityHours",durabilityHours);h.put("driftGoal",driftGoal);h.put("retainedPace",retainedPace);h.put("simulationGoal",simulationGoal);h.put("carbGoal",carbGoal);h.put("giGoal",giGoal);h.put("legacyGoals",new JSONArray(legacyGoals));h.put("aerobicGoal",aerobicGoal);h.put("speed5Goal",speed5Goal);h.put("speed10Goal",speed10Goal);h.put("strengthWeekGoal",strengthWeekGoal);h.put("weeklyGoal",weeklyGoal);h.put("distanceGoal",distanceGoal);h.put("raceName",raceName);h.put("raceDate",raceDate);h.put("yardGoal",yardGoal);h.put("workdays",workdays);h.put("tempoGoal",tempoGoal);h.put("longTarget",longTarget);h.put("lastSync",lastSync);h.put("healthStatus",healthStatus);h.put("syncFolder",syncFolder);
        JSONObject ck=new JSONObject();for(var en:checkins.entrySet())ck.put(en.getKey().toString(),en.getValue());h.put("checkins",ck);
        JSONObject meta=new JSONObject();for(var en:stravaMeta.entrySet())meta.put(en.getKey(),en.getValue());h.put("stravaMeta",meta);h.put("stravaStatus",stravaStatus);h.put("exerciseNames",new JSONArray(exerciseNames));
        h.put("labels",new JSONObject(labels));h.put("rpes",new JSONObject(rpes));JSONObject fn=new JSONObject();for(var x:fuelNotes.entrySet())fn.put(x.getKey(),x.getValue());h.put("fuel",fn);
        JSONArray fs=new JSONArray();for(var s:sets){JSONObject o=new JSONObject();o.put("day",s.day().toString());o.put("exercise",s.exercise());o.put("category",s.category());o.put("kg",s.kg());o.put("reps",s.reps());o.put("distance",s.distance());o.put("unit",s.distanceUnit());o.put("time",s.time());o.put("comment",s.comment());fs.put(o);}h.put("sets",fs);
        JSONObject ds=new JSONObject();for(var en:details.entrySet()){var d=en.getValue();JSONObject o=new JSONObject();o.put("elapsed",d.elapsedMinutes());o.put("sampled",d.sampledMinutes());o.put("pace1",d.firstPace());o.put("pace2",d.secondPace());o.put("hr1",d.firstHr());o.put("hr2",d.secondHr());if(Double.isFinite(d.decoupling()))o.put("drift",d.decoupling());if(Double.isFinite(d.ascent()))o.put("ascent",d.ascent());JSONArray splits=new JSONArray();for(var s:d.splits()){JSONArray a=new JSONArray();a.put(s.km());a.put(s.minutes());a.put(s.hr());splits.put(a);}o.put("splits",splits);ds.put(en.getKey(),o);}h.put("details",ds);j.put("hub",h);return j;
    }
    @Override void read(JSONObject j)throws JSONException{
        super.read(j);strengthGoals.clear();strengthGoals.putAll(Climb.defaults());legacyGoals.clear();weeklyGoal=0;distanceGoal=60;aerobicGoal=6;speed5Goal=25;speed10Goal=50;strengthWeekGoal=3;stravaMeta.clear();template.clear();checkins.clear();sets.clear();labels.clear();rpes.clear();details.clear();fuelNotes.clear();JSONObject h=j.optJSONObject("hub");if(h==null){for(Engine.Event e:events)if(e.kind().equals("run")){String note=e.note().toLowerCase(Locale.ROOT);if(note.contains("tempo"))labels.put(e.id(),"Tempo/fartlek");}return;}raceName=h.optString("raceName","Backyard Ultra Vänge");raceDate=h.optString("raceDate","2027-05-30");if(raceDate.isBlank()&&raceName.equals("Backyard Ultra")){raceName="Backyard Ultra Vänge";raceDate="2027-05-30";}if(!raceDate.isBlank())try{LocalDate.parse(raceDate);}catch(Exception e){raceDate="";}yardGoal=h.optInt("yardGoal",48);workdays=h.optInt("workdays",5);tempoGoal=h.optInt("tempoGoal",2);longTarget=h.optDouble("longTarget",21);lastSync=h.optString("lastSync","");healthStatus=h.optString("healthStatus","Health Connect inte synkat ännu");syncFolder=h.optString("syncFolder","");
        JSONObject goals=h.optJSONObject("strengthGoals");if(goals!=null){strengthGoals.clear();for(Iterator<String> it=goals.keys();it.hasNext();){String k=it.next();JSONArray a=goals.optJSONArray(k);try{if(a!=null)strengthGoals.put(k,new Climb.Goal(a.getDouble(0),a.getInt(1),a.getInt(2)));}catch(Exception ignored){}}}JSONArray legacy=h.optJSONArray("legacyGoals");if(legacy!=null)for(int i=0;i<legacy.length();i++)legacyGoals.add(legacy.getString(i));aerobicGoal=Math.max(2,h.optDouble("aerobicGoal",6));speed5Goal=Math.max(10,h.optDouble("speed5Goal",25));speed10Goal=Math.max(20,h.optDouble("speed10Goal",50));strengthWeekGoal=Math.max(1,Math.min(7,h.optInt("strengthWeekGoal",3)));weeklyGoal=Math.max(0,h.optDouble("weeklyGoal",0));distanceGoal=Math.max(1,h.optDouble("distanceGoal",60));aerobicTargets=readNumbers(h,"aerobicTargets",new double[]{aerobicGoal,aerobicGoal,aerobicGoal,aerobicGoal},4);speedDistances=readNumbers(h,"speedDistances",new double[]{1,2,3,5,10,15,21.0975,42.195},0);ultraWeights=readNumbers(h,"ultraWeights",new double[]{25,25,20,15,10,5},6);aerobicMin=h.optInt("aerobicMin",125);aerobicMax=h.optInt("aerobicMax",135);speedPace=h.optDouble("speedPace",speed5Goal/5);continuityGoal=h.optDouble("continuityGoal",1);durabilityHours=h.optDouble("durabilityHours",24);driftGoal=h.optDouble("driftGoal",5);retainedPace=h.optDouble("retainedPace",1);simulationGoal=h.optDouble("simulationGoal",6);carbGoal=h.optDouble("carbGoal",90);giGoal=h.optDouble("giGoal",0);
        JSONObject ck=h.optJSONObject("checkins");if(ck!=null)for(Iterator<String> it=ck.keys();it.hasNext();){String k=it.next();checkins.put(LocalDate.parse(k),ck.getJSONObject(k));}
        stravaStatus=h.optString("stravaStatus","Anslut Strava");JSONObject meta=h.optJSONObject("stravaMeta");if(meta!=null)for(Iterator<String> it=meta.keys();it.hasNext();){String k=it.next();stravaMeta.put(k,meta.getJSONObject(k));}JSONArray names=h.optJSONArray("exerciseNames");if(names!=null)for(int i=0;i<names.length();i++)exerciseNames.add(names.getString(i));
        JSONObject ls=h.optJSONObject("labels");if(ls!=null)for(Iterator<String> it=ls.keys();it.hasNext();){String k=it.next();labels.put(k,ls.getString(k));}
        JSONObject rs=h.optJSONObject("rpes");if(rs!=null)for(Iterator<String> it=rs.keys();it.hasNext();){String k=it.next();rpes.put(k,rs.getInt(k));}
        JSONObject fn=h.optJSONObject("fuel");if(fn!=null)for(Iterator<String> it=fn.keys();it.hasNext();){String k=it.next();fuelNotes.put(k,fn.getJSONObject(k));}
        JSONArray fs=h.optJSONArray("sets");if(fs!=null)for(int i=0;i<fs.length();i++){JSONObject o=fs.getJSONObject(i);sets.add(new FitNotesImport.SetRow(LocalDate.parse(o.getString("day")),o.getString("exercise"),o.optString("category"),o.getDouble("kg"),o.getInt("reps"),o.optDouble("distance",0),o.optString("unit"),o.optString("time"),o.optString("comment")));}
        JSONObject ds=h.optJSONObject("details");if(ds!=null)for(Iterator<String> it=ds.keys();it.hasNext();){String k=it.next();JSONObject o=ds.getJSONObject(k);List<RunAnalysis.Split> splits=new ArrayList<>();JSONArray ar=o.getJSONArray("splits");for(int i=0;i<ar.length();i++){JSONArray a=ar.getJSONArray(i);splits.add(new RunAnalysis.Split(a.getDouble(0),a.getDouble(1),a.getDouble(2)));}details.put(k,new RunAnalysis.Detail(o.getDouble("elapsed"),o.getDouble("sampled"),o.getDouble("pace1"),o.getDouble("pace2"),o.getDouble("hr1"),o.getDouble("hr2"),o.optDouble("drift",Double.NaN),o.optDouble("ascent",Double.NaN),splits));}
    }
}
