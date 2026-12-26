# Durum

Bu dosya, işi devralacak kişi içindir. Tasarımın tamamı `docs/PLAN.md` dosyasında.

## Şu an

1. adım (temel oyun) yazıldı, `adim-1` dalında deneniyor.

| Parça | Yer | Durum |
| --- | --- | --- |
| Kurallar, geometri, maç aşamaları, kayıt dosyası | `core` | Bitti, 37 birim testi geçiyor |
| Blok kapısı, olaylar | `rules`, `mixin` | Yazıldı, oyunda deneniyor |
| Arena kurma, oyuncu akışı, sandık, izleme | `game` | Yazıldı, oyunda deneniyor |
| Komutlar | `command` | Yazıldı, oyunda deneniyor |
| Ekran bilgisi, menü, isimlikler | `client`, `net` | Yazıldı, gerçek istemciyle deneniyor |
| Denemeler | `src/itest` | Yazıldı |

Sonraki iş: denemelerde çıkan hataları düzeltmek, `main` dalına almak, sürüm taslağı.

## Kodun mantığı

- `core` Minecraft bilmez. Bütün izin kararları `RuleEngine` içindedir, NeoForge tarafı yalnız sorar.
- Dünyayı değiştiren her yol sonunda `Level.setBlock` ve `destroyBlock` kapısından geçer (`LevelMixin`, `WorldGuard`). Kapı, işi kimin yaptığını `Context` yığınından öğrenir. Yeni bir eşya veya patlayıcı eklerken sahibini `Context` ile bildirmek yeter.
- Maçın durumu `GameState` olarak dünya klasöründeki `durum.json` dosyasına yazılır, eskisi `.eski` adıyla durur.
- Oyuncunun maç öncesi eşyası ve yeri `ModAttachments.OUTSIDE` içinde saklanır, maç kapanınca geri verilir.
- Arena ayrı bir boyuttadır (`kulesavasi:arena`). Her yeni arena bir öncekinin 1024 blok yanına kurulur.

## Derleme ve deneme

- `./gradlew :core:test` kural testleri, `./gradlew build` mod dosyası (`build/libs`).
- `./gradlew runItestServer -Pitest=mac` sahte oyuncularla baştan sona 2v2, sonunda sunucuyu çökmüş gibi kapatır. Ardından `-Pitest=devam` aynı dünyada kaldığı yerden sürdürür, bölgeleri, yedeği ve dört takımlı arenayı dener.
- `./gradlew runItestServer -Pitest=istemci` ve ayrı pencerede `./gradlew runItestClient` gerçek oyun penceresiyle menüyü, panoyu, isimlikleri ve set renklerini dener. Resimler `run/itest-client/resimler/screenshots` içine düşer.
- Sonuç, çalışma klasöründeki `sonuc.txt` dosyasında `TAMAM` veya `HATA` ile başlar.
- Java 25 gerekir. NeoForge, Mojang ve Maven adreslerine erişim yoksa derleme ve denemeler GitHub Actions'ta yapılır ("Derle ve dene"). Mod dosyası ve resimler orada çalışmanın sayfasından indirilir.

## Çalışma kuralı

Commit, sürüm notu ve dosyalarda ortak yazar veya atıf satırı bulunmaz.
