/* Original BYG project source backup. MIT. Caches and signing secrets excluded. */
package com.shakil.byg.editor;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class ProjectBackup {
    public static final int MAX_FILES = 50000;
    public static final long MAX_BYTES = 2L * 1024 * 1024 * 1024;
    private ProjectBackup() { }
    public static void write(File project, ZipOutputStream zip) throws IOException {
        write(project,zip,false);
    }
    public static void write(File project, ZipOutputStream zip, boolean portable) throws IOException {
        File root = project.getCanonicalFile();
        if (!new File(root, "project.godot").isFile()) throw new IOException("The BYG project configuration is missing.");
        zip.setLevel(6);
        walk(root, root, zip, new long[]{0, 0, 0}, 0,portable);
    }
    private static boolean excluded(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.equals(".godot") || lower.equals(".git") || lower.equals(".android")
            || lower.equals("export_credentials.cfg") || lower.endsWith(".keystore")
            || lower.endsWith(".jks") || lower.endsWith(".p12") || lower.endsWith(".pfx");
    }
    private static void walk(File root, File dir, ZipOutputStream zip, long[] budget, int depth, boolean portable) throws IOException {
        if (depth > 64 || ++budget[2] > MAX_FILES) throw new IOException("Project exceeds the backup directory limit.");
        File[] files = dir.listFiles();
        if (files == null) throw new IOException("Unable to read " + dir);
        Arrays.sort(files, Comparator.comparing(File::getName));
        String base = root.getCanonicalPath() + File.separator;
        byte[] buffer = new byte[32768];
        for (File file : files) {
            if (excluded(file.getName())) continue;
            File canonical = file.getCanonicalFile();
            // Never follow symlinks, including in-root links that could make cycles.
            if (!canonical.equals(file.getAbsoluteFile()) || !canonical.getPath().startsWith(base)) continue;
            if (file.isDirectory()) { walk(root, file, zip, budget, depth + 1,portable); continue; }
            if (!file.isFile()) continue;
            if (++budget[0] > MAX_FILES) throw new IOException("Backup limit: 50,000 files.");
            String relative = canonical.getPath().substring(base.length()).replace(File.separatorChar, '/');
            // Both ZIP and BYG preserve the official project.godot configuration.
            ZipEntry entry = new ZipEntry(root.getName() + "/" + relative);
            entry.setTime(file.lastModified());
            zip.putNextEntry(entry);
            try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
                int n;
                while ((n = in.read(buffer)) != -1) {
                    budget[1] += n;
                    if (budget[1] > MAX_BYTES) throw new IOException("Backup limit: 2 GB.");
                    zip.write(buffer, 0, n);
                }
            }
            zip.closeEntry();
        }
    }
}
