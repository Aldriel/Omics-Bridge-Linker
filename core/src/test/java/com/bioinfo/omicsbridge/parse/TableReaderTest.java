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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bioinfo.omicsbridge.model.Measurement;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

class TableReaderTest {

    @Test
    void readsADeseq2Export() {
        String text =
                "\"\",\"baseMean\",\"log2FoldChange\",\"lfcSE\",\"stat\",\"pvalue\",\"padj\"\n"
                        + "\"LDHA\",1200.5,2.8,0.2,14,1e-40,1e-36\n"
                        + "\"HK2\",300,-1.25,0.3,-4,1e-5,0.0021\n";
        List<Measurement> rows = TableReader.read(text);
        assertEquals(2, rows.size());
        assertEquals(new Measurement("LDHA", 2.8, 1e-36), rows.get(0));
        assertEquals(new Measurement("HK2", -1.25, 0.0021), rows.get(1));
    }

    @Test
    void readsALimmaTableWithTheIdentifierAfterTheNumbers() {
        String text = "logFC\tAveExpr\tt\tP.Value\tadj.P.Val\tID\n1.5\t8\t5\t0.001\t0.01\tPKM\n";
        List<Measurement> rows = TableReader.read(text);
        assertEquals(new Measurement("PKM", 1.5, 0.01), rows.getFirst());
    }

    @Test
    void readsRowNamesWrittenByWriteTable() {
        String text =
                "baseMean\tlog2FoldChange\tlfcSE\tpvalue\tpadj\n"
                        + "LDHA\t1200\t2.8\t0.2\t1e-40\t1e-36\n"
                        + "HK2\t300\t-1.25\t0.3\t1e-5\t0.0021\n";
        List<Measurement> rows = TableReader.read(text);
        assertEquals(new Measurement("LDHA", 2.8, 1e-36), rows.get(0));
        assertEquals(new Measurement("HK2", -1.25, 0.0021), rows.get(1));
    }

    @Test
    void anUnnamedIdentifierColumnIsTheFirstOther() {
        String text = "mean,logFC\nLDHA,2\n";
        assertEquals(new Measurement("LDHA", 2, 0), TableReader.read(text).getFirst());
        assertEquals(
                new TableReader.Columns(0, 1, -1).shifted(), new TableReader.Columns(0, 2, -1));
    }

    @Test
    void readsAFrenchSemicolonSpreadsheet() {
        String text = "Métabolite;log2FC;FDR\nLactate;2,4;0,001\nGlucose;-1,5;0,02\n";
        List<Measurement> rows = TableReader.read(text);
        assertEquals(new Measurement("Lactate", 2.4, 0.001), rows.get(0));
        assertEquals(new Measurement("Glucose", -1.5, 0.02), rows.get(1));
    }

    @Test
    void recognisesTheUsualHeaderNames() {
        for (String fold :
                List.of("log2FoldChange", "logFC", "LFC", "log2_fold_change", "log2(FC)",
                        "Log2 Fold Change")) {
            for (String p : List.of("padj", "adj.P.Val", "FDR", "q_value", "qvalue", "BH")) {
                String text = "id\t" + fold + "\t" + p + "\nX\t1\t0.5\n";
                Measurement row = TableReader.read(text).getFirst();
                assertEquals(1.0, row.log2FoldChange(), fold);
                assertEquals(0.5, row.adjustedP(), p);
            }
        }
    }

    @Test
    void aHeaderlessTableIsIdentifierFoldP() {
        List<Measurement> rows = TableReader.read("LDHA\t2.5\t0.001\nHK2\t-1\t0.04\n");
        assertEquals(new Measurement("LDHA", 2.5, 0.001), rows.get(0));
        assertEquals(2, rows.size());
    }

    @Test
    void withoutAPValueColumnEveryRowIsSignificant() {
        assertEquals(0.0, TableReader.read("LDHA,2.5\nHK2,-1\n").get(1).adjustedP());
        assertEquals(0.0, TableReader.read("gene,logFC\nLDHA,2\n").getFirst().adjustedP());
    }

    @Test
    void naRowsAreSkippedOrNotSignificant() {
        String text =
                "gene\tlog2FoldChange\tpadj\nA\tNA\t0.01\nB\t2\tNA\nC\t-1\t\nD\tInf\t0.1\n";
        List<Measurement> rows = TableReader.read(text);
        assertEquals(2, rows.size());
        assertEquals(new Measurement("B", 2, 1), rows.get(0));
        assertEquals(new Measurement("C", -1, 1), rows.get(1));
    }

    @Test
    void blankIdentifiersCommentsAndBlankLinesAreSkipped() {
        String text = "\uFEFF# exported by R\r\ngene,logFC,FDR\r\n\r\n,1,0.1\r\nX,1,0.1\r\n";
        List<Measurement> rows = TableReader.read(text);
        assertEquals(List.of(new Measurement("X", 1, 0.1)), rows);
    }

    @Test
    void shortRowsGiveBlankCells() {
        List<Measurement> rows = TableReader.read("gene\tlogFC\tFDR\nX\t1\nY\n");
        assertEquals(List.of(new Measurement("X", 1, 1)), rows);
    }

    @Test
    void emptyTablesAreRefused() {
        assertEquals(ParseException.Code.EMPTY, code(null));
        assertEquals(ParseException.Code.EMPTY, code(""));
        assertEquals(ParseException.Code.EMPTY, code("# nothing\n\n"));
        assertEquals(ParseException.Code.EMPTY, code("gene,logFC\n,1\nX,NA\n"));
    }

    @Test
    void aTableWithoutFoldChangeIsRefused() {
        ParseException e =
                assertThrows(
                        ParseException.class, () -> TableReader.read("gene,mean\nX,10\n"));
        assertEquals(ParseException.Code.NO_FOLD_CHANGE, e.code());
        assertEquals(1, e.line());
        assertEquals(ParseException.Code.NO_FOLD_CHANGE, code("just one column\n"));
    }

    @Test
    void aWordInANumericColumnIsRefusedWithItsLine() {
        ParseException e =
                assertThrows(
                        ParseException.class,
                        () -> TableReader.read("gene,logFC,FDR\nA,1,0.1\nB,high,0.1\n"));
        assertEquals(ParseException.Code.BAD_NUMBER, e.code());
        assertEquals(3, e.line());
        assertEquals(ParseException.Code.BAD_NUMBER, code("gene,logFC,FDR\nA,1,low\n"));
    }

    @Test
    void tooManyRowsAreRefused() {
        StringBuilder text = new StringBuilder("gene,logFC\n");
        for (int i = 0; i <= TableReader.MAX_ROWS; i++) {
            text.append("G").append(i).append(",1\n");
        }
        assertEquals(ParseException.Code.TOO_MANY_ROWS, code(text.toString()));
    }

    @Test
    void helpers() throws Exception {
        assertEquals("adjpval", TableReader.normalise(" \"adj.P.Val\" "));
        assertEquals("log2(fc)", TableReader.normalise("Log2(FC)"));
        assertEquals("\t", TableReader.separator("a\tb;c"));
        assertEquals(";", TableReader.separator("a;b,c"));
        assertEquals(",", TableReader.separator("a,b"));
        assertEquals("\t", TableReader.separator("single"));
        assertTrue(TableReader.missing("NA"));
        assertTrue(TableReader.missing("#N/A"));
        assertFalse(TableReader.missing("0"));
        assertNull(TableReader.Columns.fromHeader(new String[] {"a", "b"}));
        assertEquals(
                new TableReader.Columns(2, 0, 1),
                TableReader.Columns.fromHeader(new String[] {"logFC", "FDR", "gene"}));
        assertEquals(
                new TableReader.Columns(2, 0, 1),
                TableReader.Columns.fromHeader(new String[] {"logFC", "FDR", "score"}));
        assertEquals(
                new TableReader.Columns(2, 1, 0),
                TableReader.Columns.fromHeader(new String[] {"FDR", "logFC", "score"}));
        Method cell =
                TableReader.class.getDeclaredMethod("cell", String[].class, int.class);
        cell.setAccessible(true);
        assertEquals("", cell.invoke(null, new String[] {"A"}, -1));
        assertEquals("A", cell.invoke(null, new String[] {"A"}, 0));
    }

    @Test
    void anUnnamedIdentifierFollowsTheFoldAndThePValue() {
        String text = "logFC,FDR,score\n2.5,0.01,LDHA\n";
        assertEquals(new Measurement("LDHA", 2.5, 0.01), TableReader.read(text).getFirst());
        String swapped = "FDR,logFC,score\n0.02,-1.5,HK2\n";
        assertEquals(new Measurement("HK2", -1.5, 0.02), TableReader.read(swapped).getFirst());
    }

    @Test
    void anUnclosedQuoteStaysInTheIdentifier() {
        List<Measurement> rows = TableReader.read("gene,logFC\n\"LDHA,2\n");
        assertEquals(new Measurement("\"LDHA", 2, 0), rows.getFirst());
    }

    @Test
    void aNonFiniteNumberIsRefused() {
        ParseException e =
                assertThrows(
                        ParseException.class,
                        () -> TableReader.read("gene,logFC,FDR\nA,Infinity,0.1\n"));
        assertEquals(ParseException.Code.BAD_NUMBER, e.code());
        assertEquals(2, e.line());
    }

    private static ParseException.Code code(String text) {
        return assertThrows(ParseException.class, () -> TableReader.read(text)).code();
    }
}
