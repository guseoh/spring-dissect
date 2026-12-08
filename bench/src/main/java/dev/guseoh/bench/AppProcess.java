package dev.guseoh.bench;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** 측정 대상 jar를 별도 JVM으로 띄운다. */
final class AppProcess implements AutoCloseable {

    private final Process process;
    private final Thread killer;
    private final String baseUrl;
    private final double startupMillis;

    private AppProcess(Process process, Thread killer, String baseUrl, double startupMillis) {
        this.process = process;
        this.killer = killer;
        this.baseUrl = baseUrl;
        this.startupMillis = startupMillis;
    }

    /** 프로세스 시작부터 첫 {@code /actuator/health} 200까지를 스타트업으로 잰다. */
    static AppProcess start(Path jar, List<String> jvmOptions, List<String> appArguments, Path log) {
        try {
            int port;
            try (ServerSocket socket = new ServerSocket(0)) {
                port = socket.getLocalPort();
            }
            List<String> command = new ArrayList<>();
            command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
            command.addAll(jvmOptions);
            command.add("-jar");
            command.add(jar.toString());
            command.add("--server.port=" + port);
            command.addAll(appArguments);
            Files.createDirectories(log.getParent());
            String baseUrl = "http://localhost:" + port;
            try (LoadGenerator probe = new LoadGenerator(baseUrl)) {
                long started = System.nanoTime();
                Process process = new ProcessBuilder(command).redirectErrorStream(true)
                        .redirectOutput(log.toFile()).start();
                Thread killer = new Thread(process::destroyForcibly);
                Runtime.getRuntime().addShutdownHook(killer);
                while (!probe.send(Workload.Request.get("/actuator/health"))) {
                    if (!process.isAlive() || System.nanoTime() - started > Duration.ofMinutes(2).toNanos()) {
                        process.destroyForcibly();
                        throw new IllegalStateException("app did not start, see " + log);
                    }
                    Thread.sleep(20);
                }
                return new AppProcess(process, killer, baseUrl, (System.nanoTime() - started) / 1e6);
            }
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    String baseUrl() {
        return baseUrl;
    }

    double startupMillis() {
        return startupMillis;
    }

    /** 상주 메모리(MiB). Windows에서는 working set이다. */
    double residentMiB() {
        Path here = Path.of(".");
        long bytes;
        if (Environment.windows()) {
            bytes = Long.parseLong(Environment.command(here, "powershell", "-NoProfile", "-Command",
                    "(Get-Process -Id " + process.pid() + ").WorkingSet64"));
        }
        else {
            bytes = 1024 * Long.parseLong(Environment.command(here, "ps", "-o", "rss=", "-p", "" + process.pid()));
        }
        return bytes / (double) (1 << 20);
    }

    @Override
    public void close() {
        process.destroy();
        try {
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor();
            }
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Runtime.getRuntime().removeShutdownHook(killer);
    }
}
