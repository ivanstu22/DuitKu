package id.duitku.lab;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Main extends Activity {
    int ink=0xff102f31, muted=0xff52696c, paper=0xfff3f6f5,
        teal=0xff006b56, mint=0xff97f2c6, coral=0xffad4328, white=Color.WHITE;
    boolean dark;
    int surface=Color.WHITE,bankPanel=0xffdcefe9,creditPanel=0xffe7ebff,subtle=0xffe8f0ed,
        border=0xff8ab4aa,negative=0xffffe9dc,accent=0xff00765e,onAccent=Color.WHITE,
        violet=0xff4955b5,onViolet=Color.WHITE;
    static final String[] themes={"Ikuti sistem","Terang","Gelap"};
    int mode;
    void applyTheme(){
        prefs=getSharedPreferences("lab",0);
        mode=prefs.getInt("theme",0);
        int night=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        dark=mode==2 || mode==0 && night==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        if(dark){
            ink=0xffedf7f5;muted=0xffb0c6c3;paper=0xff0c1519;surface=0xff17252a;
            teal=0xff62e4c1;coral=0xffffa584;bankPanel=0xff153530;creditPanel=0xff232d48;
            subtle=0xff1d3135;border=0xff497773;negative=0xff472c27;
            accent=0xff55e2bc;onAccent=0xff06332c;violet=0xffadbaff;onViolet=0xff142657;
        }
    }
    void chooseTheme(){
        dialogBuilder().heading("Tema tampilan").choices(themes,mode,(d,i)->{
            d.dismiss();
            if(i!=mode){prefs.edit().putInt("theme",i).apply();recreate();}
        }).negative("Batal",null).show();
    }
    SharedPreferences prefs;
    final Entry.Period period=new Entry.Period(LocalDate.now());
    Book book;
    Map<Entry.Scope,Entry.Balance> balances=new LinkedHashMap<>();
    ListView list;
    LinearLayout header;
    TextView active;
    final Set<LocalDate> openDays=new HashSet<>();
    YearMonth shownMonth;
    Entry.Scope scope=Entry.Scope.ALL,primaryAccount=Entry.Scope.BCA;
    final List<Entry.Scope> catalog=new ArrayList<>(),activeCash=new ArrayList<>();
    void refreshAccounts(){
        catalog.clear();activeCash.clear();
        catalog.addAll(Arrays.asList(Entry.CASH));
        int next=prefs.getInt("nextAccount",Parser.CUSTOM);
        for(int id=Parser.CUSTOM;id<next;id++){
            String name=prefs.getString("name_"+id,null);
            if(name!=null)catalog.add(new Entry.Scope(name,id));
        }
        int main=prefs.getInt("primaryAccount",0);
        for(Entry.Scope a:catalog)if(!prefs.getBoolean("hidden_"+a.account,false))activeCash.add(a);
        if(activeCash.isEmpty())activeCash.add(Entry.Scope.BCA);
        primaryAccount=activeCash.get(0);
        for(Entry.Scope a:activeCash)if(a.account==main)primaryAccount=a;
        scope=Entry.Scope.ALL;shownMonth=null;
    }
    List<Entry.Scope> filters(){
        List<Entry.Scope> list=new ArrayList<>();
        list.add(Entry.Scope.ALL);list.addAll(activeCash);list.add(Entry.Scope.CARDS);
        list.addAll(Arrays.asList(Entry.CREDIT));return list;
    }
    LocalDate newest;
    boolean masked;
    final Map<TextView,Entry.Balance> balanceLabels=new LinkedHashMap<>();
    String displayBalance(Entry.Balance b){
        return masked?"\u2022\u2022\u2022\u2022\u2022\u2022":b==null?"Belum diatur":Entry.money(b.current);
    }
    void updateEye(ImageButton button){
        button.setContentDescription(masked?"Tampilkan saldo dan limit":"Sembunyikan saldo dan limit");
        button.setBackground(press(masked?bankPanel:surface,border,16));
        button.invalidate();
    }
    ImageButton eyeButton(){
        ImageButton eye=new ImageButton(this){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path outline=new Path();
            protected void onDraw(Canvas c){
                super.onDraw(c);
                c.save();
                float unit=Math.min(getWidth(),getHeight())/48f;
                c.translate(getWidth()/2f,getHeight()/2f);c.scale(unit,unit);
                pen.setColor(masked?teal:ink);pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(2);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
                outline.reset();outline.moveTo(-11,0);outline.cubicTo(-5,-10,5,-10,11,0);
                outline.cubicTo(5,10,-5,10,-11,0);outline.close();
                c.drawPath(outline,pen);c.drawCircle(0,0,3.2f,pen);
                if(masked){
                    pen.setColor(bankPanel);pen.setStrokeWidth(5);c.drawLine(-9,-9,9,9,pen);
                    pen.setColor(teal);pen.setStrokeWidth(2);c.drawLine(-9,-9,9,9,pen);
                }
                c.restore();
            }
        };
        updateEye(eye);
        eye.setOnClickListener(v->{
            masked=!masked;
            prefs.edit().putBoolean("maskBalances",masked).apply();
            for(Map.Entry<TextView,Entry.Balance> label:balanceLabels.entrySet())
                label.getKey().setText(displayBalance(label.getValue()));
            updateEye(eye);
            eye.announceForAccessibility(masked?"Saldo dan limit disembunyikan":"Saldo dan limit ditampilkan");
        });
        return eye;
    }
    ImageButton menuButton(){
        ImageButton button=new ImageButton(this);
        button.setContentDescription("Buka menu DuitKu");
        button.setBackground(press(accent,0,16));
        button.setImageDrawable(new Drawable(){
            final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
            public void draw(Canvas canvas){
                Rect box=getBounds();
                brush.setColor(onAccent);brush.setStrokeCap(Paint.Cap.ROUND);brush.setStrokeWidth(dp(2));
                for(int i=-1;i<=1;i++){
                    float y=box.exactCenterY()+dp(6)*i;
                    canvas.drawLine(box.exactCenterX()-dp(10),y,box.exactCenterX()+dp(10),y,brush);
                }
            }
            public int getIntrinsicWidth(){return dp(24);}
            public int getIntrinsicHeight(){return dp(24);}
            public int getOpacity(){return PixelFormat.TRANSLUCENT;}
            public void setAlpha(int alpha){brush.setAlpha(alpha);}
            public void setColorFilter(ColorFilter filter){brush.setColorFilter(filter);}
        });
        button.setScaleType(ImageView.ScaleType.CENTER);button.setPadding(0,0,0,0);
        button.setOnClickListener(v->options());
        return button;
    }
    int generation;
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    GradientDrawable fill(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    Drawable press(int base,int stroke,int radius){
        GradientDrawable bg=fill(base,radius);
        if(stroke!=0)bg.setStroke(dp(1),stroke);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x36ffffff:0x30002e29),bg,null);
    }
    void pill(TextView t,int base,int foreground){
        t.setBackground(press(base,0,12));t.setTextColor(foreground);
        t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(6),dp(12),dp(6));
        t.setMinHeight(dp(36));t.setElevation(dp(2));
    }
    Panel dialogBuilder(){return new Panel();}
    class Panel extends Dialog {
        String heading;
        View content;
        final Map<Integer,TextView> buttons=new HashMap<>();
        Panel(){
            super(Main.this);
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setDimAmount(.62f);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            setCanceledOnTouchOutside(true);
        }
        Panel heading(String title){heading=title;return this;}
        Panel message(String message){
            LinearLayout l=group(null,false,0);
            TextView t=text(l,message,15,muted,false);
            t.setLineSpacing(dp(3),1);t.setPadding(0,dp(4),0,dp(6));
            content=l;return this;
        }
        Panel content(View view){content=view;return this;}
        Panel choices(String[] labels,int selected,DialogInterface.OnClickListener callback){
            LinearLayout rows=group(null,false,0);
            for(int i=0;i<labels.length;i++){
                final int index=i;
                boolean chosen=i==selected;
                LinearLayout row=group(rows,true,0);
                row.setMinimumHeight(dp(52));row.setPadding(dp(14),dp(8),dp(14),dp(8));
                row.setBackground(press(chosen?bankPanel:surface,chosen?teal:0,14));
                ((LinearLayout.LayoutParams)row.getLayoutParams()).bottomMargin=dp(6);
                stretch(text(row,labels[i],15,chosen?teal:ink,true));
                text(row,chosen?"\u2713":"\u203a",20,chosen?teal:muted,true);
                row.setSelected(chosen);row.setFocusable(true);
                row.setContentDescription(labels[i]);
                row.setOnClickListener(v->callback.onClick(this,index));
            }
            content=rows;return this;
        }
        Panel positive(String label,DialogInterface.OnClickListener listener){return button(-1,label,listener);}
        Panel negative(String label,DialogInterface.OnClickListener listener){return button(-2,label,listener);}
        Panel button(int which,String label,DialogInterface.OnClickListener listener){
            TextView t=new TextView(Main.this);
            t.setText(label);t.setTypeface(Typeface.DEFAULT_BOLD);t.setTextSize(15);
            t.setGravity(Gravity.CENTER);t.setMinHeight(dp(50));t.setFocusable(true);
            t.setPadding(dp(8),dp(8),dp(8),dp(8));
            boolean danger=label.equals("Hapus") || label.equals("Arsipkan");
            if(which==-1){
                t.setBackground(press(danger?0xffb4332b:accent,0,14));
                t.setTextColor(danger?white:onAccent);
            }else{
                t.setBackground(press(which==-3?bankPanel:surface,which==-3?0:border,14));
                t.setTextColor(which==-3?teal:ink);
            }
            t.setOnClickListener(v->{dismiss();if(listener!=null)listener.onClick(this,which);});
            buttons.put(which,t);return this;
        }
        TextView getButton(int which){return buttons.get(which);}
        @Override protected void onCreate(Bundle state){
            super.onCreate(state);
            LinearLayout body=group(null,false,18);
            body.setBackground(fill(paper,24));
            if(heading!=null){
                TextView h=text(body,heading,20,ink,true);
                h.setPadding(0,0,0,dp(14));
            }
            ScrollView scroll;
            if(content instanceof ScrollView)scroll=(ScrollView)content;
            else {scroll=new ScrollView(Main.this);scroll.addView(content);}
            View form=scroll.getChildAt(0);
            form.setPadding(0,0,0,0);
            if(form instanceof LinearLayout){
                LinearLayout fields=(LinearLayout)form;
                for(int i=0;i<fields.getChildCount();i++){
                    View v=fields.getChildAt(i);
                    if(v instanceof EditText || v instanceof Spinner || v.isClickable()){
                        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
                        if(i>0)lp.topMargin=Math.max(lp.topMargin,dp(8));
                        lp.bottomMargin=Math.max(lp.bottomMargin,dp(4));
                    }
                }
            }
            scroll.setVerticalScrollBarEnabled(false);
            body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
            if(buttons.containsKey(-3)){
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                lp.topMargin=dp(10);body.addView(buttons.get(-3),lp);
            }
            if(buttons.containsKey(-1)||buttons.containsKey(-2)){
                LinearLayout footer=group(body,true,0);footer.setPadding(0,dp(12),0,0);
                for(int id:new int[]{-2,-1})if(buttons.containsKey(id)){
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
                    if(footer.getChildCount()>0)lp.setMarginStart(dp(10));
                    footer.addView(buttons.get(id),lp);
                }
            }
            setContentView(body);
            int width=Math.min(dp(440),Main.this.getWindow().getDecorView().getWidth()-dp(28));
            getWindow().setLayout(width,-2);
        }
    }
    Spinner selector(String label){
        Spinner field=new Spinner(this){
            final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void dispatchDraw(Canvas c){
                super.dispatchDraw(c);
                line.setColor(teal);line.setStrokeWidth(dp(2));line.setStrokeCap(Paint.Cap.ROUND);
                float x=getWidth()-dp(20),y=getHeight()/2f;
                c.drawLine(x-dp(5),y-dp(2),x,y+dp(3),line);
                c.drawLine(x,y+dp(3),x+dp(5),y-dp(2),line);
            }
            @Override public boolean performClick(){
                if(getCount()==0)return false;
                String[] labels=new String[getCount()];
                for(int i=0;i<labels.length;i++)labels[i]=String.valueOf(getItemAtPosition(i));
                dialogBuilder().heading(label).choices(labels,getSelectedItemPosition(),(d,i)->{
                    d.dismiss();setSelection(i);
                }).negative("Batal",null).show();
                return true;
            }
        };
        field.setBackground(press(surface,border,13));field.setPadding(dp(8),0,dp(36),0);
        return field;
    }
    EditText input(){
        EditText t=new EditText(this);
        t.setTextSize(15);t.setTextColor(ink);t.setHintTextColor(muted);
        t.setMinHeight(dp(50));t.setBackground(press(surface,border,13));
        t.setPadding(dp(12),dp(8),dp(12),dp(8));
        t.setOnFocusChangeListener((v,focus)->v.setBackground(press(surface,focus?teal:border,13)));
        return t;
    }
    LinearLayout group(LinearLayout parent,boolean row,int padding){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(row?0:1);l.setGravity(Gravity.CENTER_VERTICAL);
        int p=dp(padding);l.setPadding(p,p,p,p);
        if(parent!=null)parent.addView(l,new LinearLayout.LayoutParams(-1,-2));
        return l;
    }
    void stretch(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    TextView text(LinearLayout parent,String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(2),0,dp(2));if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(t,new LinearLayout.LayoutParams(-2,-2));return t;
    }
    TextView action(LinearLayout l,String s,View.OnClickListener f){
        TextView t=text(l,s,15,teal,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));
        t.setPadding(dp(6),dp(3),dp(6),dp(3));t.setMinWidth(dp(48));t.setBackground(press(surface,border,14));t.setOnClickListener(f);t.setFocusable(true);return t;
    }
    void fit(TextView t,int max){
        t.setMaxLines(1);t.setAutoSizeTextTypeUniformWithConfiguration(10,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        t.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(max+12)));
    }
    String date(long time,String pattern){
        return DateTimeFormatter.ofPattern(pattern,Entry.ID).format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()));
    }
    public void onCreate(Bundle state){
        applyTheme();
        super.onCreate(state);
        getWindow().setBackgroundDrawable(new ColorDrawable(paper));
        if(android.os.Build.VERSION.SDK_INT>=29)getWindow().getDecorView().setForceDarkAllowed(false);
        // Allow intentional screenshots while keeping financial data out of Recents.
        if(android.os.Build.VERSION.SDK_INT>=33)setRecentsScreenshotEnabled(false);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        masked=prefs.getBoolean("maskBalances",false);
        book=Book.get(this);refreshAccounts();
        LinearLayout root=group(null,false,0);root.setBackgroundColor(paper);
        root.setOnApplyWindowInsetsListener((v,w)->{v.setPadding(dp(18)+w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop(),dp(18)+w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom());return w;});
        LinearLayout top=group(root,true,0);top.setMinimumHeight(dp(60));
        TextView logo=text(top,"DuitKu",25,ink,true);fit(logo,25);logo.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));
        active=text(top,"",12,teal,true);
        active.setPadding(dp(10),dp(5),dp(10),dp(5));
        active.setGravity(Gravity.CENTER);active.setMinimumHeight(dp(44));
        active.setVisibility(View.GONE);
        active.setOnClickListener(v->{
            if(connectionStatus().equals("Terputus"))ensureReader();
            else connectionPanel();
        });
        LinearLayout.LayoutParams eyeSize=new LinearLayout.LayoutParams(dp(48),dp(48));
        eyeSize.setMarginStart(dp(8));top.addView(eyeButton(),eyeSize);
        LinearLayout.LayoutParams menuSize=new LinearLayout.LayoutParams(dp(48),dp(48));
        menuSize.setMarginStart(dp(7));top.addView(menuButton(),menuSize);
        list=new ListView(this);list.setDivider(new ColorDrawable(paper));list.setDividerHeight(dp(6));
        list.setVerticalScrollBarEnabled(false);list.setPadding(0,0,0,dp(24));
        header=group(null,false,0);list.addHeaderView(header,null,false);
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    final BroadcastReceiver clock=new BroadcastReceiver(){
        public void onReceive(Context context,Intent intent){
            if(!period.today.equals(LocalDate.now()) || !Intent.ACTION_TIME_TICK.equals(intent.getAction()))load();
        }
    };
    protected void onResume(){
        super.onResume();
        IntentFilter changes=new IntentFilter(Intent.ACTION_TIME_TICK);
        changes.addAction(Intent.ACTION_DATE_CHANGED);
        changes.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        changes.addAction(Intent.ACTION_TIME_CHANGED);
        registerReceiver(clock,changes);
        Reader.refresh=this::load;
        ensureReader();
    }
    protected void onPause(){unregisterReceiver(clock);Reader.refresh=null;super.onPause();}
    void ensureReader(){
        Recovery.schedule(this);
        Recovery.check(this);
        load();
    }
    String connectionStatus(){
        if(!Recovery.enabled(this))return "Dijeda";
        if(!Recovery.allowed(this))return "Izin mati";
        if(Reader.connected)return "Aktif";
        return Recovery.running()?"Menyambung":"Terputus";
    }
    void connectionPanel(){
        boolean on=Recovery.enabled(this),access=Recovery.allowed(this);
        String info=!on?"Pencatatan dijeda. Mulai lagi untuk membaca notifikasi transaksi baru.":
            !access?"Izinkan akses notifikasi untuk DuitKu di pengaturan Android.":
            Reader.connected?"Pembaca notifikasi terhubung. DuitKu bisa mencatat di latar belakang tanpa koneksi ke laptop.":
            Recovery.running()?"DuitKu sedang meminta Android menyambungkan kembali pembaca notifikasi.":
            "Notifikasi baru bisa terlewat. Coba sambungkan lagi. Jika masih gagal, matikan lalu nyalakan akses notifikasi DuitKu di pengaturan.";
        if(on && access)info+=Recovery.scheduled?"\n\nPemeriksaan latar belakang terjadwal. Android mengatur waktu pelaksanaannya.":"\n\nPemeriksaan latar belakang belum terjadwal.";
        Panel panel=dialogBuilder().heading("Pembaca notifikasi").message(info).negative("Tutup",null);
        if(!on)panel.positive("Mulai lagi",(d,w)->{prefs.edit().putBoolean("enabled",true).apply();ensureReader();});
        else if(!access)panel.positive("Atur izin",(d,w)->settings());
        else if(!Reader.connected || !Recovery.scheduled){
            panel.positive("Coba lagi",(d,w)->{Recovery.stop();ensureReader();});
            panel.button(-3,"Atur akses notifikasi",(d,w)->settings());
        }
        panel.show();
    }
    void error(){runOnUiThread(()->Toast.makeText(this,"Riwayat tidak bisa diakses. Coba buka kembali.",Toast.LENGTH_LONG).show());}
    void load(){
        final int token=++generation;
        if(!period.today.equals(LocalDate.now())){
            period.update(LocalDate.now());shownMonth=null;
        }
        YearMonth selected=period.month();
        List<Entry.Scope> accounts=filters();
        Book.queue.execute(()->{
            try{
                List<Entry> data=book.month(selected);
                Map<Entry.Scope,Entry.Balance> latest=book.balances(accounts);
                runOnUiThread(()->{if(!isDestroyed() && generation==token){balances=latest;draw(data);}});
            }catch(RuntimeException ex){error();}
        });
    }
    void navigate(LocalDate date,boolean daily){
        period.select(date);period.daily=daily;
        shownMonth=null;list.setSelection(0);load();
    }
    void changeMonth(int delta){
        navigate(delta==0?period.today:period.focus.plusMonths(delta),period.daily);
    }
    void showCalendar(DatePickerDialog picker){
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
        for(int which:new int[]{-2,-1}){
            Button b=picker.getButton(which);
            b.setAllCaps(false);b.setTextSize(15);
            b.setText(which==-1?"Pilih":"Batal");
            b.setTextColor(which==-1?onAccent:ink);
            b.setBackground(press(which==-1?accent:surface,which==-1?0:border,14));
            b.setMinHeight(dp(48));b.setPadding(dp(18),0,dp(18),0);
            if(b.getLayoutParams() instanceof ViewGroup.MarginLayoutParams){
                ViewGroup.MarginLayoutParams lp=(ViewGroup.MarginLayoutParams)b.getLayoutParams();
                lp.setMarginStart(dp(8));lp.bottomMargin=dp(6);b.setLayoutParams(lp);
            }
        }
    }
    void calendar(){
        LocalDate date=period.focus;
        DatePickerDialog picker=new DatePickerDialog(this,(p,y,m,d)->navigate(LocalDate.of(y,m+1,d),true),
            date.getYear(),date.getMonthValue()-1,date.getDayOfMonth());
        showCalendar(picker);
    }
    void balanceBar(){
        Entry.Scope account=scope==Entry.Scope.ALL?primaryAccount:scope;
        if(account.account<0)return;
        Entry.Balance balance=balances.get(account);
        String title=account==primaryAccount?"Saldo utama \u00b7 "+account.label:"Saldo "+account.label+" sekarang";
        LinearLayout bar=group(header,false,0);
        bar.setPadding(dp(14),dp(6),dp(12),dp(6));
        LinearLayout primary=group(bar,true,0);
        bar.setBackground(press(bankPanel,0,16));
        ((LinearLayout.LayoutParams)bar.getLayoutParams()).bottomMargin=dp(10);
        LinearLayout info=group(primary,false,0);stretch(info);
        text(info,title,13,muted,true);
        TextView amount=text(info,displayBalance(balance),21,ink,true);
        fit(amount,21);balanceLabels.put(amount,balance);
        pill(text(primary,"Atur saldo  \u276f",13,onAccent,true),accent,onAccent);
        if(account==primaryAccount && activeCash.size()>1){
            View divider=new View(this);divider.setBackgroundColor(dark?0x3555e2bc:0x24006b56);
            LinearLayout.LayoutParams rule=new LinearLayout.LayoutParams(-1,dp(1));
            rule.setMargins(0,dp(4),0,dp(3));bar.addView(divider,rule);
            List<Entry.Scope> others=new ArrayList<>(activeCash);
            others.remove(account);
            for(int i=0;i<others.size();i+=2)walletRow(bar,others.get(i),i+1<others.size()?others.get(i+1):null);
        }
        bar.setContentDescription("Atur saldo rekening");
        bar.setFocusable(true);bar.setOnClickListener(v->balanceDialog());
    }
    void walletRow(LinearLayout bar,Entry.Scope left,Entry.Scope right){
        LinearLayout row=group(bar,true,0);
        for(Entry.Scope wallet:new Entry.Scope[]{left,right}){
            LinearLayout cell=group(row,false,0);stretch(cell);
            if(wallet==null)continue;
            cell.setPadding(wallet==left?0:dp(6),dp(2),wallet==left?dp(6):0,0);
            text(cell,wallet.label,12,muted,false).setPadding(0,0,0,0);
            Entry.Balance b=balances.get(wallet);
            TextView value=text(cell,displayBalance(b),14,ink,true);
            balanceLabels.put(value,b);
            value.setPadding(0,0,0,0);fit(value,14);
        }
    }
    void creditBar(){
        if(scope!=Entry.Scope.ALL && scope!=primaryAccount && scope!=Entry.Scope.CARDS && !scope.credit())return;
        LinearLayout bar=group(header,false,0);
        bar.setPadding(dp(14),dp(7),dp(12),dp(7));
        bar.setBackground(press(creditPanel,0,16));
        ((LinearLayout.LayoutParams)bar.getLayoutParams()).bottomMargin=dp(10);
        LinearLayout top=group(bar,true,0);
        stretch(text(top,"Sisa limit kartu kredit",14,ink,true));
        pill(text(top,"Atur limit  \u276f",13,onViolet,true),violet,onViolet);
        walletRow(bar,Entry.Scope.BCA_CARD,Entry.Scope.UOB_CARD);
        bar.setContentDescription("Atur limit kartu kredit");
        bar.setFocusable(true);bar.setOnClickListener(v->balanceDialog(true));
    }
    void balanceDialog(){balanceDialog(false);}
    void balanceDialog(boolean credit){
        Entry.Scope[] accounts=credit?Entry.CREDIT:activeCash.toArray(new Entry.Scope[0]);
        ScrollView scroll=new ScrollView(this);
        LinearLayout form=group(null,false,18);scroll.addView(form);
        text(form,credit?"Isi sisa limit yang tersedia sekarang, tanpa titik. Kosongkan kartu yang tidak ingin diubah.":"Masukkan saldo sekarang tanpa titik. Kosongkan kolom yang tidak ingin diubah. Isi 0 untuk saldo nol.",14,ink,false);
        Map<Entry.Scope,EditText> inputs=new LinkedHashMap<>();
        Map<Entry.Scope,CheckBox> removals=new LinkedHashMap<>();
        for(Entry.Scope account:accounts){
            Entry.Balance b=balances.get(account);
            LinearLayout row=group(form,true,0);row.setPadding(0,dp(12),0,0);
            stretch(text(row,account.label,16,teal,true));
            text(row,displayBalance(b),14,ink,true);
            if(b!=null)text(form,"Diatur "+date(b.since,"d MMM yyyy, HH:mm"),12,muted,false);
            LinearLayout field=group(form,true,0);
            text(field,"Rp  ",16,muted,true);
            EditText amount=input();
            amount.setSingleLine();amount.setInputType(InputType.TYPE_CLASS_NUMBER);
            if(masked)amount.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
            amount.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            amount.setContentDescription((credit?"Sisa limit ":"Saldo ")+account.label);
            amount.setHint(credit?"Sisa limit":b==null?"Masukkan saldo":"Koreksi saldo");
            field.addView(amount);stretch(amount);inputs.put(account,amount);
            if(b!=null){
                CheckBox remove=new CheckBox(this);remove.setText("Lepas");
                remove.setContentDescription((credit?"Lepas limit ":"Lepas saldo ")+account.label);
                remove.setMinHeight(dp(48));remove.setTextSize(14);remove.setTextColor(muted);
                remove.setButtonTintList(android.content.res.ColorStateList.valueOf(teal));
                remove.setOnCheckedChangeListener((button,checked)->{
                    amount.setEnabled(!checked);amount.setAlpha(checked?.45f:1);
                    button.setTextColor(checked?coral:muted);
                });
                field.addView(remove);removals.put(account,remove);
            }
        }
        text(form,credit?"Belanja setelah disimpan mengurangi limit kartu yang dipakai. Pelunasan dari BCA menambah limit jika kartu tujuan dikenali. Cocokkan kembali dengan bank setelah pembayaran atau refund.":"Saldo berubah sesuai transaksi yang terbaca setelah disimpan. Cocokkan dengan aplikasi masing-masing. Koreksi dan lepas saldo tidak mengubah riwayat.",13,muted,false);
        Panel dialog=dialogBuilder().heading(credit?"Sisa limit kartu kredit":"Atur saldo").content(scroll)
            .negative("Batal",null).positive("Simpan",null);
        dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{
            Map<Entry.Scope,Long> values=new LinkedHashMap<>();
            for(Entry.Scope account:accounts){
                if(removals.containsKey(account) && removals.get(account).isChecked()){
                    values.put(account,null);continue;
                }
                EditText field=inputs.get(account);
                String raw=field.getText().toString();
                if(raw.isEmpty())continue;
                if(!raw.matches("[0-9]{1,12}")){
                    field.requestFocus();field.setError("Isi maksimal 12 digit tanpa titik");return;
                }
                values.put(account,Long.parseLong(raw));
            }
            if(values.isEmpty()){dialog.dismiss();return;}
            long now=System.currentTimeMillis();
            v.setEnabled(false);
            Book.queue.execute(()->{
                try{
                    book.setBalances(values,now);
                    runOnUiThread(()->{if(!isDestroyed()){dialog.dismiss();load();Toast.makeText(this,credit?"Sisa limit diperbarui":"Saldo diperbarui",Toast.LENGTH_SHORT).show();}});
                }catch(RuntimeException ex){
                    runOnUiThread(()->{v.setEnabled(true);Toast.makeText(this,credit?"Limit gagal disimpan":"Saldo gagal disimpan",Toast.LENGTH_LONG).show();});
                }
            });
        });
    }
    void periodTabs(){
        LinearLayout bar=group(header,true,0);
        LinearLayout tabs=group(bar,true,3);stretch(tabs);tabs.setBackground(fill(subtle,16));
        for(int i=0;i<2;i++){
            boolean daily=i==1,selected=daily==period.daily;
            TextView tab=action(tabs,daily?"Harian":"Bulanan",v->navigate(period.focus,daily));
            stretch(tab);tab.setMinHeight(dp(48));tab.setTextSize(14);tab.setSelected(selected);
            tab.setContentDescription(daily?"Tampilan harian":"Tampilan bulanan");
            tab.setBackground(press(selected?accent:subtle,0,13));tab.setTextColor(selected?onAccent:ink);
        }
        TextView today=action(bar,"Hari ini",v->navigate(LocalDate.now(),true));
        today.setMinHeight(dp(54));today.setPadding(dp(14),0,dp(14),0);today.setTextSize(14);
        today.setBackground(press(surface,border,14));
        ((LinearLayout.LayoutParams)today.getLayoutParams()).setMarginStart(dp(8));
        today.setContentDescription("Ke hari ini");
    }
    void dayStrip(){
        LinearLayout strip=group(header,true,0);
        strip.setPadding(0,0,0,dp(10));
        action(strip,"\u276e",v->navigate(period.focus.minusDays(1),true)).setContentDescription("Hari sebelumnya");
        LocalDate start=period.stripStart();
        for(int i=0;i<5;i++){
            LocalDate day=start.plusDays(i);
            boolean selected=day.equals(period.focus);
            TextView cell=action(strip,day.format(DateTimeFormatter.ofPattern("EEE\ndd",Entry.ID)),v->navigate(day,true));
            stretch(cell);cell.setPadding(0,0,0,0);cell.setMinWidth(0);cell.setMinHeight(dp(54));cell.setTextSize(14);
            cell.setContentDescription(day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",Entry.ID)));
            cell.setSelected(selected);
            cell.setTextColor(selected?onAccent:ink);
            cell.setBackground(press(selected?accent:day.equals(period.today)?bankPanel:surface,0,12));
            ((LinearLayout.LayoutParams)cell.getLayoutParams()).setMargins(dp(2),0,dp(2),0);
            if(day.isAfter(period.today)){cell.setEnabled(false);cell.setAlpha(.25f);}
        }
        TextView next=action(strip,"\u276f",v->navigate(period.focus.plusDays(1),true));
        next.setContentDescription("Hari berikutnya");
        if(period.focus.equals(period.today)){next.setEnabled(false);next.setAlpha(.2f);}
    }
    void accountsChanged(SharedPreferences.Editor editor){
        editor.apply();refreshAccounts();list.setSelection(0);load();
    }
    boolean isWallet(Entry.Scope a){
        return Parser.wallet(a.account) || prefs.getBoolean("wallet_"+a.account,false);
    }
    void manageAccounts(){
        Dialog sheet=new Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window=sheet.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.62f);
        LinearLayout body=group(null,false,16);
        body.setBackground(fill(paper,26));
        LinearLayout heading=group(body,true,0);
        TextView title=text(heading,"Rekening & e-wallet",20,ink,true);
        fit(title,20);title.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));
        TextView close=action(heading,"\u00d7",v->sheet.dismiss());
        close.setTextSize(24);close.setContentDescription("Tutup daftar rekening");
        ScrollView scroll=new ScrollView(this);
        LinearLayout items=group(null,false,0);
        scroll.addView(items);
        body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        accountRow(sheet,items,primaryAccount);
        String[] sections={"REKENING BANK","E-WALLET","ARSIP"};
        for(int section=0;section<sections.length;section++){
            boolean first=true;
            for(Entry.Scope a:catalog){
                if(a==primaryAccount)continue;
                int category=!activeCash.contains(a)?2:isWallet(a)?1:0;
                if(section!=category)continue;
                if(first){
                    TextView label=text(items,sections[section],12,muted,true);
                    label.setLetterSpacing(.09f);label.setPadding(dp(3),dp(15),0,dp(1));first=false;
                }
                accountRow(sheet,items,a);
            }
        }
        TextView add=action(body,"+  Tambah rekening atau e-wallet",v->{sheet.dismiss();addAccount();});
        pill(add,accent,onAccent);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));lp.topMargin=dp(14);add.setLayoutParams(lp);
        sheet.setContentView(body);sheet.setCanceledOnTouchOutside(true);sheet.show();
        int width=Math.min(dp(440),getWindow().getDecorView().getWidth()-dp(28));
        window.setLayout(width,-2);
    }
    void accountRow(Dialog sheet,LinearLayout items,Entry.Scope account){
        boolean main=account==primaryAccount,archived=!activeCash.contains(account),wallet=isWallet(account);
        LinearLayout row=group(items,true,0);
        row.setPadding(dp(12),dp(9),dp(14),dp(9));
        ((LinearLayout.LayoutParams)row.getLayoutParams()).topMargin=dp(main?10:6);
        row.setBackground(main?fill(bankPanel,16):press(surface,0,16));
        int tint=archived?muted:wallet?(dark?violet:0xff4553ae):teal;
        TextView mark=text(row,account.label.substring(0,account.label.offsetByCodePoints(0,1)).toUpperCase(Entry.ID),16,tint,true);
        mark.setGravity(Gravity.CENTER);mark.setPadding(0,0,0,0);
        mark.setBackground(fill(main?accent:archived?subtle:wallet?creditPanel:bankPanel,12));
        if(main)mark.setTextColor(onAccent);
        mark.setLayoutParams(new LinearLayout.LayoutParams(dp(38),dp(38)));
        LinearLayout middle=group(row,false,0);stretch(middle);middle.setPadding(dp(12),0,dp(6),0);
        TextView name=text(middle,account.label,16,archived?muted:ink,true);
        name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
        if(main){
            text(middle,wallet?"E-wallet":"Rekening bank",12,muted,false);
            TextView tag=text(row,"\u2605  Utama",12,onAccent,true);
            tag.setPadding(dp(10),dp(6),dp(10),dp(6));tag.setBackground(fill(accent,14));
            return;
        }
        TextView arrow=text(row,archived?"Pulihkan  \u276f":"\u276f",14,teal,true);
        arrow.setGravity(Gravity.CENTER);arrow.setMinWidth(dp(30));arrow.setMinHeight(dp(30));
        if(!archived)arrow.setBackground(fill(subtle,11));
        row.setFocusable(true);
        row.setContentDescription((archived?"Pulihkan ":"Kelola ")+account.label);
        row.setOnClickListener(v->{
            sheet.dismiss();
            if(archived){
                dialogBuilder().heading(account.label).message("Tampilkan lagi akun ini beserta saldonya?")
                    .negative("Batal",null).positive("Pulihkan",(d,w)->accountsChanged(prefs.edit().remove("hidden_"+account.account))).show();
                return;
            }
            Panel options=dialogBuilder().heading(account.label);
            LinearLayout actions=group(null,false,0);
            text(actions,isWallet(account)?"E-wallet":"Rekening bank",14,muted,false);
            accountAction(actions,"Jadikan utama","Tampilkan saldo ini paling atas di beranda.",false,tap->{
                options.dismiss();accountsChanged(prefs.edit().putInt("primaryAccount",account.account));
            });
            accountAction(actions,"Arsipkan","Sembunyikan akun tanpa menghapus riwayat.",true,tap->{
                options.dismiss();
                dialogBuilder().heading("Arsipkan "+account.label+"?")
                    .message("Saldo dan filter akun disembunyikan. Riwayat dan pencatatan otomatis tetap aktif di Semua rekening.")
                    .negative("Batal",null).positive("Arsipkan",(x,y)->accountsChanged(prefs.edit().putBoolean("hidden_"+account.account,true))).show();
            });
            options.content(actions).negative("Kembali",(d,w)->manageAccounts()).show();
        });
    }
    void accountAction(LinearLayout list,String label,String hint,boolean archive,View.OnClickListener click){
        LinearLayout row=group(list,true,14);
        ((LinearLayout.LayoutParams)row.getLayoutParams()).topMargin=dp(10);
        row.setBackground(press(archive?surface:bankPanel,archive?0:teal,16));
        TextView mark=text(row,archive?"\u2193":"\u2605",20,archive?coral:onAccent,true);
        mark.setBackground(fill(archive?negative:accent,12));mark.setGravity(Gravity.CENTER);
        mark.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout details=group(row,false,0);stretch(details);details.setPadding(dp(12),0,dp(6),0);
        text(details,label,16,archive?ink:teal,true);
        text(details,hint,13,muted,false);
        text(row,"\u203a",24,muted,false);
        row.setFocusable(true);row.setOnClickListener(click);
    }
    void addAccount(){
        LinearLayout form=group(null,false,18);
        Spinner kind=selector("Jenis akun");
        kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Rekening bank","E-wallet"}));
        form.addView(kind,new LinearLayout.LayoutParams(-1,dp(50)));
        EditText name=input();name.setSingleLine();name.setHint("Nama akun");form.addView(name);
        CheckBox main=new CheckBox(this);main.setMinHeight(dp(48));main.setTextColor(ink);main.setButtonTintList(android.content.res.ColorStateList.valueOf(teal));main.setText("Jadikan utama");form.addView(main);
        text(form,"Gunakan nama singkat tanpa nomor rekening. Isi saldo lewat Atur saldo. Akun tambahan memakai pencatatan manual.",13,muted,false);
        Panel d=dialogBuilder().heading("Tambah akun").content(form)
            .positive("Tambah",null).negative("Batal",null);
        d.show();d.getButton(-1).setOnClickListener(v->{
            String label=name.getText().toString().trim().replaceAll("\\s+"," ");
            if(label.isEmpty() || label.length()>20 || label.matches(".*[0-9]{5,}.*")){
                name.setError("Isi nama maksimal 20 karakter tanpa nomor rekening");return;
            }
            List<Entry.Scope> used=filters();used.addAll(catalog);
            for(Entry.Scope a:used)if(a.label.equalsIgnoreCase(label)){name.setError("Nama sudah digunakan");return;}
            int id=prefs.getInt("nextAccount",Parser.CUSTOM);
            SharedPreferences.Editor editor=prefs.edit().putInt("nextAccount",id+1).putString("name_"+id,label)
                .putBoolean("wallet_"+id,kind.getSelectedItemPosition()==1);
            if(main.isChecked())editor.putInt("primaryAccount",id);
            accountsChanged(editor);d.dismiss();
        });
    }
    void manualEntry(){
        LinearLayout form=group(null,false,18);
        List<String> names=new ArrayList<>();
        for(Entry.Scope a:activeCash)names.add(a.label);
        Spinner source=selector("Sumber dana"),kind=selector("Jenis transaksi");
        source.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,names));
        source.setSelection(activeCash.indexOf(activeCash.contains(scope)?scope:primaryAccount));
        source.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int i,long id){
                int old=kind.getSelectedItemPosition();
                String[] kinds=activeCash.get(i)==Entry.Scope.BCA?
                    new String[]{"Pengeluaran","Pemasukan","Pelunasan kartu BCA","Pelunasan kartu UOB"}:
                    new String[]{"Pengeluaran","Pemasukan"};
                kind.setAdapter(new ArrayAdapter<String>(Main.this,android.R.layout.simple_spinner_dropdown_item,kinds));
                if(old>=0 && old<2)kind.setSelection(old);
            }
            public void onNothingSelected(AdapterView<?> p){}
        });
        form.addView(source,new LinearLayout.LayoutParams(-1,dp(50)));
        form.addView(kind,new LinearLayout.LayoutParams(-1,dp(50)));
        EditText amount=input();amount.setHint("Nominal rupiah");amount.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(amount);
        EditText note=input();note.setSingleLine();note.setHint("Catatan");note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});form.addView(note);
        text(form,"Dicatat sekarang. Pastikan transaksi belum terbaca otomatis.",13,muted,false);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        Panel d=dialogBuilder().heading("Catat transaksi").content(scroll)
            .positive("Simpan",null).negative("Batal",null);
        d.show();d.getButton(-1).setOnClickListener(v->{
            String raw=amount.getText().toString();
            if(!raw.matches("[1-9][0-9]{0,11}")){amount.setError("Isi nominal positif maksimal 12 digit");return;}
            Entry.Scope selected=activeCash.get(source.getSelectedItemPosition());
            Entry e=new Entry();e.time=System.currentTimeMillis();e.app=selected.account;e.value=Long.parseLong(raw);
            int choice=kind.getSelectedItemPosition();
            if(choice<0 || (choice>=2 && selected!=Entry.Scope.BCA))return;
            e.key=UUID.randomUUID().hashCode();e.type=choice>=2?5:choice==0?2:1;
            if(choice>=2)e.peer=choice==2?Card.BCA_MANUAL:Card.UOB_MANUAL;
            e.title=Entry.types[e.type]+" manual";e.note=note.getText().toString().trim();e.edited=true;e.separate=true;
            period.select(LocalDate.now());shownMonth=null;scope=selected;write(()->book.saveManual(e));d.dismiss();
        });
    }
    void chooseAccount(){
        Entry.Scope[] options=filters().toArray(new Entry.Scope[0]);
        String[] labels=new String[options.length];
        for(int i=0;i<labels.length;i++)labels[i]=options[i].label;
        dialogBuilder().heading("Filter rekening")
            .choices(labels,Arrays.asList(options).indexOf(scope),(dialog,index)->{
                dialog.dismiss();
                if(scope==options[index])return;
                scope=options[index];
                shownMonth=null;
                list.setSelection(0);
                load();
            }).negative("Batal",null).show();
    }
    void draw(List<Entry> data){
        int first=list.getFirstVisiblePosition(),offset=list.getChildCount()>0?list.getChildAt(0).getTop():0;
        String status=connectionStatus();
        boolean ok=status.equals("Aktif");
        boolean healthy=ok && Recovery.scheduled;
        active.setVisibility(View.VISIBLE);
        active.setMinimumHeight(dp(healthy?34:44));
        active.setText(healthy?"\u25cf  Aktif":ok?"Cek jadwal":status.equals("Terputus")?"Coba lagi":status);
        active.setContentDescription("Pembaca notifikasi, "+status);
        active.setTextColor(healthy?teal:coral);
        active.setBackground(press(healthy?bankPanel:negative,0,17));
        balanceLabels.clear();header.removeAllViews();
        YearMonth month=period.month();
        balanceBar();
        creditBar();
        periodTabs();
        LinearLayout nav=group(header,true,0);
        action(nav,"❮",v->changeMonth(-1)).setContentDescription("Bulan sebelumnya");
        TextView m=action(nav,month.format(DateTimeFormatter.ofPattern("MMMM yyyy",Entry.ID)),v->changeMonth(0));
        nav.setPadding(0,dp(7),0,dp(7));
        stretch(m);((LinearLayout.LayoutParams)m.getLayoutParams()).setMargins(dp(6),0,dp(6),0);
        m.setBackground(press(surface,0,14));m.setTextSize(17);m.setTextColor(ink);m.setContentDescription(m.getText()+", ketuk untuk bulan ini");
        TextView next=action(nav,"❯",v->changeMonth(1));next.setContentDescription("Bulan berikutnya");
        if(!month.isBefore(YearMonth.now())){next.setEnabled(false);next.setAlpha(.2f);}
        if(period.daily){
            m.setContentDescription("Pilih tanggal di kalender");
            m.setOnClickListener(v->calendar());
            dayStrip();
        }
        LinearLayout filter=group(header,true,0);
        filter.setPadding(dp(16),0,dp(16),0);
        filter.setMinimumHeight(dp(48));filter.setBackground(press(surface,border,14));
        ((LinearLayout.LayoutParams)filter.getLayoutParams()).bottomMargin=dp(10);
        stretch(text(filter,"Rekening",14,muted,false));
        TextView filterName=text(filter,scope.label,15,teal,true);
        filterName.setMaxWidth(getResources().getDisplayMetrics().widthPixels/2);filterName.setSingleLine();filterName.setEllipsize(TextUtils.TruncateAt.END);
        TextView caret=text(filter,"\u276f",14,teal,true);
        caret.setRotation(90);caret.setGravity(Gravity.CENTER);caret.setMinWidth(dp(28));caret.setMinHeight(dp(28));caret.setBackground(fill(bankPanel,10));((LinearLayout.LayoutParams)caret.getLayoutParams()).setMarginStart(dp(8));
        filter.setContentDescription("Filter rekening, "+scope.label);
        filter.setFocusable(true);filter.setOnClickListener(v->chooseAccount());
        Entry.History history=new Entry.History(data,scope,period.daily?period.focus:null);
        Entry.Totals sum=history.month;
        if(!month.equals(shownMonth)){
            shownMonth=month;openDays.clear();newest=null;first=0;
        }
        if(!history.days.isEmpty() && !history.days.firstKey().equals(newest)){
            newest=history.days.firstKey();openDays.add(newest);
        }
        List<Object> rows=history.rows(openDays);
        LinearLayout card=group(header,false,20);
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff103534,0xff075950});
        gradient.setCornerRadius(dp(24));card.setBackground(gradient);
        text(card,period.daily?"Selisih \u00b7 "+period.focus.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Entry.ID)):"Selisih pemasukan dan pengeluaran",14,mint,true);
        fit(text(card,Entry.money(sum.in-sum.out),32,white,true),32);
        View line=new View(this);line.setBackgroundColor(0x44ffffff);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.setMargins(0,dp(15),0,dp(13));card.addView(line,lp);
        LinearLayout halves=group(card,true,0);
        for(int i=0;i<2;i++){
            LinearLayout col=group(halves,false,0);stretch(col);
            text(col,i==0?"↙  Pemasukan":"↗  Pengeluaran",13,i==0?mint:0xffffc4a8,true);
            fit(text(col,Entry.money(i==0?sum.in:sum.out),18,white,true),18);
        }
        if(sum.transferIn>0 || sum.transferOut>0){
            text(card,"Transfer antar akun \u00b7 di luar total",12,mint,true);
            LinearLayout transfers=group(card,true,0);
            for(int i=0;i<2;i++){
                TextView value=text(transfers,(i==0?"Masuk ":"Keluar ")+Entry.money(i==0?sum.transferIn:sum.transferOut),13,white,false);
                stretch(value);fit(value,13);
            }
        }
        if((scope==Entry.Scope.ALL || scope==Entry.Scope.CARDS) && (sum.bcaCard>0 || sum.uobCard>0)){
            text(card,"Belanja kartu dalam pengeluaran",12,mint,true);
            text(card,"BCA  "+Entry.money(sum.bcaCard)+"    ·    UOB  "+Entry.money(sum.uobCard),13,white,false);
        }
        if(Reader.failed)text(header,"Ada notifikasi yang gagal disimpan.",14,coral,true);
        LinearLayout section=group(header,true,0);
        section.setPadding(0,dp(12),0,0);
        stretch(text(section,"Riwayat harian",19,ink,true));
        if(history.days.isEmpty()){
            String account=scope==Entry.Scope.ALL?"":" untuk "+scope.label;
            text(header,"Belum ada transaksi"+account+(period.daily?" pada tanggal ini.":" bulan ini."),15,muted,false);
        }
        else {
            boolean expanded=openDays.containsAll(history.days.keySet());
            if(history.days.size()>1){
                TextView all=action(section,expanded?"Tutup semua":"Buka semua",v->{
                    openDays.clear();
                    if(!expanded)openDays.addAll(history.days.keySet());
                    draw(data);
                });
                all.setTextSize(13);all.setPadding(dp(12),0,dp(12),0);
            }
            if(sum.review>0)text(header,sum.review+" perlu dicek · belum masuk total",14,coral,true);
        }
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return rows.size();}
            public Object getItem(int i){return rows.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){
                Object item=rows.get(i);
                if(item instanceof Entry.Day){
                    Entry.Day day=(Entry.Day)item;
                    return dayHeader(day,openDays.contains(day.date));
                }
                Entry e=(Entry)item;
                boolean in=e.type==1,out=e.type==2;
                int color=in?teal:out?coral:muted;
                LinearLayout box=group(null,false,14);box.setBackground(press(surface,0,17));
                LinearLayout line=group(box,true,0);
                TextView badge=text(line,in?"↙":out?"↗":e.type==0?"?":"⇄",20,color,true);
                badge.setGravity(Gravity.CENTER);badge.setBackground(fill(in?bankPanel:out?negative:paper,13));
                badge.setLayoutParams(new LinearLayout.LayoutParams(dp(37),dp(37)));
                LinearLayout mid=group(line,false,0);stretch(mid);mid.setPadding(dp(10),0,dp(6),0);
                TextView title=text(mid,e.note.isEmpty()?e.title:e.note,15,ink,true);
                title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
                text(mid,e.source()+(e.title.equals("Belanja kartu manual")?" · Manual":" · "+date(e.time,"HH:mm")),12,muted,false);
                TextView amt=text(line,e.value==0?"—":(in?"+":out?"−":"")+Entry.money(e.value),15,color,true);
                amt.setMaxWidth(getResources().getDisplayMetrics().widthPixels*38/100);
                text(line,"  \u276f",12,muted,true);
                if(e.type==5 && e.app<=1 && !Card.manual(e.peer) && e.repayment())text(box,"Ketuk untuk pilih kartu tujuan",13,teal,true);
                if(e.autoBank!=null)text(box,"Cocok otomatis · ketuk untuk cek",13,teal,false);
                if(e.type==0 && e.peer==Entry.DANA_CARD)text(box,"Ketuk untuk pilih penerbit kartu",13,teal,true);
                if(!in&&!out)text(box,Entry.types[e.type]+" · di luar total",12,muted,false);
                return box;
            }
        });
        list.setOnItemClickListener((p,v,i,id)->{
            Object item=p.getItemAtPosition(i);
            if(item instanceof Entry)edit((Entry)item,data);
            else if(item instanceof Entry.Day){
                LocalDate d=((Entry.Day)item).date;
                if(!openDays.remove(d))openDays.add(d);
                draw(data);
            }
        });
        if(first>0)list.setSelectionFromTop(first,offset);
    }
    View dayHeader(Entry.Day day,boolean expanded){
        LinearLayout wrap=group(null,false,0);
        wrap.setPadding(0,dp(9),0,0);
        LinearLayout box=group(wrap,false,14);
        box.setBackground(press(expanded?bankPanel:subtle,0,18));
        LinearLayout row=group(box,true,0);
        TextView number=text(row,day.date.format(DateTimeFormatter.ofPattern("dd",Entry.ID)),19,white,true);
        number.setBackground(fill(expanded?accent:muted,12));number.setTextColor(expanded?onAccent:paper);number.setGravity(Gravity.CENTER);
        number.setLayoutParams(new LinearLayout.LayoutParams(dp(43),dp(43)));
        LinearLayout info=group(row,false,0);stretch(info);info.setPadding(dp(11),0,0,0);
        String label=day.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Entry.ID));
        text(info,label,15,ink,true);
        String count=day.items.size()+" catatan";
        if(day.date.equals(LocalDate.now()))count="Hari ini · "+count;
        else if(day.date.equals(LocalDate.now().minusDays(1)))count="Kemarin · "+count;
        text(info,count,12,muted,false);
        TextView arrow=text(row,"❯",16,teal,true);arrow.setRotation(expanded?-90:90);
        arrow.setGravity(Gravity.CENTER);arrow.setMinWidth(dp(32));arrow.setMinHeight(dp(32));arrow.setBackground(fill(surface,12));
        LinearLayout values=group(box,true,0);values.setPadding(0,dp(8),0,0);
        for(int i=0;i<2;i++){
            LinearLayout col=group(values,false,0);stretch(col);
            text(col,i==0?"Masuk":"Keluar",12,muted,false);
            fit(text(col,Entry.money(i==0?day.total.in:day.total.out),16,i==0?teal:coral,true),16);
        }
        if(day.total.review>0)text(box,day.total.review+" perlu dicek",12,coral,true);
        wrap.setContentDescription(label+", "+count+", masuk "+Entry.money(day.total.in)+", keluar "+Entry.money(day.total.out)+
            (expanded?", ketuk untuk tutup":", ketuk untuk buka"));
        return wrap;
    }
    void write(Runnable task){
        Book.queue.execute(()->{try{task.run();runOnUiThread(this::load);}catch(RuntimeException ex){error();}});
    }
    Panel extraDialog;
    void restore(Entry e){
        Book.queue.execute(()->{
            try{book.restore(e);runOnUiThread(this::load);}
            catch(IllegalStateException ex){runOnUiThread(()->Toast.makeText(this,"Tidak ada pasangan yang cocok secara unik.",Toast.LENGTH_LONG).show());}
            catch(RuntimeException ex){error();}
        });
    }
    void chooseDanaCard(Entry receipt,List<Entry> entries){
        Entry bank=Entry.bankCopy(entries,receipt);
        String[] options=bank==null?new String[]{"Kartu kredit BCA","Kartu kredit UOB"}:
            new String[]{"Kartu kredit BCA","Kartu kredit UOB",Parser.apps[bank.danaIssuer()]+" · Gabung dengan "+bank.title+" ("+date(bank.time,"HH:mm")+")"};
        dialogBuilder().heading("Sumber pembayaran").choices(options,-1,(panel,index)->{
            panel.dismiss();
            int issuer=index==2?bank.danaIssuer():index==1?Card.UOB_MANUAL:Card.BCA_MANUAL;
            Entry copy=index==2?bank:null;
            String detail=copy!=null?"Gabungkan dengan "+copy.source()+" · "+copy.title+" ("+date(copy.time,"HH:mm")+")? Hanya satu pengeluaran kartu yang dihitung. Saldo rekening tidak berkurang.":
                receipt.hasBankCopy?"Catatan bank akan dihitung terpisah. Pastikan ini dua transaksi berbeda.":"Tagihan kartu dihitung terpisah dari catatan lain. Pastikan belum dihitung sebelumnya.";
            dialogBuilder().heading(Parser.apps[issuer]+" · "+Entry.money(receipt.value))
                .message(receipt.title+"\n\n"+detail).negative("Batal",null)
                .positive(copy!=null?"Gabungkan":"Simpan",(d,w)->write(()->book.assignDanaCard(receipt,issuer,copy))).show();
        }).negative("Batal",null).show();
    }
    void edit(Entry e,List<Entry> entries){
        LinearLayout l=group(null,false,20);
        text(l,e.source()+" · "+date(e.time,"d MMM yyyy, HH:mm"),14,muted,false);
        text(l,e.title,17,ink,true);
        if(e.canChooseCard()){
            if(e.autoBank!=null)text(l,"Otomatis cocok dengan "+e.autoBank.source()+" · "+e.autoBank.title+" ("+date(e.autoBank.time,"HH:mm")+"). Nominal sama dalam 60 detik. Simpan untuk mengonfirmasi atau pisahkan jika berbeda.",14,teal,false);
            else if(e.hasBankCopy)text(l,"Catatan "+Parser.apps[e.peer]+" digabung dengan pembayaran DANA ini.",14,teal,false);
            if(e.peer==Entry.DANA_CARD)text(l,"DANA menyebut kartu kredit. Konfirmasi bank penerbit sebelum menghitung pengeluaran.",14,muted,false);
        }
        if(e.unlinked && e.type!=0 && !Card.email(e.app) && !Card.isGrab(e.app))text(l,"Pencocokan otomatis pernah dimatikan untuk transaksi ini.",13,muted,false);
        if(e.grabCopy!=0)text(l,"Tagihan Grab dan notifikasi kartu "+(Card.uob(e.app)?"UOB":"BCA")+" cocok dalam 60 detik. Dihitung satu kali.",13,teal,false);
        if(e.cardCopy!=0)text(l,"Bank dan pratinjau Gmail cocok. Hanya satu pengeluaran dihitung.",13,teal,false);
        if(e.type==5)text(l,e.repayment()?"Pelunasan mengurangi saldo BCA. Pilih kartu tujuan agar limit bertambah.":"Di luar total. Konfirmasi dari penerbit saja tidak mengubah saldo.",13,muted,false);
        if(e.viaFlip){
            text(l,"Bukti Flip cocok dengan satu debit BCA. Nominal mengikuti debit bank.",14,teal,false);
        }else if(e.app==Flip.APP){
            text(l,"Bukti Flip ini belum digabung dengan debit bank. Biarkan di luar total jika bank sudah mencatat pengeluaran. Pilih Pengeluaran hanya bila belum dihitung.",14,muted,false);
        }
        if(e.linked!=0){
            text(l,Entry.money(e.value),22,ink,true);
            text(l,e.viaFlip?"Ada notifikasi dana masuk dari Flip di akun tujuan. Transfer ini di luar total.":"Dua akun mencatat nominal sama dan arah berlawanan dalam rentang maksimal 12 detik. Transfer ini tidak menambah pemasukan atau pengeluaran.",15,muted,false);
            text(l,"Jika ini dua transaksi berbeda, pisahkan untuk menghitungnya kembali.",14,muted,false);
            if(e.extra!=0){
                text(l,"Ada satu notifikasi GoPay tanpa nominal dalam 4 detik setelah transfer. Isinya tidak tersimpan.",13,muted,false);
                action(l,"Tampilkan notifikasi terpisah",v->{
                    write(()->book.detachExtra(e.extra));
                    if(extraDialog!=null)extraDialog.dismiss();
                });
            }
            ScrollView wrap=new ScrollView(this);wrap.addView(l);
            Panel detail=dialogBuilder().heading("Transfer antar akun").content(wrap)
                .negative("Tutup",null).positive("Pisahkan",(d,w)->dialogBuilder().message("Pisahkan transfer dan hitung setiap sisi sesuai jenisnya?").negative("Batal",null).positive("Ya, pisahkan",(a,b)->write(()->book.unlink(e))).show());
            extraDialog=detail;detail.setOnDismissListener(d->extraDialog=null);detail.show();return;
        }
        if(e.viaFlip)text(l,"Untuk rekening sendiri tanpa bukti masuk, pilih Antar akun. Untuk penerima lain, pilih Pengeluaran.",13,muted,false);
        if(e.partner!=0)text(l,"BCA mobile + myBCA · dihitung sebagai satu transaksi",13,teal,true);
        text(l,"Tempat atau keperluan",14,teal,true);
        EditText note=input();note.setSingleLine();note.setHint("Misalnya makan siang di warung");
        note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});note.setText(e.note);l.addView(note);
        text(l,"Nominal dalam rupiah",14,teal,true);
        EditText amount=input();amount.setInputType(InputType.TYPE_CLASS_NUMBER);
        if(e.value>0)amount.setText(""+e.value);l.addView(amount);
        Spinner type=selector("Jenis transaksi");type.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,Entry.types));
        type.setSelection(e.type);l.addView(type,new LinearLayout.LayoutParams(-1,dp(54)));
        Spinner paidCard=selector("Kartu tujuan");
        boolean fromBank=e.app<=1 && !Card.purchase(e);
        if(fromBank){
            paidCard.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Kartu tujuan belum diketahui","Kartu kredit BCA","Kartu kredit UOB"}));
            paidCard.setSelection(!e.repayment()?0:e.peer==Card.BCA_MANUAL?1:e.peer==Card.UOB_MANUAL?2:0);
            l.addView(paidCard,new LinearLayout.LayoutParams(-1,dp(54)));
            paidCard.setVisibility(e.type==5?View.VISIBLE:View.GONE);
            type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                public void onItemSelected(AdapterView<?> p,View v,int i,long id){paidCard.setVisibility(i==5?View.VISIBLE:View.GONE);}
                public void onNothingSelected(AdapterView<?> p){}
            });
        }
        text(l,"Hanya pemasukan dan pengeluaran yang dihitung. Pilih Abaikan untuk notifikasi ganda.",13,muted,false);
        ScrollView scroll=new ScrollView(this);scroll.addView(l);
        Panel dialog=dialogBuilder().heading("Detail transaksi").content(scroll).negative("Batal",null).positive("Simpan",null);
        if(e.hasBankCopy)dialog.button(-3,"Pisahkan",(d,w)->dialogBuilder().heading("Pisahkan transaksi?")
            .message((e.peer==Card.UOB_MANUAL?"Tagihan asli tetap tercatat di kartu UOB.":"Pengeluaran BCA akan kembali ke rekening.")+" Pembayaran DANA masuk Perlu dicek sampai kamu memilih kartu. Kedua catatan ini tidak akan otomatis digabung lagi.")
            .negative("Batal",null).positive("Pisahkan",(a,b)->write(()->book.splitDana(e))).show());
        else if(e.canChooseCard())dialog.button(-3,"Pilih kartu",(d,w)->chooseDanaCard(e,entries));
        else if(e.unlinked && e.type!=0 && !Card.email(e.app) && !Card.isGrab(e.app))dialog.button(-3,"Gabung lagi",(d,w)->restore(e));
        else if(e.grabCopy!=0)dialog.button(-3,"Pisah Grab",(d,w)->write(()->book.detachGrab(e.grabCopy)));
        else if(e.cardCopy!=0)dialog.button(-3,"Pisah email",(d,w)->write(()->book.detachCard(e.cardCopy)));
        else if(e.viaFlip)dialog.button(-3,"Lepas bukti",(d,w)->write(()->book.detachReceipt(e.receipt)));
        else if(e.partner!=0)dialog.button(-3,"Pisahkan",(d,w)->write(()->book.split(e)));
        dialog.show();dialog.getButton(-1).setOnClickListener(v->{
            String raw=amount.getText().toString();int k=type.getSelectedItemPosition();
            if((raw.isEmpty() && k!=0 && k!=4)||(!raw.isEmpty()&&!raw.matches("[1-9][0-9]{0,11}"))){
                amount.setError("Isi nominal positif, maksimal 12 digit");return;
            }
            if(e.peer==Entry.DANA_CARD && k!=0 && k!=4){
                Toast.makeText(this,"Gunakan Pilih kartu untuk menentukan bank.",Toast.LENGTH_LONG).show();return;
            }
            if(e.hasBankCopy && (k!=2 || raw.isEmpty() || Long.parseLong(raw)!=e.value)){
                Toast.makeText(this,"Pisahkan dulu sebelum mengubah nominal atau jenis.",Toast.LENGTH_LONG).show();return;
            }
            String memo=note.getText().toString().trim();
            int target=paidCard.getSelectedItemPosition();
            int peer=fromBank && k==5?(target==1?Card.BCA_MANUAL:target==2?Card.UOB_MANUAL:-1):e.peer;
            write(()->book.change(e,k,raw.isEmpty()?0:Long.parseLong(raw),memo,peer));dialog.dismiss();
        });
    }
    void flipDemo(){
        long start=Entry.start(YearMonth.now())+600000;
        int[] apps={0,0,1,Flip.APP};
        String[] messages={"Pemasukan sebesar IDR 100,000.00 dari GoPay di kategori Transfer Rekening.",
            "Pengeluaran sebesar IDR 100,000.00 di kategori Transfer Rekening.",
            "Catatan Finansial Pengeluaran sebesar IDR 100,000.00 di kategori Transfer Rekening.",
            "Transfer Rp100.000 ke blu berhasil"};
        List<Entry> data=new ArrayList<>();
        for(int i=0;i<messages.length;i++){
            String result=Parser.read(messages[i],apps[i]);
            if(result==null)continue;
            Entry item=Entry.from(start+i*1000,apps[i],i,result,messages[i]);item.id=i+1;data.add(item);
        }
        StringBuilder display=new StringBuilder("4 notifikasi contoh · tidak disimpan\n\n");
        Entry.Totals totals=new Entry.Totals();
        for(Entry row:Entry.combine(data,YearMonth.now())){
            totals.add(row);
            display.append(row.title).append(" · ").append(Entry.money(row.value)).append("\n");
        }
        display.append("\nMasuk ").append(Entry.money(totals.in)).append("  ·  Keluar ").append(Entry.money(totals.out));
        dialogBuilder().heading("Simulasi BCA lewat Flip").message(display.toString()).positive("Tutup",null).show();
    }
    void grabCard(boolean bca){
        String key=bca?Card.BCA_SUFFIX:Card.GRAB_SUFFIX;
        String other=bca?Card.GRAB_SUFFIX:Card.BCA_SUFFIX;
        String label=bca?"Kartu kredit BCA":"Mastercard UOB";
        LinearLayout form=group(null,false,20);
        text(form,"Masukkan hanya 4 digit terakhir kartu kredit "+(bca?"BCA":"UOB Mastercard")+". DuitKu menyimpannya di HP untuk mencocokkan tagihan final dari Grab. Jangan masukkan PIN, CVV atau nomor lengkap.",14,ink,false);
        Spinner network=selector("Jaringan kartu BCA");
        if(bca){
            text(form,"Jaringan kartu",14,teal,true);
            network.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,Card.NETWORKS));
            network.setSelection(Math.max(0,Arrays.asList(Card.NETWORKS).indexOf(prefs.getString(Card.BCA_NETWORK,""))));
            form.addView(network,new LinearLayout.LayoutParams(-1,dp(54)));
        }
        EditText suffix=input();
        suffix.setHint("4 digit terakhir");
        suffix.setInputType(InputType.TYPE_CLASS_NUMBER);
        suffix.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        suffix.setFilters(new InputFilter[]{(src,start,end,dest,from,to)->
            dest.length()-(to-from)+end-start>4?dest.subSequence(from,to):null});
        suffix.setText(prefs.getString(key,""));
        form.addView(suffix);
        text(form,"Saat disimpan, tagihan yang cocok di notifikasi Grab yang masih aktif juga akan dicatat. Dana ditahan tidak dihitung. Cek riwayat jika sudah mencatat manual.",13,muted,false);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        Panel d=dialogBuilder().heading("Grab · "+label).content(scroll)
            .negative("Batal",null).positive("Simpan",null);
        if(prefs.contains(key))d.button(-3,"Lepas",(dialog,w)->{
            SharedPreferences.Editor editor=prefs.edit().remove(key);
            if(bca)editor.remove(Card.BCA_NETWORK);
            editor.apply();
            Toast.makeText(this,"Kartu dilepas. Riwayat tetap tersimpan.",Toast.LENGTH_SHORT).show();
        });
        d.show();
        d.getButton(-1).setOnClickListener(v->{
            String value=suffix.getText().toString();
            if(!value.matches("[0-9]{4}")){suffix.setError("Isi 4 digit terakhir kartu");return;}
            if(value.equals(prefs.getString(other,""))){
                suffix.setError("4 digit ini sudah dipakai kartu "+(bca?"UOB":"BCA")+". Periksa kartu yang dipasangkan.");return;
            }
            SharedPreferences.Editor editor=prefs.edit().putString(key,value);
            if(bca)editor.putString(Card.BCA_NETWORK,Card.NETWORKS[network.getSelectedItemPosition()]);
            editor.apply();
            d.dismiss();
            Reader.scanGrab();
            Toast.makeText(this,Reader.connected && Recovery.enabled(this)?"Kartu dipasangkan":"Kartu tersimpan. Aktifkan pembaca notifikasi.",Toast.LENGTH_LONG).show();
        });
    }
    void cardAccess(boolean uob){
        String bank=uob?"UOB":"BCA",key=uob?"gmail_uob":"gmail_card";
        boolean enabled=prefs.getBoolean(key,false);
        Panel d=dialogBuilder().heading("Pratinjau Gmail · Kartu "+bank)
            .message("Saat aktif, DuitKu memeriksa notifikasi Gmail baru di HP untuk mencari pemberitahuan transaksi kartu "+bank+". Berlaku untuk semua akun Gmail di perangkat.\n\nHanya satu nominal rupiah yang terbaca jelas akan dicatat. Pratinjau bisa terpotong dan pengirim tidak bisa diverifikasi dari judul saja. Cek hasil dengan tagihan.\n\nTidak membuka inbox atau menyimpan isi email dan nomor kartu.")
            .negative("Batal",null).positive(enabled?"Matikan":"Aktifkan",(a,b)->{
                prefs.edit().putBoolean(key,!enabled).apply();
                Toast.makeText(this,enabled?"Pratinjau Gmail mati":"Pratinjau Gmail aktif",Toast.LENGTH_SHORT).show();
            });
        d.show();
    }
    void addCard(){
        LinearLayout l=group(null,false,20);
        text(l,"Hanya untuk belanja yang belum tercatat. Jangan masukkan nomor kartu, PIN atau kode keamanan.",14,muted,false);
        text(l,"Bank penerbit",14,teal,true);
        Spinner issuer=selector("Kartu kredit");
        issuer.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"BCA","UOB"}));
        l.addView(issuer,new LinearLayout.LayoutParams(-1,dp(52)));
        final LocalDate[] day={LocalDate.now()};
        DateTimeFormatter fmt=DateTimeFormatter.ofPattern("d MMMM yyyy",Entry.ID);
        TextView when=action(l,day[0].format(fmt),v->{
            DatePickerDialog picker=new DatePickerDialog(this,(p,y,m,d)->{
                day[0]=LocalDate.of(y,m+1,d);
                ((TextView)v).setText(day[0].format(fmt));
            },day[0].getYear(),day[0].getMonthValue()-1,day[0].getDayOfMonth());
            showCalendar(picker);
        });
        when.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(50)));
        when.setContentDescription("Pilih tanggal belanja kartu");
        EditText amount=input();amount.setHint("Nominal rupiah tanpa titik");amount.setInputType(InputType.TYPE_CLASS_NUMBER);l.addView(amount);
        EditText note=input();note.setHint("Toko atau keperluan");note.setSingleLine();note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});l.addView(note);
        ScrollView scroll=new ScrollView(this);scroll.addView(l);
        Panel d=dialogBuilder().heading("Catat belanja kartu").content(scroll)
            .negative("Batal",null).positive("Simpan",null);
        d.show();
        d.getButton(-1).setOnClickListener(v->{
            String n=amount.getText().toString(),memo=note.getText().toString().trim();
            if(!n.matches("[1-9][0-9]{0,11}")){amount.setError("Isi nominal positif, maksimal 12 digit");return;}
            if(memo.matches(".*(?:\\d[ -]?){8,}.*")){note.setError("Jangan masukkan nomor kartu");return;}
            Entry e=new Entry();e.app=issuer.getSelectedItemPosition()==1?Card.UOB_MANUAL:Card.BCA_MANUAL;e.type=2;e.value=Long.parseLong(n);e.title="Belanja kartu manual";e.note=memo;
            e.time=day[0].equals(LocalDate.now())?System.currentTimeMillis():day[0].atTime(12,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            e.key=UUID.randomUUID().hashCode();
            period.select(day[0]);shownMonth=null;write(()->book.saveNew(e));d.dismiss();
        });
    }
    LinearLayout menuSection(LinearLayout body,String label){
        if(label!=null){
            TextView t=text(body,label,12,muted,true);
            t.setLetterSpacing(.08f);t.setPadding(dp(4),dp(17),0,dp(7));
        }
        LinearLayout section=group(body,false,0);
        section.setBackground(fill(surface,16));
        section.setClipToOutline(true);
        return section;
    }
    void menuItem(Dialog panel,LinearLayout section,String label,int color,Runnable task){
        menuItem(panel,section,label,null,color,task);
    }
    void menuItem(Dialog panel,LinearLayout section,String label,String status,int color,Runnable task){
        if(section.getChildCount()>0){
            View divider=new View(this);
            divider.setBackgroundColor(dark?0x1effffff:0x17002e29);
            LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));
            line.setMargins(dp(14),0,dp(14),0);section.addView(divider,line);
        }
        boolean danger=color==coral;
        LinearLayout row=group(section,true,0);
        row.setPadding(dp(14),dp(7),dp(12),dp(7));row.setMinimumHeight(dp(50));
        row.setBackground(press(danger?negative:surface,0,0));
        row.setFocusable(true);
        row.setOnClickListener(v->{panel.dismiss();task.run();});
        TextView name=text(row,label,15,color,false);stretch(name);
        name.setPadding(0,dp(3),dp(6),dp(3));
        if(status!=null){
            boolean enabled=status.equals("Aktif");
            TextView badge=text(row,status,12,enabled?teal:muted,true);
            badge.setBackground(fill(enabled?bankPanel:subtle,10));
            badge.setPadding(dp(9),dp(4),dp(9),dp(4));
        }
        TextView arrow=text(row,"\u203a",24,danger?coral:muted,false);
        arrow.setPadding(dp(10),0,0,0);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void options(){
        boolean on=prefs.getBoolean("enabled",false);
        Dialog panel=new Dialog(this);
        panel.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w=panel.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(paper));w.setGravity(Gravity.END|Gravity.TOP);
        w.setDimAmount(.38f);
        panel.setCanceledOnTouchOutside(true);
        LinearLayout drawer=group(null,false,0);
        LinearLayout heading=group(drawer,true,0);
        heading.setPadding(dp(20),dp(10),dp(16),dp(10));
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=group(null,false,0);
        body.setPadding(dp(16),0,dp(16),dp(12));
        scroll.addView(body);
        drawer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        stretch(text(heading,"Menu",23,ink,true));
        TextView close=action(heading,"×",v->panel.dismiss());close.setTextSize(25);
        close.setContentDescription("Tutup menu");
        LinearLayout theme=menuSection(body,null);
        menuItem(panel,theme,"Tema tampilan",themes[mode],ink,this::chooseTheme);
        LinearLayout accounts=menuSection(body,"REKENING");
        menuItem(panel,accounts,"Kelola rekening & e-wallet",ink,this::manageAccounts);
        menuItem(panel,accounts,"Atur saldo",ink,this::balanceDialog);
        menuItem(panel,accounts,"Catat transaksi",ink,this::manualEntry);
        LinearLayout recording=menuSection(body,"PENCATATAN");
        menuItem(panel,recording,"Pembaca notifikasi",connectionStatus(),ink,this::connectionPanel);
        menuItem(panel,recording,on?"Jeda pencatatan":"Mulai pencatatan",ink,()->{
            prefs.edit().putBoolean("enabled",!on).apply();ensureReader();if(!on&&!Recovery.allowed(this))settings();
        });
        menuItem(panel,recording,"Atur akses notifikasi",ink,this::settings);
        LinearLayout cards=menuSection(body,"KARTU KREDIT");
        menuItem(panel,cards,"Atur limit kartu kredit",ink,()->balanceDialog(true));
        menuItem(panel,cards,"Catat belanja kartu",ink,this::addCard);
        menuItem(panel,cards,"Grab · Kartu kredit BCA",prefs.contains(Card.BCA_SUFFIX)?"Aktif":"Mati",ink,()->grabCard(true));
        menuItem(panel,cards,"Grab · Mastercard UOB",prefs.contains(Card.GRAB_SUFFIX)?"Aktif":"Mati",ink,()->grabCard(false));
        menuItem(panel,cards,"Pratinjau Gmail BCA",(prefs.getBoolean("gmail_card",false)?"Aktif":"Mati"),ink,()->cardAccess(false));
        menuItem(panel,cards,"Pratinjau Gmail UOB",(prefs.getBoolean("gmail_uob",false)?"Aktif":"Mati"),ink,()->cardAccess(true));
        LinearLayout simulation=menuSection(body,"SIMULASI");
        menuItem(panel,simulation,"Simulasikan QRIS",ink,()->dialogBuilder().heading("Simulasi QRIS")
            .message(Parser.read("Pembayaran QRIS Rp25.000,00 berhasil")+"\nTidak disimpan.").positive("Tutup",null).show());
        menuItem(panel,simulation,"Simulasikan BCA lewat Flip",ink,this::flipDemo);
        LinearLayout local=menuSection(body,"DATA LOKAL");
        menuItem(panel,local,"Hapus semua riwayat",coral,()->dialogBuilder()
            .message("Hapus saldo semua rekening, sisa limit kartu, transaksi dan catatan dari semua bulan? Tindakan ini permanen.")
            .negative("Batal",null).positive("Hapus",(a,b)->write(book::clear)).show());
        text(body,"DuitKu  ·  0.33",12,muted,false).setPadding(dp(10),dp(20),0,dp(12));
        drawer.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(0,insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        panel.setContentView(drawer);
        panel.show();
        w.setLayout(Math.min(dp(348),(int)(getWindow().getDecorView().getWidth()*.86f)),-1);
    }
    void settings(){
        try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
        catch(ActivityNotFoundException ex){Toast.makeText(this,"Cari Akses notifikasi di Setelan.",Toast.LENGTH_LONG).show();}
    }
}
