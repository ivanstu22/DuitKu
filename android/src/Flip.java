package id.duitku.lab;

import java.util.*;
import java.util.regex.*;

final class Flip {
    static final int APP=5, BLU=6;
    static final long WINDOW=300000L;
    private static final Pattern DEST=Pattern.compile(
        "(?i)\\b(?:ke|tujuan|to)\\s*:?\\s+(?:rekening\\s+)?(?:bank\\s+)?(blu(?: by bca digital)?|bca digital|bca|go[ -]?pay|dana|ovo|shopee[ -]?pay)\\b");
    private Flip(){}

    static boolean confirmed(String t){
        if(t.matches(".*\\b(belum|akan|tidak|batal|refund|dikembalikan|kedaluwarsa|expired|pembatalan|harus|silakan|permintaan|pembayaran diterima|dana diterima|dalam proses|top up|isi saldo|bayar tagihan|jangan|ingat|menanti)\\b.*"))return false;
        return t.matches(".*\\b(transfer(?:mu|anmu|an)?|kirim uang|pengiriman uang|uangmu|uang kamu|transaksi|dikirim|terkirim)\\b.*")
            && t.matches(".*\\b(berhasil|sukses|selesai|terkirim|sudah sampai|telah sampai|telah dikirim|sudah dikirim|completed|successful)\\b.*");
    }

    static int destination(String raw){
        Matcher match=DEST.matcher(raw.replaceAll("\\s+"," "));
        if(!match.find())return -1;
        String name=match.group(1).toLowerCase(Locale.ROOT);
        if(name.startsWith("blu") || name.equals("bca digital"))return BLU;
        return Parser.peer("ke "+name);
    }
    static String label(int dest){
        if(dest==BLU)return "Transfer ke blu via Flip";
        if(dest==0 || Parser.wallet(dest))return "Transfer ke "+Entry.accountLabel(dest)+" via Flip";
        return "Transfer via Flip";
    }
    private static boolean debit(Entry b,Entry f){
        if(b.app>1 || b.type!=2 || b.value!=f.value || b.unlinked || b.separate)return false;
        if(b.peer!=-1 && b.peer!=APP)return false;
        String title=b.title.toLowerCase(Locale.ROOT);
        if(!title.startsWith("transfer") && !title.contains("virtual account"))return false;
        if(title.matches(".*\\b(qris|biaya|admin|fee|refund)\\b.*"))return false;
        if(b.peer!=APP && title.matches(".*\\b(ke|to|kepada)\\s+.*"))return false;
        long lag=f.time-b.time;
        return lag>=-15000 && lag<=(b.peer==APP?WINDOW:120000L);
    }
    // A receipt never creates a second debit. Require a unique match in both directions.
    static void attach(List<Entry> rows){
        Map<Entry,Entry> match=new HashMap<>();
        Set<Entry> conflicts=new HashSet<>();
        for(int i=0;i<rows.size();i++){
            Entry f=rows.get(i);
            if(f.app!=APP || f.type!=0 || f.value<=0 || f.edited || f.unlinked)continue;
            for(int j=i;j>=0 && f.time-rows.get(j).time<=WINDOW;j--)
                if(debit(rows.get(j),f))candidate(rows.get(j),f,match,conflicts);
            for(int j=i+1;j<rows.size() && rows.get(j).time-f.time<=15000;j++)
                if(debit(rows.get(j),f))candidate(rows.get(j),f,match,conflicts);
        }
        Set<Entry> hidden=new HashSet<>();
        Map<Entry,Entry> deposits=new HashMap<>();
        Set<Entry> ambiguous=new HashSet<>();
        for(Entry f:rows){
            if(f.app!=APP || !match.containsKey(f))continue;
            Entry bank=match.get(f);
            if(conflicts.contains(bank)||conflicts.contains(f))continue;
            bank.receipt=f.id;
            bank.viaFlip=true;
            bank.title=label(f.peer);
            hidden.add(f);
            // blu belongs to another person. Never infer ownership from a destination alone.
            if(bank.edited || (f.peer!=0 && !Parser.wallet(f.peer)))continue;
            for(Entry dest:rows){
                if(dest.account()!=f.peer || dest.type!=1 || dest.peer!=APP || dest.edited
                    || dest.unlinked || dest.separate || dest.value!=f.value || Math.abs(dest.time-f.time)>30000)continue;
                candidate(bank,dest,deposits,ambiguous);
            }
        }
        for(Entry bank:rows){
            if(!bank.viaFlip || !deposits.containsKey(bank))continue;
            Entry dest=deposits.get(bank);
            if(ambiguous.contains(bank)||ambiguous.contains(dest))continue;
            bank.transferFrom=bank.account();
            bank.transferTo=dest.account();
            bank.type=3;
            bank.linked=dest.id;
            bank.linkedPartner=dest.partner;
            bank.title="BCA → Flip → "+Entry.accountLabel(dest.account());
            hidden.add(dest);
        }
        rows.removeAll(hidden);
    }
    private static void candidate(Entry a,Entry b,Map<Entry,Entry> match,Set<Entry> conflicts){
        if(match.put(a,b)!=null)conflicts.add(a);
        if(match.put(b,a)!=null)conflicts.add(b);
    }
}
