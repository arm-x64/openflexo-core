package org.openflexo.foundation.fml.parser;

import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.function.Function;
import org.openflexo.foundation.fml.FMLCompilationUnit;
import org.openflexo.foundation.fml.FMLModelFactory;
import org.openflexo.foundation.fml.FlexoConcept;
import org.openflexo.foundation.technologyadapter.ModelSlot;
import org.openflexo.p2pp.P2PPNode;

public final class Benchmark177 {
    private static final Function<List<Class<? extends ModelSlot<?, ?>>>, FMLModelFactory> RESOLVER =
            slots -> null; // No use declaration. Retain the supplied factory.

    private static void validate(FMLCompilationUnit unit, int n) {
        List<FlexoConcept> concepts = unit.getVirtualModel().getContents();
        if (concepts.size() != n) throw new AssertionError("Concepts: " + concepts.size());
        for (int i = 0; i < n; i++) {
            FlexoConcept c = concepts.get(i);
            if (!("Sample" + (1000 + i)).equals(c.getName())
                    || c.getDeclaredProperties().size() != 9 || c.getDeclaredFlexoBehaviours().size() != 5)
                throw new AssertionError(c.getName() + " props=" + c.getDeclaredProperties().size()
                        + " behaviours=" + c.getDeclaredFlexoBehaviours().size());
        }
    }

    private static void run(String[] args) throws Exception {
        String variant = args[0];
        int fork = Integer.parseInt(args[1]), warm = Integer.parseInt(args[2]), reps = Integer.parseInt(args[3]);
        Path file = Path.of(args[4]);
        boolean check = variant.equals("check");
        if (Runtime.version().feature() != 17 || fork < 0 || warm < 1 || reps < 1
                || !List.of("base", "p2pp", "both", "check").contains(variant)
                || check != Boolean.getBoolean("p2pp.checkFragmentIndex"))
            throw new IllegalArgumentException("Expected Java 17 and a valid benchmark profile");
        boolean indexApi = java.util.Arrays.stream(P2PPNode.class.getMethods())
                .anyMatch(m -> m.getName().equals("withMappedFragmentIndex"));
        if (indexApi == variant.equals("base")) throw new AssertionError("Unexpected P2PP version");
        System.err.println("Java " + Runtime.version() + " " + System.getProperty("os.arch")
                + " " + P2PPNode.class.getProtectionDomain().getCodeSource());
        TestInlineBlockRoundTrip.initServiceManager();
        FMLModelFactory initial = new FMLModelFactory(null, TestInlineBlockRoundTrip.serviceManager);
        FMLCompilationUnit seed = new FMLCompilationUnitParser().parse("public model Seed {\n}\n", initial, RESOLVER, true);
        FMLModelFactory factory = seed.getFMLModelFactory();
        if (factory == null) throw new AssertionError("Missing factory");
        if (check) {
            String sample = Models.source(25);
            FMLCompilationUnit unit = new FMLCompilationUnitParser().parse(sample, factory, RESOLVER, true);
            validate(unit, 25);
            String pp = unit.getFMLPrettyPrint();
            validate(new FMLCompilationUnitParser().parse(pp, factory, RESOLVER, true), 25);
            Files.writeString(file, "index vs scan + round trip OK, n=25, pp=" + Models.sha(pp) + "\n",
                    StandardOpenOption.CREATE_NEW);
            return;
        }
        String[] sources = new String[4], hashes = new String[4];
        for (int i = 0; i < 4; i++) {
            sources[i] = Models.source(Models.SIZES[i]);
            hashes[i] = Models.sha(sources[i]);
        }
        try (BufferedWriter out = Files.newBufferedWriter(file, StandardOpenOption.CREATE_NEW)) {
            out.write("variant,fork,phase,round,position,n,lines,sha256,ns\n");
            for (int round = 0; round < warm + reps; round++) {
                for (int pos = 0; pos < 4; pos++) {
                    int i = (fork + round + pos) % 4;
                    int n = Models.SIZES[i];
                    String source = sources[i];
                    FMLCompilationUnitParser parser = new FMLCompilationUnitParser();
                    long start = System.nanoTime();
                    FMLCompilationUnit unit = parser.parse(source, factory, RESOLVER, true);
                    long ns = System.nanoTime() - start;
                    validate(unit, n);
                    String phase = round < warm ? "warm" : "measure";
                    out.write(variant + "," + fork + "," + phase + "," + round + "," + pos + "," + n
                            + "," + source.lines().count() + "," + hashes[i] + "," + ns + "\n");
                    out.flush();
                    System.err.println(variant + " " + phase + " " + n + " " + ns / 1e6 + " ms");
                }
            }
        }
    }

    public static void main(String[] args) {
        try {
            run(args);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
        System.exit(0); // Flexo services may retain non-daemon threads.
    }
}
