# Kule Savaşı

Takımların birbirini görmeden kule kurup sonra savaştığı NeoForge modu. Minecraft 26.3, NeoForge 26.3.0.119, Java 25.

Planın yedi adımı da bu depoda: temel oyun, güvenli yapım, uzun savaş, tuzaklar, silahlar, atölye ve klon, 5-8 takım ve arşiv. Tasarımın tamamı [docs/PLAN.md](docs/PLAN.md), kodun durumu [docs/DURUM.md](docs/DURUM.md) dosyasında.

## Kurulum

Mod hem sunucuda hem herkesin oyununda aynı sürümde olmalı.

**Oyuncular**

1. NeoForge sitesinden 26.3.0.119 kurucusunu indirip açın, **Install client** seçin.
2. Oyunu bir kez NeoForge profiliyle açıp kapatın.
3. `kulesavasi-*.jar` dosyasını `.minecraft/mods` klasörüne koyun.

**Sunucu**

1. Java 25 kurun (`java -version` 25 göstermeli).
2. Boş bir klasörde kurucuyu açıp **Install server** seçin.
3. `user_jvm_args.txt` dosyasına bellek sınırını yazın, örneğin `-Xmx6G`.
4. `run.bat` dosyasını bir kez çalıştırın, `eula.txt` içindeki sözleşmeyi okuyup kabul ediyorsanız `eula=true` yapın.
5. `kulesavasi-*.jar` dosyasını `mods` klasörüne koyup `run.bat` ile açın.
6. Sunucu penceresine `op OyuncuAdi` yazın. Arena kurmak ve maçı yönetmek için yetkili olmak gerekir.
7. Yeni sunucu varsayılan olarak yalnız beyaz listedekileri alır. Her arkadaş için `whitelist add OyuncuAdi` yazın.

## İlk 2v2

Her şey **K** tuşundaki menüden yapılır, `/kule` komutu da aynı menüyü açar.

1. Herkes menüden takımına girer (`/kule takim katil kirmizi`).
2. Yetkili arenayı kurar (`/kule arena kur 2 orta`). Birkaç saniye sürer.
3. Yetkili maçı başlatır (`/kule basla`). Herkes yaratıcı modda kendi alanına geçer.
4. Kulenizi kurun, savaşta gerekecek eşyayı sandıklara koyun. Yapımdaki envanter savaşa geçmez.
5. İsterseniz doğma yerinizi (`/kule dogus`) ve başlangıç sandığınızı (`/kule sandik`) durduğunuz yere alın.
6. Herkes **Hazırım** deyince (`/kule hazir`) 10 saniye sayılır, orta duvar iner, savaş başlar.
7. Canı biten yere düşer, arkadaşı yanında durup kaldırır. Beklemek istemeyen `/kule vazgec` der. Ölen izler ve hak varsa menüden canlanır (`/kule canlan`).
   Sırtında esir veya sancak taşıyan bırakmak için `/kule birak`, tuzakta sıkışan `/kule cekil`, savaşı oylamayla durdurmak için `/kule durdur` ve `/kule devam` kullanır.
8. Bir takım bitince yetkili aynı kulelerle yeni raunt açar (`/kule yeniraunt`) veya arenayı kapatır (`/kule kapat`). Kapatınca herkes eski yerine ve eşyasına döner.

Yapımda 10 dakikada bir kendiliğinden yedek alınır, ayrıca **K** menüsündeki Yedekler sayfasından veya `/kule yedek al` ile elle alınır. Yedekler ve hiç silinmeyen arşiv sunucu klasöründeki `kulesavasi-yedek` içindedir.

## Savaş araçları

| Ne | Nasıl |
| --- | --- |
| Silah | Yapımda **K** menüsündeki Silahlar sayfasından seçilir (`/kule silah rifle`, `shotgun`, `sniper`). Savaş başında tabanca, seçilen silah ve iki şarjör gelir. Sağ tık ateş, **R** doldurur, **V** özel atış. Mermi rafı üstedir |
| Tuzak | Yaratıcı menüdeki tuzak çekirdeğini koyup sağ tıklayın, tetik ve etki seçin, Dene düğmesiyle kendi üstünüzde deneyin. Güçlü parçalar jeneratör ister |
| Atölye | Üsteki savaş atölyesine sağ tıklayın. Puan öldürmeyle, kaldırmayla, sandıkla ve zamanla gelir |
| Klon | Klon cihazına sağ tıklayınca klon baktığınız yere gider. `/kule klon` sayfasından dolaştırılır, geri çağrılır veya gözünden yönetilir, eğilme tuşu yönetimi bitirir. `/kule harita` gördüklerini gösterir |
| Rol | `/kule rol rescuer`, `engineer`, `archer` |
| Ateşkes | `/kule ateskes`, sonra `uzat` veya `bitir` |
| Kuşatma topu | Biri TNT, sis veya ateş TNT'siyle doldurur, başka biri boş elle ateşler |

## 5-8 takım, izleyici ve arşiv

- `/kule arena kur 8 orta` sekiz bölmeli arena kurar, ortası kimsenin değildir.
- Maçta olmayan biri savaş sürerken `/kule izle` der. Bütün takımlar kabul ederse yalnız şeridi görür, `/kule izle birak` ile çıkar.
- Her raundun başı ve sonu arşive girer. Maç kapandıktan sonra **K** menüsündeki Eski arenalar sayfasından bir kayıt seçilir, arena ayrı bir dünyada kurulur ve içinde gezilir. `/kule arsiv cik` geri götürür.

## Kurallar

| Yer | Rakip ne yapar | Ne yapamaz |
| --- | --- | --- |
| Takım alanı | Sandık, kapı, şalter kullanır, boş kovayla sıvı alır, dışarıdan TNT atar | Blok koyamaz, kıramaz, çakmak ve dolu kova kullanamaz |
| Alanın önündeki 3 blok | Geçer | Koyamaz, kazamaz |
| Orta şerit | Savaşta herkes koyar ve kırar | Yapımda kimse dokunamaz |
| Duvarlar ve taban | | Kimse kıramaz, dış duvarın üstüne çıkılamaz |

## Ayarlar

Sayıların hepsi `config/kulesavasi.toml` dosyasında: süreler, arena ölçüleri, tampon, oyuncu başına hak, başlangıç sandığı.

Arenasız, iki köşeyle bölge kurmak için: `/kule bolge sec 1`, `/kule bolge sec 2`, `/kule bolge kur ad takim`.

## Derleme

`./gradlew build` mod dosyasını `build/libs` içine koyar. Denemeler için [docs/DURUM.md](docs/DURUM.md) dosyasına bakın.
