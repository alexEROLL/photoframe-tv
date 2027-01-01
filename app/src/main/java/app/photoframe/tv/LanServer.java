package app.photoframe.tv;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tiny HTTP server for a phone on the home network. Runs only while its screen is open. */
abstract class LanServer {
    /** Unguessable path: only someone who sees the QR code can talk to the TV. */
    final String key;
    private final ServerSocket socket;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final long maxBody;

    /** Uses the preferred port, or any free one when it is taken. */
    LanServer(String key, int preferredPort, long maxBody) throws IOException {
        this.key = key;
        this.maxBody = maxBody;
        ServerSocket s = new ServerSocket();
        try {
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(preferredPort));
        } catch (IOException busy) {
            s.close();
            s = new ServerSocket(0);
        }
        socket = s;
    }

    abstract String page();
    /** Handles a POST body of the given length and writes the reply. */
    abstract void post(InputStream in, long length, OutputStream out) throws Exception;

    void start() { new Thread(this::accept).start(); }
    int port() { return socket.getLocalPort(); }

    void close() {
        try { socket.close(); } catch (IOException ignored) { }
        pool.shutdownNow();
    }

    private void accept() {
        while (!socket.isClosed()) {
            try {
                Socket s = socket.accept();
                pool.execute(() -> { try (Socket c = s) { c.setSoTimeout(30000); handle(c); } catch (Exception ignored) { } });
            } catch (Exception e) { if (socket.isClosed()) return; }
        }
    }

    private void handle(Socket s) throws Exception {
        InputStream in = new BufferedInputStream(s.getInputStream());
        OutputStream out = s.getOutputStream();
        String[] req = line(in).split(" ");
        long length = -1;
        for (String h; !(h = line(in)).isEmpty(); )
            if (h.toLowerCase().startsWith("content-length:")) length = Long.parseLong(h.substring(15).trim());
        if (req.length < 2 || !req[1].equals("/" + key)) reply(out, "404 Not Found", "Not found");
        else if (req[0].equals("GET")) reply(out, "200 OK", page());
        else if (!req[0].equals("POST") || length <= 0 || length > maxBody) reply(out, "400 Bad Request", "Bad request");
        else post(in, length, out);
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0 || b.length() > 8192) throw new IOException("Bad request");
            if (c != '\r') b.append((char) c);
        }
        return b.toString();
    }

    static void reply(OutputStream out, String status, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + b.length
                + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII));
        out.write(b);
        out.flush();
    }
}
