/*
 * Copyright (c) 2010, 2025, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */
package com.sun.glass.ui;

import com.sun.javafx.PlatformUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class Platform {

    public static final String MAC = "Mac";
    public static final String WINDOWS = "Win";
    public static final String GTK = "Gtk";
    public static final String GTK4 = "Gtk4";
    public static final String IOS = "Ios";
    public static final String HEADLESS = "Headless";
    public static final String UNKNOWN = "unknown";

    static private String type = null;

    static public synchronized String determinePlatform() {
        if (type == null) {

            // Provide for a runtime override, allowing EGL for example
            String userPlatform = System.getProperty("glass.platform");

            if (userPlatform != null) {
                if (userPlatform.equals("macosx"))
                   type = MAC;
                else if (userPlatform.equals("windows"))
                   type = WINDOWS;
                else if (userPlatform.equals("linux"))
                   type = GTK;
                else if (userPlatform.equals("gtk"))
                   type = GTK;
                else if (userPlatform.equals("gtk4"))
                   type = GTK4;
                else if (userPlatform.equals("ios"))
                   type = IOS;
                else if (userPlatform.equals("headless"))
                   type = HEADLESS;
                else
                   type = userPlatform;
                return type;
            }

            if (PlatformUtil.isMac()) {
                type = MAC;
            } else if (PlatformUtil.isWindows()) {
                type = WINDOWS;
            } else if (PlatformUtil.isLinux()) {
                type = isGtk4Usable() ? GTK4 : GTK;
            } else if (PlatformUtil.isIOS()) {
                type = IOS;
            }
        }

        return type;
    }

    private static final int MIN_GTK4_MINOR = 14;

    private static boolean isGtk4Usable() {
        return isWaylandSession() && findGtk4Minor() >= MIN_GTK4_MINOR;
    }

    private static boolean isWaylandSession() {
        String backend = System.getenv("GDK_BACKEND");
        if (backend != null && !backend.isBlank()) {
            String first = backend.split(",")[0].trim();
            if (!first.equals("wayland") && !first.equals("*")) {
                return false;
            }
        }
        String display = System.getenv("WAYLAND_DISPLAY");
        if (display == null || display.isEmpty()) {
            return false;
        }
        try {
            Path socket = Path.of(display);
            if (!socket.isAbsolute()) {
                String runtimeDir = System.getenv("XDG_RUNTIME_DIR");
                if (runtimeDir == null || runtimeDir.isEmpty()) {
                    return false;
                }
                socket = Path.of(runtimeDir, display);
            }
            return Files.exists(socket);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static int findGtk4Minor() {
        List<String> dirs = new ArrayList<>();
        String libraryPath = System.getenv("LD_LIBRARY_PATH");
        if (libraryPath != null) {
            dirs.addAll(List.of(libraryPath.split(":")));
        }
        dirs.addAll(List.of("/usr/lib64", "/usr/lib", "/lib64", "/lib",
                "/usr/lib/x86_64-linux-gnu", "/usr/lib/aarch64-linux-gnu",
                "/usr/local/lib64", "/usr/local/lib"));
        for (String dir : dirs) {
            if (dir.isEmpty()) {
                continue;
            }
            try {
                Path library = Path.of(dir, "libgtk-4.so.1");
                if (!Files.exists(library)) {
                    continue;
                }
                String[] parts = library.toRealPath().getFileName().toString().split("\\.");
                return parts.length >= 4 ? Integer.parseInt(parts[3]) / 100 : -1;
            } catch (Exception e) {
                return -1;
            }
        }
        return -1;
    }
}
