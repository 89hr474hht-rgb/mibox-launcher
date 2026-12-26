package com.gathin.tvhome.mibox;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

/**
 * Just enough of Android's debugging protocol to run a command on this very box, and only there: the address is the
 * box's own and is not a parameter. It works when the owner has switched debugging on and accepts Android's question on
 * the screen. The key it shows is made for the occasion, and its private half is dropped as soon as it is made, so that
 * nothing stays behind that could open the door again.
 */
final class LocalAdb implements Closeable {
    static final int PORT = 5555;
    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, CLSE = 0x45534c43, WRTE = 0x45545257;
    private static final int VERSION = 0x01000000, MOST = 4096, PUBLIC_KEY = 3;

    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;
    private int command, arg0, arg1, streams;
    private byte[] data;

    private LocalAdb(Socket s) throws IOException {
        socket = s;
        in = new DataInputStream(s.getInputStream());
        out = s.getOutputStream();
    }

    /** Whether the box answers on its debugging port at all. */
    static boolean open() {
        try (Socket s = dial()) {
            return s.isConnected();
        } catch (IOException e) {
            return false;
        }
    }

    private static Socket dial() throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), PORT), 2000);
        s.setTcpNoDelay(true);
        return s;
    }

    /** Opens the session; {@code asked} is told when Android shows its question, which has {@code waitMs} to be answered; closing what it is given gives up. */
    static LocalAdb connect(java.util.function.Consumer<LocalAdb> asked, int waitMs) throws IOException {
        LocalAdb a = new LocalAdb(dial());
        try {
            a.socket.setSoTimeout(10_000);
            a.send(CNXN, VERSION, MOST, "host::\0".getBytes(StandardCharsets.UTF_8));
            a.read();
            if (a.command == AUTH) {
                asked.accept(a);
                a.socket.setSoTimeout(waitMs);
                a.send(AUTH, PUBLIC_KEY, 0, (key() + " launchos\0").getBytes(StandardCharsets.UTF_8));
                do a.read(); while (a.command == AUTH);
            }
            if (a.command != CNXN) throw new IOException("refused");
            return a;
        } catch (IOException e) {
            a.close();
            throw e;
        }
    }

    /** Runs one shell command and gives back all it printed. */
    String run(String shell, int waitMs) throws IOException {
        socket.setSoTimeout(waitMs);
        int mine = ++streams;
        send(OPEN, mine, 0, ("shell:" + shell + "\0").getBytes(StandardCharsets.UTF_8));
        java.io.ByteArrayOutputStream said = new java.io.ByteArrayOutputStream();
        while (true) {
            read();
            if (arg1 != mine) continue;   // the end of an earlier command
            if (command == WRTE) {
                said.write(data);
                send(OKAY, mine, arg0, new byte[0]);
            } else if (command == CLSE) {
                if (arg0 != 0) send(CLSE, mine, arg0, new byte[0]);
                return new String(said.toByteArray(), StandardCharsets.UTF_8).trim();
            }
        }
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // Nothing left to do with it.
        }
    }

    // ---- messages ----

    static byte[] message(int command, int arg0, int arg1, byte[] data) {
        int sum = 0;
        for (byte b : data) sum += b & 0xFF;
        return ByteBuffer.allocate(24 + data.length).order(ByteOrder.LITTLE_ENDIAN).putInt(command).putInt(arg0).putInt(arg1)
                .putInt(data.length).putInt(sum).putInt(~command).put(data).array();
    }

    private void send(int command, int arg0, int arg1, byte[] data) throws IOException {
        out.write(message(command, arg0, arg1, data));
        out.flush();
    }

    private void read() throws IOException {
        byte[] head = new byte[24];
        in.readFully(head);
        ByteBuffer b = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
        command = b.getInt();
        arg0 = b.getInt();
        arg1 = b.getInt();
        int n = b.getInt();
        if (n < 0 || n > 1 << 20) throw new IOException("length");
        data = new byte[n];
        in.readFully(data);
    }

    // ---- the key ----

    private static String key() throws IOException {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            RSAPublicKey k = (RSAPublicKey) g.generateKeyPair().getPublic();
            return Base64.getEncoder().encodeToString(encode(k.getModulus(), k.getPublicExponent()));
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    /** A public key the way Android keeps them: 32-bit words, the lowest first, with two values worked out beforehand. */
    static byte[] encode(BigInteger n, BigInteger e) {
        int words = 64;
        BigInteger word = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(12 + 8 * words).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(words).putInt(n.modInverse(word).negate().intValue());
        words(b, n, words);
        words(b, BigInteger.ONE.shiftLeft(64 * words).mod(n), words);
        return b.putInt(e.intValue()).array();
    }

    private static void words(ByteBuffer b, BigInteger v, int words) {
        for (int i = 0; i < words; i++) b.putInt(v.shiftRight(32 * i).intValue());
    }
}
