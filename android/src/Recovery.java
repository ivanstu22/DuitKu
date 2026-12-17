package id.duitku.lab;

import android.app.NotificationManager;
import android.app.job.*;
import android.content.*;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;

// Android delivers the job and notification listener callbacks on the main thread.
public final class Recovery extends JobService {
    static final int JOB=2601;
    private static final long[] WAIT={3000L,8000L,18000L};
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static Runnable pending;
    static boolean scheduled;
    static boolean running(){return pending!=null;}
    static boolean allowed(Context c){
        try{
            return c.getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(new ComponentName(c,Reader.class));
        }catch(RuntimeException unavailable){return false;}
    }
    static boolean enabled(Context c){
        return c.getSharedPreferences("lab",0).getBoolean("enabled",false);
    }
    static void schedule(Context c){
        try{
            JobScheduler jobs=c.getSystemService(JobScheduler.class);
            if(!enabled(c) || !allowed(c)){
                stop();
                if(jobs.getPendingJob(JOB)!=null)jobs.cancel(JOB);
                scheduled=false;
                return;
            }
            if(jobs.getPendingJob(JOB)!=null){scheduled=true;return;}
            JobInfo info=new JobInfo.Builder(JOB,new ComponentName(c,Recovery.class))
                .setPeriodic(15*60*1000L).setPersisted(true).build();
            scheduled=jobs.schedule(info)==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException unavailable){scheduled=false;}
    }
    static void stop(){
        if(pending!=null)main.removeCallbacks(pending);
        pending=null;
    }
    static void check(Context c){
        if(Reader.connected || running() || !enabled(c) || !allowed(c))return;
        Context app=c.getApplicationContext();
        pending=new Runnable(){
            int attempts;
            public void run(){
                if(this!=pending)return;
                if(Reader.connected || !enabled(app) || !allowed(app) || attempts>=WAIT.length){
                    stop();Reader.notifyScreen();return;
                }
                try{
                    NotificationListenerService.requestRebind(new ComponentName(app,Reader.class));
                }catch(RuntimeException unavailable){
                    stop();Reader.notifyScreen();return;
                }
                if(this==pending)main.postDelayed(this,WAIT[attempts++]);
            }
        };
        pending.run();
        Reader.notifyScreen();
    }
    @Override public boolean onStartJob(JobParameters params){
        if(!enabled(this) || !allowed(this)){schedule(this);return false;}
        check(this);
        return false;
    }
    @Override public boolean onStopJob(JobParameters params){return false;}
}
