import se.sisyphus.rpg.*;
import java.time.*;import java.util.*;
public class EngineTest {
 static LocalDate d=LocalDate.of(2026,12,31);
 static Engine.Event run(String id,boolean gps,double km,double time){return new Engine.Event(id,d,"run",km,time,140,0,0,gps,"","");}
 static Engine.Event misc(String id,String kind,double amount,double load){return new Engine.Event(id,d,kind,0,0,0,amount,load,false,"shoe","");}
 static boolean has(Engine.Result r,String id){return r.achievements().stream().anyMatch(a->a.id().equals(id));}
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);System.out.println("PASS: "+message);}
 public static void main(String[] args)throws Exception{
  var empty=Engine.evaluate(List.of(),d);check(empty.xp()==0&&empty.currentLevel()==1,"empty game starts at level 1");
  var r=Engine.evaluate(List.of(run("one",true,10,40)),d);check(has(r,"pace_10_240")&&has(r,"dist_10"),"10 km at 4:00 Ferrari and 10km achievement");
  var slow=Engine.evaluate(List.of(run("two",true,10,40.5)),d);check(!has(slow,"pace_10_240"),"slower run does not unlock Ferrari");
  var m=Engine.evaluate(List.of(run("manual",false,10,40)),d);check(!has(m,"pace_10_240")&&!has(m,"dist_10")&&has(m,"manual_1")&&m.xp()<r.xp(),"manual run has lower XP and no verified achievements");
  ArrayList<Engine.Event> events=new ArrayList<>();for(int i=0;i<25;i++)events.add(run("m"+i,false,2,15));var myth=Engine.evaluate(events,d);check(has(myth,"manual_25"),"25 manual runs unlock Mythomaniac");
  var later=Engine.evaluate(List.of(run("one",true,10,40)),d.plusDays(30));check(later.stats()[0]<r.stats()[0]&&later.xp()==r.xp()&&has(later,"pace_10_240"),"detraining reduces stats but preserves XP and achievements");
  var rest=Engine.evaluate(List.of(run("one",true,10,40),new Engine.Event("rest",d.plusDays(1),"rest",0,0,0,0,0,false,"","")),d.plusDays(1));check(rest.fatigue()<r.fatigue(),"rest reduces fatigue");
  var strength=Engine.evaluate(List.of(misc("kb","strength",100,12)),d);check(strength.stats()[2]>0,"strength sessions update strength stat");
  var chef=Engine.evaluate(List.of(misc("food","food",500,0),misc("food2","food",500,0)),d);check(has(chef,"protein_1000"),"Chef at cumulative 1000 g protein");
  check(has(Engine.evaluate(List.of(misc("retire","retire",750,0)),d),"shoe_750"),"shoe disposal at 750 km");
  check(Engine.distances(310).contains(310),"distance milestones extend beyond 300km");
  check(Engine.evaluate(List.of(run("one",true,10,40),run("one",true,10,40)),d).totalKm()==10,"duplicate ID not double counted");
  String gpx="<gpx xmlns='http://www.topografix.com/GPX/1/1'><trk><trkseg><trkpt lat='59.0' lon='17.0'><time>2026-01-01T10:00:00Z</time></trkpt><trkpt lat='59.01' lon='17.0'><time>2026-01-01T10:07:00Z</time></trkpt></trkseg></trk></gpx>";
  var imported=GpsImport.parse(gpx.getBytes(java.nio.charset.StandardCharsets.UTF_8));check(imported.km()>1.1&&imported.km()<1.2&&imported.minutes()==7&&imported.sensor(),"GPX file distance and duration");
  try{GpsImport.parse("<!DOCTYPE x [<!ENTITY z SYSTEM 'file:///etc/passwd'>]><x>&z;</x>".getBytes());throw new AssertionError("unsafe XML accepted");}catch(IllegalArgumentException ex){System.out.println("PASS: external XML entities rejected");}
 }
}
