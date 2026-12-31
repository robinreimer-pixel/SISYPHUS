package se.sisyphus.rpg;

import java.time.*;
import java.util.*;

/** Deterministic game model, NOT a clinical prediction of physiology. */
public final class Engine {
    public static final String[] STATS={"Endurance","Dexterity","Strength","Constitution","Gut tolerance"};
    // Illustrative time constants in days. Not individually validated.
    static final double[] TAU={42,35,60,70,30};
    public record Event(String id, LocalDate day, String kind, double km, double minutes, double hr, double amount, double load, boolean sensor, String gear, String note) {}
    public record Achievement(String id, String title, String text, int xp, String category) {}
    public record Result(double[] stats, double fatigue, long xp, int currentLevel, List<Achievement> achievements, double totalKm, double longest, int manualRuns, double protein, int yards) {}
    static double sat(double v) { return 100*(1-Math.exp(-Math.max(0,v)/100)); }
    static void unlock(Map<String,Achievement> a,String id,String title,String text,int xp,String category){a.putIfAbsent(id,new Achievement(id,title,text,xp,category));}
    static final int[] MILESTONES={1,2,3,4,5,6,7,8,9,10,12,15,20,21,25,28,30,35,40,42,45,48,50,52,55,58,60,65};
    public static List<Integer> distances(double km) {
        ArrayList<Integer> r=new ArrayList<>(); for(int i:MILESTONES)if(km>=i)r.add(i);
        for(int i=70;i<=km;i+=5)r.add(i); return r;
    }
    static String distanceTitle(int d){return switch(d){case 1->"The First Mistake";case 5->"Against Medical Advice (Not Really)";case 10->"Double Digits";case 21->"Halfway to Stupidity";case 42->"The 42 Kilometre Incident";case 50->"Marathon? That's Cute.";case 60->"Beyond Common Sense";case 100->"Transportation Malfunction";case 200->"Regional Threat";case 300->"Geographical Phenomenon";default->"The Incident at Kilometer "+d;};}
    static String distanceText(int d){return switch(d){case 1->"New achievement! You moved one kilometre under your own power. Humanity trembles.";case 5->"There were several opportunities to go home. You ignored all of them.";case 10->"Your legs have requested independent legal representation.";case 21->"This was a perfectly respectable distance. Naturally, you want to make it worse.";case 42->"The system has identified a serious misunderstanding of the word hobby.";case 50->"You ran past the sensible finish line. The finish line is taking this personally.";case 60->"Your recreational activities now require logistics normally associated with a small military operation.";case 100->"You are no longer exercising. You are migrating.";case 200->"The local transportation authority would like a word.";case 300->"The system has stopped tracking you as a person and started tracking you as weather.";default->new String[]{"The system checked the map twice. It remains deeply unhappy with your decisions.","Your feet have initiated collective bargaining.","Another milestone. Another opportunity for your family to question your judgement.","You could have stopped. The system was even going to be nice about it."}[Math.floorMod(d,4)];};}
    static void manualAchievement(Map<String,Achievement> a,int count){int[] n={1,5,10,25,50,100};String[] t={"Trust Me, Bro","Suspicious Activity","Professional Storyteller","The Mythomaniac","Source: Yourself","The Fictional Athlete"};String[] msg={"You claim to have been running. Fascinating. The system has received absolutely no evidence of this.","Five undocumented runs? What exactly are you doing out there? Running from the authorities?","Your imagination is developing considerably faster than your cardiovascular system.","TWENTY-FIVE undocumented runs?! Did you actually run these, or are we just writing a fantasy novel now?","The system reviewed the evidence. All of it appears to be you saying things.","Congratulations! You are an exceptionally accomplished athlete in a universe that exists exclusively inside your own head."};for(int i=0;i<n.length;i++)if(count>=n[i])unlock(a,"manual_"+n[i],t[i],msg[i],i<3?5:1,"Evidence");}
    public static Result evaluate(Collection<Event> input, LocalDate today){
        List<Event> events=new ArrayList<>(input);events.sort(Comparator.comparing(Event::day).thenComparing(Event::id));
        double[] s=new double[STATS.length];double fatigue=0,total=0,longest=0,protein=0,swings=0;long xp=0;int manual=0,runCount=0,kb=0,rest=0,yards=0;LocalDate last=events.isEmpty()?today:events.get(0).day();Map<String,Achievement>a=new LinkedHashMap<>();Set<String> seen=new HashSet<>();Map<LocalDate,Integer> byDay=new HashMap<>();
        for(Event e:events){if(e.day().isAfter(today)||!seen.add(e.id()))continue;long days=Math.max(0,java.time.temporal.ChronoUnit.DAYS.between(last,e.day()));for(int j=0;j<s.length;j++)s[j]*=Math.exp(-days/TAU[j]);fatigue*=Math.exp(-days/3.0);last=e.day();
            switch(e.kind()){
                case "run" -> {double q=e.sensor()?1:0.1;double confidence=e.sensor()?1:0.65;double km=e.km(); if(km<=0||e.minutes()<=0)break;total+=km;longest=Math.max(longest,km);runCount++;xp+=Math.round(10*km*q);if(!e.sensor())manual++;manualAchievement(a,manual);double pace=e.minutes()/km;double volume=Math.min(100,km)*confidence;double fast=Math.max(0,Math.min(1,(6.5-pace)/2.5));s[0]+=volume*1.1;s[1]+=volume*(0.25+0.9*fast);s[3]+=volume*(0.5+0.5*Math.min(2,km/25));fatigue+=volume*(0.6+fast*0.7);if(e.sensor()){
                    for(int d:distances(km))unlock(a,"dist_"+d,distanceTitle(d),distanceText(d),d*10,"Distance");
                    if(km>=42.195)unlock(a,"marathon","The Marathoner","Humanity invented wheels for a reason.",750,"Distance");
                    for(int d:new int[]{1,5,10,21,42})for(int p:new int[]{360,330,300,270,240,225,210,195,180})if(km>=d&&pace*60<=p+1e-8){String label=String.format(Locale.ROOT,"%d:%02d",p/60,p%60);unlock(a,"pace_"+d+"_"+p,d==10&&p==240?"You're a Ferrari!":d+" km / "+label,"Congratulations. "+(p<=240?"You have upgraded from agricultural machinery to an Italian sports car. Maintenance costs may vary.":"The system is concerned that your legs are becoming self-propelled."),d*20+(360-p),"Speed");}
                }int dayRuns=byDay.merge(e.day(),1,Integer::sum);if(dayRuns>=2)unlock(a,"double","Against All Common Sense","You escaped the first encounter and voluntarily returned for a second. Fascinating.",100,"Training");
                }
                case "strength" -> {kb++;swings+=e.amount();double dose=Math.min(35,Math.sqrt(Math.max(0,e.amount()*e.load()))/2.5);s[2]+=dose;fatigue+=dose*0.6;xp+=Math.round(dose*4);for(int m:new int[]{1,10,25,50,100,250,500,1000})if(kb>=m)unlock(a,"kb_"+m,m==100?"Gravity's Nemesis":"Heavy Metal: "+m,"Your ongoing dispute with gravity has reached "+m+" recorded encounters. Gravity remains unimpressed.",m*3,"Strength");for(int m:new int[]{100,1000,5000,10000,25000,50000})if(swings>=m)unlock(a,"reps_"+m,"The Iron Accountant","You registered "+m+" repetitions. Somewhere, a kettlebell is applying for witness protection.",m/20,"Strength");}
                case "food" -> {protein+=e.amount();for(int m:new int[]{100,1000,5000,10000,50000})if(protein>=m)unlock(a,"protein_"+m,m==1000?"Chef!":"The Protein Ledger: "+m,"Apparently muscles require building materials. The system thanks you for filing the paperwork.",25,"Nutrition");}
                case "fuel" -> {s[4]+=Math.min(12,e.amount()/15);xp+=10;unlock(a,"fuel","Liquid Gold","You have decided that your stomach also needs a training programme. It was not consulted.",50,"Nutrition");}
                case "rest" -> {rest++;if(rest>=7)unlock(a,"rest_7","Strategic Horizontalism","You did absolutely nothing. Somehow, this was productive.",200,"Recovery");}
                case "race" -> {yards=Math.max(yards,(int)e.amount());for(int m:new int[]{1,9,15,24,30,36,48,60,72,100})if(yards>=m)unlock(a,"yard_"+m,"The "+m+" Hour Dungeon","You returned to the starting line "+m+" times. The system is investigating your understanding of escape routes.",m*25,"Race");}
                case "retire" -> {double km=e.amount();unlock(a,"retire_"+e.gear(),"Rest in Pieces","They endured rain, mud and your increasingly disturbing ambitions. They deserved a better owner.",20,"Gear");for(int m:new int[]{250,500,750,1000,1500,2000})if(km>=m)unlock(a,"shoe_"+m,"Veteran Equipment: "+m,"The shoes have been released from active duty. Their service record will be preserved. Please stop looking at the sales page.",m/5,"Gear");}
                default -> {}
            }
        }
        for(int m:new int[]{10,25,50,100,250,500,1000,2500,5000,10000,25000,50000,100000})if(total>=m)unlock(a,"total_"+m,"The Odometer: "+m,"The system is beginning to suspect that you are a defective form of public transport.",m/2,"Lifetime");
        long days=Math.max(0,java.time.temporal.ChronoUnit.DAYS.between(last,today));double mean=0;for(int j=0;j<s.length;j++){s[j]=sat(s[j]*Math.exp(-days/TAU[j]));mean+=s[j];}fatigue=sat(fatigue*Math.exp(-days/3.0));for(Achievement x:a.values())xp+=x.xp();int level=1+(int)Math.floor(mean/STATS.length);return new Result(s,fatigue,xp,level,List.copyOf(a.values()),total,longest,manual,protein,yards);
    }
}
