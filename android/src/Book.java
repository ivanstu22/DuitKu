package id.duitku.lab;

import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class Book extends SQLiteOpenHelper {
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    private static Book instance;
    static synchronized Book get(Context c){
        if(instance==null)instance=new Book(c.getApplicationContext());
        return instance;
    }
    private final SharedPreferences prefs;
    private Book(Context c){
        super(c,"ledger.db",null,4);
        prefs=c.getSharedPreferences("lab",0);
    }
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY AUTOINCREMENT, stamp INTEGER, app INTEGER, token INTEGER, kind INTEGER, amount INTEGER, title TEXT, note TEXT)");
        db.execSQL("CREATE INDEX by_time ON entries(stamp)");
        setup(db);
        addLinks(db);
        addBalances(db);
        try{
            JSONArray old=new JSONArray(prefs.getString("rows","[]"));
            for(int i=old.length()-1;i>=0;i--){
                JSONArray a=old.getJSONArray(i);
                insert(db,Entry.from(a.getLong(0),a.getInt(1),a.getInt(3),a.getString(2),""));
            }
        }catch(JSONException ex){throw new SQLiteException("Riwayat lama tidak bisa dibaca");}
    }
    public void onUpgrade(SQLiteDatabase db,int from,int to){
        if(from<2)setup(db);
        if(from<3)addLinks(db);
        if(from<4)addBalances(db);
    }
    private void addBalances(SQLiteDatabase db){
        db.execSQL("CREATE TABLE balances(account INTEGER PRIMARY KEY, amount INTEGER NOT NULL, stamp INTEGER NOT NULL)");
    }
    private void addLinks(SQLiteDatabase db){
        db.execSQL("ALTER TABLE entries ADD COLUMN peer INTEGER NOT NULL DEFAULT -1");
        db.execSQL("ALTER TABLE entries ADD COLUMN unlinked INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE entries ADD COLUMN summary INTEGER NOT NULL DEFAULT 0");
    }
    private void setup(SQLiteDatabase db){
        db.execSQL("ALTER TABLE entries ADD COLUMN diary INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE entries ADD COLUMN separate INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE entries ADD COLUMN edited INTEGER NOT NULL DEFAULT 0");
        db.execSQL("UPDATE entries SET edited=1 WHERE note<>'' OR kind=4 OR (title IN ('Cek status','Cek arah') AND kind<>0)");
    }
    public void onOpen(SQLiteDatabase db){
        if(!db.isReadOnly() && prefs.contains("rows"))prefs.edit().remove("rows").apply();
    }
    private void insert(SQLiteDatabase db,Entry e){
        db.execSQL("INSERT INTO entries(stamp,app,token,kind,amount,title,note,diary,peer) VALUES(?,?,?,?,?,?,?,?,?)",
            new Object[]{e.time,e.app,e.key,e.type,e.value,e.title,e.note,e.diary?1:0,e.peer});
    }
    // Match only an untouched non-transaction alert from this provider.
    void summary(int app,int key,long stamp){
        getWritableDatabase().execSQL("UPDATE entries SET summary=1 WHERE app=? AND token=? AND stamp BETWEEN ? AND ? AND amount=0 AND kind=0 AND edited=0 AND note=''",
            new Object[]{app,key,stamp-3000,stamp+3000});
    }
    private boolean recoverWallet(SQLiteDatabase db,Entry e){
        if(e.type==0 || e.value==0)return false;
        try(Cursor c=db.rawQuery("SELECT id,amount FROM entries WHERE app=? AND token=? AND stamp BETWEEN ? AND ? AND edited=0 AND note='' AND summary=0 AND (amount=? OR (amount=0 AND kind=0)) ORDER BY amount DESC LIMIT 2",
            new String[]{""+e.app,""+e.key,""+(e.time-3000),""+(e.time+3000),""+e.value})){
            if(!c.moveToFirst())return false;
            long id=c.getLong(0);
            if(c.getLong(1)==0 && c.getCount()!=1)return false;
            db.execSQL("UPDATE entries SET amount=?,kind=?,title=?,peer=? WHERE id=?",new Object[]{e.value,e.type,e.title,e.peer,id});
            return true;
        }
    }
    void saveManual(Entry e){
        getWritableDatabase().execSQL("INSERT INTO entries(stamp,app,token,kind,amount,title,note,edited,separate) VALUES(?,?,?,?,?,?,?,1,1)",
            new Object[]{e.time,e.app,e.key,e.type,e.value,e.title,e.note});
    }
    void saveNew(Entry e){
        SQLiteDatabase db=getWritableDatabase();
        if(Parser.wallet(e.app) && recoverWallet(db,e))return;
        try(Cursor c=db.rawQuery("SELECT 1 FROM entries WHERE stamp>? AND token=? AND app=? AND amount=? AND title=? LIMIT 1",
            new String[]{""+(e.time-3000),""+e.key,""+e.app,""+e.value,e.title})){
            if(c.moveToFirst())return;
        }
        insert(db,e);
    }
    void recover(Entry e){
        if(Parser.wallet(e.app)){recoverWallet(getWritableDatabase(),e);return;}
        if(e.app>1 || e.value<=0 || e.type==0)return;
        SQLiteDatabase db=getWritableDatabase();
        String[] args={""+e.app,""+e.value,""+(e.time-15000),""+(e.time+15000)};
        // Android can regroup notifications. Only recover a unique, untouched
        // entry, and require a close timestamp for a changed notification key.
        try(Cursor c=db.rawQuery("SELECT id,token,stamp,kind,edited,note FROM entries WHERE app=? AND amount=? AND stamp BETWEEN ? AND ? LIMIT 2",args)){
            if(c.getCount()!=1 || !c.moveToFirst())return;
            if(c.getInt(4)!=0 || !c.getString(5).isEmpty())return;
            if(c.getInt(3)==1 && e.type==1 && e.peer==Entry.MASKED_DANA && Math.abs(e.time-c.getLong(2))<=3000){
                db.execSQL("UPDATE entries SET peer=? WHERE id=? AND peer=-1 AND diary=1",new Object[]{e.peer,c.getLong(0)});
                return;
            }
            if(c.getInt(3)!=0)return;
            if(c.getInt(1)!=e.key && (!e.diary || Math.abs(e.time-c.getLong(2))>3000))return;
            db.execSQL("UPDATE entries SET kind=?,title=?,diary=? WHERE id=?",new Object[]{e.type,e.title,e.diary?1:0,c.getLong(0)});
        }
    }
    void detachCard(long id){
        getWritableDatabase().execSQL("UPDATE entries SET unlinked=1 WHERE id=? AND app IN (?,?)",new Object[]{id,Card.APP,Card.UOB_MAIL});
    }
    void detachReceipt(long id){
        getWritableDatabase().execSQL("UPDATE entries SET unlinked=1 WHERE id=? AND app=?",new Object[]{id,Flip.APP});
    }
    void detachExtra(long id){
        getWritableDatabase().execSQL("UPDATE entries SET unlinked=1 WHERE id=? AND app=2 AND amount=0",new Object[]{id});
    }
    void unlink(Entry e){
        getWritableDatabase().execSQL("UPDATE entries SET unlinked=1 WHERE id IN (?,?,?,?,?)",
            new Object[]{e.id,e.partner,e.linked,e.linkedPartner,e.receipt});
    }
    // Re-enable only the exact records that still form a unique transfer.
    void restore(Entry e){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            Entry candidate=null;
            for(Entry row:month(YearMonth.from(e.day()),e)){
                if(row.linked!=0 && (row.id==e.id || row.linked==e.id || row.partner==e.id || row.linkedPartner==e.id)){
                    candidate=row;break;
                }
            }
            if(candidate==null)throw new IllegalStateException("No unique match");
            db.execSQL("UPDATE entries SET unlinked=0 WHERE id IN (?,?,?,?,?)",
                new Object[]{candidate.id,candidate.partner,candidate.linked,candidate.linkedPartner,candidate.receipt});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void split(Entry e){
        getWritableDatabase().execSQL("UPDATE entries SET separate=1 WHERE id IN (?,?)",new Object[]{e.id,e.partner});
    }
    void change(Entry e,int type,long value,String note,int peer){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.execSQL("UPDATE entries SET kind=?,amount=?,note=?,peer=?,edited=1 WHERE id=?",new Object[]{type,value,note,peer,e.id});
            if(e.partner!=0)
                db.execSQL("UPDATE entries SET kind=?,amount=?,peer=?,edited=1 WHERE id=?",new Object[]{type,value,peer,e.partner});
            if(e.cardCopy!=0)
                db.execSQL("UPDATE entries SET kind=4,edited=1 WHERE id=? AND app IN (?,?)",new Object[]{e.cardCopy,Card.APP,Card.UOB_MAIL});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void clear(){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.delete("entries",null,null);
            db.delete("balances",null,null);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void setBalances(Map<Entry.Scope,Long> values,long now){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            for(Entry.Scope scope:values.keySet()){
                if(scope.balanceKey()<0)throw new IllegalArgumentException();
                Long value=values.get(scope);
                if(value==null)db.delete("balances","account=?",new String[]{""+scope.balanceKey()});
                else db.execSQL("INSERT OR REPLACE INTO balances(account,amount,stamp) VALUES(?,?,?)",
                    new Object[]{scope.balanceKey(),value,now});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    Map<Entry.Scope,Entry.Balance> balances(List<Entry.Scope> accounts){
        Map<Entry.Scope,Entry.Balance> result=new LinkedHashMap<>();
        long first=Long.MAX_VALUE;
        try(Cursor c=getWritableDatabase().rawQuery("SELECT account,amount,stamp FROM balances",null)){
            while(c.moveToNext())for(Entry.Scope scope:accounts)if(scope.balanceKey()>=0 && c.getInt(0)==scope.balanceKey()){
                result.put(scope,new Entry.Balance(c.getLong(1),c.getLong(2)));
                first=Math.min(first,c.getLong(2));
            }
        }
        if(!result.isEmpty()){
            for(Entry e:Entry.combine(readRows(first-4*Flip.WINDOW,Long.MAX_VALUE,null),first,Long.MAX_VALUE)){
                for(Map.Entry<Entry.Scope,Entry.Balance> item:result.entrySet())item.getValue().apply(item.getKey(),e);
            }
        }
        return result;
    }
    List<Entry> month(YearMonth m){return month(m,null);}
    private List<Entry> month(YearMonth m,Entry trial){
        return Entry.combine(readRows(Entry.start(m)-4*Flip.WINDOW,Entry.start(m.plusMonths(1))+4*Flip.WINDOW,trial),m);
    }
    private List<Entry> readRows(long start,long end,Entry trial){
        List<Entry> list=new ArrayList<>();
        try(Cursor c=getWritableDatabase().rawQuery("SELECT id,stamp,app,kind,amount,title,note,separate,edited,diary,peer,unlinked,token FROM entries WHERE summary=0 AND stamp>=? AND stamp<? ORDER BY stamp ASC,id ASC",
            new String[]{""+start,""+end})){
            while(c.moveToNext()){
                Entry e=new Entry();
                e.id=c.getLong(0);e.time=c.getLong(1);e.app=c.getInt(2);e.type=c.getInt(3);
                e.value=c.getLong(4);e.title=c.getString(5);e.note=c.getString(6);
                e.separate=c.getInt(7)!=0;e.edited=c.getInt(8)!=0;e.diary=c.getInt(9)!=0;
                e.peer=c.getInt(10);e.unlinked=c.getInt(11)!=0;e.key=c.getInt(12);
                if(trial!=null && e.value==trial.value && Math.abs(e.time-trial.time)<=Flip.WINDOW*2)e.unlinked=false;
                if(e.app>=Parser.CUSTOM)e.customName=prefs.getString("name_"+e.app,"Manual");
                list.add(e);
            }
        }
        return list;
    }
}

