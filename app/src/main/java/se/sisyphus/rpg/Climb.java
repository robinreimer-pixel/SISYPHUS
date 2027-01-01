package se.sisyphus.rpg;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
public final class Climb {
 private Climb(){}
 public record Goal(double kg,int reps,int sets){public Goal{if(!Double.isFinite(kg)||kg<=0||reps<1||sets<1)throw new IllegalArgumentException();}}
 public record Strength(double current,double best,LocalDate latest,LocalDate reached){}
 public record Factor(String name,double weight,double fraction,String detail){}
 public static double clamp(double x){return Math.max(0,Math.min(1,x));}
 public static Map<String,Goal> defaults(){Map<String,Goal> m=new LinkedHashMap<>();m.put("Kettlebell swing",new Goal(36,25,4));m.put("Kettlebellrodd",new Goal(40,10,4));m.put("Goblet squat",new Goal(20,5,4));m.put("Axelpress",new Goal(20,5,4));return m;}
 // No compensation between sets or between weight and reps.
 public static double session(List<FitNotesImport.SetRow> rows,Goal g){
  List<Double> scores=new ArrayList<>();for(var r:rows)if(r.reps()>0&&Double.isFinite(r.kg())&&r.kg()>=0)scores.add(clamp(r.kg()/g.kg())*clamp((double)r.reps()/g.reps()));
  scores.sort(Comparator.reverseOrder());double sum=0;for(int i=0;i<Math.min(g.sets(),scores.size());i++)sum+=scores.get(i);return clamp(sum/g.sets());
 }
 // Explicitly heuristic maintenance indicator, not measured strength loss.
 public static double retention(long days){return Math.exp(-.002*Math.max(0,Math.min(days,21)-14)-.004*Math.max(0,days-21));}
 public static Strength strength(List<FitNotesImport.SetRow> rows,String exercise,Goal g,LocalDate now){
  TreeMap<LocalDate,List<FitNotesImport.SetRow>> byDay=new TreeMap<>();for(var r:rows)if(r.exercise().equalsIgnoreCase(exercise)&&r.reps()>0&&!r.day().isAfter(now))byDay.computeIfAbsent(r.day(),k->new ArrayList<>()).add(r);
  double best=0,current=0;LocalDate reached=null;for(var en:byDay.entrySet()){double v=session(en.getValue(),g);best=Math.max(best,v);if(v>=.999999&&reached==null)reached=en.getKey();if(en.getKey().equals(byDay.lastKey()))current=v;}
  LocalDate latest=byDay.isEmpty()?null:byDay.lastKey();return new Strength(latest==null?0:current*retention(ChronoUnit.DAYS.between(latest,now)),best,latest,reached);
 }
 public static double score(List<Factor> factors){double s=0,w=0;for(var f:factors){w+=f.weight();if(Double.isFinite(f.fraction()))s+=f.weight()*clamp(f.fraction());}return w>0?s/w:0;}
 public static double coverage(List<Factor> factors){double s=0,w=0;for(var f:factors){w+=f.weight();if(Double.isFinite(f.fraction()))s+=f.weight();}return w>0?s/w:0;}
}
