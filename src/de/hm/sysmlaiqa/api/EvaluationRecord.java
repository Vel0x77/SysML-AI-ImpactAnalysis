package de.hm.sysmlaiqa.api;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ein Datensatz = eine Antwort mit vollständigem Versuchsaufbau (eine Zeile im Log). */
public class EvaluationRecord {

    public static final String PLUGIN_VERSION = "3.6.0-impact";

    public static final String STATUS_SUCCESS = "success";
    public static final String STATUS_FAILED = "failed";
    public static final String STATUS_CANCELLED = "cancelled";
    /** Antwort kam, ist aber kein gültiges JSON nach Schema (nur Impact-Analyse, SYS-REQ_US_15_03). */
    public static final String STATUS_INVALID = "invalid_response";

    public String runId = "chat";
    public String testId = "";
    public String category = "";
    public int repetition = 1;
    /** Zeitpunkt mit Zeitzone (ISO 8601) – im JSON-Protokoll vollständig, in der CSV als lokale Zeit. */
    public final OffsetDateTime time = OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS);
    public String timestamp = time.toLocalDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    /** Eindeutige Kennung dieser Anfrage (Lauf-ID, Dateiname des JSON-Protokolls). */
    public String runUid = EvaluationLog.newRunUid();
    /** Exakter System-Prompt dieser Anfrage (im JSON-Protokoll im Wortlaut). */
    public String systemPrompt = "";
    /** Ergebnisprüfung der Impact-Analyse (null bei freien Fragen oder Fehlern). */
    public ImpactResult impact;
    /** Dateiname des JSON-Protokolls (leer, wenn es nicht geschrieben werden konnte). */
    public String jsonLog = "";
    public String question = "";
    public String expectedAnswer = "";
    public String focusElement = "";
    public String systemPromptSha = "";
    public String systemPromptSource = "";
    public AskSettings settings;
    public ModelExport export;
    public ExplanationService.Answer answer;
    public IdChecker.Result idCheck;
    public String logWarning;

    /** success / failed / cancelled / invalid_response */
    public String status() {
        if (answer == null) return STATUS_FAILED;
        if ("CANCELLED".equals(answer.finishReason)) return STATUS_CANCELLED;
        if (!answer.success) return STATUS_FAILED;
        if (impact != null && !impact.isValid()) return STATUS_INVALID;
        return STATUS_SUCCESS;
    }

    public String answerSha() {
        return answer == null ? "" : Hashing.sha256Short(answer.text.trim());
    }

    /** Werte in der Reihenfolge von {@link EvaluationLog#COLUMNS}. */
    List<String> values() {
        AskSettings s = settings;
        ExplanationService.Answer a = answer;
        return Arrays.asList(
                runId, testId, category, String.valueOf(repetition), timestamp,
                question, expectedAnswer, a == null ? "" : a.text, "", "",
                s.model, a == null ? "" : a.modelUsed, a == null ? "" : a.modelVersion,
                a == null ? "false" : String.valueOf(a.success),
                a == null || a.finishReason == null ? "" : a.finishReason,
                String.valueOf(s.temperature), String.valueOf(s.maxOutputTokens),
                s.thinkingLevel, a == null ? "" : a.thinkingUsed,
                String.valueOf(s.grounding), String.valueOf(s.freshChat), String.valueOf(s.requireIds),
                String.valueOf(s.allowFallback), String.valueOf(s.cacheModel), String.valueOf(s.mentionFocus),
                String.valueOf(s.repetitions), String.valueOf(s.pauseSec), s.scope,
                s.relationDepth < 0 ? "" : String.valueOf(s.relationDepth), s.siblingDepth < 0 ? "" : String.valueOf(s.siblingDepth),
                focusElement == null ? "" : focusElement, systemPromptSha, systemPromptSource,
                export == null ? "" : export.format, export == null ? "" : export.scopeDetail,
                export == null ? "" : export.file.getName(), export == null ? "" : export.sha,
                export == null ? "" : String.format("%.1f", export.sizeKb()),
                export == null ? "" : String.valueOf(export.elementCount),
                export == null ? "" : String.valueOf(export.relationCount),
                export == null ? "" : String.valueOf(export.approxTokens()),
                export == null || export.exactTokens < 0 ? "" : String.valueOf(export.exactTokens),
                a == null ? "" : String.valueOf(a.previousTurns), a == null ? "" : a.userMessage,
                a == null ? "" : a.transfer,
                a == null ? "" : n(a.promptTokens), a == null ? "" : n(a.cachedTokens),
                a == null ? "" : n(a.answerTokens),
                a == null ? "" : n(a.thoughtsTokens), a == null ? "" : n(a.toolTokens), a == null ? "" : n(a.totalTokens),
                a == null ? "" : String.format("%.2f", a.durationMs / 1000.0),
                a == null ? "" : String.valueOf(a.rateLimitWaitSec),
                idCheck == null ? "" : String.valueOf(idCheck.cited.size()),
                idCheck == null ? "" : String.valueOf(idCheck.found()),
                idCheck == null ? "" : String.valueOf(idCheck.unknown.size()),
                idCheck == null ? "" : String.join(" ", idCheck.unknown),
                answerSha(), PLUGIN_VERSION,
                runUid, status(), s.provider, s.task,
                s.scenario == null ? "" : s.scenario.elementId, s.scenario == null ? "" : s.scenario.changeType,
                s.scenario == null ? "" : s.scenario.newValue,
                impact == null ? "" : impact.status, impact == null || !impact.isValid() ? "" : String.valueOf(impact.affectedIds.size()),
                impact == null ? "" : String.join(" ", impact.affectedIds), jsonLog
        );
    }

    /** Vollständiges Protokoll als JSON-Baum (SYS-REQ_US_13_01); Feldbeschreibung in evaluation/README.md. */
    Map<String, Object> toJson() {
        AskSettings s = settings;
        ExplanationService.Answer a = answer;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("run_id", runUid);
        m.put("timestamp", time.toString());
        m.put("plugin_version", PLUGIN_VERSION);
        m.put("status", status());
        m.put("error", a == null ? "no answer" : !a.success ? a.text : impact != null && !impact.isValid() ? impact.error : "");
        m.put("test_run_id", runId);
        m.put("test_id", testId);
        m.put("category", category);
        m.put("repetition", repetition);
        m.put("task", s.task);

        Map<String, Object> llm = new LinkedHashMap<>();
        llm.put("provider", s.provider);
        llm.put("model_requested", s.model);
        llm.put("model_used", a == null ? "" : a.modelUsed);
        llm.put("model_version", a == null ? "" : a.modelVersion);
        m.put("llm", llm);

        Map<String, Object> p = new LinkedHashMap<>();
        p.put("temperature", s.temperature);
        p.put("max_output_tokens", s.maxOutputTokens);
        p.put("thinking_level", s.thinkingLevel);
        p.put("thinking_used", a == null ? "" : a.thinkingUsed);
        if (s.isOllama()) p.put("num_ctx", s.numCtx);
        p.put("timeout_s", s.timeoutSec);
        p.put("fresh_chat", s.freshChat);
        p.put("allow_fallback", s.allowFallback);
        p.put("upload_once", s.cacheModel);
        p.put("require_ids", s.requireIds);
        p.put("repetitions", s.repetitions);
        m.put("parameters", p);
        m.put("grounding", s.grounding);

        Map<String, Object> sp = new LinkedHashMap<>();
        sp.put("sha", systemPromptSha);
        sp.put("source", systemPromptSource);
        sp.put("text", systemPrompt);
        m.put("system_prompt", sp);
        m.put("prompt", question);
        if (s.scenario != null) {
            Map<String, Object> sc = new LinkedHashMap<>();
            sc.put("element_id", s.scenario.elementId);
            sc.put("element_name", s.scenario.elementName);
            sc.put("element_type", s.scenario.elementType);
            sc.put("change_type", s.scenario.changeType);
            sc.put("new_value", s.scenario.hasNewValue() ? s.scenario.newValue : null);
            m.put("change_scenario", sc);
        } else {
            m.put("change_scenario", null);
        }
        m.put("focus_element", focusElement == null || focusElement.isEmpty() ? null : focusElement);
        m.put("user_message", a == null ? "" : a.userMessage);
        m.put("previous_turns", a == null ? 0 : a.previousTurns);

        if (export != null) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("format", export.format);
            e.put("scope", s.scope);
            e.put("scope_detail", export.scopeDetail);
            e.put("relation_depth", s.relationDepth < 0 ? null : s.relationDepth);
            e.put("neighbour_depth", s.siblingDepth < 0 ? null : s.siblingDepth);
            e.put("sha", export.sha);
            e.put("file", export.file.getName());
            e.put("element_count", export.elementCount);
            e.put("relation_count", export.relationCount);
            e.put("size_kb", Math.round(export.sizeKb() * 10) / 10.0);
            e.put("content", export.content);
            m.put("model_export", e);
        }

        Map<String, Object> t = new LinkedHashMap<>();
        t.put("export_estimated", export == null ? null : export.approxTokens());
        t.put("export_exact", export == null || export.exactTokens < 0 ? null : export.exactTokens);
        t.put("export_exact_model", export == null || export.exactTokens < 0 ? null : export.exactTokensModel);
        t.put("prompt", a == null ? null : nn(a.promptTokens));
        t.put("cached", a == null ? null : nn(a.cachedTokens));
        t.put("answer", a == null ? null : nn(a.answerTokens));
        t.put("thoughts", a == null ? null : nn(a.thoughtsTokens));
        t.put("tool", a == null ? null : nn(a.toolTokens));
        t.put("total", a == null ? null : nn(a.totalTokens));
        m.put("tokens", t);

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("text", a == null ? "" : a.text);
        r.put("finish_reason", a == null ? "" : a.finishReason);
        r.put("duration_s", a == null ? null : a.durationMs / 1000.0);
        r.put("rate_limit_wait_s", a == null ? 0 : a.rateLimitWaitSec);
        r.put("model_transfer", a == null ? "" : a.transfer);
        r.put("note", a == null ? "" : a.note);
        m.put("response", r);

        if (impact != null) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("json_status", impact.status);
            res.put("error", impact.error);
            res.put("changed_element", impact.changedElement);
            res.put("affected_ids", new ArrayList<>(impact.affectedIds));
            res.put("unknown_ids", new ArrayList<>(impact.unknownIds));
            res.put("parsed", impact.parsed);
            m.put("result", res);
        } else if (idCheck != null) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("ids_cited", new ArrayList<>(idCheck.cited));
            res.put("unknown_ids", new ArrayList<>(idCheck.unknown));
            m.put("result", res);
        } else {
            m.put("result", null);
        }
        return m;
    }

    private static Integer nn(int v) {
        return v < 0 ? null : v;
    }

    /** Unbekannte Tokenzahlen (-1) bleiben leer, damit Summen in Excel stimmen. */
    private static String n(int v) {
        return v < 0 ? "" : String.valueOf(v);
    }
}
