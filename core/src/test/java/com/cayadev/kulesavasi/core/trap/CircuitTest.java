package com.cayadev.kulesavasi.core.trap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CircuitTest {
    private static final UUID ALI = new UUID(0, 1);
    private final Map<Long, Circuit.Node> nodes = new HashMap<>();
    private final List<String> ran = new ArrayList<>();
    private final List<Integer> power = new ArrayList<>();
    private final Circuit circuit = new Circuit(new Circuit.World() {
        @Override
        public Circuit.Node node(long pos) {
            return nodes.get(pos);
        }

        @Override
        public void effect(long pos, Circuit.Node node, int slot, UUID victim, double strength) {
            ran.add(pos + ":" + node.effects[slot] + ":" + strength);
        }

        @Override
        public void redstone(long pos, int ticks) {
            power.add(ticks);
        }

        @Override
        public void changed(long pos) {
        }
    }, 7);

    private Circuit.Node node(long pos, Part trigger, Part effect, Object... links) {
        Circuit.Node node = new Circuit.Node();
        node.trigger = trigger;
        node.effects[0] = effect;
        for (int i = 0; i < links.length; i += 2) {
            node.links[i / 2] = (Part) links[i];
            node.linkValues[i / 2] = (Integer) links[i + 1];
        }
        node.refill(3);
        nodes.put(pos, node);
        return node;
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            circuit.tick(nodes.values());
        }
    }

    private boolean own(long pos) {
        return circuit.signal(pos, Circuit.Source.OWN, ALI, 0, false);
    }

    @Test
    void seksenParcaVar() {
        assertEquals(80, Part.values().length);
        assertEquals(20, Part.of(Part.Kind.TRIGGER).size());
        assertEquals(12, Part.of(Part.Kind.LINK).size());
        assertEquals(8, Part.of(Part.Kind.COVER).size());
        for (Part part : Part.values()) {
            assertEquals(part.start(), part.clamp(part.start()), part.key());
        }
    }

    @Test
    void dolumBeklemeVeAzalanEtki() {
        Circuit.Node node = node(1, Part.PROXIMITY, Part.SPIKES);
        assertTrue(own(1));
        ticks(1);
        assertFalse(own(1), "beklemede");
        ticks(400);
        assertTrue(own(1));
        ticks(401);
        assertFalse(own(1), "aynı oyuncu üçüncü kez etkilenmez");
        assertEquals(List.of("1:SPIKES:1.0", "1:SPIKES:0.5"), ran);
        assertEquals(1, node.charges);
        node.forget(ALI);
        assertTrue(own(1), "canlanınca sıfırlanır");
        ticks(401);
        node.forget(ALI);
        assertFalse(own(1), "dolum bitti");
    }

    @Test
    void zincirSekizHalkadaDurur() {
        for (long i = 0; i < 12; i++) {
            node(i, i == 0 ? Part.PRESSURE : null, Part.SPIKES).wires.add(i + 1);
        }
        own(0);
        ticks(3);
        assertEquals(9, ran.size());
    }

    @Test
    void kendineBagliDonguKilitlemez() {
        node(1, null, Part.SPIKES).wires.addAll(List.of(1L, 2L));
        node(2, null, Part.SPIKES).wires.addAll(List.of(1L, 2L));
        circuit.signal(1, Circuit.Source.WIRE, ALI, 0, true);
        for (int i = 0; i < 200; i++) {
            int before = ran.size();
            ticks(1);
            assertTrue(ran.size() - before <= Circuit.PER_TICK);
        }
        assertFalse(circuit.busy());
    }

    @Test
    void gecikmeSayacTekrarHafiza() {
        node(1, Part.PRESSURE, Part.FLASH, Part.DELAY, 4);
        own(1);
        ticks(39);
        assertEquals(0, ran.size());
        ticks(2);
        assertEquals(1, ran.size());
        node(2, Part.PRESSURE, Part.FLASH, Part.COUNTER, 3);
        assertFalse(own(2));
        assertFalse(own(2));
        assertTrue(own(2));
        node(3, Part.PRESSURE, Part.FLASH, Part.REPEAT, 2);
        ran.clear();
        nodes.get(2L).effects[0] = null;
        own(3);
        ticks(90);
        assertEquals(3, ran.size());
        Circuit.Node memory = node(4, Part.PRESSURE, null, Part.MEMORY, 0, Part.REDSTONE_OUT, 1);
        own(4);
        ticks(1);
        assertTrue(memory.on);
        ticks(400);
        own(4);
        assertFalse(memory.on);
        assertEquals(List.of(-1, 0), power);
    }

    @Test
    void veVeyaDegil() {
        node(1, Part.PRESSURE, Part.FLASH, Part.AND, 0);
        assertFalse(own(1));
        assertTrue(circuit.signal(1, Circuit.Source.WIRE, null, 1, false));
        node(2, Part.PRESSURE, Part.FLASH);
        assertFalse(circuit.signal(2, Circuit.Source.WIRE, ALI, 1, false));
        node(3, Part.PRESSURE, Part.FLASH, Part.OR, 0);
        assertTrue(circuit.signal(3, Circuit.Source.WIRE, ALI, 1, false));
        node(4, Part.PRESSURE, Part.FLASH, Part.NOT, 0);
        circuit.signal(4, Circuit.Source.WIRE, ALI, 1, false);
        assertFalse(own(4));
        ticks(201);
        assertTrue(own(4));
        node(5, null, Part.FLASH, Part.REDSTONE_IN, 0, Part.NOT, 0);
        assertFalse(circuit.signal(5, Circuit.Source.REDSTONE_ON, null, 0, false));
        assertTrue(circuit.signal(5, Circuit.Source.REDSTONE_OFF, null, 0, false));
    }

    @Test
    void siraVeRastgele() {
        node(1, Part.PRESSURE, null, Part.SEQUENCE, 0).wires.addAll(List.of(2L, 3L));
        node(2, null, Part.FLASH);
        node(3, null, Part.SHAKE);
        circuit.signal(1, Circuit.Source.OWN, ALI, 0, true);
        circuit.signal(1, Circuit.Source.OWN, ALI, 0, true);
        ticks(1);
        assertEquals(List.of("2:FLASH:1.0", "3:SHAKE:1.0"), ran);
        nodes.get(1L).links[0] = Part.RANDOM;
        ran.clear();
        for (int i = 0; i < 40; i++) {
            circuit.signal(1, Circuit.Source.OWN, ALI, 0, true);
        }
        ticks(5);
        assertEquals(40, ran.size());
        assertTrue(ran.contains("2:FLASH:1.0") && ran.contains("3:SHAKE:1.0"));
    }

    @Test
    void tutmaBesSaniyedeKesilir() {
        HoldLimit limit = new HoldLimit();
        assertEquals(60, limit.take(60, 0));
        assertEquals(40, limit.take(60, 10));
        assertEquals(0, limit.take(60, 50));
        assertEquals(0, limit.take(60, 399));
        assertEquals(60, limit.take(60, 401));
        assertEquals(60, limit.take(60, 1000), "ayrı tutmalar toplanmaz");
    }
}
