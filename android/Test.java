package id.duitku.lab;
class Test {
    static int total;
    static void check(String s,String expected){
        if(!java.util.Objects.equals(Parser.read(s),expected))throw new AssertionError(s+" => "+Parser.read(s));
        total++;
    }
    static final String mobile="BCA mobile Financial Diary: Pengeluaran sebesar IDR 1.00 di kategori Transfer Rekening.";
    static final String my="Catatan Finansial Pengeluaran sebesar IDR 1.00 di kategori Transfer Rekening.";
    static Entry event(int id,int app,long time,String text){
        Entry e=Entry.from(time,app,id,Parser.read(text,app),text);e.id=id;return e;
    }
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void bca(){
        java.time.YearMonth month=java.time.YearMonth.of(2026,12);
        long now=Entry.start(month)+300000;
        Entry a=event(1,0,now,mobile), b=event(2,1,now+800,my);
        require(a.type==2 && b.type==2 && a.value==1 && b.value==1 && a.title.equals("Transfer Rekening") && b.title.equals(a.title),"screenshot");
        require(!a.matches(event(3,1,now,my.replace("Transfer Rekening","Makanan"))),"category");
        require(!a.matches(event(3,1,now,my.replace("1.00","2.00"))),"value");
        require(!a.matches(event(3,1,now+16000,my)),"delay");
        require(!a.matches(event(3,0,now,mobile)),"same app");
        require(!a.matches(event(3,2,now,"Pembayaran berhasil Rp1")),"wallet");
        String incoming="Pemasukan sebesar IDR 5.00 dari ***ABC **XX ***DEF di kategori Transfer Rekening.";
        Entry x=event(8,0,now,"BCA mobile Financial Diary: "+incoming);
        Entry y=event(9,1,now+810,"Catatan Finansial "+incoming);
        require(x.diary && y.diary && x.title.equals("Transfer Rekening") && y.title.equals(x.title),"masked sender");
        require(x.type==1 && y.type==1 && x.value==5 && y.value==5,"incoming 5");
        require(Entry.combine(java.util.Arrays.asList(x,y),month).size()==1,"incoming once");
        Entry credit=event(3,1,now,my.replace("Pengeluaran","Pemasukan"));
        require(credit.type==1 && !a.matches(credit),"opposite");
        require(event(3,0,now,mobile.replace("Pengeluaran","Pemasukan").replace("1.00","1,250,000.00")).value==1250000,"IDR thousands");
        require(event(3,1,now,my.replace("1.00","25.000,00")).value==25000,"rupiah thousands");
        require(event(3,1,now,my.replace("Transfer Rekening","Makanan")).type==2,"food");
        require(Parser.read("BCA mobile Transaksi debet sebesar Rp5.000",0).startsWith("Keluar"),"debit");
        require(Parser.read("Catatan Finansial Transfer masuk Rp1",1).startsWith("Masuk"),"credit");
        require(Parser.read("Transaksi transfer Rp1",1).startsWith("Cek"),"unknown");
        require(Parser.read(mobile+" gagal",0)==null && Parser.read("OTP "+my,1)==null,"blocked");
        java.util.List<Entry> joined=Entry.combine(java.util.Arrays.asList(a,b),month);
        require(joined.size()==1 && a.partner==2 && a.source().equals("BCA"),"merge");
        Entry.Totals t=new Entry.Totals();for(Entry e:joined)t.add(e);
        require(t.out==1 && t.in==0 && t.review==0,"once");
        a.partner=0;a.separate=true;
        require(!a.matches(b),"split");
        require(Entry.combine(java.util.Arrays.asList(event(1,1,now,my),event(2,1,now+100,my),event(3,0,now+200,mobile),event(4,0,now+300,mobile)),month).size()==2,"two transfers");
        require(Entry.combine(java.util.Arrays.asList(event(1,0,Entry.start(month)-20,mobile),event(2,1,Entry.start(month)+20,my)),month).isEmpty(),"midnight");
        Entry legacy=Entry.from(now,0,4,"Cek status · Rp1","");
        require(Entry.combine(java.util.Arrays.asList(legacy,b),month).get(0).type==2,"restore one side");
        System.out.println("BCA paired notifications, direction, boundaries, separate and monthly totals passed");
    }
    static void transfers(){
        java.time.YearMonth month=java.time.YearMonth.of(2026,12);
        long t=Entry.start(month)+50000;
        String go="Transfer berhasil Rp5 udah dikirim ke BCA NAMA CONTOH.";
        String receipt="Pemasukan sebesar IDR 5.00 dari ***ABC **XX ***DEF di kategori Transfer Rekening.";
        Entry wallet=event(20,2,t,go);
        require(wallet.value==5 && wallet.type==2 && wallet.peer==0 && wallet.title.equals("Transfer ke BCA"),"GoPay format");
        Entry b=event(21,0,t+800,"BCA mobile Financial Diary: "+receipt);
        Entry m=event(22,1,t+1200,"Catatan Finansial "+receipt);
        Entry blank=event(23,2,t+1500,"");blank.key=wallet.key;
        java.util.List<Entry> list=Entry.combine(java.util.Arrays.asList(wallet,b,m,blank),month);
        require(list.size()==1 && wallet.type==3 && wallet.title.equals("GoPay → BCA") && wallet.linkedPartner==22,"one transfer");
        Entry.Totals totals=new Entry.Totals();
        Entry.Totals goTotals=new Entry.History(list,Entry.Scope.GOPAY).month;
        Entry.Totals bankTotals=new Entry.History(list,Entry.Scope.BCA).month;
        require(goTotals.transferOut==5 && bankTotals.transferIn==5 && goTotals.out==0 && bankTotals.in==0,"paired transfer");
        require(new Entry.History(list,Entry.Scope.DANA).days.isEmpty(),"other account");
        require(wallet.type==3 && list.size()==1,"unchanged transfer");
        totals.add(wallet);totals.add(event(30,0,t+4000,mobile));
        require(totals.in==0 && totals.out==1 && totals.review==0,"net");
        for(int i=0;i<10;i++){
            Entry a=event(31,2,t,go),c=event(32,1,t+2000,receipt);
            switch(i){
                case 0:c.time=t+12001;break;
                case 1:c.value=6;break;
                case 2:c.type=2;break;
                case 3:c.title="Pembayaran";break;
                case 4:a.peer=3;break;
                case 5:c.unlinked=true;break;
                case 6:a.edited=true;break;
                case 7:a.title="Transfer";a.peer=-1;break;
                case 8:c.peer=4;break;
                case 9:a.title="Transfer biaya admin";break;
            }
            require(Entry.combine(java.util.Arrays.asList(a,c),month).size()==2,"negative "+i);
        }
        require(Entry.combine(java.util.Arrays.asList(event(1,2,t,go),event(2,0,t+1000,receipt),event(3,0,t+1300,receipt)),month).size()==3,"ambiguous");
        require(Entry.combine(java.util.Arrays.asList(event(1,0,t,receipt),event(2,2,t+3000,go)),month).size()==1,"reverse delivery");
        require(Entry.combine(java.util.Arrays.asList(event(1,2,Entry.start(month)-50,go),event(2,0,Entry.start(month)+100,receipt)),month).isEmpty(),"month boundary");
        require(Parser.read("Rp5 udah dikirim ke BCA",2).equals("Keluar · Rp5"),"GoPay without title");
        require(Parser.read("Transfer berhasil Rp5 belum dikirim ke BCA",2)==null,"negative GoPay");
        require(Parser.read("OTP Rp5 udah dikirim ke BCA",2)==null,"otp GoPay");
        require(Parser.read("Transfer masuk Rp5 dari BCA",2).equals("Masuk · Rp5"),"incoming");
        require(Entry.combine(java.util.Arrays.asList(event(1,0,t,"Transfer ke GoPay berhasil Rp5"),event(2,2,t+400,"Transfer masuk Rp5 dari BCA")),month).size()==1,"BCA to GoPay");
        for(int i=0;i<6;i++){
            Entry debit=event(1,2,t,go),deposit=event(2,1,t+1000,receipt),extra=event(3,2,t+2200,"");
            java.util.List<Entry> raw=new java.util.ArrayList<>(java.util.Arrays.asList(debit,deposit,extra));
            if(i==1)extra.edited=true;
            if(i==2)extra.unlinked=true;
            if(i==3)extra.time=t+5000;
            if(i==4)raw.add(event(4,2,t+2400,""));
            if(i==5)raw.add(event(5,2,t+2300,"Pembayaran berhasil Rp100"));
            java.util.List<Entry> result=Entry.combine(raw,month);
            require((debit.extra==3)==(i==0),"legacy notice "+i);
            require(result.size()==(i==0?1:i>=4?3:2),"notice count "+i);
        }
        System.out.println("GoPay, BCA pair, excluded totals, ambiguous, conflict, admin, editing and time checks passed");
    }
    static void autoDana(){
        java.time.YearMonth m=java.time.YearMonth.of(2026,12);
        long t=Entry.start(m)+120000;
        String paid="DANA Rp90.000 telah dibayar ke Toko Contoh dengan CREDIT CARD 💸";
        String diary="Pengeluaran sebesar IDR 90,000.00 di kategori Makanan.";
        for(long offset:new long[]{-60000,-8000,0,8000,60000}){
            Entry r=event(1,3,t,paid),b=event(2,1,t+offset,diary);
            java.util.List<Entry> rows=Entry.combine(offset<0?java.util.Arrays.asList(b,r):java.util.Arrays.asList(r,b),m);
            Entry item=rows.get(0);
            require(rows.size()==1 && item.autoBank==b && item.hasBankCopy && item.type==2 &&
                item.source().equals("Kartu BCA · DANA") && item.title.equals("Pembayaran ke Toko Contoh"),"DANA auto");
            require(r.type==0 && r.peer==Entry.DANA_CARD && r.autoBank==null,"preserve raw receipt");
            Entry.History history=new Entry.History(rows);
            require(history.month.review==0 && history.month.bcaCard==90000 && history.month.out==90000,"count once");
            for(Entry.Scope scope:new Entry.Scope[]{Entry.Scope.BCA,Entry.Scope.DANA,Entry.Scope.BCA_CARD,Entry.Scope.UOB_CARD}){
                Entry.Balance bal=new Entry.Balance(100000,t-61000);bal.apply(scope,item);
                require(bal.current==(scope==Entry.Scope.BCA_CARD?10000:100000),"correct account");
            }
        }
        Entry r=event(1,3,t,paid),b=event(2,1,t+8000,diary);
        require(Entry.combine(java.util.Arrays.asList(r,b,event(3,1,t+15000,diary)),m).size()==3,"two bank candidates");
        require(Entry.combine(java.util.Arrays.asList(r,b,event(3,3,t+65000,paid)),m).size()==3,"bank contested from both sides");
        require(Entry.combine(java.util.Arrays.asList(r,event(3,1,t+60001,diary)),m).size()==2,"outside minute");
        require(Entry.combine(java.util.Arrays.asList(r,event(3,1,t,diary.replace("Makanan","Transfer Rekening"))),m).size()==2,"no transfer");
        require(Entry.combine(java.util.Arrays.asList(r,event(3,1,t,diary.replace("90,000","91,000"))),m).size()==2,"different amount");
        require(Entry.combine(java.util.Arrays.asList(r,b,event(4,Card.UOB,t+9000,"Kartu kredit UOB telah digunakan sebesar Rp90.000")),m).size()==3,"other card evidence");
        r.unlinked=true;
        require(Entry.combine(java.util.Arrays.asList(r,b),m).size()==2,"split survives");
        r.unlinked=false;r.edited=true;
        require(Entry.combine(java.util.Arrays.asList(r,b),m).size()==2,"keep edits");
        Entry plain=event(6,3,t,"Pembayaran ke Toko Contoh Rp90.000");
        require(Entry.combine(java.util.Arrays.asList(plain,b),m).size()==2,"no explicit credit card");
        Entry paired=Entry.combine(java.util.Arrays.asList(event(7,3,t,paid),b,event(8,0,t+8500,diary)),m).get(0);
        require(paired.autoBank!=null && paired.autoBank.partner==8,"two BCA apps count as one");
        long midnight=Entry.start(m.plusMonths(1));
        require(Entry.combine(java.util.Arrays.asList(event(1,3,midnight-100,paid),event(2,1,midnight,diary)),m.plusMonths(1)).isEmpty(),"no double count across months");
        System.out.println("DANA auto: unique in both directions, timing, totals, limits, competing cards and split passed");
    }
    static void autoDanaUob(){
        java.time.YearMonth m=java.time.YearMonth.of(2026,12);
        long t=Entry.start(m)+120000;
        String paid="DANA Rp90.000 telah dibayar ke Toko Contoh dengan CREDIT CARD";
        String bank="Kartu kredit UOB telah digunakan sebesar Rp90.000";
        String mail="UOB Credit Card Transaction Alert Your credit card was used for IDR 90,000.00";
        Entry r=event(1,3,t,paid);
        for(long dt:new long[]{-60000,0,60000}){
            Entry b=event(2,Card.UOB,t+dt,bank);
            java.util.List<Entry> rows=Entry.combine(dt<0?java.util.Arrays.asList(b,r):java.util.Arrays.asList(r,b),m);
            Entry item=rows.get(0);
            require(rows.size()==1 && item.autoBank==b && item.source().equals("Kartu UOB · DANA"),"UOB auto");
            Entry.History h=new Entry.History(rows);
            require(h.month.review==0 && h.month.out==90000 && h.month.uobCard==90000 && h.month.bcaCard==0,"UOB total");
            for(Entry.Scope scope:new Entry.Scope[]{Entry.Scope.UOB,Entry.Scope.BCA,Entry.Scope.DANA,Entry.Scope.BCA_CARD,Entry.Scope.UOB_CARD}){
                Entry.Balance bal=new Entry.Balance(100000,t-61000);bal.apply(scope,item);
                require(bal.current==(scope==Entry.Scope.UOB_CARD?10000:100000),"UOB balance");
            }
        }
        Entry b=event(2,Card.UOB,t+8000,bank),email=event(3,Card.UOB_MAIL,t+10000,mail);
        require(Entry.combine(java.util.Arrays.asList(r,email),m).get(0).autoBank==email,"mail only");
        require(Entry.combine(java.util.Arrays.asList(r,b,email),m).size()==1 && b.cardCopy==3,"UOB twins");
        require(Entry.combine(java.util.Arrays.asList(r,b,event(4,Card.UOB,t+12000,bank)),m).size()==3,"two UOB charges");
        require(Entry.combine(java.util.Arrays.asList(r,b,event(4,3,t+65000,paid)),m).size()==3,"two receipts");
        require(Entry.combine(java.util.Arrays.asList(r,event(4,Card.UOB,t+60001,bank)),m).size()==2,"late UOB");
        require(Entry.combine(java.util.Arrays.asList(r,Entry.notification(t,Card.UOB,5,"UOB","Transfer masuk Rp90.000 berhasil","")),m).size()==2,"UOB deposit");
        Entry g=Card.grab(t+1000,"Your Mastercard 0123 has been charged RP 90.000,00 for booking A-TEST123456.","0123","","");g.id=6;
        require(Entry.combine(java.util.Arrays.asList(r,g,b),m).size()==2 && b.grabCopy==6,"Grab keeps charge");
        email.pinnedUob=true;
        require(Entry.combine(java.util.Arrays.asList(event(7,Card.UOB,t,bank),email),m).isEmpty(),"late native twin");
        System.out.println("DANA UOB auto, duplicates, ambiguity, limits and Grab passed");
    }
    static void danaReminders(){
        long t=Entry.start(java.time.YearMonth.of(2026,12))+1000;
        String pending="Pembayaran ke Toko Contoh Selesaikan sebelum waktu habis";
        for(String message:new String[]{pending,"Selesaikan pembayaran","Bayar sebelum pukul 19","Menunggu pembayaran","Pending"}){
            require(Entry.notification(t,3,1,message,"Rp90.000","")==null,"ignore DANA reminder");
            require(Entry.notification(t,3,1,"DANA","Pembayaran Rp90.000",message)==null,"ignore compact reminder");
        }
        Entry legacy=new Entry(); legacy.time=t;legacy.app=3;legacy.title=pending;legacy.value=90000;
        Entry unknown=new Entry();unknown.time=t;unknown.app=3;unknown.title="Pembayaran ke Toko Contoh";unknown.value=90000;
        java.util.List<Entry> items=java.util.Arrays.asList(legacy,unknown);
        require(new Entry.History(items).month.review==1,"keep normal review only");
        String paid="Rp90.000 telah dibayar ke Toko Contoh dengan CREDIT CARD 💸";
        Entry receipt=Entry.notification(t,3,4,"DANA",paid,paid);receipt.id=11;
        require(receipt.canChooseCard() && receipt.peer==Entry.DANA_CARD && receipt.type==0 &&
            receipt.title.equals("Pembayaran ke Toko Contoh") && receipt.value==90000,"DANA confirmed credit receipt");
        require(Entry.notification(t,3,4,"DANA",paid.replace("telah","belum"),"")==null,"DANA unpaid");
        Entry bank=event(12,1,t+8000,"Pengeluaran sebesar IDR 90,000.00 di kategori Makanan.");
        Entry other=event(13,0,t+12000,"Pengeluaran sebesar IDR 90,000.00 di kategori Belanja.");
        require(Entry.bankCopy(java.util.Arrays.asList(receipt,bank,legacy),receipt)==bank,"unique diary");
        require(Entry.bankCopy(java.util.Arrays.asList(receipt,bank,other),receipt)==null,"ambiguous diary");
        bank.edited=true;
        require(Entry.bankCopy(java.util.Arrays.asList(receipt,bank),receipt)==null,"edited diary");
        bank.edited=false;bank.time=t+60001;
        require(Entry.bankCopy(java.util.Arrays.asList(receipt,bank),receipt)==null,"late diary");
        for(int issuer:new int[]{Card.BCA_MANUAL,Card.UOB_MANUAL}){
            receipt.type=2;receipt.peer=issuer;receipt.edited=true;
            Entry.Scope card=issuer==Card.BCA_MANUAL?Entry.Scope.BCA_CARD:Entry.Scope.UOB_CARD;
            Entry.Balance limit=new Entry.Balance(100000,t-1);
            limit.apply(card,receipt);
            Entry.Totals daily=new Entry.History(java.util.Arrays.asList(receipt),Entry.Scope.ALL,receipt.day()).month;
            require(limit.current==10000 && daily.out==90000 && daily.bcaCard+daily.uobCard==90000 &&
                !Entry.Scope.DANA.includes(receipt) && !Entry.Scope.BCA.includes(receipt) &&
                (daily.bcaCard==90000)==(issuer==Card.BCA_MANUAL),"card only");
        }
        System.out.println("DANA pending, credit payment, diary ambiguity and card scopes passed");
        legacy.edited=true;
        require(new Entry.History(items).month.review==2,"preserve edits");
    }
    static void dana(){
        java.time.YearMonth month=java.time.YearMonth.of(2026,12);
        long t=Entry.start(month)+120000;
        String sent="DANA Rp10.000 telah dikirim ke NAMA CONTOH - ****0000\u00a0💸";
        String received="Pemasukan sebesar IDR 10,000.00 dari **PAY **BIT ***ABC di kategori Transfer Rekening.";
        require(Parser.danaProtection("DANA Protection","Kirim Uang. Cek Sekarang!"),"informational");
        require(!Parser.danaProtection("DANA Protection","Rp10.000 telah dikirim"),"keep amount");
        require(Parser.read(sent,3).equals("Keluar · Rp10.000"),"rupiah");
        require(Parser.read(sent.replace("telah","belum"),3)==null,"not yet");
        require(Parser.read("OTP "+sent,3)==null,"otp");
        for(int i=0;i<8;i++){
            Entry a=event(1,0,t,"BCA mobile Financial Diary: "+received);
            Entry b=event(2,1,t+230,"Catatan Finansial "+received);
            Entry d=event(3,3,t+72,sent);
            require(d.title.equals("Transfer") && d.type==2 && a.peer==Entry.MASKED_DANA && a.diary,"sanitized");
            if(i==1)d.time=t+3001;
            if(i==2)d.value=9999;
            if(i==3)a.peer=b.peer=-1;
            if(i==4)d.peer=4;
            if(i==5)d.edited=true;
            if(i==6)d.app=2;
            java.util.List<Entry> rows=new java.util.ArrayList<>(java.util.Arrays.asList(a,b,d));
            if(i==7)rows.add(event(4,3,t+300,sent));
            rows.sort(java.util.Comparator.comparingLong(e->e.time));
            java.util.List<Entry> finalRows=Entry.combine(rows,month);
            require(finalRows.size()==(i==0?1:i==7?3:2),"pairing "+i);
            if(i==0){
                Entry.Totals totals=new Entry.Totals();
                totals.add(finalRows.get(0));
                require(totals.in==0 && totals.out==0 && totals.review==0 && a.title.equals("DANA → BCA"),"net");
            }
        }
        System.out.println("DANA anonymous receipt, Protection, matching, negative cases passed");
    }
    static void flip(){
        java.time.YearMonth month=java.time.YearMonth.of(2026,12);
        long t=Entry.start(month)+100000;
        String sale="Pemasukan sebesar IDR 100,000.00 dari GoPay di kategori Transfer Rekening.";
        String bank="Pengeluaran sebesar IDR 100,000.00 di kategori Transfer Rekening.";
        String receipt="Transfer Rp100.000 ke blu berhasil";
        require(Parser.index("id.flip")==Flip.APP && Parser.index("com.gojek.gopaymerchant")==-1,"packages");
        require(Parser.read("Transfer berhasil OTP Rp100000",5)==null,"Flip OTP");
        for(String x:new String[]{"pending","gagal","refund","promo","menunggu","sedang diproses","belum berhasil"})
            require(Parser.read(x+" "+receipt,5)==null,"ignored "+x);
        for(int i=0;i<8;i++){
            Entry incoming=event(1,0,t,sale),a=event(2,0,t+30000,bank),b=event(3,1,t+30500,bank);
            Entry r=event(4,5,t+80000,receipt);
            java.util.List<Entry> rows=new java.util.ArrayList<>(java.util.Arrays.asList(incoming,a,b,r));
            if(i==1)a.value=b.value=100123;
            if(i==2)r.time=t+400000;
            if(i==3)r.unlinked=true;
            if(i==4)rows.add(event(5,5,t+90000,receipt));
            if(i==5)rows.add(event(6,0,t+90000,bank));
            if(i==6)rows.add(event(7,0,t+90000,"Pengeluaran sebesar IDR 1,000.00 di kategori Biaya Admin."));
            if(i==7)rows.add(event(8,0,t+90000,"Pemasukan sebesar IDR 100,000.00 dari Flip di kategori Transfer Rekening."));
            java.util.List<Entry> merged=Entry.combine(rows,month);
            Entry.Totals total=new Entry.Totals();for(Entry e:merged)total.add(e);
            require(total.in==(i==7?200000:100000) && total.out==(i==1?100123:i==5?200000:i==6?101000:100000),"personal totals "+i);
            require(a.viaFlip==(i==0||i>=6),"via Flip "+i);
            if(i==0)require(merged.size()==2 && a.title.contains("blu") && total.review==0,"BCA via Flip");
        }
        for(int app:new int[]{2,3}){
            Entry out=event(1,app,t,"Rp100.000 telah dikirim ke BCA Digital NAMA");
            require(out.type==2 && out.peer==Flip.BLU && out.title.equals("Transfer ke blu"),"external blu "+app);
            require(Entry.combine(java.util.Arrays.asList(out,event(2,0,t+300,sale)),month).size()==2,"not BCA "+app);
            Entry va=event(3,0,t,"Pengeluaran sebesar IDR 100,000.00 di kategori Virtual Account.");
            Entry top=event(4,app,t+200,"Top up Rp100.000 berhasil dari BCA");
            require(Entry.combine(java.util.Arrays.asList(va,top),month).size()==1 && va.type==3,"top up "+app);
        }
        Entry self=event(2,0,t,bank);
        Entry proof=event(3,5,t+25000,"Transfer Rp100.000 ke GoPay berhasil");
        Entry deposit=event(4,2,t+26000,"Transfer masuk Rp100.000 dari Flip berhasil");
        require(Entry.combine(java.util.Arrays.asList(self,proof,deposit),month).size()==1 && self.type==3,"own account");
        require(Entry.Scope.GOPAY.includes(self) && Entry.Scope.BCA.includes(self) && self.transferTo==2,"Flip scopes");
        Entry only=event(1,5,t,receipt);
        require(only.type==0 && only.value==100000,"unmatched receipt");
        System.out.println("Flip sale, own account, blu, fee, delayed, ambiguous, duplicate and negative checks passed");
    }
    static void cards(){
        java.time.YearMonth month=java.time.YearMonth.of(2026,12);
        long t=Entry.start(month)+10000;
        String purchase="Terima kasih telah bertransaksi dengan Kartu Kredit BCA sebesar Rp125.000 di Toko";
        String preview="kartukreditbca Credit Card Transaction Notification "+purchase;
        String bill="Pengeluaran sebesar IDR 125,000.00 di kategori Pembayaran Kartu Kredit.";
        require(Card.gmail(preview) && !Card.gmail("Credit Card Transaction Notification") && !Card.gmail("Kartu Kredit BCA promo"),"gmail gate");
        require(Parser.index("com.google.android.gm")==-1,"Gmail not a default source");
        for(String bad:new String[]{"OTP","promo","belum berhasil","ditolak","CVV","refund","tagihan minimum","jatuh tempo","pending"})
            require(Parser.read(bad+" "+preview,6)==null,"cc "+bad);
        Entry native1=event(1,0,t,purchase),native2=event(2,1,t+1000,purchase),mail=event(3,6,t+2000,preview);
        Entry payment=event(4,0,t+90000,bill),payment2=event(5,1,t+90200,bill);
        require(mail.type==2 && mail.value==125000 && payment.type==5,"card parsed");
        java.util.List<Entry> rows=Entry.combine(java.util.Arrays.asList(native1,native2,mail,payment,payment2),month);
        Entry.Totals totals=new Entry.Totals();
        for(Entry e:rows)totals.add(e);
        Entry.Balance bankBalance=new Entry.Balance(500000,t-1),bcaLimit=new Entry.Balance(2000000,t-1);
        for(Entry row:rows){
            bankBalance.apply(Entry.Scope.BCA,row);
            bcaLimit.apply(Entry.Scope.BCA_CARD,row);
        }
        require(bankBalance.current==375000 && bcaLimit.current==1875000,"one card spend and one bank repayment");
        require(rows.size()==2 && totals.in==0 && totals.out==125000 && mail.title.equals(Card.PURCHASE) && native1.cardCopy==3,"card one spend");
        require(Entry.combine(java.util.Arrays.asList(event(1,0,t,purchase),event(2,0,t+3000,purchase),event(3,6,t+8000,preview)),month).size()==3,"ambiguous card");
        System.out.println("Card purchase, opt-in gate, duplicates, repayment, negative cases passed");
    }
    static void uob(){
        java.time.YearMonth m=java.time.YearMonth.of(2026,12);
        long t=Entry.start(m)+300000;
        String u="UOB Indonesia Kartu Kredit UOB Anda telah digunakan sebesar Rp125.000";
        String mail="UOB Credit Card Transaction Alert Your credit card was used for IDR 125,000.00";
        String b="Terima kasih telah bertransaksi dengan Kartu Kredit BCA sebesar Rp125.000";
        String bmail="kartukreditbca Credit Card Transaction Notification "+b;
        require(Parser.index("com.uob.id.digitalbank")==Card.UOB,"UOB package");
        require(Card.preview(mail,false,true)==Card.UOB_MAIL && Card.preview(mail,true,false)==-1,"UOB opt-in");
        require(Card.preview(bmail,false,true)==-1 && Card.preview(bmail,true,true)==Card.APP,"BCA opt-in");
        require(Card.preview(mail+" kartu kredit BCA",true,true)==-1,"mixed sender");
        require(Card.preview("UOB Transfer berhasil Rp125.000",true,true)==-1,"ordinary mail");
        require(Parser.read("UOB Transfer masuk Rp125000 berhasil",7)==null,"UOB account excluded");
        for(String bad:new String[]{"OTP","CVV","refund","tidak disetujui","not approved","declined","statement","promo","kartu debit","USD 90"})
            require(Parser.read(bad+" "+mail,8)==null,"ignored "+bad);
        Entry bank=event(1,7,t,u),copy=event(2,8,t+4000,mail);
        Entry bca=event(3,0,t+5000,b),bm=event(4,6,t+6000,bmail);
        Entry bill=event(5,7,t+7000,"Pembayaran kartu kredit UOB sebesar Rp125.000 berhasil");
        java.util.List<Entry> rows=Entry.combine(java.util.Arrays.asList(bank,copy,bca,bm,bill),m);
        Entry.Totals total=new Entry.Totals(); for(Entry e:rows)total.add(e);
        require(rows.size()==3 && total.out==250000 && total.uobCard==125000 && total.bcaCard==125000 && bill.type==5,"two issuers");
        require(new Entry.History(rows,Entry.Scope.BCA).days.isEmpty(),"no cards in BCA");
        require(new Entry.History(rows,Entry.Scope.CARDS).month.out==250000,"combined cards");
        require(new Entry.History(rows,Entry.Scope.BCA_CARD).month.out==125000,"BCA card");
        require(new Entry.History(rows,Entry.Scope.UOB_CARD).month.out==125000,"UOB card");
        Entry.Balance bcaLimit=new Entry.Balance(2000000,t-1),uobLimit=new Entry.Balance(3000000,t-1);
        for(Entry row:rows){
            bcaLimit.apply(Entry.Scope.BCA_CARD,row);
            uobLimit.apply(Entry.Scope.UOB_CARD,row);
        }
        require(bcaLimit.current==1875000 && uobLimit.current==2875000,"issuer limits after paired mail");
        require(bank.cardCopy==2 && bca.cardCopy==4,"pair by bank");
        require(Entry.combine(java.util.Arrays.asList(event(6,7,t,u),event(7,6,t+500,bmail)),m).size()==2,"bank mismatch");
        require(Entry.combine(java.util.Arrays.asList(event(6,7,t,u),event(7,8,t+60001,mail)),m).size()==2,"late email");
        Entry manual=new Entry();manual.app=Card.UOB_MANUAL;manual.value=10000;manual.type=2;total.add(manual);
        manual.time=t+9500;
        bcaLimit.apply(Entry.Scope.BCA_CARD,manual);uobLimit.apply(Entry.Scope.UOB_CARD,manual);
        require(bcaLimit.current==1875000 && uobLimit.current==2865000,"manual UOB only");
        require(total.uobCard==135000 && total.out==260000,"manual issuer");
        System.out.println("UOB app, preview opt-in, cross-bank duplicates, manual totals and payment passed");
    }
    static void history(){
        java.time.YearMonth m=java.time.YearMonth.of(2026,12);
        long first=Entry.start(m),midnight=m.atDay(2).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        Entry before=event(1,0,midnight-1,mobile),after=event(2,1,midnight,my.replace("Pengeluaran","Pemasukan"));
        Entry move=event(3,2,midnight+2000,"Top up Rp500 berhasil");
        Entry check=event(4,3,first,"Transfer Rp500");
        Entry unknown=event(5,3,first,"Cek sekarang");
        java.util.List<Entry> entries=java.util.Arrays.asList(unknown,check);
        Entry.History filtered=new Entry.History(entries,Entry.Scope.DANA,m.atDay(1));
        require(filtered.month.review==1 && filtered.days.firstEntry().getValue().items.get(0)==check,"keep monetary review only");
        require(new Entry.History(java.util.Arrays.asList(unknown)).days.isEmpty(),"hide legacy empty day");
        unknown.edited=true;
        require(new Entry.History(entries).month.review==2,"preserve edited");
        unknown.edited=false;unknown.note="Manual";
        require(new Entry.History(entries).month.review==2,"preserve memo");
        Entry.History h=new Entry.History(java.util.Arrays.asList(move,after,before,check));
        Entry.History bank=new Entry.History(java.util.Arrays.asList(move,after,before,check),Entry.Scope.BCA);
        require(bank.days.size()==2 && bank.month.in==1 && bank.month.out==1 && bank.month.review==0,"BCA sources");
        require(bank.days.lastEntry().getValue().items.size()==1 && bank.days.lastEntry().getValue().total.out==1,"day filtered");
        require(new Entry.History(java.util.Arrays.asList(move,after,before,check),Entry.Scope.DANA).month.review==1,"DANA review");
        Entry.Period period=new Entry.Period(m.atEndOfMonth());
        require(period.daily && period.focus.equals(m.atEndOfMonth()),"open on today in daily view");
        period.update(period.today);
        require(period.daily && period.focus.equals(period.today),"refresh stays daily");
        require(period.stripStart().equals(m.atDay(27)),"end strip");
        period.update(m.plusMonths(1).atDay(1));
        require(period.focus.equals(m.plusMonths(1).atDay(1)) && period.stripStart().equals(period.focus),"new year");
        period.select(period.focus.minusDays(1));
        period.update(m.plusMonths(1).atDay(2));
        require(period.focus.equals(m.atEndOfMonth()),"historical day stays");
        period.select(period.today.plusDays(1));
        require(period.focus.equals(period.today),"no future");
        period.daily=false;
        period.update(java.time.LocalDate.of(2028,2,29));
        require(period.stripStart().getDayOfMonth()==25,"leap year");
        period.update(java.time.LocalDate.of(2028,3,1));
        require(period.month().getMonthValue()==3,"monthly advance");
        Entry.History one=new Entry.History(java.util.Arrays.asList(move,after,before,check),Entry.Scope.BCA,m.atDay(2));
        require(one.days.size()==1 && one.month.in==1 && one.month.out==0 && one.days.firstEntry().getValue().items.size()==1,"day plus account");
        require(new Entry.History(java.util.Arrays.asList(move,after,before,check),Entry.Scope.ALL,m.atDay(3)).days.isEmpty(),"empty day");
        require(h.days.size()==2 && h.days.firstKey().equals(m.atDay(2)),"newest day");
        require(h.month.in==1 && h.month.out==1 && h.month.review==1,"monthly totals");
        require(h.days.firstEntry().getValue().total.in==1 && h.days.firstEntry().getValue().total.out==0,"new day");
        require(h.days.lastEntry().getValue().total.out==1 && h.days.lastEntry().getValue().total.review==1,"yesterday");
        java.util.Set<java.time.LocalDate> open=new java.util.HashSet<>();
        require(h.rows(open).size()==2,"all closed");
        open.add(m.atDay(2));
        require(h.rows(open).size()==4 && h.rows(open).get(1)==move && h.rows(open).get(2)==after,"latest only");
        open.add(m.atDay(1));
        require(h.rows(open).size()==6 && h.month.in==1 && h.month.out==1,"all expanded");
        require(new Entry.History(java.util.Collections.emptyList()).rows(open).isEmpty(),"empty month");
        System.out.println("Daily history, midnight, ordering, expand/collapse and totals passed");
    }
    static void balances(){
        long t=Entry.start(java.time.YearMonth.of(2027,1));
        require(Parser.index("ovo.id")==Parser.OVO && Parser.peer("ke OVO")==Parser.OVO,"OVO source");
        Entry.Balance bank=new Entry.Balance(500000,t-5000),ovo=new Entry.Balance(0,t-5000);
        Entry old=event(1,0,t-5000,mobile.replace("1.00","2.00"));
        Entry b=event(2,0,t-4000,mobile),copy=event(3,1,t-3000,my);
        Entry debit=event(4,0,t-2000,"Pengeluaran sebesar IDR 100,000.00 di kategori Virtual Account.");
        Entry deposit=event(5,Parser.OVO,t+100,"Top up OVO Cash Rp100.000 berhasil dari BCA");
        Entry pay=event(6,Parser.OVO,t+3000,"Pembayaran QRIS Rp25.000 berhasil di Toko");
        Entry income=event(7,Parser.OVO,t+5000,"Anda menerima OVO Cash Rp10.000 dari teman");
        Entry pending=event(8,Parser.OVO,t+7000,"Transfer Rp500");
        Entry card=new Entry();card.time=t+8000;card.app=0;card.title=Card.PURCHASE;card.type=2;card.value=150000;
        java.util.List<Entry> rows=Entry.combine(java.util.Arrays.asList(old,b,copy,debit,deposit,pay,income,pending,card),t-5000,Long.MAX_VALUE);
        require(debit.transferTo==Parser.OVO && b.partner==3,"OVO transfer and bank pairing");
        for(Entry e:rows){bank.apply(Entry.Scope.BCA,e);ovo.apply(Entry.Scope.OVO,e);}
        require(bank.current==399999 && ovo.current==85000,"combined cash across months");
        Entry.Balance reset=new Entry.Balance(1000,t+4000);
        for(Entry e:rows)reset.apply(Entry.Scope.OVO,e);
        require(reset.current==11000,"rebase once");
        for(Entry.Scope a:Entry.CASH){
            Entry.Balance bal=new Entry.Balance(0,t);
            bal.apply(a,event(9,a.account,t+10,"Pembayaran QRIS Rp500 berhasil"));
            require(bal.current==-500,"cash account "+a.label);
        }
        require(Entry.notification(t,Parser.OVO,1,"OVO","Promo bayar Rp100","")==null,"OVO promo");
        require(Entry.notification(t,Parser.OVO,1,"OVO","Pembayaran OVO Points Rp100 berhasil","")==null,"OVO points");
        java.util.Set<Integer> keys=new java.util.HashSet<>();
        for(Entry.Scope account:Entry.Scope.values())if(account.balanceKey()>=0)require(keys.add(account.balanceKey()),"distinct balance keys");
        require(keys.size()==8,"six cash and two card balances");
        Entry cc=event(11,1,t,"Terima kasih telah bertransaksi dengan Kartu Kredit BCA sebesar Rp125.000");
        Entry cash=event(12,0,t+5,"Pembayaran QRIS Rp125.000 berhasil di Toko");
        require(Entry.combine(java.util.Arrays.asList(cc,cash),t,Long.MAX_VALUE).size()==2,"same amount card and deposit");
        for(Entry.Scope account:Entry.Scope.values()){
            if(account.balanceKey()<0)continue;
            Entry.Balance value=new Entry.Balance(500000,t-1);
            value.apply(account,cc);
            require(value.current==(account==Entry.Scope.BCA_CARD?375000:500000),"credit isolation "+account.label);
            value.apply(account,cash);
            require(value.current==(account==Entry.Scope.BCA_CARD || account==Entry.Scope.BCA?375000:500000),"cash isolation "+account.label);
        }
        Entry.Balance limit=new Entry.Balance(100000,t);
        limit.apply(Entry.Scope.BCA_CARD,cc);
        cc.time=t+10;cc.type=4;limit.apply(Entry.Scope.BCA_CARD,cc);
        require(limit.current==100000,"prior and ignored purchases");
        System.out.println("Distinct BCA and UOB card limits, independent cash balances passed");
        System.out.println("Balances, OVO, transfer, credit exclusion, reset and time boundaries passed");
    }
    static void repayments(){
        java.time.YearMonth m=java.time.YearMonth.of(2026,12);
        long t=Entry.start(m)+200000;
        String base="Pengeluaran sebesar IDR 125,000.00 di kategori Pembayaran Kartu Kredit";
        for(String name:new String[]{"BCA","UOB",""}){
            Entry a=event(1,0,t,"BCA mobile Financial Diary: "+base+(name.isEmpty()?"":" "+name)+".");
            Entry b=event(2,1,t+20,"Catatan Finansial "+base+".");
            Entry other=event(3,7,t+50,"Pembayaran kartu kredit UOB sebesar Rp125.000 berhasil");
            java.util.List<Entry> rows=Entry.combine(java.util.Arrays.asList(a,b,other),m);
            require(rows.size()==2 && a.repayment(),"one BCA debit "+name);
            Entry.History h=new Entry.History(rows);
            require(h.month.in==0 && h.month.out==0,"no payment spending");
            for(Entry.Scope scope:Entry.Scope.values()){
                if(scope.balanceKey()<0)continue;
                Entry.Balance bal=new Entry.Balance(500000,t-1);
                for(Entry e:rows)bal.apply(scope,e);
                boolean target=name.equals("BCA") && scope==Entry.Scope.BCA_CARD || name.equals("UOB") && scope==Entry.Scope.UOB_CARD;
                require(bal.current==(scope==Entry.Scope.BCA?375000:target?625000:500000),"payment "+name+" "+scope.label);
            }
        }
        Entry receipt=event(4,0,t,"Pembayaran kartu kredit BCA Rp125.000 berhasil diterima");
        require(!receipt.repayment(),"issuer receipt alone");
        Entry paid=event(5,1,t,"myBCA Pembayaran tagihan kartu kredit UOB Rp125.000 berhasil dari rekening BCA");
        require(paid.repayment() && paid.peer==Card.UOB_MANUAL,"explicit card");
        require(!paid.matches(event(6,0,t,"Pembayaran CC BCA Rp125.000 berhasil")),"distinct destinations");
        require(Entry.notification(t,0,1,"BCA","Pembayaran kartu kredit UOB gagal Rp125.000","")==null,"failed bill");
        require(Card.issuer("BCA mobile Pembayaran kartu kredit")==-1,"do not infer BCA");
        Entry debit=Entry.notification(t,Card.UOB,2,"UOB","Transfer masuk Rp100.000 berhasil","");
        require(debit.app==Parser.UOB_BANK && debit.type==1 && Entry.Scope.UOB.includes(debit) && !Entry.Scope.UOB_CARD.includes(debit),"UOB deposit");
        Entry purchase=Entry.notification(t,Card.UOB,3,"UOB","Kartu kredit UOB telah digunakan sebesar Rp100.000","");
        require(Entry.Scope.UOB_CARD.includes(purchase) && !Entry.Scope.UOB.includes(purchase),"UOB card");
        Entry custom=new Entry();custom.app=Parser.CUSTOM;custom.customName="Tabungan";custom.type=2;custom.time=t;custom.value=200;
        Entry.Scope mine=new Entry.Scope("Tabungan",Parser.CUSTOM);
        Entry.Balance cash=new Entry.Balance(1000,t-1);
        cash.apply(mine,custom);cash.apply(mine,purchase);cash.apply(mine,debit);
        require(cash.current==800 && custom.source().equals("Tabungan") && !Entry.Scope.BCA.includes(custom),"custom account");
        System.out.println("CC repayments, UOB deposit and custom scopes passed");
    }
    static void grab(){
        java.time.YearMonth month=java.time.YearMonth.of(2026,12);
        long t=Entry.start(month)+100000;
        String text="Your Mastercard 0123 has been charged RP 49.000,00 for booking A-TEST123456.";
        require(Parser.index("com.grabtaxi.passenger")==Card.GRAB && Parser.index("com.grab.merchant")==-1,"Grab passenger only");
        require(Card.grab(t,text,"","","")==null && Card.grab(t,text,"1234","","")==null && Card.grab(t,text,null,"","")==null,"unpaired");
        for(String invalid:new String[]{"Rp49000.00 ditahan buat sekarang",text.replace("charged","refunded"),text.replace("49.000,00","0"),text.replace(",00",",50"),text.replace("RP","USD"),text+" OTP 1234",text.replace("0123","123456780123"),"Promo "+text})
            require(Card.grab(t,invalid,"0123","","")==null,"reject non-final or ambiguous charge");
        Entry g=Card.grab(t,text,"0123","","");g.id=1;
        require(g.value==49000 && g.type==2 && g.key==Card.grab(t+1,text,"0123","","").key && g.key!=Card.grab(t,text.replace("123456","654321"),"0123","","").key,"Grab receipt");
        require(Entry.Scope.UOB_CARD.includes(g) && !Entry.Scope.UOB.includes(g) && !Entry.Scope.BCA_CARD.includes(g),"Grab UOB scope");
        Entry.Balance limit=new Entry.Balance(100000,t-1);limit.apply(Entry.Scope.UOB_CARD,g);
        require(limit.current==51000,"Grab credit limit");
        String bank="Kartu kredit UOB telah digunakan sebesar Rp49.000";
        Entry a=event(2,Card.UOB,t+1000,bank),b=event(3,Card.UOB_MAIL,t+2000,bank);
        java.util.List<Entry> result=Entry.combine(java.util.Arrays.asList(g,a,b),month);
        require(result.size()==1 && a.grabCopy==1 && a.cardCopy==3 && new Entry.History(result).month.uobCard==49000,"Grab bank mail counted once");
        require(Entry.combine(java.util.Arrays.asList(g,event(4,Card.UOB_MAIL,t+60000,bank)),month).size()==1,"Grab and mail");
        require(Entry.combine(java.util.Arrays.asList(g,event(5,Card.UOB,t+60001,bank)),month).size()==2,"outside window");
        require(Entry.combine(java.util.Arrays.asList(g,event(6,Card.UOB,t,bank),event(7,Card.UOB,t,bank)),month).size()==3,"ambiguous");
        require(Card.grab(t,text,"0123","0123","Mastercard")==null,"reject shared suffix");
        require(Card.grab(t,text,"9876","0123","Visa")==null,"wrong network");
        require(Card.grab(t,text.replace("Mastercard","Visa"),"0123","","")==null,"preserve UOB scope");
        String charge="Terima kasih telah bertransaksi dengan Kartu Kredit BCA sebesar Rp49.000";
        for(String network:Card.NETWORKS){
            Entry bc=Card.grab(t,text.replace("Mastercard",network),"9876","0123",network);bc.id=10;
            require(bc.app==Card.GRAB_BCA && bc.value==49000 && Entry.Scope.BCA_CARD.includes(bc) &&
                !Entry.Scope.UOB_CARD.includes(bc) && !Entry.Scope.BCA.includes(bc),"Grab BCA scope");
            Entry.Balance bLimit=new Entry.Balance(80000,t-1),uLimit=new Entry.Balance(50000,t-1);
            bLimit.apply(Entry.Scope.BCA_CARD,bc);uLimit.apply(Entry.Scope.UOB_CARD,bc);
            require(bLimit.current==31000 && uLimit.current==50000,"BCA limit only");
            Entry nativeB=event(11,0,t+1000,charge),mailB=event(12,Card.APP,t+2000,charge);
            java.util.List<Entry> merged=Entry.combine(java.util.Arrays.asList(bc,nativeB,mailB,event(13,Card.UOB,t+3000,bank)),month);
            require(merged.size()==2 && nativeB.grabCopy==10 && nativeB.cardCopy==12 &&
                nativeB.source().equals("Kartu BCA · Grab") && new Entry.History(merged).month.bcaCard==49000,"BCA triple and separate UOB");
            require(Entry.combine(java.util.Arrays.asList(event(14,Card.APP,t-2000,charge),bc),month).size()==1,"BCA mail first");
        }
        g.unlinked=true;
        require(Entry.combine(java.util.Arrays.asList(g,event(8,Card.UOB,t,bank)),month).size()==2,"manual split");
        System.out.println("Grab final receipt, holds, pairing, limits and UOB deduplication passed");
    }
    static void danaExamples(){
        int dana=Parser.index("id.dana");
        require(dana==3,"DANA package mapping");
        require("Keluar · Rp12.345".equals(Parser.read("Pembayaran berhasil Rp12.345",dana)),"DANA payment");
        require(Parser.read("Selesaikan pembayaran Rp12.345",dana)==null,"DANA reminder");
        require("".equals(Parser.read("Pembayaran berhasil Rp12.345 saldo Rp67.890",dana)),"DANA ambiguous amount");
    }

    public static void main(String[] args){
        danaExamples();
        grab();
        repayments();
        balances();
        bca();
        transfers();
        autoDana();
        autoDanaUob();
        danaReminders();
        dana();
        flip();
        cards();
        uob();
        history();
        for(int app=0;app<=8;app++){
            for(String msg:new String[]{"Cek sekarang","Pembayaran berhasil","Promo bayar Rp500","Yuk bayar QRIS Rp500","Pembayaran Rp0 berhasil","Transfer Rp5 dan Rp10","Saldo Rp500"}){
                require(Entry.notification(1,app,0,"",msg,msg)==null,"skip "+app+" "+msg);
            }
        }
        String pay="Pembayaran QRIS Rp25.000 berhasil di Kopi Kita";
        Entry fallback=Entry.notification(1,3,0,"DANA","Lihat rincian",pay);
        require(fallback!=null && fallback.type==2 && fallback.value==25000,"DANA compact receipt");
        require(Entry.notification(1,3,0,"DANA","Promo bayar Rp25.000",pay)==null,"no promo fallback");
        require(Entry.notification(1,3,0,"DANA","Transfer Rp500","").type==0,"keep ambiguous direction");
        require(Entry.notification(1,1,0,"",my,"").value==1,"small transaction");
        System.out.println("Notification and legacy history filters passed");
        check("Pembayaran QRIS Rp25.000,00 berhasil","Keluar · Rp25.000");
        check("Transfer masuk Rp 1.250.000 berhasil","Masuk · Rp1.250.000");
        check("Top up berhasil IDR 25,000.00","Top up · Rp25.000");
        check("Pembayaran Rp. 7500 sukses","Keluar · Rp7.500");
        check("Transfer Rp10000","Cek status · Rp10.000");
        check("Transaksi berhasil Rp20.000","Cek arah · Rp20.000");
        check("Pembayaran berhasil Rp10.000 saldo Rp500.000","");
        check("Pembayaran berhasil Rp5.23","");
        check("Pembayaran berhasil","");
        check("OTP pembayaran Rp5000",null);
        check("Kode verifikasi transfer masuk Rp3000",null);
        check("Promo bayar Rp1000",null);
        check("Pembayaran gagal Rp5000",null);
        check("Transfer pending Rp5000",null);
        if(Parser.index("com.other")!=-1)throw new AssertionError();
        Entry.Totals totals=new Entry.Totals();
        Entry old=Entry.from(1,0,0,"Keluar · Rp1","");
        if(old.value!=1 || old.type!=2)throw new AssertionError("Migration");
        totals.add(old);
        String sample="Pembayaran QRIS Rp25.000 berhasil di Kopi Kita";
        Entry shop=Entry.from(1,2,3,Parser.read(sample),sample);
        if(!shop.title.equals("QRIS di Kopi Kita"))throw new AssertionError(shop.title);
        totals.add(shop);
        totals.add(Entry.from(1,0,1,"Masuk · Rp30.000",""));
        totals.add(Entry.from(1,0,1,"Top up · Rp15.000",""));
        totals.add(Entry.from(1,0,1,"Cek arah · Rp25.000",""));
        totals.add(Entry.from(1,0,1,"",""));
        if(totals.review!=2 || totals.in-totals.out!=4999)throw new AssertionError("Totals");
        java.time.YearMonth jan=java.time.YearMonth.of(2027,1);
        old.time=Entry.start(jan)-1;
        if(!old.day().equals(jan.atDay(1).minusDays(1)))throw new AssertionError("Month");
        if(Entry.from(1,1,1,"Keluar · Rp1","Transfer ke rekening 123456").title.contains("rekening"))throw new AssertionError("Account");
        System.out.println("Migration, labels, privacy, totals and month boundary passed");
        System.out.println(total+" parser tests and unrelated package check passed");
    }
}

