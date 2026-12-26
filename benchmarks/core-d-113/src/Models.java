package org.openflexo.foundation.fml.parser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class Models {
    static final int[] SIZES = {25, 50, 100, 200};

    static String source(int n) {
        StringBuilder f = new StringBuilder();
        f.append("// CORE-D-113\n")
         .append("// Synthetic FML compilation unit\n")
         .append("// Nine properties per concept\n")
         .append("// Five behaviours per concept\n")
         .append("// Four statements per behaviour\n\n")
         .append("public model Scaling {\n\n");
        for (int i = 0; i < n; i++) {
            f.append("\tconcept Sample").append(1000 + i).append(" {\n");
            for (int p = 0; p < 9; p++)
                f.append("\t\tint field").append(p).append(";\n");
            for (int b = 0; b < 5; b++) {
                f.append("\n\t\tint compute").append(b).append("() {\n")
                 .append("\t\t\tint first = field").append(b).append(" + 1;\n")
                 .append("\t\t\tint second = field").append(b + 4).append(" + 2;\n")
                 .append("\t\t\tint total = first + second;\n")
                 .append("\t\t\treturn total;\n")
                 .append("\t\t}\n");
            }
            f.append("\t}\n");
        }
        String text = f.append("}\n").toString();
        if (text.lines().count() != 9 + 46 * n) throw new AssertionError("Line count");
        return text;
    }

    static String sha(String text) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args[0]));
        for (int n : SIZES) {
            String text = source(n);
            Files.writeString(dir.resolve(n + ".fml"), text);
            System.out.println(n + " " + text.lines().count() + " " + sha(text));
        }
    }
}
