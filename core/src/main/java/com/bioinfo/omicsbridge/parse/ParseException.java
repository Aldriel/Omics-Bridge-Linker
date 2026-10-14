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

/** A table that cannot be read. The code is stable; the interfaces translate it. */
public final class ParseException extends RuntimeException {

    /** Stable code the interfaces translate. */
    public enum Code {
        /** No row at all. */
        EMPTY,
        /** More rows than {@link TableReader#MAX_ROWS}. */
        TOO_MANY_ROWS,
        /** No column holds a log2 fold change. */
        NO_FOLD_CHANGE,
        /** A fold change or a p-value is not a number. */
        BAD_NUMBER
    }

    private static final long serialVersionUID = 1L;

    private final Code code;
    private final int line;

    /**
     * Creates the failure.
     *
     * @param code stable code
     * @param line 1-based line of the problem, or 0 for the whole table
     * @param message short English explanation for the log
     */
    public ParseException(Code code, int line, String message) {
        super(message);
        this.code = code;
        this.line = line;
    }

    /** Stable code. */
    public Code code() {
        return code;
    }

    /** 1-based line of the problem, or 0. */
    public int line() {
        return line;
    }
}
