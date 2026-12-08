package dev.guseoh.bench;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.sun.management.OperatingSystemMXBean;

/** 재현에 필요한 환경. 호스트 이름이나 사용자 이름처럼 개인을 드러내는 값은 담지 않는다. */
record Environment(String commit, boolean dirty, String os, String cpu, int cores, long memoryGiB, String jdk,
        String jvmOptions) {

    static Environment capture(Path root, String jvmOptions) {
        OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        return new Environment(command(root, "git", "rev-parse", "--short", "HEAD"),
                !command(root, "git", "status", "--porcelain").isEmpty(),
                System.getProperty("os.name") + " " + System.getProperty("os.version"), cpuName(root),
                Runtime.getRuntime().availableProcessors(), Math.round(os.getTotalMemorySize() / (double) (1L << 30)),
                System.getProperty("java.vm.vendor") + " " + System.getProperty("java.version"), jvmOptions);
    }

    static boolean windows() {
        return System.getProperty("os.name").startsWith("Windows");
    }

    private static String cpuName(Path root) {
        if (windows()) {
            return command(root, "powershell", "-NoProfile", "-Command", "(Get-CimInstance Win32_Processor).Name");
        }
        try {
            return Files.readAllLines(Path.of("/proc/cpuinfo")).stream()
                    .filter(line -> line.startsWith("model name")).findFirst()
                    .map(line -> line.substring(line.indexOf(':') + 1).trim()).orElse("unknown");
        }
        catch (IOException e) {
            return command(root, "sysctl", "-n", "machdep.cpu.brand_string");
        }
    }

    static String command(Path directory, String... command) {
        try {
            Process process = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.waitFor() != 0) {
                throw new IllegalStateException(String.join(" ", command) + ": " + output);
            }
            return output;
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
