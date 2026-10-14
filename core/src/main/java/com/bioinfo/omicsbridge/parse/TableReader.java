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

package com.bioinfo.omicsbridge.parse;

import com.bioinfo.omicsbridge.model.Measurement;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads a differential-expression table exported by DESeq2, edgeR, limma, MetaboAnalyst or a
 * spreadsheet.
 *
 * <p>The separator is guessed from the first line (tab, comma or semicolon). Columns are found by
 * their usual names: {@code log2FoldChange}, {@code logFC}, {@code padj}, {@code adj.P.Val},
 * {@code FDR}, {@code q_value}… The identifier is the column named like one ({@code gene},
 * {@code ID}, {@code metabolite}, {@code HMDB}…), otherwise the first other column. Without a
 * header, the columns are identifier, log2 fold change, adjusted p-value. A semicolon file may
 * use decimal commas, as French spreadsheets do.
 *
 * <p>A table without a p-value column is a list the laboratory already filtered: its rows count
 * as significant (p = 0) and only the fold-change threshold applies.
 */
public final class TableReader {

    /** Largest number of data rows. A whole transcriptome is about 60,000 genes. */
    public static final int MAX_ROWS = 100_000;

    private static final Set<String> FOLD_NAMES =
            Set.of(
                    "log2foldchange",
                    "log2fc",
                    "logfc",
                    "lfc",
                    "log2ratio",
                    "log2fold",
                    "log2_fold_change",
                    "foldchangelog2",
                    "log2(fc)",
                    "log2(foldchange)");

    private static final Set<String> P_NAMES =
            Set.of(
                    "padj",
                    "adjp",
                    "adjpval",
                    "adjpvalue",
                    "padjusted",
                    "pvaladj",
                    "pvalueadj",
                    "adjustedp",
                    "adjustedpvalue",
                    "fdr",
                    "qvalue",
                    "qval",
                    "q",
                    "bh",
                    "fdrbh");

    private static final Set<String> ID_NAMES =
            Set.of(
                    "",
                    "id",
                    "identifier",
                    "feature",
                    "gene",
                    "genes",
                    "geneid",
                    "genename",
                    "symbol",
                    "genesymbol",
                    "hgncsymbol",
                    "ensembl",
                    "ensemblid",
                    "ensemblgeneid",
                    "uniprot",
                    "metabolite",
                    "metabolites",
                    "compound",
                    "compoundname",
                    "name",
                    "hmdb",
                    "hmdbid",
                    "chebi",
                    "chebiid",
                    "kegg",
                    "keggid");

    private static final Set<String> MISSING =
            Set.of("", "na", "nan", "null", "none", "#n/a", "n/a", "-", "inf", "-inf");

    private TableReader() {}

    /**
     * Reads a table.
     *
     * @param text whole file as text
     * @return one measurement per data row; rows with a blank identifier are skipped
     * @throws ParseException when the table is empty, too large, or holds a non-numeric value
     */
    public static List<Measurement> read(String text) {
        List<String> lines = lines(text);
        if (lines.isEmpty()) {
            throw new ParseException(ParseException.Code.EMPTY, 0, "The table is empty.");
        }
        String separator = separator(lines.getFirst());
        boolean decimalComma = ";".equals(separator);
        String[] first = split(lines.getFirst(), separator);
        Columns columns = Columns.fromHeader(first);
        int start = 1;
        if (columns == null) {
            if (!numeric(cell(first, 1), decimalComma)) {
                throw new ParseException(
                        ParseException.Code.NO_FOLD_CHANGE, 1, "No log2 fold change column.");
            }
            columns = new Columns(0, 1, first.length > 2 ? 2 : -1);
            start = 0;
        }
        if (lines.size() - start > MAX_ROWS) {
            throw new ParseException(
                    ParseException.Code.TOO_MANY_ROWS, 0, "The table has too many rows.");
        }
        List<Measurement> rows = new ArrayList<>();
        for (int i = start; i < lines.size(); i++) {
            String[] cells = split(lines.get(i), separator);
            boolean rowNames = start == 1 && cells.length == first.length + 1;
            Columns at = rowNames ? columns.shifted() : columns;
            String id = cell(cells, at.id());
            String foldText = cell(cells, at.fold());
            if (id.isEmpty() || missing(foldText)) {
                continue;
            }
            double fold = number(foldText, decimalComma, i + 1);
            double p;
            if (at.p() < 0) {
                p = 0;
            } else if (missing(cell(cells, at.p()))) {
                p = 1;
            } else {
                p = number(cell(cells, at.p()), decimalComma, i + 1);
            }
            rows.add(new Measurement(id, fold, p));
        }
        if (rows.isEmpty()) {
            throw new ParseException(ParseException.Code.EMPTY, 0, "The table has no row.");
        }
        return rows;
    }

    /** Positions of the three useful columns; -1 when the p-value column is absent. */
    record Columns(int id, int fold, int p) {

        /** Columns named by a header, or null when the first line is not a header. */
        static Columns fromHeader(String[] header) {
            int fold = -1;
            int p = -1;
            for (int i = 0; i < header.length; i++) {
                String name = normalise(header[i]);
                if (fold < 0 && FOLD_NAMES.contains(name)) {
                    fold = i;
                } else if (p < 0 && P_NAMES.contains(name)) {
                    p = i;
                }
            }
            if (fold < 0) {
                return null;
            }
            for (int i = 0; i < header.length; i++) {
                if (i != fold && i != p && ID_NAMES.contains(normalise(header[i]))) {
                    return new Columns(i, fold, p);
                }
            }
            int id = 0;
            while (id == fold || id == p) {
                id++;
            }
            return new Columns(id, fold, p);
        }

        /**
         * Same columns for a row that has one more cell than the header: R's write.table omits
         * the header of the row names, so every named column moves one place right.
         */
        Columns shifted() {
            return new Columns(0, fold + 1, p < 0 ? -1 : p + 1);
        }
    }

    /** Lower case without spaces, dots, dashes or underscores: "adj.P.Val" becomes "adjpval". */
    static String normalise(String header) {
        String lower = header.toLowerCase(Locale.ROOT).replace("\"", "").trim();
        if (lower.startsWith("log2(")) {
            return lower.replace(" ", "");
        }
        return lower.replaceAll("[\\s._\\-]", "");
    }

    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<>();
        if (text == null) {
            return lines;
        }
        String clean = text.startsWith("\uFEFF") ? text.substring(1) : text;
        for (String line : clean.split("\\r?\\n|\\r")) {
            if (!line.isBlank() && !line.startsWith("#")) {
                lines.add(line);
            }
        }
        return lines;
    }

    static String separator(String firstLine) {
        if (firstLine.contains("\t")) {
            return "\t";
        }
        if (firstLine.contains(";")) {
            return ";";
        }
        if (firstLine.contains(",")) {
            return ",";
        }
        return "\t";
    }

    private static String[] split(String line, String separator) {
        String[] cells = line.split(separator, -1);
        for (int i = 0; i < cells.length; i++) {
            String cell = cells[i].trim();
            if (cell.length() >= 2 && cell.startsWith("\"") && cell.endsWith("\"")) {
                cell = cell.substring(1, cell.length() - 1).trim();
            }
            cells[i] = cell;
        }
        return cells;
    }

    private static String cell(String[] cells, int index) {
        return index >= 0 && index < cells.length ? cells[index] : "";
    }

    /**
     * Whether a cell means "no value". DESeq2 writes NA for the genes its filter removed; such a
     * row has no fold change to use, and a missing p-value counts as not significant.
     */
    static boolean missing(String text) {
        return MISSING.contains(text.toLowerCase(Locale.ROOT));
    }

    private static boolean numeric(String text, boolean decimalComma) {
        try {
            parse(text, decimalComma);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static double number(String text, boolean decimalComma, int line) {
        try {
            return parse(text, decimalComma);
        } catch (NumberFormatException e) {
            throw new ParseException(
                    ParseException.Code.BAD_NUMBER, line, "Line " + line + " is not a number.");
        }
    }

    /** Parses a finite number; anything else is refused. */
    private static double parse(String text, boolean decimalComma) {
        String value = decimalComma ? text.replace(',', '.') : text;
        double number = Double.parseDouble(value);
        if (!Double.isFinite(number)) {
            throw new NumberFormatException(text);
        }
        return number;
    }
}
