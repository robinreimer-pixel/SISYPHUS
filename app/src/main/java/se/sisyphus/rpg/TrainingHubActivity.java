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
    String raceName="Backyard Ultra",raceDate="",syncFolder="",lastSync="Ingen import ännu";int workdays=5,tempoGoal=2,yardGoal=48;double longTarget=21;boolean syncBusy=false, healthBusy=false; HealthSync healthSync; String healthStatus="Health Connect inte synkat ännu";
    static final String[] TYPES={"Ej klassificerat","Pendling till jobbet – lugnt","Pendling hem – lugnt","Tempo/fartlek","Långpass","Backyard-simulering","Övrigt lugnt","Övrigt"};
    @Override public void onCreate(Bundle b){page="Översikt";super.onCreate(b);healthSync=new HealthSync(this);handleShare(getIntent());}
    @Override public void onResume(){super.onResume();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleShare(i);}
    @Override void render(){
        root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(14),dp(8),dp(14),dp(4));setContentView(root);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=txt("SISYPHUS",24,GOLD,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=txt("Inställningar",13,MUTED,true);settings.setPadding(dp(10),dp(10),dp(2),dp(10));settings.setOnClickListener(v->showSettings());header.addView(settings);root.addView(header);
        if(page.equals("Översikt")){
            Button sync=new Button(this);sync.setAllCaps(false);sync.setText(healthBusy||syncBusy?"Synkar…":"Synka");sync.setTextSize(18);sync.setTextColor(BG);sync.setBackground(bg(GOLD,10));sync.setEnabled(!healthBusy&&!syncBusy);sync.setOnClickListener(v->syncAll());root.addView(sync,new LinearLayout.LayoutParams(-1,dp(48)));
            String status=healthStatus+(syncFolder.isEmpty()?" · FitNotes: ingen mapp vald":" · FitNotes: synkmapp vald");
            TextView syncText=txt(status,11,MUTED,false);syncText.setMaxLines(3);root.addView(syncText);
            TextView scan=txt("Importera skärmbild",15,GOLD,true);scan.setGravity(Gravity.CENTER);scan.setPadding(0,dp(9),0,dp(9));scan.setOnClickListener(v->chooseScreenshot());root.addView(scan);
        }
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);body=vertical();sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        switch(page){case "Löpning"->running();case "Styrka"->strength();case "Ultra"->ultra();case "Logg"->journal();case "Data"->data();case "Utrustning"->equipment();default->overview();}
        View divider=new View(this);divider.setBackgroundColor(0xff374044);root.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);
        String selected=page.equals("Ultra")||page.equals("Utrustning")?"Löpning":page.equals("Logg")||page.equals("Data")?"Översikt":page;
        for(String name:new String[]{"Översikt","Löpning","Styrka"}){
            TextView t=txt(name,15,name.equals(selected)?GOLD:MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(13),0,dp(13));if(name.equals(selected))t.setBackground(bg(PANEL,8));t.setOnClickListener(v->{page=name;render();});nav.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        }root.addView(nav);
    }
    void showSettings(){
        String[] options={"Datakällor och behörigheter","Veckoplan och tävlingsmål","Återhämtning – check-in","Kost, vikt och övrig logg","Utrustning"};
        new AlertDialog.Builder(this).setTitle("Inställningar").setItems(options,(d,i)->{switch(i){case 0-> {page="Data";render();}case 1->planDialog();case 2->checkinDialog();case 3->{page="Logg";render();}case 4->{page="Utrustning";render();}}}).setNegativeButton("Stäng",null).show();
    }
    @Override public void onBackPressed(){if(!page.equals("Översikt")){page="Översikt";render();}else super.onBackPressed();}
    TrainingMetrics.Window window(LocalDate from,LocalDate to){return TrainingMetrics.window(events,sets,labels,rpes,from,to);}
    String duration(double min){long m=Math.round(min);return m/60+" h "+m%60+" min";}
    String signed(double x){return (x>=0?"+":"")+fmt(x);}
    void overview(){
        LocalDate now=LocalDate.now(),monday=now.with(DayOfWeek.MONDAY);
        TrainingMetrics.Window w=window(monday,now),r=window(now.minusDays(6),now),p=window(now.minusDays(13),now.minusDays(7)),m=window(now.minusDays(27),now);
        LinearLayout c=card(body);heading(c,"DENNA VECKA  ·  "+monday.getDayOfMonth()+"/"+monday.getMonthValue()+"–"+now.getDayOfMonth()+"/"+now.getMonthValue());
        LinearLayout metrics=new LinearLayout(this);
        metric(metrics,"LÖPNING",fmt(w.km())+" km",w.runs()+" pass · "+duration(w.minutes()));
        metric(metrics,"STYRKA",w.strengthDays()+" dagar",strengthSetCount(monday,now)+" FitNotes-set");
        c.addView(metrics);
        double target=TrainingMetrics.plannedKm(workdays,longTarget);label(c,"Löpplan "+fmt(target)+" km · "+fmt(w.km())+" km registrerat");
        spark(c,"",target>0?w.km()/target:0);
        line(c,"Längsta pass "+fmt(w.longest())+" km · Tempo "+w.tempo()+"/"+tempoGoal);
        label(c,w.doubleDays()+" dagar med dubbelpass · "+w.runDays()+" löpdagar");
        LinearLayout t=card(body);heading(t,"SENASTE 7 DAGAR");
        LinearLayout rolling=new LinearLayout(this);metric(rolling,"LÖPNING",fmt(r.km())+" km",signed(r.km()-p.km())+" km mot föreg. 7 dagar");metric(rolling,"STYRKA",r.strengthDays()+" dagar",strengthSetCount(now.minusDays(6),now)+" FitNotes-set");t.addView(rolling);
        line(t,"28-dagars veckosnitt: "+fmt(m.km()/4)+" km · "+fmt(m.strengthDays()/4.0)+" styrkedagar");
        if(r.rpeRuns()>0)label(t,"Session-RPE "+fmt(r.knownRpeLoad())+" AU · "+r.rpeRuns()+"/"+r.runs()+" pass");
        if(r.runs()==0&&r.strengthDays()==0)label(t,"Ingen träning registrerad i perioden. Kontrollera synken.");
        LinearLayout recent=card(body);heading(recent,"SENASTE TRÄNING");
        List<Engine.Event> rr=runs();if(rr.isEmpty())label(recent,"Löpning: ingen historik");else{Engine.Event e=rr.get(0);line(recent,"Löpning · "+e.day()+" · "+fmt(e.km())+" km");label(recent,pace(e.minutes(),e.km())+" · "+duration(e.minutes())+(e.hr()>0?" · "+Math.round(e.hr())+" bpm":""));}
        LocalDate latestStrength=null;for(FitNotesImport.SetRow row:sets)if(row.reps()>0&&(latestStrength==null||row.day().isAfter(latestStrength)))latestStrength=row.day();
        for(Engine.Event e:events)if(e.kind().equals("strength")&&(latestStrength==null||e.day().isAfter(latestStrength)))latestStrength=e.day();
        if(latestStrength==null)label(recent,"Styrka: ingen historik");else{line(recent,"Styrka · "+latestStrength);Map<String,Integer> groups=new LinkedHashMap<>();for(FitNotesImport.SetRow row:sets)if(row.day().equals(latestStrength)&&row.reps()>0)groups.merge(row.exercise(),1,Integer::sum);int count=0;for(var en:groups.entrySet()){label(recent,en.getKey()+" · "+en.getValue()+" set");if(++count==4)break;}if(groups.size()>4)label(recent,"+"+(groups.size()-4)+" övningar");for(Engine.Event e:events)if(e.kind().equals("strength")&&e.day().equals(latestStrength))label(recent,fmt(e.amount())+" reps × "+fmt(e.load())+" kg (manuellt)");}
        LinearLayout recovery=card(body);heading(recovery,"ÅTERHÄMTNING");showRecovery(recovery,now);button(recovery,"Dagens check-in",()->checkinDialog());
        LinearLayout b=card(body);heading(b,"12 VECKOR");double max=1;for(int i=11;i>=0;i--){LocalDate d=monday.minusWeeks(i);max=Math.max(max,window(d,d.plusDays(6)).km());}for(int i=11;i>=0;i--){LocalDate d=monday.minusWeeks(i);TrainingMetrics.Window v=window(d,d.plusDays(6));spark(b,d.toString().substring(5)+"   "+fmt(v.km())+" km  ·  "+v.strengthDays()+" styrkedagar",v.km()/max);}label(b,"Tomma veckor kan betyda saknad import.");
        LinearLayout status=card(body);heading(status,"DATAKÄLLOR");label(status,healthStatus);label(status,lastSync);label(status,"FitNotes kräver CSV-export i vald mapp. Alla siffror avser registrerad träning.");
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
    void spark(LinearLayout l,String text,double frac){TextView v=txt(text,12,INK,false);l.addView(v);FrameLayout f=new FrameLayout(this);f.setBackground(bg(BG,4));l.addView(f,new LinearLayout.LayoutParams(-1,dp(6)));View fill=new View(this);fill.setBackground(bg(GREEN,4));f.addView(fill,new FrameLayout.LayoutParams(0,-1));f.post(()->{fill.getLayoutParams().width=(int)(f.getWidth()*Math.max(0,Math.min(1,frac)));fill.requestLayout();});}
    List<Engine.Event> runs(){ArrayList<Engine.Event> a=new ArrayList<>();for(Engine.Event e:events)if(e.kind().equals("run"))a.add(e);a.sort(Comparator.comparing(Engine.Event::day).reversed().thenComparing(Engine.Event::id));return a;}
    String type(Engine.Event e){return labels.getOrDefault(e.id(),TYPES[0]);}
    void running(){
        button(body,"Importera skärmbild",()->chooseScreenshot());
        LocalDate today=LocalDate.now();TrainingMetrics.Window w=window(today.with(DayOfWeek.MONDAY),today);LinearLayout summary=card(body);heading(summary,"LÖPNING DENNA VECKA");summary.addView(txt(fmt(w.km())+" km",32,GOLD,true));line(summary,w.runs()+" pass · "+duration(w.minutes())+" · Längsta "+fmt(w.longest())+" km");button(summary,"Ultra · långpass och tävlingsmål",()->{page="Ultra";render();});
        LinearLayout c=card(body);heading(c,"AEROB EFFEKTIVITET");label(c,"Fart vid liknande puls på samma pendlingssträcka. Ingen VO₂max- eller tröskelskattning från medelpuls.");
        for(String t:new String[]{TYPES[1],TYPES[2]}){line(c,t);List<Engine.Event> rr=new ArrayList<>();for(Engine.Event e:runs())if(type(e).equals(t)&&e.hr()>=100&&e.hr()<=200)rr.add(e);if(rr.isEmpty()){label(c,"Inga jämförbara märkta pass med puls.");continue;}Engine.Event newest=rr.get(0);line(c,"Senaste: "+pace(newest.minutes(),newest.km())+" · "+Math.round(newest.hr())+" bpm");List<Engine.Event> same=rr.stream().filter(e->Math.abs(e.hr()-newest.hr())<=5&&Math.abs(e.km()-newest.km())<=.3).limit(6).collect(java.util.stream.Collectors.toList());if(same.size()>=2){for(Engine.Event e:same)label(c,e.day()+" · "+pace(e.minutes(),e.km())+" · "+Math.round(e.hr())+" bpm");label(c,"Jämför endast liknande underlag, väder och ansträngning.");}}
        LinearLayout d=card(body);heading(d,"DURABILITY");label(d,"Första/andra halvan av GPX-pass över 90 min med tillräcklig puls- och GPS-täckning. Positiv procent = lägre fart per pulsslag. Detta är inte laboratoriemätt löpekonomi.");int count=0;for(Engine.Event e:runs()){RunAnalysis.Detail x=details.get(e.id());if(e.minutes()>=90&&x!=null&&Double.isFinite(x.decoupling())){line(d,e.day()+" · "+fmt(e.km())+" km · "+signed(x.decoupling())+" %");label(d,pace(x.firstPace(),1)+" → "+pace(x.secondPace(),1)+" · "+Math.round(x.firstHr())+" → "+Math.round(x.secondHr())+" bpm");if(++count==5)break;}}if(count==0)label(d,"Underlag saknas. Importera GPX med pulspunkter från ett längre pass.");
        button(body,"Importera Strava GPX / TCX",()->pickMany());button(body,"Registrera manuell löpning",()->entry("run"));
        int countRuns=0;for(Engine.Event e:runs()){LinearLayout p=card(body);heading(p,e.day()+" · "+fmt(e.km())+" km");line(p,pace(e.minutes(),e.km())+" · "+duration(e.minutes())+(e.hr()>0?" · "+Math.round(e.hr())+" bpm":""));label(p,type(e)+" · "+(SyncIdentity.health(e)?e.note()+" · elapsed time":e.sensor()?"GPS-fil, elapsed time":e.id().startsWith("shot:")?e.note():"Manuellt")+(rpes.containsKey(e.id())?" · RPE "+rpes.get(e.id()):""));RunAnalysis.Detail detail=details.get(e.id());if(detail!=null)label(p,detail.splits().size()+" delsträckor · GPS-tid "+duration(detail.sampledMinutes()));button(p,"Passdetaljer / märk pass",()->runDialog(e));if(++countRuns>=60){label(body,"Visar 60 senaste pass. All importerad historik ingår i beräkningarna.");break;}}
    }
    void runDialog(Engine.Event e){
        LinearLayout l=vertical();l.setPadding(dp(16),dp(6),dp(16),dp(6));Spinner sp=new Spinner(this);sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,TYPES));int selected=Arrays.asList(TYPES).indexOf(type(e));sp.setSelection(Math.max(0,selected));l.addView(sp);
        EditText r=field(l,"RPE 1–10, lämna tomt om okänt",rpes.containsKey(e.id())?""+rpes.get(e.id()):"",true);
        line(l,"Tid: "+duration(e.minutes())+" · "+fmt(e.km())+" km");
        RunAnalysis.Detail d=details.get(e.id());if(d!=null){if(Double.isFinite(d.decoupling()))line(l,"Fart/puls-drift "+signed(d.decoupling())+" % (terräng och pauser påverkar)");if(Double.isFinite(d.ascent()))label(l,"Rå GPS-höjdökning "+Math.round(d.ascent())+" m (kan vara brusig)");int i=0;for(RunAnalysis.Split s:d.splits()){label(l,"Km "+(++i)+" · "+pace(s.minutes(),s.km())+(s.hr()>0?" · "+Math.round(s.hr())+" bpm":""));if(i==150){label(l,"Fler delsträckor finns i säkerhetskopian.");break;}}}
        ScrollView scroll=new ScrollView(this);scroll.addView(l);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Passdetaljer").setView(scroll).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(x->{try{double val=num(r);if(val!=Math.floor(val)||val>10)throw new IllegalArgumentException();labels.put(e.id(),TYPES[sp.getSelectedItemPosition()]);if(val==0)rpes.remove(e.id());else rpes.put(e.id(),(int)val);save();render();dialog.dismiss();}catch(Exception ex){toast("RPE ska vara 1–10 eller tomt.");}}));dialog.show();
    }
    void strength(){
        button(body,"Importera skärmbild",()->chooseScreenshot());
        LocalDate today=LocalDate.now(),week=today.with(DayOfWeek.MONDAY);TrainingMetrics.Window w=window(week,today);LinearLayout summary=card(body);heading(summary,"STYRKA DENNA VECKA");summary.addView(txt(w.strengthDays()+" träningsdagar",28,GOLD,true));line(summary,strengthSetCount(week,today)+" importerade FitNotes-set");
        LinearLayout c=card(body);heading(c,"FITNOTES");label(c,"Set och repetitioner från din egen export. Ingen uppskattad styrkepoäng. Volym kg × reps visas per övning, inte som jämförbar belastning mellan olika övningar.");button(c,"Importera FitNotes CSV",()->pickMany());
        LocalDate now=LocalDate.now(),from=now.minusDays(27);Map<String,List<FitNotesImport.SetRow>> groups=new TreeMap<>();for(FitNotesImport.SetRow s:sets)if(!s.day().isBefore(from)&&!s.day().isAfter(now)&&s.reps()>0)groups.computeIfAbsent(s.exercise(),k->new ArrayList<>()).add(s);
        if(groups.isEmpty())label(c,"Inga importerade styrkeset senaste 28 dagar.");
        for(var g:groups.entrySet()){LinearLayout p=card(body);heading(p,g.getKey());List<FitNotesImport.SetRow> rows=g.getValue();LocalDate latest=rows.stream().map(FitNotesImport.SetRow::day).max(LocalDate::compareTo).orElse(now);List<FitNotesImport.SetRow> recent=rows.stream().filter(s->s.day().equals(latest)).collect(java.util.stream.Collectors.toList());line(p,"Senaste "+latest+" · "+recent.size()+" set");for(var s:recent)label(p,fmt(s.kg())+" kg × "+s.reps());line(p,"28 dagar: "+rows.size()+" set · "+rows.stream().mapToInt(FitNotesImport.SetRow::reps).sum()+" reps");double top=rows.stream().mapToDouble(FitNotesImport.SetRow::kg).max().orElse(0);if(top>0)line(p,"Högsta registrerade vikt "+fmt(top)+" kg");double volume=rows.stream().mapToDouble(s->s.kg()*s.reps()).sum();if(volume>0)label(p,"Registrerad extern volym: "+fmt(volume)+" kg-reps");}
        LinearLayout h=card(body);heading(h,"ÖVNINGSLOGG");List<FitNotesImport.SetRow> ordered=new ArrayList<>(sets);ordered.sort(Comparator.comparing(FitNotesImport.SetRow::day).reversed());int i=0;for(var s:ordered){line(h,s.day()+" · "+s.exercise()+" · "+(s.reps()>0?fmt(s.kg())+" kg × "+s.reps():fmt(s.distance())+" "+s.distanceUnit()+" "+s.time()));if(++i>=60)break;}label(h,sets.size()+" importerade rader totalt. Äldre manuella SISYPHUS-pass finns kvar i Logg.");button(h,"Registrera styrka manuellt",()->entry("strength"));
    }
    void ultra(){
        LinearLayout c=card(body);heading(c,raceName);if(!raceDate.isBlank()){long days=ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(raceDate));line(c,days>=0?days+" dagar till tävling": "Tävlingsdatum har passerat");}line(c,yardGoal+" varv · "+fmt(yardGoal*6.706)+" km");label(c,"Tävlingsmål är inte en prognos för nuvarande kapacitet.");button(c,"Tävlingsmål och veckoplan",()->planDialog());
        LinearLayout p=card(body);heading(p,"LÅNGPASS MOT 60 KM");double longest=runs().stream().mapToDouble(Engine.Event::km).max().orElse(0);line(p,"Längsta registrerade pass: "+fmt(longest)+" km");for(int d:TrainingMetrics.DISTANCES)line(p,(longest+.01>=d?"✓  ":"○  ")+d+" km");label(p,"Milstolpar utan tidskrav. Upprepa nivåer efter återhämtning. Inget krav på 60 km före loppet.");
        LinearLayout n=card(body);heading(n,"BACKYARD-SIMULERING");line(n,"42 min/varv = 6:16/km · 18 min återhämtning");line(n,"52 min/varv = 7:45/km · 8 min återhämtning");label(n,"Jämför verkliga pass med respektive strategi; ingen automatisk rekommendation av den snabbaste.");button(n,"Registrera depå- / nutritionsprov",()->fuelDialog());for(Engine.Event e:runs()){JSONObject j=fuelNotes.get(e.id());if(j!=null){line(n,e.day()+" · "+fmt(e.km())+" km · "+j.optInt("yards")+" varv");label(n,fmt(j.optDouble("carbs",0))+" g KH/h · "+fmt(j.optDouble("fluid",0))+" ml/h · GI "+j.optInt("gi")+"/10");label(n,j.optString("note"));}}
        button(n,"Registrera tävlingsresultat",()->entry("race"));for(Engine.Event e:events)if(e.kind().equals("race"))line(n,e.day()+" · "+(int)e.amount()+" varv");
    }
    void fuelDialog(){
        List<Engine.Event> rr=runs();if(rr.isEmpty()){toast("Importera ett löppass först.");return;}LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);Spinner sp=new Spinner(this);List<String> names=rr.stream().map(e->e.day()+" · "+fmt(e.km())+" km").collect(java.util.stream.Collectors.toList());sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));l.addView(sp);
        EditText yards=field(l,"Antal varv (0 om ej backyard)","",true),carbs=field(l,"Faktiskt KH-intag g/h","",true),fluid=field(l,"Faktiskt vätskeintag ml/h","",true),gi=field(l,"Magbesvär 0–10","",true),note=field(l,"Anteckning: väder, salt, depå, känsla","",false);AlertDialog d=new AlertDialog.Builder(this).setTitle("Nutritionstest").setView(l).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{double y=num(yards),g=num(gi);if(y!=Math.floor(y)||g!=Math.floor(g)||g>10||carbs.getText().toString().isBlank()||fluid.getText().toString().isBlank()||gi.getText().toString().isBlank())throw new IllegalArgumentException();JSONObject j=new JSONObject();j.put("yards",(int)y);j.put("carbs",num(carbs));j.put("fluid",num(fluid));j.put("gi",(int)g);j.put("note",note.getText().toString());fuelNotes.put(rr.get(sp.getSelectedItemPosition()).id(),j);save();render();d.dismiss();}catch(Exception ex){toast("Kontrollera fälten.");}}));d.show();
    }
    void planDialog(){
        LinearLayout l=vertical();l.setPadding(dp(16),0,dp(16),0);EditText wd=field(l,"Arbetsdagar denna vecka",String.valueOf(workdays),true),tempo=field(l,"Planerade tempopass",String.valueOf(tempoGoal),true),longrun=field(l,"Planerat långpass km",String.valueOf(longTarget),true),name=field(l,"Tävling",raceName,false),date=field(l,"Tävlingsdatum ÅÅÅÅ-MM-DD",raceDate,false),yards=field(l,"Mål antal backyard-varv",String.valueOf(yardGoal),true);AlertDialog d=new AlertDialog.Builder(this).setTitle("Din plan").setView(l).setNegativeButton("Avbryt",null).setPositiveButton("Spara",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(x->{try{double w=num(wd),t=num(tempo),k=num(longrun),y=num(yards);String dt=date.getText().toString().trim();if(!dt.isEmpty())LocalDate.parse(dt);if(w!=Math.floor(w)||w>7||t!=Math.floor(t)||t>14||k>1000||y!=Math.floor(y)||y<1||y>10000)throw new IllegalArgumentException();workdays=(int)w;tempoGoal=(int)t;longTarget=k;yardGoal=(int)y;raceName=name.getText().toString().trim();raceDate=dt;save();render();d.dismiss();}catch(Exception ex){toast("Kontrollera fälten.");}}));d.show();
    }
    void journal(){LinearLayout c=card(body);heading(c,"KOMPLETTERANDE LOGG");button(c,"Vikt",()->entry("weight"));button(c,"Kost",()->entry("food"));button(c,"Planerad vila / anteckning",()->entry("rest"));button(c,"Utrustning",()->{page="Utrustning";render();});label(c,"Kost och vikt är frivilliga. Ingen bonus för viktminskning eller att äta mer.");ArrayList<Engine.Event> a=new ArrayList<>(events);a.sort(Comparator.comparing(Engine.Event::day).reversed());for(Engine.Event e:a){if(e.kind().equals("run"))continue;LinearLayout p=card(body);heading(p,e.day()+" · "+e.kind());line(p,switch(e.kind()){case "weight"->fmt(e.amount())+" kg";case "food"->fmt(e.amount())+" g protein · "+fmt(e.km())+" kcal";case "strength"->fmt(e.amount())+" reps × "+fmt(e.load())+" kg";case "race"->(int)e.amount()+" varv";case "fuel"->fmt(e.amount())+" g kolhydrat";default->e.note();});if(!e.note().isEmpty())label(p,e.note());}}
    @Override void data(){LinearLayout c=card(body);heading(c,"DATAKÄLLOR");line(c,runs().size()+" löppass · "+sets.size()+" FitNotes-rader");label(c,"Strava: exportera GPX eller TCX. FitNotes: Settings → Backup/Export → Spreadsheet Export (Workout). Dela filen till SISYPHUS eller lägg exporterna i en vald mapp.");line(c,healthStatus);button(c,"Synka",()->syncAll());button(c,"Health Connect – behörigheter",()->healthSync.settings());button(c,"Radera Health Connect-importer",()->new AlertDialog.Builder(this).setTitle("Radera lokalt importerade Health Connect-pass?").setMessage("GPX/TCX och FitNotes behålls. Koppla bort läsbehörigheten om du inte vill importera på nytt.").setNegativeButton("Avbryt",null).setPositiveButton("Radera",(d,w)->{events.removeIf(SyncIdentity::health);healthStatus="Health Connect-importer raderade";save();render();}).show());button(c,"Öppna FitNotes",()->openFitNotes());button(c,"Importera GPX, TCX eller CSV",()->pickMany());button(c,"Välj synkmapp",()->chooseFolder());if(!syncFolder.isEmpty()){button(c,"Synka mappen nu",()->scanFolder());button(c,"Koppla bort synkmapp",()->{syncFolder="";save();render();});}line(c,lastSync);label(c,"Synka läser Strava/Garmin Connect via Health Connect och den valda exportmappen. FitNotes måste fortfarande exportera CSV till mappen; appens privata databas är inte åtkomlig. FitNotes senaste CSV används per datum.");button(c,"Exportera säkerhetskopia",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"sisyphus-training-backup.json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,11);});button(c,"Återställ säkerhetskopia",()->pick(12,"application/json"));label(c,"Data sparas i appens privata lokala fil. Råa GPS-koordinater lagras inte, endast sammanfattningar och delsträckor. Originalfilerna finns kvar i din mapp.");}
    @Override protected void onDestroy(){if(healthSync!=null)healthSync.close();super.onDestroy();}
    void openFitNotes(){try{Intent i=getPackageManager().getLaunchIntentForPackage("com.github.jamesgay.fitnotes");if(i==null)throw new IllegalStateException();startActivity(i);}catch(Exception e){toast("FitNotes Android hittades inte.");}}
    void syncAll(){if(healthBusy||syncBusy){toast("Synk pågår");return;}healthBusy=true;healthStatus="Läser Health Connect…";render();healthSync.sync(true);}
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
        runOnUiThread(()->{syncBusy=false;Runnable apply=()->{int added=0,updated=0,skipped=0;for(Imported x:imported){Engine.Event e=x.event();Engine.Event match=null;for(Engine.Event v:events)if(SyncIdentity.sameSession(v,e)){match=v;break;}if(match==null){events.add(e);added++;}else{skipped++;if(SyncIdentity.health(match)){events.set(events.indexOf(match),new Engine.Event(e.id(),e.day(),"run",e.km(),e.minutes(),e.hr()>0?e.hr():match.hr(),0,0,true,match.gear(),e.note()));if(labels.containsKey(match.id()))labels.put(e.id(),labels.remove(match.id()));if(rpes.containsKey(match.id()))rpes.put(e.id(),rpes.remove(match.id()));if(fuelNotes.containsKey(match.id()))fuelNotes.put(e.id(),fuelNotes.remove(match.id()));}else e=match;}if(x.detail()!=null)details.put(e.id(),x.detail());}for(FitNotesImport.Export ex:exports){if(ex.skipped()>0){errors.add("FitNotes: "+ex.skipped()+" avvisade rader. Ingen styrkehistorik ersatt från denna fil.");continue;}Map<LocalDate,List<FitNotesImport.SetRow>> byDay=new LinkedHashMap<>();for(var s:ex.sets())byDay.computeIfAbsent(s.day(),k->new ArrayList<>()).add(s);for(var g:byDay.entrySet()){List<FitNotesImport.SetRow> old=sets.stream().filter(s->s.day().equals(g.getKey())).collect(java.util.stream.Collectors.toList());if(!old.equals(g.getValue())){sets.removeIf(s->s.day().equals(g.getKey()));sets.addAll(g.getValue());updated+=g.getValue().size();}}}lastSync=LocalDateTime.now().withSecond(0).withNano(0)+" · "+added+" nya GPS-pass · "+skipped+" redan importerade · "+updated+" FitNotes-rader ändrade"+(errors.isEmpty()?"":" · "+errors.size()+" fel: "+String.join(" / ",errors.subList(0,Math.min(3,errors.size()))));save();render();};
            if(!folder&&!exports.isEmpty())new AlertDialog.Builder(this).setTitle("Importera FitNotes?").setMessage("Importerade set ersätter tidigare FitNotes-set på datum som förekommer i exporten. Använd en fullständig export för de datumen. Övrig historik bevaras. "+(errors.isEmpty()?"":"Vissa filer kunde inte läsas.")).setNegativeButton("Avbryt",(d,w)->{lastSync="Import avbruten";render();}).setPositiveButton("Importera",(d,w)->apply.run()).show();else apply.run();
        });
    }).start();}
    @Override JSONObject json()throws JSONException{
        JSONObject j=super.json(),h=new JSONObject();h.put("raceName",raceName);h.put("raceDate",raceDate);h.put("yardGoal",yardGoal);h.put("workdays",workdays);h.put("tempoGoal",tempoGoal);h.put("longTarget",longTarget);h.put("lastSync",lastSync);h.put("healthStatus",healthStatus);h.put("syncFolder",syncFolder);
        JSONObject ck=new JSONObject();for(var en:checkins.entrySet())ck.put(en.getKey().toString(),en.getValue());h.put("checkins",ck);
        h.put("labels",new JSONObject(labels));h.put("rpes",new JSONObject(rpes));JSONObject fn=new JSONObject();for(var x:fuelNotes.entrySet())fn.put(x.getKey(),x.getValue());h.put("fuel",fn);
        JSONArray fs=new JSONArray();for(var s:sets){JSONObject o=new JSONObject();o.put("day",s.day().toString());o.put("exercise",s.exercise());o.put("category",s.category());o.put("kg",s.kg());o.put("reps",s.reps());o.put("distance",s.distance());o.put("unit",s.distanceUnit());o.put("time",s.time());o.put("comment",s.comment());fs.put(o);}h.put("sets",fs);
        JSONObject ds=new JSONObject();for(var en:details.entrySet()){var d=en.getValue();JSONObject o=new JSONObject();o.put("elapsed",d.elapsedMinutes());o.put("sampled",d.sampledMinutes());o.put("pace1",d.firstPace());o.put("pace2",d.secondPace());o.put("hr1",d.firstHr());o.put("hr2",d.secondHr());if(Double.isFinite(d.decoupling()))o.put("drift",d.decoupling());if(Double.isFinite(d.ascent()))o.put("ascent",d.ascent());JSONArray splits=new JSONArray();for(var s:d.splits()){JSONArray a=new JSONArray();a.put(s.km());a.put(s.minutes());a.put(s.hr());splits.put(a);}o.put("splits",splits);ds.put(en.getKey(),o);}h.put("details",ds);j.put("hub",h);return j;
    }
    @Override void read(JSONObject j)throws JSONException{
        super.read(j);checkins.clear();sets.clear();labels.clear();rpes.clear();details.clear();fuelNotes.clear();JSONObject h=j.optJSONObject("hub");if(h==null){for(Engine.Event e:events)if(e.kind().equals("run")){String note=e.note().toLowerCase(Locale.ROOT);if(note.contains("tempo"))labels.put(e.id(),"Tempo/fartlek");}return;}raceName=h.optString("raceName","Backyard Ultra");raceDate=h.optString("raceDate","");if(!raceDate.isBlank())try{LocalDate.parse(raceDate);}catch(Exception e){raceDate="";}yardGoal=h.optInt("yardGoal",48);workdays=h.optInt("workdays",5);tempoGoal=h.optInt("tempoGoal",2);longTarget=h.optDouble("longTarget",21);lastSync=h.optString("lastSync","");healthStatus=h.optString("healthStatus","Health Connect inte synkat ännu");syncFolder=h.optString("syncFolder","");
        JSONObject ck=h.optJSONObject("checkins");if(ck!=null)for(Iterator<String> it=ck.keys();it.hasNext();){String k=it.next();checkins.put(LocalDate.parse(k),ck.getJSONObject(k));}
        JSONObject ls=h.optJSONObject("labels");if(ls!=null)for(Iterator<String> it=ls.keys();it.hasNext();){String k=it.next();labels.put(k,ls.getString(k));}
        JSONObject rs=h.optJSONObject("rpes");if(rs!=null)for(Iterator<String> it=rs.keys();it.hasNext();){String k=it.next();rpes.put(k,rs.getInt(k));}
        JSONObject fn=h.optJSONObject("fuel");if(fn!=null)for(Iterator<String> it=fn.keys();it.hasNext();){String k=it.next();fuelNotes.put(k,fn.getJSONObject(k));}
        JSONArray fs=h.optJSONArray("sets");if(fs!=null)for(int i=0;i<fs.length();i++){JSONObject o=fs.getJSONObject(i);sets.add(new FitNotesImport.SetRow(LocalDate.parse(o.getString("day")),o.getString("exercise"),o.optString("category"),o.getDouble("kg"),o.getInt("reps"),o.optDouble("distance",0),o.optString("unit"),o.optString("time"),o.optString("comment")));}
        JSONObject ds=h.optJSONObject("details");if(ds!=null)for(Iterator<String> it=ds.keys();it.hasNext();){String k=it.next();JSONObject o=ds.getJSONObject(k);List<RunAnalysis.Split> splits=new ArrayList<>();JSONArray ar=o.getJSONArray("splits");for(int i=0;i<ar.length();i++){JSONArray a=ar.getJSONArray(i);splits.add(new RunAnalysis.Split(a.getDouble(0),a.getDouble(1),a.getDouble(2)));}details.put(k,new RunAnalysis.Detail(o.getDouble("elapsed"),o.getDouble("sampled"),o.getDouble("pace1"),o.getDouble("pace2"),o.getDouble("hr1"),o.getDouble("hr2"),o.optDouble("drift",Double.NaN),o.optDouble("ascent",Double.NaN),splits));}
    }
}
