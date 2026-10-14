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
import com.bioinfo.omicsbridge.analysis.Participant;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.desktop.AppInfo;
import com.bioinfo.omicsbridge.desktop.i18n.Messages;
import com.bioinfo.omicsbridge.desktop.model.DesktopModel;
import com.bioinfo.omicsbridge.desktop.view.DocumentSaver;
import com.bioinfo.omicsbridge.desktop.view.FilePicker;
import com.bioinfo.omicsbridge.desktop.view.PickedFile;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Background;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.model.Omics;
import com.bioinfo.omicsbridge.report.ResultTableWriter;
import com.bioinfo.omicsbridge.service.Analysis;
import com.bioinfo.omicsbridge.service.AnalysisStatus;
import com.bioinfo.omicsbridge.service.LayerSummary;

import javafx.beans.binding.Bindings;
import javafx.scene.Parent;
import javafx.scene.control.TableColumn;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Connects {@link MainView} to {@link DesktopModel}. The view is filled again after every action.
 */
public final class MainController {

    /** Page of a pathway or a reaction on the Reactome website. */
    static final String REACTOME = "https://reactome.org/content/detail/";

    private final DesktopModel model;
    private final FilePicker files;
    private final DocumentSaver saver;
    private final Consumer<String> openUrl;
    private final Runnable quit;
    final MainView view = new MainView();
    private boolean filling;

    /**
     * Builds the controller.
     *
     * @param model application state
     * @param files how a table is chosen
     * @param saver how a table or a report is saved
     * @param openUrl opens a web address
     * @param quit closes the application
     */
    public MainController(
            DesktopModel model,
            FilePicker files,
            DocumentSaver saver,
            Consumer<String> openUrl,
            Runnable quit) {
        this.model = model;
        this.files = files;
        this.saver = saver;
        this.openUrl = openUrl;
        this.quit = quit;
        wire();
        refresh();
    }

    /** Root node, ready to put in a scene. */
    public Parent root() {
        return view.root();
    }

    private void wire() {
        view.genesItem.setOnAction(event -> openTable(Omics.GENE, "menu.genes"));
        view.metabolitesItem.setOnAction(event -> openTable(Omics.METABOLITE, "menu.metabolites"));
        view.exampleItem.setOnAction(
                event -> {
                    model.openExample();
                    refresh();
                });
        view.exportPathwaysItem.setOnAction(event -> export(ResultTableWriter.Table.PATHWAYS));
        view.exportCrossroadsItem.setOnAction(
                event -> export(ResultTableWriter.Table.CROSSROADS));
        view.quitItem.setOnAction(event -> quit.run());
        view.frenchItem.setOnAction(event -> language(Language.FR));
        view.englishItem.setOnAction(event -> language(Language.EN));
        view.smallerItem.setOnAction(event -> font(-1));
        view.largerItem.setOnAction(event -> font(1));
        view.resetFontItem.setOnAction(
                event -> {
                    model.resetFont();
                    refresh();
                });
        view.guideItem.setOnAction(event -> toggleHelp());
        view.kofiButton.setOnAction(event -> openUrl.accept(AppInfo.KOFI));
        view.websiteButton.setOnAction(event -> openUrl.accept(website()));
        view.applyButton.setOnAction(event -> apply());
        view.maxP.setOnAction(event -> apply());
        view.minFold.setOnAction(event -> apply());
        view.hubLimit.setOnAction(event -> apply());
        view.reportButton.setOnAction(event -> buildReport());
        view.reactomeButton.setOnAction(event -> openSelection());
        view.root().addEventFilter(KeyEvent.KEY_PRESSED, this::shortcut);
        cells(view.pathwayName, PathwayResult::name);
        cells(view.pathwayCategory, PathwayResult::category);
        cells(view.pathwayGenes, p -> hits(p.geneHits(), p.geneSize()));
        cells(view.pathwayMetabolites, p -> hits(p.metaboliteHits(), p.metaboliteSize()));
        cells(view.pathwayP, p -> scientific(p.p()));
        cells(view.pathwayQ, p -> scientific(p.q()));
        cells(view.reactionName, Crossroad::name);
        cells(view.reactionGenes, c -> participants(c.genes()));
        cells(view.reactionMetabolites, c -> participants(c.metabolites()));
        cells(
                view.reactionAgreement,
                c -> label(messages(), "agreement." + c.agreement().name()));
        cells(view.reactionScore, c -> String.format(Locale.US, "%.2f", c.score()));
    }

    private static <T> void cells(TableColumn<T, String> column, Function<T, String> text) {
        column.setCellValueFactory(
                cell -> Bindings.createStringBinding(() -> text.apply(cell.getValue())));
    }

    private void shortcut(KeyEvent event) {
        if (!event.isShortcutDown()) {
            return;
        }
        if (event.getCode() == KeyCode.MINUS) {
            font(-1);
        } else if (event.getCode() == KeyCode.EQUALS || event.getCode() == KeyCode.PLUS) {
            font(1);
        } else if (event.getCode() == KeyCode.DIGIT0) {
            model.resetFont();
            refresh();
        } else {
            return;
        }
        event.consume();
    }

    private void openTable(Omics omics, String titleKey) {
        PickedFile file = files.open(messages().get(titleKey));
        if (file == null) {
            return;
        }
        model.open(omics, file.content(), file.name());
        refresh();
    }

    private void language(Language language) {
        if (filling) {
            return;
        }
        model.language(language);
        refresh();
    }

    private void font(int delta) {
        model.changeFont(delta);
        refresh();
    }

    private void toggleHelp() {
        boolean show = !view.help.isVisible();
        view.help.setVisible(show);
        view.help.setManaged(show);
        view.help.setText(messages().guide());
    }

    private void apply() {
        String code;
        try {
            code =
                    model.setNumbers(
                            parse(view.maxP.getText()),
                            parse(view.minFold.getText()),
                            view.measured.isSelected(),
                            Integer.parseInt(view.hubLimit.getText().trim()));
        } catch (NumberFormatException e) {
            view.status.setText(explain(messages(), "NUMBER"));
            return;
        }
        if (code != null) {
            view.status.setText(explain(messages(), code));
            return;
        }
        refresh();
    }

    /** Reads a number typed with a decimal point or a decimal comma. */
    private static double parse(String text) {
        return Double.parseDouble(text.trim().replace(',', '.'));
    }

    private void export(ResultTableWriter.Table table) {
        if (model.analysis() == null) {
            view.status.setText(explain(messages(), "NO_TABLE"));
            return;
        }
        String name = "Omics-Bridge-" + table.name().toLowerCase(Locale.ROOT) + ".tsv";
        saver.saveText(name, model.export(table));
        view.status.setText(messages().get("status.saved"));
    }

    private void buildReport() {
        if (model.analysis() == null) {
            view.status.setText(explain(messages(), "NO_TABLE"));
            return;
        }
        saver.saveBytes("Omics-Bridge.pdf", model.report(view.reportTitle.getText()));
        view.status.setText(messages().get("status.saved"));
    }

    private void openSelection() {
        String id;
        if (view.tabs.getSelectionModel().getSelectedItem() == view.pathwaysTab) {
            PathwayResult pathway = view.pathways.getSelectionModel().getSelectedItem();
            id = pathway == null ? null : pathway.id();
        } else {
            Crossroad crossroad = view.crossroads.getSelectionModel().getSelectedItem();
            id = crossroad == null ? null : crossroad.reactionId();
        }
        if (id == null) {
            view.status.setText(explain(messages(), "NO_SELECTION"));
            return;
        }
        openUrl.accept(REACTOME + id);
    }

    private void refresh() {
        filling = true;
        Messages text = messages();
        view.root().setStyle("-fx-font-size: " + model.fontSize() + "px;");
        texts(text);
        AnalysisSettings settings = model.settings();
        view.maxP.setText(Double.toString(settings.maxAdjustedP()));
        view.minFold.setText(Double.toString(settings.minAbsLog2FoldChange()));
        view.hubLimit.setText(Integer.toString(settings.hubLimit()));
        view.measured.setSelected(settings.background() == Background.MEASURED);
        view.files.setText(
                MessageFormat.format(
                        text.get("status.files"),
                        fileName(text, model.study().genesText(), model.study().genesFile()),
                        fileName(
                                text,
                                model.study().metabolitesText(),
                                model.study().metabolitesFile())));
        Analysis analysis = model.analysis();
        if (analysis == null) {
            view.pathways.getItems().clear();
            view.crossroads.getItems().clear();
            view.network.show(null);
            view.summary.setText(text.get("status.ready"));
            view.unmapped.setText("");
        } else {
            view.pathways.getItems().setAll(analysis.pathways());
            view.crossroads.getItems().setAll(analysis.crossroads());
            view.network.show(
                    analysis.network(),
                    text.get("network.metabolites"),
                    text.get("network.reactions"),
                    text.get("network.genes"));
            view.summary.setText(summary(text, analysis));
            view.unmapped.setText(unmapped(text, analysis));
        }
        view.status.setText(error(text));
        if (view.help.isVisible()) {
            view.help.setText(text.guide());
        }
        filling = false;
    }

    private void texts(Messages text) {
        view.fileMenu.setText(text.get("menu.file"));
        view.genesItem.setText(text.get("menu.genes"));
        view.metabolitesItem.setText(text.get("menu.metabolites"));
        view.exampleItem.setText(text.get("menu.example"));
        view.exportPathwaysItem.setText(text.get("menu.exportPathways"));
        view.exportCrossroadsItem.setText(text.get("menu.exportCrossroads"));
        view.quitItem.setText(text.get("menu.quit"));
        view.optionsMenu.setText(text.get("menu.options"));
        view.languageMenu.setText(text.get("menu.language"));
        view.frenchItem.setText(text.get("menu.french"));
        view.englishItem.setText(text.get("menu.english"));
        view.fontMenu.setText(text.get("menu.font"));
        view.smallerItem.setText(text.get("menu.smaller"));
        view.largerItem.setText(text.get("menu.larger"));
        view.resetFontItem.setText(text.get("menu.reset"));
        view.helpMenu.setText(text.get("menu.help"));
        view.guideItem.setText(text.get("menu.guide"));
        view.frenchItem.setSelected(model.language() == Language.FR);
        view.englishItem.setSelected(model.language() == Language.EN);
        view.intro.setText(text.get("intro"));
        view.pLabel.setText(text.get("field.p"));
        view.foldLabel.setText(text.get("field.fold"));
        view.hubLabel.setText(text.get("field.hub"));
        view.measured.setText(text.get("field.measured"));
        view.applyButton.setText(text.get("field.apply"));
        view.reportTitle.setPromptText(text.get("field.title"));
        view.reportButton.setText(text.get("field.report"));
        view.reactomeButton.setText(text.get("field.reactome"));
        view.pathwaysTab.setText(text.get("tab.pathways"));
        view.crossroadsTab.setText(text.get("tab.crossroads"));
        view.networkTab.setText(text.get("tab.network"));
        view.pathwayName.setText(text.get("column.pathway"));
        view.pathwayCategory.setText(text.get("column.category"));
        view.pathwayGenes.setText(text.get("column.genes"));
        view.pathwayMetabolites.setText(text.get("column.metabolites"));
        view.pathwayP.setText(text.get("column.p"));
        view.pathwayQ.setText(text.get("column.q"));
        view.reactionName.setText(text.get("column.reaction"));
        view.reactionGenes.setText(text.get("column.genes"));
        view.reactionMetabolites.setText(text.get("column.metabolites"));
        view.reactionAgreement.setText(text.get("column.agreement"));
        view.reactionScore.setText(text.get("column.score"));
        view.author.setText(text.get("footer.author"));
        view.email.setText(AppInfo.CONTACT_EMAIL);
        view.availability.setText(text.get("footer.availability"));
        view.kofiButton.setText(text.get("footer.kofi"));
        view.websiteButton.setText(text.get("footer.website"));
        view.pathways.refresh();
        view.crossroads.refresh();
    }

    private String error(Messages text) {
        String message = explain(text, model.errorCode());
        if (model.errorLine() > 0) {
            return MessageFormat.format(text.get("error.line"), model.errorLine(), message);
        }
        return message;
    }

    private static String fileName(Messages text, String content, String name) {
        if (content == null) {
            return text.get("status.none");
        }
        return name.isBlank() ? "—" : name;
    }

    /**
     * One paragraph about both layers and the result.
     *
     * @param text current language
     * @param analysis the result
     * @return the summary
     */
    static String summary(Messages text, Analysis analysis) {
        LayerSummary genes = analysis.genes();
        LayerSummary metabolites = analysis.metabolites();
        String line =
                MessageFormat.format(
                        text.get("status.summary"),
                        genes.rows(),
                        genes.mapped(),
                        genes.differential(),
                        metabolites.rows(),
                        metabolites.mapped(),
                        metabolites.differential(),
                        analysis.significantPathways(),
                        analysis.crossroads().size());
        if (analysis.status() != AnalysisStatus.OK) {
            line = line + " " + text.get("analysis." + analysis.status().name());
        }
        if (analysis.simulated()) {
            line = line + " " + text.get("status.simulated");
        }
        return line;
    }

    /**
     * Identifiers that Reactome does not know, both layers together.
     *
     * @param text current language
     * @param analysis the result
     * @return the sentence, or blank when every row was recognised
     */
    static String unmapped(Messages text, Analysis analysis) {
        int count = analysis.genes().unmappedCount() + analysis.metabolites().unmappedCount();
        if (count == 0) {
            return "";
        }
        List<String> shown = new ArrayList<>(analysis.genes().unmapped());
        shown.addAll(analysis.metabolites().unmapped());
        String list = String.join(", ", shown);
        if (count > shown.size()) {
            list = list + ", …";
        }
        return MessageFormat.format(text.get("status.unmapped"), count, list);
    }

    private String website() {
        return model.language() == Language.FR ? AppInfo.WEBSITE_FR : AppInfo.WEBSITE_EN;
    }

    private Messages messages() {
        return Messages.of(model.language());
    }

    /**
     * Translates an error code. A missing translation becomes the generic message.
     *
     * @param text current language
     * @param code stable code, or {@code null}
     * @return the sentence shown in the status line
     */
    static String explain(Messages text, String code) {
        if (code == null || code.isBlank()) {
            return "";
        }
        return label(text, "error." + code);
    }

    /**
     * Looks up a key and falls back to the generic error when the key is absent.
     *
     * @param text current language
     * @param key message key
     * @return the text
     */
    static String label(Messages text, String key) {
        String value = text.get(key);
        if (value.startsWith("!")) {
            return text.get("error.unknown");
        }
        return value;
    }

    /**
     * Differential hits over the pathway size, followed by the first names.
     *
     * @param hits differential members
     * @param size members in Reactome
     * @return for example {@code 3/45 · HK2, LDHA, PKM}
     */
    static String hits(List<String> hits, int size) {
        String count = hits.size() + "/" + size;
        if (hits.isEmpty()) {
            return count;
        }
        String names = hits.stream().limit(6).collect(Collectors.joining(", "));
        return count + " · " + names + (hits.size() > 6 ? ", …" : "");
    }

    /**
     * Participants with their fold change.
     *
     * @param participants genes or metabolites of a reaction
     * @return for example {@code LDHA (+2.80), PKM (+1.90)}
     */
    static String participants(List<Participant> participants) {
        return participants.stream()
                .map(p -> String.format(Locale.US, "%s (%+.2f)", p.name(), p.log2FoldChange()))
                .collect(Collectors.joining(", "));
    }

    /**
     * Formats a p-value in scientific notation. Anything not finite is blank.
     *
     * @param value the number
     * @return the text
     */
    static String scientific(double value) {
        if (!Double.isFinite(value)) {
            return "";
        }
        return String.format(Locale.US, "%.2e", value);
    }
}
