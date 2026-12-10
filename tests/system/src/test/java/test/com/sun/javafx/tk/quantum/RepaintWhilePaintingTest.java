/*
 * Copyright (c) 2026, Oracle and/or its affiliates. All rights reserved.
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

package test.com.sun.javafx.tk.quantum;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.concurrent.CountDownLatch;
import com.sun.javafx.scene.SceneHelper;
import com.sun.javafx.tk.quantum.ViewSceneShim;
import javafx.application.Application;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import test.util.Util;

public class RepaintWhilePaintingTest {

    private static final CountDownLatch startupLatch = new CountDownLatch(1);

    private static Stage primaryStage;

    public static class TestApp extends Application {
        @Override
        public void start(Stage stage) {
            primaryStage = stage;
            stage.setScene(new Scene(new Group(), 100, 100));
            stage.setOnShown(e -> startupLatch.countDown());
            stage.show();
        }
    }

    @BeforeAll
    public static void setupOnce() throws Exception {
        Util.launch(startupLatch, TestApp.class);
    }

    @AfterAll
    public static void teardown() {
        Util.shutdown();
    }

    @Test
    public void repaintRequestedWhilePaintingIsNotLost() {
        Scene scene = primaryStage.getScene();
        Util.waitForIdle(scene);

        // Hold the scene in a frame and ask for a repaint without a scene change
        Util.runAndWait(() -> {
            SceneHelper.getPeer(scene).waitForRenderingToComplete();
            assertFalse(ViewSceneShim.setPainting(scene, true));
            SceneHelper.getPeer(scene).entireSceneNeedsRepaint();
            assertTrue(ViewSceneShim.hasDirtyScenes());
        });

        // The next pulse finds the frame still running and drops the scene
        Util.waitForIdle(scene, 1);

        Util.runAndWait(() -> {
            assertFalse(ViewSceneShim.hasDirtyScenes());
            ViewSceneShim.setPainting(scene, false);
            assertTrue(ViewSceneShim.hasDirtyScenes(), "Repaint request was lost");
        });
    }

    @Test
    public void repaintOfCleanSceneWhilePaintingRequestsNoFrame() {
        Scene scene = primaryStage.getScene();
        Util.waitForIdle(scene);

        Util.runAndWait(() -> {
            SceneHelper.getPeer(scene).waitForRenderingToComplete();
            assertFalse(ViewSceneShim.setPainting(scene, true));
            assertFalse(ViewSceneShim.hasDirtyScenes());
            ViewSceneShim.repaint(scene);
            ViewSceneShim.setPainting(scene, false);
            assertFalse(ViewSceneShim.hasDirtyScenes(), "Clean scene was marked dirty");
        });
    }

}
