package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StateFileTest {
    private static GameState withPlayer(String name) {
        GameState state = new GameState();
        state.roster().join(new UUID(1, 1), name, state.roster().byColor(TeamColor.RED));
        return state;
    }

    private static String playerOf(GameState state) {
        return state.roster().teamOf(new UUID(1, 1)).members().get(new UUID(1, 1));
    }

    @Test
    void yarimKalanYazmaEskiKaydiBozmaz() throws IOException {
        Path dir = Files.createTempDirectory("kule");
        StateFile file = new StateFile(dir.resolve("durum.json"));
        assertNotNull(file.read().roster().byColor(TeamColor.BLUE), "ilk açılışta varsayılan takımlar");
        file.write(StateFile.toJson(withPlayer("bir")));
        file.write(StateFile.toJson(withPlayer("iki")));
        // Geçici dosya yarım kaldı.
        Files.writeString(dir.resolve("durum.json.yeni"), "{\"ros");
        assertEquals("iki", playerOf(file.read()));
        // Asıl dosya bozuldu.
        Files.writeString(dir.resolve("durum.json"), "{\"roster\":{\"teams\":[{");
        assertEquals("bir", playerOf(file.read()));
        Files.writeString(dir.resolve("durum.json.eski"), "");
        assertThrows(IOException.class, file::read);
    }
}
