package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleSavasi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Denetimlerin sonucu: günlüğe satır satır, sonuc.txt dosyasına özet. */
final class Report {
    private final List<String> failures = new ArrayList<>();
    private int checks;

    void check(String what, boolean ok) {
        checks++;
        if (ok) {
            KuleSavasi.LOGGER.info("DENEME geçti: {}", what);
        } else {
            KuleSavasi.LOGGER.error("DENEME KALDI: {}", what);
            failures.add(what);
        }
    }

    void broken(Throwable cause) {
        KuleSavasi.LOGGER.error("DENEME yarıda kaldı", cause);
        failures.add("yarıda kaldı: " + cause);
    }

    void note(String text) {
        KuleSavasi.LOGGER.info("DENEME ölçüm: {}", text);
    }

    void write() {
        String result = (failures.isEmpty() ? "TAMAM " : "HATA ") + checks + " denetim, " + failures.size() + " sorun\n" + String.join("\n", failures);
        KuleSavasi.LOGGER.info("DENEME sonucu: {}", result);
        try {
            Files.writeString(Path.of("sonuc.txt"), result);
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("DENEME sonucu yazılamadı", e);
        }
    }
}
