# Kule Savaşı 0.10.2

Bu sürümde silahların adları ve komutlardaki kimlikleri değişti. Modeller, hasarlar ve ayarlar aynı. Herkeste (sunucu ve bütün oyuncular) aynı sürüm olmalı.

## Yeni silah adları
Adlar Türkçe ve İngilizcede aynı.

| Tür | Adlar |
| --- | --- |
| Tabanca | NT-9, Baron .50 |
| Hafif makineli | HM-9 (30 mermi), VX-45 (25 mermi, en hızlısı) |
| Tüfek | TK-4 (5.56mm), KZ-47 (7.62mm) |
| Pompalı | PG-12 |
| Nişancı tüfeği | DM-14 |
| Keskin nişancı | KX-338 |
| Makineli | LT-60 |
| Roketatar | RK-7 ve RK-7 Roketi |

- 2x nişangâhın adı artık yalnız "2x Dürbün".
- Sis TNT'si ve sis bombası yazılarından başka oyunun adı çıktı.

## Komutlardaki adlar
Kimlikler de yeni adlara uydu. Tür adı olan `gun_pistol`, `gun_rifle`, `gun_shotgun` ve `gun_sniper` aynı kaldı.

| Eski kimlik | Yeni kimlik |
| --- | --- |
| `gun_deagle` | `gun_baron` |
| `gun_mp5` | `gun_hm9` |
| `gun_vector` | `gun_vx45` |
| `gun_ak47` | `gun_kz47` |
| `gun_mk14` | `gun_dm14` |
| `gun_m249` | `gun_lt60` |
| `gun_rpg7` | `gun_rk7` |
| `rpg_rocket` | `rk7_rocket` |

## Eski dünyalar
- Eski dünyadaki silahlar yeni kimliğe kendiliğinden döner, eski kimlikle yazılan `/give` de çalışır.
- Ayar dosyası değişmedi.
- Güncellemeyi maç yokken yapın. Yarım kalan bir maçta seçilmiş ana silah TK-4'e dönebilir.
