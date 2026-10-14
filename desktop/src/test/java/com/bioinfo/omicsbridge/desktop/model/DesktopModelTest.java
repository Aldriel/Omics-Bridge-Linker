package com.bioinfo.omicsbridge.desktop.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.desktop.prefs.UserPreferences;
import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.model.Background;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.model.Omics;
import com.bioinfo.omicsbridge.report.ResultTableWriter;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.prefs.Preferences;

class DesktopModelTest {

    private static DesktopModel model(UserPreferences preferences) {
        return new DesktopModel(new OmicsBridgeService(), preferences);
    }

    private static UserPreferences preferences() {
        return new UserPreferences(
                Preferences.userRoot().node("omicsbridge-model-" + UUID.randomUUID()));
    }

    @Test
    void nothingIsExportedBeforeATableIsOpen() {
        DesktopModel model = model(preferences());
        assertNull(model.analysis());
        assertEquals("", model.export(ResultTableWriter.Table.PATHWAYS));
        assertEquals(0, model.report("t").length);
        assertNull(model.setNumbers(0.01, 2, true, 80));
        assertNull(model.analysis());
        assertEquals(Background.MEASURED, model.settings().background());
    }

    @Test
    void eachTableIsOpenedOnItsOwnLayer() {
        DesktopModel model = model(preferences());
        byte[] metabolites = WarburgStudy.metabolitesText().getBytes(StandardCharsets.UTF_8);
        model.open(Omics.METABOLITE, metabolites, "plasma.csv");
        assertEquals("plasma.csv", model.study().metabolitesFile());
        assertNull(model.study().genesText());
        assertTrue(model.analysis().metabolites().differential() > 0);
        assertEquals(0, model.analysis().genes().rows());
        byte[] genes = WarburgStudy.genesText().getBytes(StandardCharsets.UTF_8);
        model.open(Omics.GENE, genes, null);
        assertEquals("", model.study().genesFile());
        assertTrue(model.analysis().genes().differential() > 0);
        assertFalse(model.study().simulated());
    }

    @Test
    void anUnreadableTableKeepsThePreviousOneAndNamesTheLine() {
        DesktopModel model = model(preferences());
        model.openExample();
        model.open(Omics.GENE, new byte[0], "empty.tsv");
        assertEquals("EMPTY", model.errorCode());
        assertEquals(WarburgStudy.GENES_FILE, model.study().genesFile());
        byte[] bad = "id\tlog2FC\tpadj\nLDHA\t2\t0.01\nPKM\tx\t0.01\n".getBytes();
        model.open(Omics.GENE, bad, "bad.tsv");
        assertEquals("BAD_NUMBER", model.errorCode());
        assertEquals(3, model.errorLine());
        model.openExample();
        assertNull(model.errorCode());
        assertEquals(0, model.errorLine());
    }

    @Test
    void theExampleIsIntegratedAndTheThresholdsCanChange() {
        UserPreferences preferences = preferences();
        DesktopModel model = model(preferences);
        model.openExample();
        assertTrue(model.study().simulated());
        assertNotNull(model.analysis());
        assertTrue(model.export(ResultTableWriter.Table.CROSSROADS).contains("R-HSA-70510"));
        assertTrue(model.report("Hypoxia").length > 4);
        assertEquals("P_VALUE", model.setNumbers(2, 1, false, 150));
        assertEquals(0.05, model.settings().maxAdjustedP());
        assertEquals("FOLD_CHANGE", model.setNumbers(0.05, -1, false, 150));
        assertEquals("HUB_LIMIT", model.setNumbers(0.05, 1, false, 0));
        int before = model.analysis().differential().size();
        assertNull(model.setNumbers(0.01, 2, false, 150));
        assertTrue(model.analysis().differential().size() < before);
        model.language(null);
        assertEquals(Language.EN, model.language());
        model.language(Language.FR);
        assertEquals(Language.FR, preferences.language());
        model.changeFont(-100);
        assertEquals(UserPreferences.MIN_FONT, model.fontSize());
        model.changeFont(100);
        assertEquals(UserPreferences.MAX_FONT, model.fontSize());
        model.resetFont();
        assertEquals(UserPreferences.DEFAULT_FONT, model.fontSize());
        model.fontSize(99);
        assertEquals(UserPreferences.MAX_FONT, preferences.fontSize());
        new UserPreferences().language();
        assertEquals(10, UserPreferences.clamp(1));
        assertEquals(24, UserPreferences.clamp(30));
    }
}
