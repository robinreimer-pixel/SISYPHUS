package se.sisyphus.rpg;

import android.content.*;
import android.net.Uri;
import android.security.keystore.*;
import android.util.Base64;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import java.time.*;
import java.util.*;

/** Personal, read-only Strava client. Credentials are entered on the device, never bundled. */
public final class StravaSync {
    final TrainingHubActivity a;
    final android.content.SharedPreferences prefs;
    volatile boolean busy=false,closed=false;
    volatile ServerSocket listener;
    static final String KEY="sisyphus.strava.credentials.v1";
    public record Run(Engine.Event event,double movingMinutes,double elevation,String title,RunAnalysis.Detail detail){}
    StravaSync(TrainingHubActivity a){this.a=a;prefs=a.getSharedPreferences("strava_private",Context.MODE_PRIVATE);}
    private SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(KEY))return (SecretKey)ks.getKey(KEY,null);
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());return g.generateKey();
    }
    synchronized JSONObject load()throws Exception{
        String raw=prefs.getString("credentials","");if(raw.isEmpty())return new JSONObject();
        byte[] all=Base64.decode(raw,Base64.NO_WRAP);if(all.length<29)throw new IOException("Invalid credential storage");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOfRange(all,0,12)));
        return new JSONObject(new String(c.doFinal(Arrays.copyOfRange(all,12,all.length)),StandardCharsets.UTF_8));
    }
    synchronized void save(JSONObject j)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());byte[] iv=c.getIV();if(iv.length!=12)throw new IOException("Invalid IV");
        byte[] data=c.doFinal(j.toString().getBytes(StandardCharsets.UTF_8));byte[] all=new byte[iv.length+data.length];System.arraycopy(iv,0,all,0,iv.length);System.arraycopy(data,0,all,iv.length,data.length);
        if(!prefs.edit().putString("credentials",Base64.encodeToString(all,Base64.NO_WRAP)).commit())throw new IOException("Could not save credentials");
    }
    boolean connected(){try{return !load().optString("refresh_token").isEmpty();}catch(Exception e){return false;}}
    void close(){closed=true;try{if(listener!=null)listener.close();}catch(Exception ignored){}}
    void disconnect(){if(busy)return;prefs.edit().clear().apply();a.stravaStatus="Strava frånkopplad lokalt";a.save();a.render();}
    void ui(Runnable r){a.runOnUiThread(()->{if(!closed&&!a.isFinishing()&&!a.isDestroyed())r.run();});}
    void fail(String msg){busy=false;ui(()->a.stravaDone(Collections.emptyList(),msg));}
    static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    static String form(Map<String,String> p)throws Exception{StringBuilder b=new StringBuilder();for(var e:p.entrySet()){if(b.length()>0)b.append('&');b.append(enc(e.getKey())).append('=').append(enc(e.getValue()));}return b.toString();}
    static String request(String path,String token,Map<String,String> post)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://www.strava.com"+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(25000);
        c.setRequestProperty("Accept","application/json");
        if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
        try{
            if(post!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");try(OutputStream out=c.getOutputStream()){out.write(form(post).getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode();if(code==429)throw new IOException("Stravas anropsgräns nådd. Synka senare.");if(code==401||code==403)throw new IOException("Strava nekade åtkomst. Kontrollera anslutning och behörighet.");if(code<200||code>=300)throw new IOException("Strava HTTP "+code);
            try(InputStream in=c.getInputStream()){return new String(MainActivity.readBytes(in),StandardCharsets.UTF_8);}
        }finally{c.disconnect();}
    }
    JSONObject exchange(JSONObject credentials,String grant,String value)throws Exception{
        Map<String,String> p=new LinkedHashMap<>();p.put("client_id",credentials.getString("client_id"));p.put("client_secret",credentials.getString("client_secret"));p.put("grant_type",grant);p.put(grant.equals("authorization_code")?"code":"refresh_token",value);
        JSONObject j=new JSONObject(request("/oauth/token",null,p));credentials.put("access_token",j.getString("access_token"));credentials.put("refresh_token",j.getString("refresh_token"));credentials.put("expires_at",j.getLong("expires_at"));if(j.has("athlete"))credentials.put("athlete_id",j.getJSONObject("athlete").optLong("id"));
        save(credentials);return credentials;
    }
    void authorize(String id,String secret){
        if(busy)return;if(!id.matches("[0-9]+")||secret.trim().isEmpty()){a.toast("Ange Client ID och Client Secret.");return;}
        busy=true;a.stravaStatus="Ansluter till Strava…";a.render();
        new Thread(()->{
            try(ServerSocket server=new ServerSocket()){
                server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0));server.setSoTimeout(180000);listener=server;
                String state=UUID.randomUUID().toString()+UUID.randomUUID(),redirect="http://127.0.0.1:"+server.getLocalPort()+"/callback";
                Uri url=Uri.parse("https://www.strava.com/oauth/mobile/authorize").buildUpon().appendQueryParameter("client_id",id).appendQueryParameter("redirect_uri",redirect).appendQueryParameter("response_type","code").appendQueryParameter("approval_prompt","force").appendQueryParameter("scope","activity:read_all").appendQueryParameter("state",state).build();
                ui(()->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,url));}catch(Exception e){try{server.close();}catch(Exception ignored){}}});
                String code=null;long until=System.currentTimeMillis()+180000;
                while(code==null&&System.currentTimeMillis()<until){
                    try(Socket socket=server.accept()){socket.setSoTimeout(5000);BufferedReader r=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));String first=r.readLine();
                        if(first==null||!first.startsWith("GET "))continue;String[] pieces=first.split(" ",3);if(pieces.length<2)continue;
                        Uri callback=Uri.parse("http://127.0.0.1"+pieces[1]);
                        boolean valid="/callback".equals(callback.getPath())&&state.equals(callback.getQueryParameter("state"));
                        String candidate=valid?callback.getQueryParameter("code"):null;
                        String scope=valid?callback.getQueryParameter("scope"):null;
                        boolean allowed=candidate!=null&&scope!=null&&Arrays.asList(scope.split("[, ]+")).contains("activity:read_all");
                        String body=allowed?"SISYPHUS: Strava godkänd. Gå tillbaka till appen.":"SISYPHUS: Åtkomst saknas eller ogiltig begäran.";
                        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);OutputStream out=socket.getOutputStream();out.write(("HTTP/1.1 "+(allowed?"200 OK":"400 Bad Request")+"\r\nContent-Type: text/plain; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: "+bytes.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));out.write(bytes);out.flush();
                        if(valid&&!allowed)throw new IOException("Godkänn läsning av alla egna aktiviteter.");if(allowed)code=candidate;
                    }
                }
                if(code==null)throw new IOException("Anslutningen tog för lång tid.");
                JSONObject j=new JSONObject();j.put("client_id",id);j.put("client_secret",secret);exchange(j,"authorization_code",code);
                busy=false;ui(()->{a.stravaStatus="Strava ansluten";a.render();sync();});
            }catch(SocketTimeoutException e){fail("Strava: anslutningen tog för lång tid. Försök igen.");}
            catch(Exception e){fail("Strava: anslutning misslyckades. Kontrollera API-inställning och godkännande.");}
            finally{listener=null;}
        },"strava-oauth").start();
    }
    void sync(){
        if(busy)return;busy=true;a.stravaStatus="Synkar Strava…";a.render();
        Set<String> detailIds=new HashSet<>(a.details.keySet());
        new Thread(()->{
            ArrayList<Run> out=new ArrayList<>();String message;
            try{
                JSONObject j=load();if(j.optString("refresh_token").isEmpty())throw new IOException("Anslut Strava först.");
                if(j.optLong("expires_at")<=Instant.now().getEpochSecond()+300)j=exchange(j,"refresh_token",j.getString("refresh_token"));
                String token=j.getString("access_token");long after=Instant.now().minus(Duration.ofDays(365)).getEpochSecond();int fetched=0;
                for(int page=1;page<=25;page++){
                    JSONArray ar=new JSONArray(request("/api/v3/athlete/activities?after="+after+"&per_page=100&page="+page,token,null));
                    if(ar.length()==0)break;
                    for(int i=0;i<ar.length();i++){
                        JSONObject x=ar.getJSONObject(i);String sport=x.optString("sport_type",x.optString("type"));if(!Set.of("Run","TrailRun","VirtualRun").contains(sport))continue;
                        double km=x.optDouble("distance",0)/1000,elapsed=x.optDouble("elapsed_time",0)/60,moving=x.optDouble("moving_time",0)/60,hr=x.optDouble("average_heartrate",0);long id=x.optLong("id");if(id<=0||km<=0||km>1000||elapsed<=0||elapsed>30000||!Double.isFinite(km)||!Double.isFinite(elapsed))continue;
                        Instant start=Instant.parse(x.getString("start_date"));Instant end=start.plusSeconds(Math.round(elapsed*60));String local=x.optString("start_date_local");LocalDate day=local.length()>=10?LocalDate.parse(local.substring(0,10)):start.atZone(ZoneId.systemDefault()).toLocalDate();if(day.isAfter(LocalDate.now()))continue;
                        String key="strava|"+id+"|"+start+"|"+end;
                        Engine.Event e=new Engine.Event(key,day,"run",km,elapsed,Double.isFinite(hr)&&hr>=30&&hr<=240?hr:0,0,0,true,"","Strava");
                        RunAnalysis.Detail d=null;if(elapsed>=90&&e.hr()>0&&fetched<8&&!detailIds.contains(key)){
                            try{d=stream(new JSONObject(request("/api/v3/activities/"+id+"/streams?keys=time,distance,heartrate,altitude&key_by_type=true",token,null)),e);fetched++;}
                            catch(Exception ignored){fetched++;}
                        }
                        out.add(new Run(e,Double.isFinite(moving)&&moving>0?moving:0,x.optDouble("total_elevation_gain",Double.NaN),x.optString("name",""),d));
                    }
                }
                message="Strava · "+out.size()+" löppass · "+LocalDateTime.now().withSecond(0).withNano(0);
            }catch(Exception e){message="Strava: "+(e instanceof IOException?e.getMessage():"Synk misslyckades. Kontrollera anslutningen.");}
            busy=false;String status=message;ui(()->a.stravaDone(out,status));
        },"strava-sync").start();
    }
    static JSONArray array(JSONObject j,String key){JSONObject o=j.optJSONObject(key);return o==null?null:o.optJSONArray("data");}
    static RunAnalysis.Detail stream(JSONObject j,Engine.Event e){
        JSONArray t=array(j,"time"),d=array(j,"distance"),h=array(j,"heartrate"),alt=array(j,"altitude");if(t==null||d==null||h==null||t.length()<3||d.length()!=t.length()||h.length()!=t.length())return null;
        double half=e.minutes()*30;RunAnalysis.Bucket a=new RunAnalysis.Bucket(),b=new RunAnalysis.Bucket(),all=new RunAnalysis.Bucket(),split=new RunAnalysis.Bucket();List<RunAnalysis.Split> splits=new ArrayList<>();double elevation=0;boolean elev=false;
        for(int i=1;i<t.length();i++){double t0=t.optDouble(i-1),t1=t.optDouble(i),sec=t1-t0,km=(d.optDouble(i)-d.optDouble(i-1))/1000.0,hr=(h.optDouble(i)+h.optDouble(i-1))/2;if(!Double.isFinite(sec)||!Double.isFinite(km)||sec<=0||sec>120||km<0||km/sec>.02)continue;if(!Double.isFinite(hr)||hr<35||hr>230)hr=0;double frac=Math.max(0,Math.min(1,(half-t0)/sec));a.add(km*frac,sec*frac,hr);b.add(km*(1-frac),sec*(1-frac),hr);all.add(km,sec,hr);
            if(alt!=null&&alt.length()==t.length()){double delta=alt.optDouble(i)-alt.optDouble(i-1);if(Double.isFinite(delta)){elev=true;elevation+=Math.max(0,delta);}}
            double rem=km,ts=sec;while(rem>1e-10){double part=Math.min(rem,1-split.km);double dur=ts*part/rem;split.add(part,dur,hr);rem-=part;ts-=dur;if(split.km>=.999999){splits.add(split.split());split=new RunAnalysis.Bucket();}}if(km<1e-10)split.add(0,sec,hr);
        }
        if(split.km>.01)splits.add(split.split());boolean valid=a.sec>=half*.8&&b.sec>=half*.8&&a.km>.1&&b.km>.1&&all.km>=e.km()*.8&&a.hr()>0&&b.hr()>0;double drift=valid?100*(1-(1/b.pace()/b.hr())/(1/a.pace()/a.hr())):Double.NaN;
        return new RunAnalysis.Detail(e.minutes(),all.sec/60,a.pace(),b.pace(),a.hr(),b.hr(),drift,elev?elevation:Double.NaN,List.copyOf(splits));
    }
}
