package com.animationpoco.app;

import java.io.BufferedReader;
import java.io.InputStreamReader;

final class RootShell {
    private RootShell() {}

    /** Runs a command as root. Call from a background thread. Returns output, or null on failure. */
    static String run(String cmd) {
        try {
            ProcessBuilder pb = new ProcessBuilder("su", "-c", cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getOutputStream().close();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            }
            p.waitFor();
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    static boolean hasRoot() {
        String o = run("id");
        return o != null && o.contains("uid=0");
    }
}
