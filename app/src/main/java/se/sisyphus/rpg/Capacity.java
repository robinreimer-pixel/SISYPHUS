package se.sisyphus.rpg;
import java.time.*;
import java.util.*;
public final class Capacity {
 private Capacity(){}
 public record Criterion(String name,double fraction,String detail,double weight){}
 public static Metric aggregate(List<Criterion> rows,boolean missingZero){double sum=0,w=0;int n=0;for(var x:rows){if(Double.isFinite(x.fraction())){sum+=x.weight()*Climb.clamp(x.fraction());n++;}if(missingZero||Double.isFinite(x.fraction()))w+=x.weight();}return new Metric(n==0||w==0?Double.NaN:sum/w,n,n+"/"+rows.size()+" kriterier med data");}
 public static int aerobicBand(double km){return km<2?-1:km<8?0:km<15?1:km<43?2:3;}
 public static List<Criterion> aerobicCriteria(List<Engine.Event> events,Map<String,String> labels,Map<String,Double> moving,Map<String,Double> elevation,LocalDate now,double[] goals,int minHr,int maxHr){
  String[] names={"Kort 2–7 km","Medel 8–14 km","Lång 15–42 km","Ultra 43+ km"};List<Criterion> out=new ArrayList<>();
  for(int band=0;band<4;band++){double value=Double.NaN;String info="Minst tre jämförbara pass behövs";
   for(int days:new int[]{28,84,180,365}){Map<String,List<Double>> groups=new TreeMap<>();Set<String> seen=new HashSet<>();
    for(var e:events){if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(now.minusDays(days-1))||e.day().isAfter(now)||!Double.isFinite(e.hr())||e.hr()<minHr||e.hr()>maxHr||aerobicBand(e.km())!=band||"Tempo/fartlek".equals(labels.get(e.id())))continue;
     Double m=moving.get(e.id());if(m==null||!Double.isFinite(m)||m<=0)continue;double pace=m/e.km();if(pace<2||pace>20)continue;Double el=elevation.get(e.id());String terrain=el==null?"okänd":el/e.km()<=15?"flack":"kuperad";String tag=labels.getOrDefault(e.id(),"");String key=terrain+"/"+(e.hr()<(minHr+maxHr)/2.0?"lägre puls":"högre puls")+"/"+(tag.startsWith("Pendling")?tag:"övrig");groups.computeIfAbsent(key,k->new ArrayList<>()).add(pace);}
    List<Double> best=null;String key="";for(var en:groups.entrySet())if(en.getValue().size()>=3&&(best==null||en.getValue().size()>best.size())){best=en.getValue();key=en.getKey();}
    if(best!=null){double pace=PerformanceTrends.median(best);value=goals[band]/pace;info=String.format(Locale.ROOT,"%.2f / %.2f min/km · %d pass · %d dagar · %s",pace,goals[band],best.size(),days,key);break;}
   }out.add(new Criterion(names[band],value,info,1));
  }return out;
 }
 public static List<Criterion> speedCriteria(List<Engine.Event> events,Map<String,RunAnalysis.Detail> details,LocalDate now,double pace,double[] distances){
  List<Criterion> out=new ArrayList<>();for(double km:distances){double best=Double.POSITIVE_INFINITY;for(var e:events){if(!e.kind().equals("run")||!e.sensor()||e.day().isBefore(now.minusDays(83))||e.day().isAfter(now)||e.km()<km||e.minutes()<=0)continue;
   // Whole longer runs provide a conservative bound, not a measured segment.
   if(e.km()<=km+.05)best=Math.min(best,e.minutes()/km);else best=Math.min(best,e.minutes()/e.km());
   if(km==Math.floor(km))best=Math.min(best,elapsedSegment(e,details.get(e.id()),(int)km)/km);
  }out.add(new Criterion(String.format(Locale.ROOT,"%s km",km==Math.floor(km)?Long.toString((long)km):Double.toString(km)),Double.isFinite(best)?pace/best:Double.NaN,Double.isFinite(best)?String.format(Locale.ROOT,"%.2f / %.2f min/km · GPS-pass/splitreferens",best,pace):"Ingen dokumenterad distans",1));}return out;
 }
 public static List<Criterion> enduranceCriteria(double average,double longest,double weekly,double distance,int runs,double continuity,double continuityGoal){return List.of(new Criterion("Veckovolym",runs==0?Double.NaN:average/weekly,String.format(Locale.ROOT,"%.1f / %.1f km",average,weekly),40),new Criterion("Långpass",runs==0?Double.NaN:longest/distance,String.format(Locale.ROOT,"%.1f / %.1f km",longest,distance),40),new Criterion("Kontinuitet",runs==0?Double.NaN:continuity/continuityGoal,String.format(Locale.ROOT,"%.0f / %.0f %%",100*continuity,100*continuityGoal),20));}
 public record DurabilityResult(Metric metric,List<Criterion> rows){}
 public static DurabilityResult durabilityCriteria(List<Engine.Event> events,Map<String,RunAnalysis.Detail> details,LocalDate now,double hours,double driftGoal,double paceGoal){
  List<double[]> candidates=new ArrayList<>();for(var e:events){if(!e.kind().equals("run")||!e.sensor()||e.day().isBefore(now.minusDays(179))||e.day().isAfter(now)||e.minutes()<90)continue;var d=details.get(e.id());if(d==null||!Double.isFinite(d.decoupling())||!Double.isFinite(d.sampledMinutes())||d.sampledMinutes()<e.minutes()*.8||!Double.isFinite(d.firstPace())||!Double.isFinite(d.secondPace())||d.firstPace()<=0||d.secondPace()<=0)continue;
   double duration=Math.min(e.minutes(),d.sampledMinutes()),t=Climb.clamp(duration/(hours*60)),q=Climb.clamp(1-Math.max(0,d.decoupling()-driftGoal)/20),speed=d.firstPace()/d.secondPace(),f=Climb.clamp(speed/paceGoal),age=java.time.temporal.ChronoUnit.DAYS.between(e.day(),now),fresh=Math.exp(-.002*Math.max(0,age-28));candidates.add(new double[]{t*q*f*fresh,t,q,f,duration,d.decoupling(),speed,fresh});}
  candidates.sort((a,b)->Double.compare(b[0],a[0]));if(candidates.isEmpty())return new DurabilityResult(new Metric(Double.NaN,0,"Puls-/fartdrift saknas"),List.of(new Criterion("Belastningstid",Double.NaN,"Underlag saknas",1),new Criterion("Aerob effektivitet",Double.NaN,"Underlag saknas",1),new Criterion("Bibehållen fart",Double.NaN,"Underlag saknas",1)));
  double[] a=candidates.get(0);double score=candidates.size()==1?a[0]:.7*a[0]+.3*candidates.get(1)[0];return new DurabilityResult(new Metric(score,candidates.size(),"Belastning × drift × fart × aktualitet · två bästa prov 70/30"),List.of(new Criterion("Belastningstid",a[1],String.format(Locale.ROOT,"%.1f / %.1f h",a[4]/60,hours),1),new Criterion("Aerob effektivitet",a[2],String.format(Locale.ROOT,"Drift %.1f %% · mål högst %.1f %%",a[5],driftGoal),1),new Criterion("Bibehållen fart",a[3],String.format(Locale.ROOT,"%.1f / %.1f %%",100*a[6],100*paceGoal),1)));
 }

 public record Metric(double value,int count,String detail){}
 public static Metric aerobic(List<Engine.Event> events,Map<String,String> labels,Map<String,Double> moving,LocalDate now,double goalPace){return aerobic(events,labels,moving,Map.of(),now,goalPace);}
 public static Metric aerobic(List<Engine.Event> events,Map<String,String> labels,Map<String,Double> moving,Map<String,Double> elevation,LocalDate now,double goalPace){
  // Compare within HR and distance/terrain bands. Older observations are fallback, not invented current performance.
  for(int days:new int[]{28,84,180,365}){
   Map<String,List<Double>> groups=new TreeMap<>();Set<String> seen=new HashSet<>();
   for(var e:events){if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(now.minusDays(days-1))||e.day().isAfter(now)||!Double.isFinite(e.hr())||e.hr()<125||e.hr()>135||e.km()<3||"Tempo/fartlek".equals(labels.get(e.id())))continue;
    Double m=moving.get(e.id());if(m==null||!Double.isFinite(m)||m<=0)continue;double p=m/e.km();if(p<2||p>20)continue;
    Double el=elevation.get(e.id());String terrain=el==null||!Double.isFinite(el)||el<0?"okänd":el/e.km()<=15?"flack":"kuperad";String dist=e.km()<6?"kort":e.km()<12?"medel":"lång";String hr=e.hr()<130?"125–129":"130–135";
    String tag=labels.getOrDefault(e.id(),"");String route=tag.startsWith("Pendling")?tag:"övrig";
    groups.computeIfAbsent(hr+"/"+dist+"/"+terrain+"/"+route,k->new ArrayList<>()).add(p);
   }
   List<Double> best=null;String key="";for(var en:groups.entrySet())if(en.getValue().size()>=3&&(best==null||en.getValue().size()>best.size())){best=en.getValue();key=en.getKey();}
   if(best!=null){double median=PerformanceTrends.median(best);return new Metric(Climb.clamp(goalPace/median),best.size(),String.format(Locale.ROOT,"Median %.2f min/km · %d dagar · %s · %d pass%s",median,days,key,best.size(),days>28?" · äldre referens":""));}
  }
  return new Metric(Double.NaN,0,"Minst tre jämförbara pulspass behövs; sökt upp till 365 dagar. Ingen VO₂max-mätning.");
 }
 public static Metric speed(List<Engine.Event> events,Map<String,RunAnalysis.Detail> details,LocalDate now,double goal5,double goal10){
  double five=Double.POSITIVE_INFINITY,ten=Double.POSITIVE_INFINITY;Set<String> seen=new HashSet<>();
  for(var e:events){if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(now.minusDays(83))||e.day().isAfter(now))continue;var r=LegacyRecords.fiveKm(e,details.get(e.id()));if(r!=null)five=Math.min(five,r.value());ten=Math.min(ten,elapsedSegment(e,details.get(e.id()),10));}
  int n=(Double.isFinite(five)?1:0)+(Double.isFinite(ten)?1:0);double score=(Double.isFinite(five)?Climb.clamp(goal5/five):0)+(Double.isFinite(ten)?Climb.clamp(goal10/ten):0);
  return new Metric(n>0?score/n:Double.NaN,n,"5 km: "+(Double.isFinite(five)?String.format(Locale.ROOT,"%.2f min",five):"saknas")+" · 10 km: "+(Double.isFinite(ten)?String.format(Locale.ROOT,"%.2f min",ten):"saknas")+" · "+n+"/2 distanser");
 }
 public static double elapsedSegment(Engine.Event e,RunAnalysis.Detail d,int km){
  double best=e.km()>=km&&e.km()<=km+.05&&e.minutes()>0?e.minutes():Double.POSITIVE_INFINITY;
  if(e.km()<km||d==null||d.splits()==null||d.sampledMinutes()<e.minutes()*.995)return best;
  double totalKm=0,totalTime=0;for(var s:d.splits()){if(!Double.isFinite(s.km())||!Double.isFinite(s.minutes())||s.km()<=0||s.minutes()<=0)return best;totalKm+=s.km();totalTime+=s.minutes();}
  if(Math.abs(totalKm-e.km())>Math.max(.05,e.km()*.02)||totalTime<e.minutes()*.995)return best;
  for(int i=0;i+km<=d.splits().size();i++){double t=0;boolean ok=true;for(int j=i;j<i+km;j++){var s=d.splits().get(j);if(Math.abs(s.km()-1)>.00001){ok=false;break;}t+=s.minutes();}if(ok)best=Math.min(best,t);}return best;
 }
 public static Metric durability(List<Engine.Event> events,Map<String,RunAnalysis.Detail> details,LocalDate now){
  // 24 hours is the requested benchmark. Duration is linear; no extrapolated claim of measured 24h capacity.
  // Quality is a transparent heuristic, 5% drift is a reference, not a physiological cut-off.
  List<Double> scores=new ArrayList<>();Set<String> seen=new HashSet<>();double longest=0;
  for(var e:events){if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(now.minusDays(179))||e.day().isAfter(now)||e.minutes()<90)continue;var d=details.get(e.id());if(d==null||!Double.isFinite(d.decoupling())||!Double.isFinite(d.sampledMinutes())||d.sampledMinutes()<e.minutes()*.8)continue;
   double duration=Math.min(e.minutes(),d.sampledMinutes());double quality=Climb.clamp(1-Math.max(0,d.decoupling()-5)/20);double age=java.time.temporal.ChronoUnit.DAYS.between(e.day(),now);double freshness=Math.exp(-.002*Math.max(0,age-28));scores.add(Climb.clamp(duration/1440)*quality*freshness);longest=Math.max(longest,duration);}
  scores.sort(Comparator.reverseOrder());double score=scores.isEmpty()?Double.NaN:scores.size()==1?scores.get(0):.7*scores.get(0)+.3*scores.get(1);
  return new Metric(score,scores.size(),scores.isEmpty()?"Ingen verifierad puls-/fartdrift under längre pass":String.format(Locale.ROOT,"24 h referens · längsta dokumenterade %.1f h · %d pass · %s",longest/60,scores.size(),scores.size()==1?"en observation":"två bästa belastningsprov"));
 }
 public static Metric endurance(double average,double longest,double weekly,double distance,int runs,double continuity){
  if(runs==0)return new Metric(Double.NaN,0,"Underlag saknas");return new Metric(.4*Climb.clamp(average/weekly)+.4*Climb.clamp(longest/distance)+.2*Climb.clamp(continuity),runs,String.format(Locale.ROOT,"%.1f/%.1f km per vecka · %.1f/%.1f km långpass · kontinuitet %.0f %%",average,weekly,longest,distance,continuity*100));
 }
 public static double knownScore(List<Climb.Factor> factors){double sum=0,w=0;for(var f:factors)if(Double.isFinite(f.fraction())){sum+=f.weight()*Climb.clamp(f.fraction());w+=f.weight();}return w>=50?sum/w:Double.NaN;}
 public static int priority(List<Climb.Factor> factors){int best=-1;double gap=0;for(int i=0;i<factors.size();i++){var f=factors.get(i);if(!Double.isFinite(f.fraction()))continue;double g=f.weight()*(1-Climb.clamp(f.fraction()));if(g>gap){gap=g;best=i;}}return best;}
 public static Metric endurance(double average,double longest,double weekly,double distance,int runs){return new Metric(runs==0?Double.NaN:(Climb.clamp(average/weekly)+Climb.clamp(longest/distance))/2,runs,String.format(Locale.ROOT,"%.1f/%.1f km per vecka · %.1f/%.1f km långpass",average,weekly,longest,distance));}
 public static int weakest(List<Metric> metrics){int best=-1;for(int i=0;i<metrics.size();i++){double v=metrics.get(i).value();if(Double.isFinite(v)&&(best<0||v<metrics.get(best).value()))best=i;}return best;}
}
