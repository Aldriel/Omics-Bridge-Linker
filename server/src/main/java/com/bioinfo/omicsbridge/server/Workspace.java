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

import com.bioinfo.omicsbridge.model.AnalysisSettings;
import com.bioinfo.omicsbridge.service.Analysis;
import com.bioinfo.omicsbridge.service.Study;

/**
 * One visitor's study. The tables stay in memory and disappear with the workspace. The latest
 * analysis is kept until the tables or the settings change.
 */
public final class Workspace {

    private final String id;
    private long touchedMillis;
    private Study study = Study.empty();
    private AnalysisSettings settings = AnalysisSettings.defaults();
    private Analysis analysis;

    /**
     * Creates an empty workspace.
     *
     * @param id identifier
     * @param touchedMillis clock time of the creation
     */
    public Workspace(String id, long touchedMillis) {
        this.id = id;
        this.touchedMillis = touchedMillis;
    }

    /** Identifier. */
    public String id() {
        return id;
    }

    /** Last activity, in milliseconds. */
    public long touchedMillis() {
        return touchedMillis;
    }

    /** Refreshes the expiry timer. */
    public void touch(long millis) {
        touchedMillis = millis;
    }

    /** The tables. */
    public Study study() {
        return study;
    }

    /** Replaces the tables and forgets the cached analysis. */
    public void study(Study next) {
        this.study = next;
        this.analysis = null;
    }

    /** Current settings. */
    public AnalysisSettings settings() {
        return settings;
    }

    /** Replaces the settings and forgets the cached analysis. */
    public void settings(AnalysisSettings next) {
        this.settings = next;
        this.analysis = null;
    }

    /** Cached analysis, or null when it must be computed again. */
    public Analysis analysis() {
        return analysis;
    }

    /** Caches an analysis of the current tables and settings. */
    public void analysis(Analysis computed) {
        this.analysis = computed;
    }
}
