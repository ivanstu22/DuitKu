package id.duitku.lab;
import android.app.Notification;
import android.service.notification.*;
import android.content.*;
import android.os.Bundle;

public class Reader extends NotificationListenerService {
    static boolean connected;
    private static Reader activeReader;
    static void scanGrab(){
        Reader reader=activeReader;
        if(reader==null)return;
        try{
            StatusBarNotification[] items=reader.getActiveNotifications();
            if(items!=null)for(StatusBarNotification n:items)
                if(Parser.index(n.getPackageName())==Card.GRAB)reader.process(n,true);
        }catch(SecurityException ignored){}
    }
    static Runnable refresh;
    static void notifyScreen(){if(refresh!=null)refresh.run();}
    private void disconnected(){
        if(activeReader==this)activeReader=null;
        connected=false;
        Recovery.check(this);
        notifyScreen();
    }
    public void onListenerConnected(){
        connected=true;activeReader=this;
        Recovery.stop();
        Recovery.schedule(this);
        notifyScreen();
        if(!getSharedPreferences("lab",0).getBoolean("enabled",false))return;
        try{
            StatusBarNotification[] current=getActiveNotifications();
            if(current!=null)for(StatusBarNotification s:current){
                int i=Parser.index(s.getPackageName());
                if((i>=0 && i<=1) || Parser.wallet(i) || i==Card.GRAB)process(s,true);
            }
        }catch(SecurityException ignored){}
    }
    public void onListenerDisconnected(){disconnected();}
    public void onDestroy(){if(connected)disconnected();super.onDestroy();}
    public void onNotificationPosted(StatusBarNotification s){process(s,false);}
    private void hideSummary(StatusBarNotification s,int app){
        Book book=Book.get(this);
        int key=s.getKey().hashCode();
        long stamp=s.getPostTime();
        Book.queue.execute(()->{
            try{book.summary(app,key,stamp);}catch(RuntimeException ex){failed=true;}
            new android.os.Handler(getMainLooper()).post(()->{if(refresh!=null)refresh.run();});
        });
    }
    private void process(StatusBarNotification s,boolean existing){
        int i=Parser.index(s.getPackageName());
        SharedPreferences p=getSharedPreferences("lab",0);
        if(i==Card.GRAB && !p.contains(Card.GRAB_SUFFIX) && !p.contains(Card.BCA_SUFFIX))return;
        boolean gmail=i<0 && !existing && "com.google.android.gm".equals(s.getPackageName());
        boolean bca=gmail && p.getBoolean("gmail_card",false);
        boolean uob=gmail && p.getBoolean("gmail_uob",false);
        if(i<0 && !bca && !uob)return;
        if(!p.getBoolean("enabled",false))return;
        try{
            Notification n=s.getNotification();
            if((n.flags & Notification.FLAG_GROUP_SUMMARY)!=0){
                if(existing && Parser.wallet(i))hideSummary(s,i);
                return;
            }
            if((n.flags & Notification.FLAG_ONGOING_EVENT)!=0)return;
            Bundle b=n.extras;
            String big=b.getCharSequence(Notification.EXTRA_BIG_TEXT,"").toString();
            String normal=b.getCharSequence(Notification.EXTRA_TEXT,"").toString();
            String body=big.trim().isEmpty()?normal:big;
            if(i<=1 && normal.length()<=2048 && !Parser.category(normal).isEmpty())body=normal;
            String title=b.getCharSequence(Notification.EXTRA_TITLE,"").toString();
            if(title.length()+body.length()>2048)return;
            if(i==3 && Parser.danaProtection(title,body) && Parser.danaProtection(title,normal)){
                if(existing)hideSummary(s,i);
                return;
            }
            if(gmail){
                i=Card.preview(title+" "+body,bca,uob);
                if(i<0)return;
            }
            Entry e=i==Card.GRAB
                ? Card.grab(s.getPostTime(),body,p.getString(Card.GRAB_SUFFIX,""),
                    p.getString(Card.BCA_SUFFIX,""),p.getString(Card.BCA_NETWORK,""))
                : Entry.notification(existing?s.getPostTime():System.currentTimeMillis(),i,s.getKey().hashCode(),title,body,normal);
            if(e==null)return;
            Book db=Book.get(this);
            Book.queue.execute(()->{
                try{if(Card.isGrab(e.app))db.saveGrab(e);else if(existing)db.recover(e);else db.saveNew(e);failed=false;}
                catch(RuntimeException ex){failed=true;}
                new android.os.Handler(getMainLooper()).post(()->{if(refresh!=null)refresh.run();});
            });
        }catch(RuntimeException ignored){}
    }
    static volatile boolean failed;
}
