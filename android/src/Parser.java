package id.duitku.lab;
import java.util.*;
import java.util.regex.*;
final class Parser {
    static final int OVO=11,UOB_BANK=12,CUSTOM=100;
    static final String[] apps={"BCA mobile","myBCA","GoPay","DANA","ShopeePay","Flip","Kartu BCA · Gmail","Kartu UOB","Kartu UOB · Gmail","Kartu BCA","Kartu UOB","OVO","UOB","Kartu UOB · Grab","Kartu BCA · Grab"};
    static boolean wallet(int app){return app==2 || app==3 || app==4 || app==OVO;}
    static int index(String pkg){
        switch(pkg){
            case "com.bca": return 0;
            case "com.bca.mybca.omni.android": return 1;
            case "com.gojek.gopay": return 2;
            case "ovo.id": return OVO;
            case "id.dana": return 3;
            case "com.shopeepay.id": return 4;
            case "com.uob.id.digitalbank": return Card.UOB;
            case "com.grabtaxi.passenger": return Card.GRAB;
            case "id.flip": return Flip.APP;
            default:return -1;
        }
    }
    private static final Pattern DANA_PENDING=Pattern.compile(
        "(?i)\\b(?:selesaikan (?:sebelum|pembayaran|transaksi)|lanjutkan pembayaran|bayar sebelum|menunggu pembayaran|pembayaran (?:tertunda|pending)|pending payment|pending|belum dibayar)\\b");
    static boolean danaPending(String text){
        return DANA_PENDING.matcher(text.replace('\u00a0',' ').replaceAll("\\s+"," ")).find();
    }
    static boolean danaProtection(String title,String body){
        return title.trim().equalsIgnoreCase("DANA Protection") &&
            !amount.matcher(body.toLowerCase(Locale.ROOT)).find();
    }
    static boolean danaSender(String text){
        return text.toLowerCase(Locale.ROOT).matches(".*\\bpemasukan sebesar .*\\bdari (?:\\*{2}pay \\*{2}bit \\*{3}[^ ]+|(?:pt )?espay debit [^ ]+.*) di kategori transfer rekening\\.?$");
    }
    static int peer(String text){
        Matcher m=Pattern.compile("(?i)\\b(?:ke|dari|via|melalui|tujuan|from|to|top[ -]?up|isi saldo)\\s+(?:rekening\\s+)?(?:bank\\s+)?(bca|bank central asia|go[ -]?pay|dana|ovo|uob|shopee[ -]?pay)\\b").matcher(text);
        if(!m.find())return -1;
        String name=m.group(1).toLowerCase(Locale.ROOT).replaceAll("[ -]","");
        if(name.equals("bca") || name.equals("bankcentralasia"))return 0;
        if(name.equals("gopay"))return 2;
        if(name.equals("dana"))return 3;
        if(name.equals("uob"))return UOB_BANK;
        if(name.equals("ovo"))return OVO;
        return 4;
    }
    static final Pattern amount=Pattern.compile("(?:rp\\.?|idr)\\s*([0-9]+(?:[.,][0-9]+)*)(?![\\d.,]*\\d)");
    static String read(String raw){return read(raw,-1);}
    static String read(String raw,int app){
        if(app==3 && danaPending(raw))return null;
        if(Card.isGrab(app))return null; // Only accept a confirmed, locally paired receipt.
        String t=raw.toLowerCase(Locale.ROOT).replace('\u00a0',' ').replaceAll("\\s+"," ");
        if(t.matches(".*(otp|\\bpin\\b|password|verification|verifikasi|kode|rahasia|passcode|login|one.time|jangan bagikan|otorisasi|sandi|validasi|kode akses).*"))return null;
        if(t.matches(".*(promo|diskon|voucher|hemat|hingga|buruan|klaim sekarang|klaim hadiah|kesempatan menang|berkesempatan|yuk bayar|yuk transfer|bayar sekarang|ayo bayar|ayo transfer|cashback s[.]?d[.]?|dapatkan|minimal belanja|kesempatan|gagal|failed|pending|belum diterima|belum masuk|ditolak|tidak sukses|unsuccessful|declined|cancelled|canceled|akan diproses|akan didebet|akan didebit|akan dikredit|terjadwal|dijadwalkan|masih dalam proses|mohon konfirmasi|harap konfirmasi|permohonan|tertunda|diproses|dibatalkan|belum berhasil|tidak berhasil|menunggu|permintaan|tagihan jatuh tempo).*"))return null;
        if(app==2 && t.matches(".*\\b(belum dikirim|tidak terkirim|akan dikirim|transfer dijadwalkan|belum terkirim|silakan transfer|coba lagi)\\b.*"))return null;
        if(app==Flip.APP && !Flip.confirmed(t))return null;
        boolean card=Card.isCard(app) || ((app==0 || app==1) && (Card.mentions(t) || Card.bill(t)));
        String cardFlow=card?Card.flow(t):null;
        if(card && cardFlow==null)return null;
        if(card && t.matches(".*\\b(?:usd|sgd|eur|jpy|aud|gbp)\\s*[0-9].*"))return null;
        Matcher m=amount.matcher(t);
        if(!m.find())return "";
        String a=m.group(1);
        if(m.find() || !a.matches("(?:\\d{1,12}|\\d{1,3}(?:\\.\\d{3}){1,3}|\\d{1,3}(?:,\\d{3}){1,3})(?:[.,]00)?"))return "";
        a=a.replaceFirst("[.,]00$","").replace(".","").replace(",","");
        long n=Long.parseLong(a);
        if(n==0)return "";
        if(card)return cardFlow+" · Rp"+String.format(Locale.GERMANY,"%,d",n);
        if(app==Flip.APP)return "Bukti Flip · Rp"+String.format(Locale.GERMANY,"%,d",n);
        if(app==4 && t.matches(".*\\btransfer masuk\\s+(?:rp\\.?|idr)\\s*[0-9.,]+\\s+dari\\s+.+")
                && !t.matches(".*\\b(belum|akan|batal|tidak|refund|dikembalikan)\\b.*"))
            return "Masuk \u00b7 Rp"+String.format(Locale.GERMANY,"%,d",n);
        if(app==UOB_BANK){
            if(t.matches(".*\\b(?:usd|sgd|eur|jpy|aud|gbp|points?|poin|refund|reversal|belum|akan|card|kartu|tagihan|limit)\\b.*"))return null;
            String fmt=" \u00b7 Rp"+String.format(Locale.GERMANY,"%,d",n);
            if(t.matches(".*\\b(?:transfer masuk|dana masuk|uang masuk|dikreditkan|credited|menerima transfer|transfer received|transfer dari|transfer berhasil dari)\\b.*"))return "Masuk"+fmt;
            if(t.matches(".*\\b(?:didebit|didebet|debited|transfer keluar|transfer berhasil|transfer sukses|payment successful)\\b.*"))return "Keluar"+fmt;
        }
        if(app==OVO){
            if(t.matches(".*\\b(belum|akan|tidak|batal|refund|dikembalikan|points?|poin|menunggu|permintaan)\\b.*"))return null;
            String fmt=" \u00b7 Rp"+String.format(Locale.GERMANY,"%,d",n);
            if(t.matches(".*\\b(top[ -]?up|isi saldo)\\b.*") && t.matches(".*\\b(berhasil|sukses|diterima|masuk)\\b.*"))return "Top up"+fmt;
            boolean sent=t.matches(".*\\b(pembayaran|bayar|pembelian|transfer ke|dikirim ke|terkirim ke|mengirim|transfer berhasil .*ke)\\b.*");
            boolean received=t.matches(".*\\b(transfer masuk|menerima|dana masuk|uang masuk|saldo masuk|transfer dari|kiriman dari|diterima dari)\\b.*");
            if(sent && received)return "Cek arah"+fmt;
            if(received)return "Masuk"+fmt;
            if(sent && t.matches(".*\\b(berhasil|sukses|terkirim|telah dikirim|sudah dikirim)\\b.*"))return "Keluar"+fmt;
        }
        if(app==3){
            if(t.matches(".*\\b(?:rp\\.?|idr)\\s*[0-9.,]+ (?:telah|sudah|berhasil) dibayar ke .{1,80} dengan (?:credit card|kartu kredit)(?:\\s*💸)?[.!]?\\s*")
                && !t.matches(".*\\b(belum|tidak|refund|dikembalikan|batal)\\b.*"))
                return "Kartu DANA · Rp"+String.format(Locale.GERMANY,"%,d",n);
            if(t.matches(".*\\b(belum|akan|tidak|jangan|batal|refund|dikembalikan)\\b.*"))return null;
            if(t.matches(".*\\b(?:rp\\.?|idr)\\s*[0-9.,]+\\s+(?:telah|sudah|berhasil) dikirim ke .+"))
                return "Keluar · Rp"+String.format(Locale.GERMANY,"%,d",n);
            if(t.matches(".*\\b(transfer masuk|uang masuk|saldo masuk|telah diterima|sudah diterima|menerima uang)\\b.*"))
                return "Masuk · Rp"+String.format(Locale.GERMANY,"%,d",n);
        }
        if(app==2){
            String formatted=" · Rp"+String.format(Locale.GERMANY,"%,d",n);
            if(t.matches(".*\\b(refund|dikembalikan|pengembalian dana)\\b.*"))return "Cek arah"+formatted;
            boolean received=t.matches(".*\\b(diterima|terima uang|menerima|masuk|kiriman dari|dikirim dari|transfer dari)\\b.*");
            boolean sent=t.matches(".*\\b((?:udah|sudah|telah|berhasil) (?:di)?kirim(?:kan)? ke|terkirim ke|dikirim ke|transfer berhasil .* ke|berhasil transfer ke)\\b.*");
            if(sent && received)return "Cek arah"+formatted;
            if(sent)return "Keluar"+formatted;
            if(received && t.matches(".*\\b(berhasil|diterima|masuk|menerima|udah|sudah|telah)\\b.*"))return "Masuk"+formatted;
        }
        if(app==0 || app==1){
            String flow=bcaFlow(t.replaceFirst("^(?:catatan finansial|bca mobile|mybca)\\s*[:\\-]?\\s*",""));
            if(flow!=null)return flow+" · Rp"+String.format(Locale.GERMANY,"%,d",n);
        }
        boolean in=t.matches(".*(diterima|menerima|masuk|credited|received|dikreditkan|terima uang|mendapat kiriman).*");
        boolean out=t.matches(".*(bayar|pembelian|debit|mengirim|kirim uang|terkirim|keluar|paid|payment|sent|transfer ke|transfer keluar|transfer .* ke |berkurang).*");
        boolean top=t.matches(".*(top.?up|isi saldo).*");
        if(!in && !out && !top && !t.matches(".*(transaksi|transfer|qris).*"))return "";
        String type=top?"Top up":in==out?"Cek arah":in?"Masuk":"Keluar";
        if(!t.matches(".*(berhasil|sukses|successful|diterima|menerima|terkirim|received|dikreditkan|didebit|paid|telah masuk).*"))type="Cek status";
        return type+" · Rp"+String.format(Locale.GERMANY,"%,d",n);
    }

    private static final Pattern DIARY=Pattern.compile(
        "(?i)\\b(pengeluaran|pemasukan|income|expense|expenditure)\\s+(?:sebesar\\s+|of\\s+)?(?:idr|rp\\.?)\\s*[0-9.,]+(?:\\s+(?:dari|ke|from|to)\\s+.{1,100}?)?\\s+(?:di kategori|pada kategori|in (?:the )?category)\\s+([\\p{L}][\\p{L} &/\\-]{1,54})[.!]?$");
    static String category(String raw){
        Matcher m=DIARY.matcher(raw.replace('\u00a0',' ').replaceAll("\\s+"," ").trim());
        return m.find()?m.group(2).trim():"";
    }
    // A debit/credit posted to a deposit account is stronger evidence than
    // the generic words "transfer", "kartu debit" or "kartu kredit".
    private static String bcaFlow(String t){

        if(t.matches(".*\\b(akan |harap |silakan |segera lakukan|jatuh tempo|sisa tagihan|dalam proses|belum |tidak dapat|tidak sukses|not successful).*"))return "Cek status";
        Matcher diary=DIARY.matcher(t.trim());
        if(diary.find())return diary.group(1).matches("pemasukan|income")?"Masuk":"Keluar";
        if(t.matches(".*(top.?up|isi saldo).*"))return "Top up";
        if(t.matches(".*\\bpengeluaran sebesar\\b.*"))return "Keluar";
        if(t.matches(".*\\bpemasukan sebesar\\b.*"))return "Masuk";
        boolean refund=t.matches(".*\\b(refund|pengembalian dana|dana kembali|dikembalikan)\\b.*");
        boolean plus=t.matches(".*\\b(dikredit(?:kan)?|credited|ditransfer ke rekening anda|transfer (?:dana )?masuk|transfer dari|dana masuk|uang masuk|saldo bertambah|penerimaan dana|menerima|diterima|received|incoming transfer|credit transaction|transaksi (?:cr|kredit)|(?<!kartu )kredit(?: masuk)?(?: sebesar)? (?=rp|idr)|mutasi kredit|kredit masuk|kredit rekening|kredit sebesar)\\b.*")
            ||t.matches("^(kredit|cr)\\b.*");
        boolean minus=t.matches(".*\\b(dideb[ei]t(?:kan)?|debited|pendeb[ei]tan|transfer (?:dana )?keluar|dana keluar|uang keluar|saldo berkurang|penarikan tunai|tarik tunai|mengirim(?:kan)?|terkirim|outgoing transfer|debit transaction|transaksi (?:db|deb[ei]t)|(?<!kartu )deb[ei]t(?: keluar)?(?: sebesar)? (?=rp|idr)|mutasi deb[ei]t|deb[ei]t rekening|deb[ei]t sebesar)\\b.*")
            ||t.matches("^(deb[ei]t|db)\\b.*");
        if(refund)return minus?"Cek arah":t.matches(".*(berhasil|sukses|dikembalikan|dikreditkan|diterima).*")?"Masuk":"Cek status";
        if(plus && minus)return "Cek arah";
        if(plus)return "Masuk";
        if(minus)return "Keluar";
        if(t.matches(".*\\b(transfer|trf|kirim uang)\\b.*\\b(ke|kepada|to)\\b.*") && !t.contains("rekening anda"))return "Keluar";
        if(t.matches(".*\\b(pembayaran|pembelian|pembelanjaan|transaksi qris|bayar qris|transaksi kartu debit)\\b.*"))return "Keluar";
        if(t.matches(".*\\b(qris|paid)\\b.*(sukses|berhasil|successful).*"))return "Keluar";
        return null;
    }
}
