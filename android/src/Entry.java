package id.duitku.lab;

import java.time.*;
import java.util.*;
import java.util.regex.*;

final class Entry {
    static final String[] types={"Perlu dicek","Pemasukan","Pengeluaran","Antar akun","Abaikan","Pelunasan kartu"};
    static final Locale ID=new Locale("id","ID");
    long id,time,value,partner,receipt;
    boolean viaFlip;
    long cardCopy,grabCopy;
    boolean separate,edited,diary,unlinked;
    // Masked institution is a hint only, never an account identifier.
    static final int MASKED_DANA=-3, DANA_CARD=-4;
    boolean hasBankCopy,pinnedUob;
    boolean danaCard(){return app==3 && (peer==DANA_CARD || Card.manual(peer));}
    boolean canChooseCard(){
        return app==3 && linked==0 && value>0 && (danaCard() || (type==0 && title.startsWith("Pembayaran ke ")));
    }
    private static final long DANA_WINDOW=60000L;
    Entry autoBank;
    private boolean eligibleDiary(){
        return app>=0 && app<=1 && type==2 && diary && !edited && !unlinked && !separate &&
            note.isEmpty() && linked==0 && peer==-1 && !viaFlip && cardCopy==0 && grabCopy==0 &&
            !Card.purchase(this) && !title.toLowerCase(Locale.ROOT).matches(".*(transfer|tarik tunai|top up|isi saldo|biaya admin).*");
    }
    int danaIssuer(){
        if(eligibleDiary())return Card.BCA_MANUAL;
        if((app==Card.UOB || app==Card.UOB_MAIL) && type==2 && Card.purchase(this) &&
            !edited && !unlinked && !separate && note.isEmpty() && linked==0 &&
            !viaFlip && grabCopy==0 && !pinnedUob)return Card.UOB_MANUAL;
        return -1;
    }
    static Entry bankCopy(List<Entry> entries,Entry receipt){
        if(!receipt.canChooseCard() || receipt.hasBankCopy)return null;
        Entry found=null;
        for(Entry x:entries){
            if(x==receipt || (receipt.id!=0 && x.id==receipt.id) || x.value!=receipt.value || Math.abs(x.time-receipt.time)>DANA_WINDOW)continue;
            if(x.canChooseCard() && !Parser.danaPending(x.title))return null;
            if(x.danaIssuer()<0)continue;
            if(found!=null)return null;
            found=x;
        }
        return found;
    }
    private boolean autoReceipt(){
        return app==3 && peer==DANA_CARD && type==0 && value>0 && !edited && !separate &&
            !unlinked && !hasBankCopy && note.isEmpty() && !Parser.danaPending(title);
    }
    // Work on the sorted, already reconciled rows. Count competing receipts even
    // when one of them also has another bank candidate.
    private static void matchDanaCards(List<Entry> rows){
        Map<Entry,Entry> matches=new HashMap<>();
        Set<Entry> seen=new HashSet<>(),contested=new HashSet<>();
        for(int i=0;i<rows.size();i++){
            Entry r=rows.get(i);
            if(!r.autoReceipt())continue;
            int lo=i,hi=i+1;
            while(lo>0 && r.time-rows.get(lo-1).time<=DANA_WINDOW)lo--;
            while(hi<rows.size() && rows.get(hi).time-r.time<=DANA_WINDOW)hi++;
            List<Entry> nearby=rows.subList(lo,hi);
            Entry bank=bankCopy(nearby,r);
            for(Entry x:nearby){
                if(x==r || x.value!=r.value)continue;
                if(x.danaIssuer()>=0 && !seen.add(x))contested.add(x);
                // A separate card charge or an already classified payment is not
                // evidence for converting another debit of the same amount.
                if((Card.purchase(x) && x!=bank) || Card.manual(x.app) || (x.danaCard() && x.type==2))bank=null;
            }
            if(bank!=null)matches.put(r,bank);
        }
        if(matches.isEmpty())return;
        Set<Entry> hidden=new HashSet<>();
        for(int i=0;i<rows.size();i++){
            Entry r=rows.get(i),bank=matches.get(r);
            if(bank==null || contested.contains(bank))continue;
            // Inference is a view only. Keep the raw receipt unchanged for a late
            // competing notification or an explicit split.
            Entry merged=new Entry();
            merged.id=r.id;merged.time=r.time;merged.key=r.key;merged.app=r.app;
            merged.value=r.value;merged.title=r.title;merged.type=2;
            merged.peer=bank.danaIssuer();merged.autoBank=bank;merged.hasBankCopy=true;
            rows.set(i,merged);
            hidden.add(bank);
        }
        rows.removeAll(hidden);
    }
    int peer=-1;
    long linked,linkedPartner,extra;
    static final long TRANSFER_WINDOW=12000;
    int transferFrom=-1,transferTo=-1;
    int account(){return app==1?0:app;}
    static String accountLabel(int n){return n==0?"BCA":n==Flip.BLU?"blu":Parser.apps[n];}
    static final long WINDOW=15000;
    String customName;
    String source(){
        if(danaCard())return peer==DANA_CARD?"Kartu kredit · DANA":Parser.apps[peer]+" · DANA";
        if(grabCopy!=0)return Parser.apps[Card.uob(app)?Card.GRAB:Card.GRAB_BCA];
        if(app>=Parser.CUSTOM)return customName==null?"Manual":customName;
        if(repayment() && Card.manual(peer))return "BCA \u2192 "+Parser.apps[peer];
        if(app==0 && separate && title.endsWith(" manual"))return "BCA";
        if(app==Card.APP && title.equals("Belanja kartu manual"))return "Kartu kredit";
        if(app<=1 && Card.purchase(this))return "Kartu BCA";
        if(viaFlip)return "BCA · Flip";if(linked!=0)return "Antar akun";return partner==0?Parser.apps[app]:"BCA";}
    boolean matches(Entry other){
        if(separate || other.separate)return false;
        if(app<0 || app>1 || other.app!=1-app || value<=0 || value!=other.value)return false;
        if(Card.purchase(this)!=Card.purchase(other))return false;
        if(type==5 && other.type==5 && Card.manual(peer) && Card.manual(other.peer) && peer!=other.peer)return false;
        long delay=Math.abs(time-other.time);
        if(diary && other.diary && !title.equalsIgnoreCase(other.title))return false;
        if(delay>WINDOW || partner!=0 || other.partner!=0)return false;
        if(type!=0 && other.type!=0 && type!=other.type)return false;
        if(type==4 && other.type!=4 || type!=4 && other.type==4)return false;
        if((edited && type==0 || other.edited && other.type==0) && type!=other.type)return false;
        if(type==0 && other.type==0 && delay>5000)return false;
        if(!note.isEmpty() && !other.note.isEmpty())return false;
        String a=family(),b=other.family();
        if(!a.isEmpty() && !b.isEmpty() && !a.equals(b))return false;
        String x=party(),y=other.party();
        return x.isEmpty() || y.isEmpty() || x.equalsIgnoreCase(y);
    }
    // Match the closest eligible alert once. The raw records stay intact.
    static List<Entry> combine(List<Entry> sorted,YearMonth month){
        return combine(sorted,start(month),start(month.plusMonths(1)));
    }
    static List<Entry> combine(List<Entry> sorted,long start,long end){
        List<Entry> shown=new ArrayList<>();
        for(Entry e:sorted){
            Entry pair=null;
            if(e.app<=1 && e.value>0 && !e.separate){
                for(int j=shown.size()-1;j>=0;j--){
                    Entry candidate=shown.get(j);
                    if(e.time-candidate.time>WINDOW)break;
                    if(candidate.matches(e)){pair=candidate;break;}
                }
            }
            if(pair==null){shown.add(e);continue;}
            pair.partner=e.id;
            pair.edited|=e.edited;
            if(pair.type==5 && e.diary)pair.diary=true;
            pair.unlinked|=e.unlinked;
            if(pair.peer==-1 || (pair.peer==MASKED_DANA && e.peer>=0))pair.peer=e.peer;
            if(pair.type==0)pair.type=e.type;
            if(pair.note.isEmpty() && !e.note.isEmpty()){
                pair.note=e.note;
                long old=pair.id;pair.id=e.id;pair.partner=old;
            }
            if(e.diary || pair.party().isEmpty() && (!e.party().isEmpty() || pair.title.startsWith("Cek ")))pair.title=e.title;
            if(pair.title.startsWith("Cek ") && pair.type>0)pair.title=types[pair.type];
        }
        // A wallet may post an empty placeholder and then the completed receipt.
        Set<Entry> placeholders=new HashSet<>();
        for(int i=0;i<shown.size();i++){
            Entry e=shown.get(i);
            if(e.app!=2 || e.edited || e.value!=0 || e.type!=0 || !e.note.isEmpty())continue;
            for(int j=i-1;j>=0 && e.time-shown.get(j).time<=3000;j--){
                Entry prev=shown.get(j);
                if(prev.app==2 && prev.key==e.key && prev.value>0){placeholders.add(e);break;}
            }
            for(int j=i+1;j<shown.size() && shown.get(j).time-e.time<=3000;j++){
                Entry next=shown.get(j);
                if(next.app==2 && next.key==e.key && next.value>0){placeholders.add(e);break;}
            }
        }
        shown.removeAll(placeholders);
        Card.reconcile(shown);
        Flip.attach(shown);
        linkTransfers(shown);
        matchDanaCards(shown);
        shown.removeIf(e->e.time<start || e.time>=end);
        Collections.reverse(shown);
        return shown;
    }
    private int target(){
        return peer>=0?peer:Parser.peer(title);
    }
    private boolean eligible(){
        if(danaCard() || app>=Parser.CUSTOM || viaFlip || app==Flip.APP || unlinked || edited || separate || value<=0 || !note.isEmpty())return false;
        String name=title.toLowerCase(Locale.ROOT);
        if(name.matches(".*(biaya|admin|fee|refund|qris|pembayaran|pembelian|cashback|tarik tunai).*"))return false;
        return (app<=1 && name.contains("virtual account")) || name.startsWith("transfer") || name.startsWith("top up") || name.startsWith("isi saldo")
            || name.startsWith("kirim uang") || name.startsWith("penerimaan dana");
    }
    private static boolean opposite(Entry out,Entry in){
        if(out.account()==in.account() || out.value!=in.value || out.type!=2)return false;
        if(in.type!=1 && !(in.type==3 && in.app>=2 && in.title.startsWith("Top up")))return false;
        int dest=out.target(),src=in.target();
        if(out.title.toLowerCase(Locale.ROOT).contains("virtual account") && !(Parser.wallet(in.app) && in.type==3 && src==0))return false;
        if(dest>=0 && dest!=in.account() || src>=0 && src!=out.account())return false;
        if(in.peer==MASKED_DANA){
            return out.app==3 && out.title.startsWith("Transfer") && in.account()==0 &&
                in.diary && Math.abs(out.time-in.time)<=3000;
        }
        // Require a named provider on at least one side, never just time and amount.
        return dest==in.account() || src==out.account();
    }
    private static void linkTransfers(List<Entry> entries){
        Map<Entry,Entry> candidates=new HashMap<>();
        Set<Entry> ambiguous=new HashSet<>();
        for(int i=0;i<entries.size();i++){
            Entry a=entries.get(i);
            if(!a.eligible())continue;
            for(int j=i+1;j<entries.size();j++){
                Entry b=entries.get(j);
                if(b.time-a.time>TRANSFER_WINDOW)break;
                if(!b.eligible() || !(opposite(a,b)||opposite(b,a)))continue;
                if(candidates.put(a,b)!=null)ambiguous.add(a);
                if(candidates.put(b,a)!=null)ambiguous.add(b);
            }
        }
        Set<Entry> hidden=new HashSet<>();
        // Older releases recorded generic alerts with no amount. Associate one
        // only when a single nearby GoPay receipt also has a matched deposit.
        Map<Entry,Entry> extras=new HashMap<>();
        Set<Entry> multiple=new HashSet<>();
        for(int i=0;i<entries.size();i++){
            Entry extra=entries.get(i);
            if(extra.app!=2 || extra.value!=0 || extra.type!=0 || extra.edited || extra.unlinked
                    || !extra.note.isEmpty() || !extra.title.equals("Format belum dikenali"))continue;
            Entry receipt=null;
            int count=0;
            for(int j=i-1;j>=0;j--){
                Entry prior=entries.get(j);
                if(extra.time-prior.time>4000)break;
                if(prior.app==2 && prior.value>0){receipt=prior;count++;}
            }
            for(int j=i+1;j<entries.size() && entries.get(j).time-extra.time<=4000;j++){
                if(entries.get(j).app==2 && entries.get(j).value>0)count++;
            }
            if(count==1 && receipt!=null && receipt.type==2 && extras.put(receipt,extra)!=null)multiple.add(receipt);
        }
        for(Entry first:entries){
            Entry second=candidates.get(first);
            if(second==null || hidden.contains(first) || ambiguous.contains(first) || ambiguous.contains(second))continue;
            Entry out=first.type==2?first:second, in=out==first?second:first;
            first.title=accountLabel(out.account())+" → "+accountLabel(in.account());
            first.linked=second.id;
            first.linkedPartner=second.partner;
            if(extras.containsKey(out) && !multiple.contains(out)){
                Entry extra=extras.get(out);
                first.extra=extra.id;
                hidden.add(extra);
            }
            first.transferFrom=out.account();
            first.transferTo=in.account();
            first.type=3;
            hidden.add(second);
        }
        entries.removeAll(hidden);
    }
    private String family(){
        if(title.startsWith("Transfer"))return "transfer";
        if(title.startsWith("QRIS") || title.startsWith("Pembayaran"))return "pay";
        if(title.startsWith("Top up"))return "top";
        return "";
    }
    private String party(){
        String[] parts=title.split("(?i) (?:ke|dari|kepada|di|to|from|at|·) ",2);
        return parts.length==2?parts[1]:"";
    }
    int app,key,type;
    String title="",note="";

    static Entry notification(long time,int app,int key,String title,String body,String normal){
        if(app==3 && !normal.equals(body) && Parser.danaPending(normal))return null;
        if(app==Card.UOB){
            String t=(title+" "+body).toLowerCase(Locale.ROOT);
            if(!Card.mentions(t) && !Card.bill(t) && !t.matches(".*\\b(card|kartu|limit|tagihan)\\b.*"))app=Parser.UOB_BANK;
        }
        String result=Parser.read(title+" "+body,app);
        // An expanded wallet notice may omit the amount shown in the compact receipt.
        if(Parser.wallet(app) && result!=null && result.isEmpty() && !normal.equals(body) && normal.length()+title.length()<=2048){
            body=normal;
            result=Parser.read(title+" "+body,app);
        }
        if(result==null || result.isEmpty())return null;
        Entry entry=from(time,app,key,result,title+" "+body);
        return entry.value>0?entry:null;
    }
    static Entry from(long time,int app,int key,String result,String raw){
        Entry e=new Entry();
        e.time=time;e.app=app;e.key=key;
        int pos=result.indexOf(" · Rp");
        if((app<=1 || Card.isCard(app)) && (Card.isCard(app) || Card.mentions(raw.toLowerCase(Locale.ROOT)) || Card.bill(raw.toLowerCase(Locale.ROOT)))){
            if(pos<0){e.title="Nominal kartu perlu dicek";return e;}
            e.value=Long.parseLong(result.substring(pos+5).replace(".",""));
            boolean bill=result.startsWith("Pelunasan");
            e.type=bill?5:2;
            if(bill && app<=1){
                String t=raw.toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
                e.peer=Card.issuer(t);
                e.diary=(!Parser.category(raw).isEmpty() && t.contains("pengeluaran sebesar")) ||
                    t.matches(".*\\b(didebet|didebit|debited|dari rekening|dari tabungan)\\b.*") ||
                    (Card.manual(e.peer) && t.matches(".*\\b(berhasil|sukses|successful)\\b.*") &&
                    !t.matches(".*\\b(diterima|received|dari bank lain)\\b.*"));
            }
            if(bill && !e.diary && raw.toLowerCase(Locale.ROOT).matches("(?s).*\\b(diterima|received)\\b.*"))e.peer=-1;
            e.title=bill?Card.BILL:Card.PURCHASE;
            return e;
        }
        if(app==Flip.APP){
            e.peer=Flip.destination(raw);
            e.title=pos<0?"Bukti Flip tanpa nominal pasti":Flip.label(e.peer);
            if(pos>=0)e.value=Long.parseLong(result.substring(pos+5).replace(".",""));
            return e;
        }
        if(pos<0){e.title="Format belum dikenali";return e;}
        e.value=Long.parseLong(result.substring(pos+5).replace(".",""));
        String dir=result.substring(0,pos);
        e.type=dir.equals("Masuk")?1:dir.equals("Keluar")?2:dir.equals("Top up")?3:0;
        String s=raw.replaceAll("\\s+"," ").trim();
        if(app==3 && dir.equals("Kartu DANA")){
            e.peer=DANA_CARD;
            s=s.replaceFirst("(?i)\\s+dengan (?:credit card|kartu kredit).*","");
        }else e.peer=Parser.peer(s);
        if(e.type==3 && e.peer==e.account()){
            e.peer=Parser.peer(s.replaceFirst("(?i)\\b(?:top[ -]?up|isi saldo)\\s+",""));
        }
        if(s.matches("(?i).*\\b(?:ke|dari|via|melalui|from|to)\\s+(?:pt\\s+)?flip\\b.*"))e.peer=Flip.APP;
        if(e.type==2 && Flip.destination(s)==Flip.BLU)e.peer=Flip.BLU;
        String category=app<=1?Parser.category(s):"";
        if(!category.isEmpty()){
            if(e.type==1 && Parser.danaSender(s))e.peer=MASKED_DANA;
            e.diary=true;
            e.title=category;
            if(e.peer==Flip.BLU && category.toLowerCase(Locale.ROOT).startsWith("transfer"))e.title="Transfer ke blu";
            return e;
        }
        String lower=s.toLowerCase(Locale.ROOT);
        e.title=e.type==3?"Top up":lower.contains("qris")?"QRIS":
            lower.matches(".*(transfer|kirim|mengirim).*")?"Transfer":
            lower.matches(".*(bayar|payment|pembelian).*")?"Pembayaran":
            e.type==0?dir:types[e.type];
        if(app==3 && e.type==2 && lower.contains("dikirim ke") && e.peer<0){
            e.title="Transfer";
            return e;
        }
        if(e.peer>=0 && e.title.equals("Transfer") && (e.type==2 || e.type==1)){
            e.title+=(e.type==2?" ke ":" dari ")+accountLabel(e.peer);
            return e;
        }
        if(!raw.isEmpty()){
            Matcher m=Pattern.compile("(?i)\\b(di|ke|kepada|dari|at|to|from|merchant)\\s*:?\\s+([\\p{L}][\\p{L} &'’.-]{1,47}?)(?=\\s+(?:sebesar|senilai|sejumlah|berhasil|sukses|pada|tanggal|tgl|dengan|via|untuk|rp(?=\\d|\\b)|idr|telah|saldo|jam|ref|nominal)|[!,;\\n]|\\.$|$)").matcher(s);
            if(m.find()){
                String name=m.group(2).trim();
                if(!name.toLowerCase(Locale.ROOT).matches(".*\\b(rekening|akun|bank|nomor|saldo|aplikasi|anda|kamu|berhasil|transaksi|rp|idr|otp|pin|kode|password)\\b.*"))
                    e.title+=m.group(1).equalsIgnoreCase("merchant")?" · "+name:" "+m.group(1).toLowerCase(Locale.ROOT)+" "+name;
            }
        }
        return e;
    }
    static String money(long n){return (n<0?"−":"")+"Rp"+String.format(Locale.GERMANY,"%,d",Math.abs(n));}
    LocalDate day(){return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate();}
    static long start(YearMonth m){return m.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();}
    static final class Day {
        final LocalDate date;
        final Totals total=new Totals();
        final List<Entry> items=new ArrayList<>();
        Day(LocalDate date){this.date=date;}
    }
    boolean repayment(){return type==5 && app<=1 && (diary || (edited && Card.manual(peer)));}
    static final class Scope {
        static final Scope ALL=new Scope("Semua rekening",-1), BCA=new Scope("BCA",0),
            UOB=new Scope("UOB",Parser.UOB_BANK), GOPAY=new Scope("GoPay",2), DANA=new Scope("DANA",3),
            OVO=new Scope("OVO",Parser.OVO), SHOPEE=new Scope("ShopeePay",4),
            CARDS=new Scope("Kartu kredit",-1), BCA_CARD=new Scope("Kartu kredit BCA",-1), UOB_CARD=new Scope("Kartu kredit UOB",-1);
        static Scope[] values(){return new Scope[]{ALL,BCA,UOB,GOPAY,DANA,OVO,SHOPEE,CARDS,BCA_CARD,UOB_CARD};}
        final String label;
        final int account;
        Scope(String label,int account){this.label=label;this.account=account;}
        boolean credit(){return this==BCA_CARD || this==UOB_CARD;}
        int balanceKey(){return this==BCA_CARD?Card.BCA_MANUAL:this==UOB_CARD?Card.UOB_MANUAL:account;}
        boolean includes(Entry e){
            if(this==ALL)return true;
            if(e.danaCard())return this==CARDS || (credit() && balanceKey()==e.peer);
            if(e.repayment())return this==BCA || (Card.manual(e.peer) && (this==CARDS || credit() && balanceKey()==e.peer));
            if(Card.purchase(e) || Card.isCard(e.app) || Card.manual(e.app)){
                if(this==CARDS)return true;
                if(e.app==Card.APP && "Belanja kartu manual".equals(e.title))return false;
                return this==(Card.uob(e.app)?UOB_CARD:BCA_CARD);
            }
            if(account<0)return false;
            if(e.type==3 && e.transferFrom>=0)return account==e.transferFrom || account==e.transferTo;
            return account==e.account();
        }
    }
    static final Scope[] CASH={Scope.BCA,Scope.UOB,Scope.GOPAY,Scope.DANA,Scope.OVO,Scope.SHOPEE};
    static final Scope[] CREDIT={Scope.BCA_CARD,Scope.UOB_CARD};
    static final class Balance {
        final long since;
        long current;
        Balance(long amount,long since){this.current=amount;this.since=since;}
        void apply(Scope account,Entry e){
            if(e.time<=since || !account.includes(e))return;
            if(account.credit()){
                if(e.repayment())current+=e.value;
                else if(e.type==2)current-=e.value;
                else if(e.type==1 && e.edited)current+=e.value;
                return;
            }
            if(e.repayment() && account==Scope.BCA)current-=e.value;
            else if(e.type==1)current+=e.value;
            else if(e.type==2)current-=e.value;
            else if(e.type==3){
                if(e.transferFrom==account.account)current-=e.value;
                else if(e.transferTo==account.account)current+=e.value;
                else if(e.transferFrom<0 && Parser.wallet(e.app) && e.title.startsWith("Top up"))current+=e.value;
            }
        }
    }
    static final class Period {
        LocalDate today,focus;
        boolean daily=true;
        Period(LocalDate now){today=focus=now;}
        YearMonth month(){return YearMonth.from(focus);}
        void select(LocalDate day){focus=day.isAfter(today)?today:day;}
        void update(LocalDate now){
            boolean follow=daily?focus.equals(today):month().equals(YearMonth.from(today));
            today=now;
            select(follow?now:focus);
        }
        LocalDate stripStart(){
            LocalDate start=focus.minusDays(2);
            if(start.isBefore(month().atDay(1)))start=month().atDay(1);
            if(start.plusDays(4).isAfter(month().atEndOfMonth()))start=month().atEndOfMonth().minusDays(4);
            return start;
        }
    }
    static final class History {
        final Totals month=new Totals();
        final NavigableMap<LocalDate,Day> days=new TreeMap<>(Collections.reverseOrder());
        History(List<Entry> entries){this(entries,Scope.ALL);}
        History(List<Entry> entries,Scope scope){this(entries,scope,null);}
        History(List<Entry> entries,Scope scope,LocalDate selected){
            for(Entry entry:entries){
                // Hide old automatic placeholders without changing saved rows or user corrections.
                if(entry.value==0 && entry.type==0 && !entry.edited && entry.note.isEmpty())continue;
                if(entry.app==3 && entry.type==0 && !entry.edited && entry.note.isEmpty() && Parser.danaPending(entry.title))continue;
                if(!scope.includes(entry))continue;
                LocalDate date=entry.day();
                if(selected!=null && !selected.equals(date))continue;
                Day day=days.computeIfAbsent(date,Day::new);
                day.items.add(entry);
                day.total.add(entry,scope);
                month.add(entry,scope);
            }
        }
        List<Object> rows(Set<LocalDate> open){
            List<Object> rows=new ArrayList<>();
            for(Day day:days.values()){
                rows.add(day);
                if(open.contains(day.date))rows.addAll(day.items);
            }
            return rows;
        }
    }
    static class Totals {
        long in,out,bcaCard,uobCard,transferIn,transferOut;
        int review;
        void add(Entry e){add(e,Scope.ALL);}
        void add(Entry e,Scope scope){
            if(e.type==3 && scope.account>=0){
                if(scope.account==e.transferFrom)transferOut+=e.value;
                if(scope.account==e.transferTo)transferIn+=e.value;
            }
            if(e.type==1)in+=e.value;
            if(e.type==2){
                out+=e.value;
                if(e.danaCard()){
                    if(e.peer==Card.BCA_MANUAL)bcaCard+=e.value;
                    if(e.peer==Card.UOB_MANUAL)uobCard+=e.value;
                }else if(Card.purchase(e) || Card.manual(e.app)){
                    if(Card.uob(e.app))uobCard+=e.value;
                    else bcaCard+=e.value;
                }
            }
            if(e.type==0)review++;
        }
    }
}


