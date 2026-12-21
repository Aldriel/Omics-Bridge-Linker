package com.bioinfo.omicsbridge.desktop.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.analysis.Network;
import com.bioinfo.omicsbridge.analysis.Participant;
import com.bioinfo.omicsbridge.desktop.AppInfo;
import com.bioinfo.omicsbridge.desktop.FxThread;
import com.bioinfo.omicsbridge.desktop.i18n.Messages;
import com.bioinfo.omicsbridge.desktop.model.DesktopModel;
import com.bioinfo.omicsbridge.desktop.prefs.UserPreferences;
import com.bioinfo.omicsbridge.desktop.view.DocumentSaver;
import com.bioinfo.omicsbridge.desktop.view.FilePicker;
import com.bioinfo.omicsbridge.desktop.view.PickedFile;
import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.service.Analysis;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;
import com.bioinfo.omicsbridge.service.Study;

import javafx.event.ActionEvent;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

/** The window, driven like a user on headless JavaFX. */
class MainWindowTest {

    @BeforeAll
    static void javaFx() {
        FxThread.start();
    }

    @Test
    void aBiologistLinksTheExampleAndSavesEverything() {
        AtomicReference<PickedFile> picked = new AtomicReference<>();
        List<String> titles = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        List<byte[]> bytes = new ArrayList<>();
        boolean[] quit = {false};
        Preferences node = Preferences.userRoot().node("omicsbridge-ui-" + UUID.randomUUID());
        UserPreferences preferences = new UserPreferences(node);
        preferences.language(Language.EN);
        DesktopModel model = new DesktopModel(new OmicsBridgeService(), preferences);
        FilePicker files =
                title -> {
                    titles.add(title);
                    return picked.get();
                };
        DocumentSaver saver =
                new DocumentSaver() {
                    @Override
                    public void saveText(String suggestedName, String content) {
                        texts.add(content);
                    }

                    @Override
                    public void saveBytes(String suggestedName, byte[] content) {
                        bytes.add(content);
                    }
                };
        FxThread.run(
                () -> {
                    MainController controller =
                            new MainController(
                                    model, files, saver, urls::add, () -> quit[0] = true);
                    MainView view = controller.view;
                    Stage stage = new Stage();
                    stage.setScene(new Scene(controller.root(), 1200, 800));
                    stage.show();
                    view.reportButton.fire();
                    assertEquals("Open a table first.", view.status.getText());
                    view.exportPathwaysItem.fire();
                    view.genesItem.fire();
                    assertEquals("Open the gene table…", titles.get(0));
                    picked.set(new PickedFile("bad.tsv", "a\tb\nx\ty\n".getBytes()));
                    view.genesItem.fire();
                    assertFalse(view.status.getText().isBlank());
                    picked.set(
                            new PickedFile(
                                    "bad.tsv",
                                    "id\tlog2FC\tpadj\nA\t1\t0.01\nB\tx\t0.1\n".getBytes()));
                    view.metabolitesItem.fire();
                    assertTrue(view.status.getText().startsWith("Line 3"));
                    picked.set(null);
                    view.exampleItem.fire();
                    assertTrue(view.summary.getText().contains("Simulated"));
                    assertTrue(view.unmapped.getText().contains("LOC105379"));
                    TableView<?> pathways = (TableView<?>) stage.getScene().lookup("#pathways");
                    assertTrue(pathways.getItems().size() > 0);
                    readAll(view.pathways, view.pathwayName, view.pathwayCategory);
                    readAll(view.pathways, view.pathwayGenes, view.pathwayMetabolites);
                    readAll(view.pathways, view.pathwayP, view.pathwayQ);
                    readAll(view.crossroads, view.reactionName, view.reactionGenes);
                    readAll(view.crossroads, view.reactionMetabolites, view.reactionAgreement);
                    readAll(view.crossroads, view.reactionScore, view.reactionScore);
                    assertTrue(view.network.getHeight() > 200);
                    view.reactomeButton.fire();
                    assertEquals("Select a row first.", view.status.getText());
                    view.pathways.getSelectionModel().select(0);
                    view.reactomeButton.fire();
                    view.tabs.getSelectionModel().select(view.crossroadsTab);
                    view.reactomeButton.fire();
                    view.crossroads.getSelectionModel().select(0);
                    view.reactomeButton.fire();
                    assertTrue(urls.contains(MainController.REACTOME + "R-HSA-70510"));
                    view.exportPathwaysItem.fire();
                    view.exportCrossroadsItem.fire();
                    view.reportTitle.setText("Hypoxia");
                    view.reportButton.fire();
                    assertEquals("Saved.", view.status.getText());
                    String author = ((Labeled) stage.getScene().lookup("#author")).getText();
                    assertTrue(author.contains("Metabolix"));
                    view.frenchItem.fire();
                    assertTrue(view.summary.getText().contains("simulée"));
                    view.largerItem.fire();
                    assertTrue(controller.root().getStyle().contains("14px"));
                    view.websiteButton.fire();
                    view.guideItem.fire();
                    assertTrue(stage.getScene().lookup("#helpText").isVisible());
                    view.englishItem.fire();
                    view.websiteButton.fire();
                    view.guideItem.fire();
                    view.maxP.setText("nope");
                    view.maxP.fireEvent(new ActionEvent());
                    assertEquals("Enter a number.", view.status.getText());
                    view.maxP.setText("2");
                    view.applyButton.fire();
                    assertTrue(view.status.getText().contains("adjusted p"));
                    view.maxP.setText("0,01");
                    view.minFold.setText("2");
                    view.hubLimit.setText("80");
                    view.measured.setSelected(true);
                    view.hubLimit.fireEvent(new ActionEvent());
                    assertEquals("80", view.hubLimit.getText());
                    assertTrue(view.measured.isSelected());
                    view.minFold.setText("1");
                    view.minFold.fireEvent(new ActionEvent());
                    view.minFold.setText("19.5");
                    view.applyButton.fire();
                    assertTrue(view.summary.getText().contains("No feature"));
                    shortcut(controller.root(), KeyCode.A, false);
                    shortcut(controller.root(), KeyCode.A, true);
                    shortcut(controller.root(), KeyCode.MINUS, true);
                    shortcut(controller.root(), KeyCode.EQUALS, true);
                    shortcut(controller.root(), KeyCode.PLUS, true);
                    shortcut(controller.root(), KeyCode.DIGIT0, true);
                    view.smallerItem.fire();
                    view.resetFontItem.fire();
                    picked.set(
                            new PickedFile(
                                    "genes.tsv",
                                    WarburgStudy.genesText().getBytes(StandardCharsets.UTF_8)));
                    view.genesItem.fire();
                    assertTrue(view.files.getText().contains("genes.tsv"));
                    picked.set(
                            new PickedFile(
                                    "  ",
                                    "gene,logFC\nLDHA,2\n".getBytes(StandardCharsets.UTF_8)));
                    view.genesItem.fire();
                    assertTrue(view.files.getText().contains("—"));
                    Language before = model.language();
                    Field filling = MainController.class.getDeclaredField("filling");
                    filling.setAccessible(true);
                    filling.setBoolean(controller, true);
                    view.frenchItem.fire();
                    assertEquals(before, model.language());
                    filling.setBoolean(controller, false);
                    view.quitItem.fire();
                    stage.close();
                });
        assertTrue(quit[0]);
        assertTrue(urls.contains(AppInfo.WEBSITE_EN));
        assertTrue(urls.contains(AppInfo.WEBSITE_FR));
        assertTrue(texts.get(0).startsWith("pathway_id"));
        assertTrue(texts.get(1).contains("R-HSA-70510"));
        assertTrue(bytes.get(0).length > 4);
    }

    @Test
    void theFormattersStayShortAndReadable() {
        Messages english = Messages.of(Language.EN);
        assertEquals("", MainController.explain(english, null));
        assertEquals("", MainController.explain(english, " "));
        assertEquals("The table could not be read.", MainController.explain(english, "NOPE"));
        assertEquals("", MainController.scientific(Double.NaN));
        assertEquals("1.50e-03", MainController.scientific(0.0015));
        assertEquals("0/12", MainController.hits(List.of(), 12));
        assertEquals(
                "7/40 · A, B, C, D, E, F, …",
                MainController.hits(List.of("A", "B", "C", "D", "E", "F", "G"), 40));
        assertEquals(
                "LDHA (+2.80), MCT4 (-1.00)",
                MainController.participants(
                        List.of(
                                new Participant("1", "LDHA", 2.8, 0.01),
                                new Participant("2", "MCT4", -1, 0.01))));
        assertEquals(29 + 1, NetworkCanvas.shorten("x".repeat(40)).length());
        assertEquals("short", NetworkCanvas.shorten("short"));
        OmicsBridgeService service = new OmicsBridgeService();
        Analysis mapped =
                service.analyze(
                        Study.empty()
                                .withGenes("g", "LDHA,2\n")
                                .withMetabolites("m", "lactate,2\n"),
                        AnalysisSettings.defaults());
        assertEquals("", MainController.unmapped(english, mapped));
        StringBuilder unknown = new StringBuilder("gene,logFC\n");
        for (int i = 0; i < 35; i++) {
            unknown.append("UNKNOWN").append(i).append(",2\n");
        }
        Analysis listed =
                service.analyze(
                        Study.empty().withGenes("g", unknown.toString()),
                        AnalysisSettings.defaults());
        assertTrue(MainController.unmapped(english, listed).endsWith(", …"));
        Color neutral = NetworkCanvas.color(Double.NaN);
        assertEquals(neutral, NetworkCanvas.color(0));
        assertTrue(NetworkCanvas.color(3).getRed() > NetworkCanvas.color(3).getBlue());
        assertTrue(NetworkCanvas.color(-9).getBlue() > NetworkCanvas.color(-9).getRed());
        FxThread.run(
                () -> {
                    NetworkCanvas canvas = new NetworkCanvas();
                    canvas.show(new Network(List.of(), List.of()), "M", "R", "G");
                    assertEquals(80, canvas.getHeight());
                });
    }

    private static <T> void readAll(
            TableView<T> table, TableColumn<T, String> first, TableColumn<T, String> second) {
        for (int row = 0; row < table.getItems().size(); row++) {
            assertTrue(first.getCellData(row) != null);
            assertTrue(second.getCellData(row) != null);
        }
    }

    private static void shortcut(Parent root, KeyCode code, boolean control) {
        root.fireEvent(
                new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, control, false, false));
    }
}
