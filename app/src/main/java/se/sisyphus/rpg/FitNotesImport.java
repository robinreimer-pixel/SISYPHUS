package se.sisyphus.rpg;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

public final class FitNotesImport {
    public record SetRow(LocalDate day,String exercise,String category,double kg,int reps,double distance,String distanceUnit,String time,String comment){}
    public record Export(List<SetRow> sets,int skipped){}
    static List<List<String>> csv(String text,char delimiter){
        ArrayList<List<String>> rows=new ArrayList<>();ArrayList<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false;
        for(int i=0;i<text.length();i++){char c=text.charAt(i);
            if(quoted){if(c=='"'){if(i+1<text.length()&&text.charAt(i+1)=='"'){cell.append('"');i++;}else quoted=false;}else cell.append(c);}
            else if(c=='"'&&cell.length()==0)quoted=true;
            else if(c==delimiter){row.add(cell.toString());cell.setLength(0);}
            else if(c=='\n'||c=='\r'){if(c=='\r'&&i+1<text.length()&&text.charAt(i+1)=='\n')i++;row.add(cell.toString());cell.setLength(0);if(row.stream().anyMatch(x->!x.isBlank()))rows.add(row);row=new ArrayList<>();}
            else cell.append(c);
        }
        if(quoted)throw new IllegalArgumentException("CSV innehåller ett oavslutat citat.");
        row.add(cell.toString());if(row.stream().anyMatch(x->!x.isBlank()))rows.add(row);return rows;
    }
    static String key(String s){return s.replace("\ufeff","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
    static int idx(List<String> h,String... names){for(String n:names)for(int i=0;i<h.size();i++)if(key(h.get(i)).equals(key(n)))return i;return -1;}
    static String value(List<String> r,int i){return i>=0&&i<r.size()?r.get(i).trim():"";}
    static double number(String s){if(s.isBlank())return 0;double v=Double.parseDouble(s.replace(',','.'));if(!Double.isFinite(v)||v<0)throw new IllegalArgumentException("Ogiltigt tal");return v;}
    public static Export parse(byte[] bytes){
        String text=new String(bytes,StandardCharsets.UTF_8);List<List<String>> rows=csv(text,',');if(rows.isEmpty())throw new IllegalArgumentException("Tom CSV");
        if(rows.get(0).size()==1)rows=csv(text,';');List<String> h=rows.get(0);
        int d=idx(h,"Date","Log Date"),e=idx(h,"Exercise","Exercise Name"),c=idx(h,"Category"),w=idx(h,"Weight","Weight (kg)","Weight (kgs)","Weight (lbs)"),u=idx(h,"Weight Unit","Unit"),r=idx(h,"Reps","Repetitions"),di=idx(h,"Distance"),du=idx(h,"Distance Unit"),t=idx(h,"Time","Duration"),n=idx(h,"Comment","Comments","Notes");
        if(d<0||e<0||r<0&&di<0&&t<0)throw new IllegalArgumentException("Inte ett igenkänt FitNotes tränings-CSV. Exportera Workout data, inte kroppsmått.");
        ArrayList<SetRow> out=new ArrayList<>();int skipped=0;
        for(int i=1;i<rows.size();i++){List<String> row=rows.get(i);try{
            LocalDate day=LocalDate.parse(value(row,d).replace('/','-'));String exercise=value(row,e);if(exercise.isBlank()||day.isAfter(LocalDate.now()))throw new IllegalArgumentException();
            double kg=number(value(row,w));String unit=value(row,u).toLowerCase(Locale.ROOT);
            if(unit.isBlank()&&w>=0&&key(h.get(w)).contains("lbs"))unit="lbs";
            if(unit.startsWith("lb")||unit.equals("pounds"))kg*=0.45359237;
            else if(kg>0&&!unit.isBlank()&&!Set.of("kg","kgs","kilogram","kilograms").contains(unit))throw new IllegalArgumentException("Okänd viktenhet");
            double rr=number(value(row,r));if(rr!=Math.floor(rr)||rr>100000)throw new IllegalArgumentException();
            double distance=number(value(row,di));String time=value(row,t);
            if(rr==0&&distance==0&&time.isBlank())throw new IllegalArgumentException();
            out.add(new SetRow(day,exercise,value(row,c),kg,(int)rr,distance,value(row,du),time,value(row,n)));
        }catch(Exception ex){skipped++;}}
        if(out.isEmpty()&&skipped>0)throw new IllegalArgumentException("Inga läsbara träningsrader ("+skipped+" avvisade).");
        return new Export(List.copyOf(out),skipped);
    }
}
