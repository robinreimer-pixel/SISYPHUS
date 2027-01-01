import se.sisyphus.rpg.*;
import java.time.*;
import java.util.*;
public class LegacyTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS: "+m);}
 static Engine.Event run(String id,LocalDate d,double km,double min,double hr,boolean sensor){return new Engine.Event(id,d,"run",km,min,hr,0,0,sensor,"","");}
 static FitNotesImport.SetRow set(LocalDate d,double kg,int reps){return new FitNotesImport.SetRow(d,"Swing","",kg,reps,0,"","","");}
 public static void main(String[] args){
  LocalDate now=LocalDate.of(2027,1,1),d=now.minusDays(7);
  var a=run("a",d,5.02,25,130,true);var b=run("b",d,12,60,130,true);var c=run("c",now,4.4,22,130,true);
  check(LegacyRecords.fiveKm(a,null).value()==25,"whole GPS five kilometre record conservative elapsed time");
  check(LegacyRecords.fiveKm(b,null)==null&&LegacyRecords.fiveKm(c,null)==null,"no invented five kilometre time from summary pace");
  ArrayList<RunAnalysis.Split> splits=new ArrayList<>();for(int i=0;i<12;i++)splits.add(new RunAnalysis.Split(1,5,130));
  var detail=new RunAnalysis.Detail(60,60,5,5,130,130,0,0,splits);
  check(LegacyRecords.fiveKm(b,detail).value()==25,"five contiguous full kilometre splits");
  check(LegacyRecords.fiveKm(b,new RunAnalysis.Detail(60,50,5,5,130,130,0,0,splits))==null,"insufficient elapsed coverage rejected");
  var ss=List.of(set(d,8,25),set(d,12,8),set(now,12,10),set(now,8,27));
  var all=LegacyRecords.summarize(List.of(a,b,b,c),ss,Map.of("b",detail),d,now);
  check(all.longest().value()==12&&Math.abs(all.week().value()-17.02)<.00001,"records use unique runs, weekly sum");
  check(all.strength().get(0).kg()==12&&all.strength().get(0).reps()==10,"best set at highest weight");
  check(LegacyRecords.atEachWeight(ss,"Swing",d,now).get(1).reps()==27,"rep records at each weight");
  check(LegacyRecords.summarize(List.of(a,b,c),ss,Map.of(),now,now).longest().value()==4.4,"date filter applied");
  check(LegacyRecords.summarize(List.of(a,b,c),ss,Map.of(),now.plusDays(1),now.plusDays(7)).longest()==null,"missing data remains missing");
  List<Engine.Event> es=new ArrayList<>();Map<String,Double> time=new HashMap<>();for(int i=0;i<3;i++){var r=run("p"+i,now.minusDays(35+i),4.4,30,130,true);var q=run("q"+i,now.minusDays(i),4.4,26,130,true);es.add(r);es.add(q);time.put(r.id(),30.0);time.put(q.id(),26.0);}
  var ch=LegacyRecords.paceChange(es,Map.of(),time,now,4.4,"Pendling");check(ch!=null&&ch.seconds()<0&&ch.distanceOnly(),"aerobic period comparison uses comparable moving times");
  check(LegacyRecords.paceChange(es,Map.of(),Map.of(),now,4.4,"Pendling")==null,"no aerobic comparison without moving time");
 }
}
