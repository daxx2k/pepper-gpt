package com.softbankrobotics.pepper.pepperGPT;

import android.app.Activity;
import android.media.*;
import android.media.audiofx.AcousticEchoCanceler;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.*;

/** API-23 transport for GPT-Live. No PC service and no replacement of module handlers. */
final class LiveConversation {
    interface Listener {
        void ready();
        void caption(LiveTimeline.Segment segment);
        void playback(boolean audible);
        void delegate(String id,String request);
        void error(JSONObject error,String message);
        void idle();
    }
    private static final int RATE=24000;
    private static final String TAG="PepperLive";
    private final Handler ui;
    private final Listener listener;
    private LiveIdlePolicy idlePolicy;
    private final Runnable idleCheck=this::checkIdle;
    private final Activity activity;
    private final String key;
    private final String instructions;
    private final JSONArray history;
    private final String voice;
    private final PcmQueue output=new PcmQueue();
    private final LiveTimeline timeline=new LiveTimeline();
    private final Set<String> delegations=new HashSet<>();
    private final OkHttpClient client=new OkHttpClient.Builder().connectTimeout(12,TimeUnit.SECONDS)
            .readTimeout(0,TimeUnit.MILLISECONDS).pingInterval(20,TimeUnit.SECONDS).build();
    private volatile boolean stopped,ready,audible,outputSuppressed,localCuePlaying;
    private volatile long microphoneResumeAt;
    private volatile WebSocket socket;
    private volatile AudioRecord mic;
    private volatile AudioTrack speaker;
    private AcousticEchoCanceler aec;
    private long startedAt,lastInputArrival;
    private final Runnable startupTimeout=()->fail(null,"GPT-Live connection timed out. Please try again.");

    LiveConversation(Activity activity,Handler ui,String key,String instructions,JSONArray history,String voice,Listener listener) {
        this.activity=activity;this.ui=ui;this.key=key;this.instructions=instructions;
        this.history=history;this.voice=voice;this.listener=listener;
    }
    static JSONObject object(Object... pairs) {
        JSONObject out=new JSONObject();
        try { for(int i=0;i<pairs.length;i+=2)out.put((String)pairs[i],pairs[i+1]); }
        catch(JSONException e){throw new IllegalArgumentException(e);}
        return out;
    }
    void connect() {
        ui.postDelayed(startupTimeout,18000);
        Request request=new Request.Builder().url("https://api.openai.com/v1/live/sessions")
                .header("Authorization","Bearer "+key).build();
        socket=client.newWebSocket(request,new WebSocketListener(){
            @Override public void onOpen(WebSocket ws,Response response){
                if(stopped){ws.cancel();return;}
                socket=ws;
                JSONObject session=object("model",ModelSettings.model(activity,3),"instructions",instructions,
                    "audio",object("format",object("type","audio/pcm","rate",RATE),"output",object("voice",voice)),
                    "delegation",object("type","client","acknowledgement_delay_ms",800),"input",LiveProtocol.history(history));
                if(!send(object("type","session.start","event_id","pepper_live_start","session",session)))
                    fail(null,"Could not start GPT-Live.");
            }
            @Override public void onMessage(WebSocket ws,String text){ event(text); }
            @Override public void onFailure(WebSocket ws,Throwable failure,Response response){
                JSONObject error=null;
                if(response!=null)try {error=new JSONObject(response.peekBody(8192).string()).optJSONObject("error");}catch(Exception ignored){}
                fail(error,"GPT-Live connection failed"+(response==null?".":" ("+response.code()+")."));
            }
            @Override public void onClosed(WebSocket ws,int code,String reason){if(!stopped)fail(null,"GPT-Live disconnected. Please start listening again.");}
        });
    }
    private boolean send(JSONObject event) {
        WebSocket ws=socket;
        return !stopped && ws!=null && ws.queueSize()<256000 && ws.send(event.toString());
    }
    private void event(String raw) {
        try {
            JSONObject event=new JSONObject(raw);String type=event.optString("type");
            if(type.equals("session.closed")) {
                Log.i(TAG,"Session closed; final usage received="+event.has("usage"));
                WebSocket ws=socket;if(ws!=null)ws.close(1000,"Session complete");return;
            }
            if(stopped)return;
            switch(type){
                case "session.started":
                    if(ready)return;
                    ready=true;startedAt=SystemClock.elapsedRealtime();ui.removeCallbacks(startupTimeout);
                    idlePolicy=new LiveIdlePolicy(LiveSettings.timeout(activity),startedAt);ui.postDelayed(idleCheck,1000);
                    ui.post(()->{if(!stopped)listener.ready();});
                    new Thread(this::capture,"Pepper-Live-microphone").start();
                    new Thread(this::play,"Pepper-Live-speaker").start();
                    Log.i(TAG,"GPT-Live ready; voice="+voice);break;
                case "session.input_transcript.delta":
                case "session.output_transcript.delta":
                    String role=type.equals("session.input_transcript.delta")?"user":"assistant";
                    LiveTimeline.Segment segment=timeline.append(event.optString("event_id"),role,event.optString("delta"),event.optLong("start_ms",-1),event.optLong("end_ms",-1));
                    if(role.equals("user")){lastInputArrival=SystemClock.elapsedRealtime();if(segment!=null && idlePolicy!=null)idlePolicy.human(lastInputArrival);}
                    if(segment!=null)ui.post(()->{if(!stopped)listener.caption(segment);});
                    break;
                case "session.output_audio.delta":
                    if(outputSuppressed)break;
                    byte[] pcm=Base64.decode(event.getString("delta"),Base64.DEFAULT);
                    if(pcm.length%2!=0 || !output.offer(pcm))fail(null,"GPT-Live audio buffer could not keep up. Please try again.");
                    break;
                case "session.delegation.created":
                    JSONObject delegation=event.getJSONObject("delegation");
                    if(!"client".equals(delegation.optString("target")))break;
                    String id=delegation.getString("id");
                    synchronized(delegations){if(!delegations.add(id))break;}
                    // Prevent duplicate canned acknowledgements; Live may still converse naturally.
                    append("session.thinking.append",id,"");
                    long offset=event.optLong("offset_ms",0);
                    ui.postDelayed(()->resolve(id,offset,SystemClock.elapsedRealtime()+2200),400);
                    break;
                case "error":
                    JSONObject detail=event.optJSONObject("error");
                    if(detail!=null)Log.w(TAG,"Service error code="+detail.optString("code")+"; parameter="+detail.optString("param"));
                    fail(detail,"GPT-Live rejected the request. Please try again.");break;
            }
        }catch(Exception error){fail(null,"Invalid GPT-Live event. Please try again.");}
    }
    private void resolve(String id,long offset,long deadline){
        if(stopped)return;
        String request=timeline.request(offset);
        if((request.isEmpty() || SystemClock.elapsedRealtime()-lastInputArrival<300) && SystemClock.elapsedRealtime()<deadline){
            ui.postDelayed(()->resolve(id,offset,deadline),150);return;
        }
        if(request.isEmpty()){append("session.commentary.append",id,"The request was not transcribed clearly. Ask the user to repeat it.");return;}
        listener.delegate(id,request);
    }
    private void checkIdle(){
        if(stopped || idlePolicy==null)return;
        long remaining=idlePolicy.remaining(SystemClock.elapsedRealtime());
        if(remaining==0){Log.i(TAG,"Human-speech inactivity deadline reached");listener.idle();return;}
        ui.postDelayed(idleCheck,Math.min(15000,remaining));
    }
    void localCue(boolean playing){localCuePlaying=playing;if(!playing)microphoneResumeAt=SystemClock.elapsedRealtime()+250;}
    void quietOutput(boolean quiet){outputSuppressed=quiet;if(quiet)output.clear();}
    void result(String id,String message){append("session.commentary.append",id,message);}
    void context(String text){append("session.thinking.append",null,text);}
    private void append(String type,String id,String text){
        if(text.length()>1800)text=text.substring(0,1800);
        if(!send(object("type",type,"event_id","pepper_"+java.util.UUID.randomUUID().toString(),"delegation_id",id==null?JSONObject.NULL:id,"content",text)))
            fail(null,"Could not update GPT-Live.");
    }
    private void capture(){
        AudioRecord input=null;
        try{
            int rate=RATE;input=recorder(rate);
            if(input==null){rate=48000;input=recorder(rate);}
            if(input==null)throw new IllegalStateException("Microphone unavailable");
            mic=input;
            if(AcousticEchoCanceler.isAvailable()){
                aec=AcousticEchoCanceler.create(input.getAudioSessionId());if(aec!=null){int status=aec.setEnabled(true);Log.i(TAG,"AEC enable status="+status+"; enabled="+aec.getEnabled()+"; control="+aec.hasControl());}
            }
            Log.i(TAG,"Microphone rate="+rate+"; hardware AEC="+(aec!=null));
            input.startRecording();int ratio=rate/RATE;short[] samples=new short[480*ratio];
            while(!stopped){
                int n=input.read(samples,0,samples.length);if(n<=0){if(stopped)break;throw new IllegalStateException();}
                byte[] pcm=new byte[(n/ratio)*2];
                for(int i=0;i<n/ratio;i++){
                    int value=samples[i*ratio];if(ratio==2)value=(value+samples[i*ratio+1])/2;
                    pcm[2*i]=(byte)value;pcm[2*i+1]=(byte)(value>>8);
                }
                if(localCuePlaying || SystemClock.elapsedRealtime()<microphoneResumeAt)java.util.Arrays.fill(pcm,(byte)0);
                if(!stopped && !send(object("type","session.input_audio.append","audio",Base64.encodeToString(pcm,Base64.NO_WRAP))))throw new IllegalStateException();
            }
        }catch(Exception e){if(!stopped)fail(null,"Could not stream Pepper's microphone.");}
        finally{mic=null;if(aec!=null){aec.release();aec=null;}if(input!=null){try{input.stop();}catch(Exception ignored){}input.release();}}
    }
    private AudioRecord recorder(int rate){
        try{
            int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)return null;
            AudioRecord r=new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,rate/5));
            if(r.getState()==AudioRecord.STATE_INITIALIZED)return r;r.release();
        }catch(Exception ignored){}return null;
    }
    private void play(){
        AudioTrack audio=null;
        try{
            int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            audio=new AudioTrack(AudioManager.STREAM_MUSIC,RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,RATE/10),AudioTrack.MODE_STREAM);
            if(audio.getState()!=AudioTrack.STATE_INITIALIZED)throw new IllegalStateException();
            speaker=audio;audio.play();long writtenFrames=0,lastVoice=-RATE,firstVoice=Long.MAX_VALUE,lastHeardAt=0,previousHead=-1;
            boolean paused=false;
            while(!stopped){
                if(outputSuppressed){
                    if(!paused){
                        audio.pause();audio.flush();output.clear();paused=true;
                        writtenFrames=0;lastVoice=-RATE;firstVoice=Long.MAX_VALUE;lastHeardAt=0;previousHead=-1;
                        if(audible){audible=false;ui.post(()->{if(!stopped)listener.playback(false);});}
                    }
                    Thread.sleep(20);continue;
                }
                if(paused){audio.play();paused=false;}
                byte[] pcm=output.poll(20,TimeUnit.MILLISECONDS);
                if(pcm!=null){
                    for(int i=0;i<pcm.length;i+=2){
                        int value=(short)((pcm[i]&255)|(pcm[i+1]<<8));
                        if(Math.abs(value)>64){long frame=writtenFrames+i/2;firstVoice=Math.min(firstVoice,frame);lastVoice=frame;}
                    }
                    for(int at=0;at<pcm.length && !stopped;){
                        int n=audio.write(pcm,at,pcm.length-at,AudioTrack.WRITE_NON_BLOCKING);
                        if(n<0)throw new IllegalStateException();if(n==0){Thread.sleep(5);continue;}
                        at+=n;writtenFrames+=n/2;
                    }
                }
                long head=audio.getPlaybackHeadPosition()&0xffffffffL;
                long clock=SystemClock.elapsedRealtime();
                if(head>previousHead && head>=firstVoice && head<=lastVoice)lastHeardAt=clock;
                previousHead=head;
                boolean now=lastHeardAt!=0 && (head<lastVoice || clock-lastHeardAt<350);
                if(now!=audible){audible=now;final boolean playing=now;ui.post(()->{if(!stopped)listener.playback(playing);});}
                try{audio.setVolume(VoiceVolume.percent(activity)/100f);}catch(Exception ignored){}
            }
        }catch(Exception e){if(!stopped)fail(null,"Could not play GPT-Live audio.");}
        finally{speaker=null;if(audio!=null){try{audio.pause();audio.flush();}catch(Exception ignored){}audio.release();}}
    }
    private void fail(JSONObject error,String message){
        if(stopped)return;ui.post(()->{if(!stopped)listener.error(error,message);});
    }
    void close(){
        if(stopped)return;
        WebSocket ws=socket;if(ws!=null)ws.send(object("type","session.close").toString());
        stopped=true;ready=false;ui.removeCallbacks(startupTimeout);ui.removeCallbacks(idleCheck);output.clear();
        AudioRecord input=mic;if(input!=null)try{input.stop();}catch(Exception ignored){}
        AudioTrack audio=speaker;if(audio!=null)try{audio.pause();audio.flush();}catch(Exception ignored){}
        Log.i(TAG,"Session active ms="+(startedAt==0?0:SystemClock.elapsedRealtime()-startedAt)+"; estimated_voice_usd="+(startedAt==0?0:(SystemClock.elapsedRealtime()-startedAt)*.05/60000.0));
        if(ws!=null)ui.postDelayed(ws::cancel,5000);
    }
}
