# Kule Savaşı

**Türkçe** | [English](README.en.md)

Arkadaş gruplarıyla oynanan bir Minecraft modu. Takımlar birbirini görmeden saatlerce kule kurar, sonra ortadaki duvar iner ve savaş başlar. 2-8 takımla, birden çok raunt oynanır.

![İki takımın kulesi ve aralarındaki boş şerit](docs/resimler/tr/genel.jpg)

<sub>Resimler 0.10.2'den, oyunun kendi ekran görüntüleridir; yalnız küçültüldü. Çekim için otomatik bir deneme maçı kuruldu: kuleleri program dizdi, oyunu bir gerçek oyun penceresi oynadı, resimlerdeki öteki oyuncular deneme oyuncusudur.</sub>

- **Yapım:** herkes yaratıcı modda, yalnız kendi alanında. Rakibin alanı bilgisayarınıza hiç gönderilmez.
- **Savaş:** kılıç, yay, TNT, 11 silah, 80 parçalık tuzak sistemi, klonlar, kuşatma topu.
- **Uzun dövüş:** canı biten hemen ölmez. Yere düşer, kaldırılır, esir alınır, kurtarılır.
- **Yeni raunt:** kuleler yerinde kalır, tamir edip yeniden savaşırsınız.

| Gereken | Sürüm |
| --- | --- |
| Minecraft | Java Edition 26.3 |
| NeoForge | 26.3.0.119 |
| Java | 25 (sunucu için) |
| Mod | 0.10.3, sunucuda ve herkeste aynı |

Menü ve yazılar oyununuzun diline göre Türkçe veya İngilizcedir.

## İçindekiler

- [Kurulum](#kurulum)
- [Oyuna başlamak](#oyuna-başlamak)
- [Bir maç nasıl ilerler](#bir-maç-nasıl-ilerler)
- [Arena ve alan kuralları](#arena-ve-alan-kuralları)
- [Üs blokları](#üs-blokları)
- [Can, düşme ve canlanma](#can-düşme-ve-canlanma)
- [Silahlar](#silahlar)
- [Bombalar ve TNT](#bombalar-ve-tnt)
- [Tuzaklar](#tuzaklar)
- [Puan ve savaş atölyesi](#puan-ve-savaş-atölyesi)
- [Haritadaki hedefler](#haritadaki-hedefler)
- [Klon, roller ve ateşkes](#klon-roller-ve-ateşkes)
- [Raunt sonu gösterisi](#raunt-sonu-gösterisi)
- [Resim panosu](#resim-panosu)
- [Oylama, yasaklar ve hile koruması](#oylama-yasaklar-ve-hile-koruması)
- [Yedek, arşiv ve izleyiciler](#yedek-arşiv-ve-izleyiciler)
- [Tuşlar](#tuşlar)
- [Komutlar ve ayarlar](#komutlar-ve-ayarlar)
- [Derleme ve belgeler](#derleme-ve-belgeler)
- [Lisans](#lisans)

## Kurulum

Mod dosyası [Releases](https://github.com/CaYatur/KuleSavasi/releases) sayfasındadır (`KuleSavasi-*.jar`).

### Oyuncular

1. [NeoForge](https://neoforged.net) sitesinden 26.3.0.119 kurucusunu indirip açın, **Install client** seçin.
2. Oyunu bir kez NeoForge profiliyle açıp kapatın.
3. Mod dosyasını `.minecraft/mods` klasörüne koyun.

### Sunucu

1. Java 25 kurun (`java -version` 25 göstermeli).
2. Boş bir klasörde NeoForge kurucusunu açıp **Install server** seçin.
3. `user_jvm_args.txt` dosyasına bellek sınırını yazın, örneğin `-Xmx6G`.
4. `run.bat` dosyasını bir kez çalıştırın. `eula.txt` içindeki sözleşmeyi okuyup kabul ediyorsanız `eula=true` yapın.
5. Mod dosyasını `mods` klasörüne koyup `run.bat` ile açın.
6. Sunucu penceresine `op OyuncuAdi` yazın. Arena kurmak ve maçı yönetmek için yetkili olmak gerekir.
7. Yeni sunucu yalnız beyaz listedekileri alır. Her arkadaş için `whitelist add OyuncuAdi` yazın.

## Oyuna başlamak

Her şey **K** tuşundaki menüden yapılır. Yanlarında aynı işin komutu yazıyor.

1. Herkes takımına girer: `/kule takim katil kirmizi`
2. Yetkili arenayı kurar: `/kule arena kur 2 orta`
3. Yetkili maçı başlatır: `/kule basla`
4. Kulenizi kurun. Savaşta gerekecek her şeyi **sandıklara koyun**, yapımdaki envanteriniz savaşa geçmez.
5. İsterseniz doğma yerinizi (`/kule dogus`) ve başlangıç sandığınızı (`/kule sandik`) durduğunuz yere alın.
6. Herkes **Hazırım** deyince (`/kule hazir`) 10 saniye sayılır, duvar iner, savaş başlar.
7. Bir takım bitince yeni raunt açın (`/kule yeniraunt`) veya maçı kapatın (`/kule kapat`). Kapatınca herkes eski yerine ve eşyasına döner.

Tek başınıza denemek için 3. adımda `/kule basla tek` yazın. Normal başlatılan maçta, yapım sürerken gelen arkadaşlar da takımlarına girebilir.

![Savaş sırasında yetkilinin K menüsü](docs/resimler/tr/menu.jpg)

*Savaş sırasında yetkilinin K menüsü*

## Bir maç nasıl ilerler

| Aşama | Ne olur |
| --- | --- |
| Lobi | Takımlar seçilir, arena kurulur |
| Yapım | Yaratıcı mod, herkes kendi alanında. Rakip görünmez |
| Geri sayım | Bütün takımlar hazır olunca 10 saniye. Vazgeçilebilir |
| Açılış | Orta duvar iner, silahlar dağıtılır |
| Savaş | Son takım kalana kadar sürer |
| Raunt sonu | Gösteri, ödüller ve özet |
| Tamir | Duvar geri gelir, kuleler kaldığı gibidir. Onarın, güçlendirin, yeniden hazır deyin |

| ![Yapım: kendi alanınızda, yaratıcı modda](docs/resimler/tr/yapim.jpg) | ![Açılış: orta duvar iniyor, rakibin kulesi ilk kez görünüyor](docs/resimler/tr/duvar.jpg) |
| --- | --- |
| Yapım: kendi alanınızda, yaratıcı modda | Açılış: orta duvar iniyor, rakibin kulesi ilk kez görünüyor |

Tamirde silahlarınız, eklentileriniz ve sandıktaki savaş eşyanız saklanır, savaş açılınca geri gelir. Raunt başında yalnız eksiğiniz verilir. Raunt sayısı başta sınırsızdır, ayarlardan sınırlanabilir.

## Arena ve alan kuralları

Arena ayrı bir boyutta kurulur, asıl dünyanıza dokunmaz.

| Takım | Yerleşim | Küçük | Orta | Büyük |
| --- | --- | --- | --- | --- |
| 2-4 | Karşılıklı alanlar, ortada şerit | 35 x 51 | 51 x 83 | 83 x 147 |
| 5-6 | Altı kare bölme | 32 x 32 | 48 x 48 | 64 x 64 |
| 7-8 | Dokuz kare bölme, ortadaki kimsenin değil | 32 x 32 | 48 x 48 | 64 x 64 |

Kendi ölçünüz için: `/kule arena kur 2 ozel 60 100`. Sekiz takım rengi var ve 3-8 takım kurarken eksik takımlar kendiliğinden açılır.

| Yer | Ne serbest | Ne yasak |
| --- | --- | --- |
| Kendi alanınız | Her şey | |
| Rakip alan, savaşta | Sandık, kapı ve şalter kullanmak, boş kovayla sıvı almak, dışarıdan TNT atmak | Blok koymak, kırmak, bloğa eşya kullanmak |
| Rakip alanın önündeki 3 blok | Geçmek | Koymak, kazmak |
| Orta şerit | Savaşta herkes koyar ve kırar | Yapımda dokunmak |
| Duvarlar ve taban | | Kırmak. Dış duvardan yükseğe de yapı kurulmaz |

Savaşta rakip kulenin her yanı kapalı blokları size taş olarak görünür. Böylece içi göstermeye çalışan hileler gizli odaları bulamaz. Arenadan dışarı düşen oyuncu can kaybetmeden üssüne döner.

## Üs blokları

Yaratıcı menüdeki **Kule Savaşı** sekmesindedir. Kulenizde istediğiniz yere, her birinden bir tane koyarsınız. Koymadığınızı savaş başlarken sistem yerleştirir.

| Blok | Ne işe yarar |
| --- | --- |
| Zırh tezgâhı | Zırhı zamanla onarır, tam yıpranmış bir parça 10 dakika sürer |
| Zindan işareti | Esir aldığınız rakip burada tutulur |
| Sancak yeri | Takımınızın sancağı burada durur |
| Kule jeneratörü | Tuzakları çalıştırır |
| Mermi rafı | Kişi başı 5 dakikada bir şarjör üretir, en çok 3 birikir |
| Savaş atölyesi | Puanla alışveriş |

<details>
<summary><b>Başlangıç sandığında ne var?</b></summary>

Kişi başı: 2 takım zırhı, elmas kılıç, balta ve kazma, kalkan, 3 yay, 192 spektral ok, 192 altın elma, 64 biftek, 128 TNT, çakmak, su kovası ve kitap. Liste ayar dosyasından değişir.

</details>

## Can, düşme ve canlanma

**Canlanma hakkı:** takımın ortak hakkı vardır. Başlangıçta en kalabalık takımın kişi sayısı çarpı 2'dir. Ölen oyuncu haktan bir tane harcayıp döner. Hakkı ve ayakta oyuncusu kalmayan takım elenir.

**Yere düşme:** canı biten 30 saniye yerde kalır (tuzakta 180). Bu sırada:

- **Arkadaşı** 5 saniye yanında durup kaldırır.
- **Rakip** 5 saniye yanında durup bitirir. Eğilerek durursa sırtına alır ve zindanına götürür.
- Beklemek istemeyen `/kule vazgec` der, ölür ve hak varsa hemen canlanır.

Bir canda bir kez yere düşülür, ikincisi doğrudan ölümdür.

**Esirlik:** esir 300 saniye zindanda kalır, sonra ölür. Arkadaşı zindana girip 5 saniyede kurtarabilir.

![Zindandaki esir. Hücreyi takım kendisi kurar, mod yalnız zindan işaretini verir](docs/resimler/tr/zindan.jpg)

*Zindandaki esir. Hücreyi takım kendisi kurar, mod yalnız zindan işaretini verir*

**Künye:** ölenden künye düşer. Takım arkadaşı künyeyi 120 saniye içinde alıp üsse götürürse ölen bedava canlanır.

**Sancak:** rakibin sancağını yerinden alıp üssünüze götürmek takıma 2 hak ve 15 puan kazandırır.

**Hak kazanma:** her öldürme 1 hak getirir, geride kalan takıma 2. Aynı oyuncuyu 2 dakika içinde yeniden öldürmek hak getirmez.

**Son direniş:** hakkı biten takımın son oyuncusu bir kez 60 saniyeliğine hız ve direnç kazanır.

**Sıkışma:** rakip alanda bir tuzakta 2 dakika sıkışan oyuncu bir hak harcayıp `/kule vazgec` ile çıkabilir.

## Silahlar

Savaş başında herkese **NT-9**, yapımda seçtiği bir silah ve 2 şarjör verilir. Seçim **K** menüsündeki Silahım sayfasındadır. Diğerleri atölyeden alınır.

![Silahım sayfası](docs/resimler/tr/silah-secimi.jpg)

*Silahım sayfası*

| Silah | Tür | Şarjör | Dakikada atış | Hasar yakın / uzak | Menzil | Atış | Nasıl alınır |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **NT-9** | Tabanca | 15+1 | 420 | 14 / 9 | 64 | Tek | Herkese verilir |
| **Baron .50** | Ağır tabanca | 7+1 | 220 | 34 / 22 | 84 | Tek | 25 puan |
| **HM-9** | Hafif makineli | 30+1 | 750 | 13 / 7,4 | 76 | Seri, üçlü, tek | Seçilir veya 35 puan |
| **VX-45** | Hafif makineli | 25+1 | 1100 | 9,5 / 5,2 | 68 | Seri, ikili | 45 puan |
| **TK-4** | Tüfek | 30+1 | 660 | 19 / 13 | 128 | Seri, tek | Seçilir |
| **KZ-47** | Ağır tüfek | 30+1 | 560 | 21 / 15 | 132 | Seri, tek | Seçilir veya 50 puan |
| **PG-12** | Pompalı | 6 | 75 | 72 / 18, 8 saçma | 48 | Tek | Seçilir |
| **DM-14** | Nişancı tüfeği | 14+1 | 280 | 38 / 32 | 168 | Tek | Seçilir veya 55 puan |
| **KX-338** | Keskin nişancı | 5+1 | 46 | 68 / 82 | 220 | Tek | Seçilir, takımda bir kişi |
| **LT-60** | Makineli | 75 | 720 | 17 / 12 | 136 | Seri | 75 puan |
| **RK-7** | Roketatar | 1 roket | 20 | 100 | 140 | Tek | 100 puan, 2 roketle gelir |

Hasar, kalkana gövdeden giden sayıdır. Yakın 12 bloğa kadar, uzak 32 bloktan sonradır. Tam tablo oyunda silahın üstüne gelince ve **Z** ekranında görünür.

| ![TK-4 ile ateş. Solda kalkan, sağda mermi](docs/resimler/tr/ates.jpg) | ![Holografik nişangâhla nişan](docs/resimler/tr/nisan.jpg) |
| --- | --- |
| TK-4 ile ateş. Solda kalkan, sağda mermi | Holografik nişangâhla nişan |

| ![Şarjör değiştirme](docs/resimler/tr/doldurma.jpg) | ![KX-338 ve 8x dürbün, rakip kulenin tepesi](docs/resimler/tr/durbun.jpg) |
| --- | --- |
| Şarjör değiştirme | KX-338 ve 8x dürbün, rakip kulenin tepesi |

**Mermi kalkanı:** herkesin 125 canlık bir kalkanı vardır. Mermi önce kalkanı bitirir, sonra cana geçer. Ok ve kılıç kalkana takılmaz.

- 6 saniye vurulmazsanız dolmaya başlar, 9 saniyede dolar.
- Kırılan kalkan 12 saniye sonra döner.
- Zırh plakası hemen 50 kalkan verir.
- Kafaya isabet 1,45 kat, kola ve bacağa 0,85 kat vurur.

**Özel hareket (V):** her silahta 25 saniyede bir.

| Silah | Ne yapar |
| --- | --- |
| NT-9 | 5 blok ileri atılma |
| HM-9, VX-45, TK-4, KZ-47, LT-60 | 3 saniye yaklaşık 1,5 kat hızlı ateş |
| PG-12 | Sizi 4 blok geri fırlatır |
| KX-338, DM-14 | Sıradaki isabet hedefi 10 saniye işaretler |

**Eklentiler (Z):** ücretsizdir, istediğiniz an değişir.

![Z ekranı: eklentiler ve silahın sayıları](docs/resimler/tr/eklentiler.jpg)

*Z ekranı: eklentiler ve silahın sayıları*

| Yer | Seçenekler |
| --- | --- |
| Nişangâh | Demir, kırmızı nokta, holografik, 2x, 4x, 8x. Tabancaya yalnız ilk ikisi, hafif makineli ve pompalıya 2x'e kadar takılır |
| Namlu | Susturucu (ses ve alev azalır) veya tepme azaltıcı |
| Şarjör | Uzatılmış (yüzde 40 fazla mermi, biraz yavaş dolum) veya hızlı (daha çabuk dolum) |
| Alt | Ön kabza veya kırmızı lazer |

**Cephane:** her şarjör her silaha uyar. Raftan, öldürmeden (1), Hedef Karakolu'ndan, ikmal sandığından (2) ve atölyeden gelir.

**Deneme:** hedef kuklası vurduğunuz yeri ve hasarı yazar. Yaratıcı menüdeki Sınırsız Cephane yalnız maç dışında çalışır.

## Bombalar ve TNT

| El bombası | Ne yapar |
| --- | --- |
| El bombası | Seker, patlar, blok kırar. 7,5 blok içine hasar verir |
| Sis bombası | 14 blok yarıçaplı sis, 23 saniye. İçeriden de dışarıdan da görünmez |
| Flaş bombası | 18 blok içinde patlamaya bakanın ekranını beyazlatır |
| Molotof | Çarptığı yerde yaklaşık 3 blok yarıçapında ateş yakar |

| TNT | Ne yapar |
| --- | --- |
| İtici TNT | 11 blok içindeki oyuncuları ve TNT'leri savurur, blok kırmaz |
| Sis TNT'si | Sis bombasıyla aynı bulut |
| Ateş TNT'si | Yaklaşık 7 blokluk alan 14 saniye yanar |
| Büyük TNT | Geniş patlama, zayıf blokları kırar |
| Kule Delici TNT | Duvarda 3 x 3 gedik açar, güçlü bloklar dahil |

Hepsi çakmak, ateş, redstone ve fırlatıcıyla ateşlenir. Birbirlerini ittikleri için TNT topu kurulabilir.

![Orta şeritte iki sis TNT'sinin bulutu](docs/resimler/tr/sis.jpg)

*Orta şeritte iki sis TNT'sinin bulutu*

**Kuşatma topu** kendi alanınıza kurulur. Biri doldurur (20 saniye), başka biri baktığı yöne ateşler. Top mermisi, TNT, sis ve ateş TNT'si atar.

## Tuzaklar

Tuzakları siz tasarlarsınız. Bir **tuzak çekirdeğine** tetik ve etkiler takılır: birisi koşunca yer çöker, sandık açılınca kafes kapanır, ikinci geçen kişi havaya uçar.

| ![Kafes tuzağına basan rakip](docs/resimler/tr/tuzak.jpg) | ![Tuzak çekirdeğinin ayar sayfası](docs/resimler/tr/tuzak-menusu.jpg) |
| --- | --- |
| Kafes tuzağına basan rakip | Tuzak çekirdeğinin ayar sayfası |

- 20 tetik, 40 etki, 12 bağ ve 8 kaplama. Çekirdekler birbirine ve redstone'a bağlanır.
- Kaplama çekirdeği duvar, zemin, sandık veya kapı gibi gösterir.
- Her çekirdek rauntta 3 kez çalışır, arada 20 saniye bekler.
- Hepsi jeneratörle çalışır. Rakip jeneratörünüzü sabote ederse 3 dakika susar.

**[Bütün parçalar ve kurulum: Tuzaklar sayfası](docs/TUZAKLAR.md)**

## Puan ve savaş atölyesi

Puan takımındır ve savaşta kazanılır. Geride olan takım 1,5 kat puan alır.

| Ne yapınca | Puan |
| --- | --- |
| Rakip öldürmek | 10 |
| Tuzakla yere düşürmek | 8 |
| Kaldırmak veya künye getirmek | 5 |
| Esir kurtarmak | 10 |
| İkmal sandığı açmak | 10 |
| Jeneratör bozmak | 8 |
| Rakip sancağını getirmek | 15 |
| Karakolu veya kuleyi ele geçirmek | 15 |
| Ele geçirilen yeri tutmak | 30 saniyede 2 |
| Zaman | 2 dakikada 1 |

En çok 30 puan sonraki raunda geçer. Rakip onaylarsa `/kule puan iste` ile de puan alınabilir.

![Savaş atölyesinin cephane sayfası](docs/resimler/tr/atolye.jpg)

*Savaş atölyesinin cephane sayfası*

<details>
<summary><b>Atölyedeki bütün ürünler ve fiyatları</b></summary>

**Cephane**

| Ürün | Puan | | Ürün | Puan |
| --- | --- | --- | --- | --- |
| Şarjör | 3 | | RK-7 roketi | 18 |
| 16 ok | 2 | | 8 TNT | 4 |
| 8 işaret oku | 4 | | İtici TNT | 5 |
| 8 yavaşlatan ok | 4 | | Sis TNT'si | 5 |
| El bombası | 8 | | Ateş TNT'si | 6 |
| Sis bombası | 6 | | Büyük TNT | 12 |
| Flaş bombası | 6 | | Kule Delici TNT | 150 |
| Molotof | 8 | | | |

**Destek**

| Ürün | Puan | Ne yapar |
| --- | --- | --- |
| 8 altın elma | 6 | Can yeniler |
| 2 zırh plakası | 6 | Her biri 50 kalkan |
| Açılır siper | 5 | Orta şeride 3 x 2 siper, 60 saniye |
| Demir set | 8 | Dört parça yedek zırh |
| Kalkan dolumu | 4 | Kalkanınız hemen dolar |
| Onarım kiti | 10 | 10 x 10 x 10 alanı savaşın başındaki hâline örer |
| Hızlı kaldırma çantası | 8 | Sıradaki kaldırma 2 saniye |
| Zırh tamiri | 10 | Üstünüzdeki zırhı yarıya kadar onarır |
| Hedef kuklası | 10 | Hasarı gösteren kukla |

**Taktik**

| Ürün | Puan | Ne yapar |
| --- | --- | --- |
| Klon | 8 | Bir klon cihazı daha |
| Ek tuzak çekirdeği | 4 | Savaşta kurulur |
| Bir tuzak dolumu | 6 | En boş çekirdeğe bir çalışma |
| Sahte ayak sesi | 5 | Rakipler 10 saniye arkalarında ayak sesi duyar |
| Jeneratör yedeği | 12 | Bozulan jeneratör bir kez hemen açılır |
| Sahte ikmal sandığı | 10 | Açanı savurur ve 10 saniye işaretler |
| Rakiplerin yeri | 15 | 10 saniye duvar arkasından görünürler |
| Baron .50, HM-9, VX-45, KZ-47, DM-14 | 25, 35, 45, 50, 55 | Silah |

**Büyük**

| Ürün | Puan | Ne yapar |
| --- | --- | --- |
| LT-60 | 75 | Makineli |
| RK-7 | 100 | Roketatar ve 2 roket. Rauntta bir kez |
| Kuşatma topu | 60 | Rauntta bir kez |
| Top mermisi | 10 | TNT'den güçlü |
| Kanca tabancası | 40 | 12 blok tırmanma, 3 kullanım. Kılıç ipi keser. Rauntta bir kez |
| Kule koruması | 70 | Kuleniz 60 saniye patlamalardan etkilenmez. Rauntta bir kez |
| Canlanma hakkı | 80 | Hakkınız yarının altındayken, rauntta bir kez |

**Geliştirme yolları:** takım rauntta bir yol seçer, iki adımda geliştirir.

| Yol | 1. adım | 2. adım |
| --- | --- | --- |
| Kale | Jeneratör onarımı 10 saniye | Onarım kiti iki kat hızlı |
| Saldırı | Şarjör 2 puan | Kuşatma topu iki kat hızlı dolar |
| Dayanıklılık | Zırh tezgâhı iki kat hızlı | Kaldırma 3 saniye |

</details>

## Haritadaki hedefler

- **Hedef Karakolu (kuzey):** 30 saniye tek başına tutan takım 2 canlanma hakkı, 15 puan ve kişi başı bir şarjör kazanır.
- **Gözetleme Kulesi (güney):** 60 saniye tutan takım 15 puan kazanır. Rakiplerin yeri hemen ve sonra 5 dakikada bir 5 saniye görünür.
- **İkmal sandığı:** 20 dakikada bir şeride iner, yeri önceden duyurulur. 10 saniyede açılır, içinden 2 şarjör, bir itici TNT ve 10 puan çıkar.

İkisi de savaşın başından beri açıktır. İçeride iki takım varken sayaç durur, rakip ilerlemenizi geri iter.

## Klon, roller ve ateşkes

**Klon:** savaş başında herkese bir klon cihazı verilir. Klon size benzer, kendi başına kimseye zarar veremez.

- Kısa sağ tık klonu baktığınız yere yollar, basılı tutmak emir menüsünü açar: dolaş, saldırır gibi yap, geri dön, kaldır.
- **Shift + sağ tık** klonun gözünden yönetir, sol tıkla yakından hafifçe vurur. O sırada bedeniniz savunmasızdır.
- Klonların gördüğü yerler takımın keşif haritasına işlenir (`/kule harita`).
- Bir klon 210 saniye yaşar. Aynı anda en çok 2 klonunuz olur.

**Roller:** takımda her rolden bir kişi olur, rolsüz de oynanır.

| Rol | Ne kazandırır |
| --- | --- |
| Kurtarıcı | Kaldırma ve esir kurtarma 3 saniye |
| Mühendis | 2 dakikada bir tuzak dolumu, jeneratör onarımı 10 saniye |
| Okçu | 5 dakikada bir 16 ok |

**Ateşkes:** bir takımla veya herkesle 5 dakikalık ateşkes önerilebilir. Karşı taraf kabul ederse başlar, uzatılabilir.

## Raunt sonu gösterisi

Son ölümden sonra sirenler çalar, arenaya bir bomba düşer (18 saniye) ve kazananlar sahneye çıkar (30 saniye).

| ![Bomba sahnesi](docs/resimler/tr/bomba.jpg) | ![Kazananların sahnesi ve ödüller](docs/resimler/tr/sahne.jpg) |
| --- | --- |
| Bomba sahnesi | Kazananların sahnesi ve ödüller |

- Sahnede **1-6** tuşları dans ettirir: Halay, Zeybek, Horon, Kule Dizme, Zafer, Poz. Basmayan alkışlar.
- Rauntun en değerli oyuncusunun (MVP) müziği çalar. **K** menüsündeki Müziğim sayfasından altı hazır müzikten birini veya kendi MP3, OGG, WAV dosyanızın 45 saniyelik bölümünü seçin.
- En çok öldürme, hayat kurtaran, tuzak ustası, sabotajcı gibi ödüller gösterilir.
- Herkes zıplama tuşunu basılı tutarsa gösteri atlanır.

Harita bundan etkilenmez. Yıkım yalnız ekranda görünür, kuleleriniz ve sandıklarınız aynı kalır.

## Resim panosu

Kulenize resim asabilirsiniz. **Resim Panosu** 1 x 1 ile 32 x 32 blok arasında olur. Sağ tıklayıp bağlantı yapıştırın veya bilgisayarınızdan dosya seçin. PNG, JPG ve GIF çalışır, sınır 2 MB. WebP çalışmaz.

## Oylama, yasaklar ve hile koruması

**Oylama:** savaşı durdurmak, bir eşyayı serbest bırakmak veya yasaklamak, yedeğe dönmek ve dışarıdan izleyici almak öteki takımların onayını ister. Savaşta birinin bağlantısı koparsa durdurma kendiliğinden sorulur.

**Yasaklar:** başlangıçta ışınlanma, elitra, totem, topuz, rüzgâr topu, büyülü elma, ender sandığı, iksir, elmas ve netherit zırh, kırılmayan bloklar ve aşırı patlamalar kapalıdır. Yasaklı eşya sandığa, kutuya veya yere saklansa bile savaş başlarken temizlenir. [Bütün gruplar](docs/KOMUTLAR-VE-AYARLAR.md#yasak-grupları)

**Komutlar:** maçtaki yetkili de alan kurallarına uyar. `/fill`, `/clone`, `/setblock` gibi komutlar yalnız kendi alanınıza dokunur, rakip alanı okuyamaz ve savaşta kapanır. Maç sürerken bunun dışına yalnız sunucu konsolu çıkabilir.

**WorldEdit:** isteğe bağlıdır, 7.4 sürümüyle denendi. Seçiminiz alanınızı aşarsa yalnız izinli kısmı değişir. Blokları kendi yoluyla yazan başka yapı modları denetlenmez.

## Yedek, arşiv ve izleyiciler

- **Yedek:** yapımda 10 dakikada bir kendiliğinden alınır, son 100 tanesi saklanır. K menüsündeki Yedekler sayfasından bütün arena veya tek bir takımın alanı geri yüklenir.
- **Arşiv:** her rauntun başı ve sonu saklanır, hiç silinmez. Maç bittikten sonra eski arenalar ayrı bir dünyada gezilir.
- **Maça devam:** yanlışlıkla biten maç arşivden puanı, hakları ve rauntuyla sürdürülür.
- **İzleyici:** maçta olmayan biri `/kule izle` der. Bütün takımlar kabul ederse yalnız orta şeridi görür.

Dosyalar sunucu klasöründeki `kulesavasi-yedek` içindedir.

## Tuşlar

| Tuş | Ne yapar |
| --- | --- |
| **K** | Menü |
| **Sol tık** | Ateş. Seri silahlarda basılı tutun |
| **Sağ tık** (basılı) | Nişan |
| **R** | Doldurma |
| **V** | Silahın özel hareketi |
| **B** | Atış türü: tek, üçlü, seri |
| **Z** | Eklenti ekranı |
| **Y** | Silahı inceleme |
| **H** | Savaş panelini gizle veya göster |

Hepsi Minecraft'ın tuş ayarlarından değişir. Nişan için ayrıca ikinci bir tuş atayabilirsiniz.

## Komutlar ve ayarlar

En çok gerekenler:

| Komut | Ne yapar |
| --- | --- |
| `/kule` | Menü |
| `/kule takim katil <takım>` | Takıma gir |
| `/kule hazir` | Hazırım |
| `/kule canlan` | Canlan |
| `/kule evet` · `/kule hayir` | Oylamaya cevap |
| `/kule arena kur <2-8> orta` | Arena kur (yetkili) |
| `/kule basla` · `/kule yeniraunt` · `/kule kapat` | Maçı yönet (yetkili) |
| `/kule ayar <ad> [değer]` | Ayarı göster veya değiştir (yetkili) |

Bu sayfadaki sayılar başlangıç değerleridir. Süreler, haklar, puanlar, arena ölçüleri ve bütün sistemler ayarlardan değişir veya kapanır.

**[Bütün komutlar, yasak grupları ve 107 ayar](docs/KOMUTLAR-VE-AYARLAR.md)**

## Derleme ve belgeler

JDK 25 ile `./gradlew build` çalıştırın. Mod dosyası `build/libs` içine gelir.

| Belge | İçinde ne var |
| --- | --- |
| [Tuzaklar](docs/TUZAKLAR.md) | 80 parça, kurulum ve kurallar |
| [Komutlar ve ayarlar](docs/KOMUTLAR-VE-AYARLAR.md) | Komutların, yasakların ve ayarların tamamı |
| [Kodun durumu](docs/DURUM.md) | Kod düzeni, denemeler, öğrenilenler |
| [Tasarım](docs/PLAN.md) | Oyunun ilk tasarım planı |
| [0.10.3 notları](docs/SURUM-0.10.3.md) | Son sürümde değişenler |

## Lisans

Copyright (c) 2026 Çağan Turgut (CaYatur) — CaYaDev, https://cayadev.com

Bütün hakları saklıdır. Buradan indirip kendi oyununuzda ve sunucunuzda kullanabilir, oynarken çektiğiniz video ve resimleri paylaşabilirsiniz. Yeniden yüklemek, dağıtmak, satmak, dosyalarını başka işte kullanmak veya değiştirip yayımlamak için yazılı izin gerekir. Tam metin: [LICENSE](LICENSE)
