package dev.guseoh.bench;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code ./gradlew :bench:run}은 정식 측정이며 {@code bench/results/}에 기록을 남긴다.
 * {@code --args=--smoke}는 짧게 돌려 하네스만 확인한다.
 */
public final class BenchMain {

    private static final List<String> JVM_OPTIONS = List.of("-Xms256m", "-Xmx512m");

    private static final Duration PATIENCE = Duration.ofMinutes(3);

    private BenchMain() {
    }

    private static final class HostBusyException extends RuntimeException {

        HostBusyException(HostLoad.Sample sample) {
            super(sample.toString());
        }
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Plan plan = List.of(args).contains("--smoke") ? Plan.smoke() : Plan.full();
        Path jar = Path.of(System.getProperty("bench.jar"));
        Path root = Path.of(System.getProperty("bench.root"));
        Path output = root.resolve("bench/build/bench");
        Instant started = Instant.now();
        Environment environment = Environment.capture(root, String.join(" ", JVM_OPTIONS));

        List<Result.Repeat> repeats = new ArrayList<>();
        try (Database database = new Database()) {
            // 시드 DB에 마이그레이션을 한 번 적용해 둔다.
            AppProcess.start(jar, JVM_OPTIONS, database.appArguments(Database.SEED), output.resolve("seed.log")).close();
            for (int i = 1; i <= plan.repeats(); i++) {
                System.out.println("  반복 " + i + "/" + plan.repeats());
                repeats.add(measure(i, plan, jar, database, output));
            }
        }
        catch (HostBusyException e) {
            System.out.println("  장비가 바빠 정식 측정을 중단한다 (" + e.getMessage() + "). 기록하지 않는다.");
            System.out.println("  브라우저 · IDE · 다른 에이전트를 닫고 터미널에서 다시 실행한다.");
            System.exit(2);
        }

        Result result = new Result(started, environment, plan,
                Workload.shop().stream().map(workload -> workload.request().apply(0)).toList(), repeats);
        Summary summary = Summary.of(result);
        System.out.println(Reports.console(summary, result));

        Files.createDirectories(output);
        Path html = output.resolve("index.html");
        Files.writeString(html, Reports.html(summary, result));
        System.out.println("  HTML 리포트: " + html.toUri());

        if (result.errors() > 0) {
            System.out.println("  오류 " + result.errors() + "건. 결과를 기록하지 않는다. 로그: " + output);
            System.exit(1);
        }
        if (!"smoke".equals(plan.name())) {
            String name = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm").withZone(ZoneId.systemDefault()).format(started)
                    + "-" + environment.commit();
            Path results = Files.createDirectories(root.resolve("bench/results"));
            Files.writeString(results.resolve(name + ".md"), Reports.markdown(summary, result));
            JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build()
                    .writeValue(results.resolve(name + ".json"), result);
            System.out.println("  기록: bench/results/" + name + ".md");
        }
    }

    private static Result.Repeat measure(int number, Plan plan, Path jar, Database database, Path output)
            throws InterruptedException {
        String name = "run_" + number;
        database.cloneSeed(name);
        boolean smoke = "smoke".equals(plan.name());
        HostLoad.Sample host = HostLoad.awaitQuiet(smoke ? Duration.ZERO : PATIENCE);
        if (!smoke && !host.quiet()) {
            throw new HostBusyException(host);
        }
        try (AppProcess app = AppProcess.start(jar, JVM_OPTIONS, database.appArguments(name),
                output.resolve(name + ".log"));
                LoadGenerator load = new LoadGenerator(app.baseUrl())) {
            Thread.sleep(Duration.ofSeconds(5));
            double idle = app.residentMiB();
            List<Result.Measured> measured = new ArrayList<>();
            for (Workload workload : Workload.shop()) {
                database.resetStatementCounts(name);
                if (!load.send(workload.request().apply(0))) {
                    throw new IllegalStateException(workload.name() + " failed, see " + output);
                }
                long statements = database.statementCount(name);
                load.fixedRate(workload, plan.warmup());
                LoadGenerator.Latency latency = load.fixedRate(workload, plan.latency());
                LoadGenerator.Throughput throughput = load.closedLoop(workload, plan.concurrency(), plan.throughput());
                measured.add(new Result.Measured(workload.name(), workload.ratePerSecond(), statements, latency,
                        throughput));
            }
            return new Result.Repeat(host, app.startupMillis(), idle, app.residentMiB(), measured);
        }
    }
}
