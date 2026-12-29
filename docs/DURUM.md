# Durum

Bu dosya, işi devralacak kişi içindir. Tasarımın tamamı `docs/PLAN.md` dosyasında.

## Şu an

Planın yedi adımı da (temel oyun, güvenli yapım, uzun savaş, tuzaklar, silahlar, atölye ve klon, 5-8 takım ve arşiv) bitti ve `main` dalında. Son sürüm 0.10.0, ayrıntısı dosyanın sonunda. Bütün otomatik denemeler geçiyor, gerçek oyuncularla henüz oynanmadı.

| Parça | Yer | Durum |
| --- | --- | --- |
| Kurallar, geometri, maç aşamaları, yasak listesi, oylama, kayıt dosyası | `core` | Bitti, 83 birim testi geçiyor |
| Blok kapısı, olaylar, yasaklar (`Bans`), hile engeli (`FairPlay`) | `rules`, `mixin` | Bitti, sahte oyuncularla denendi |
| Gizleme (`Veil`): yapımda rakip parçası hiç gitmez, savaşta kapalı bloklar taş gider | `game`, `mixin` | Bitti, sahte oyuncuya giden paketlerle denendi |
| Yedek ve arşiv (`Snapshots`, `Backups`) | `game` | Bitti: 10 dakikada bir, raunt başı ve sonu, takım veya bütün arena geri yükleme |
| Uzun savaş: canlanma havuzu, yere düşme, esir, künye, sancak, durdurma, raunt (`BattleField`, `Posts`, `Hands`) | `game`, `rules`, `core` | Bitti, `LongBattle` ile denendi |
| Tuzaklar: çekirdek (`TrapCoreBlock`, `TrapCoreBlockEntity`), 80 parça (`core/trap/Part`), etkiler (`TrapEffects`), geçici bloklar (`TempBlocks`), deneme (`Trial`), patlayıcılar (`Blasts`), jeneratör | `trap`, `core/trap` | Bitti, `TrapBattle` ile denendi |
| Silahlar ve mermi kalkanı (`Guns`, `core/gun/BulletShield`), göstergesi `GunHud`, mermi rafı | `gun`, `core/gun`, `client` | Bitti, `GunBattle` ile denendi |
| Atölye (`Shop`), ikmal ve gözetleme (`Supplies`), onarım (`Repairs`), top, kanca, siper | `war`, `core/shop` | Bitti, `WarBattle` ile denendi |
| Klon (`CloneEntity`, `Clones`), keşif haritası (`ScoutMap`), yönetme (`CloneControl`) | `clone`, `client` | Bitti, `WarBattle` ile denendi |
| 5-8 takımlı yerleşim (`ArenaLayout`), dışarıdan izleyen (`Outsiders`), arşivin gezildiği dünya (`Museum`, `kulesavasi:archive`) | `core`, `game` | Bitti, `ManyBattle` ile denendi |
| Kontrol taraması (`Scan`), maç kaydı (`MatchLog`), menü sayfaları (`Pages`) | `game` | Bitti |
| Denemeler | `src/itest` | Sunucuda 105 denetim, ardından `devam` 96 ve `savas` 94, istemcide 35 denetim |

Sonraki iş: gerçek oyuncularla deneme ve denge. Silah, puan, tuzak ve süre sayılarının hepsi ayarlardadır. Planda olup yapılmayan tek şey `/kule arena tanit` (eski arenayı tanıtma, **[Y]**), yerine iki köşeyle bölge (`/kule bolge`) kullanılır.

Bilinen hata yok. Ölçüm (GitHub makinesinde): sekiz takımlı arşiv kurulurken en uzun tick 63 ms, orta arena 3-4 saniyede kuruluyor. Yedek alınırken en uzun tick 9 ms. Rakip parçasını hazırlamak parça başına 2 ms. 200 TNT aynı anda patlayınca en uzun tick 0,45 saniye. 256 tuzak çekirdeği ortalama 2 ms.

Yedeklerin yeri: sunucu klasöründe `kulesavasi-yedek/<dünya>/yedekler` (en çok 100, eskisi silinir) ve `arsiv` (hiç silinmez). İçerik `parcalar` altında ortaktır, aynı parça bir kez saklanır. Biçim sürümlüdür (`Snapshots.Index.version`). 0.1.0'da kalan arenalar ilk açılışta `eski-arena-N` adıyla arşivlenir.

Yalnız gerçek oyuncularla görülebilecekler:

- Gerçek internet gecikmesiyle sınırdan geri alınma ve köprü kurma hissi.
- Arkadaşın isminin duvar arkasından ve eğilirken okunması. Rakibin gizlenmesi açıkta denendi.
- Görünüş: set, menü ve pano çiziliyor ve eksik doku yok, ama resimlere insan gözüyle bakılmadı.
- 4 GB bellekle saatler süren maç.
- Silah dengesi: bir öldürmenin gerçek süresi (hedef yaklaşık 5 dakika), puan fiyatları ve tuzakların gücü.
- Klonun rakibi ne kadar kandırdığı. Rakibe oyuncu türüyle gittiği ve listede görünmediği denendi.
- Iris, Sodium veya Simple Voice Chat ile birlikte çalışma.

## Kodun mantığı

- `core` Minecraft bilmez. Bütün izin kararları `RuleEngine` içindedir, NeoForge tarafı yalnız sorar.
- Dünyayı değiştiren her yol sonunda `Level.setBlock` ve `destroyBlock` kapısından geçer (`LevelMixin`, `WorldGuard`). Kapı, işi kimin yaptığını `Context` yığınından öğrenir. Yeni bir eşya veya patlayıcı eklerken sahibini `Context` ile bildirmek yeter.
- Maçın durumu `GameState` olarak dünya klasöründeki `durum.json` dosyasına yazılır, eskisi `.eski` adıyla durur.
- `Veil.filter` oyuncuya giden her paketi görür. Rakibin yerini ele veren yeni bir paket eklenirse oraya da yazılır.
- Oyuncunun maç öncesi eşyası ve yeri `ModAttachments.OUTSIDE` içinde saklanır, maç kapanınca geri verilir.
- Maç saati ilerledikten hemen sonra olaylar işlenir (`GameService.tick`), silah dağıtımı ondan sonra gelir. Sıra bozulursa verilen eşya envanter temizliğinde silinir.
- Arşiv dünyasında görüntü asıl arenadaki koordinatlarına kurulur. `Traps`, `Veil` ve öteki maç kodları yalnız `WorldGuard.isArena` dünyasına bakar, yeni bir blok varlığı eklerken bunu unutmayın.
- Arena ayrı bir boyuttadır (`kulesavasi:arena`). Her yeni arena bir öncekinin 1024 blok yanına kurulur.

## Derleme ve deneme

- `./gradlew :core:test` kural testleri, `./gradlew build` mod dosyası (`build/libs`).
- `./gradlew runItestServer -Pitest=mac` sahte oyuncularla baştan sona 2v2, sonunda sunucuyu çökmüş gibi kapatır. Ardından `-Pitest=devam` aynı dünyada kaldığı yerden sürdürür, bölgeleri, yedeği, dört takımlı arenayı, uzun savaşı ve tuzakları dener.
- `./gradlew runItestServer -Pitest=savas` ayrı bir dünyada silahları, atölyeyi, klonu, sekiz takımlı raundu ve arşiv gezisini dener.
- `./gradlew runItestServer -Pitest=istemci` ve ayrı pencerede `./gradlew runItestClient` gerçek oyun penceresiyle menüyü, panoyu, isimlikleri ve set renklerini dener. Resimler `run/itest-client/resimler/screenshots` içine düşer.
- Sonuç, çalışma klasöründeki `sonuc.txt` dosyasında `TAMAM` veya `HATA` ile başlar.
- Java 25 gerekir. NeoForge, Mojang ve Maven adreslerine erişim yoksa derleme ve denemeler GitHub Actions'ta yapılır ("Derle ve dene"). Mod dosyası ve resimler orada çalışmanın sayfasından indirilir.

## GitHub Actions'ta çalışmak

- `derle.yml` her göndermede üç işi yan yana yürütür. `derle`: birim testleri, mod dosyası, sahte oyuncularla `mac` ve `devam`. `savas`: silahlar, atölye, klon, sekiz takım, arşiv. `istemci`: sanal ekranda gerçek oyun penceresi, bütün menü sayfaları, eşyalar ve klon yönetimi. `main` dalına gönderme çalıştırmaz, iş kendi dalında yeşil olunca `main` ileri alınır.
- Yalnız `.md` değişen gönderme çalıştırma başlatmaz. Aynı dala yeni gönderme, süren çalışmayı iptal eder, sonucu gerekiyorsa bekleyin.
- `taslak.yml` elle başlatılır, sürüm taslağını hazırlar. Yayımlamak Çağan'ın işidir.
- Sonuç, iş günlüğünde `DENEME` ile başlayan satırlardadır: `geçti`, `KALDI`, `ölçüm`. Günlük `gh api repos/CaYatur/KuleSavasi/actions/jobs/<iş>/logs` ile okunur.
- Çekme isteği açmayın, dala gönderin.
- `ariza` dalı ara sıra çıkan bir deneme hatasını aramak içindi, içinde yeni bir şey yok, silinebilir.

## Öğrenilenler ve tuzaklar

- 26.3 adları eskilerden farklıdır: `Identifier`, `EntityTypes`, `net.minecraft.util.TriState`, `ModConfig.Type.LOCAL`, `InputConstants.KEY_K`, `minecraft.gui.setScreen`, `extractRenderState`, `Blocks.CONCRETE.red()`. Bilinmeyen bir ad için en iyi kaynak NeoForge deposunun 26.3.x dalındaki yamalar ve testlerdir.
- Yeni sunucunun beyaz listesi varsayılan olarak açıktır. Deneme sunucusunda `src/itest/server.properties` kapatır.
- Sahte oyuncu (`Bot`) her tick `markClientLoaded` demeli ve ışınlanma paketini yanıtlamalıdır. Yoksa oyun onu hâlâ yüklenen oyuncu sayar ve hiç hasar vermez. Yanıtı paket gönderilirken değil sonraki tick'te ve her tick'te yalnız bir tur verin, yoksa sunucu sonsuz döngüye girip günlüğü doldurur.
- Alan sahibinin döktüğü su kendi tamponunda 7 blok yayılır. Sıvı denemelerini birbirinden uzak kurun, yoksa biri ötekini yanıltır.
- Deneme dünyasını elle değiştirmek için `KuleItest.put` kullanın, doğrudan `setBlock` kapıya takılır.
- Sahte oyuncunun görüş uzaklığı varsayılan olarak 2 parçadır, `Bot.join` 8 yapar.
- Özelliği olmayan bir bloğun `BlockState.CODEC` kaydı düz yazıdır, bileşik değildir. `TempBlocks` bu yüzden sarmalayarak yazar.
- Tek eşyanın NBT kaydında `count` yazılmaz.
- `mac` denemesi sunucuyu bilerek `halt` ile öldürür. `devam` ancak ondan sonra çalışır.
- Oyun penceresi sanal ekranda OpenGL yerine Vulkan ile açılır. Günlükteki GLX, ses ve anlatıcı hataları zararsızdır.

## Çalışma kuralı

Commit, sürüm notu ve dosyalarda ortak yazar veya atıf satırı bulunmaz.

## 0.8.1 Güncellemesi

- **Silah & FPS Sistemi:** 4 silah için çok parçalı 3B taktik modeller, ADS/dürbün animasyonları, geri tepme, şarjör yenileme animasyonu, çok katmanlı gerçekçi OGG sesler, ölümcül kalkan-sonrası can hasarı, kafadan vuruş bonusu, alt-sol kompakt kalkan HUD'u ve silah elde değilken gizlenen cephane HUD'u.
- **Arena & Orta Bölge:** 31 blokluk geniş tarafsız şerit, kırılmaz zemin katman kayası merkez çizgisi, yenilenmiş mimari orta duvar ve 16×16 bekleme platformu, kuzeyde Orta Sığınak ve güneyde Gözetleme Kulesi yan kanatları, dış duvara içten blok yerleştirme ve arena dışında serbest yürüyüş.
- **Hedefler & Sandıklar:** Sıfırlanmayan çekişmeli (tug-of-war) basılı tutarak sandık/kule/sığınak ele geçirme mekaniği.
- **Özel TNT'ler:** Kullanım sınırı kaldırıldı, tam vanilya ateş/kızıltaş/fırlatıcı fiziği ve TNT topu fırlatma itkisi eklendi, CS2 tipi 10 blokluk hacimsel beyaz sis bulutu (körlük efekti olmadan), büyütülmüş patlama/itme/alev/gedik efektleri ve Savaş Atölyesi'nde satın alınabilir Kule Delici TNT.
- **Onarım Kiti (10×10×10):** Bloğa veya patlamış hava boşluğuna sağ tıklayarak 10×10×10 alanı onarma, eldeyken 3B çerçeve önizlemesi ve canlı onarım ilerleme HUD çubuğu.
- **Klon & POV Kontrolü:** Klon cihazı aktif klon varken silinmez (kısa sağ tık yönlendirir, Shift+sağ tık klon POV'a girer/çıkar, basılı tutma komut menüsünü açar, klon bitince tüketilir); 1. şahısta kafa kırpılması giderildi, 1:1 akıcı WASD+eğilme+zıplama, klon gözünden yakın dövüş saldırısı ve üstte KLON KONTROLÜ HUD'u eklendi.
- **Resim Panosu:** 1×1–8×8 boyutlanabilir, URL veya yerel dosyadan (SSRF korumalı, 1024px / 2MB sınırlı) özel resim yükleme bloğu.
- **Kurallar, Menü & Görseller:** 3–8 takım otomatik oluşturma, varsayılan kapalı iksir yasağı, oylamayla eşya yasaklama/kaldırma, aktif maçta F3+F4/F3+N oyun modu kilidi, ghost-block tırmanma koruması, Savaş Atölyesi sekme/ekran kırpılması düzeltmesi, K-menü Eşya Rehberi + tüm eşya ipuçları, H tuşuyla savaş HUD aç/kapat, Türkçe mod listesi düzeltmesi ve haç/artı simgesi içermeyen modern taktik askeri zırh dokuları.

## 0.8.2
- **Creative + Tamirde Anında Onarım Kiti:** Onarım Kiti Kule Savaşı Creative sekmesine eklendi; yapımda sandık/depo/huni stoklaması engellenir ve savaşa geçerken envanterden temizlenir. Tamir aşamasında (`BUILD`, raunt > 1) 10×10×10 hasarlı alan anında onarılır.
- **Harita Dışı Hasarsız Dönüş:** Maç sürerken harita dışına çıkan oyuncular yere değdiğinde (veya zemin altına düştüğünde) 0 can kaybıyla kendi takım doğma noktasına ışınlanır.
- **Karakol & Gözetleme Kulesi Puan Ödülleri:** Ele geçirmede anlık +15 puan ve elde tuttukça ekstra pasif puan gelir.
- **Ayarlanabilir Kule Delici TNT Fiyatı & Kişi Başı Can Hakkı:** Kule Delici TNT fiyatı (`explosives.breach_tnt_price`, varsayılan 150) ve kişi başı başlangıç can hakkı (`respawn.pool_per_player`, varsayılan 2) K menüsü ve `/kule ayar` üzerinden ayarlanabilir.
- **Rakip Onaylı Puan Komutu:** `/kule puan iste <miktar>` rakip takımdan 1 oyuncunun onayıyla (`/kule evet` / K → Oylamalar), rakip boşsa anında puan verir.
- **Sahte İkmal Sandığı Patlama & Alev Yenilemesi:** Tetiklendiğinde gerçek blok patlaması, yerde gerçek alevler ve özel `INFERNO_FLAME` alev/kor dalgası çıkarır.
- **Tabanca / Pompalı Düşüş Hasarı:** Atılma/sıçrama sırasındaki düşüş hasarı koruması kaldırıldı.
- **Resim Panosu 32×32 + Gelişmiş Çoklu Çözücü:** Maksimum pano boyutu 32×32 bloka yükseltildi (Shift+tık ±4), `ImageIO + LWJGL STBImage` çözücüsü, WebP tespiti ve 2 MB otomatik ölçekleme eklendi.
- **FPS Silah, 3. Şahıs & HUD Düzeltmeleri:** Şarjör dolum yüzdesi `-1 / 5 * 5 == 0` hatası giderilerek sol-tık ateş, sağ-tık ADS ve boş alt çubuk sorunu çözüldü; 3. şahıs silah açısı yatay hizalandı, ince CS nişangâhı ve eksik dil anahtarları (`kulesavasi.lines.watch.neutral` vb.) tamamlandı.
- **Arşivden Devam Et (Gez'den Ayrı):** Yanlışlıkla bitirilen maçlar için arşiv kayıtlarında tam maç durumu (takımlar, puanlar, haklar, raunt, aşama, kurallar) saklanır; `K → Arşiv` menüsündeki ayrı **Maça devam et** düğmesi veya `/kule arsiv devam <kayıt>` komutu ile maç kaldığı yerden devam ettirilebilir.
- **Hedef Karakolu Savaş Başından Açık:** Hedef Karakolu artık `BATTLE` başlar başlamaz ele geçirilebilir (kilitli beklemez).

## 0.10.0: silahların yenilenmesi (`main` dalında)

Silahların bugünkü mantığı burada anlatıldığı gibidir; yukarıdaki silah satırları eskidir.

- **Modeller tek yerden:** `tools/silah/silahlar.py` tanımlar, `python3 tools/silah/uret.py` hem birinci şahıs modelini (`gunmodel/*.txt`) hem eşya modelini (`models/item/gun_*.json`) hem dokuyu yazar. Üretilen dosyaları elle değiştirme. Efekt dokuları `efekt.py`, sesler `ses.py` (numpy ve ffmpeg ister, `sounds.json` da oradan yazılır). Hiçbir ses veya doku başka oyundan alınmadı.
- **Çekirdek hesaplar (`core/gun`):** `FireClock` küsuratlı atış saati (sunucu 2 tick erken gelen atışı kabul eder), `SpreadModel` gerçek sapma (sunucu ve nişangâh aynı hesabı kullanır), `RecoilPattern` tepme deseni, `ReloadTimeline` doldurma anları (sunucunun sesi ve istemcinin eli aynı anı kullanır).
- **Sunucu (`Guns`):** Mermi `kulesavasi:bullet` hasar tipidir ve darbe sonrası korumaya takılmaz. Saçmalar `Strike` içinde hedef başına toplanır. Atış sesini, alevi ve çarpma efektini sunucu üretmez; `KIND_SHOT_FX` ve `KIND_BULLET_HOLE` olaylarını yollar.
- **İstemci:** `GunAnimator` her karede bir çalışır (tetik, tepme, nişan, doldurma saati). `GunPose` girdiden poz üretir ve Minecraft'a bağlı değildir. `GunViewmodelRenderer` çizer, `Hands` elleri kaplamadan boyar, `GunFx` ses, kovan, duman, mermi izi ve çarpma üretir.
- **Yalnız gerçek oyunda görülebilecekler:** seslerin kulağa nasıl geldiği, tepmenin eldeki hissi, 60 kare ve üstünde akıcılık, internet gecikmesinde atışın hissi, Iris veya Sodium ile görünüş.
- **Denemeler:** `ClientItest` 11 silahı elde çizer, 10'unu gerçek tetikle ateşler ve mermi hızını ölçer. `GunBattle` M4'ün dakikada 660 attığını ve her merminin işlediğini denetler.
- **Karar bekleyenler:** eklentilerin fiyatı, kalkan kırıldıktan sonra merminin ne kadar öldürücü olacağı, dürbünde nefes tutma, başkalarının doldurma hareketi.

## Raunt sonu gösterisi (`raunt-sonu-gosterisi` dalında, `main`'e alınmadı)

Son ölümden sonra 18 saniyelik nükleer bomba ve 30 saniyelik kazanan sahnesi oynar, ardından eski raunt sonu akışı (sonuç, sayaç, tamir) başlar.

- **Harita güvende:** patlama sunucuda yoktur. Hiçbir blok, sandık, varlık veya eşya değişmez. Yıkıntı (`client/show/Ruin`) yalnız oyuncunun bilgisayarındaki dünya kopyasına yazılır, eski blok ve gök ışığı saklanır, sahne başlarken geri konur. Oyun kapanırsa kopya da gider, bir sonraki girişte sunucudan gerçek harita gelir.
- **Sunucu:** `game/Show` saati tutar, izleyenleri arenanın 110 blok üstünde izleyici kipinde bekletir. Yerleri ve kipleri `show_seat` ekinde oyuncuyla birlikte saklanır; çıkan, düşen veya sunucusu kapanan oyuncu girişte yerine konur. Raunt arası sayaç gösteri bitene kadar durur (`holdsClock`). Yeni raunda geçmek, maçı kapatmak veya yedek yüklemek gösteriyi hemen kapatır. Elle bitirilen maçta gösteri olmaz.
- **Kurallar:** `core/show`: `ShowClock`, MVP ve ödüller (`Awards`, puan ağırlıkları orada), danslar (`Dance`), hazır müzikler (`Tune`), yüklenen müziğin biçimi (`Clip`, 32 kHz ADPCM, en çok 45 saniye ve 1,4 MB), tempo bulma (`Beat`). Verilen hasar artık `Stat.DAMAGE` ile sayılır (onda bir can olarak saklanır).
- **İstemci:** `client/show`. `NukeScene`, `StageScene`, `DancePose`, `ShowHud` ve `RuinShape` Minecraft bilmez; `tools/gosteri` içindeki önizleyici bunları oyunsuz çizer. Oyuna bağlayanlar: `ShowClient` (paketler, saat, kamera, tuşlar, sesler), `ShowRenderer`, `Puppets` (kazananların görüntüsü, kendi görünümü ve zırhıyla), `Ruin`, `ShowSound`, `MusicLibrary`, `MusicScreen`. Karışımlar: `CameraMixin`, `HumanoidModelMixin`, `EntityRenderDispatcherMixin`.
- **Sesler ve dokular** `tools/gosteri/muzik.py` ve `doku.py` ile üretilir, dışarıdan alınmış dosya yoktur. Dosyalar `sounds.json`'a yazılmaz, `ShowSound` doğrudan okur.
- **Müzik seçimi:** K menüsü, Müziğim. Altı hazır müzik veya oyuncunun kendi MP3, OGG, WAV dosyası. Dosya oyuncunun bilgisayarında çözülür, sunucuya yalnız `Clip` parça parça gider ve özetiyle denetlenir. Ötekilere savaş sürerken azar azar dağıtılır; gösteri başladığında birine ulaşmamışsa onda hazır müzik çalar. Dünya klasöründe `kulesavasi/muzik`, istemcide `kulesavasi-onbellek/muzik`.
- **Ayarlar:** `show.enabled`, `show.bomb_seconds` (10-40), `show.stage_seconds` (10-90), `show.custom_music`. Müzik sesi, başkalarının müziğini kapatma ve patlama ışığını kısma her oyuncunun kendi ayarıdır.
- **Komutlar (kurucu):** `/kule gosteri dene` yalnız isteyene, `/kule gosteri oynat` biten rauntta herkese, `/kule gosteri gec` atlar. Oyuncular zıplama tuşunu basılı tutarak atlama oyu verir, herkes isterse sahne atlanır.
- **Sahnede olmayanlar:** çevrimdışı takım arkadaşı sahneye çıkmaz. Berabere bitende sahneye takımına bakılmadan rauntta en çok iş yapanlar çıkar.
- **Denemeler:** `RoundShowTest`, sunucuda `-Pitest=gosteri` (`ShowBattle`: harita blok blok ve sandık sandık, eşya, yer, kip, çıkma ve dönme, atlama), istemcide `ClientItest.show`. Öteki denemelerde gösteri kapalıdır (`KuleItest` başında), yoksa raunt sonu süreleri tutmaz.
- **Yeni ses veya dans eklemek:** müzik `muzik.py` içine, adı `Tune`'a; dans `Dance` ve `DancePose` içine, çevirisi `kulesavasi.dance.*`.
- **Durum:** derleme, sunucu ve istemci denemeleri geçti: harita (4,7 milyon hücre), sandıklar, eşya, yer, kip ve istemcideki gök ışığı gösteriden sonra aynı. Sesler çalındı ama kulakla dinlenmedi, oyun içindeki görüntüye insan gözüyle bakılmadı (önizleyicinin resimlerine bakıldı).
- **Birleştirirken:** `KuleItest` başındaki deneme adları listesinde ve `derle.yml` döngüsünde `gosteri` kalmalı, `SHOW_ENABLED.set(false)` satırı bütün eski denemeler için gereklidir.
