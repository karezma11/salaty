package com.salah.app;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Once: copies the framework's and the libraries' resources into one folder, without the languages and the
 * densities the app never meets (reading them all takes a minute). args: framework_res.jar, transforms, out
 */
public final class RealUnpack {

    private static final Pattern SKIP = Pattern.compile(
            "(raw|xml)(-.*)?|.*-(ldpi|hdpi|xxxhdpi|tvdpi|watch|car|television|vrheadset|large|xlarge|mcc\\d+.*|[a-z]{2,3}-r[A-Z]{2}.*|b\\+.*)(-.*)?");
    private static final Pattern LANGUAGE = Pattern.compile("(values|drawable|raw)-(?!ar$)[a-z]{2,3}");
    /** Lists the resource reader does not know; they only matter to the platform build. */
    private static final Pattern LISTS = Pattern.compile("values/(public.*|symbols)\\.xml");

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[2]);
        Map<String, String> best = new HashMap<>(); // drawable name -> its sharpest folder
        try (ZipFile zip = new ZipFile(args[0])) {
            for (int pass = 0; pass < 2; pass++) {
                for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
                    ZipEntry z = e.nextElement();
                    if (z.isDirectory() || !z.getName().startsWith("res/")) continue;
                    String name = z.getName().substring(4), folder = name.substring(0, name.indexOf('/'));
                    if (!wanted(folder) || LISTS.matcher(name).matches()) continue;
                    String file = name.substring(folder.length() + 1);
                    boolean dense = folder.matches("drawable-(mdpi|xhdpi|xxhdpi)");
                    if (pass == 0) {
                        if (dense) best.merge(file, folder, (a, b) -> a.length() >= b.length() ? a : b);
                        continue;
                    }
                    if (dense && !best.get(file).equals(folder)) continue;
                    Path to = out.resolve("fw").resolve(name);
                    Files.createDirectories(to.getParent());
                    try (InputStream in = zip.getInputStream(z)) {
                        if (folder.startsWith("values")) {
                            String xml = new String(in.readAllBytes(), "UTF-8");
                            Files.writeString(to, xml.lines().filter(l -> !l.contains("<java-symbol "))
                                    .collect(Collectors.joining("\n")));
                        } else {
                            Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
            }
        }
        patchFonts(Path.of(args[1]), out);
        List<Path> libs;
        try (Stream<Path> all = Files.walk(Path.of(args[1]), 4)) {
            libs = all.filter(p -> p.getFileName().toString().equals("res") && Files.isDirectory(p)
                    && p.getParent().getParent().getFileName().toString().equals("transformed"))
                    .collect(Collectors.toList());
        }
        for (Path res : libs) {
            for (File folder : res.toFile().listFiles(File::isDirectory)) {
                if (!wanted(folder.getName())) continue;
                Path to = out.resolve("libs").resolve(res.getParent().getFileName()).resolve(folder.getName());
                Files.createDirectories(to);
                for (File f : folder.listFiles()) {
                    Files.copy(f.toPath(), to.resolve(f.getName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    /**
     * ResourcesCompat.getFont refuses a font whose path does not start with "res/" (ours are real files on disk).
     * Empties that text in the class file: a length and its bytes, everything else refers to it by number.
     */
    private static void patchFonts(Path transforms, Path out) throws IOException {
        String name = "androidx/core/content/res/ResourcesCompat.class";
        Path jar;
        try (Stream<Path> all = Files.walk(transforms, 5)) {
            jar = all.filter(p -> p.getFileName().toString().equals("classes.jar")
                    && p.toString().replace('\\', '/').matches(".*/transformed/(jetified-)?core-\\d[^/]*/jars/classes\\.jar"))
                    .findFirst().orElseThrow();
        }
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            String bytes = new String(zip.getInputStream(zip.getEntry(name)).readAllBytes(), "ISO-8859-1");
            String was = "\u0001\u0000\u0004res/";
            if (!bytes.contains(was)) throw new IOException("ResourcesCompat changed: fonts through it will be null");
            Path to = out.resolve("patched").resolve(name);
            Files.createDirectories(to.getParent());
            Files.write(to, bytes.replace(was, "\u0001\u0000\u0000").getBytes("ISO-8859-1"));
        }
    }

    private static boolean wanted(String folder) {
        if (folder.equals("xml") || folder.equals("values-ar-rEG")) return true;
        return !SKIP.matcher(folder).matches() && !LANGUAGE.matcher(folder).matches();
    }
}
