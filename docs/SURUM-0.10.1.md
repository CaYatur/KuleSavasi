# Kule Savaşı 0.10.1

İlk gerçek oyunda çıkan hatalar ve istekler. Herkeste (sunucu ve bütün oyuncular) aynı sürüm olmalı.

## Silahların takılması
- Bazı oyuncularda silahın çalışmaması, iz bırakmaması, camı kıramaması ve Sınırsız Cephane varken dolmaması aynı hataydı. Maç yokken başlayan doldurma hiç bitmiyor, sunucu o oyuncunun atışlarını saymıyordu. Artık silahlar maç dışında da tam çalışır, takılan doldurma kendiliğinden temizlenir.
- İnternet kısa süre takılınca biriken atışlar kaybolmaz, silahın kendi hızında sırayla atılır.

## Paneller ve menüler
- Sağ alttaki silah paneli yeniden yapıldı: büyük mermi sayısı, şarjör çubuğu, yedek şarjör ve boşken ne yapacağın. Boş elde veya blok tutarken panel çıkmaz.
- Kalkan savaş başlayınca eşya çubuğunun solunda, kalkan simgesiyle ve hep aynı yerde durur. Canların, yemeğin veya eşyaların üstüne binmez.
- Z menüsü yenilendi: silahın kafaya, gövdeye ve kol bacağa tam hasarı yazar. Bir eklentinin üstüne gelince neyi ne kadar değiştireceği görünür.
- Envanterde silahın üstüne gelince de tam hasar yazar.
- Silah seçme sayfası aynı görünüme geçti ve üstüne gelinen silahın sayılarını gösterir.

## Kalkan
- Kalkanın canı 100'den 125'e çıktı. Yakından gövdeye M4 ile 6 yerine 7, AK ile 5 yerine 6, MP5 ile 8 yerine 10 isabette kırılır. Zırh plakası yine 50 can verir.

## Zırh
- Silahlar zırhı artık çok az yıpratır: kırılan her kalkan parçalardan yüzde 1 götürür, tek tek mermiler hiç götürmez. Eskiden cana değen her mermi yaklaşık yüzde 1 götürüyordu.
- 5 dakikalık bir dövüş hesabında M4'e karşı bir set eskiden 1 dövüşü bile çıkaramıyordu, şimdi 6 dövüş dayanıyor. Kılıç ve ok yine eskisi gibi yıpratır.
- Bir roket veya el bombası da parça başına en çok yüzde 1 yıpratır. Silah bir parçayı tamamen yok etmez.
- Zırhın hasarı azaltması ve öldürme süresi değişmedi. Eski sürümde yıpranmış parçalar zırh tezgâhında onarılır.

## Raunt geçişi
- Yeni raunt başlayınca silahların, eklentilerin, mermin, bombaların, plakaların ve kutuların içindekiler sende kalır. Eskiden savaş açılırken hepsi siliniyor, yalnız tabanca ve seçtiğin silah veriliyordu.
- Raunt başında yalnız eksiğin verilir: tabancan, seçtiğin silah veya başlangıç şarjörün yoksa gelir, aynısından ikinci gelmez.
- Sandığa koyduğun savaş eşyası tamir boyunca saklanır, savaş açılınca aynı göze döner. Tamirde yaratıcı menüden alınıp saklanan silah, bomba ve takım seti kopyaları silinir.

## Yasaklı eşyalar
- Yere atılan yasaklı eşya artık maç başlayınca kalmaz, yerden de alınamaz.
- Hazır denetiminden sonra sandığa, fıçıya, huniye, çerçeveye veya zırh askısına saklanan yasaklı eşya da savaş açılırken temizlenir. Kutunun ve kesenin içindeki yalnız yasaklı olanlar silinir, serbest eşyana dokunulmaz.
- Ender sandığındaki yasaklı eşya da temizlenir.
- Sınırsız Cephane maçta tamamen yasak: saklanamaz, alınamaz ve üstünde kalsa bile etki etmez. Maç dışında deneme için çalışır.
- Yaratıcı menüden alınan şarjör, bomba, roket ve silah da savaşa taşınamaz.

## Komutlar ve kendi alanın
- `/fill`, `/clone`, `/setblock` gibi komutlar ve WorldEdit artık alan kurallarına uyar: yetkili de olsan takımdayken yalnız kendi alanına ve izin verilen yerlere dokunabilirsin. Rakip alan komutla okunamaz ve kopyalanamaz.
- WorldEdit'te seçimin sınırı aşıyorsa yalnız izinli kısmı değişir, kaç bloğun atlandığı yazılır. WorldEdit isteğe bağlıdır, 7.4 sürümü denendi. Savaşta `/fill` gibi tamamen kapalıdır.
- Tamir raundunda kendi alanının 3 blokluk koruma şeridine yeniden blok koyabilirsin.

## Raunt sonu gösterisi
- Son öldürmeden sonra siren çalar, haritaya ağır ağır büyük bir nükleer bomba düşer. Ardından kazananlar sahnede dans eder, raundun istatistikleri ve MVP'si görünür.
- Hiçbir şey gerçekten yıkılmaz: harita, sandıklar, eşyalar ve oyuncuların yeri gösteriden önceki gibi kalır.
- Sahnede MVP'nin seçtiği müzik çalar. Menüdeki "Müziğim" sayfasından altı hazır müzikten biri seçilir veya MP3, OGG, WAV dosyası yüklenir (en çok 45 saniyesi).
- Dans 1-6 tuşlarıyla değişir. Herkes isterse gösteri atlanır.
- Yöneticiler: `/kule gosteri dene` tek başına denetir, `oynat` son raundunkini yeniden oynatır, `gec` atlar. Süreler `/kule ayar show.` altında.

## Hedef Karakolu
- Kuzeydeki Hedef Karakolu savaş başlar başlamaz açık. Eskiden 10 dakika kimse hasar almayınca açılıyordu.
- Yazıları doğru yeri ve ödülü söylüyor, sahibi takımın adıyla görünüyor.
- Yeni rauntta Hedef Karakolu ve Gözetleme Kulesi temiz başlar: yarım kalan ele geçirme ve boya sıfırlanır, binalar yenilenir.

## Ayarlar
- `/kule ayar` ile verilebilen sayıların üst sınırları yükseldi. Değer yazmadan çalıştırınca en az ve en çok sayıyı gösterir.
- Kaldırılan oyuncuya 10 kalpten fazlası verilirse fazlası altın kalp olur.

## Yazılar
- İkmal sandığı inince yazıda gerçek yeri görünür (X, Y, Z). Eskiden "%s %s %s" yazıyordu. Sahte sandığı açanın adı da aynı nedenle çıkmıyordu, o da düzeldi.

## Görünüş
- Sis TNT ve sis bombası içeriden ve dışarıdan aynı yoğunlukta görünür, içine girince başka bir perdeye dönüşmez.
- Mermi izleri yenilendi: taş, metal, tahta, toprak ve cam ayrı iz tutar, yeni iz kısa süre kor gibi parlar. Başkalarının izlerini de görürsün.
- Şarjör, Sınırsız Cephane kutusu ve RPG roketi elde ve envanterde üç boyutlu.
- Hedef kuklası baştan yapıldı: kafa, gövde ve bacak bölgeleri ayrı renkte, vurulunca sallanır ve vurduğun yer parlar.
- Birinci şahısta eller yeniden yapıldı: boğumlu parmaklar, daha ince kol, boşluksuz tutuş.
