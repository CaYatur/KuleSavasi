# Tuzaklar

**Türkçe** | [English](TRAPS.en.md) | [Ana sayfa](../README.md)

Tuzaklar hazır gelmez, siz kurarsınız. Her tuzak bir **tuzak çekirdeğidir**: içine bir tetik ve en çok üç etki takarsınız, isterseniz en çok üç bağ ve bir kaplama eklersiniz. Toplam 80 parça var: 20 tetik, 40 etki, 12 bağ, 8 kaplama.

## Nasıl kurulur

1. Yapımda yaratıcı menüdeki **Kule Savaşı** sekmesinden tuzak çekirdeğini alıp kendi alanınıza koyun.
2. Çekirdeğe sağ tıklayın, parçaları seçin. Sayısı olan parçaların süresi veya uzaklığı aynı ekrandan değişir.
3. İşaretli bir yer isteyen parçalar için **tuzak bağlama aletini** kullanın: önce çekirdeğe tıklayın, sonra bloğa tıklayın (tetiğin bloğu) veya eğilip tıklayın (etkinin noktası).
4. **Dene** düğmesi durduğunuz yere bir kukla koyup tuzağı onda çalıştırır, sonra her şeyi eski hâline getirir.

## Kurallar

- Bir çekirdek rauntta **3 kez** çalışır, iki çalışma arasında **20 saniye** geçer. Atölyeden alınan tuzak dolumu ve mühendis rolü bir hak geri verir.
- Aynı tuzak aynı kişiyi ikinci kez yakalarsa etkisi yarıya iner, üçüncüde etki etmez.
- Takım başına en çok 256 çekirdek kurulur.
- Tamir raundunda **Hepsini yenile** düğmesi bütün tuzakları savaşın başındaki hâline getirir ve doldurur.
- Tuzaklar **kule jeneratörüyle** çalışır. Rakip jeneratörünüzü bozarsa 180 saniye susarlar. Bozan kişi üç aşamalı küçük bir oyunu geçer: ibre yeşil bölgedeyken Boşluk'a basar. Sahibi 20 saniyede onarır, bozulan jeneratör 600 saniye boyunca yeniden bozulamaz.
- Çekirdekler bağlama aletiyle birbirine bağlanır: 6 blok, kablosuz bağla 16 blok uzağa, en çok 4 çekirdeğe.
- **Tuzak kumandası** 9 kanaldan birini 32 blok içindeki çekirdeklere yollar. Kanal eğilip sağ tıklayarak değişir.
- Savaşta atölyeden ek çekirdek alınabilir, konduktan sonra 90 saniye içinde kurulur.

Bu sayıların çoğu [ayarlardan](KOMUTLAR-VE-AYARLAR.md#ayarlar) değişir. Aşağıdaki tablolarda "Ayar" sütunu en az ve en çok değeri, parantez içi başlangıç değerini gösterir.

## Tetikler

Çekirdeği ne çalıştırır? Her çekirdeğe bir tetik takılır.

| Parça | Ne yapar | Ayar |
| --- | --- | --- |
| **Gizli basınç** | Üstüne basılınca | - |
| **Lazer teli** | İşaretlenen noktayla arası kesilince, en çok 16 blok | - |
| **Yakınlık** | Bu kadar yakınına girilince | 1-6 blok (3) |
| **Zıplama** | Yakınında zıplanınca | 1-4 blok (2) |
| **Durup bekleme** | Yanında bu kadar süre durulunca | 1-10 sn (3) |
| **Tırmanma** | İşaretli merdiven veya sarmaşığa tırmanılınca | - |
| **Koşma sesi** | Yakınında koşulunca, eğilerek yürüyen tetiklemez | 2-10 blok (5) |
| **Silah sesi** | Yakınında ateş edilince | 4-24 blok (12) |
| **Kılıç vuruşu** | Yakınında kılıç sallanınca | 2-10 blok (5) |
| **Bakış** | Parçaya bu kadar süre bakılınca | 1-5 sn (1) |
| **Sandık açma** | İşaretli sandık açılınca | - |
| **Sandıktan eşya alma** | İşaretli sandıktan bir şey alınınca | - |
| **Kapı açma** | İşaretli kapı açılınca | - |
| **Şalter çevirme** | İşaretli şalter veya düğme kullanılınca | - |
| **Rakip sayısı** | 5 blok içinde bu sayıda rakip olunca | 2-4 (2) |
| **İkinci geçen kişi** | Birinciyi geçirir, 30 saniye içinde ikincide çalışır | - |
| **Geri dönen kişi** | Aynı oyuncu ters yönde yeniden geçince | - |
| **Düşük can** | Yakındaki rakibin kalbi bu sayıya inince | 1-9 kalp (5) |
| **Sancak taşıma** | Sancak taşıyan rakip geçince | - |
| **Uzaktan kumanda** | Kumandada aynı kanal basılınca, 32 blok | 1-9 (1) |

## Etkiler: hareket

Bir çekirdeğe en çok üç etki takılır.

| Parça | Ne yapar | Ayar |
| --- | --- | --- |
| **Ayak kapanı** | Yerinde tutar | 1-3 sn (3) |
| **Ağ** | Çok yavaşlatır | 1-3 sn (3) |
| **Yapışkan zemin** | 5 x 5 alanda yavaş yürüyüş | 1-12 sn (6) |
| **Buz zemin** | 5 x 5 zemin kayar | 2-20 sn (10) |
| **Kayan zemin** | Seçilen yöne sürükler | 1-15 sn (8) |
| **Çöken zemin** | 3 x 3 zemin kaybolur, sonra geri gelir | 1-10 sn (5) |
| **Fırlatıcı** | Bu kadar blok yukarı atar | 2-10 blok (6) |
| **Savurucu** | Seçilen yöne bu kadar blok iter | 2-10 blok (5) |
| **Çekici** | 6 blok içindekini kendine çeker | 1-4 sn (2) |
| **Havaya kaldırma** | Yükseltir | 1-6 sn (3) |
| **Kapanan duvar** | İşaretli açıklığı kapatır | 3-20 sn (20) |
| **İten duvar** | Seçilen yöne ilerleyip oyuncuyu iter | 1-5 blok (3) |
| **İnen tavan** | İşaretli yerden bu kadar iner, 4 kalp hasar verir | 2-6 blok (4) |
| **Tek yönlü kapı** | İşaretli kapı yalnız seçilen yönden açılır | 3-20 sn (20) |
| **Kafes** | Oyuncunun çevresini kapatır | 3-20 sn (20) |

## Etkiler: hasar

| Parça | Ne yapar | Ayar |
| --- | --- | --- |
| **Ok yağmuru** | Bu kadar ok atar | 1-8 (8) |
| **Diken** | Kalp hasarı verir | 1-3 kalp (3) |
| **Ateş** | 3 x 3 alan yanar | 1-10 sn (5) |
| **Alev püskürtme** | Seçilen yöne 5 blok alev | 1-5 sn (3) |
| **Lav akıtma** | Bir blok lav, sonra çekilir | 3-20 sn (20) |
| **Düşen örs** | Tepeden örs düşer, 4 kalp | - |
| **Elektrik** | Kalp hasarı, suda iki katı | 1-3 kalp (2) |
| **Zehirli gaz** | 4 blok alanda zehir | 1-10 sn (6) |
| **Donma** | Donma hasarı ve yavaşlık | 1-8 sn (5) |
| **Patlayıcı yuvası** | İçine konan patlayıcıyı ateşler. Patlayıcıyı elinde tutup çekirdeğe tıkla | - |

## Etkiler: şaşırtma

| Parça | Ne yapar | Ayar |
| --- | --- | --- |
| **Sis** | Görüş kapanır | 1-15 sn (10) |
| **Karanlık** | Ekran kararır | 1-10 sn (6) |
| **Flaş** | Beyaz ekran | 1-3 sn (2) |
| **Sarsıntı** | Ekran sallanır | 1-6 sn (4) |
| **Ters kumanda** | Yönler ters döner | 1-3 sn (3) |
| **Eşya kilidi** | Eldeki eşya kullanılamaz | 1-3 sn (2) |
| **Eşya çubuğunu karıştırma** | Alt çubuktaki eşyaların yeri değişir | - |
| **Sağırlık** | Ses duyulmaz | 2-12 sn (8) |
| **Yer işaretleme** | Oyuncunun yeri takımınıza isimsiz görünür | 2-10 sn (5) |
| **Sahte ayak sesi** | İşaretli noktadan gelir | - |
| **Sahte silah sesi** | İşaretli noktadan gelir | - |
| **Sahte patlama** | Ses ve duman, hasar yok | - |
| **Sahte oyuncu gölgesi** | İşaretli yerde bir siluet görünür | 2-10 sn (5) |
| **Sahte çıkış** | İşaretli yerde bir yere açılmayan kapı belirir | 3-20 sn (15) |
| **Fısıltı** | Yalnız tetikleyen duyar | - |

## Bağlar

Çekirdekleri birbirine ve redstone'a bağlar, zamanlamayı değiştirir. Bir çekirdeğe en çok üç bağ takılır.

| Parça | Ne yapar | Ayar |
| --- | --- | --- |
| **Redstone girişi** | Redstone güç alınca çalışır | - |
| **Redstone çıkışı** | Çalışınca bu kadar süre redstone gücü verir | 1-30 sn (1) |
| **Gecikme** | Etkiler ve bağlar bu kadar sonra başlar | 0,5-30 sn (1) |
| **Sayaç** | Her bu kadarıncı tetikte çalışır | 2-10 (3) |
| **Sıra** | Bağlı çekirdekleri sırayla, her seferinde birini çalıştırır | - |
| **Rastgele seçim** | Bağlı çekirdeklerden birini seçer | - |
| **Ve** | Hem kendi tetiği hem bağlı çekirdek 10 saniye içinde çalışırsa | - |
| **Veya** | Kendi tetiği de bağlı çekirdek de çalıştırır | - |
| **Değil** | Bağlı çekirdek son 10 saniyede çalıştıysa çalışmaz. Redstone girişiyle: güç kesilince çalışır | - |
| **Hafıza** | Aç kapa: bir çalışır, bir susar. Redstone çıkışı açık kalır | - |
| **Tekrar** | Etkileri 2 saniye arayla bu kadar kez yineler | 1-3 (1) |
| **Kablosuz bağ** | Bağ uzunluğu 6 yerine 16 blok | - |

## Kaplamalar

Çekirdeğin dışarıdan nasıl göründüğü.

| Parça | Ne yapar |
| --- | --- |
| **Blok görünümü** | Seçilen blok gibi görünür. Bloğu elinde tutup çekirdeğe tıkla |
| **Sahte duvar** | Duvar gibi görünür, içinden geçilir |
| **Sahte zemin** | Zemin gibi görünür, üstüne basan düşer |
| **Sahte sandık** | Sandık gibi görünür |
| **Sahte kapı** | Kapı gibi görünür, açılmaz |
| **Sahte şalter** | Şalter gibi görünür |
| **Sahte meşale** | Meşale gibi görünür |
| **Görünmez** | Boş hava gibi görünür |
