package se.sisyphus.rpg;

import java.time.*;
import java.util.*;

public final class PerformanceTrends {
    private PerformanceTrends(){}
    public record Sample(LocalDate day,double value,int count){}
    public record Aerobic(List<Sample> samples,boolean distanceOnly,int runs){}
    public record Strength(List<Sample> weight,List<Sample> reps,double referenceKg){}
    public static double median(List<Double> values){
        if(values.isEmpty())return Double.NaN;
        ArrayList<Double> v=new ArrayList<>(values);Collections.sort(v);
        int n=v.size();return n%2==0?(v.get(n/2-1)+v.get(n/2))/2:v.get(n/2);
    }
    public static Aerobic aerobic(List<Engine.Event> events,Map<String,String> labels,Map<String,Double> moving,LocalDate now,double distance,String route){
        LocalDate from=now.with(DayOfWeek.MONDAY).minusWeeks(11);
        TreeMap<LocalDate,List<Double>> tagged=new TreeMap<>(), candidates=new TreeMap<>();
        Set<String> seen=new HashSet<>();
        for(Engine.Event e:events){
            if(!e.kind().equals("run")||!e.sensor()||!seen.add(e.id())||e.day().isBefore(from)||e.day().isAfter(now)||e.hr()<125||e.hr()>135||!Double.isFinite(e.hr())||Math.abs(e.km()-distance)>.30)continue;
            double min=moving.getOrDefault(e.id(),e.minutes());if(!Double.isFinite(min)||min<=0||e.km()<=0)continue;
            double pace=min/e.km();if(pace<2||pace>20)continue;
            String label=labels.getOrDefault(e.id(),"Ej klassificerat");LocalDate week=e.day().with(DayOfWeek.MONDAY);
            if(label.equals(route))tagged.computeIfAbsent(week,k->new ArrayList<>()).add(pace);
            else if(label.isEmpty()||label.equals("Ej klassificerat"))candidates.computeIfAbsent(week,k->new ArrayList<>()).add(pace);
        }
        // Never mix different route categories or known tempo runs.
        boolean proxy=tagged.isEmpty();Map<LocalDate,List<Double>> chosen=proxy?candidates:tagged;
        List<Sample> out=new ArrayList<>();int n=0;for(var entry:chosen.entrySet()){out.add(new Sample(entry.getKey(),median(entry.getValue()),entry.getValue().size()));n+=entry.getValue().size();}
        return new Aerobic(Collections.unmodifiableList(out),proxy,n);
    }
    public static Strength strength(List<FitNotesImport.SetRow> rows,String exercise,LocalDate from,LocalDate to){
        TreeMap<LocalDate,List<FitNotesImport.SetRow>> byDay=new TreeMap<>();
        for(var r:rows)if(r.exercise().equalsIgnoreCase(exercise)&&r.reps()>0&&Double.isFinite(r.kg())&&r.kg()>=0&&!r.day().isBefore(from)&&!r.day().isAfter(to))byDay.computeIfAbsent(r.day(),k->new ArrayList<>()).add(r);
        if(byDay.isEmpty())return new Strength(Collections.emptyList(),Collections.emptyList(),Double.NaN);
        double ref=0;for(var r:byDay.lastEntry().getValue())ref=Math.max(ref,r.kg());
        List<Sample> weights=new ArrayList<>(),reps=new ArrayList<>();
        for(var en:byDay.entrySet()){double kg=0;int bestReps=0;for(var r:en.getValue()){kg=Math.max(kg,r.kg());if(Math.abs(r.kg()-ref)<.001)bestReps=Math.max(bestReps,r.reps());}
            weights.add(new Sample(en.getKey(),kg,en.getValue().size()));if(bestReps>0)reps.add(new Sample(en.getKey(),bestReps,1));
        }
        return new Strength(Collections.unmodifiableList(weights),Collections.unmodifiableList(reps),ref);
    }
}
