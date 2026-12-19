package id.duitku.lab;

import java.util.*;
import java.util.regex.*;

final class Card {
    static final int APP=6, UOB=7, UOB_MAIL=8, BCA_MANUAL=9, UOB_MANUAL=10, GRAB=13, GRAB_BCA=14;
    static final String GRAB_SUFFIX="grab_uob_suffix";
    static final String BCA_SUFFIX="grab_bca_suffix", BCA_NETWORK="grab_bca_network";
    static final String[] NETWORKS={"Mastercard","Visa","JCB"};
    static boolean isGrab(int app){return app==GRAB || app==GRAB_BCA;}
    private static final Pattern CHARGE=Pattern.compile(
        "(?i)Your (Mastercard|Visa|JCB) ([0-9]{4}) has been charged (?:RP|IDR)\\s*([0-9]{1,12}|[0-9]{1,3}(?:\\.[0-9]{3}){1,3})(?:,00)? for booking ([A-Z0-9-]{6,64})\\.?");
    static Entry grab(long stamp,String body,String uobSuffix,String bcaSuffix,String bcaNetwork){
        if(body==null || body.length()>2048)return null;
        Matcher m=CHARGE.matcher(body.replace('\u00a0',' ').trim().replaceAll("\\s+"," "));
        if(!m.matches())return null;
        String suffix=m.group(2),network=m.group(1);
        if(suffix.equals(uobSuffix) && suffix.equals(bcaSuffix))return null;
        boolean uob=suffix.equals(uobSuffix) && network.equalsIgnoreCase("Mastercard");
        boolean bca=suffix.equals(bcaSuffix) && network.equalsIgnoreCase(bcaNetwork);
        if(!uob && !bca)return null;
        long amount=Long.parseLong(m.group(3).replace(".",""));
        if(amount<=0)return null;
        Entry e=new Entry();
        e.app=uob?GRAB:GRAB_BCA;e.time=stamp;e.type=2;e.value=amount;e.title=PURCHASE;
        // Store a token, never the booking reference or notification text.
        e.key=m.group(4).toUpperCase(Locale.ROOT).hashCode();
        return e;
    }
    static boolean email(int app){return app==APP || app==UOB_MAIL;}
    static boolean uob(int app){return app==GRAB || app==UOB || app==UOB_MAIL || app==UOB_MANUAL;}
    static boolean isCard(int app){return isGrab(app) || app==UOB || email(app);}
    static boolean manual(int app){return app==BCA_MANUAL || app==UOB_MANUAL;}
    static final String PURCHASE="Belanja kartu kredit";
    static final String BILL="Pelunasan kartu kredit";
    private Card(){}
    static boolean mentions(String t){
        return t.contains("kartu kredit") || t.contains("credit card") || t.contains("kartukreditbca");
    }
    static boolean bill(String t){
        return t.matches(".*\\b(pembayaran (?:tagihan )?kartu kredit|bayar (?:tagihan )?kartu kredit|pelunasan kartu kredit|credit card bill payment|pembayaran tagihan kk|(?:bayar|pembayaran|pelunasan) (?:tagihan )?(?:cc|kk)|(?:pembayaran|bayar) (?:tagihan )?(?:bca|uob) (?:credit card|kartu kredit))\\b.*");
    }
    // Match the issuer next to the card name, not the sending app or debit account.
    static int issuer(String raw){
        String t=raw.toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
        String name="(?:kartu kredit|credit card|cc|kk)";
        String prefix=".*\\b"+name+"\\s*[:\\-]?\\s*(?:bank )?";
        boolean bca=t.matches(prefix+"bca\\b.*") || t.matches(".*\\bbca "+name+"\\b.*");
        boolean uob=t.matches(prefix+"uob\\b.*") || t.matches(".*\\buob "+name+"\\b.*");
        return bca==uob?-1:bca?BCA_MANUAL:UOB_MANUAL;
    }
    static boolean gmail(String text){return preview(text,true,false)==APP;}
    static int preview(String text,boolean bcaEnabled,boolean uobEnabled){
        String t=text.toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
        boolean bca=t.contains("kartukreditbca") || t.contains("kartu kredit bca") || t.contains("bca credit card");
        boolean uob=t.matches(".*\\buob\\b.*") && mentions(t);
        if(bca==uob)return -1;
        if(bca && bcaEnabled && t.contains("credit card transaction notification"))return APP;
        if(uob && uobEnabled && t.matches(".*\\b(transaction|transaksi|bertransaksi|pembelanjaan|purchase|used|pembelian)\\b.*"))return UOB_MAIL;
        return -1;
    }
    static String flow(String t){
        if(!mentions(t) && !bill(t))return null;
        if(t.matches(".*\\b(cvv|cvc|otp|unsuccessful|not approved|not authorized|not authorised|tidak disetujui|dibatalkan|debit card|kartu debit|cash advance|tarik tunai|cashback|available credit|credit limit|pin|declined|ditolak|gagal|refund|pembatalan|reversal|dibatalkan|pengembalian|jatuh tempo|tagihan minimum|promo|penawaran|sisa limit|belum|tidak berhasil)\\b.*"))return null;
        if(bill(t))return t.matches(".*\\b(berhasil|diterima|lunas|sukses|pengeluaran sebesar|successful)\\b.*")?"Pelunasan":null;
        if(t.matches(".*\\b(tagihan|statement|minimum payment|angsuran|cicilan|akan dibebankan)\\b.*"))return null;
        return t.matches(".*\\b(terima kasih telah bertransaksi|berhasil|disetujui|telah bertransaksi|approved|successful|pembelanjaan|anda melakukan transaksi|transaksi sebesar|was used|has been used|telah digunakan|telah melakukan transaksi|thank you for using)\\b.*")?"Keluar":null;
    }
    static boolean purchase(Entry e){
        return (e.app<=1 || isCard(e.app)) && e.title.equals(PURCHASE);
    }
    static void reconcile(List<Entry> list){
        matchCopies(list,false);
        // Include late bank/email twins of confirmed DANA payments before hiding them.
        list.removeIf(e->e.pinnedUob);
        matchCopies(list,true);
    }
    private static void matchCopies(List<Entry> list,boolean grab){
        // A Gmail preview is secondary to a matching native bank notification.
        Set<Entry> hidden=new HashSet<>();
        Map<Entry,Entry> possible=new HashMap<>();
        Set<Entry> many=new HashSet<>();
        for(int i=0;i<list.size();i++){
            Entry a=list.get(i);
            if(!purchase(a) || a.separate || a.unlinked || a.edited || a.type!=2)continue;
            if(!grab && isGrab(a.app))continue;
            for(int j=i+1;j<list.size();j++){
                Entry b=list.get(j);
                if(b.time-a.time>60000)break;
                if(!purchase(b) || b.separate || b.unlinked || b.edited || b.type!=2 || a.value!=b.value ||
                   uob(a.app)!=uob(b.app))continue;
                if(grab ? isGrab(a.app)==isGrab(b.app) : isGrab(b.app) || email(a.app)==email(b.app))continue;
                if(possible.put(a,b)!=null)many.add(a);
                if(possible.put(b,a)!=null)many.add(b);
            }
        }
        for(Entry a:list){
            if((grab?isGrab(a.app):email(a.app)) || !possible.containsKey(a))continue;
            Entry b=possible.get(a);
            if(many.contains(a)||many.contains(b))continue;
            if(grab)a.grabCopy=b.id;else {a.cardCopy=b.id;a.pinnedUob|=b.pinnedUob;}
            hidden.add(b);
        }
        list.removeAll(hidden);
    }
}
