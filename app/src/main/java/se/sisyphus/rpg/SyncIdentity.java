package se.sisyphus.rpg;
import java.time.*;
import java.util.regex.*;
public final class SyncIdentity {
    private static final Pattern GPS=Pattern.compile("^gps:(.*Z):(.*Z)$");
    public static boolean health(Engine.Event e){return e.id().startsWith("hc|");}
    public static boolean sameSession(Engine.Event a,Engine.Event b){
        if(!a.kind().equals("run")||!b.kind().equals("run"))return false;
        if(a.id().equals(b.id()))return true;
        if(a.id().startsWith("strava|")&&b.id().startsWith("strava|"))return a.id().split("\\|",4)[1].equals(b.id().split("\\|",4)[1]);
        if(health(a)&&health(b)&&a.id().split("\\|",4)[1].equals(b.id().split("\\|",4)[1]))return true;
        Instant[] x=times(a.id()),y=times(b.id());if(x==null||y==null)return false;
        long lenA=Duration.between(x[0],x[1]).toMillis(),lenB=Duration.between(y[0],y[1]).toMillis();
        if(lenA<=0||lenB<=0)return false;
        Instant start=x[0].isAfter(y[0])?x[0]:y[0],end=x[1].isBefore(y[1])?x[1]:y[1];
        long overlap=Duration.between(start,end).toMillis();
        return overlap>=.8*Math.max(lenA,lenB)&&Math.abs(a.km()-b.km())<=Math.max(.3,.15*Math.max(a.km(),b.km()));
    }
    static Instant[] times(String id){try{if(id.startsWith("hc|")||id.startsWith("strava|")){String[] a=id.split("\\|",4);return new Instant[]{Instant.parse(a[2]),Instant.parse(a[3])};}Matcher m=GPS.matcher(id);if(m.matches())return new Instant[]{Instant.parse(m.group(1)),Instant.parse(m.group(2))};}catch(Exception ignored){}return null;}
}
