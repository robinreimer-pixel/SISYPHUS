import se.sisyphus.rpg.*;import java.time.*;import java.util.*;
public class CapacityTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS: "+m);}
 public static void main(String[] args){LocalDate d=LocalDate.of(2027,1,1);List<Engine.Event> runs=new ArrayList<>();Map<String,Double> times=new HashMap<>();for(int i=0;i<3;i++){String id="x"+i;runs.add(new Engine.Event(id,d.minusDays(i),"run",8,60,130,0,0,true,"",""));times.put(id,56.0);}
 check(Math.abs(Capacity.aerobic(runs,Map.of(),times,d,6).value()-6.0/7)<1e-8,"aerobic includes noncommute runs");
 check(Double.isNaN(Capacity.aerobic(runs,Map.of(),Map.of(),d,6).value()),"missing moving time not guessed");
 check(Double.isNaN(Capacity.speed(runs,Map.of(),d,25,50).value()),"speed requires recorded distance evidence");
 check(Capacity.weakest(List.of(new Capacity.Metric(Double.NaN,0,""),new Capacity.Metric(.4,1,""),new Capacity.Metric(.6,1,"")))==1,"unknown metric not classified as weakness");
 check(Capacity.endurance(45,30,90,60,5).value()==.5,"endurance benchmarks");
 check(Capacity.endurance(45,30,90,60,5,.5).value()==.5,"continuity benchmark");
 check(Math.abs(Capacity.knownScore(List.of(new Climb.Factor("a",60,.5,""),new Climb.Factor("b",40,Double.NaN,"")))-.5)<1e-8,"unknown is not zero");
 check(Double.isNaN(Capacity.knownScore(List.of(new Climb.Factor("a",40,.5,""),new Climb.Factor("b",60,Double.NaN,"")))),"low coverage suppressed");
 check(Capacity.priority(List.of(new Climb.Factor("strength",5,.2,""),new Climb.Factor("durability",25,.4,"")))==1,"ultra weighted priority");
 var e=new Engine.Event("long",d,"run",15,90,130,0,0,true,"","");var detail=new RunAnalysis.Detail(90,90,6,6,130,130,0,0,List.of());check(Math.abs(Capacity.durability(List.of(e),Map.of("long",detail),d).value()-90.0/1440)<1e-8,"90 minutes cannot equal 24h durability");
 check(Double.isNaN(Capacity.durability(List.of(e),Map.of(),d).value()),"missing drift unknown");
 }
}