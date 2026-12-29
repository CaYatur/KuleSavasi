# Kule Savaşı Modu: tam plan ve devir dosyası

Son güncelleme: 26 Aralık 2026. Oyunun ve kararların sahibi: Çağan.

Bu dosya, projeyi hiç bilmeyen bir geliştiricinin veya yapay zekâ ajanının tek başına devam edebilmesi için yazıldı. Başka bir belgeye veya konuşmaya ihtiyaç duymaz.

---

## 0. Nasıl okunur

### 0.1 Etiketler

Her kuralın yanında kimin kararı olduğu yazar.

| Etiket | Anlamı | Değiştirmek için |
| --- | --- | --- |
| **[K]** | Çağan'ın kararı. Kendisi söyledi veya sorulunca açıkça kabul etti | Yalnız Çağan'a sorarak |
| **[V]** | Varsayım. Planı yazan ajan seçti, Çağan planı bunlarla birlikte onayladı | Denemede değişebilir, Çağan'a haber verilir |
| **[Y]** | Bu dosyada boşluk kalmasın diye eklenen ayrıntı. Çağan bunları tek tek görmedi | Serbestçe önerilir, oyuncunun fark edeceği bir şeyse önce Çağan'a sorulur |

Bir bölümde etiket yoksa, o bölümün başındaki etiket geçerlidir. Bütün sayılar ayardan değişebilir olmalıdır. Hiçbir denge sayısı oyunda denenmedi.

### 0.2 Beş cümlede proje

Arkadaş grubu, kapalı ve üstü açık bir arenada kuleler yapıp savaşıyor. Kule yapımı 6-12 saat sürüyor, savaş 30 dakika ile 3 saat arasında. Bugün kuralların çoğu elle ve söz üstüne yürüyor. Hedef, NeoForge 26.3 için tek bir mod: arenayı kuran, kuralları kendisi uygulayan, savaşı uzun ve aksiyon dolu tutan bir sistem. Başka mod gerekmez.

### 0.3 Şu anki durum

- Plan 26 Aralık 2026'da onaylandı. **[K]**
- 1. adım (temel oyun) ayrı bir çalışmada, ayrı ve gizli bir GitHub deposunda kodlanıyor. Deponun adresi Çağan'dan alınır. Kodun gerçek durumu için o depoya bakılır, bu dosya kod durumu anlatmaz.
- 2-7. adımlar başlamadı.

### 0.4 Devam edecek ajan için ilk yapılacaklar

1. Bölüm 1'deki çalışma kurallarını oku, istisnasız uy.
2. Bölüm 4'ü (reddedilenler) oku, oradaki hiçbir şeyi yeniden önerme.
3. Depodaki son duruma ve hangi adımın bittiğine bak.
4. Bölüm 27'den sıradaki adımı al. Yalnız o adımın kapsamını yap.
5. Bölüm 29'daki açık sorulardan o adımı ilgilendirenleri Çağan'a sor.

---

## 1. Çalışma kuralları

1. **Atıf satırı yasak. [K]** Çağan'ın sözü: "Hiçbir şekilde Coauthor satırı kullanma." Commit mesajında, PR'da, sürüm notunda, dosya başlığında ortak yazar, "Generated with" veya benzeri satır bulunmaz. Kullandığın araç bunu kendiliğinden ekliyorsa kapat veya sil, göndermeden önce kontrol et.
2. **Anlamadığını sor. [K]** "istediğin bir şeyi bize sakınmadan sor ki anla". Tahmin edip geçme.
3. **Önce plan, sonra kod. [K]** Bu planda olmayan yeni bir mekanik önce konuşulur, sonra yazılır.
4. **Kapsam geniş olabilir. [K]** "Olabildiğince kapsamı da genişlet." Yeni fikir önermek hoş karşılanır, ama eklemek onun kararıdır.
5. **Adım adım ilerle. [V]** Her adımın sonunda oynanabilir bir sürüm olur. Bir adım birlikte denenmeden sonrakine geçilmez.
6. **Dürüst rapor. [Y]** Derlenmemiş veya oyunda denenmemiş kod "çalışıyor" diye sunulmaz.
7. **Dil. [Y]** Çağan Türkçe yazar, Türkçe ve sade cevap ister. Oyun içi metinler Türkçe ve İngilizce olur.
8. **Depo gizlidir. [K]** Herkese açmak, sürüm yayımlamak veya başkasına göndermek ayrıca onun onayını ister.

---

## 2. Oyun bugün nasıl oynanıyor

### 2.1 Çağan'ın anlattığı [K]

- 2 ile 8 arası takım. Genelde 2 veya 4. İki takımda 2v2, 3v2, 3v3, 4v4 olabiliyor. Çok takımda herkes tek kişi olabiliyor.
- Kuleleri oyuncular kendileri, yaratıcı modda yapıyor. Yapım süresi yok: "biz ne zaman yaparsak o zaman başlıyoruz". Genelde 6-12 saat, nadiren 2 saat civarı.
- Yapımda takımlar birbirini görmüyor. Yer altı da kullanılıyor, karşı tarafa geçmemek ve görmemek şartıyla.
- Savaşta hayatta kalma moduna geçiliyor. Eşya ihtiyacı, yaratıcı modda önceden doldurulan sandıklardan karşılanıyor. Sandıklara yasaklı olmayan eşyalar konuyor.
- Raunt, karşı takımda herkes ölünce bitiyor. Bugün elle yürütülüyor. Canlanma hakkı varsa ölen canlanıyor.
- İlk rauntlar 30 dakika, 1, 2 veya 3 saat sürebiliyor, çünkü herkes geri çekiliyor. Kuleler biraz tamir edilip ikinci raunda başlanıyor.
- En sıkışık dövüşte bile bir kişinin ölmesi yaklaşık 5 dakika sürüyor, tuzağa düşmediği sürece.
- Bugünkü uzak silah yay. Kulelerde redstone tuzakları var.
- Envanter koruma (keep inventory) açık, rakipten yağma yapılamıyor.
- Rakip kuleye girmek için ortadaki boş alanda blokla yukarı kule dikilip içeri atlanıyor. Bu serbest.
- Ölmemek için oyundan çıkıp girmek normal karşılanıyor. Bağlantı sorunu sık yaşanıyor. Kalanlar bazen devam ediyor, bazen duruyor.
- Aralarda zaten ateşkes gibi molalar veriliyor.
- Bazen sinirlenme, kavga ve hile oluyor. Kurallı bir sistemin bunu önlemesi bekleniyor.

### 2.2 Eski kural kitabı (aynen)

Çağan'ın uyarısı: "bu kurallar değişmiş olabilir. Doğruluğunu yitirmiş olabilir."

> - Işınlayıcı eşyalar kullanmak yasak. (ender pearl, nakarat meyvesi vb.)
> - OP patlatma eşyaları yasak (Ender Kristali)
> - Set kopyalamak yasak
> - Bir eşya sorulup kullanılabilir.
> - Katman kayısı kullanmak yasak.
> - Hileli eşyalar yasak
> - Karşı takımın alanından 3 blok uzaklığa blok koymak serbesttir.
> - Karşı takımın eşyalarını alabilir, etkileşime geçebilirsiniz.
> - Karşı takımın alanı içinde çakmak ile tnt patlatmak, çakmak kullanmak, yada envanterde bulunan bir eşya ile fiziksel müdahale yasaktır. Yalnızca karşı takımın fiziksel nesneleri ile etkileşime geçebilirsiniz.

Sonradan gelen açıklamalar **[K]**: rakip alanda kılıç ve yay serbest, elle blok kırmak yasak. "Set kopyalamak" yalnız verilen ana seti yasaklar, elle yapılan demir gibi basit setler serbest. "Hileli eşya" elytra, totem ve topuzu kapsar.

### 2.3 Eski eklenti

Adres: https://github.com/CaYatur/minecraft-teams-plugin (Spigot 1.20.4, Java 17). Bütün kaynağı okundu.

- Üç komut ailesi: `cyteam` (create, join, leave, info, list), `cyregion` (select, create, delete, info, list, transfer, visualize), `cyhelp`. Sekiz renk: RED, BLUE, GREEN, YELLOW, PURPLE, AQUA, GOLD, GRAY.
- Bölge, iki köşe arasındaki kutudur ve alt ile üst dahil her yönde 3 blok genişletilir. Yeni modda aynı davranış "tampon" adıyla korunur.
- Başka takımın bölgesinde engellediği: blok koyma, blok kırma, kova boşaltma, çakmakla TNT yakma.
- Serbest bıraktığı: sandık, kapı, düğme, şalter.
- Hiç denetlemediği: patlama, piston, fırlatıcı, akan sıvı, ışınlanma, eşya yasağı, görüş gizleme, maç aşaması, kazanma, ölüm, arena kurma, ihlal kaydı.

Tekrarlanmayacak hatalar:

1. Yetki kontrolü yok, her oyuncu bölge silebiliyor veya devredebiliyor.
2. "Sadece bana göster" çizgileri aslında herkese görünüyor.
3. Birbirine yakın iki bölge çakışınca hangisinin geçerli olduğu rastgele seçiliyor.
4. Bölgeler yalnız düzgün kapanışta kaydediliyor, çökmede kaybolur.
5. `plugin.yml` içindeki ana sınıf paketi yanlış.

### 2.4 Ekran görüntülerinden çıkanlar

25 görüntü ve bir başlangıç sandığı görüntüsü incelendi. Aşağıdakiler görüntülerin yorumudur.

- Arenalar katman kayası duvarlı, üstü açık, çim zeminli. Ortada çok yüksek, güçlendirilmiş derin arduvazdan bir ayırma duvarı var. Üstünde bekleme platformu bulunuyor.
- Takım alanı renkli çizgiyle çevrili. Alan ile orta duvar arasında boş çim şerit var.
- 4 takımlı arenada artı şeklinde duvar var: turuncu, yeşil, mavi, kırmızı çeyrekler.
- Kuleler obsidyen, netherit bloğu, antik kalıntı, güçlendirilmiş derin arduvaz ve koyu camdan. İlk dördünü TNT kıramaz. Kraterler yalnız toprakta görülüyor.
- Kulelerin tepesinde su, fırlatıcı ve redstone ile yapılmış TNT topları var. Yer altında zırhlı duvarlar bulunuyor.
- Savaşta takım renginde köprü ve sütunlar kuruluyor, ayırma duvarı kalkıyor.
- Bazı görüntülerde arena dışında platformlar da var. Yeni kuralda arena dışı yasaktır **[K]**.
- İstemcide Iris (gölgelendirici) ve Simple Voice Chat görünüyor.

---

## 3. Temel ilkeler

1. **Uzun savaş iyidir. [K]** "uzun sürmesi iyi birşey". Süre sınırı konmaz, maçı kısaltan mekanik eklenmez.
2. **Uzun ama aksiyon dolu. [K]** "uzun sürmeli ama aksiyon dolu olmalı". Bekleyerek kazanmak değil, saldırmak ödüllendirilir.
3. **Kule emeği kutsaldır. [V]** Çökme, hata veya kural boşluğu saatlerce emeği yok etmemeli.
4. **Gizlilik korunur. [K]** Yapımda rakip hiç görünmez. Savaşta tuzağın ne yaptığı anlaşılmaz.
5. **Kural herkese aynıdır. [K]** Amaç sinirlenmeyi, kavgayı ve hileyi önlemek.
6. **Her yenilik kapatılabilir. [V]** Bir mekanik ayardan kapanınca oyun onsuz da çalışır.

---

## 4. Reddedilenler ve istenmeyenler

Bunlar yeniden önerilmez. Çağan kendisi isterse başka.

| Fikir | Kim, neden |
| --- | --- |
| Hazır silah modu | **[K]** "hazır silah modu kullanmak pek uygun olmayaiblir adamı zaten öldürdükmü biter" |
| Saniyelerde öldüren silah | **[K]** Bir kişinin ölmesi bugün 5 dakika sürüyor. "silahlarda daha aksyion yapıp saniyelerde ölmesine neden olabilir ama bu sorun" |
| Süre sınırı, maçı kısaltma | **[K]** Kuleye 6-12 saat harcanıyor, uzun savaş isteniyor |
| Tuzak puanı veya bütçesi | **[K]** "tuzak puanı olmasın çünkü oyuncuyu öldürmesi bile tuzak başarısı olarak gurur verici" |
| Tuzak dedektörü | **[K]** "Dedektör olmasın. Amacı gizli olması" |
| Tuzak öncesi uyarı sesi, sahte dedektör yemi | Dedektörle birlikte çıkarıldı, gizlilikle çelişiyor |
| Tamamen hazır tuzaklar | **[K]** Rakip ne yaptığını bilirdi. Yerine birleştirilen parçalar var |
| Hava olayları (yağmur, sis, fırtına) | **[K]** "yağmur gibi gıcık birşey olmasın" |
| Arena olayları (düşük yer çekimi, göktaşı, seken TNT, kızıl gece, çift puan, rüzgâr) | **[K]** "arena olayları olarak bunlar daha kötü olur". Tamamen çıktı, hava hep açık |
| Oyundan çıkana ceza, karakterin 30 saniye kalması, 5 dakikada dönme şartı | **[K]** "bu konuda esnek davranmalıyız". Katı hâl yalnız kapalı gelen bir ayar |
| Ölenin her yeri izlemesi | **[K]** Gizli tuzaklar ortaya çıkıyor |
| Ölünün üstünden yağma, eşyanın yere düşmesi | **[K]** Envanter koruma açık |
| Arena dışına çıkma, dış duvar üstünde kule | **[K]** "Sadece A" (yalnız ortadaki boş alan) |
| Başlangıçtan verilen, uzun menzilli kanca | **[K]** "kanca tabancası biraz OP". Yalnız atölyeden, sınırlı hâli var |
| Klonun hasar vermesi | **[K]** "hasar veremesin sadece sahte" |
| Başka mod bağımlılığı | **[K]** "ek bağımlıkık zorunda kalmadıkça başka mod olmaz" |
| Forge | **[V]** Iris ve Sodium desteklemiyor, bölüm 22.1 |
| Paper eklentisi | **[V]** Yeni silah, eşya ve menü için yetersiz |

Sunulup seçilmeyen fikirler bölüm 30'dadır. Onlar reddedilmedi, yalnız seçilmedi.

---

## 5. Maç akışı

| Aşama | Oyuncular | Sistem | Nasıl biter |
| --- | --- | --- | --- |
| Lobi | Takım seçer, yasakları ve ayarları onaylar | Arenayı hazırlar | Kurucu başlatır |
| Yapım | Yaratıcı modda kule, yer altı ve tuzak yapar, sandık doldurur | Rakibi gizler, düzenli yedek alır | Bütün takımlar "hazır" der |
| Kontrol | Bekler | Yasaklı eşya ve alan taşması arar, sonucu yalnız o takıma gösterir | Tarama temiz çıkar |
| Savaş | Hayatta kalma modunda savaşır | Orta duvarı kaldırır, kuralları uygular, hakları sayar | Tek takım kalır |
| Tamir | Kuleyi onarır, tuzakları yeniler | Orta duvarı geri getirir, tamir gizlidir | Bütün takımlar "hazır" der |
| Maç sonu | Özeti görür | Kuleleri arşivler, arenayı sıfırlar | Yeni lobi açılır |

- Yapım ve tamir süresizdir **[K]**. Yapım birkaç güne bölünebilir, sunucu kapanırsa maç kaldığı aşamadan sürer **[V]**.
- Tamirde orta duvarın geri gelmesi **[V]**. Tamirde oyuncular yaratıcı moda geçer **[Y]**.
- Savaş sırasında herkes kendi alanını tamir edebilir **[V]**.
- Raunt sayısı baştan seçilir veya "bitir diyene kadar" oynanır **[V]**.
- "Hazır" oyu takım başına birdir. Takımın çevrimiçi bütün oyuncuları onaylayınca takım hazır sayılır. Hazır, kontrol başlayana kadar geri alınabilir **[Y]**.
- Kontrol sorun bulursa yalnız o takım yapıma döner, ötekilerin hazır oyu korunur **[Y]**.
- Savaş başlarken 10 saniye geri sayılır, sonra orta duvar kalkar **[Y]**.

**Elenme tanımı.** Bir takım şu üçü birden doğruysa elenir:

1. Ayakta, serbest oyuncusu yok. Çevrimdışı olan ama yaşayan oyuncu ayakta sayılır **[V]**.
2. Canlanma havuzu sıfır.
3. Kaldırılabilecek yerde oyuncusu yok. Ayakta arkadaş ve hak yoksa yerdeki oyuncu zaten hemen ölür **[V]**.

Esir, yaşayan sayılmaz **[V]**. Son kalan takım raundu kazanır. Son iki takım aynı anda elenirse raunt berabere yazılır **[Y]**.

---

## 6. Arena

### 6.1 Ölçüler

Çağan'ın verdikleri **[K]**: 2v2'de takımın yapım alanı yaklaşık 51 blok uzunluk ve 83 blok genişlik, "biraz daha geniş olabilir". Önünde yapımda blok konması yasak, 14 bloktan biraz uzun bir boş alan, sonunda rakibi gizleyen duvar. Dış duvar yaklaşık 52 blok veya biraz daha yüksek. Orta duvar, uçarken görünmesin diye daha yüksek. Yer altı yaklaşık 100 blok.

| Takım | Yerleşim | Takım alanı | Toplam taban |
| --- | --- | --- | --- |
| 2 | Ortadan ikiye bölünmüş | 51 x 83 **[K]** | 134 x 83 |
| 3-4 | Artı şeklinde duvarla dört bölme | 51 x 83 **[V]** | 134 x 198 |
| 5-6 | 2 x 3 bölme **[V]** | 48 x 48 | 128 x 208 |
| 7-8 | 3 x 3, ortası tarafsız **[V]** | 48 x 48 | 208 x 208 |

2 takımlı hazır boylar: küçük 35 x 51, orta 51 x 83, büyük 67 x 115 **[V]**. Bütün ölçüler menüden artırılabilir.

| Yükseklik | Değer | Kaynak |
| --- | --- | --- |
| Dış duvar | 64 blok | **[V]**, Çağan'ın 52'sinin biraz üstü |
| Orta duvar | 96 blok | **[V]** |
| Yapımda uçuş tavanı | zeminden 90 blok | **[V]** |
| Yer altı | 100 blok | **[K]** |

### 6.2 Koordinatlar

Boş şerit 15 blok, orta duvar 2 blok kalındır **[V]**. Nedeni gizlemedir: oyun dünyayı 16 x 16 blokluk parçalar (chunk) hâlinde gönderir. Bu ölçülerde takım alanı tam parça sınırında başlar, rakip alandan hiçbir sütun ortak parçaya düşmez.

2 takım, orta boy, arena köşesi (0,0) kabul edilerek:

| Bölüm | x | z |
| --- | --- | --- |
| Orta duvar | -1 ile 0 | 0 ile 82 |
| A şeridi / B şeridi | 1 ile 15 / -16 ile -2 | 0 ile 82 |
| A alanı / B alanı | 16 ile 66 / -67 ile -17 | 0 ile 82 |

- 4 takımda z ekseni de aynı düzeni izler: duvar -1 ile 0, şeritler 15 blok, alanlar 16 ile 98 ve -99 ile -17.
- 5-8 takımda adım 80 bloktur: alan 0-47, şerit 48-62, duvar 63-64, şerit 65-79, sonraki alan 80'den başlar.
- Arena birden fazlaysa her birinin başlangıcı 16'nın katı olmalıdır.

Dikey düzen **[V]**: yüzey bloğu y=40, yer altı y=-60 ile 39, katman kayası y=-64 ile -61, dış duvar y=41 ile 104, orta duvar y=41 ile 136, uçuş tavanı y=130. Oyunun normal dünya sınırına (-64 ile 320) sığar. 26.3 için kodda doğrula.

Yer altında orta duvar yoktur. Şeridin altındaki taş yapımda kırılamadığı için gerek olmaz. Duvar yere inseydi, kalkınca 100 blok derin bir yarık açılırdı.

### 6.3 Kurulum

- Kurucu menüden takım sayısını ve boyu seçer, sistem duvarı, zemini, renkli alan çizgisini, orta duvarı ve bekleme platformunu kurar **[V]**.
- Yeni arenalar ayrı bir arena boyutunda (dimension) kurulur, öteki dünyalara dokunmaz **[V]**.
- Eski arenalar iki köşe seçilerek tanıtılabilir. O durumda parça hizası garanti edilemez, menü bunu söyler **[Y]**.
- Bloklar parça parça konur, sunucu donmaz **[V]**.
- Hava hep açıktır **[K]**. Gündüz sabittir, canavar doğmaz **[Y]**.

---

## 7. Bölgeler ve izinler

### 7.1 Bölge türleri

| Bölge | Tanım |
| --- | --- |
| Takım alanı | Alan kutusu, yer altının dibinden dış duvarın tepesine kadar |
| Tampon | Takım alanının çevresindeki 3 blok. Rakip 4. bloktan itibaren koyabilir **[K]** |
| Tarafsız şerit | İki alan arası, tamponlar hariç. Savaşta ortak alan |
| Şeridin altı | Şeridin yer altı kısmı |
| Arena dışı ve duvar üstü | Kimse çıkamaz **[K]** |

Orta duvar kalkınca iki alan arasında 32 blok kalır (15 + 2 + 15). Rakibin köprüsü 29. blokta durur, son 3 blok koşarak atlanabilir. Şeritte yukarı kule dikip içeri atlamak serbesttir **[K]**. Bu kule tampondan önce başlar, en çok dış duvar boyuna çıkar **[V]**.

### 7.2 İzin tablosu

"Evet" serbest, "hayır" engellenir.

| Eylem | Kendi alanı, yapım | Kendi alanı, savaş | Şerit, savaş | Rakip alan ve tamponu, savaş |
| --- | --- | --- | --- | --- |
| Blok koyma | evet | evet **[V]** | evet | hayır **[K]** |
| Elle veya aletle kırma | evet | evet **[V]** | evet | hayır **[K]** |
| Patlamayla kırma (dışarıdan atılan) | deneme kipinde | evet | evet | evet **[V]** |
| Kovayla sıvı dökme | evet | evet | evet | hayır **[K]** |
| Boş kovayla lav veya su alma | evet | evet | evet | evet **[V]** |
| Çakmak, ateş, TNT kullanma | evet | evet | evet | hayır **[K]** |
| Kılıç, yay, silah, yemek | gerekmez | evet | evet | evet **[K]** |
| Sandık, kapı, şalter, düğme | evet | evet | evet | evet **[K]** |
| Sandıktan eşya alma | evet | evet | evet | evet **[K]** |
| Yeni tuzak parçası koyma | evet | evet | hayır | hayır **[V]** |

- Yapımda şerit, tampon ve şeridin altı herkese kapalıdır **[K]** (şerit), **[V]** (ötekiler).
- Rakibin sandığından alınan TNT kendi alanında veya şeritte kullanılabilir, rakip alanda kullanılamaz **[V]**.
- Kendi alanından atılan TNT, ok ve mermi rakip alanda etkilidir **[V]**.
- Piston, fırlatıcı ve akan sıvı, bloğu sahibinin izinli olmadığı bölgeye taşıyamaz. Şeritten rakip alana su veya lav akıtmak da engellenir **[Y]**.
- Kendi tamponuna savaşta yalnız sahibi koyabilir **[V]**. Tamir raundunda da sahibine açıktır **[K]**.
- Komutlar ve WorldEdit de bu tabloya uyar: herkes yalnız kendi alanına ve izin verilen yerlere dokunur **[K]**. Savaşta ikisi de kapalıdır.

### 7.3 İhlal

İşlem engellenir, ekranda hangi kuralın çalıştığı yazar, kayda geçer. Otomatik ceza yoktur **[V]**.

---

## 8. Yasak listesi

| Grup | Eşyalar | Başlangıç ayarı |
| --- | --- | --- |
| Işınlanma | Ender incisi, nakarat meyvesi, portallar | Yasak **[K]** |
| Kırılmaz blok | Katman kayası **[K]**, bariyer, komut blokları **[V]** | Yasak |
| Aşırı patlama | End kristali **[K]**, yatak ve canlanma çapası patlatma, wither **[V]** | Yasak |
| Hileli eşya | Elytra, totem | Yasak **[K]** |
| Çok ağır vuruş | Topuz (mace) | Yasak, nadiren maç bazında açılır **[K]** ("%90 yasak") |
| Diğer güçlü eşyalar | Rüzgâr topu, büyülü altın elma, Ender sandığı | Yasak **[V]** |
| Sağlam blok | Obsidyen, netherit bloğu, antik kalıntı, güçlendirilmiş derin arduvaz | Serbest, sınırsız **[V]** |
| TNT | TNT | Serbest, sınırsız **[K]** |

- Denetim yaratıcı menüde, envanterde, sandıkta, fırlatıcıda ve blok koyarken yapılır **[V]**.
- Normal sınırı aşan büyü seviyeleri de hileli sayılır **[V]**.
- Yasak listesi grup veya tek eşya bazında açılıp kapanır, profil olarak saklanır **[V]**. Savaş başlayınca kilitlenir **[V]**.
- "Bir eşya sorulup kullanılabilir" kuralı **[K]**: oyuncu menüden sorar. Bütün rakip takımlar kabul ederse o maç için açılır **[V]**.
- Yatak ve çapa eşya olarak yasak değildir, yalnız patlamaları iptal edilir **[Y]**.

---

## 9. Gizli yapım

Yapım ve tamirde geçerlidir.

- Rakip tarafın parçaları oyuncunun bilgisayarına **hiç gönderilmez [V]**. Böylece x-ray, harita modu, serbest kamera ve duvarın üstünden bakmak bir şey göstermez.
- Rakip oyuncular, isimleri, sesleri, parçacıkları ve patlamaları da gönderilmez **[V]**.
- Sınırı geçen oyuncu kendi alanına geri alınır, yer altı dahil **[V]**.
- Yüksek duvar ve uçuş tavanı ikinci önlemdir.

Savaşta rakip alanın parçaları gönderilmek zorundadır. Orada başka bir önlem vardır: her yanı kapalı bloklar rakibe düz taş gibi gönderilir, açılınca gerçeği gönderilir **[V]**. X-ray duvar içindeki tuzağı göstermez. Maliyeti 2. adımda ölçülür.

---

## 10. Adil oyun

Çağan'ın isteği **[K]**: "ona göre kurallı birşey olursa bu sinirlenme ve kavgalar olmaz aramızda". Aşağıdakiler **[V]**:

1. **Açık neden:** Engellenen her işlemde ekranda hangi kuralın çalıştığı yazar.
2. **Herkese aynı kural:** Kurucu ve sunucu sahibi de oyuncuyken aynı kurallara uyar. Ayarlar savaşta kilitlidir.
3. **Komutlar:** Savaşta oyun modu, eşya verme ve ışınlanma komutları kapalıdır. Sunucu konsolundan kullanılırsa herkese duyurulur ve kayda geçer.
4. **Ortak karar:** Savaşı durdurmak, oyuncu taşımak veya yedeğe dönmek bütün takımların onayını ister.
5. **Gizli tuzaklar:** Bölüm 9'daki kapalı blok gizleme.
6. **Maç kaydı:** Ölümler ve nedenleri, ihlaller, kullanılan komutlar. Maç bitince bütün takımlar görür, maç sürerken takım yalnız kendi kaydını görür.

Bilinen sınır: sunucu dosyalarına erişen kişiyi hiçbir mod tamamen engelleyemez.

---

## 11. Oyundan çıkma, kopma, durdurma

İlke **[K]**: esnek. Çıkmak ve kopmak cezasızdır, ölmemek için çıkmak dahil.

| Durum | Davranış |
| --- | --- |
| Çıkınca | Karakter hemen kaybolur, hak harcanmaz, dönmek için süre yoktur |
| Dönünce | Aynı yer, aynı can, aynı eşya **[V]**. "Bir oyuncu döndü" diye isimsiz duyurulur **[V]** |
| Bıraktığı yer doluysa | Kendi üssünde başlar **[V]** |
| Dönünce yanında rakip varsa | 3 saniye korunur, bu sırada kendisi de vuramaz **[V]** |
| Son yaşayanı çevrimdışı takım | Elenmez **[V]** |
| Yerdeyken veya esirken çıkan | Süresi durur, dönünce kalan süreyle sürer **[V]** |
| Esir taşırken çıkan | Esir olduğu yere bırakılır **[V]** |
| Çevrimdışıyken | Yemek etkisi, kalkan ve bekleme süreleri ilerlemez **[V]** |

**Durdurma oylaması [V].** Biri kopunca "Duralım mı?" sorusu çıkar. Her takımın bir oyu vardır, hepsi isterse maç durur. Cevap gelmezse savaş sürer. (Sohbette Çağan'a bir ara "çoğunluk isterse" diye anlatıldı, onayladığı plan belgesinde "hepsi isterse" yazıyordu. Bölüm 29'daki sorulara bak.)

**Durunca donanlar [V]:** oyuncular, yanan TNT, oklar, mermiler, ateş, redstone, akan sıvı ve bütün süreler. Kimse sandık açamaz. Bütün takımlar hazır deyince 5 saniye sayılır, maç aynı andan sürer.

**Hiç dönmeyen takım [V]:** maç kaydedilip başka gün sürdürülebilir. Öteki takımlar isterse o takım çekilmiş sayılabilir.

**Katı çıkış kuralı [V]:** çıkanın karakterini 30 saniye yerinde tutar. Yalnız bir ayardır, kapalı gelir.

---

## 12. Başlangıç sandığı ve zırh

İçerik Çağan'ın görüntüsünden **[K]**:

| Eşya | Adet |
| --- | --- |
| Elmas zırh seti | 2 takım |
| Elmas kılıç, elmas balta, elmas kazma | 1'er |
| Kalkan | 1 |
| Yay | 3 |
| Spektral ok | 192 (3 x 64) |
| Altın elma | 192 (3 x 64) |
| Biftek | 64 |
| TNT | 128 (2 x 64) |
| Çakmak, su kovası, yazılabilir kitap | 1'er |

- Sandık oyuncu başına bir tanedir **[V]**. Eşyalar büyüsüzdür **[V]**. İçerik menüden değişir **[V]**.
- İki set verilmesinin nedeni **[K]**: biri kırılınca ötekine geçilir. Setler bitince iş zorlaşır.
- Verilen ana set çoğaltılamaz, savaşta elmas zırh üretilemez **[K]**. Demir gibi basit setler serbesttir **[K]**.
- **Takım seti [K]:** iki elmas set, elmasla aynı güçte ve takım renginde verilir.
- **Zırh tezgâhı [K]:** her üste bir tane. Kırılmamış parçayı yavaşça onarır, tam bir göğüslük yaklaşık 10 dakika sürer **[V]**. Kırılan parça geri gelmez.
- Takımlar savaş sandıklarını yapımda ayrıca yasaklı olmayan eşyalarla doldurabilir **[K]**.
- **Zırh dayanımı hesabı [V]:** elmas miğfer 363 vuruş dayanır. 5 dakikalık dövüşte yaklaşık 200 vuruş varsayımıyla iki set üç dört dövüş götürür. Bu, oyuncu başına düşen yaklaşık 4 cana yakındır.

---

## 13. Takım rengi ve isimler

Kural **[K]**: "rakip takımın ismini görememe olmalı ama kendi takımını görebilmeli".

| Durum | Kendi takımın | Rakip |
| --- | --- | --- |
| Açıkta, duvar arkasında, eğilirken | İsim görünür | İsim görünmez |
| Yere düşmüş veya esir | İsim ve kalan süre görünür | İsim görünmez |
| Oyuncu listesi (Tab) | İsim ve yaşıyor mu bilgisi | Yalnız isim **[V]** |
| Ölüm mesajı | Ölenin ve öldürenin ismi yazılır **[V]** | aynı |
| Lobi ve maç sonu | Bütün isimler görünür **[V]** | aynı |

- Zırh, giyen kişinin takım rengini alır. Rakip sandığından alınan setle kılık değiştirilemez **[V]**.
- Yer gösteren mekanikler (nişancı işareti, keşif, atölye) hiçbir zaman isim göstermez **[V]**.

---

## 14. Canlanma, yere düşme, esir

### 14.1 Canlanma havuzu [K]

Çağan'ın isteği: takımın ortak canlanma sayısı olsun, istedikleri zaman canlansınlar, başarılı eylem hak kazandırsın ("rakipten bir kişi öldürürsen 1 canlanma hakkı gibi"). Aşağıdaki sayılar önerildi, "bencede dediğin gibi uygun" dedi.

- **Havuz:** Her takım aynı sayıyla başlar: en kalabalık takımın kişi sayısı x 3. 3v2'de iki takım da 9 hak alır.
- **Kazanma:** Her öldürme +1. Geride olan takıma +2. Havuz başlangıç sayısını aşmaz.
- **Sınır:** Aynı oyuncuyu 2 dakika içinde yeniden öldürmek hak kazandırmaz.
- **Canlanma:** Ölen istediği an kendi alanında canlanır, 5 saniye korunur. Vurursa koruma biter **[Y]**.
- **Kilitlenme önlemi [V]:** Ayakta kimse kalmaz ama hak varsa, 60 saniye sonra biri kendiliğinden canlanır.
- **Hak bitince [V]:** Kalanlar savaşır. Yeni bir öldürme, bekleyen bir arkadaşı geri getirir.
- **Hedef Karakolu [K]:** Kuzey kanattaki karakol savaş başından beri açıktır (29 Aralık; eskiden 10 dakika hasarsızlık bekleyen "hareket hedefi"ydi). 30 saniye tek başına tutan takım alır **[Y]**: 2 hak, 15 puan, kişi başı 1 şarjör. Her raunda sahipsiz ve onarılmış başlar. Ayardan kapatılabilir.
- **"Geride" tanımı [Y]:** Havuzu, elenmemiş takımların ortalamasından düşük olan takım.
- **Süre hesabı:** 3v3'te bir takım elenmek için 12 kez ölür. Öldürme başına 5 dakikayla bu en az 1 saatlik dövüştür.

**Canlanınca:** Bütün eşya üstünde kalır, zırhın yıpranması da sürer **[K]** (envanter koruma). Yeni elmas set verilmez. Zırhı hiç kalmayan oyuncu canlanırken bir demir set alır **[V]**.

### 14.2 Yere düşme [K]

Çağan: "yere düşen birisi olursa takımından biri onu kaldırabilir ve can hakkı harcamadan kaldırılabilir".

| Konu | Dövüşte | Tuzakta |
| --- | --- | --- |
| Yerde kalma süresi | 30 saniye **[V]** | 3 dakika **[K]** |
| Kaldırma | 5 saniye, 3 kalple kalkar **[V]** | aynı |

- Yerdeyken **hiçbir hasar almaz**: lav, ateş, düşme, TNT, tuzak dahil **[K]**. Nedeni: arkadaşı lavı temizleyip onu kaldırabilsin.
- Rakip vurarak bitiremez. Yanında 5 saniye beklerse bitirir veya esir alır **[V]**.
- Süre dolunca ölür. Düşüren oyuncu veya tuzağın sahibi takım +1 alır **[V]**.
- Her canda bir kez olur, ikinci düşüş ölümdür **[V]**.
- Oyuncu istediği an vazgeçip bir hakla canlanabilir **[V]**.
- Kalkan oyuncu 5 saniye lavdan ve ateşten korunur **[V]**.
- Ayakta arkadaşı ve takımının hakkı yoksa beklemeden ölür **[V]**.
- Tek kişilik takımda yere düşme kapalıdır, tuzak da doğrudan öldürür **[V]**.
- Arenanın dışına düşen, en yakın güvenli yere alınır **[V]**.
- Yerdeyken hareket edemez, eşya kullanamaz. Takımı yerini ve kalan süreyi görür **[Y]**.

### 14.3 Esir alma [K]

- Yere düşen rakip bitirilmek yerine kuleye taşınabilir. Taşıyan yavaşlar **[V]**.
- Esir, yapımda "zindan" olarak işaretlenen odada tutulur **[V]**. Takım başına bir zindan **[Y]**.
- Takımı esire ulaşıp 5 saniye beklerse esir 3 kalple kurtulur, hak harcanmaz **[V]**.
- 5 dakika kurtarılmazsa ölmüş sayılır, zindanın sahibi +1 alır **[V]**. Sonra kendi hakkıyla canlanabilir.
- Esirin eşyası kendisinde kalır, kimse alamaz. Esirken vuramaz, eşya kullanamaz **[V]**.
- Zindanın çevresinde yürünebilir boşluk kalmalıdır, tamamen gömülemez **[V]**. Kontrol aşaması bunu arar: zindandan alan sınırına, kapılar açık sayılarak yürünebilir bir yol bulunmalı **[Y]**.

### 14.4 Son direniş [K]

Hakkı biten takımın son ayaktaki oyuncusu 60 saniye biraz daha hızlı ve dayanıklı olur, kalkanı dolar. Raunt başına bir kez **[V]**. Başlangıç: Hız I ve Direnç I **[Y]**. Tek kişilik takımda, havuz bitince bir kez çalışır **[Y]**.

### 14.5 Künye, sancak, roller, keşif [K]

Dördü de kabul edildi ("Ek fikirler mantıklı"). Ana kurallar **[V]**, ayrıntılar **[Y]**.

- **Künye:** Ölen oyuncudan künye düşer. Arkadaşı 2 dakika içinde üsse götürürse hak harcanmadan canlanır. Rakip künyeyi alamaz. Ölen beklemeden canlanırsa künye kaybolur.
- **Sancak:** Her kulede bir sancak durur. Rakibin sancağını kendi üssüne götüren takım 2 hak alır. Almak 5 saniye sürer, taşıyan yavaşlar ve parlar. Düşen sancağa sahibi dokunursa yerine döner, kimse almazsa 60 saniyede döner. Götürülen sancak 10 dakika sonra yerine gelir. Çevresinde yürünebilir boşluk kalmalıdır.
- **Roller:** Raunt başında seçilir, takımda her rolden en çok bir kişi olur, rolsüz de oynanır.
  - Kurtarıcı: kaldırma ve esir kurtarma 5 yerine 3 saniye.
  - Mühendis: 2 dakikada bir tuzak dolumu yeniler, jeneratörü 20 yerine 10 saniyede onarır.
  - Okçu: 5 dakikada bir 16 ok alır.
- **Keşif:** Şeritteki gözetleme noktasını tutan takım, rakiplerin yerini kısa süre isimsiz görür. Başlangıç: 60 saniye tutunca ele geçer, 5 dakikada bir 5 saniye gösterir. Klon da oyuncu gibi görünür.

Envanter korumanın tek istisnası **[V]**: sancak ve künye gibi taşınan görev eşyaları ölünce veya oyundan çıkınca yere düşer.

---

## 15. Ölünce izleme [K]

Çağan: "tamamen ölenler izleyici modunda sadece takım arkadaşını izleyebilirse çok iyi olur yoksa gizli tuzaklar ortaya falan da çıkıyor".

Ölen, yaşayan takım arkadaşının gözünden bakar. Serbest kamera yoktur, arkadaşları arasında geçiş yapabilir.

| Durum | Ne görür |
| --- | --- |
| Arkadaşı rakip kulede | Yalnız arkadaşının o an gördüğünü |
| Arkadaşı yere düşmüş | İzlemeye devam eder |
| Arkadaşı esir | İzleyemez, rakibin zindanı gizli kalır **[V]** |
| Arkadaşı klon kontrol ediyor | Klonun değil, bedenin bulunduğu yeri **[V]** |
| Takımda yaşayan yok veya tek kişilik takım | Kendi üssünden sabit görüntü **[V]** |
| Maçta olmayan izleyici | Maç sürerken giremez. Bütün takımlar isterse yalnız şeridi görür **[V]** |

- Ölenin bilgisayarına, izlediği arkadaşına gidenden fazlası gönderilmez. Kamera sunucudan kilitlenir **[V]**.
- Takım sohbeti açık kalır **[V]**.
- Tuzakta ölene yalnız "tuzak" yazılır. Yeri ve türü maç sonunda açılır **[V]**.

---

## 16. Silahlar

### 16.1 İlke [K]

Kendi silahlarımız: "uzaktan tüfek tabanca gibi", güçlü ama dengeli, "silah gibi olmalı". Bugünkü dövüşlerde bir ölüm yaklaşık 5 dakika sürer, silah bunu saniyelere indirmez. Tasarım seçimi bize bırakıldı: "sen en uygununu yap uzun sürmeli ama aksiyon dolu olmalı". Bu yüzden mermi önce **kalkana** vurur, tek başına öldürmez. İşi kılıç, ok, TNT veya tuzak bitirir.

(Buradaki kalkan, eşya olan kalkandan ayrıdır. Kodda `bulletShield` gibi ayrı bir ad kullan.)

### 16.2 Kalkan [V]

1. Her oyuncunun 100 puanlık kalkanı vardır. Yalnız mermiyi durdurur. Kılıç, ok ve patlama doğrudan cana işler.
2. **Kırılma:** Oyuncu 4 saniye yavaşlar, altın elma yiyemez, en çok 2 kalp kaybeder.
3. **Can sınırı:** Mermi canı 3 kalbin altına düşüremez.
4. **Toparlanma:** Kırılmadan sonra 20 saniye kalkan yeniden kırılamaz. Bu sürede mermi yalnız hafifçe iter ve isabet sesi verir. 20 saniye dolunca kalkan 100 olur **[Y]**.
5. **Siper:** 8 saniye vurulmayan oyuncunun kalkanı 10 saniyede dolar.
6. **Dört saniye kuralı:** Dolu kalkan ilk isabetten 4 saniye geçmeden kırılmaz, kaç kişi ateş ederse etsin. Uygulama: fazla hasar kalkanı 1 puanda tutar **[Y]**.
7. Zırh ve Koruma büyüsü kalkanı etkilemez.

Sonuç: mermi en hızlı hâlde 24 saniyede 2 kalp götürür, bir altın elma bunu kapatır. 5 dakikada en çok 12-13 kırılma olur, yani yaklaşık 25 saniyede bir hücum fırsatı doğar.

### 16.3 Aksiyon [V]

- **Saldırı fırsatı:** Kalkan yüksek sesle kırılır. Kıran takım o oyuncuyu 4 saniye duvar arkasından görür, isimsiz.
- **Ödül:** Kalkanı kıran oyuncunun şarjörü hemen dolar.
- **Özel atış:** Her silahın 25 saniyede bir kullanılan hareketi vardır. Dört saniye kuralını aşamaz.
- Her kalkan kırılması zırhı yüzde 1 yıpratır.

### 16.4 Silah tablosu

İsabet sayıları ve şarjör **[V]**. Atış aralığı, doldurma, menzil ve kalkan hasarı **[Y]**, dört saniye kuralıyla uyumlu hesaplandı.

| Silah | Kırma, yakın | Kırma, uzak | Kalkan hasarı yakın / uzak | Şarjör | Atış aralığı | Doldurma | En uzak | Özel atış |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Tabanca | 13 isabet | 20 | 8 / 5 | 12 | 0,35 sn | 1,2 sn | 48 blok | 5 blokluk kısa atılma |
| Tüfek | 9 | 13 | 11,2 / 8 | 20 | 0,5 sn | 3 sn | 96 blok | 3 saniye iki kat hızlı ateş |
| Pompalı | 3 | 13 | 34 / 8 | 6 | 2 sn | fişek başına 0,6 sn | 40 blok | Kendini 4 blok geriye sıçratma |
| Nişancı tüfeği | 4 | 3 | 25 / 34 | 4 | 2,2 sn | 3,5 sn | 160 blok | Vurduğunu 10 saniye işaretleme |

- Yakın 12 bloktan kısa, uzak 32 bloktan uzundur, arası doğrusal değişir. 32 blok iki takım alanının arasıdır.
- Tabanca koşarken atılır. Pompalı yakındakini geri iter. Nişancı vurduğunu 5 saniye işaretler ve takımda en çok bir tanedir **[V]**.
- Yay kalkana takılmaz, bugünkü gibi cana işler ve sessizdir **[V]**.
- Mermi hiçbir bloğu kırmaz, cam dahil **[V]**.
- Rakip alanda silah kullanmak serbesttir **[V]**.
- Atışı, menzili ve mermiyi sunucu hesaplar **[V]**.
- Vanilla'da darbe sonrası yarım saniyelik dokunulmazlık vardır. Kalkan hasarı bu sisteme bağlanmamalı, yoksa seri isabetler boşa gider.

### 16.5 Silah ve mermi nereden gelir

Çağan'la konuşulmadı. Başlangıç önerisi **[Y]**:

- Raunt başında herkes bir tabanca ve seçtiği bir uzun silah alır (tüfek veya pompalı, takımda bir kişi nişancı).
- Başlangıç mermisi iki şarjör.
- Üsteki mermi rafı 5 dakikada bir, kişi başı bir şarjör üretir ve en çok üç şarjör biriktirir.

Mermi kaynakları: üs rafı, Hedef Karakolu, ikmal sandığı, atölye, ve rakip öldürünce bir şarjör ödül **[V]**. Ölüden yağma yoktur **[K]**.

### 16.6 Görünüm

Modelleri Çağan Blender veya Blockbench ile yapabilir. İlk sürüm sade modellerle çıkar **[V]**. Sesler özgün veya lisansı uygun olmalıdır.

---

## 17. Patlayıcılar

TNT serbest ve sınırsızdır **[K]**. "farklı işlevli" yeni türler istendi, seçimi bize bırakıldı **[K]**. Türler **[V]**, ayrıntı sayıları **[Y]**:

| Tür | Etki | Başlangıç ayarı |
| --- | --- | --- |
| TNT | Güç 4 | Serbest |
| Büyük TNT | Güç 6, yalnız zemin ve zayıf blok kırar | Takım başına rauntta 4, fazlası atölyeden |
| İtici | Oyuncuyu savurur, blok kırmaz | Serbest |
| Sis | 6 blok çapında görüşü 20 saniye kapatır | Serbest |
| Ateş | 3 blok çapında 10 saniye yanan alan, yayılmaz | Takım başına rauntta 8, fazlası atölyeden |
| Kule delici | Tek bir sağlam bloğu kırar | Kapalı gelir |

- Hiçbiri başlangıç ayarında obsidyen ve netheriti kıramaz. Bu blokların patlama direnci 1200'dür.
- Her patlamanın sahibi izlenir: ateşleyen oyuncu, yoksa düzeneğin bulunduğu alanın takımı. TNT topuyla öldürme de doğru takıma yazılır **[V]**.
- Yasak patlamalar (end kristali, yatak, çapa) başlamadan iptal edilir **[V]**.

---

## 18. Tuzaklar

### 18.1 İlke [K]

- Redstone tuzakları sürer.
- Yanına hazır tuzak değil, **birleştirilen parçalar** gelir: "tam hazır olmayacak bu sayede rakip tuzakların ne işe yaradığını bilmeyecek biz bu araçları kullanarak yapabileceğiz kendi tuzaklarımızı".
- Parça sayısı çok olsun: "daha çok sayıyı artırabilirsin bunların".
- Tuzak tamamen gizlidir. Puan ve dedektör yoktur.
- Tuzak öldürmez, yere düşürür. Yerdeki oyuncu hasar almaz. TNT ve redstone tuzaklarında da geçerlidir.

### 18.2 Her tuzak için geçerli araçlar [V]

- **Deneme:** Yapımda tuzak bir kukla üstünde çalıştırılır. Bitince alan denemeden önceki hâline döner, rakip hiçbir şey duymaz.
- **Yenileme:** "Hazır" anındaki tuzaklar kaydedilir, tamirde tek düğmeyle yeniden kurulur.
- **Ödül:** Rakip tuzağında ölen için alanın sahibi +1 hak alır. Kendi tuzağında ölmek kimseye hak vermez.
- **Hapis tuzağı:** Serbesttir. Çıkamayan oyuncu 2 dakika sonra vazgeçip bir hak harcayarak canlanabilir.

### 18.3 Çekirdek

Tuzağın kalbi bir çekirdek bloğudur. İçine bir tetik, en çok üç etki ve en çok üç bağ takılır **[Y]**, üstü bir kaplamayla gizlenir. Bir bağ, bir çekirdeği ötekine veya redstone'a bağlar.

Rakibin bilgisayarına çekirdek değil, kapladığı blok gönderilir. Blok varlığı verisi hiç gönderilmez. Tuzak çalışınca yalnız o anki etki belli olur **[V]**.

### 18.4 Parça listesi

80 parça. İsimler **[V]**, sayılar **[Y]**.

**Tetikler (20)**

| Parça | Ne zaman çalışır |
| --- | --- |
| Gizli basınç | Üstüne basılınca |
| Lazer teli | 16 bloğa kadar iki nokta arası kesilince |
| Yakınlık | 3 blok içine girilince |
| Zıplama | Üstünde veya 2 blok yakınında zıplanınca |
| Durup bekleme | Aynı yerde 3 saniye durulunca |
| Tırmanma | Bağlı merdiven veya sarmaşığa tırmanılınca |
| Koşma sesi | 5 blok içinde koşulunca, eğilerek yürüyen tetiklemez |
| Silah sesi | 12 blok içinde ateş edilince |
| Kılıç vuruşu | 5 blok içinde kılıç sallanınca |
| Bakış | Oyuncu parçaya 1 saniye bakınca |
| Sandık açma | Bağlı sandık açılınca |
| Sandıktan eşya alma | Bağlı sandıktan bir şey alınınca |
| Kapı açma | Bağlı kapı açılınca |
| Şalter çevirme | Bağlı şalter veya düğme kullanılınca |
| Rakip sayısı | 5 blok içinde seçilen sayıda rakip olunca (2-4) |
| İkinci geçen kişi | Birinciyi geçirir, 30 saniye içinde ikincide çalışır |
| Geri dönen kişi | Aynı oyuncu ikinci kez, ters yönde geçince |
| Düşük can | Yakındaki rakibin canı 5 kalbin altındaysa |
| Sancak taşıma | Sancak taşıyan rakip geçince |
| Uzaktan kumanda | Takımdan biri 32 blok içinden basınca |

**Hareket etkileri (15)**

| Parça | Etki |
| --- | --- |
| Ayak kapanı | 3 saniye yerinde tutar |
| Ağ | 3 saniye çok yavaşlatır |
| Yapışkan zemin | 5 x 5 alanda 6 saniye yavaş yürüyüş |
| Buz zemin | 5 x 5 alan 10 saniye kayar |
| Kayan zemin | 8 saniye seçilen yöne sürükler |
| Çöken zemin | 3 x 3 zemin 5 saniye kaybolur, sonra geri gelir |
| Fırlatıcı | 6 blok yukarı atar |
| Savurucu | 5 blok yana iter |
| Çekici | 6 blok içindekini 2 saniye kendine çeker |
| Havaya kaldırma | 3 saniye yükseltir |
| Kapanan duvar | Seçilen açıklığı 20 saniye kapatır |
| İten duvar | 3 blok ilerleyip oyuncuyu iter |
| İnen tavan | 4 saniyede iner, altındakine 4 kalp hasar verir, sonra geri çıkar |
| Tek yönlü kapı | 20 saniye yalnız bir yönden açılır |
| Kafes | Oyuncunun çevresini 20 saniye kapatır |

**Hasar etkileri (10)**

| Parça | Etki |
| --- | --- |
| Ok yağmuru | 8 ok |
| Diken | 3 kalp hasar |
| Ateş | 5 saniye yanan 3 x 3 alan |
| Alev püskürtme | 5 blok uzağa 3 saniye alev |
| Lav akıtma | Bir blok lav, 20 saniye sonra çekilir |
| Düşen örs | 4 bloktan örs, sonra kaybolur |
| Elektrik | 2 kalp hasar, suda iki katı |
| Zehirli gaz | 4 blok alanda 6 saniye zehir |
| Donma | 5 saniye donma hasarı ve yavaşlık |
| Patlayıcı yuvası | İçine konan TNT veya yeni patlayıcıyı ateşler, patlayıcı harcanır |

**Şaşırtma etkileri (15)**

| Parça | Etki |
| --- | --- |
| Sis | 10 saniye görüş kapanır |
| Karanlık | 6 saniye karanlık etkisi |
| Flaş | 2 saniye beyaz ekran |
| Sarsıntı | 4 saniye ekran sallanır |
| Ters kumanda | 3 saniye yönler ters |
| Eşya kilidi | 2 saniye eldeki eşya kullanılamaz |
| Eşya çubuğunu karıştırma | Alt çubuktaki eşyaların yeri değişir |
| Sağırlık | 8 saniye ses duyulmaz |
| Yer işaretleme | Oyuncunun yeri 5 saniye tuzağın takımına isimsiz görünür |
| Sahte ayak sesi | Seçilen noktadan gelir |
| Sahte silah sesi | Seçilen noktadan gelir |
| Sahte patlama | Ses ve duman, hasar yok |
| Sahte oyuncu gölgesi | 5 saniye bir siluet görünür |
| Sahte çıkış | Çıkış gibi görünen, bir yere açılmayan kapı belirir |
| Fısıltı | Yalnız tetikleyen duyar |

**Bağlar (12):** redstone girişi, redstone çıkışı, gecikme (0,5-30 saniye), sayaç (2-10), sıra, rastgele seçim, ve, veya, değil, hafıza (aç kapa), tekrar (en çok 3), kablosuz bağ (16 blok).

**Kaplamalar (8):** herhangi bir blok görünümü, içinden geçilen sahte duvar, sahte zemin, sahte sandık, sahte kapı, sahte şalter, sahte meşale, görünmez.

### 18.5 Örnek tuzaklar

1. **Yem sandığı:** Sandık açma + kapanan duvar + 1 saniye gecikme + sis + ok yağmuru.
2. **İkinci kişi:** İkinci geçen kişi + çöken zemin. Takımı ikiye böler.
3. **Sessiz koridor:** Koşma sesi + ayak kapanı + yer işaretleme. Eğilerek geçen kurtulur.
4. **Fırlatma kuyusu:** Lazer teli + fırlatıcı + tavandaki çekirdekte ağ.
5. **Kaygan yol:** Yakınlık + buz zemin + redstone çıkışı, kendi TNT düzeneğine.
6. **Kaçış tuzağı:** Geri dönen kişi + tek yönlü kapı + inen tavan.
7. **Hayalet:** Bakış + sahte oyuncu gölgesi. Bağlı çekirdekte kılıç vuruşu + lav akıtma.
8. **Kumar odası:** Gizli basınç + rastgele seçim + dört farklı çekirdek.

Bu sekiz örnek 4. adımın kabul testidir.

### 18.6 Denge [V]

| Araç | Nasıl çalışır |
| --- | --- |
| Tuzak başarısı | Rakip düşer düşmez takıma "tuzağın çalıştı" haberi gider, kuran oyuncunun adıyla maç özetine yazılır. Rakip kurtulsa bile silinmez |
| Azalan etki | Aynı tuzak aynı oyuncuyu ikinci kez yakalarsa yarı etki yapar, üçüncüde etkilemez. Canlanınca sıfırlanır |
| Tutma sınırı | Kapan, ağ, ters kumanda ve eşya kilidi toplam 5 saniyeyi geçmez, sonra 15 saniye tutulamaz |
| Dolum | Her çekirdek raunt başına 3 kez çalışır, arada 20 saniye bekler. Mühendis veya atölye yeniler |

Bunlar yalnız yeni parçalar içindir. Redstone tuzaklarına dolum veya azalan etki uygulanmaz.

Kapatılan açıklar **[V]**: parçayla kapanan duvar ve kafes 20 saniyede açılır. Bağlı tuzaklar en çok 8 halka ilerler. Takım başına 256 çekirdek teknik sınırdır, puan gibi harcanmaz. Çok tuzak aynı anda çalışırsa etkiler birkaç ana yayılır. Parçalar takım arkadaşında çalışmaz, redstone herkeste çalışır. Parçalar yalnız kendi alanına konur.

---

## 19. Mekanikler

Hepsi **[K]** olarak seçildi. Sayılar aksi yazmadıkça **[V]**.

### 19.1 Kule jeneratörü

- Yeni tuzak parçalarını besler, redstone etkilenmez. Yapımda konur, konmazsa parçalar çalışmaz. Kontrol aşaması uyarır **[Y]**.
- Rakip 8 saniyede bozarsa parçalar 3 dakika kapanır. Sahibi 20 saniyede onarır. Aynı jeneratör 10 dakika içinde yeniden bozulamaz.
- Patlamayla yok olmaz **[Y]**. Çevresinde yürünebilir boşluk kalmalıdır **[Y]**.

### 19.2 İkmal sandığı

20 dakikada bir şeritte rastgele bir yere düşer. Yeri 60 saniye önceden bellidir, açmak 10 saniye sürer. Mermi veya onarım kiti taşır. Şeritteki oyuncu yapılarının üstüne iner, blok kırmaz **[Y]**.

### 19.3 Onarım kiti

5 x 5 bir deliği yapımdaki hâline 30 saniyede örer. Kullanan hasar alırsa durur. Takım aynı anda bir tane kullanır. İçinde oyuncu olan yer örülmez. Yapımdaki hâl, savaş başındaki yedektir.

### 19.4 Kuşatma topu

- Yalnız kendi alanına kurulur. Biri doldurur, biri nişan alır. Tek kişilik takımda dolum iki kat sürer.
- TNT, sis veya ateş atar, obsidyeni kıramaz.
- Dolum 20 saniye, menzil 160 blok **[Y]**. Atölyeden alınır.
- Oyuncuların redstone ile yaptığı TNT topları aynen serbesttir.

### 19.5 Kanca tabancası

Çağan "biraz OP" dedi, sınırlı hâline "önerin mantıklı" dedi **[K]**.

- Yalnız atölyeden, 40 puan. Takımda aynı anda bir tane, 3 kullanımlık.
- Menzil 12 blok. Tırmanma 3 saniye, bu sırada vurulamaz ve ateş edilemez.
- İp görünür, kılıçla kesilir, kesilince düşülür.
- Dış duvara ve arena dışına tutunamaz **[Y]**.

### 19.6 Açılır siper

Atölyeden 5 puan, yalnız şeride kurulur. 3 blok geniş, 2 blok yüksek. Mermi geçirmez, tek patlamada kırılır, 60 saniyede dağılır. Üst üste konamaz, yani kule yerine geçmez.

### 19.7 Ateşkes

Zaten verilen molanın kural hâli **[K]**. Takımlar kabul edince 5 dakika başlar, istenirse 5'er dakika uzar. Durdurmadan farkı, hareket ve tamirin serbest olmasıdır.

| Konu | Ateşkeste |
| --- | --- |
| Hasar | İki takım birbirine hasar veremez, mermi ve TNT dahil |
| Yanan TNT ve havadaki mermi | Söner, kuleye de zarar vermez |
| Karşı alan | Girilemez, içerideki oyuncu kendi üssüne döner |
| Tuzaklar | Öteki takımda çalışmaz, dolumu eksilmez |
| Yerdeki oyuncu | Süresi durur. Karşı alandaysa kendi üssüne taşınır, orada kaldırılabilir |
| Esir | Süresi durur, yerinde kalır |
| Klon | Yok olur |
| Serbest olanlar | Tamir, sandık düzenleme, atölye, canlanma |
| İkmal ve hedef sayaçları | Bütün takımlar ateşkesteyse durur |
| Bitiş | 10 saniye sayılır. Erken bitirmek isteyen 30 saniye önceden duyurur |

Bütün takımların katıldığı ateşkeste sayı sınırı yoktur. 3 veya daha çok takımda yalnız iki takımın ateşkesi raunt başına birdir, yoksa gizli ittifaka döner.

---

## 20. Klon

Çağan'ın kendi fikri. Son hâli **[K]**: envanterde duran bir eşya. Kullanınca oyuncunun sahte bir kopyası çıkar. Rakip onu gerçek oyuncu sanabilir. Tuzak var mı diye test eder, isterse saldırır gibi yapar ama hasar veremez. İki kipi vardır. Gezdiği yeri haritalar. Öldürülebilir. "çok zor olan birşey de olmamalı eğlenceli çünkü".

### 20.1 Kullanım [V]

| Tuş | Ne yapar |
| --- | --- |
| Kısa sağ tık | Klon yanında belirir, bakılan noktaya gider, en çok 32 blok |
| Basılı tutma | Menü: oraya git, bu alanda dolaş, saldırır gibi yap, geri dön, kontrol et |
| Klona bakarak sağ tık | O klonu kaldırır. Uzaktaki menüden kaldırılır |

### 20.2 Sınırlar

| Konu | Değer |
| --- | --- |
| Otomatik süre | 3 dakika 30 saniye **[K]** |
| Kontrollü süre | 2 dakika 30 saniye **[K]** |
| Kip değişirse | Toplam 3 dakika 30 saniyeyi aşmaz **[V]** |
| Aynı anda | Kişi başı 2 klon **[K]**, biri kontrol edilirken öteki görevine devam eder **[V]** |
| Bekleme | Yeni klon için 2 dakika, kişi başı **[K]** |
| Alım | Oyuncuya raunt başına 1 bedava, sonrası 8 puan, tek kullanımlık **[V]** |
| Can | 10 kalp, iyileşmez, zırhı yalnız görüntüdür **[K]** (önerildi, "mantıklı" dedi) |

### 20.3 İki kip

| Konu | Otomatik | Kontrollü |
| --- | --- | --- |
| Oyuncu ne görür | Klonun yerini, gözünden bakamaz **[V]** | Klonun gözünden bakar |
| Gerçek beden | Serbestçe oynar | Olduğu yerde savunmasız durur, rakip görür **[V]** |
| Kapı | Açamaz **[V]** | Açabilir **[V]** |
| 3 blokluk tampon | Atlayamaz **[V]** | Oyuncu atlatabilir **[V]** |
| Bitiş | Süre dolunca veya kaldırılınca | Eğilme tuşuyla çıkılır **[V]**, çıkınca hemen yok olur **[K]** |

### 20.4 Kurallar [V]

- **Beden vurulursa:** Oyuncu anında bedenine döner, klon yok olur. Lav, ateş ve tuzak hasarı da sayılır. Yere düşme ve esir kuralları bedende aynen işler.
- **Klon ölürse:** Duman olur, yere düşmez. Oyuncunun canı ve hakkı eksilmez. Öldüren hak, puan veya mermi almaz.
- **Ne öldürür:** Kılıç, ok, tuzak, TNT ve mermi. Elmas kılıçla 3 tam vuruş yeter. Mermi oyuncuyu öldüremez ama klonu öldürür: bir oyuncunun kalkanını kıracak kadar isabet klonu bitirir.
- **Klona vuran mermi** kalkan kırma ödülü vermez.
- **Tuzaklar:** Klon, oyuncunun tetiklediği her tuzağı tetikler. Yeni parçaların dolumu eksilmez, tuzak kurulu kalır. Redstone tuzağındaki TNT gerçekten patlar ve harcanır. Klon için "tuzak başarısı" yazılmaz **[Y]**.
- **Yapamadıkları:** Hasar vermek, itmek, sandık açmak, blok koymak, ikmal almak, sancak taşımak, kurtarmak, yerdekini bitirmek, jeneratör bozmak.
- **Görünüş:** Aynı zırh, eldeki eşya, yürüyüş ve ayak sesi. Kendi takımı üstünde "klon" yazısını görür. Rakip isimsiz bir oyuncu görür.
- **Ele vermemesi gerekenler:** Oyuncu listesinde ikinci kayıt çıkmaz. İstemciye ayrı bir varlık türü gibi değil, listede görünmeyen oyuncu gibi gönderilir, yoksa harita modu ayırt eder.
- **Yol bulma:** Otomatik klon yolunu saniyede en çok bir kez, 32 blok içinde arar. Yol bulamazsa veya kapalı kapıya gelirse durup etrafına bakar.
- **Sahibi ne öğrenir:** Otomatik kipte yalnız klonun yerini ve yok olduğunu görür, nedenini görmez.
- **Oyundan çıkma, ateşkes, raunt sonu:** Klon yok olur.
- **Takım sohbeti** açık kalır.

### 20.5 Keşif haritası

Haritalama isteği **[K]**: "keşif gibi ayrıca haritalandırır". Ayrıntılar **[V]**:

| Konu | Nasıl çalışır |
| --- | --- |
| Görülmüş sayılan | Klonun 16 blok çevresinde, gözüyle arasında engel olmayan yüzeyler. Duvar arkası boş kalır, camdan ötesi görünür |
| Çizilen | Oda, yol, duvar, kapı, merdiven, sandık, su, lav |
| Tuzaklar | Kapladığı sıradan blok gibi. Sahte duvar da duvar görünür |
| Klon yok olunca | Harita kalır, yok olduğu yere işaret konur, nedeni yazılmaz |
| Rakip oyuncular | Hiç gösterilmez |
| Kule değişirse | Kendiliğinden yenilenmez |
| Raunt arası | Soluk çizilir, eski harita yanıltabilir |
| Maç sonu | Silinir |

Harita takımın ortak malıdır, kat kat açılır (4 blokluk katlar **[Y]**). Sunucu çizer, istemciye yalnız görülen kısım gider.

---

## 21. Savaş atölyesi

Çağan geniş tutulmasını istedi: "savaş atölyesi ... bunun gideri var gibi. puanla mermi vs özel eşya mantıklı geldi" **[K]**. Tablolar **[V]**.

Her eylem takımın ortak kasasına savaş puanı yazar. Puan üsteki atölyede harcanır. Bu puan tuzak kurmak için gerekmez, tuzak puanı istenmedi.

| Eylem | Puan |
| --- | --- |
| Rakip öldürmek | 10 |
| Tuzakla yere düşürmek | 8 (o kişi sonra ölürse +2, toplam 10 **[Y]**) |
| Arkadaşını kaldırmak veya künyesini getirmek | 5 |
| Esir kurtarmak | 10 |
| İkmal sandığını açmak | 10 |
| Jeneratör bozmak | 8 |
| Rakip sancağını getirmek | 15 |
| Her 2 dakika, bütün takımlara | 1 |

| Raf | Ürün ve fiyat |
| --- | --- |
| Cephane | Şarjör 3, 16 ok 2, 8 özel ok 4, 8 TNT 4, itici veya sis bombası 5, ateş 6, büyük TNT 12 |
| Destek | 8 altın elma 6, açılır siper 5, demir set 8, kalkan dolumu 4, onarım kiti 10, hızlı kaldırma çantası 8, zırh tamiri 10 |
| Taktik | Klon 8, ek tuzak parçası 4, bir tuzağın dolumu 6, sahte ayak sesi 5, jeneratör yedeği 12, şeride sahte ikmal sandığı 10, rakiplerin yerini 10 saniye isimsiz görme 15 |
| Büyük | Kuşatma topu 60, top mermisi 10, kanca 40, kuleyi 60 saniye patlamadan koruma 70, bir canlanma hakkı 80 |

Ürün açıklamaları **[Y]**: özel ok, vurduğunu 5 saniye işaretler veya 3 saniye yavaşlatır, alırken seçilir. Hızlı kaldırma çantası bir kaldırmayı 2 saniyeye indirir. Zırh tamiri giyilen seti yarıya kadar onarır. Jeneratör yedeği bozulan jeneratörü bir kez hemen açar.

**Geliştirme yolu:** Takım her rauntta üç yoldan birini seçer. Birinci basamak 25, ikinci 50 puan, raunt bitince sıfırlanır.

| Yol | 1. basamak | 2. basamak |
| --- | --- | --- |
| Kale | Jeneratör onarımı 10 saniye | Onarım kiti iki kat hızlı |
| Saldırı | Şarjör 2 puan | Kuşatma topu iki kat hızlı dolar |
| Dayanma | Zırh tezgâhı iki kat hızlı | Kaldırma 3 saniye |

**Fark büyümesin diye:**

- Geride olan takım eylemlerden yarım kat fazla puan alır.
- Canlanma hakkı raunt başına bir kez, yalnız havuz yarının altındaysa alınır.
- Büyük rafın öteki ürünleri de raunt başına birer tanedir, top mermisi hariç.
- Harcanmayan puanın en çok 30'u sonraki raunda geçer.
- Elmas set, elytra ve yasaklı eşya satılmaz.
- Aynı oyuncuyu 2 dakika içinde yeniden öldürmek puan kazandırmaz.

---

## 22. Teknik kararlar

### 22.1 Sürüm ve yükleyici

Çağan'ın verdiği serbestlik **[K]**: Forge olabilir, güncel sürüm olsun, bilgisayar kaldırsın, zorunlu olmadıkça başka mod olmasın, modu herkes kurabilir. Seçim: **NeoForge 26.3, Java 25 [V, plan onaylandı]**.

26 Aralık 2026'da görülen durum:

| Seçenek | Durum | Iris ve Sodium | Sonuç |
| --- | --- | --- | --- |
| NeoForge 26.3 | Kararlı, 26.3.0.119 (2 Aralık 2026) | Var | **Seçilen** |
| Forge 26.3 | Önerilen, 66.1.13 (18 Aralık 2026) | Yok | Yedek |
| NeoForge 26.4.1 | Yalnız beta (21 Aralık 2026) | Var | Kararlı olunca düşünülür |
| Paper eklentisi | Çalışır | İstemciden bağımsız | Yeni silah, menü, sınır çizgisi için yetersiz |

- Neden NeoForge: ekran görüntülerinde Iris kullanılıyor. Iris ve altındaki Sodium, Forge'u desteklemiyor.
- Minecraft 26.4, 8 Aralık 2026'da çıktı. Devam eden bir maç varken sürüm değiştirilmez.
- Iris, Sodium ve Simple Voice Chat zorunlu değildir, ama bozulmamalıdır **[Y]**.

### 22.2 Modüller [V]

| Modül | İçinde ne var | Kural |
| --- | --- | --- |
| `core` | Takım, aşama makinesi, bölge geometrisi, izin kararı, havuz, süreler, kalkan, puan, tuzak zinciri mantığı | Minecraft sınıfı içermez, düz Java, birim testli |
| `neoforge` | Olay bağlama, blok denetimi, konum denetimi, kayıt, ağ, komut, eşya, blok, varlık | `core`a sorar, kuralı kendisi yazmaz |
| `client` | Menü, ekran bilgisi, sınır çizgisi, isim gizleme, zırh rengi, silah görünümü | Karar vermez, yalnız gösterir |

Kurallar oyun sürümünden ayrı durduğu için yeni sürüme geçiş kolaylaşır. Süreler `core` içinde maç saatine (tick) bağlanır, duvar saatine değil. Böylece durdurma oylaması ve ateşkes tek yerden çözülür **[Y]**.

### 22.3 Kuralı uygulayan üç katman [V]

1. **Olaylar:** koyma, kırma, kullanma, kova, ışınlanma, patlama, piston, sıvı.
2. **Tek noktadan blok denetimi:** Arena içindeki her blok değişikliği son bir kapıdan geçer. Olayı atlayan yolları da yakalar.
3. **Konum denetimi:** Her tick, oyuncu izinli bölgede mi diye bakılır. İzinsiz ani yer değişimi geri alınır.

İzin kararı tek işlevden çıkar: `kim, nerede, hangi eylem, hangi aşama -> izin veya neden kodu`. Aynı neden kodu ekrana ve ihlal kaydına gider.

Kullanılacak NeoForge olayları (belgeden okundu, **derlenerek denenmedi**, 26.3'te adını doğrula): `EntityTeleportEvent`, `ExplosionEvent.Start` ve `Detonate`, `PistonEvent.Pre`, `BlockEvent.BreakEvent`, `EntityPlaceEvent`, `FluidPlaceBlockEvent`.

### 22.4 Gizleme [V]

- **Yapım:** Rakip alanın parçaları istemciye gönderilmez. Alan, parça sınırına hizalıdır (bölüm 6.2).
- **Savaş:** Altı yüzü de kapalı bloklar taş olarak gönderilir. Komşusu açılınca gerçeği gönderilir.
- **Tuzak:** Çekirdek yerine kapladığı blok gönderilir. Blok varlığı verisi, seçilen blok adı ve kırma parçacığı da kaplamaya uyar.
- **Klon:** Listede görünmeyen oyuncu olarak gönderilir.
- **Ölü izleyici:** Kamera sunucudan kilitlidir. İstemciye izlenen oyuncunun aldığından fazlası gitmez.

### 22.5 Yedek ve kayıt [V]

- Yapımda 10 dakikada bir, her raunt başında ve sonunda yedek alınır.
- Yalnız değişen bölümler kaydedilir, arka planda yazılır.
- Kayıt önce geçici dosyaya yazılır, sonra eskisinin yerine konur. Yarım kalan yazma eski kaydı bozmaz.
- Geri yükleme bütün takımların onayıyla, tek takımın alanı veya bütün arena için yapılır.
- Sandık içi, tuzak ayarı ve oyuncu durumu da yedeğe girer **[Y]**.
- Geri yükleme öncesi son hâlin de yedeği alınır **[Y]**.

### 22.6 Başarım

Sunucu Çağan'ın bilgisayarında, ayrılan bellek 4-8 GB **[K]**. Başlangıç önerisi 6 GB **[V]**. Oyun da aynı bilgisayarda açıksa ona ayrıca yaklaşık 4 GB gerekir.

| Konu | Hesap (ölçülmedi) |
| --- | --- |
| 2v2 arena | Yaklaşık 2 milyon blok, bellekte 2-4 MB |
| 8 takımlı arena | Yaklaşık 7 milyon blok, yaklaşık 10 MB |
| 12 saatlik yapım | 72 yedek, hepsi tam olsa bile 300 MB altı |
| Kurulum | En çok iş yer altını doldurmak, 2v2 için yaklaşık 1,1 milyon blok |
| 8 kişide 16 klon | Sunucu zamanının yüzde 4'ünün altı |

**Hedef [V]:** 8 oyuncu ve aynı anda 200 TNT ile oynanabilir kalmak. Çok sayıdaki patlama birkaç tick'e yayılır, patlamadan düşen blok eşyaları kapatılır. Kabul ölçüsü: ortalama tick 50 ms altında, patlama anındaki en uzun duraklama 500 ms altında **[Y]**.

### 22.7 Derleme ortamı

- 26 Aralık 2026'da kullanılan bulut ortamından NeoForge, Maven Central, Gradle ve Mojang adreslerinin hepsi 403 döndü. Mod orada derlenemedi. Senin ortamında farklı olabilir, önce dene.
- Kullanılan yol: derleme ve otomatik testler depodaki GitHub Actions'ta, oyun içi deneme Çağan'ın bilgisayarında.
- `core` yalnız JDK ile derlenir, her ortamda test edilebilir.
- PR ve sürüm araçlarının kendiliğinden atıf satırı eklemesine dikkat et (bölüm 1, madde 1).

### 22.8 Bilinen teknik tuzaklar

1. Oyunun kendi tick dondurması oyuncuları durdurmaz. Durdurma oylaması oyuncuyu ayrıca kilitlemelidir.
2. Hasar sonrası dokunulmazlık süresi, seri mermide isabetleri yutabilir.
3. Yanan TNT'nin sahibi oyuncu çıkınca kaybolmamalı. Sahip, oyuncu kimliği ve takım olarak saklanır.
4. Yatak ve canlanma çapasının patlayıp patlamaması bulunduğu boyuta bağlıdır (çapa Nether dışında, yatak Nether ve End'de patlar). Arena ayrı boyutta olduğu için ikisini de özellikle dene.
5. Çevrimdışı oyuncunun arena yedeğiyle geri dönen durumu, oyuncu dosyasıyla çelişmemeli.
6. Envanter koruma açıkken de künye ve sancak düşmeli.

---

## 23. Veri modeli [Y]

Bu bir öneridir. 1. adımda kod başka adlar seçtiyse koddaki adlar geçerlidir.

| Nesne | Alanlar |
| --- | --- |
| `Match` | kimlik, aşama, raunt no, raunt hedefi, kural profili, takımlar, arena, maç saati, durum (oynanıyor, durdu, ateşkes), kayıt sürümü |
| `Team` | kimlik, ad, renk, oyuncular, bölge, havuz, havuz tavanı, puan, yükseltme yolu ve basamağı, hazır mı, elendi mi, çekildi mi |
| `PlayerState` | oyuncu kimliği, takım, rol, durum, son konum, can, kalkan, kalkan kilidi bitişi, bu canda düştü mü, koruma bitişi, klon hakkı, son öldürülme zamanları |
| `Arena` | boyut, başlangıç noktası, takım sayısı, boy, bölgeler, duvar durumu |
| `Region` | tür, sahip takım, en küçük ve en büyük köşe |
| `RuleProfile` | yasak grupları, tek eşya istisnaları, bütün ayarlar, kilitli mi |
| `TrapCore` | konum, sahip takım, kuran oyuncu, tetik, etkiler, bağlar, kaplama, kalan dolum, bekleme bitişi, oyuncu başına yakalama sayısı |
| `Clone` | sahip, kip, görev, can, kalan süre, konum, görülen yüzeyler |
| `ScoutMap` | takım, hedef takım, kat, görülen kareler, raunt no, kayıp işaretleri |
| `Captive` | esir, tutan takım, zindan, kalan süre |
| `CarriedObjective` | tür (künye, sancak), sahip, taşıyan, konum, süre |
| `Vote` | tür (hazır, durdurma, ateşkes, eşya izni, geri yükleme, çekilmiş sayma), başlatan, takım oyları, bitiş |
| `Backup` | zaman, neden, değişen bölümler, oyuncu durumları |
| `MatchLogEntry` | maç saati, tür, oyuncu, takım, konum, neden kodu, kimler görebilir |

`PlayerState.durum` değerleri: `ALIVE`, `DOWNED`, `CARRIED`, `CAPTIVE`, `DEAD`, `CONTROLLING_CLONE`. Çevrimdışı olmak ayrı bir bayraktır, durumu değiştirmez.

Geçişler:

- `ALIVE -> DOWNED` can bitti, bu canda ilk kez, takım tek kişilik değil, ayakta arkadaş veya hak var.
- `ALIVE -> DEAD` can bitti, yukarıdaki şart yok.
- `DOWNED -> ALIVE` kaldırıldı. `DOWNED -> DEAD` süre doldu, bitirildi veya vazgeçti. `DOWNED -> CARRIED` esir alındı.
- `CARRIED -> CAPTIVE` zindana kondu. `CARRIED -> DOWNED` taşıyan düştü, öldü veya bıraktı, kalan süreyle sürer.
- `CAPTIVE -> ALIVE` kurtarıldı. `CAPTIVE -> DEAD` süre doldu.
- `DEAD -> ALIVE` hak kullanıldı veya künye getirildi.
- `ALIVE <-> CONTROLLING_CLONE` kontrol başladı veya bitti.

Bir hak kazancı her zaman tek bir olaydan doğar: `DEAD` durumuna geçiş. Yere düşmek tek başına hak vermez, puan verebilir.

---

## 24. Eşya ve blok listesi [Y]

Mod kimliği önerisi: `kulesavasi`. Depoda farklıysa oradaki geçerlidir.

| Tür | Kimlikler | Adım |
| --- | --- | --- |
| Zırh | `team_helmet`, `team_chestplate`, `team_leggings`, `team_boots` (elmas gücünde, takım renginde, üretilemez) | 1 |
| Bloklar | `arena_wall` (kırılmaz), `team_line` (alan çizgisi) | 1 |
| Üs blokları | `armor_bench` (zırh tezgâhı), `dungeon_marker` (zindan işareti), `banner_stand` (sancak yeri) | 3 |
| Görev eşyaları | `team_banner`, `dog_tag` (künye) | 3 |
| Tuzak | `trap_core`, `trap_wrench` (bağlama aleti), `trap_dummy` (kukla), `trap_remote` (kumanda), 80 parça: `trigger_*`, `move_*`, `damage_*`, `trick_*`, `link_*`, `cover_*` | 4 |
| Jeneratör | `tower_generator` | 4 |
| Patlayıcı | `big_tnt`, `push_bomb`, `smoke_bomb`, `fire_bomb`, `tower_piercer` | 4 |
| Silah | `pistol`, `rifle`, `shotgun`, `sniper` | 5 |
| Mermi | `pistol_mag`, `rifle_mag`, `shotgun_shells`, `sniper_mag`, `ammo_rack` (üs rafı) | 5 |
| Atölye | `workshop`, `special_arrow_mark`, `special_arrow_slow` | 6 |
| Destek | `repair_kit`, `fast_revive_kit`, `shield_refill`, `generator_spare` | 6 |
| Araç | `siege_cannon`, `siege_shell`, `grapple_gun`, `pop_cover`, `clone_device`, `supply_crate`, `fake_supply_crate`, `watchtower_point` | 6 |

Kendi eşyalarımız yasak listesine de girebilmeli, grup olarak kapatılabilmelidir.

---

## 25. Komutlar, menüler, ekran

### 25.1 Menüler

Ana kullanım menüdendir **[V]**. Komut kısayoldur **[Y]**.

| Menü | Kim | Ne yapar |
| --- | --- | --- |
| Maç kurma | Kurucu | Takım sayısı, arena boyu, raunt sayısı, kural profili |
| Takım seçme | Herkes | Takım, renk, raunt başında rol ve silah |
| Kurallar | Herkes görür, kurucu değiştirir | Yasaklar ve ayarlar, savaşta kilitli |
| Eşya sor | Herkes | Yasak eşya için rakiplerden izin ister |
| Hazır | Takım | Hazır oyu, kontrol sonucu |
| Canlanma | Ölen | Canlan, bekle, izlenecek arkadaşı değiştir |
| Oylama | Herkes | Durdurma, ateşkes, geri yükleme, çekilmiş sayma |
| Tuzak | Takım | Parça takma, bağlama, deneme, tümünü yenileme |
| Atölye | Takım | Raf, geliştirme yolu |
| Klon | Oyuncu | Görev menüsü, keşif haritası |
| Kurucu araçları | Kurucu | Durdur, devam et, oyuncu taşı, geri yükle. Savaşta bütün takımların onayıyla |
| Maç özeti | Herkes | Öldürmeler, kaldırmalar, atılan TNT, en etkili tuzak, ihlaller, kayıt |

### 25.2 Ekran bilgisi [V]

Aşama, takımın hak sayısı, yaşayan sayısı, kalkan, mermi, takım puanı. Rakibin hak sayısı görünür, puanı görünmez **[Y]**. Sınır çizgilerini yalnız isteyen görür.

### 25.3 Komutlar [Y]

Ana komut `/kule`. Eski `/cyteam` ve `/cyregion` alışkanlığı için `/kule takim` ve `/kule bolge` aynı işleri yapar.

| Komut | Yetki | İş |
| --- | --- | --- |
| `/kule` | herkes | Menüyü açar |
| `/kule yardim` | herkes | Komut listesi |
| `/kule takim kur <ad> <renk>` | kurucu | Takım kurar |
| `/kule takim katil <ad>` / `ayril` / `liste` / `bilgi [ad]` | herkes | Yalnız lobide değişir |
| `/kule arena kur <takım sayısı> [kucuk, orta, buyuk]` | kurucu | Arenayı kurar |
| `/kule arena tanit` | kurucu | Eski arenayı iki köşeyle tanıtır |
| `/kule bolge goster [sure]` / `gizle` | herkes | Sınır çizgisi, yalnız kendisine |
| `/kule bolge liste` / `bilgi` / `devret` | liste ve bilgi herkes, devret kurucu | Bölge işleri |
| `/kule hazir` / `hazir iptal` | herkes | Hazır oyu |
| `/kule canlan` | ölen | Hak kullanır |
| `/kule vazgec` | yerdeki, hapisteki | Bir hakla canlanır |
| `/kule durdur` / `devam` | herkes, oylamayla | Durdurma |
| `/kule ateskes [takım]` | herkes, oylamayla | Ateşkes |
| `/kule sor <eşya>` | herkes | Eşya izni ister |
| `/kule yedek al` / `liste` / `yukle <no>` | kurucu, savaşta oylamayla | Yedek |
| `/kule ayar <anahtar> [değer]` | kurucu | Ayar, savaşta kilitli |
| `/kule profil kaydet` / `yukle <ad>` | kurucu | Kural profili |
| `/kule kayit` | herkes | Maç kaydı, görme hakkına göre |

Kurucu, maçı kuran veya sunucu yetkilisi olan oyuncudur.

---

## 26. Ayarlar ve başlangıç değerleri

Anahtar adları **[Y]**, değerlerin kaynağı ilgili bölümdeki etikettir. Süreler saniye.

```toml
[match]
rounds = 0                       # 0 = bitir diyene kadar
time_limit = 0                   # 0 = yok, plan gereği yok
battle_countdown = 10

[arena]
area_length = 51
area_width = 83
area_size_5plus = 48
strip_width = 15
middle_wall_thickness = 2
outer_wall_height = 64
middle_wall_height = 96
build_flight_ceiling = 90
underground_depth = 100
surface_y = 40
buffer = 3
weather = false                  # hava hep açık

[build]
hide_enemy_chunks = true
backup_interval = 600
backup_on_round_edges = true

[bans]                           # true = yasak
teleport = true
unbreakable_blocks = true
op_explosions = true             # kristal, yatak, çapa, wither
elytra_totem = true
mace = true
wind_charge = true
enchanted_golden_apple = true
ender_chest = true
strong_blocks = false            # obsidyen, netherit serbest
diamond_armor_crafting = true
ask_requires_all_teams = true

[respawn]
pool_per_player = 3              # en kalabalık takım x bu sayı
kill_reward = 1
kill_reward_behind = 2
pool_cap = "start"
repeat_kill_window = 120
spawn_protection = 5
auto_respawn_when_wiped = 60
objective = true                 # Hedef Karakolu
idle_objective_reward = 2
idle_objective_hold = 30
keep_inventory = true
iron_set_if_no_armor = true

[downed]
combat_time = 30
trap_time = 180
revive_time = 5
revive_hearts = 3
finish_time = 5
per_life = 1
invulnerable = true
fire_grace_after_revive = 5
solo_teams = false

[captive]
enabled = true
hold_time = 300
rescue_time = 5
rescue_hearts = 3

[last_stand]
enabled = true
duration = 60

[objectives]
dog_tag_time = 120
banner_reward = 2
banner_steal_time = 5
banner_return_time = 600
scouting_enabled = true

[armor_bench]
chestplate_repair_time = 600

[leave]
strict_mode = false
strict_body_time = 30
return_protection = 3
pause_vote = "all_teams"
resume_countdown = 5

[names]
hide_enemy_nametags = true
show_in_tab = true
show_in_death_messages = true

[spectate]
teammates_only = true
outsiders = "off"                # off veya strip_only, bütün takımların onayıyla

[shield]
points = 100
min_break_time = 4
break_slow_time = 4
break_max_heart_loss = 2
bullet_health_floor_hearts = 3
rebreak_lock = 20
regen_delay = 8
regen_time = 10
reveal_time = 4
armor_wear_percent = 1
special_shot_cooldown = 25
sniper_per_team = 1
kill_ammo_reward = 1             # şarjör

[ammo]
rack_interval = 300
rack_max = 3
start_magazines = 2

[explosives]
tnt_power = 4
big_tnt_power = 6
big_tnt_per_round = 4
fire_per_round = 8
smoke_time = 20
tower_piercer = false
drop_blocks = false

[traps]
charges_per_round = 3
charge_gap = 20
hold_limit = 5
hold_immunity = 15
chain_max = 8
cage_open_after = 20
redstone_prison_give_up = 120
max_cores_per_team = 256
friendly_trigger = false

[generator]
sabotage_time = 8
outage = 180
repair_time = 20
immunity = 600

[supply]
interval = 1200
notice = 60
open_time = 10

[repair_kit]
size = 5
time = 30

[grapple]
range = 12
uses = 3
climb_time = 3
per_team = 1

[cover]
width = 3
height = 2
lifetime = 60

[truce]
duration = 300
end_countdown = 10
early_end_notice = 30
partial_truces_per_round = 1

[clone]
auto_time = 210
controlled_time = 150
max_total = 210
per_player = 2
cooldown = 120
free_per_round = 1
price = 8
hearts = 10
command_range = 32
map_range = 16
uses_trap_charge = false

[workshop]
behind_multiplier = 1.5
carry_over_max = 30
passive_points = 1
passive_interval = 120
respawn_price = 80
respawn_only_below_half_pool = true
```

Atölye fiyatları ve silah tablosu ayrı veri dosyalarında tutulur, kodda sabit yazılmaz.

---

## 27. Yapım adımları

Sıra **[V]**, onaylanan plandaki sıradır. Her adımın sonunda oynanabilir sürüm çıkar ve birlikte denenir.

### 1. adım: Temel oyun (ayrı çalışmada sürüyor)

- **Kapsam:** Takımlar, arena kurucu (2-4 takım), bölgeler, aşamalar, kırma ve koyma kuralları, patlayıcı sahibinin izlenmesi, başlangıç sandığı, takım renginde set, isim gizleme, ölünce izleme, çıkıp dönme.
- **Kapsam dışı:** Yere düşme, esir, silah, tuzak parçası, atölye, klon, otomatik yedek, rakip parçalarının gönderilmemesi.
- **Ara çözümler [Y]:** Havuz 3. adımda gelir, o zamana kadar takım başına basit bir hak sayısı yeter. Otomatik yedek 2. adımda gelir, o zamana kadar elle yedek komutu bulunmalı ve Çağan'a uzun bir yapıma 2. adımdan önce başlamaması söylenmelidir.
- **Bitti sayılır:** Eski eklentinin işini yapar ve 2v2 maç baştan sona oynanır.
- **Testler:**
  1. Bölüm 7.2 tablosunun her hücresi için `core` birim testi.
  2. Tampon sınırı: alanın 3 blok dışına rakip koyamaz, 4. bloğa koyar.
  3. Piston, fırlatıcı, akan su ve lav rakip alana blok sokamaz.
  4. Kendi alanından atılan TNT rakip kuleyi kırar, rakip alanda çakmak çalışmaz.
  5. Orta duvar savaş başında kalkar, raunt sonunda geri gelir.
  6. Rakibin ismi açıkta, duvar arkasında ve eğilirken görünmez, arkadaşınki görünür.
  7. Ölen yalnız arkadaşının gözünden bakar, serbest kameraya geçemez.
  8. Çıkıp dönen aynı yer, can ve eşyayla başlar. Son yaşayanı çıkan takım elenmez.
  9. Yetkisiz oyuncu bölge veya ayar değiştiremez.
  10. 200 TNT aynı anda patlatılıp süre ölçülür, sonuç yazılır.

### 2. adım: Güvenli yapım

- **Kapsam:** Rakip parçalarını göndermeme, kapalı blokları taş gösterme, tam yasak listesi, kontrol taraması, eşya sorma, otomatik yedek ve geri yükleme, adil oyun kuralları, maç kaydı.
- **Kapsam dışı:** Can sistemi, yeni eşyalar.
- **Bitti sayılır:** Çökertilen sunucu kuleleri kaybetmez, x-ray rakibi göstermez.
- **Testler:**
  1. Yapım sırasında sunucu zorla kapatılır, açılınca en çok 10 dakikalık iş kaybolur, sandıklar yerindedir.
  2. Yedek yazılırken kapatılır, bir önceki yedek açılır.
  3. İstemciye giden paketlerde rakip alandan parça, oyuncu veya ses yoktur.
  4. Savaşta kapalı duvar içi bloklar taş görünür, duvar kırılınca doğru görünür.
  5. Kontrol, sandık içindeki sandıkta (shulker) yasaklı eşyayı bulur ve yalnız sahibine gösterir.
  6. Savaşta `/gamemode` ve `/give` çalışmaz, konsoldan kullanılırsa herkese duyurulur.
  7. Gizlemenin sunucu yüküne etkisi ölçülür.
  8. Ender incisi, nakarat, portal, elytra, totem, topuz, katman kayası ve end kristali çalışmaz. Topuz ayardan açılınca çalışır.

### 3. adım: Uzun savaş

- **Kapsam:** Canlanma havuzu, yere düşme, esir, zindan, zırh tezgâhı, son direniş, künye, sancak, Hedef Karakolu, durdurma oylaması, rauntlar, tamir, maç özeti.
- **Kapsam dışı:** Roller ve keşif (6. adım), silah, tuzak parçası. Tuzakta 3 dakika kuralı burada TNT ve redstone için de çalışır.
- **Bitti sayılır:** 3 rauntluk maç elle müdahale olmadan tamamlanır.
- **Testler:**
  1. 3v2'de iki takım da 9 hakla başlar, havuz 9'u aşmaz.
  2. Aynı kişiyi 2 dakika içinde ikinci öldürme hak vermez.
  3. Yerdeki oyuncu lav, TNT, düşme ve kılıçtan hasar almaz. Kalkınca 3 kalbi vardır.
  4. Aynı canda ikinci düşüş ölümdür. Tek kişilik takımda yere düşme olmaz.
  5. Yerdeyken, esirken ve taşırken çıkılır, süreler doğru durur ve sürer.
  6. Esir 5 dakikada ölür, hak doğru takıma gider.
  7. Durdurmada TNT, ok, ateş, redstone ve süreler donar, devamda aynı andan sürer.
  8. Kimse ayakta değil ama hak varken 60 saniyede biri canlanır.
  9. Raunt arasında kule, hasar, sandık ve üstteki eşya kalır, havuz sıfırlanıp yeniden dolar.

### 4. adım: Tuzak ve patlayıcı

- **Kapsam:** Çekirdek, 80 parça (iki grup hâlinde: önce tetikler, hareket ve bağlar, sonra hasar, şaşırtma ve kaplamalar), deneme kipi, tek düğmeyle yenileme, denge kuralları, kule jeneratörü, yeni patlayıcılar.
- **Kapsam dışı:** Tuzak puanı ve dedektör (hiçbir zaman), atölyeden parça satışı (6. adım).
- **Bitti sayılır:** Sekiz örnek tuzak kurulur, rakip bunları sıradan blok görür, tuzak öldürmesi doğru takıma yazılır.
- **Testler:**
  1. Bölüm 18.5'teki sekiz örnek kurulur ve çalışır.
  2. Rakibin bilgisayarına giden veride çekirdek izi yoktur (blok, blok varlığı, isim, ses).
  3. Aynı oyuncuda etki yarıya, sonra sıfıra iner, canlanınca döner.
  4. Tutma etkileri toplam 5 saniyede keser, 15 saniye yeniden tutmaz.
  5. Zincir 8 halkada durur, kendine bağlı döngü sunucuyu kilitlemez.
  6. Deneme sonrası alan önceki hâline birebir döner.
  7. Jeneratör bozulunca parçalar durur, redstone sürer.
  8. 256 çekirdekli takımda ortalama tick ölçülür.

### 5. adım: Silahlar

- **Kapsam:** Dört silah, kalkan, mermi, üs rafı, özel atışlar, sesler, sade modeller, denge denemesi.
- **Kapsam dışı:** Atölyeden mermi satışı (6. adım), yeni silah türleri.
- **Önce sorulacak:** Silah ve merminin nasıl verileceği (bölüm 16.5).
- **Bitti sayılır:** Mermi tek başına kimseyi öldürmez, kalkan 4 saniyeden önce kırılmaz.
- **Testler:**
  1. `core` testi: dört oyuncu aynı anda ateş etse de ilk isabetten 4 saniye geçmeden kırılma yok.
  2. Can hiçbir durumda mermiyle 3 kalbin altına inmez, 3 kalpten az canı olan mermiden can kaybetmez.
  3. Kırılmadan sonra 20 saniye ikinci kırılma yok.
  4. Bölüm 16.4'teki isabet sayıları yakın ve uzakta tutar.
  5. Mermi cam dahil blok kırmaz, duvardan geçmez.
  6. Deneme maçında bir öldürmenin ortalama süresi ölçülür. Hedef bugünkü yaklaşık 5 dakikaya yakın, 2 dakikanın altına inerse silah zayıflatılır **[Y]**.

### 6. adım: Yeni mekanikler

- **Kapsam:** İkişer üçer gruplar hâlinde. Önerilen sıra **[Y]**: (a) atölye, ikmal sandığı, onarım kiti; (b) roller, keşif, ateşkes; (c) klon ve keşif haritası, açılır siper; (d) kuşatma topu, kanca.
- **Kapsam dışı:** Bölüm 30'daki seçilmeyen fikirler.
- **Bitti sayılır:** Seçilenlerle 2v2 maç dengeli biter. Ölçü **[Y]**: üç deneme maçında aynı mekanik tek başına sonucu belirlemez.
- **Testler:**
  1. Puan tablosu doğru yazılır, geride olana 1,5 kat verilir, 30'dan fazlası devretmez.
  2. Canlanma hakkı raunt başına bir kez ve havuz yarının altındayken alınır.
  3. Klon hasar veremez, 10 kalple ölür, ölünce hak ve puan vermez.
  4. Klon rakibin listesinde, harita modunda ve isim etiketinde ayırt edilmez.
  5. Kontrol ederken bedene vurulunca oyuncu aynı anda bedenine döner.
  6. Otomatik 3:30, kontrollü 2:30, toplam en çok 3:30 sürer. Kişi başı 2'den fazlası çıkmaz.
  7. Klonun tetiklediği tuzağın dolumu eksilmez. Haritada tuzak sıradan blok görünür.
  8. Kanca dış duvara tutunmaz, ip kesilince düşürür.
  9. Ateşkeste hiçbir yolla hasar geçmez, bitişte tuzaklar yeniden çalışır.
  10. Onarım kiti oyuncunun üstüne blok koymaz.

### 7. adım: Genişletme

- **Kapsam:** 5-8 takım yerleşimi, şeridi gören seyirci, kule arşivi ve ayrı dünyada gezme.
- **Bitti sayılır [Y]:** 8 tek kişilik takım bir raundu tamamlar, arşivlenen kule ayrı dünyada gezilir.

---

## 28. Riskler

| Risk | Etki | Önlem |
| --- | --- | --- |
| Minecraft sık güncelleniyor | Mod yeni sürümde çalışmaz | Maçlar bitene kadar 26.3'te kalınır, `core` sürümden bağımsızdır |
| Büyük patlama, sunucu ve oyun aynı bilgisayarda | Takılma | Patlama yayılır, 1. adımda ölçülür |
| Silah dengesi kâğıt üstünde | Savaş kısalır veya silah işe yaramaz | En az birkaç deneme maçı, bütün sayılar ayarda |
| Kapsam çok büyük | Hiç bitmeyen iş | Adımlar büyütülmez, her yenilik kapatılabilir |
| Kule kaybı | 6-12 saatlik emek gider | 2. adım, uzun yapımdan önce biter |
| Kapalı blok gizleme pahalı olabilir | Sunucu yükü | 2. adımda ölçülür, gerekirse yalnız sağlam bloklara ve tuzaklara uygulanır |
| Başka mod eklenirse | Kurallar o modu tanımaz | Bu plan yalnız kendi modumuzu kapsar |
| Olay adları denenmedi | Kod derlenmez | İlk iş, 26.3 belgesinden doğrulamak |

---

## 29. Açık sorular

Hiçbiri bugünkü işi durdurmaz. İlgili adıma gelince Çağan'a sorulur. Cevap gelmezse "şimdilik" sütunu geçerlidir.

| No | Soru | Şimdilik | Adım |
| --- | --- | --- | --- |
| 1 | Durdurma oylamasında bütün takımlar mı, çoğunluk mu? | Her takımın bir oyu var, hepsi isterse | 3 |
| 2 | Silah nasıl verilecek? | Tabanca ve seçilen bir uzun silah, bölüm 16.5 | 5 |
| 3 | Mermi rafı ne kadar versin? | 5 dakikada bir şarjör, en çok 3 | 5 |
| 4 | Rollerin ve keşfin sayıları uygun mu? | Bölüm 14.5 | 6 |
| 5 | Silah modellerini Çağan mı yapacak? | İlk sürüm sade model | 5 |
| 6 | Yakın sohbet (Simple Voice Chat) klon ve gizli yapımda ses sızdırır mı? | Yapımda takım kanalı kullanılması önerilir | 2 |
| 7 | Eski arenalar taşınacak mı, yenileri mi kurulacak? | Yeni arena, isteyen iki köşeyle tanıtır | 1 |
| 8 | Esir alma ve sancak 4 tek kişilik takımda nasıl olsun? | Tek kişilik takımda yere düşme olmadığı için esir de olmaz, sancak çalışır | 3 |

### 29.1 Onaylanan varsayımların kısa listesi

Çağan planı bunlarla onayladı, istediği an değiştirebilir: tamirde duvarın geri gelmesi, arena yükseklikleri ve ayrı dünya, obsidyen ve netheritin sınırsızlığı, rüzgâr topu ile büyülü altın elma ve Ender sandığı yasağı, sorulan eşyada bütün rakiplerin kabulü, dövüşte 30 saniye yerde kalma, savaşta kendi alanını tamir, 5-8 takım yerleşimi, ihlale ceza verilmemesi, kişi başı bir sandık, zırhsız canlanana demir set, başlangıçta büyü olmaması, esirde 5 dakika, son direniş değerleri, tezgâh hızı, isimlerin Tab ve ölüm mesajında yazması, silah aksiyon kuralları, sabit üs görüntüsü, dışarıdan izleyici olmaması, altı adil oyun kuralı, durdurma oyu, öldürünce bir şarjör, yerdekini 5 saniye bekleyerek bitirme, tuzak denge araçları, lav ve suyu boş kovayla alma, atölye fiyatları, klonun tuzağı harcamaması, ateşkes ayrıntıları.

---

## 30. Sunulup seçilmeyen fikirler

Plana girmez. Çağan isterse sonradan eklenir.

| Fikir | Nasıl çalışırdı |
| --- | --- |
| Gizli görevler | Her takım raunt başında gizli bir görev alır |
| Yer dinleyici | Yer altında yakındaki kazma ve patlama sesinin yönünü gösterir |
| Gözcü kuşu | 45 saniye uzaktan uçurulur, tek vuruşta düşer, isim ve tuzak göstermez |
| Düello | İki takım kabul ederse şeritte 1v1 |
| Casus kılığı | 30 saniye rakip renginde görünme |
| Tünel matkabı | 3 x 3 tüneli hızlı ve gürültülü açar |
| Gömülü hazine | Her raunt şeridin altında puan ve mermi |
| Projektör | Işığında duran rakibi isimsiz işaretler |
| İntikam puanı | Seni öldüreni öldürünce ek puan |

---

## 31. Kaynaklar

Hepsine 26 Aralık 2026'da bakıldı. Sürüm bilgileri hızla eskir, yeniden bak.

| Konu | Adres |
| --- | --- |
| NeoForge sürümleri | https://mcreference.com/loaders/neoforge/versions |
| Forge 26.3 sürümleri | https://files.minecraftforge.net/net/minecraftforge/forge/index_26.3.html |
| Iris desteklenen yükleyiciler | https://modrinth.com/mod/iris |
| Sodium desteklenen yükleyiciler | https://modrinth.com/mod/sodium |
| Minecraft 26.4 ve Java 25 | https://minecraft.wiki/w/Java_Edition_26.4 |
| Patlama güçleri ve blok direnci | https://minecraft.wiki/w/Explosion |
| Sunucu bellek önerisi | https://hosthavoc.com/blog/minecraft-server-ram-requirements |
| Oyuncu bilgisayarı bellek önerisi | https://windowsreport.com/?p=1503022 |
| Eski eklenti | https://github.com/CaYatur/minecraft-teams-plugin |

---

## 32. Sözlük

| Terim | Anlamı |
| --- | --- |
| Havuz | Takımın ortak canlanma hakkı sayısı |
| Şerit | İki takım alanı arasındaki boş bölge |
| Tampon | Takım alanının çevresindeki 3 blok |
| Kalkan (silah) | Yalnız mermiyi durduran 100 puanlık koruma |
| Çekirdek | Tuzak parçalarının takıldığı blok |
| Dolum | Bir çekirdeğin rauntta kaç kez çalışabileceği |
| Künye | Ölenden düşen, onu bedava geri getiren eşya |
| Sancak | Kuledeki bayrak, çalınınca hak kazandırır |
| Kule delici | Tek sağlam bloğu kıran, kapalı gelen patlayıcı |
| Parça (chunk) | Oyunun dünyayı gönderdiği 16 x 16 blokluk sütun |
| Tick | Oyunun saat vuruşu, saniyede 20 |

---

## 33. Karar günlüğü

Çağan'ın 26 Aralık 2026'da söyledikleri, Türkiye saatiyle. Bir kuralın nedeni anlaşılmazsa buraya bak.

| Saat | Ne söyledi veya neyi onayladı | Bölüm |
| --- | --- | --- |
| 19:19 | Atıf satırı yasak. Önce birlikte plan. Eski eklenti, oyunun anlatımı, eski kural kitabı, yasaklar, 2-8 takım, gizli yapım, geniş kapsam | 1, 2, 7, 8 |
| 19:22 | Ortak canlanma havuzu, eylemle hak, aynı kulelerle birden çok raunt | 5, 14.1 |
| 19:23 | Uzun sürmesi iyi, kule yapımı 6-12 saat | 3 |
| 19:25 | Kulelerde tuzak var, ateşli silah da eklensin, oyun uzun sürsün | 16, 18 |
| 19:26 | Hazır silah modu olmaz, kendi silahlarımız, güçlü ama dengeli | 16 |
| 19:30 | Forge olabilir, son sürüm, başka mod yok, kendi bilgisayarı 4-8 GB, herkes kurar, kazanma, malzeme, havuz önerisi uygun | 5, 14.1, 22 |
| 19:31 | Bir ölüm 5 dakika sürüyor, silah bunu saniyeye indirmesin ama silah gibi olsun | 16 |
| 19:34 | Yere düşen hak harcamadan kaldırılır. 2 elmas set, elmas set yapmak yasak, demir serbest, başlangıç sandığı | 12, 14.2 |
| 19:36 | Rakip alanda kılıç ve yay serbest, alan kuralları eklentideki gibi, yeni patlayıcı eklensin, set kopyalamanın anlamı, topuz yüzde 90 yasak | 7, 8, 12, 17 |
| 19:38 | Zırh tezgâhı, esir, takım seti, son direniş kabul. Rakip ismi görünmesin | 12, 13, 14 |
| 19:40 | Arena 51 uzunluk, 14'ten fazla boş alan, duvar, 83 genişlik | 6 |
| 19:41 | Silahta seçimi bize bıraktı: uzun ama aksiyon dolu. 4-8 GB sunucunun payı. Alanlar biraz geniş olabilir | 6, 16, 22.6 |
| 19:43 | Dış duvar 52 veya biraz yüksek, orta duvar daha yüksek, yer altı 100 | 6 |
| 19:47 | Ölen yalnız takım arkadaşını izler. Kurallı sistem kavgayı ve hileyi önlesin | 10, 15 |
| 19:52 | Oyundan çıkmada esneklik | 11 |
| 19:54 | Envanter koruma açık, yağma yok | 14.1 |
| 20:02 | Ek fikirler kabul, daha çok mekanik. Redstone sürsün, birleştirilen gizli tuzak parçaları gelsin | 14.5, 18 |
| 20:04 | Tuzak puanı ve dedektör olmasın, tuzak düşürsün, yerde hasar yok, parça sayısı artsın | 18 |
| 20:05 | Tuzakta yerde kalma 3 dakika | 14.2 |
| 20:07 | Jeneratör, ikmal, onarım kiti, atölye, kuşatma topu kabul. Kanca biraz güçlü. Şeritten kule dikip atlamak serbest | 7, 19, 21 |
| 20:09 | Kancanın sınırlı hâli mantıklı, başka mekanik istedi | 19.5 |
| 20:11 | Klon fikri: gerçek oyuncu sanılsın, tuzak denesin, hasar veremesin | 20 |
| 20:13 | Açılır siper, ateşkes ve eğlenceli olay seçildi, yağmur gibi olmasın | 19 |
| 20:14 | Arena olayları tamamen çıksın. Atlama kulesi yalnız ortadaki boş alanda | 4, 7 |
| 20:15 | Klon envanterde bir eşya olsun. **Gerisi onaylandı** | 20 |
| 20:16 | Klon sınırlı veya puanla olsun ama zor bulunmasın | 20, 21 |
| 20:17 | Otomatik ve kontrollü klon, çıkınca yok olsun. Kişi başı 2 | 20 |
| 20:18 | Kontrollü 2:30, otomatik 3:30, haritalasın, öldürülebilsin | 20 |
| 20:19 | 10 kalp, görüntü zırh, iyileşmeme "mantıklı". Bu dosyayı istedi | 20 |

## 0.8.0 Güncellemesi

- **Silah & FPS Sistemi:** 4 silah için çok parçalı 3B taktik modeller, ADS/dürbün animasyonları, geri tepme, şarjör yenileme animasyonu, çok katmanlı gerçekçi OGG sesler, ölümcül kalkan-sonrası can hasarı, kafadan vuruş bonusu, alt-sol kompakt kalkan HUD'u ve silah elde değilken gizlenen cephane HUD'u.
- **Arena & Orta Bölge:** 31 blokluk geniş tarafsız şerit, kırılmaz zemin katman kayası merkez çizgisi, yenilenmiş mimari orta duvar ve 16×16 bekleme platformu, kuzeyde Orta Sığınak ve güneyde Gözetleme Kulesi yan kanatları, dış duvara içten blok yerleştirme ve arena dışında serbest yürüyüş.
- **Hedefler & Sandıklar:** Sıfırlanmayan çekişmeli (tug-of-war) basılı tutarak sandık/kule/sığınak ele geçirme mekaniği.
- **Özel TNT'ler:** Kullanım sınırı kaldırıldı, tam vanilya ateş/kızıltaş/fırlatıcı fiziği ve TNT topu fırlatma itkisi eklendi, CS2 tipi 10 blokluk hacimsel beyaz sis bulutu (körlük efekti olmadan), büyütülmüş patlama/itme/alev/gedik efektleri ve Savaş Atölyesi'nde satın alınabilir Kule Delici TNT.
- **Onarım Kiti (10×10×10):** Bloğa veya patlamış hava boşluğuna sağ tıklayarak 10×10×10 alanı onarma, eldeyken 3B çerçeve önizlemesi ve canlı onarım ilerleme HUD çubuğu.
- **Klon & POV Kontrolü:** Klon cihazı aktif klon varken silinmez (kısa sağ tık yönlendirir, Shift+sağ tık klon POV'a girer/çıkar, basılı tutma komut menüsünü açar, klon bitince tüketilir); 1. şahısta kafa kırpılması giderildi, 1:1 akıcı WASD+eğilme+zıplama, klon gözünden yakın dövüş saldırısı ve üstte KLON KONTROLÜ HUD'u eklendi.
- **Resim Panosu:** 1×1–8×8 boyutlanabilir, URL veya yerel dosyadan (SSRF korumalı, 1024px / 2MB sınırlı) özel resim yükleme bloğu.
- **Kurallar, Menü & Görseller:** 3–8 takım otomatik oluşturma, varsayılan kapalı iksir yasağı, oylamayla eşya yasaklama/kaldırma, aktif maçta F3+F4/F3+N oyun modu kilidi, ghost-block tırmanma koruması, Savaş Atölyesi sekme/ekran kırpılması düzeltmesi, K-menü Eşya Rehberi + tüm eşya ipuçları, H tuşuyla savaş HUD aç/kapat, Türkçe mod listesi düzeltmesi ve haç/artı simgesi içermeyen modern taktik askeri zırh dokuları.
