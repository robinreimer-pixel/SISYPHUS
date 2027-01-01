package se.sisyphus.rpg;
import java.time.*;
import java.util.*;
public final class Capacity {
 private Capacity(){}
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
