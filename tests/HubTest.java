import se.sisyphus.rpg.*;import java.time.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class HubTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS: "+m);}
 static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
 public static void main(String[] args)throws Exception{
 LocalDate day=LocalDate.of(2026,1,1);
 String csv="Date,Exercise,Category,Weight,Weight Unit,Reps,Distance,Distance Unit,Time,Comment\r\n2026-01-01,Kettlebell swing,Legs,12,kg,10,,,,\"good, easy\"\r\n2026-01-01,Kettlebell swing,Legs,12,kg,10,,,,\"good, easy\"\r\n2026-01-01,Press,Shoulders,22.046226,lb,5,,,,\r\n";
 var fit=FitNotesImport.parse(bytes(csv));check(fit.sets().size()==3&&fit.skipped()==0,"FitNotes imports all sets including identical sets");check(Math.abs(fit.sets().get(2).kg()-10)<.001,"lb to kg conversion");check(fit.sets().get(0).comment().equals("good, easy"),"quoted CSV comments");
 var e1=new Engine.Event("1",day,"run",4.4,28,130,0,0,true,"","");var e2=new Engine.Event("2",day,"run",5.7,30,160,0,0,true,"","");
 var m=TrainingMetrics.window(List.of(e1,e2,e1),fit.sets(),Map.of("2","Tempo/fartlek"),Map.of("2",6),day,day);
 check(Math.abs(m.km()-10.1)<.0001&&m.runs()==2&&m.doubleDays()==1,"double run day and distance without duplicate");check(m.tempo()==1&&m.strengthDays()==1,"tempo and strength days counted");check(m.knownRpeLoad()==180&&m.rpeRuns()==1,"RPE load counts only known RPE");
 check(Math.abs(TrainingMetrics.plannedKm(5,25)-75.5)<.00001,"planned 4.4 + 5.7 commute and long run");check(TrainingMetrics.nextDistance(42).getAsInt()==45,"distance ladder"); 
 String gpx="<gpx xmlns='http://www.topografix.com/GPX/1/1' xmlns:g='http://www.garmin.com/xmlschemas/TrackPointExtension/v1'><trk><trkseg><trkpt lat='59.0' lon='17.0'><ele>10</ele><time>2026-01-01T10:00:00Z</time><extensions><g:TrackPointExtension><g:hr>130</g:hr></g:TrackPointExtension></extensions></trkpt><trkpt lat='59.001' lon='17.0'><ele>11</ele><time>2026-01-01T10:01:00Z</time><extensions><g:TrackPointExtension><g:hr>130</g:hr></g:TrackPointExtension></extensions></trkpt><trkpt lat='59.002' lon='17.0'><ele>12</ele><time>2026-01-01T10:02:00Z</time><extensions><g:TrackPointExtension><g:hr>150</g:hr></g:TrackPointExtension></extensions></trkpt></trkseg></trk></gpx>";
 var h=new Engine.Event("hc|abc|2026-01-01T10:00:00Z|2026-01-01T10:02:00Z",day,"run",.22,2,130,0,0,true,"","Garmin Connect");var event=GpsImport.parse(bytes(gpx));check(SyncIdentity.sameSession(h,event),"Health Connect and GPX deduplicate same timed run");check(!SyncIdentity.sameSession(h,e1),"manual sessions not falsely merged");var d=RunAnalysis.gpx(bytes(gpx),event);check(d.firstHr()==130&&d.secondHr()==140&&d.decoupling()>0,"GPX time-weighted half HR and drift");check(d.sampledMinutes()==2&&Math.abs(d.ascent()-2)<.01,"GPX sample duration and elevation");
 }
}
