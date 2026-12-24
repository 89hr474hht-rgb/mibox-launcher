package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Smart sorting: themes, countries, adults, TNT numbers and doubles. */
public class SmartTest {
    private static Xtream.Category cat(String id, String name) {
        return new Xtream.Category(id, name);
    }

    private static Item ch(String id, String name) {
        return Item.live(id, name, "", 0, "");
    }

    private static List<String> names(List<Xtream.Category> l) {
        List<String> out = new ArrayList<>();
        for (Xtream.Category c : l) out.add(c.name);
        return out;
    }

    private static List<String> titles(List<Item> l) {
        List<String> out = new ArrayList<>();
        for (Item i : l) out.add(i.title + (i.tag.isEmpty() ? "" : " " + i.tag));
        return out;
    }

    @Test
    public void themes() {
        assertEquals(Smart.Theme.SPORT, Smart.theme("|FR| SPORTS ★"));
        assertEquals(Smart.Theme.NEWS, Smart.theme("FR: Information"));
        assertEquals(Smart.Theme.KIDS, Smart.theme("Films enfants"));
        assertEquals(Smart.Theme.MOVIES, Smart.theme("Cinéma"));
        assertEquals(Smart.Theme.DOCS, Smart.theme("Documentaires"));
        assertEquals(Smart.Theme.GENERAL, Smart.theme("FR | Généralistes"));
        assertEquals(Smart.Theme.OTHER, Smart.theme("Divers"));
        assertEquals(Smart.Theme.ADULT, Smart.theme("FR | XXX"));
    }

    @Test
    public void adults() {
        assertTrue(Smart.adult("Adultes +18"));
        assertTrue(Smart.adult("FOR ADULTS"));
        assertTrue(Smart.adult("XXX Movies"));
        assertTrue(Smart.adult("Films -18"));
        assertTrue(Smart.adult("FR | Érotique"));
        assertTrue(Smart.adult("Dorcel TV"));
        assertTrue(Smart.adult("Hentai"));
        assertFalse(Smart.adult("Adult Swim"));
        assertFalse(Smart.adult("Saison 2017-18"));
        assertFalse(Smart.adult("Les 18 ans"));
        assertFalse(Smart.adult("Sport"));
        assertFalse(Smart.adult("Ligue 1 2018"));
        assertFalse(Smart.adult("Le XXe siècle"));
    }

    @Test
    public void countries() {
        assertEquals("fr", Smart.country("FR | Sport"));
        assertEquals("fr", Smart.country("|FR| Cinéma"));
        assertEquals("uk", Smart.country("UK: News"));
        assertEquals("be", Smart.country("[BE] RTBF"));
        assertEquals("", Smart.country("Sport"));
        assertEquals("", Smart.country("Ma série préférée"));
        assertEquals(0, Smart.countryRank("FR | Info"));
        assertEquals(1, Smart.countryRank("Sport"));
        assertEquals(2, Smart.countryRank("CH | Info"));
        assertEquals(3, Smart.countryRank("US | Movies"));
        // A word in front of the country does not hide it.
        assertEquals("fr", Smart.country("VIP FR | Sport"));
        assertEquals("fr", Smart.country("4K FRANCE"));
        assertEquals("uk", Smart.country("EU | UK | News"));
        assertEquals("", Smart.country("VIP Sport"));
    }

    @Test
    public void smartGroupsHomeFirstThenThemesThenAToZ() {
        List<Xtream.Category> cats = Arrays.asList(cat("1", "UK | Sport"), cat("2", "FR | Cinéma"), cat("3", "FR | Sport"),
                cat("4", "BE | Info"), cat("5", "FR | Généralistes"), cat("6", "FR | Zoo"), cat("7", "FR | Information"));
        List<Xtream.Category> l = Smart.orderGroups(cats, Smart.GroupOrder.SMART, c -> c.name, c -> 0L);
        assertEquals(Arrays.asList("FR | Généralistes", "FR | Information", "FR | Sport", "FR | Cinéma", "FR | Zoo",
                "BE | Info", "UK | Sport"), names(l));
    }

    @Test
    public void pinnedStayFirstAndPanelKeepsItsOrder() {
        List<Xtream.Category> cats = Arrays.asList(cat("1", "B"), cat("2", "C"), cat("3", "A"));
        List<Xtream.Category> panel = Smart.orderGroups(cats, Smart.GroupOrder.PANEL, c -> c.name,
                c -> c.id.equals("2") ? 5L : 0L);
        assertEquals(Arrays.asList("C", "B", "A"), names(panel));
        List<Xtream.Category> az = Smart.orderGroups(cats, Smart.GroupOrder.AZ, c -> c.name, c -> 0L);
        assertEquals(Arrays.asList("A", "B", "C"), names(az));
    }

    /** Arcom's national list since 6 June 2025, with RMC Life (1 October 2025) and the pay channel, 26. */
    @Test
    public void tntNumbers() {
        String[] list = {"TF1", "France 2", "France 3", "France 4", "France 5", "M6", "Arte", "LCP", "W9", "TMC", "TFX",
                "Gulli", "BFM TV", "CNEWS", "LCI", "franceinfo:", "CSTAR", "T18", "NOVO19", "TF1 Séries Films",
                "L'Équipe", "6ter", "RMC Story", "RMC Découverte", "RMC Life", "Paris Première"};
        assertEquals(26, list.length);
        for (int i = 0; i < list.length; i++) {
            assertEquals(list[i], i + 1, Smart.tnt(list[i]));
            Item asSent = ch("x", "FR | " + list[i] + " HD");
            assertEquals(asSent.name, i + 1, Smart.tntFolded(asSent.key));
        }
    }

    @Test
    public void tntOtherNames() {
        assertEquals(3, Smart.tnt("France 3 Paris"));
        assertEquals(8, Smart.tnt("LCP Public Sénat"));
        assertEquals(8, Smart.tnt("Public Sénat"));
        assertEquals(13, Smart.tnt("BFMTV"));
        assertEquals(16, Smart.tnt("France Info"));
        assertEquals("its former name", 25, Smart.tnt("Chérie 25"));
    }

    @Test
    public void notOnTheTnt() {
        for (String s : new String[]{"Canal+", "C8", "NRJ 12", "Eurosport 1", "France 24", "RMC Sport 1", "Paris"}) {
            assertEquals(s, 0, Smart.tnt(s));
        }
        assertTrue("still a general channel", Smart.general(Names.fold("Canal+")));
        assertTrue(Smart.general(Names.fold("C8")));
        assertTrue(Smart.general(Names.fold("TF1")));
        assertFalse(Smart.general(Names.fold("Eurosport 1")));
    }

    @Test
    public void tntOrderThenAToZWithoutDoubles() {
        List<Item> items = Arrays.asList(ch("a", "FR: Eurosport 1 HD"), ch("b", "FR: M6 HD"), ch("c", "FR: TF1 SD"),
                ch("d", "FR: TF1 FHD"), ch("e", "FR: Arte"), ch("f", "FR: TF1 HD"), ch("g", "FR: Ciné+ Frisson"));
        assertEquals(Arrays.asList("TF1 FHD", "M6 HD", "Arte", "Ciné+ Frisson", "Eurosport 1 HD"),
                titles(Smart.arrange(items, Smart.ChannelOrder.TNT, true)));
        assertEquals(7, Smart.arrange(items, Smart.ChannelOrder.TNT, false).size());
        List<Item> panel = Smart.arrange(items, Smart.ChannelOrder.PANEL, true);
        assertEquals(Arrays.asList("Eurosport 1 HD", "M6 HD", "TF1 FHD", "Arte", "Ciné+ Frisson"), titles(panel));
    }

    private static Item num(String id, String name, int number) {
        return Item.live(id, name, "", number, "");
    }

    @Test
    public void channelsByNumberLowestFirstEvenWhenThePanelSendsThemBackwards() {
        List<Item> items = Arrays.asList(num("a", "FR: Zeta 4000", 4000), num("b", "FR: Beta", 12),
                num("c", "FR: Gamma", 1), num("d", "FR: TF1 HD", 300), num("e", "FR: Sans numéro", 0));
        assertEquals(Arrays.asList("Gamma", "Beta", "TF1 HD", "Zeta 4000", "Sans numéro"),
                titles(Smart.arrange(items, Smart.ChannelOrder.PANEL, true)));
        // TNT: TF1 first by its TNT number, then the others by number.
        assertEquals(Arrays.asList("TF1 HD", "Gamma", "Beta", "Zeta 4000", "Sans numéro"),
                titles(Smart.arrange(items, Smart.ChannelOrder.TNT, true)));
    }

    @Test
    public void oneEntryPerChannelWithEveryQualityKeptForTheLongPress() {
        List<Item> items = Arrays.asList(num("sd", "FR: TF1 SD", 3), num("fhd", "FR: TF1 FHD", 1),
                num("hd", "FR: TF1 HD", 2), num("m6", "FR: M6", 6));
        java.util.Map<String, List<Item>> versions = new java.util.HashMap<>();
        List<Item> out = Smart.arrange(items, Smart.ChannelOrder.TNT, true, versions);
        assertEquals(Arrays.asList("TF1 FHD", "M6"), titles(out));
        assertEquals(Arrays.asList("TF1 FHD", "TF1 HD", "TF1 SD"), titles(versions.get("fhd")));
        assertEquals(null, versions.get("m6"));   // one version only: nothing to switch to
        // Without grouping, every version is listed.
        assertEquals(4, Smart.arrange(items, Smart.ChannelOrder.TNT, false, versions).size());
    }
}
