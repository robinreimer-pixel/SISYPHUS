import se.sisyphus.rpg.*;
import java.time.*;
import java.util.*;
public class ScreenshotTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS: "+m);}
 public static void main(String[] args){
  var r=ScreenshotParser.run("Distans\n13,50 km\nTempo\n5:17 /km\nTid i rörelse\n1:11:20\nMedelpuls\n160 bpm\n31 dec 2026");
  check(r.km().equals("13,50")&&r.duration().equals("1:11:20")&&r.hr().equals("160")&&r.date().equals("2026-12-31"),"OCR Swedish run summary");
  var en=ScreenshotParser.run("Distance 10.00 km\nMoving Time 40:00\nAverage Heart Rate 150 bpm\nDec 31, 2026");
  check(en.duration().equals("0:40:00")&&en.km().equals("10.00")&&en.date().equals("2026-12-31"),"OCR English run summary");
  check(ScreenshotParser.run("5:17 /km\n10 km").duration().isEmpty(),"pace not silently assumed to be duration");
  var s=ScreenshotParser.strength("FitNotes\n2026-12-31\nKettlebell Swing\n12 kg x 10\n12 kg x 10\nPress\n8 kg\n5 reps");
  check(s.lifts().size()==3&&s.lifts().get(2).name().equals("Press")&&s.lifts().get(2).reps()==5,"FitNotes sets and repeated sets");
  var list=ScreenshotParser.editedRows(ScreenshotParser.rows(s.lifts()));check(list.equals(s.lifts()),"editable set rows round trip");
  var day=LocalDate.parse("2026-12-31");var added=ScreenshotParser.missingSets(List.of(),day,list);check(added.size()==3&&ScreenshotParser.missingSets(added,day,list).isEmpty(),"repeated screenshot not double counted");
  check(ScreenshotParser.missingSets(added.subList(0,1),day,list).size()==2,"identical set multiplicities preserved");
  check(ScreenshotParser.seconds("1:11:20")==4280,"duration exact");
 }
}
