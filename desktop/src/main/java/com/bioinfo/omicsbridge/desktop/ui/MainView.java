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

import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.PathwayResult;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * JavaFX view: menus, thresholds, the pathway and crossroad tables, the network, the footer and
 * the status line. It displays state and exposes the controls; it computes nothing.
 */
public final class MainView {

    final MenuItem genesItem = new MenuItem();
    final MenuItem metabolitesItem = new MenuItem();
    final MenuItem exampleItem = new MenuItem();
    final MenuItem exportPathwaysItem = new MenuItem();
    final MenuItem exportCrossroadsItem = new MenuItem();
    final MenuItem quitItem = new MenuItem();
    final RadioMenuItem frenchItem = new RadioMenuItem();
    final RadioMenuItem englishItem = new RadioMenuItem();
    final MenuItem smallerItem = new MenuItem();
    final MenuItem largerItem = new MenuItem();
    final MenuItem resetFontItem = new MenuItem();
    final MenuItem guideItem = new MenuItem();
    final Menu fileMenu = new Menu();
    final Menu optionsMenu = new Menu();
    final Menu languageMenu = new Menu();
    final Menu fontMenu = new Menu();
    final Menu helpMenu = new Menu();
    final Label intro = new Label();
    final Label files = new Label();
    final Label pLabel = new Label();
    final TextField maxP = field();
    final Label foldLabel = new Label();
    final TextField minFold = field();
    final Label hubLabel = new Label();
    final TextField hubLimit = field();
    final CheckBox measured = new CheckBox();
    final Button applyButton = new Button();
    final TextField reportTitle = new TextField();
    final Button reportButton = new Button();
    final Button reactomeButton = new Button();
    final Label summary = new Label();
    final Label unmapped = new Label();
    final TabPane tabs = new TabPane();
    final Tab pathwaysTab = new Tab();
    final Tab crossroadsTab = new Tab();
    final Tab networkTab = new Tab();
    final TableView<PathwayResult> pathways = new TableView<>();
    final TableColumn<PathwayResult, String> pathwayName = new TableColumn<>();
    final TableColumn<PathwayResult, String> pathwayCategory = new TableColumn<>();
    final TableColumn<PathwayResult, String> pathwayGenes = new TableColumn<>();
    final TableColumn<PathwayResult, String> pathwayMetabolites = new TableColumn<>();
    final TableColumn<PathwayResult, String> pathwayP = new TableColumn<>();
    final TableColumn<PathwayResult, String> pathwayQ = new TableColumn<>();
    final TableView<Crossroad> crossroads = new TableView<>();
    final TableColumn<Crossroad, String> reactionName = new TableColumn<>();
    final TableColumn<Crossroad, String> reactionGenes = new TableColumn<>();
    final TableColumn<Crossroad, String> reactionMetabolites = new TableColumn<>();
    final TableColumn<Crossroad, String> reactionAgreement = new TableColumn<>();
    final TableColumn<Crossroad, String> reactionScore = new TableColumn<>();
    final NetworkCanvas network = new NetworkCanvas();
    final TextArea help = new TextArea();
    final Label status = new Label();
    final Button kofiButton = new Button();
    final Button websiteButton = new Button();
    final Label availability = new Label();
    final Label author = new Label();
    final Label email = new Label();
    private final BorderPane root = new BorderPane();

    /** Builds the window contents. */
    public MainView() {
        ToggleGroup languages = new ToggleGroup();
        frenchItem.setToggleGroup(languages);
        englishItem.setToggleGroup(languages);
        fileMenu.getItems()
                .addAll(
                        genesItem,
                        metabolitesItem,
                        exampleItem,
                        new SeparatorMenuItem(),
                        exportPathwaysItem,
                        exportCrossroadsItem,
                        new SeparatorMenuItem(),
                        quitItem);
        languageMenu.getItems().addAll(frenchItem, englishItem);
        fontMenu.getItems().addAll(smallerItem, largerItem, resetFontItem);
        optionsMenu.getItems().addAll(languageMenu, fontMenu);
        helpMenu.getItems().add(guideItem);
        MenuBar bar = new MenuBar(fileMenu, optionsMenu, helpMenu);
        pathways.getColumns()
                .addAll(
                        List.of(
                                pathwayName,
                                pathwayCategory,
                                pathwayGenes,
                                pathwayMetabolites,
                                pathwayP,
                                pathwayQ));
        pathwayName.setPrefWidth(320);
        pathwayCategory.setPrefWidth(200);
        pathwayGenes.setPrefWidth(220);
        pathwayMetabolites.setPrefWidth(220);
        crossroads.getColumns()
                .addAll(
                        List.of(
                                reactionName,
                                reactionGenes,
                                reactionMetabolites,
                                reactionAgreement,
                                reactionScore));
        reactionName.setPrefWidth(320);
        reactionGenes.setPrefWidth(240);
        reactionMetabolites.setPrefWidth(280);
        pathways.setId("pathways");
        crossroads.setId("crossroads");
        pathwaysTab.setContent(pathways);
        crossroadsTab.setContent(crossroads);
        networkTab.setContent(new ScrollPane(network));
        tabs.getTabs().addAll(pathwaysTab, crossroadsTab, networkTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setId("tabs");
        VBox.setVgrow(tabs, Priority.ALWAYS);
        help.setEditable(false);
        help.setWrapText(true);
        help.setVisible(false);
        help.setManaged(false);
        help.setPrefRowCount(12);
        help.setId("helpText");
        status.setId("status");
        summary.setId("summary");
        summary.setWrapText(true);
        unmapped.setId("unmapped");
        unmapped.setWrapText(true);
        files.setId("files");
        maxP.setId("maxP");
        minFold.setId("minFold");
        hubLimit.setId("hubLimit");
        measured.setId("measured");
        applyButton.setId("applyButton");
        reportTitle.setId("reportTitle");
        reportButton.setId("reportButton");
        reactomeButton.setId("reactomeButton");
        exampleItem.setId("exampleItem");
        kofiButton.setId("kofiButton");
        websiteButton.setId("websiteButton");
        author.setId("author");
        email.setId("email");
        availability.setId("availability");
        HBox thresholds =
                new HBox(
                        8, pLabel, maxP, foldLabel, minFold, hubLabel, hubLimit, measured,
                        applyButton);
        thresholds.setAlignment(Pos.CENTER_LEFT);
        HBox actions = new HBox(8, reportTitle, reportButton, reactomeButton);
        VBox center = new VBox(8, intro, files, thresholds, actions, summary, unmapped, tabs, help);
        center.setPadding(new Insets(12));
        root.setTop(bar);
        root.setCenter(center);
        root.setBottom(footer());
        root.getStyleClass().add("omicsbridge-root");
        root.setId("root");
    }

    /** Root node of the window. */
    public Parent root() {
        return root;
    }

    private VBox footer() {
        HBox box = new HBox(12, author, email, websiteButton, availability, kofiButton);
        box.setPadding(new Insets(8, 12, 8, 12));
        box.getStyleClass().add("footer");
        status.setPadding(new Insets(4, 12, 4, 12));
        return new VBox(status, box);
    }

    private static TextField field() {
        TextField field = new TextField();
        field.setMaxWidth(90);
        return field;
    }
}
