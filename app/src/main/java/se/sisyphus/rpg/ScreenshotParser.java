package se.sisyphus.rpg;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Conservative OCR interpretation. A human must confirm all inferred values. */
public final class ScreenshotParser {
    static final int FLAGS=Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE;
    static final String NUM="\\d+(?:[.,]\\d+)?";
    static Pattern pattern(String p){return Pattern.compile(p,FLAGS);}
    static String clean(String s){return s.replace('\u00a0',' ').replace('\u202f',' ').replace('×','x').replace('’','\'').replace('′','\'').replace('″','"');}
    static double number(String s){return Double.parseDouble(s.replace(',','.'));}
    static String match(String s,String regex){Matcher m=pattern(regex).matcher(s);return m.find()?m.group(1):"";}
    static boolean has(String s,String regex){return pattern(regex).matcher(s).find();}
    public record Run(String date,String km,String duration,String hr,String pace,String timeType){}
    public record Lift(String name,double kg,int reps){}
    public record Strength(String date,List<Lift> lifts){}
    public static String date(String text){
        String iso=match(text,"\\b(20\\d{2}-\\d{1,2}-\\d{1,2})\\b");
        if(!iso.isEmpty())try{return LocalDate.parse(iso).toString();}catch(Exception ignored){}
        Matcher m=pattern("\\b(\\d{1,2})[./](\\d{1,2})[./](20\\d{2})\\b").matcher(text);
        if(m.find())try{return LocalDate.of(Integer.parseInt(m.group(3)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(1))).toString();}catch(Exception ignored){}
        String[] months={"jan","feb","mar","apr","maj|may","jun","jul","aug","sep","okt|oct","nov","dec"};
        for(int i=0;i<months.length;i++){
            String month="(?:"+months[i]+")[\\p{L}.]*";
            Matcher a=pattern("\\b(\\d{1,2})\\s+"+month+"\\s*,?\\s*(20\\d{2})\\b").matcher(text);
            if(a.find())try{return LocalDate.of(Integer.parseInt(a.group(2)),i+1,Integer.parseInt(a.group(1))).toString();}catch(Exception ignored){}
            Matcher b=pattern("\\b"+month+"\\s+(\\d{1,2})\\s*,?\\s*(20\\d{2})\\b").matcher(text);
            if(b.find())try{return LocalDate.of(Integer.parseInt(b.group(2)),i+1,Integer.parseInt(b.group(1))).toString();}catch(Exception ignored){}
        }return "";
    }
    static String near(String[] lines,String label,String value){
        for(int i=0;i<lines.length;i++)if(has(lines[i],label)){
            String own=match(lines[i],value);if(!own.isEmpty())return own;
            for(int offset:new int[]{1,-1}){int j=i+offset;if(j>=0&&j<lines.length){String x=match(lines[j],value);if(!x.isEmpty())return x;}}
        }return "";
    }
    static String fmtTime(double seconds){long s=Math.round(seconds);return String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60);}
    public static double seconds(String time){
        String t=clean(time).trim().toLowerCase(Locale.ROOT);
        if(t.matches("\\d+:\\d{2}(?::\\d{2})?")){
            String[] a=t.split(":");double s=0;for(int i=0;i<a.length;i++){int v=Integer.parseInt(a[i]);if(i>0&&v>=60)throw new IllegalArgumentException("Ogiltig tid");s=s*60+v;}return s;
        }
        Matcher h=pattern("^(?:(\\d+)\\s*(?:h|tim(?:mar?)?))?\\s*(?:(\\d+)\\s*(?:m|min(?:uter?)?))?\\s*(?:(\\d+)\\s*(?:s|sek(?:under?)?))?$").matcher(t);
        if(h.matches()&&!t.isBlank()){return (h.group(1)==null?0:Integer.parseInt(h.group(1))*3600)+(h.group(2)==null?0:Integer.parseInt(h.group(2))*60)+(h.group(3)==null?0:Integer.parseInt(h.group(3)));}
        throw new IllegalArgumentException("Ange tid som HH:MM:SS eller MM:SS");
    }
    public static Run run(String raw){
        String s=clean(raw);String[] l=s.split("\\R");
        String km=near(l,"\\b(?:distans|distance)\\b","("+NUM+")\\s*km\\b");
        if(km.isEmpty())km=match(s,"(?m)^\\s*("+NUM+")\\s*km\\s*$");
        String pace=near(l,"(?:tempo|pace)","(\\d{1,2}[:']\\d{2})(?:\\s*\"?\\s*/\\s*km)?");
        if(pace.isEmpty())pace=match(s,"(\\d{1,2}[:']\\d{2})\\s*\"?\\s*/\\s*km");
        pace=pace.replace('\'',':');
        String timeRegex="(\\b\\d{1,3}:\\d{2}:\\d{2}\\b|\\b\\d{1,3}:\\d{2}\\b(?!\\s*/\\s*km)|\\b(?:\\d+\\s*(?:h|tim)\\s*)?\\d+\\s*(?:min|m)\\s*(?:\\d+\\s*(?:sek|s))?\\b)";
        String time=near(l,"(?:moving time|tid i rörelse|rörelsetid|aktivitetstid|aktiv tid)",timeRegex),type="";
        if(!time.isEmpty())type="Tid i rörelse";
        else {time=near(l,"(?:elapsed time|förfluten tid|total tid|total time)",timeRegex);if(!time.isEmpty())type="Total tid";}
        if(time.isEmpty()){time=near(l,"^\\s*(?:tid|time|duration|varaktighet)\\s*$",timeRegex);if(!time.isEmpty())type="Tid (kontrollera typ)";}
        try{if(!time.isEmpty())time=fmtTime(seconds(time));}catch(Exception e){time="";}
        String hr=near(l,"(?:medelpuls|genomsnittspuls|genomsnittlig puls|avg\\.? heart rate|average heart rate|avg\\.? hr)","(\\d{2,3})\\s*(?:bpm|slag/min|spm)?\\b");
        if(hr.isEmpty())hr=match(s,"(?m)^\\s*(\\d{2,3})\\s*bpm\\s*$");
        if(!hr.isEmpty()&&(Integer.parseInt(hr)<30||Integer.parseInt(hr)>240))hr="";
        return new Run(date(s),km,time,hr,pace,type);
    }
    static final Pattern SET=pattern("^(?:\\d+[.)]\\s*)?("+NUM+")\\s*(kg|kgs|lb|lbs)?\\s*(?:x|\\*|\\s)\\s*(\\d{1,4})\\s*(?:reps?|repetitioner)?\\s*$");
    static final Pattern REPS=pattern("^(\\d{1,4})\\s*(?:reps?|repetitioner)$");
    static final Pattern WEIGHT=pattern("^("+NUM+")\\s*(kg|kgs|lb|lbs)$");
    static boolean header(String x){return x.length()>=2&&x.length()<=100&&has(x,"[\\p{L}]")&&!has(x,"^(?:date|datum|fitnotes|workout|träning|today|idag|yesterday|igår|weight|vikt|reps|sets?|repetitioner|kg|lbs?|notes?|comments?|anteckningar|rest|vila|monday|tuesday|wednesday|thursday|friday|saturday|sunday|måndag|tisdag|onsdag|torsdag|fredag|lördag|söndag)\\b")&&!has(x,"\\d{1,2}:\\d{2}|20\\d{2}|\\b(?:kg|reps|set)\\b")&&!x.matches("^\\d.*");}
    static double kg(String v,String unit){return number(v)*(unit!=null&&unit.toLowerCase(Locale.ROOT).startsWith("lb")?.45359237:1);}
    public static Strength strength(String raw){
        String s=clean(raw);ArrayList<Lift> a=new ArrayList<>();String exercise="";Double pending=null;
        for(String line:s.split("\\R")){
            String x=line.trim();if(x.isEmpty())continue;
            Matcher set=SET.matcher(x),w=WEIGHT.matcher(x),r=REPS.matcher(x);
            if(set.matches()){if(!exercise.isEmpty()){double k=kg(set.group(1),set.group(2));int n=Integer.parseInt(set.group(3));if(k>=0&&k<=2000&&n>0)a.add(new Lift(exercise,k,n));}pending=null;}
            else if(w.matches())pending=kg(w.group(1),w.group(2));
            else if(r.matches()){if(pending!=null&&!exercise.isEmpty()){int n=Integer.parseInt(r.group(1));if(n>0&&pending<=2000)a.add(new Lift(exercise,pending,n));}pending=null;}
            else if(header(x)){exercise=x;pending=null;}
        }
        return new Strength(date(s),List.copyOf(a));
    }
    public static String rows(List<Lift> lifts){StringBuilder b=new StringBuilder();for(Lift l:lifts)b.append(l.name().replace(';',' ')).append("; ").append(l.kg()).append("; ").append(l.reps()).append('\n');return b.toString().trim();}
    public static List<Lift> editedRows(String text){
        ArrayList<Lift> list=new ArrayList<>();
        for(String row:text.split("\\R")){if(row.isBlank())continue;String[] a=row.split(";",-1);if(a.length!=3||a[0].isBlank())throw new IllegalArgumentException("En rad per set: övning; kg; reps");
            double kg=number(a[1].trim());int reps=Integer.parseInt(a[2].trim());if(!Double.isFinite(kg)||kg<0||kg>2000||reps<=0||reps>10000)throw new IllegalArgumentException("Kontrollera vikt och repetitioner");
            list.add(new Lift(a[0].trim(),kg,reps));}
        if(list.isEmpty())throw new IllegalArgumentException("Inga set att spara");return list;
    }
    static String key(String name,double kg,int reps){return name.trim().toLowerCase(Locale.ROOT)+"|"+Math.round(kg*1000)+"|"+reps;}
    public static List<FitNotesImport.SetRow> missingSets(List<FitNotesImport.SetRow> existing,LocalDate day,List<Lift> lifts){
        Map<String,Integer> counts=new HashMap<>();for(var s:existing)if(s.day().equals(day))counts.merge(key(s.exercise(),s.kg(),s.reps()),1,Integer::sum);
        ArrayList<FitNotesImport.SetRow> add=new ArrayList<>();for(Lift l:lifts){String k=key(l.name(),l.kg(),l.reps());int n=counts.getOrDefault(k,0);if(n>0)counts.put(k,n-1);else add.add(new FitNotesImport.SetRow(day,l.name(),"",l.kg(),l.reps(),0,"","","Skärmbild (bekräftad)"));}
        return add;
    }
    public static boolean likelyDuplicate(Engine.Event a,Engine.Event b){
        return a.kind().equals("run")&&b.kind().equals("run")&&a.day().equals(b.day())&&Math.abs(a.km()-b.km())<=.08&&Math.abs(a.minutes()-b.minutes())<=1;
    }
}
