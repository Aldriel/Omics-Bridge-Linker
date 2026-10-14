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

package com.bioinfo.omicsbridge.server;

/** An HTTP error with a stable code, and the table line at fault when there is one. */
public final class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final String code;
    private final int line;

    private ApiException(int status, String code, String message, int line) {
        super(message);
        this.status = status;
        this.code = code;
        this.line = line;
    }

    /** Unknown route or workspace. */
    public static ApiException notFound(String message) {
        return new ApiException(404, "NOT_FOUND", message, 0);
    }

    /** A workspace that was forgotten after 30 minutes. */
    public static ApiException expired(String message) {
        return new ApiException(410, "EXPIRED", message, 0);
    }

    /** A request the route does not accept. */
    public static ApiException method(String message) {
        return new ApiException(405, "METHOD", message, 0);
    }

    /** A body or a query the pipeline refused. */
    public static ApiException invalid(String code, String message) {
        return new ApiException(400, code, message, 0);
    }

    /**
     * A table the reader refused.
     *
     * @param code parse code
     * @param message English explanation
     * @param line 1-based line at fault, or 0
     * @return the error
     */
    public static ApiException table(String code, String message, int line) {
        return new ApiException(400, code, message, line);
    }

    /** HTTP status. */
    public int status() {
        return status;
    }

    /** Stable code. */
    public String code() {
        return code;
    }

    /** 1-based line of the table at fault, or 0. */
    public int line() {
        return line;
    }
}
