/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.netbeans.core.windows.view.ui.slides;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Panel;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import org.netbeans.core.windows.Constants;
import org.netbeans.core.windows.WindowManagerImpl;

/**
 * Heavyweight AWT container hosting a slid-in window.
 * <p>
 * Swing components (TopComponents and their tabbed containers) are lightweight,
 * so a heavyweight component in the editor area (an AWT {@code Canvas}, an
 * embedded native browser, ...) is painted on top of a slid-in window.
 * Wrapping the slid-in component in a heavyweight {@link Panel} makes the
 * native z-order decide instead, and the slid-in window stays on top.
 * <p>
 * Like {@code JApplet}, the host is a {@link RootPaneContainer}: Swing then
 * skips the native background erase and routes native paint requests to the
 * {@code RepaintManager}, so the content is painted double buffered, without
 * flicker.
 */
public final class HeavyweightSlideHost extends Panel implements RootPaneContainer {

    private static final long serialVersionUID = 1L;

    private final JRootPane rootPane;
    private final Component content;

    private HeavyweightSlideHost(Component content) {
        super(new BorderLayout());
        this.content = content;
        setBackground(content.getBackground());
        rootPane = new JRootPane();
        rootPane.setOpaque(true);
        rootPane.getContentPane().setLayout(new BorderLayout());
        rootPane.getContentPane().add(content, BorderLayout.CENTER);
        add(rootPane, BorderLayout.CENTER);
    }

    @Override
    public JRootPane getRootPane() {
        return rootPane;
    }

    @Override
    public Container getContentPane() {
        return rootPane.getContentPane();
    }

    @Override
    public void setContentPane(Container contentPane) {
        rootPane.setContentPane(contentPane);
    }

    @Override
    public JLayeredPane getLayeredPane() {
        return rootPane.getLayeredPane();
    }

    @Override
    public void setLayeredPane(JLayeredPane layeredPane) {
        rootPane.setLayeredPane(layeredPane);
    }

    @Override
    public Component getGlassPane() {
        return rootPane.getGlassPane();
    }

    @Override
    public void setGlassPane(Component glassPane) {
        rootPane.setGlassPane(glassPane);
    }

    /**
     * Paints without clearing the background first: the Swing content covers
     * the whole host, so clearing only makes it flicker on every repaint.
     */
    @Override
    public void update(Graphics g) {
        paint(g);
    }

    /**
     * When the native window is moved or resized, the OS may keep or copy
     * stale pixels into it, which Swing does not know about. Lay out and
     * repaint the whole content after every bounds change.
     * <p>
     * Do not paint immediately: after a resize the peer replaces its surface
     * later, and for a {@link RootPaneContainer} the {@code RepaintManager}
     * does that right before its next paint. Painting now would draw on the
     * old, wrongly sized surface (empty or stretched frames).
     */
    @Override
    @SuppressWarnings("deprecation")
    public void reshape(int x, int y, int width, int height) {
        boolean changed = x != getX() || y != getY()
                || width != getWidth() || height != getHeight();
        super.reshape(x, y, width, height);
        if (changed) {
            validate();
            rootPane.repaint();
        }
    }

    /**
     * @return true if a component being slid in should be wrapped in a heavyweight host
     */
    static boolean shouldUse() {
        String mode = Constants.SLIDE_HEAVYWEIGHT;
        if ("true".equalsIgnoreCase(mode)) { //NOI18N
            return true;
        }
        if ("false".equalsIgnoreCase(mode)) { //NOI18N
            return false;
        }
        return WindowManagerImpl.getInstance().isHeavyWeightShowing();
    }

    /**
     * Wraps the given component in a new heavyweight host.
     * @param content slid-in component
     * @return the host, to be added to the layered pane instead of the content
     */
    static HeavyweightSlideHost wrap(Component content) {
        HeavyweightSlideHost host = findHost(content);
        if (host != null) {
            return host;
        }
        Container parent = content.getParent();
        if (parent != null) {
            parent.remove(content);
        }
        return new HeavyweightSlideHost(content);
    }

    /**
     * Removes the given component from its heavyweight host, if any.
     * @param content slid-in component
     */
    static void unwrap(Component content) {
        HeavyweightSlideHost host = findHost(content);
        if (host != null) {
            host.getContentPane().remove(content);
        }
    }

    /**
     * @param slidComp slid-in component
     * @return the heavyweight host of the given component, or the component
     * itself when it is not hosted. Use it to read or set the bounds of the
     * slid-in window in the layered pane, or to remove it from there.
     */
    public static Component hostOf(Component slidComp) {
        HeavyweightSlideHost host = findHost(slidComp);
        return host != null ? host : slidComp;
    }

    private static HeavyweightSlideHost findHost(Component c) {
        if (c == null) {
            return null;
        }
        HeavyweightSlideHost host = (HeavyweightSlideHost)
                SwingUtilities.getAncestorOfClass(HeavyweightSlideHost.class, c);
        return host != null && host.content == c ? host : null;
    }
}
