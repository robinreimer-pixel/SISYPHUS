package se.sisyphus.rpg;

import java.time.*;
import java.util.*;

public final class LegacyRecords {
    private LegacyRecords(){}
    public record Record(String name,double value,LocalDate day,String source,String eventId){}
    public record StrengthRecord(String exercise,double kg,int reps,LocalDate day){}
    public record Summary(Record longest,Record week,Record fiveKm,Record backyard,List<StrengthRecord> strength){}
    static boolean within(LocalDate d,LocalDate from,LocalDate to){return !d.isBefore(from)&&!d.isAfter(to);}
    static Record higher(Record old,Record next){return old==null||next.value()>old.value()+1e-8||Math.abs(next.value()-old.value())<1e-8&&next.day().isBefore(old.day())?next:old;}
    static Record faster(Record old,Record next){return old==null||next.value()<old.value()-1e-8||Math.abs(next.value()-old.value())<1e-8&&next.day().isBefore(old.day())?next:old;}
    public static Record fiveKm(Engine.Event e,RunAnalysis.Detail detail){
        if(!e.kind().equals("run")||!e.sensor()||e.km()<5||e.minutes()<=0)return null;
        Record best=null;
        // A whole GPS run slightly longer than 5 km gives a conservative elapsed-time estimate.
        if(e.km()<=5.05)best=new Record("5 km",e.minutes(),e.day(),"Helt GPS-pass 5,00–5,05 km · totaltid",e.id());
        // Only use fully covered, contiguous kilometre splits; not a true rolling GPS best effort.
        if(detail==null||detail.splits()==null||detail.sampledMinutes()<e.minutes()*.995)return best;
        var splits=detail.splits();double totalKm=0,totalTime=0;
        for(var s:splits){if(!Double.isFinite(s.km())||!Double.isFinite(s.minutes())||s.km()<=0||s.minutes()<=0)return best;totalKm+=s.km();totalTime+=s.minutes();}
        if(Math.abs(totalKm-e.km())>Math.max(.05,e.km()*.02)||totalTime<e.minutes()*.995)return best;
        for(int i=0;i+5<=splits.size();i++){double time=0;boolean valid=true;for(int j=i;j<i+5;j++){var s=splits.get(j);if(Math.abs(s.km()-1)>.00001){valid=false;break;}time+=s.minutes();}
            if(valid&&time>0)best=faster(best,new Record("5 km",time,e.day(),"Fem hela GPS-kilometersplitar · uppskattad totaltid",e.id()));
        }
        return best;
    }
    public static Summary summarize(List<Engine.Event> events,List<FitNotesImport.SetRow> sets,Map<String,RunAnalysis.Detail> details,LocalDate from,LocalDate to){
        Record longest=null,week=null,five=null,yards=null;TreeMap<LocalDate,Double> weeks=new TreeMap<>();Set<String> seen=new HashSet<>();
        for(var e:events){
            if(!within(e.day(),from,to)||!seen.add(e.id()))continue;
            if(e.kind().equals("run")&&e.km()>0&&Double.isFinite(e.km())){
                longest=higher(longest,new Record("Längsta löppass",e.km(),e.day(),"Registrerad distans",e.id()));
                weeks.merge(e.day().with(DayOfWeek.MONDAY),e.km(),Double::sum);
                Record f=fiveKm(e,details.get(e.id()));if(f!=null)five=faster(five,f);
            }else if(e.kind().equals("race")&&e.amount()>0&&Double.isFinite(e.amount()))yards=higher(yards,new Record("Backyard",e.amount(),e.day(),"Registrerat tävlingsresultat",e.id()));
        }
        for(var en:weeks.entrySet())week=higher(week,new Record("Högsta veckovolym",en.getValue(),en.getKey(),"Kalendervecka inom valt urval",""));
        TreeMap<String,StrengthRecord> top=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(var s:sets)if(within(s.day(),from,to)&&s.reps()>0&&Double.isFinite(s.kg())&&s.kg()>=0){
            var x=new StrengthRecord(s.exercise(),s.kg(),s.reps(),s.day());var old=top.get(x.exercise());
            if(old==null||x.kg()>old.kg()+1e-8||Math.abs(x.kg()-old.kg())<1e-8&&(x.reps()>old.reps()||x.reps()==old.reps()&&x.day().isBefore(old.day())))top.put(x.exercise(),x);
        }
        return new Summary(longest,week,five,yards,List.copyOf(top.values()));
    }
    public static List<StrengthRecord> atEachWeight(List<FitNotesImport.SetRow> sets,String exercise,LocalDate from,LocalDate to){
        TreeMap<Double,StrengthRecord> best=new TreeMap<>(Comparator.reverseOrder());
        for(var s:sets)if(s.exercise().equalsIgnoreCase(exercise)&&within(s.day(),from,to)&&s.reps()>0&&Double.isFinite(s.kg())&&s.kg()>=0){
            var old=best.get(s.kg());if(old==null||s.reps()>old.reps()||s.reps()==old.reps()&&s.day().isBefore(old.day()))best.put(s.kg(),new StrengthRecord(s.exercise(),s.kg(),s.reps(),s.day()));
        }
        return List.copyOf(best.values());
    }
    public record PaceChange(double seconds,int recent,int previous,boolean distanceOnly){}
    public static PaceChange paceChange(List<Engine.Event> events,Map<String,String> labels,Map<String,Double> moving,LocalDate now,double distance,String route){
        List<Double> a=new ArrayList<>(),b=new ArrayList<>(),ap=new ArrayList<>(),bp=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(var e:events){
            if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||!within(e.day(),now.minusDays(55),now)||e.hr()<125||e.hr()>135||!Double.isFinite(e.hr())||Math.abs(e.km()-distance)>.30)continue;
            Double min=moving.get(e.id());if(min==null||!Double.isFinite(min)||min<=0)continue;double p=min/e.km();if(p<2||p>20)continue;
            boolean recent=!e.day().isBefore(now.minusDays(27));String tag=labels.getOrDefault(e.id(),"Ej klassificerat");
            if(tag.equals(route))(recent?a:b).add(p);else if(tag.isEmpty()||tag.equals("Ej klassificerat"))(recent?ap:bp).add(p);
        }
        boolean proxy=a.isEmpty()&&b.isEmpty();if(proxy){a=ap;b=bp;}
        if(a.size()<3||b.size()<3)return null;
        return new PaceChange((PerformanceTrends.median(a)-PerformanceTrends.median(b))*60,a.size(),b.size(),proxy);
    }
}
