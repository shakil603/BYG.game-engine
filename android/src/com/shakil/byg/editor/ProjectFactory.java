/* Original BYG empty-project scaffolding. MIT. No sample game or demo content. */
package com.shakil.byg.editor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class ProjectFactory {
    private ProjectFactory() { }

    public static String safeFolder(String name) {
        String clean = name.trim().replaceAll("[^\\p{L}\\p{M}\\p{N}._-]+", "-").replaceAll("^[.\\-]+|[.\\-]+$", "");
        if (clean.codePointCount(0, clean.length()) > 60) clean = clean.substring(0, clean.offsetByCodePoints(0, 60));
        return clean.isEmpty() ? "untitled-project" : clean;
    }
    public static String quote(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }
    public static String projectText(String name, boolean threeD) {
        return "; Created by BYG Native Engine. This is an empty, user-owned project.\n"
            + "config_version=5\n\n[application]\n"
            + "config/name=\"" + quote(name) + "\"\n"
            + "run/main_scene=\"res://scenes/Main.tscn\"\n"
            + "config/features=PackedStringArray(\"4.7\", \"GL Compatibility\")\n"
            + "config/icon=\"res://icon.svg\"\n"
            + "boot_splash/show_image=false\n"
            + "boot_splash/bg_color=Color(0, 0, 0, 1)\n\n"
            + "[display]\nwindow/size/viewport_width=1280\nwindow/size/viewport_height=720\nwindow/stretch/mode=\"canvas_items\"\n\n"
            + "[rendering]\nrenderer/rendering_method=\"gl_compatibility\"\nrenderer/rendering_method.mobile=\"gl_compatibility\"\n"
            + "environment/defaults/default_clear_color=Color(0, 0, 0, 1)\n";
    }
    public static String sceneText(boolean threeD) {
        return "[gd_scene format=3]\n\n[node name=\"Main\" type=\"" + (threeD ? "Node3D" : "Node2D") + "\"]\n";
    }
    public static File create(File workspace, String name, boolean threeD, String icon) throws IOException {
        String title = name.trim();
        if (title.isEmpty() || title.codePointCount(0, title.length()) > 80) throw new IOException("Use a project name between 1 and 80 characters.");
        if (!workspace.exists() && !workspace.mkdirs()) throw new IOException("Cannot create the workspace folder. Check storage access.");
        if (!workspace.isDirectory() || !workspace.canWrite()) throw new IOException("The workspace is not writable. Choose another folder.");
        File project = new File(workspace, safeFolder(title));
        String base = project.getName();
        int suffix = 2;
        while (project.exists() && suffix < 1000) project = new File(workspace, base + "-" + suffix++);
        if (project.exists()) throw new IOException("Too many projects with that name.");
        String parent = workspace.getCanonicalPath() + File.separator;
        if (!project.getCanonicalPath().startsWith(parent)) throw new IOException("Invalid project folder.");
        if (!project.mkdir()) throw new IOException("Could not create the project folder.");
        try {
            File scenes = new File(project, "scenes");
            if (!scenes.mkdir()) throw new IOException("Could not create the scenes folder.");
            write(new File(project, "project.godot"), projectText(title, threeD));
            write(new File(scenes, "Main.tscn"), sceneText(threeD));
            write(new File(project, "icon.svg"), icon);
            write(new File(project, ".gitignore"), ".godot/\n.android/\nexport_credentials.cfg\n*.keystore\n*.jks\n");
            write(new File(project, "README.md"), "# " + title + "\n\nYour own empty " + (threeD ? "3D" : "2D") + " project.\n\nOnly an empty Main node is provided. No sample game, scripts, models, or demo assets are installed. Add your own nodes, assets, and GDScript in the native editor. Save your work and keep a backup of this whole folder.\n\nThe default launcher icon is original BYG artwork under MIT; you may replace it with your own. No engine splash or watermark is required.\n");
            return project;
        } catch (IOException error) {
            eraseFresh(project);
            throw error;
        }
    }
    private static void write(File file, String text) throws IOException {
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(text.getBytes(StandardCharsets.UTF_8));
            stream.flush();
            stream.getFD().sync();
        }
    }
    private static void eraseFresh(File dir) {
        File[] children = dir.listFiles();
        if (children != null) for (File f : children) { if (f.isDirectory()) eraseFresh(f); else f.delete(); }
        dir.delete();
    }
}
