import se.sisyphus.rpg.*;
import java.time.*;
import java.util.*;
public class PerformanceTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS: "+m);}
 static Engine.Event run(String id,LocalDate d,double km,double min,double hr,boolean sensor){return new Engine.Event(id,d,"run",km,min,hr,0,0,sensor,"","");}
 static FitNotesImport.SetRow set(LocalDate d,String n,double kg,int reps){return new FitNotesImport.SetRow(d,n,"",kg,reps,0,"","","");}
 public static void main(String[] args){
  LocalDate now=LocalDate.of(2027,1,1), d=now.minusDays(14);String route="Pendling till jobbet – lugnt";
  List<Engine.Event> events=List.of(run("a",d,4.4,30,130,true),run("b",d.plusDays(7),4.4,29,130,true),run("c",now,4.4,22,150,true),run("d",now,5.7,30,130,true),run("e",now,4.4,24,130,false),run("f",now,4.4,24,130,true));
  var trend=PerformanceTrends.aerobic(events,Map.of("a",route,"b",route,"f","Tempo/fartlek"),Map.of("a",28.0),now,4.4,route);
  check(trend.runs()==2&&!trend.distanceOnly(),"aerobic tagged route excludes tempo, other distances and pulse outside range");
  check(Math.abs(trend.samples().get(0).value()-28.0/4.4)<.00001,"aerobic uses moving time when available");
  var proxy=PerformanceTrends.aerobic(events,Map.of("f","Tempo/fartlek"),Map.of(),now,4.4,route);
  check(proxy.distanceOnly()&&proxy.runs()==2,"unclassified distance matches explicitly identified");
  check(PerformanceTrends.aerobic(events,Map.of(),Map.of(),now,10,route).samples().isEmpty(),"missing comparison remains empty");
  check(PerformanceTrends.median(List.of(1.0,3.0,2.0,4.0))==2.5,"median even count");
  var strength=PerformanceTrends.strength(List.of(set(d,"Swing",8,15),set(d,"Swing",12,8),set(now,"Swing",12,10),set(now,"Swing",12,12),set(now,"Other",40,50)),"Swing",d,now);
  check(strength.referenceKg()==12&&strength.weight().size()==2,"strength tracks exercise and latest max load");
  check(strength.reps().get(0).value()==8&&strength.reps().get(1).value()==12,"rep progression compares best set at same weight");
  check(PerformanceTrends.strength(Collections.emptyList(),"Swing",d,now).weight().isEmpty(),"empty strength data is not invented");
 }
}
