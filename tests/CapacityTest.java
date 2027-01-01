import se.sisyphus.rpg.*;import java.time.*;import java.util.*;
public class CapacityTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS: "+m);}
 public static void main(String[] args){LocalDate d=LocalDate.of(2027,1,1);List<Engine.Event> runs=new ArrayList<>();Map<String,Double> times=new HashMap<>();for(int i=0;i<3;i++){String id="x"+i;runs.add(new Engine.Event(id,d.minusDays(i),"run",8,60,130,0,0,true,"",""));times.put(id,56.0);}
 check(Math.abs(Capacity.aerobic(runs,Map.of(),times,d,6).value()-6.0/7)<1e-8,"aerobic includes noncommute runs");
 check(Double.isNaN(Capacity.aerobic(runs,Map.of(),Map.of(),d,6).value()),"missing moving time not guessed");
 check(Double.isNaN(Capacity.speed(runs,Map.of(),d,25,50).value()),"speed requires recorded distance evidence");
 check(Capacity.weakest(List.of(new Capacity.Metric(Double.NaN,0,""),new Capacity.Metric(.4,1,""),new Capacity.Metric(.6,1,"")))==1,"unknown metric not classified as weakness");
 check(Capacity.endurance(45,30,90,60,5).value()==.5,"endurance benchmarks");
 }
}