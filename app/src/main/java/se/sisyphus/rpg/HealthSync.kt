package se.sisyphus.rpg

import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.*
import java.time.*

/** Foreground, read-only Health Connect integration. No network or background access. */
class HealthSync(private val activity: TrainingHubActivity) {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + Dispatchers.Main)
    private var busy = false
    private val exercise = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    private val distance = HealthPermission.getReadPermission(DistanceRecord::class)
    private val heart = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val required = setOf(exercise, distance)
    private val requested = required + heart
    private val provider = "com.google.android.apps.healthdata"
    private val origins = setOf(DataOrigin("com.strava"), DataOrigin("com.garmin.android.apps.connectmobile"))
    private val launcher = activity.registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { _ -> sync(false) }

    fun close(){ job.cancel() }
    fun sync(ask: Boolean) {
        if (busy) return
        val status = HealthConnectClient.getSdkStatus(activity, provider)
        if (status != HealthConnectClient.SDK_AVAILABLE) {
            activity.healthComplete(emptyList(), if(status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) "Installera/uppdatera Health Connect och anslut Strava eller Garmin Connect." else "Health Connect är inte tillgängligt på enheten.")
            return
        }
        busy = true
        scope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(activity, provider)
                val granted = client.permissionController.getGrantedPermissions()
                if (!granted.containsAll(required) || ask && !granted.contains(heart) && !activity.getPreferences(0).getBoolean("hcAsked", false)) {
                    if (ask) {
                        busy = false
                        activity.getPreferences(0).edit().putBoolean("hcAsked",true).apply()
                        launcher.launch(requested)
                    } else {
                        activity.healthComplete(emptyList(), "Health Connect: tillåt läsning av träning och distans för att synka.")
                    }
                    return@launch
                }
                val start = Instant.now().minus(Duration.ofDays(29))
                val end = Instant.now()
                val sessions = all<ExerciseSessionRecord>(client, start, end, origins)
                val out = ArrayList<Engine.Event>()
                var noDistance = 0
                var errors = 0
                for (s in sessions.sortedBy { it.startTime }) {
                    if (s.exerciseType != ExerciseSessionRecord.EXERCISE_TYPE_RUNNING && s.exerciseType != ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL) continue
                    val origin = s.metadata.dataOrigin
                    val minutes = Duration.between(s.startTime,s.endTime).toMillis()/60000.0
                    if (minutes <= 0 || minutes > 30000) continue
                    try {
                        val ds = all<DistanceRecord>(client,s.startTime,s.endTime,setOf(origin)).filter { !it.startTime.isBefore(s.startTime) && !it.endTime.isAfter(s.endTime) }
                        // Prefer the record covering the entire activity. Otherwise sum only non-overlapping records.
                        val exact = ds.filter { it.startTime == s.startTime && it.endTime == s.endTime }.maxByOrNull { it.metadata.lastModifiedTime }
                        var km = exact?.distance?.inKilometers ?: 0.0
                        if (exact == null) {
                            var last = s.startTime
                            for (d in ds.sortedBy { it.startTime }) {
                                if (d.startTime.isBefore(last)) continue
                                km += d.distance.inKilometers
                                last = d.endTime
                            }
                        }
                        if (!km.isFinite() || km <= 0 || km > 1000 || km/minutes > 1) { noDistance++; continue }
                        var hr = 0.0
                        if (heart in granted) {
                            try {
                                val samples = all<HeartRateRecord>(client,s.startTime,s.endTime,setOf(origin)).flatMap{it.samples}.filter{!it.time.isBefore(s.startTime)&&!it.time.isAfter(s.endTime)&&it.beatsPerMinute in 35L..230L}.distinctBy{it.time}
                                if (samples.isNotEmpty()) hr = samples.map{it.beatsPerMinute.toDouble()}.average()
                            } catch (e: CancellationException) { throw e } catch (_: Exception) { /* HR optional */ }
                        }
                        val name = if(origin.packageName=="com.strava") "Strava" else "Garmin Connect"
                        val id = "hc|" + s.metadata.id + "|" + s.startTime + "|" + s.endTime
                        val day = s.startTime.atZone(ZoneId.systemDefault()).toLocalDate()
                        out.add(Engine.Event(id,day,"run",km,minutes,hr,0.0,0.0,true,"",name+" via Health Connect"))
                    } catch (e: CancellationException){throw e} catch (_: Exception){errors++}
                }
                // Garmin typically has richer sensor data. GPX is preferred separately during merge.
                out.sortWith(compareByDescending<Engine.Event>{it.note().startsWith("Garmin")}.thenByDescending{it.hr()>0}.thenBy{it.id()})
                activity.healthComplete(out,"Health Connect: "+out.size+" löppass tillgängliga"+(if(noDistance>0) " · "+noDistance+" utan distans" else "")+(if(errors>0) " · "+errors+" kunde inte läsas" else "")+" · senaste 29 dagar. Puls endast om källan delar den.")
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                activity.healthComplete(emptyList(),"Health Connect: synk misslyckades ("+e.javaClass.simpleName+"). Kontrollera åtkomst och datakällor.")
            } finally {busy=false}
        }
    }
    fun settings(){
        try {activity.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))}
        catch (_: Exception) {try{activity.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+provider)))}catch(_:Exception){activity.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id="+provider)))}}
    }
    private suspend inline fun <reified T:Record> all(client:HealthConnectClient, start:Instant,end:Instant,source:Set<DataOrigin>):List<T>{
        val result=ArrayList<T>();var token:String?=null
        do {
            val p=client.readRecords(ReadRecordsRequest(recordType=T::class,timeRangeFilter=TimeRangeFilter.between(start,end),dataOriginFilter=source,pageSize=1000,pageToken=token))
            result.addAll(p.records)
            token=p.pageToken
        }while(!token.isNullOrEmpty())
        return result
    }
}
