package se.sisyphus.rpg;
import java.time.*;
import java.util.*;
public final class TrainingMetrics {
    public record Window(double km,double minutes,double longest,int runs,int runDays,int doubleDays,int tempo,int strengthDays,double knownRpeLoad,int rpeRuns){}
    public static Window window(List<Engine.Event> events,List<FitNotesImport.SetRow> sets,Map<String,String> labels,Map<String,Integer> rpe,LocalDate from,LocalDate to){
        double km=0,min=0,longest=0,load=0;int runs=0,tempo=0,known=0;Map<LocalDate,Integer> days=new HashMap<>();Set<LocalDate> strength=new HashSet<>();Set<String> seen=new HashSet<>();
        for(Engine.Event e:events){if(e.day().isBefore(from)||e.day().isAfter(to)||!seen.add(e.id()))continue;if(e.kind().equals("run")){km+=e.km();min+=e.minutes();longest=Math.max(longest,e.km());runs++;days.merge(e.day(),1,Integer::sum);String type=labels.getOrDefault(e.id(),"");if(type.equals("Tempo/fartlek"))tempo++;int r=rpe.getOrDefault(e.id(),0);if(r>=1&&r<=10){load+=r*e.minutes();known++;}}else if(e.kind().equals("strength"))strength.add(e.day());}
        for(FitNotesImport.SetRow s:sets)if(!s.day().isBefore(from)&&!s.day().isAfter(to)&&s.reps()>0)strength.add(s.day());
        return new Window(km,min,longest,runs,days.size(),(int)days.values().stream().filter(n->n>=2).count(),tempo,strength.size(),load,known);
    }
    public static int[] DISTANCES={21,25,28,30,35,40,42,45,48,50,52,55,58,60};
    public static double plannedKm(int workdays,double longRun){return workdays*(4.4+5.7)+longRun;}
    public static OptionalInt nextDistance(double longest){return Arrays.stream(DISTANCES).filter(x->x>longest+.01).findFirst();}
}
