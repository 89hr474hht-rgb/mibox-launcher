package com.gathin.launchos.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** What Se connecter tries, from what is typed and what is saved. */
public class AccountTest {
    private final Account saved = new Account("https://tv.example:8443", "me", "secret");

    private static void is(Account a, String server, String user, String password) {
        assertEquals(server, a.server);
        assertEquals(user, a.user);
        assertEquals(password, a.password);
    }

    @Test
    public void emptyFieldsKeepWhatIsSaved() {
        is(Account.merge(saved, "https://tv.example:8443", "", ""), "https://tv.example:8443", "me", "secret");
        is(Account.merge(saved, "https://TV.example", " ", ""), "https://TV.example", "me", "secret");
        is(Account.merge(saved, "https://tv.example:8443", "", "new"), "https://tv.example:8443", "me", "new");
        is(Account.merge(saved, "https://tv.example:8443", "me", ""), "https://tv.example:8443", "me", "secret");
    }

    @Test
    public void savedCredentialsNeverGoToAnotherServer() {
        assertNull(Account.merge(saved, "https://other.example", "", ""));
        assertNull(Account.merge(saved, "https://other.example", "", "typed"));
        is(Account.merge(saved, "https://other.example", "me", ""), "https://other.example", "me", "me");
    }

    @Test
    public void norInClear() {
        assertNull(Account.merge(saved, "http://tv.example:8443", "", ""));
        assertFalse(Account.sameServer("https://a.example", "http://a.example"));
        assertTrue(Account.sameServer("http://a.example", "https://a.example"));
    }

    @Test
    public void aCodeAloneIsItsOwnPassword() {
        is(Account.merge(null, "http://a.example", "code1234", ""), "http://a.example", "code1234", "code1234");
        is(Account.merge(saved, "https://tv.example:8443", "code1234", ""), "https://tv.example:8443", "code1234", "code1234");
    }

    @Test
    public void theSameAccountTypedAgainIsNoChange() {
        assertTrue(saved.same(Account.merge(saved, "https://tv.example:8443", "", "")));
        assertFalse(saved.same(Account.merge(saved, "https://tv.example:8443", "", "new")));
        assertFalse(saved.same(Account.merge(saved, "https://tv.example", "", "")));
        assertFalse(saved.same(null));
    }

    @Test
    public void nothingToTry() {
        assertNull(Account.merge(null, "http://a.example", "", ""));
        assertNull(Account.merge(null, null, "u", "p"));
    }
}
