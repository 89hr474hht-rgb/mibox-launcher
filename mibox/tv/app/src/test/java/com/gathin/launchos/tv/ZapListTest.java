package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What Up and Down go through for a channel started from Accueil, Recherche, the guide or at start-up. */
public class ZapListTest {
    private static Item ch(String id, String name, int num) {
        return Item.live(id, name, "", num, "1");
    }

    private static List<String> ids(ZapList z) {
        List<String> out = new ArrayList<>();
        for (Item i : z.channels) out.add(i.id);
        return out;
    }

    /** The panel sends them in any order, with doubles: zapping follows the TNT order shown on screen. */
    private final Item sd = ch("m6sd", "M6 SD", 903);
    private final List<Item> shown = Smart.arrange(Arrays.asList(ch("rmc", "RMC Life", 1), ch("m6", "M6 FHD", 900), sd,
            ch("f2", "France 2 HD", 901), ch("tf1", "TF1", 902)), Smart.ChannelOrder.TNT, true);

    @Test
    public void followsTheOrderShown() {
        ZapList z = ZapList.of(shown, shown.get(1));
        assertEquals(Arrays.asList("tf1", "f2", "m6", "rmc"), ids(z));
        assertEquals(1, z.index);
    }

    @Test
    public void anotherQualityTakesThePlaceOfTheOneKept() {
        ZapList z = ZapList.of(shown, sd);
        assertEquals(Arrays.asList("tf1", "f2", "m6sd", "rmc"), ids(z));
        assertEquals(2, z.index);
        assertEquals("the list shown is left alone", "m6", shown.get(2).id);
    }

    @Test
    public void aChannelThatIsNotListedPlaysAlone() {
        Item gone = ch("x", "Ancienne", 0);
        ZapList z = ZapList.of(shown, gone);
        assertEquals(1, z.channels.size());
        assertSame(gone, z.channels.get(z.index));
    }
}
