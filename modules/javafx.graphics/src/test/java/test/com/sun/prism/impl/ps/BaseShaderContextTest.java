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

package test.com.sun.prism.impl.ps;

import com.sun.glass.ui.Screen;
import com.sun.javafx.geom.Rectangle;
import com.sun.javafx.geom.transform.BaseTransform;
import com.sun.javafx.sg.prism.NGCamera;
import com.sun.prism.CompositeMode;
import com.sun.prism.Graphics;
import com.sun.prism.RTTexture;
import com.sun.prism.RenderTarget;
import com.sun.prism.Texture;
import com.sun.prism.impl.ps.BaseShaderContext;
import com.sun.prism.impl.ps.BaseShaderGraphics;
import com.sun.prism.paint.Color;
import com.sun.prism.ps.Shader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class BaseShaderContextTest {

    private StubContext context;
    private StubGraphics graphics;

    @BeforeEach
    public void setUp() {
        context = new StubContext();
        graphics = new StubGraphics(context, new StubRenderTarget());
    }

    @Test
    public void testEqualClipDoesNotUpdateClip() {
        graphics.setClipRect(new Rectangle(10, 20, 30, 40));
        context.validateClearOp(graphics);
        graphics.setClipRect(new Rectangle(10, 20, 30, 40));
        context.validateClearOp(graphics);
        assertEquals(1, context.clipUpdates);
    }

    @Test
    public void testChangedClipUpdatesClip() {
        graphics.setClipRect(new Rectangle(10, 20, 30, 40));
        context.validateClearOp(graphics);
        graphics.setClipRect(new Rectangle(10, 20, 30, 50));
        context.validateClearOp(graphics);
        graphics.setClipRect(null);
        context.validateClearOp(graphics);
        assertEquals(3, context.clipUpdates);
    }

    @Test
    public void testRenderTargetSwitchUpdatesClip() {
        StubGraphics other = new StubGraphics(context, new StubRenderTarget());
        graphics.setClipRect(new Rectangle(10, 20, 30, 40));
        other.setClipRect(new Rectangle(10, 20, 30, 40));
        context.validateClearOp(graphics);
        context.validateClearOp(other);
        context.validateClearOp(graphics);
        assertEquals(3, context.clipUpdates);
    }

    @Test
    public void testResetLastClipUpdatesClip() {
        graphics.setClipRect(new Rectangle(10, 20, 30, 40));
        context.validateClearOp(graphics);
        context.resetLastClip();
        context.validateClearOp(graphics);
        assertEquals(2, context.clipUpdates);
    }

    private static class StubContext extends BaseShaderContext {
        private final State state = new State();
        private int clipUpdates;

        StubContext() {
            super(null, null, 16);
        }

        void resetLastClip() {
            resetLastClip(state);
        }

        @Override
        protected State updateRenderTarget(RenderTarget target, NGCamera camera, boolean depthTest) {
            return state;
        }

        @Override
        protected void updateClipRect(Rectangle clipRect) {
            clipUpdates++;
        }

        @Override
        protected void updateTexture(int texUnit, Texture tex) {
        }

        @Override
        protected void updateShaderTransform(Shader shader, BaseTransform xform) {
        }

        @Override
        protected void updateWorldTransform(BaseTransform xform) {
        }

        @Override
        protected void updateCompositeMode(CompositeMode mode) {
        }

        @Override
        public void blit(RTTexture srcRTT, RTTexture dstRTT,
                         int srcX0, int srcY0, int srcX1, int srcY1,
                         int dstX0, int dstY0, int dstX1, int dstY1) {
        }

        @Override
        protected void renderQuads(float[] coordArray, byte[] colorArray, int numVertices) {
        }
    }

    private static class StubGraphics extends BaseShaderGraphics {
        StubGraphics(BaseShaderContext context, RenderTarget target) {
            super(context, target);
        }

        @Override
        public void clear(Color color) {
        }

        @Override
        public void sync() {
        }
    }

    private static class StubRenderTarget implements RenderTarget {
        @Override public Screen getAssociatedScreen() { return null; }
        @Override public Graphics createGraphics() { return null; }
        @Override public boolean isOpaque() { return true; }
        @Override public void setOpaque(boolean opaque) { }
        @Override public boolean isMSAA() { return false; }
        @Override public int getPhysicalWidth() { return 100; }
        @Override public int getPhysicalHeight() { return 100; }
        @Override public int getContentX() { return 0; }
        @Override public int getContentY() { return 0; }
        @Override public int getContentWidth() { return 100; }
        @Override public int getContentHeight() { return 100; }
    }
}
