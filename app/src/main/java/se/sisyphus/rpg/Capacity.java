package se.sisyphus.rpg;
import java.time.*;
import java.util.*;
public final class Capacity {
 private Capacity(){}
 public record Metric(double value,int count,String detail){}
 public static Metric aerobic(List<Engine.Event> events,Map<String,String> labels,Map<String,Double> moving,LocalDate now,double goalPace){
  List<Double> pace=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(var e:events){if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(now.minusDays(27))||e.day().isAfter(now)||e.hr()<125||e.hr()>135||!Double.isFinite(e.hr())||e.km()<3||e.km()>25||"Tempo/fartlek".equals(labels.get(e.id())))continue;Double m=moving.get(e.id());if(m==null||!Double.isFinite(m)||m<=0)continue;double p=m/e.km();if(p>=2&&p<=20)pace.add(p);}
  double median=PerformanceTrends.median(pace);return new Metric(pace.size()>=3?Climb.clamp(goalPace/median):Double.NaN,pace.size(),pace.size()>=3?String.format(Locale.ROOT,"Median %.2f min/km vid 125–135 bpm",median):"Minst 3 löppass med puls och rörelsetid behövs");
 }
 public static Metric speed(List<Engine.Event> events,Map<String,RunAnalysis.Detail> details,LocalDate now,double goal5,double goal10){
  double five=Double.POSITIVE_INFINITY,ten=Double.POSITIVE_INFINITY;Set<String> seen=new HashSet<>();
  for(var e:events){if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(now.minusDays(83))||e.day().isAfter(now))continue;var r=LegacyRecords.fiveKm(e,details.get(e.id()));if(r!=null)five=Math.min(five,r.value());if(e.km()>=10&&e.km()<=10.05&&e.minutes()>0)ten=Math.min(ten,e.minutes());}
  int n=(Double.isFinite(five)?1:0)+(Double.isFinite(ten)?1:0);double score=(Double.isFinite(five)?Climb.clamp(goal5/five):0)+(Double.isFinite(ten)?Climb.clamp(goal10/ten):0);
  return new Metric(n>0?score/n:Double.NaN,n,"5 km: "+(Double.isFinite(five)?String.format(Locale.ROOT,"%.2f min",five):"saknas")+" · 10 km: "+(Double.isFinite(ten)?String.format(Locale.ROOT,"%.2f min",ten):"saknas")+" · "+n+"/2 distanser");
 }
 public static Metric durability(List<Engine.Event> events,Map<String,RunAnalysis.Detail> details,LocalDate now){
  List<Double> values=new ArrayList<>();Set<String> seen=new HashSet<>();for(var e:events){if(!e.kind().equals("run")||!seen.add(e.id())||e.day().isBefore(now.minusDays(83))||e.day().isAfter(now)||e.minutes()<90)continue;var d=details.get(e.id());if(d!=null&&Double.isFinite(d.decoupling()))values.add(d.decoupling());}
  double v=PerformanceTrends.median(values);return new Metric(values.isEmpty()?Double.NaN:Climb.clamp(1-Math.max(0,v-5)/20),values.size(),values.isEmpty()?"Inga längre pass med tillräcklig puls- och GPS-täckning":String.format(Locale.ROOT,"Median fart/puls-drift %.1f %% · %d pass",v,values.size()));
 }
 public static Metric endurance(double average,double longest,double weekly,double distance,int runs){return new Metric(runs==0?Double.NaN:(Climb.clamp(average/weekly)+Climb.clamp(longest/distance))/2,runs,String.format(Locale.ROOT,"%.1f/%.1f km per vecka · %.1f/%.1f km långpass",average,weekly,longest,distance));}
 public static int weakest(List<Metric> metrics){int best=-1;for(int i=0;i<metrics.size();i++){double v=metrics.get(i).value();if(Double.isFinite(v)&&(best<0||v<metrics.get(best).value()))best=i;}return best;}
}
