# Komutlar ve ayarlar

**Türkçe** | [English](COMMANDS-AND-SETTINGS.en.md) | [Ana sayfa](../README.md)

Bunların neredeyse hepsi **K** menüsünde düğme olarak da var. Komut ezberlemeniz gerekmez.

- [Komutlar](#komutlar)
- [Yasak grupları](#yasak-grupları)
- [Ayarlar](#ayarlar)

## Komutlar

`·` işareti seçenekleri ayırır, `<...>` yazmanız gereken yerdir, `[...]` isteğe bağlıdır. Takım renkleri: `kirmizi`, `mavi`, `yesil`, `sari`, `mor`, `turkuaz`, `turuncu`, `gri`.

### Oyuncular

**Genel**

| Komut | Ne yapar |
| --- | --- |
| `/kule` | Menüyü açar, **K** ile aynı |
| `/kule yardim` | Komut listesi |
| `/kule durum` | Maçın durumu |
| `/kule sayfa <ad>` | Menünün bir sayfasını açar |
| `/kule kayit` | Maç kaydı |
| `/kule ozet` | Raunt özeti |
| `/kule arena git · don` | Arenaya gider · geri döner |

**Takım ve hazırlık**

| Komut | Ne yapar |
| --- | --- |
| `/kule takim liste · bilgi` | Takımlar · kendi takımınız |
| `/kule takim katil <takım> · ayril` | Takıma girer · ayrılır |
| `/kule hazir [iptal]` | Hazır olduğunuzu bildirir · geri alır |
| `/kule kontrol` | Kulenizde yasaklı eşya kaldı mı bakar |
| `/kule dogus` | Doğma yerini durduğunuz yere alır |
| `/kule sandik` | Başlangıç sandığını durduğunuz yere alır |
| `/kule silah <tür>` | Savaşta verilecek silahı seçer |
| `/kule rol rescuer · engineer · archer · yok` | Kurtarıcı · mühendis · okçu · rolsüz |

**Savaş**

| Komut | Ne yapar |
| --- | --- |
| `/kule canlan` | Bir hak harcayıp canlanır |
| `/kule vazgec` | Yerdeyken beklemeyi bırakır. Rakip alanda uzun süre sıkışınca da çıkarır |
| `/kule birak` | Sırtınızdaki esiri, sancağı veya künyeyi bırakır |
| `/kule atolye [raf · al · yol]` | Savaş atölyesi |
| `/kule tuzak` | Takımın tuzakları |
| `/kule klon [<no> git · dolas · saldir · don · kontrol · kaldir]` | Klona emir: git, dolaş, saldırır gibi yap, dön, gözünden yönet, kaldır |
| `/kule harita [-64..64]` | Klonların gördüğü yerlerin haritası, isterseniz kat seçin |
| `/kule ateskes [takım] · uzat · bitir` | Ateşkes önerir · uzatır · 30 saniye sonra bitirir |

**Oylama**

| Komut | Ne yapar |
| --- | --- |
| `/kule evet · hayir` | Açık oylamaya cevap. `/kule oy evet` de olur |
| `/kule durdur · devam [iptal]` | Savaşı durdurma oyu · devama hazır olduğunuzu bildirir |
| `/kule cekil <takım>` | Oyuncularının hepsi çıkmış takımı çekilmiş saymak için oylama |
| `/kule puan iste <1-10000>` | Rakibin onayıyla takıma puan |
| `/kule sor izin · yasakla <eşya>` | Bir eşyayı serbest bırakma · yasaklama oylaması |
| `/kule sor el izin · yasakla` | Aynısı, elinizdeki eşya için |

**Bölge, izleme, arşiv**

| Komut | Ne yapar |
| --- | --- |
| `/kule bolge liste · bilgi` | Bölgeler · durduğunuz yer |
| `/kule bolge goster [saniye · sonsuz] · gizle` | Alan sınırlarını gösterir · gizler |
| `/kule izle [birak]` | Maçta olmayan savaşı izler · çıkar |
| `/kule arsiv` | Eski raunt kayıtları |
| `/kule arsiv gez <kayıt> [takım] · cik` | Kaydı ayrı bir dünyada gezer · çıkar |

### Yetkililer

**Maçı yönetme**

| Komut | Ne yapar |
| --- | --- |
| `/kule takim kur <ad> <renk> · sil <takım>` | Takım kurar · siler |
| `/kule oyuncu ekle <oyuncu> <takım> · cikar <oyuncu>` | Oyuncuyu takıma koyar · çıkarır |
| `/kule arena kur <2-8> [kucuk · orta · buyuk]` | Arena kurar |
| `/kule arena kur <2-8> ozel <uzunluk> <genişlik>` | İstediğiniz ölçüde arena, 9-256 blok |
| `/kule basla [tek]` | Yapımı başlatır. `tek`: tek başına deneme |
| `/kule yeniraunt` | Aynı kulelerle yeni raunt |
| `/kule bitir · kapat` | Rauntu bitirir · maçı kapatıp herkesi eski yerine döndürür |

**Kurallar ve ayarlar**

| Komut | Ne yapar |
| --- | --- |
| `/kule yasak <grup> ac · kapat` | Gruptaki eşyaları serbest bırakır · yasaklar |
| `/kule yasak esya <eşya> ac · kapat · grup` | Tek eşyayı serbest bırakır · yasaklar · grubuna döndürür |
| `/kule sor kaldir <eşya>` | Oylamayla alınan kararı siler |
| `/kule profil kaydet · yukle <ad>` | Yasakları kaydeder · geri yükler |
| `/kule ayar <ad> [değer]` | Ayarı gösterir veya değiştirir |

**Yedek, bölge, gösteri**

| Komut | Ne yapar |
| --- | --- |
| `/kule yedek al · liste` | Yedek alır · listeler |
| `/kule yedek yukle <ad> [takım]` | Yedeği geri yükler, isterseniz yalnız bir takımın alanını |
| `/kule yedek dosya` | Kayıt dosyalarının kopyasını alır |
| `/kule arsiv devam <kayıt>` | Yanlışlıkla biten maçı kaldığı yerden sürdürür |
| `/kule bolge sec 1 · 2, sonra kur <ad> <takım>` | Arenasız, iki köşeden bölge kurar |
| `/kule bolge devret <ad> <takım> · sil` | Bölgeyi başka takıma verir · siler |
| `/kule gosteri dene · oynat · gec` | Raunt sonu gösterisini dener · yeniden oynatır · atlar |

Atölye, silah ve tuzak ekranlarının arka planda kullandığı birkaç alt komut daha var, onları elle yazmanız gerekmez.

## Yasak grupları

`/kule yasak <grup> ac` serbest bırakır, `kapat` yasaklar. Aynısı K menüsündeki Yasaklar sayfasından da yapılır. Maç sürerken tek tek eşyalar oylamayla değiştirilebilir.

| Grup | İçindekiler | Başlangıçta |
| --- | --- | --- |
| `teleport` | Işınlanma: ender incisi, koro meyvesi, portal | yasak |
| `unbreakable` | Kırılmayan bloklar: katman kayası, bariyer, komut bloğu | yasak |
| `op_explosion` | Aşırı patlamalar: end kristali, yatak ve çapa patlaması, wither | yasak |
| `elytra_totem` | Elitra ve ölümsüzlük totemi | yasak |
| `mace` | Topuz | yasak |
| `wind_charge` | Rüzgâr topu | yasak |
| `enchanted_apple` | Büyülü altın elma | yasak |
| `ender_chest` | Ender sandığı | yasak |
| `potions` | İksirler | yasak |
| `diamond_armor` | Elmas ve netherit zırh | yasak |
| `strong_blocks` | Güçlü bloklar: obsidyen, netherit blok, kadim enkaz | serbest |
| `tnt` | TNT ve TNT'li vagon | serbest |

## Ayarlar

Yetkili üç yerden değiştirebilir: **K** menüsündeki Ayarlar sayfası (en çok kullanılanlar), `/kule ayar <ad> <değer>` veya sunucudaki `config/kulesavasi.toml` dosyası. `/kule ayar <ad>` yalnız yazılırsa şimdiki değeri ve sınırları gösterir. Açık ve kapalı için `acik` ve `kapali` yazılır.

Süreler saniyedir: 3600 bir saat, 86400 bir gün. "Oyuncunun kendi ayarı" yazanlar her oyuncunun kendi bilgisayarındaki dosyadan okunur.

<details>
<summary><b>Maç</b> (<code>match</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `match.battle_countdown` | Herkes hazır olunca geri sayım, saniye | 10 | 3 - 3600 |
| `match.wall_fall` | Orta duvarın inişi, saniye | 5 | 2 - 600 |
| `match.friendly_fire` | Takım arkadaşına hasar | kapalı | açık / kapalı |

</details>

<details>
<summary><b>Arena</b> (<code>arena</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `arena.area_length` | Takım alanının orta duvara dik uzunluğu, blok (orta boy, 2-4 takım) | 51 | 9 - 256 |
| `arena.area_width` | Takım alanının orta duvar boyunca genişliği, blok (orta boy, 2-4 takım) | 83 | 9 - 256 |
| `arena.strip_width` | Ortadaki boş şeridin genişliği | 31 | 4 - 64 |
| `arena.outer_wall_height` | Dış duvarın yüksekliği, yapı sınırı da budur | 64 | 8 - 255 |
| `arena.middle_wall_height` | Orta duvarın yüksekliği | 96 | 8 - 255 |
| `arena.build_flight_ceiling` | Yapımda uçuş tavanı, orta duvardan alçak olmalı | 90 | 8 - 254 |
| `arena.underground_depth` | Kazılabilen derinlik | 100 | 5 - 100 |
| `arena.buffer` | Alanın önünde rakibin blok koyamadığı tampon | 3 | 0 - 16 |
| `arena.build_millis_per_tick` | Arena kurulurken her tick harcanacak en çok süre, milisaniye | 25 | 1 - 45 |

</details>

<details>
<summary><b>Canlanma</b> (<code>respawn</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `respawn.pool_per_player` | Kişi başı canlanma hakkı. Takım hakkı: en kalabalık takım çarpı bu sayı. 0: tek can | 2 | 0 - 1000 |
| `respawn.spawn_protection` | Canlanınca korunma, saniye | 5 | 0 - 86400 |
| `respawn.return_protection` | Oyuna dönünce yakında rakip varsa korunma, saniye | 3 | 0 - 86400 |
| `respawn.auto_respawn_when_wiped` | Ayakta kimse kalmayınca birinin kendiliğinden canlanması, saniye | 60 | 1 - 86400 |
| `respawn.iron_set_if_no_armor` | Zırhı kalmayan canlanırken demir set alır | açık | açık / kapalı |

</details>

<details>
<summary><b>Yapım ve görünüm</b> (<code>build</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `build.hide_enemy_chunks` | Yapımda rakip alan bilgisayarınıza hiç gönderilmez | açık | açık / kapalı |
| `build.custom_images` | Resim panosuna özel görsel yüklenebilir | açık | açık / kapalı |
| `build.show_war_hud` | Sol üstteki savaş paneli. Oyuncunun kendi ayarı | açık | açık / kapalı |
| `build.aim_sensitivity` | Nişan alırken fare hızı, yüzde. Oyuncunun kendi ayarı | 100 | 20 - 1000 |
| `build.hide_closed_blocks` | Savaşta rakip alandaki her yanı kapalı bloklar taş görünür | açık | açık / kapalı |
| `build.backup_interval` | Yapımda kendiliğinden yedek aralığı, saniye | 600 | 30 - 86400 |
| `build.backup_keep` | Saklanan yedek sayısı, en eskisi silinir. Arşiv buna girmez | 100 | 5 - 1000 |

</details>

<details>
<summary><b>Oylama</b> (<code>vote</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `vote.vote_time` | Oylamanın açık kaldığı süre, saniye | 60 | 10 - 3600 |
| `vote.ask_pause_on_disconnect` | Savaşta biri kopunca durdurma kendiliğinden oylanır | açık | açık / kapalı |

</details>

<details>
<summary><b>Rauntlar</b> (<code>rounds</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `rounds.rounds` | Raunt sayısı. 0: kurucu bitirene kadar | 0 | 0 - 1000 |
| `rounds.next_round_delay` | Raunt bitince tamire geçiş, saniye | 20 | 5 - 86400 |

</details>

<details>
<summary><b>Canlanma hakkı ödülleri</b> (<code>reward</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `reward.kill` | Öldürmenin kazandırdığı canlanma hakkı | 1 | 0 - 1000 |
| `reward.kill_behind` | Geride olan takımın öldürmesi | 2 | 0 - 1000 |
| `reward.repeat_kill` | Aynı oyuncu bu süre içinde yeniden ölürse hak gelmez, saniye | 120 | 0 - 86400 |
| `reward.objective` | Hedef Karakolu açık | açık | açık / kapalı |
| `reward.idle_reward` | Karakolu ele geçirmenin kazandırdığı canlanma hakkı | 2 | 0 - 1000 |
| `reward.idle_hold` | Karakolu tek başına tutma süresi, saniye | 30 | 1 - 86400 |

</details>

<details>
<summary><b>Yere düşme</b> (<code>downed</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `downed.enabled` | Canı biten önce yere düşer | açık | açık / kapalı |
| `downed.time` | Dövüşte yerde kalma süresi, saniye | 30 | 1 - 86400 |
| `downed.trap_time` | Tuzakta yerde kalma süresi, saniye | 180 | 1 - 86400 |
| `downed.revive` | Kaldırma süresi, saniye | 5 | 1 - 86400 |
| `downed.revive_hearts` | Kaldırılanın kalbi. 10 üstü altın kalp olur | 3 | 1 - 100 |
| `downed.finish` | Rakibin bitirme veya esir alma süresi, saniye | 5 | 1 - 86400 |
| `downed.per_life` | Bir canda kaç kez yere düşülür | 1 | 0 - 1000 |
| `downed.fire_grace` | Kalkanın ateş ve lav koruması, saniye | 5 | 0 - 86400 |
| `downed.solo` | Tek kişilik takımda da yere düşülür | kapalı | açık / kapalı |

</details>

<details>
<summary><b>Esirlik</b> (<code>captives</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `captives.enabled` | Yere düşen rakip esir alınabilir | açık | açık / kapalı |
| `captives.hold` | Esirlik süresi, sonunda ölür, saniye | 300 | 10 - 86400 |
| `captives.rescue` | Zindandan kurtarma süresi, saniye | 5 | 1 - 86400 |

</details>

<details>
<summary><b>Künye ve sancak</b> (<code>objects</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `objects.dog_tags` | Ölenden künye düşer | açık | açık / kapalı |
| `objects.dog_tag_time` | Künyenin yerde kalma süresi, saniye | 120 | 10 - 86400 |
| `objects.banners` | Her kulede bir sancak durur | açık | açık / kapalı |
| `objects.banner_reward` | Götürülen sancağın kazandırdığı canlanma hakkı | 2 | 0 - 1000 |
| `objects.banner_take` | Sancağı yerinden alma süresi, saniye | 5 | 0 - 86400 |
| `objects.banner_return` | Düşen sancağın kendiliğinden dönüşü, saniye | 60 | 5 - 86400 |
| `objects.banner_away` | Götürülen sancağın yerine gelişi, saniye | 600 | 10 - 86400 |

</details>

<details>
<summary><b>Savaş</b> (<code>fight</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `fight.last_stand` | Hakkı biten takımın son oyuncusu bir kez güçlenir | açık | açık / kapalı |
| `fight.last_stand_time` | Son direnişin süresi, saniye | 60 | 5 - 86400 |
| `fight.resume_countdown` | Durdurmadan sonra geri sayım, saniye | 5 | 1 - 3600 |
| `fight.stuck_time` | Tuzakta kalan bu süreden sonra bir hak harcayıp çıkabilir, saniye | 120 | 10 - 86400 |
| `fight.armor_bench_time` | Zırh tezgâhının bir parçayı baştan sona onarması, saniye | 600 | 10 - 86400 |

</details>

<details>
<summary><b>Tuzaklar</b> (<code>traps</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `traps.charges` | Çekirdeğin rauntta çalışma sayısı | 3 | 1 - 1000 |
| `traps.recharge` | İki çalışma arası, saniye | 20 | 1 - 86400 |
| `traps.max_cores` | Takım başına çekirdek | 256 | 1 - 1024 |
| `traps.need_generator` | Parçalar jeneratör ister | açık | açık / kapalı |
| `traps.generator_break` | Jeneratörü bozma süresi, saniye | 8 | 1 - 86400 |
| `traps.generator_fix` | Sahibinin onarma süresi, saniye | 20 | 1 - 86400 |
| `traps.generator_down` | Bozulan jeneratörün kapalı kalması, saniye | 180 | 5 - 86400 |
| `traps.generator_safe` | Bozulduktan sonra korunma, saniye | 600 | 0 - 86400 |

</details>

<details>
<summary><b>Silahlar</b> (<code>guns</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `guns.guns` | Silahlar ve mermi kalkanı | açık | açık / kapalı |
| `guns.start_clips` | Raunt başında kişi başı şarjör | 2 | 0 - 256 |
| `guns.rack_every` | Mermi rafının şarjör aralığı, saniye | 300 | 10 - 86400 |
| `guns.rack_max` | Rafta kişi başı birikecek en çok şarjör | 3 | 1 - 256 |
| `guns.clips_per_kill` | Öldürmeye şarjör | 1 | 0 - 64 |

</details>

<details>
<summary><b>Atölye ve puan</b> (<code>shop</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `shop.shop` | Atölye, puanlar ve ikmal sandığı | açık | açık / kapalı |
| `shop.points_kill` | Öldürme puanı | 10 | 0 - 10000 |
| `shop.points_trap` | Tuzakla yere düşürme puanı | 8 | 0 - 10000 |
| `shop.points_revive` | Kaldırma veya künye getirme puanı | 5 | 0 - 10000 |
| `shop.points_rescue` | Esir kurtarma puanı | 10 | 0 - 10000 |
| `shop.points_crate` | İkmal sandığı puanı | 10 | 0 - 10000 |
| `shop.points_sabotage` | Jeneratör bozma puanı | 8 | 0 - 10000 |
| `shop.points_banner` | Rakip sancağını getirme puanı | 15 | 0 - 10000 |
| `shop.points_capture` | Karakolu veya kuleyi ele geçirme puanı | 15 | 0 - 10000 |
| `shop.points_hold` | Elde tutulan noktanın düzenli puanı | 2 | 0 - 10000 |
| `shop.points_hold_every` | Bu puanın aralığı, saniye | 30 | 5 - 86400 |
| `shop.points_carry` | Sonraki raunda geçen en çok puan | 30 | 0 - 1000000 |
| `shop.crate_every` | İkmal sandığı aralığı, saniye | 1200 | 60 - 86400 |
| `shop.repair_time` | Onarım kitinin alanı örme süresi, saniye | 30 | 1 - 86400 |

</details>

<details>
<summary><b>Klonlar</b> (<code>clones</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `clones.clones` | Klon cihazı ve keşif haritası | açık | açık / kapalı |
| `clones.auto_time` | Klonun kendi başına süresi, saniye | 210 | 10 - 86400 |
| `clones.control_time` | Klonu gözünden yönetme süresi, saniye | 150 | 10 - 86400 |
| `clones.wait` | Yeni klon için bekleme, saniye | 120 | 0 - 86400 |
| `clones.max` | Kişi başı aynı anda klon | 2 | 1 - 8 |
| `clones.leave_body` | Savaşta çıkanın bedeni arenada kalır, saniye. 0: kapalı | 0 | 0 - 86400 |

</details>

<details>
<summary><b>Roller, gözetleme, ateşkes</b> (<code>extras</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `extras.roles` | Kurtarıcı, mühendis ve okçu rolleri | açık | açık / kapalı |
| `extras.watch_point` | Gözetleme Kulesi | açık | açık / kapalı |
| `extras.truces` | Ateşkes oylaması | açık | açık / kapalı |
| `extras.truce_time` | Ateşkes süresi, saniye | 300 | 30 - 86400 |

</details>

<details>
<summary><b>Patlayıcılar</b> (<code>explosives</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `explosives.big_per_round` | Eski büyük TNT sınırı. 0.8.1'den beri etkisi yok | 4 | 0 - 10000 |
| `explosives.fire_per_round` | Eski ateş TNT'si sınırı. 0.8.1'den beri etkisi yok | 8 | 0 - 10000 |
| `explosives.breacher` | Kule Delici TNT anahtarı. Şu an etkisi yok, hep satılır | açık | açık / kapalı |
| `explosives.special_tnt_in_build` | Yapımda özel TNT depolanabilir | kapalı | açık / kapalı |
| `explosives.breach_tnt_price` | Kule Delici TNT'nin atölye fiyatı | 150 | 1 - 1000000 |

</details>

<details>
<summary><b>Raunt sonu gösterisi</b> (<code>show</code>)</summary>

| Ayar | Ne yapar | Başlangıç | En az - en çok |
| --- | --- | --- | --- |
| `show.enabled` | Raunt sonu gösterisi | açık | açık / kapalı |
| `show.bomb_seconds` | Bomba sahnesi, saniye | 18 | 10 - 40 |
| `show.stage_seconds` | Kazanan sahnesi, saniye | 30 | 10 - 90 |
| `show.custom_music` | Oyuncular kendi müziğini yükleyebilir | açık | açık / kapalı |
| `show.music_volume` | Sahne müziğinin sesi, yüzde. Oyuncunun kendi ayarı | 80 | 0 - 100 |
| `show.mute_others` | Başkalarının müziği yerine hazır müzik çalar. Oyuncunun kendi ayarı | kapalı | açık / kapalı |
| `show.soft_flash` | Patlamanın beyaz ışığını kısar. Oyuncunun kendi ayarı | kapalı | açık / kapalı |

</details>

Başlangıç sandığı yalnız dosyadan değişir: `kit.items` listesine eşya ve adet yazılır, en çok 27 yığın sığar.
