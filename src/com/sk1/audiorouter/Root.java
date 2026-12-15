package com.sk1.audiorouter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/** Runs shell scripts as root through the SK1's built-in su. */
final class Root {
    private Root() {}

    static final class Result {
        final boolean ok;
        final String out;
        Result(boolean ok, String out) { this.ok = ok; this.out = out; }
    }

    static Result run(String script) {
        return run(script, 20);
    }

    static Result run(String script, int timeoutSec) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", script).redirectErrorStream(true).start();
            final InputStream in = p.getInputStream();
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(in))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (sb) { sb.append(line).append('\n'); }
                    }
                } catch (IOException ignored) {
                }
            });
            reader.start();
            // Long enough for a SuperSU grant prompt if root is set to ask.
            boolean done = p.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!done) {
                p.destroy();
                return new Result(false, "Timed out waiting for root access");
            }
            reader.join(1000);
            String out;
            synchronized (sb) { out = sb.toString(); }
            return new Result(p.exitValue() == 0, out);
        } catch (Exception e) {
            if (p != null) p.destroy();
            return new Result(false, "Root not available: " + e.getMessage());
        }
    }
}
