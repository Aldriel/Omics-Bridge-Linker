/*
 * Copyright 2026 Maxime Ethier - Consultant en Bioinformatique/Biocomputing Consultant
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.bioinfo.omicsbridge.desktop.ui;

import com.bioinfo.omicsbridge.analysis.Network;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws the crossroad network in three columns: metabolites on the left, reactions in the middle,
 * genes on the right. The rows come from the core layout, so the drawing only scales them.
 */
final class NetworkCanvas extends Canvas {

    /** Width of the drawing, in pixels. */
    static final double WIDTH = 960;

    /** Vertical distance between two rows. */
    static final double ROW = 30;

    private static final double MARGIN = 40;
    private static final double NODE_WIDTH = 210;
    private static final double NODE_HEIGHT = 22;
    private static final Color INK = Color.web("#1c2430");
    private static final Color EDGE = Color.web("#8a94a3");
    private static final Color REACTION = Color.web("#e8e2d4");
    private static final Color NEUTRAL = Color.web("#d7dbe0");

    NetworkCanvas() {
        super(WIDTH, MARGIN * 2);
        setId("network");
    }

    /**
     * Replaces the drawing.
     *
     * @param network the layout, or {@code null} to clear
     * @param titles column titles: metabolites, reactions, genes
     */
    void show(Network network, String... titles) {
        int rows = network == null ? 0 : network.height();
        setHeight(MARGIN * 2 + rows * ROW);
        GraphicsContext g = getGraphicsContext2D();
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (network == null || network.nodes().isEmpty()) {
            return;
        }
        g.setFont(Font.font(12));
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFill(INK);
        for (Network.Kind kind : Network.Kind.values()) {
            g.fillText(titles[kind.ordinal()], x(kind), MARGIN / 2);
        }
        Map<String, Network.Node> byId = new HashMap<>();
        network.nodes().forEach(node -> byId.put(node.id(), node));
        g.setStroke(EDGE);
        g.setLineWidth(1);
        for (Network.Edge edge : network.edges()) {
            Network.Node reaction = byId.get(edge.reaction());
            Network.Node other = byId.get(edge.participant());
            double side = other.kind() == Network.Kind.GENE ? NODE_WIDTH / 2 : -NODE_WIDTH / 2;
            g.strokeLine(
                    x(reaction.kind()) + side,
                    y(reaction.row()),
                    x(other.kind()) - side,
                    y(other.row()));
        }
        for (Network.Node node : network.nodes()) {
            double left = x(node.kind()) - NODE_WIDTH / 2;
            double top = y(node.row()) - NODE_HEIGHT / 2;
            boolean reaction = node.kind() == Network.Kind.REACTION;
            g.setFill(reaction ? REACTION : color(node.log2FoldChange()));
            g.fillRoundRect(left, top, NODE_WIDTH, NODE_HEIGHT, 10, 10);
            g.setStroke(INK);
            g.strokeRoundRect(left, top, NODE_WIDTH, NODE_HEIGHT, 10, 10);
            g.setFill(INK);
            g.fillText(shorten(node.label()), x(node.kind()), y(node.row()));
        }
    }

    /**
     * Fill of a measured node: red when up, blue when down, stronger with a larger change.
     *
     * @param log2FoldChange the change, or NaN when not measured
     * @return the colour
     */
    static Color color(double log2FoldChange) {
        if (!Double.isFinite(log2FoldChange) || log2FoldChange == 0) {
            return NEUTRAL;
        }
        double strength = 0.25 + 0.6 * Math.min(1, Math.abs(log2FoldChange) / 4);
        Color base = log2FoldChange > 0 ? Color.web("#c0392b") : Color.web("#2c6fbb");
        return Color.WHITE.interpolate(base, strength);
    }

    /**
     * Keeps a label inside its box.
     *
     * @param label full label
     * @return at most 30 characters
     */
    static String shorten(String label) {
        return label.length() <= 30 ? label : label.substring(0, 29) + "…";
    }

    private static double x(Network.Kind kind) {
        return switch (kind) {
            case METABOLITE -> MARGIN + NODE_WIDTH / 2;
            case REACTION -> WIDTH / 2;
            case GENE -> WIDTH - MARGIN - NODE_WIDTH / 2;
        };
    }

    private static double y(int row) {
        return MARGIN + ROW / 2 + row * ROW;
    }
}
