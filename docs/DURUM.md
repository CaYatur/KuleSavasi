# Durum

Bu dosya, işi devralacak kişi içindir. Tasarımın tamamı `docs/PLAN.md` dosyasında.

## Şu an

1. adım (temel oyun) yazılıyor. Ayrıntı aşağıda, her göndermede güncellenir.

| Parça | Yer | Durum |
| --- | --- | --- |
| Kurallar, geometri, maç aşamaları, kayıt dosyası | `core` | Bitti, birim testleri geçiyor |
| Blok kapısı, olaylar | `rules`, `mixin` | Yazıldı, derleniyor |
| Arena kurma, oyuncu akışı, sandık, izleme | `game` | Yazıldı, derleniyor |
| Komutlar | `command` | Yazıldı, derleniyor |
| Ekran bilgisi, menü, isimlikler | `client`, `net` | Yazıldı, derleniyor |
| Sahte oyuncularla sunucu denemesi | `src/itest` | Yazılacak |

## Derleme ve deneme

- `./gradlew :core:test` kural testleri, `./gradlew build` mod dosyası (`build/libs`).
- `./gradlew runItestServer -Pitest=mac` baştan sona maç denemesi.
- Java 25 gerekir. NeoForge, Mojang ve Maven adreslerine erişim yoksa derleme GitHub Actions'ta yapılır ("Derle ve dene").

## Çalışma kuralı

Commit, sürüm notu ve dosyalarda ortak yazar veya atıf satırı bulunmaz.
