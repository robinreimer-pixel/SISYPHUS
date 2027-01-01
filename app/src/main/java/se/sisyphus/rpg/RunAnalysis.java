package se.sisyphus.rpg;
import java.io.*;
import java.time.*;
import java.util.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;

public final class RunAnalysis {
    public record Split(double km,double minutes,double hr){}
    public record Detail(double elapsedMinutes,double sampledMinutes,double firstPace,double secondPace,double firstHr,double secondHr,double decoupling,double ascent,List<Split> splits){}
    static class Bucket{double km,sec,hrSec,hrSum;void add(double d,double t,double hr){km+=d;sec+=t;if(hr>0){hrSec+=t;hrSum+=hr*t;}}double hr(){return hrSec>=sec*.75&&hrSec>0?hrSum/hrSec:0;}double pace(){return km>0?sec/60/km:0;}Split split(){return new Split(km,sec/60,hr());}}
    static String val(Element e,String name){NodeList n=e.getElementsByTagNameNS("*",name);return n.getLength()>0?n.item(0).getTextContent().trim():"";}
    static double number(String x){try{double d=Double.parseDouble(x);return Double.isFinite(d)?d:Double.NaN;}catch(Exception e){return Double.NaN;}}
    record Point(double lat,double lon,double ele,Instant time,double hr){}
    public static Detail gpx(byte[] bytes,Engine.Event event)throws Exception{
        String raw=new String(bytes,java.nio.charset.StandardCharsets.UTF_8).toUpperCase(Locale.ROOT);if(raw.contains("<!DOCTYPE")||raw.contains("<!ENTITY")||raw.indexOf(0)>=0)throw new IllegalArgumentException("Osäker XML");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setExpandEntityReferences(false);try{f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(ParserConfigurationException ignored){}
        DocumentBuilder b=f.newDocumentBuilder();b.setEntityResolver((x,y)->{throw new org.xml.sax.SAXException("External entities disabled");});Document doc=b.parse(new ByteArrayInputStream(bytes));
        if(!"gpx".equalsIgnoreCase(doc.getDocumentElement().getLocalName()))return null;
        NodeList segments=doc.getElementsByTagNameNS("*","trkseg");List<List<Point>> groups=new ArrayList<>();Instant start=null,end=null;
        for(int i=0;i<segments.getLength();i++){NodeList ps=((Element)segments.item(i)).getElementsByTagNameNS("*","trkpt");ArrayList<Point> g=new ArrayList<>();for(int j=0;j<ps.getLength();j++){
            Element p=(Element)ps.item(j);String t=val(p,"time");if(t.isBlank()){g.add(null);continue;}Instant when=Instant.parse(t);
            double lat=number(p.getAttribute("lat")),lon=number(p.getAttribute("lon")),ele=number(val(p,"ele")),hr=number(val(p,"hr"));if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180){g.add(null);continue;}
            if(start==null||when.isBefore(start))start=when;if(end==null||when.isAfter(end))end=when;g.add(new Point(lat,lon,ele,when,hr>=35&&hr<=230?hr:0));
        }groups.add(g);}
        if(start==null||end==null||!end.isAfter(start))return null;
        double elapsed=Duration.between(start,end).toMillis()/1000.0,half=elapsed/2,ascent=0,eleCount=0;Bucket a=new Bucket(),z=new Bucket(),all=new Bucket(),split=new Bucket();ArrayList<Split> splits=new ArrayList<>();
        for(List<Point> g:groups){Point prev=null;for(Point p:g){if(p==null){prev=null;continue;}if(prev!=null){
            double sec=Duration.between(prev.time,p.time).toMillis()/1000.0,d=GpsImport.distance(prev.lat,prev.lon,p.lat,p.lon);
            if(sec>0&&sec<=120&&d/sec<=.02){double hr=prev.hr>0&&p.hr>0?(prev.hr+p.hr)/2:0;double from=Duration.between(start,prev.time).toMillis()/1000.0;double frac=Math.max(0,Math.min(1,(half-from)/sec));a.add(d*frac,sec*frac,hr);z.add(d*(1-frac),sec*(1-frac),hr);all.add(d,sec,hr);
                if(Double.isFinite(prev.ele)&&Double.isFinite(p.ele)){ascent+=Math.max(0,p.ele-prev.ele);eleCount++;}
                double rem=d,ts=sec;while(rem>1e-10){double part=Math.min(rem,1-split.km);double dur=ts*part/rem;split.add(part,dur,hr);rem-=part;ts-=dur;if(split.km>=.999999){splits.add(split.split());split=new Bucket();}}
                if(d<1e-10)split.add(0,sec,hr);
            }
        }prev=p;}}
        if(split.km>.01)splits.add(split.split());boolean valid=a.sec>=half*.8&&z.sec>=half*.8&&all.km>=event.km()*.8&&a.km>.1&&z.km>.1&&a.hr()>0&&z.hr()>0;double drift=valid?100*(1-(1/z.pace()/z.hr())/(1/a.pace()/a.hr())):Double.NaN;
        return new Detail(elapsed/60,all.sec/60,a.pace(),z.pace(),a.hr(),z.hr(),drift,eleCount>0?ascent:Double.NaN,List.copyOf(splits));
    }
}
