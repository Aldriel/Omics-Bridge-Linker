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

package com.bioinfo.omicsbridge.report;

import com.bioinfo.omicsbridge.analysis.Crossroad;
import com.bioinfo.omicsbridge.analysis.PathwayResult;
import com.bioinfo.omicsbridge.model.Language;
import com.bioinfo.omicsbridge.service.Analysis;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Two-page PDF report: the summary and the pathways, then the crossroads. Helvetica only encodes
 * WinAnsi, so accents are removed and other characters become "?".
 */
public final class PdfReportWriter {

    private static final int LINES_PER_PAGE = 52;
    private static final int MAX_WIDTH = 105;

    private PdfReportWriter() {}

    /**
     * Builds the report.
     *
     * @param analysis the result
     * @param language language of the sentences
     * @param title title typed by the visitor; blank becomes the application name
     * @return PDF bytes
     */
    public static byte[] write(Analysis analysis, Language language, String title) {
        List<String> lines = lines(analysis, language == null ? Language.EN : language, title);
        try (PDDocument document = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (int start = 0; start < lines.size(); start += LINES_PER_PAGE) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(font, 10);
                    stream.setLeading(14.5f);
                    stream.newLineAtOffset(40, 800);
                    int end = Math.min(lines.size(), start + LINES_PER_PAGE);
                    for (String line : lines.subList(start, end)) {
                        stream.showText(encodable(line));
                        stream.newLine();
                    }
                    stream.endText();
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("The PDF could not be written.", e);
        }
    }

    static List<String> lines(Analysis analysis, Language language, String title) {
        boolean fr = language == Language.FR;
        List<String> lines = new ArrayList<>();
        lines.add(title == null || title.isBlank() ? "Omics-Bridge Linker" : title.trim());
        lines.add(
                fr
                        ? "Integration metabolomique et transcriptomique sur Reactome (humain)."
                        : "Metabolomics and transcriptomics integration on Reactome (human).");
        if (analysis.simulated()) {
            lines.add(
                    fr
                            ? "Donnees simulees (effet Warburg sous hypoxie), pas une etude reelle."
                            : "Simulated data (Warburg shift under hypoxia), not a real study.");
        }
        lines.add(
                (fr ? "Genes : " : "Genes: ")
                        + analysis.genes().rows()
                        + (fr ? " lignes, " : " rows, ")
                        + analysis.genes().mapped()
                        + (fr ? " reconnus, " : " recognised, ")
                        + analysis.genes().differential()
                        + (fr ? " differentiels" : " differential"));
        lines.add(
                (fr ? "Metabolites : " : "Metabolites: ")
                        + analysis.metabolites().rows()
                        + (fr ? " lignes, " : " rows, ")
                        + analysis.metabolites().mapped()
                        + (fr ? " reconnus, " : " recognised, ")
                        + analysis.metabolites().differential()
                        + (fr ? " differentiels" : " differential"));
        lines.add(
                String.format(
                        Locale.ROOT,
                        fr
                                ? "Seuils : p ajustee <= %s, |log2FC| >= %s, fond %s."
                                : "Thresholds: adjusted p <= %s, |log2FC| >= %s, %s background.",
                        analysis.settings().maxAdjustedP(),
                        analysis.settings().minAbsLog2FoldChange(),
                        analysis.settings().background()));
        lines.add("");
        lines.add(
                fr
                        ? "Voies enrichies (hypergeometrique conjointe, BH)"
                        : "Enriched pathways (joint hypergeometric, BH)");
        int shown = 0;
        for (PathwayResult r : analysis.pathways()) {
            if (shown++ == 20) {
                break;
            }
            lines.add(
                    clip(
                            String.format(
                                    Locale.ROOT,
                                    "q=%.2e  %d+%d  %s",
                                    r.q(),
                                    r.geneHits().size(),
                                    r.metaboliteHits().size(),
                                    r.name())));
        }
        lines.add("");
        lines.add(fr ? "Carrefours gene-metabolite" : "Gene-metabolite crossroads");
        shown = 0;
        for (Crossroad c : analysis.crossroads()) {
            if (shown++ == 20) {
                break;
            }
            lines.add(clip(c.agreement() + "  " + c.name()));
            lines.add(
                    clip(
                            "    "
                                    + ResultTableWriter.participants(c.genes())
                                    + "  |  "
                                    + ResultTableWriter.participants(c.metabolites())));
        }
        lines.add("");
        lines.add("Reactome (CC BY 4.0), ChEBI (CC BY 4.0), HGNC (CC0).");
        lines.add("Maxime Ethier - contact@maximeethier.com - https://www.maximeethier.com");
        lines.add("https://ko-fi.com/K1S228CL7A");
        return lines;
    }

    private static String clip(String line) {
        return line.length() <= MAX_WIDTH ? line : line.substring(0, MAX_WIDTH - 3) + "...";
    }

    /** Removes accents and drops characters Helvetica cannot draw. */
    static String encodable(String text) {
        if (text == null) {
            return "";
        }
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (c >= 32 && c <= 126) {
                out.append(c);
            } else if (c == '\n' || c == '\r' || c == '\t') {
                out.append(' ');
            } else {
                out.append('?');
            }
        }
        return out.toString();
    }
}
