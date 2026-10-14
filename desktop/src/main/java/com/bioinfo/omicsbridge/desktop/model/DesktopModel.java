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

package com.bioinfo.omicsbridge.desktop.model;

import com.bioinfo.omicsbridge.desktop.prefs.UserPreferences;
import com.bioinfo.omicsbridge.example.WarburgStudy;
import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.model.Background;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.model.Omics;
import com.bioinfo.omicsbridge.parse.ParseException;
import com.bioinfo.omicsbridge.report.PdfReportWriter;
import com.bioinfo.omicsbridge.report.ResultTableWriter;
import com.bioinfo.omicsbridge.service.Analysis;
import com.bioinfo.omicsbridge.service.OmicsBridgeService;
import com.bioinfo.omicsbridge.service.Study;

import java.nio.charset.StandardCharsets;

/**
 * State of the desktop application: the two tables, the settings and the latest integration.
 *
 * <p>The view never calls {@link OmicsBridgeService}. A method that rejects a value records the
 * error code and leaves the previous state in place.
 */
public final class DesktopModel {

    private final OmicsBridgeService service;
    private final UserPreferences preferences;
    private Study study = Study.empty();
    private AnalysisSettings settings = AnalysisSettings.defaults();
    private Analysis analysis;
    private String errorCode;
    private int errorLine;
    private int fontSize;

    /**
     * Model that remembers language and text size in {@code preferences}.
     *
     * @param service integration pipeline
     * @param preferences user preferences
     */
    public DesktopModel(OmicsBridgeService service, UserPreferences preferences) {
        this.service = service;
        this.preferences = preferences;
        this.fontSize = preferences.fontSize();
    }

    /** Opens the simulated Warburg tumour study. */
    public void openExample() {
        study = WarburgStudy.study();
        clearError();
        rerun();
    }

    /**
     * Opens one table. A table that cannot be read leaves the previous one in place.
     *
     * @param omics which layer the table describes
     * @param bytes UTF-8 text
     * @param name file name
     */
    public void open(Omics omics, byte[] bytes, String name) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        try {
            service.read(text);
        } catch (ParseException e) {
            errorCode = e.code().name();
            errorLine = e.line();
            return;
        }
        String file = name == null ? "" : name;
        study =
                omics == Omics.GENE
                        ? study.withGenes(file, text)
                        : study.withMetabolites(file, text);
        clearError();
        rerun();
    }

    /** Latest integration, or {@code null} while no table is open. */
    public Analysis analysis() {
        return analysis;
    }

    /** Tables currently open. */
    public Study study() {
        return study;
    }

    /** Settings currently in use. */
    public AnalysisSettings settings() {
        return settings;
    }

    /** Code of the last error, or {@code null}. */
    public String errorCode() {
        return errorCode;
    }

    /** Line of the last table error, or 0. */
    public int errorLine() {
        return errorLine;
    }

    /** Current language. */
    public Language language() {
        return preferences.language();
    }

    /** Remembers a new language. */
    public void language(Language language) {
        preferences.language(language);
    }

    /** Current text size, in pixels. */
    public int fontSize() {
        return fontSize;
    }

    /** Changes the text size by one pixel, inside the allowed range. */
    public void changeFont(int delta) {
        fontSize(fontSize + delta);
    }

    /** Restores the default text size. */
    public void resetFont() {
        fontSize(UserPreferences.DEFAULT_FONT);
    }

    /** Sets an exact text size. */
    public void fontSize(int size) {
        fontSize = UserPreferences.clamp(size);
        preferences.fontSize(fontSize);
    }

    /**
     * Replaces the thresholds. Returns an error code, or {@code null}.
     *
     * @param maxAdjustedP largest adjusted p-value of a differential feature
     * @param minAbsFold smallest absolute log2 fold change
     * @param measured whether the background is the measured features only
     * @param hubLimit metabolites in more reactions are left out of the crossroads
     * @return an error code, or {@code null} when the settings were accepted
     */
    public String setNumbers(
            double maxAdjustedP, double minAbsFold, boolean measured, int hubLimit) {
        AnalysisSettings next;
        try {
            Background background = measured ? Background.MEASURED : Background.REACTOME;
            next = new AnalysisSettings(maxAdjustedP, minAbsFold, background, hubLimit);
        } catch (IllegalArgumentException e) {
            errorCode = e.getMessage();
            errorLine = 0;
            return errorCode;
        }
        settings = next;
        clearError();
        rerun();
        return null;
    }

    /**
     * One result table as tab-separated text.
     *
     * @param table pathways or crossroads
     * @return the text, or blank while no table is open
     */
    public String export(ResultTableWriter.Table table) {
        if (analysis == null) {
            return "";
        }
        return new String(ResultTableWriter.write(analysis, table), StandardCharsets.UTF_8);
    }

    /**
     * PDF report of the current integration.
     *
     * @param title title typed by the user
     * @return the PDF, or an empty array while no table is open
     */
    public byte[] report(String title) {
        if (analysis == null) {
            return new byte[0];
        }
        return PdfReportWriter.write(analysis, preferences.language(), title);
    }

    private void clearError() {
        errorCode = null;
        errorLine = 0;
    }

    private void rerun() {
        analysis = study.hasTable() ? service.analyze(study, settings) : null;
    }
}
