package de.hm.sysmlaiqa.api;

import com.nomagic.magicdraw.core.Application;
import de.hm.sysmlaiqa.core.SysmlAiQaPlugin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.prefs.Preferences;

/**
 * Anbindung an ein lokal betriebenes LLM über Ollama (SYS-REQ_US_06_02), REST-API /api/chat.
 *
 * Adresse, Kontextfenster (num_ctx) und Zeitlimit stehen unter "Settings…" und lassen sich ohne Neustart ändern.
 * Wichtig: Ollama schneidet zu lange Eingaben stillschweigend ab, wenn num_ctx zu klein ist. Deshalb geht num_ctx
 * mit jeder Anfrage mit, gilt als Eingabelimit (Senden wird vorher gesperrt, SYS-REQ_US_15_02) und eine Antwort,
 * deren Eingabe das Fenster gefüllt hat, bekommt einen Hinweis.
 *
 * Gesprächsaufbau wie bei Gemini: System-Prompt, Modelldaten, bisheriger Chat, Frage. Kein Grounding (SYS-REQ_US_10_02).
 * Thinking nur, wenn Ollama für das Modell die Fähigkeit "thinking" meldet (SYS-REQ_US_07_02).
 */
public class OllamaExplanationService implements ExplanationService {

    public static final String DEFAULT_URL = "http://localhost:11434";
    public static final int DEFAULT_NUM_CTX = 32768;
    /** Vorschlag für das Dropdown, bevor "Refresh" die installierten Modelle lädt. */
    public static final String DEFAULT_MODEL = "llama3.1:8b";

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final List<String[]> history = Collections.synchronizedList(new ArrayList<>());   // {role, content}
    private boolean focusSentInChat = false;
    private volatile boolean cancelled = false;
    private volatile CompletableFuture<HttpResponse<String>> running;
    private final Map<String, Set<String>> capabilities = new HashMap<>();
    private final Map<String, Integer> contextLength = new HashMap<>();
    private final Set<String> unknownModels = new HashSet<>();
    private volatile java.util.function.Consumer<String> statusListener;

    // ═══════════════════════════════════════════════════════════════════════
    // Einstellungen
    // ═══════════════════════════════════════════════════════════════════════

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(SysmlAiQaPlugin.class);
    }

    public static String baseUrl() {
        String u = prefs().get(SysmlAiQaPlugin.OLLAMA_URL_PREF, DEFAULT_URL).trim();
        if (u.isEmpty()) u = DEFAULT_URL;
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    public static int configuredNumCtx() {
        return Math.max(512, prefs().getInt(SysmlAiQaPlugin.OLLAMA_CTX_PREF, DEFAULT_NUM_CTX));
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ExplanationService
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public String providerLabel() {
        return "Ollama";
    }

    @Override
    public void resetConversation() {
        history.clear();
        focusSentInChat = false;
    }

    @Override
    public void cancel() {
        cancelled = true;
        CompletableFuture<HttpResponse<String>> f = running;
        if (f != null) f.cancel(true);
    }

    @Override
    public void resetCancel() {
        cancelled = false;
    }

    @Override
    public int previousTurns() {
        return history.size() / 2;
    }

    @Override
    public void setStatusListener(java.util.function.Consumer<String> listener) {
        statusListener = listener;
    }

    @Override
    public Answer ask(String question, String modelContent, String focusInfo, AskSettings s) {
        long start = System.currentTimeMillis();
        if (s.freshChat) resetConversation();
        int previousTurns = previousTurns();
        boolean firstInChat = history.isEmpty();
        String questionText = PromptLoader.buildQuestionMessage(focusInfo, question, firstInChat || !focusSentInChat,
                s.isImpact() ? s.scenario : null);
        String systemPrompt = PromptLoader.buildSystemPrompt(GeminiExplanationService.getBaseDirectory(), s);
        String modelMessage = PromptLoader.buildModelMessage(modelContent, s.format);
        String thinking = thinkingValue(s.model, s.thinkingLevel);

        StringBuilder body = new StringBuilder("{\"model\":\"").append(esc(s.model)).append("\",\"stream\":false,\"messages\":[");
        body.append(msg("system", systemPrompt)).append(',').append(msg("user", modelMessage));
        synchronized (history) {
            for (String[] h : history) body.append(',').append(msg(h[0], h[1]));
        }
        body.append(',').append(msg("user", questionText)).append("],");
        body.append("\"options\":{\"temperature\":").append(s.temperature)
                .append(",\"num_predict\":").append(s.maxOutputTokens)
                .append(",\"num_ctx\":").append(s.numCtx).append('}');
        if (thinking != null) body.append(",\"think\":").append(thinking);
        body.append('}');

        log("Sending request to Ollama " + s.model + " (" + String.format("%.1f", body.length() / 1024.0) + " KB, num_ctx "
                + s.numCtx + ") ...");
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/api/chat"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .timeout(Duration.ofSeconds(s.timeoutSec))
                .build();

        Answer result;
        try {
            if (cancelled) throw new InterruptedException("cancelled");
            HttpResponse<String> resp = sendCancellable(req);
            Map<String, Object> json = Json.obj(Json.parse(resp.body()));
            if (resp.statusCode() != 200) {
                String err = Json.str(json.get("error"));
                result = Answer.error(httpError(s.model, resp.statusCode(), err), System.currentTimeMillis() - start);
            } else {
                Map<String, Object> message = Json.obj(json.get("message"));
                String text = Json.str(message.get("content"));
                String done = Json.str(json.get("done_reason"));
                int promptTokens = num(json.get("prompt_eval_count"));
                int answerTokens = num(json.get("eval_count"));
                if (text.isBlank()) {
                    result = Answer.error("Empty answer from " + s.model + " (done_reason=" + (done.isEmpty() ? "none" : done) + "). "
                            + ("length".equals(done) ? "The output limit was used up before any text was written. Increase \"Max tokens\"."
                            : "The model returned no text. Try again or choose another model."), System.currentTimeMillis() - start);
                } else {
                    if ("length".equals(done)) text += "\n\n[Answer cut off: max. output tokens reached. Increase \"Max tokens\".]";
                    result = new Answer(text, s.model, true, System.currentTimeMillis() - start, promptTokens, answerTokens,
                            done.isEmpty() ? "stop" : done);
                    result.modelVersion = Json.str(json.get("model"));
                    result.totalTokens = promptTokens >= 0 ? promptTokens + Math.max(0, answerTokens) : -1;
                    result.thinkingUsed = thinking == null ? "default" : thinking.replace("\"", "");
                    String thoughts = Json.str(message.get("thinking"));
                    if (!thoughts.isEmpty()) result.note = "The model reasoned before answering (" + thoughts.length() + " characters, not part of the answer).";
                    if (promptTokens >= 0 && promptTokens >= s.numCtx - 16) {
                        result.note = (result.note.isEmpty() ? "" : result.note + " ") + "The request filled the whole context window (num_ctx "
                                + s.numCtx + "): Ollama may have cut off the beginning of the model data. Increase the context window under Settings….";
                    }
                    history.add(new String[]{"user", questionText});
                    history.add(new String[]{"assistant", text});
                    if (focusInfo != null) focusSentInChat = true;
                    log("Ollama " + s.model + " answered in " + (System.currentTimeMillis() - start) + " ms, tokens in/out: "
                            + promptTokens + "/" + answerTokens);
                }
            }
        } catch (InterruptedException | java.util.concurrent.CancellationException e) {
            result = new Answer(GeminiExplanationService.CANCELLED, "-", false, System.currentTimeMillis() - start, -1, -1, "CANCELLED");
        } catch (java.net.http.HttpTimeoutException e) {
            result = Answer.error("Timeout: " + s.model + " did not answer within " + s.timeoutSec + " s. Local models can be slow: "
                    + "increase the timeout under Settings…, lower \"Thinking\", or choose a smaller model or context.", System.currentTimeMillis() - start);
        } catch (java.io.IOException e) {
            result = Answer.error(connectionError(e), System.currentTimeMillis() - start);
        }
        result.userMessage = questionText;
        result.previousTurns = previousTurns;
        return result;
    }

    @Override
    public RequestPreview preview(String question, String modelContent, String focusInfo, AskSettings s) {
        RequestPreview p = new RequestPreview();
        PromptLoader.Template tpl = PromptLoader.loadTemplate(GeminiExplanationService.getBaseDirectory(), s.format, s.task);
        p.systemPrompt = PromptLoader.fill(tpl.text, s.requireIds && !s.isImpact(), s.format);
        p.systemPromptSource = tpl.source + (tpl.file != null ? " (" + tpl.file.getAbsolutePath() + ")" : "");
        p.modelMessage = PromptLoader.buildModelMessage(modelContent, s.format);
        boolean fresh = s.freshChat || s.repetitions > 1;
        if (!fresh) {
            synchronized (history) {
                for (String[] h : history) p.history.add(h[1]);
            }
        }
        boolean firstInChat = fresh || history.isEmpty();
        p.questionMessage = PromptLoader.buildQuestionMessage(focusInfo, question, firstInChat || !focusSentInChat,
                s.isImpact() ? s.scenario : null);
        String thinking = thinkingCached(s.model, s.thinkingLevel);
        p.generationConfig = "provider: Ollama (" + baseUrl() + ")\nmodel: " + s.model + "\ntemperature: " + s.temperature
                + "\nnum_predict (max tokens): " + s.maxOutputTokens + "\nnum_ctx (context window): " + s.numCtx
                + "\nthink: " + (thinking == null ? "not sent (model default)" : thinking)
                + "\ngrounding: not available\ntimeout: " + s.timeoutSec + " s";
        p.transferNote = "System prompt, model data and question are sent with every request (Ollama keeps no state between requests).";
        return p;
    }

    @Override
    public List<String> listAvailableModels() {
        List<String> out = new ArrayList<>();
        try {
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/api/tags"))
                    .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log("Could not load the Ollama model list (HTTP " + resp.statusCode() + ")");
                return out;
            }
            for (Object m : Json.arr(Json.obj(Json.parse(resp.body())).get("models"))) {
                String n = Json.str(Json.obj(m).get("name"));
                if (!n.isEmpty()) out.add(n);
            }
            Collections.sort(out);
        } catch (Exception e) {
            log(connectionError(e));
        }
        return out;
    }

    @Override
    public boolean supportsThinking(String model) {
        Set<String> caps = show(model);
        return caps != null && caps.contains("thinking");
    }

    @Override
    public boolean isUnknownModel(String model) {
        synchronized (unknownModels) {
            return unknownModels.contains(model);
        }
    }

    /** Eingabelimit = eingestelltes Kontextfenster, höchstens die Kontextlänge des Modells. */
    @Override
    public int inputTokenLimit(String model) {
        int ctx = configuredNumCtx();
        show(model);
        Integer max;
        synchronized (contextLength) {
            max = contextLength.get(model);
        }
        return max != null && max > 0 ? Math.min(ctx, max) : ctx;
    }

    /**
     * Tokenzahl der Modelldaten-Nachricht laut Ollama: die Nachricht wird einmal verarbeitet (prompt_eval_count),
     * ohne Antwort zu erzeugen. Kostet einen Durchlauf des Modells, deshalb nur nach "Export model".
     * -1, wenn die Zählung nicht möglich oder nicht verlässlich war (Kontextfenster voll, Zwischenspeicher).
     */
    @Override
    public int countTokens(String model, String modelContent, String format) {
        int ctx = configuredNumCtx();
        String prompt = PromptLoader.buildModelMessage(modelContent, format);
        String body = "{\"model\":\"" + esc(model) + "\",\"prompt\":\"" + esc(prompt) + "\",\"raw\":true,\"stream\":false,"
                + "\"options\":{\"num_predict\":1,\"num_ctx\":" + ctx + "}}";
        try {
            log("Counting tokens with Ollama " + model + " …");
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/api/generate"))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body))
                    .timeout(Duration.ofSeconds(300)).build(), HttpResponse.BodyHandlers.ofString());
            Map<String, Object> json = Json.obj(Json.parse(resp.body()));
            if (resp.statusCode() != 200) {
                log("Token count with Ollama failed: " + httpError(model, resp.statusCode(), Json.str(json.get("error"))));
                return -1;
            }
            int n = num(json.get("prompt_eval_count"));
            if (n >= ctx - 16) {
                log("The model data does not fit into the context window of " + ctx + " tokens (Settings… → Context window).");
                return -1;
            }
            if (n >= 0 && n < prompt.length() / 8) return -1;   // Teile kamen aus Ollamas Zwischenspeicher: Zahl unvollständig
            log("");
            return n;
        } catch (Exception e) {
            log("Token count with Ollama failed: " + connectionError(e));
            return -1;
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // Hilfsfunktionen
    // ═══════════════════════════════════════════════════════════════════════

    /** /api/show: Fähigkeiten und Kontextlänge des Modells (einmal abgefragt, dann gemerkt); null bei Fehlern. */
    private Set<String> show(String model) {
        synchronized (capabilities) {
            if (capabilities.containsKey(model)) return capabilities.get(model);
        }
        try {
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder().uri(URI.create(baseUrl() + "/api/show"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"model\":\"" + esc(model) + "\"}"))
                    .timeout(Duration.ofSeconds(10)).build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 404) {
                synchronized (unknownModels) { unknownModels.add(model); }
                return null;
            }
            if (resp.statusCode() != 200) return null;
            Map<String, Object> json = Json.obj(Json.parse(resp.body()));
            Set<String> caps = new HashSet<>();
            for (Object c : Json.arr(json.get("capabilities"))) caps.add(Json.str(c));
            for (Map.Entry<String, Object> e : Json.obj(json.get("model_info")).entrySet()) {
                if (e.getKey().endsWith(".context_length")) {
                    synchronized (contextLength) { contextLength.put(model, num(e.getValue())); }
                }
            }
            synchronized (unknownModels) { unknownModels.remove(model); }
            synchronized (capabilities) { capabilities.put(model, caps); }
            return caps;
        } catch (Exception e) {
            return null;   // nicht merken: nach dem Start von Ollama erneut fragen
        }
    }

    /** Wert für "think" (JSON) oder null = nicht senden. Nur bei Modellen mit Fähigkeit "thinking". */
    private String thinkingValue(String model, String level) {
        if (level == null || "default".equals(level) || !supportsThinking(model)) return null;
        return thinkingJson(model, level);
    }

    private String thinkingCached(String model, String level) {
        if (level == null || "default".equals(level)) return null;
        Set<String> caps;
        synchronized (capabilities) { caps = capabilities.get(model); }
        return caps != null && caps.contains("thinking") ? thinkingJson(model, level) : null;
    }

    /** minimal = aus; low/medium/high = Stufe bei gpt-oss, sonst an. */
    private static String thinkingJson(String model, String level) {
        if ("minimal".equals(level)) return "false";
        return model.toLowerCase().contains("gpt-oss") ? "\"" + level + "\"" : "true";
    }

    private HttpResponse<String> sendCancellable(HttpRequest request) throws java.io.IOException, InterruptedException {
        CompletableFuture<HttpResponse<String>> f = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        running = f;
        try {
            while (true) {
                if (cancelled) {
                    f.cancel(true);
                    throw new InterruptedException("cancelled");
                }
                try {
                    return f.get(200, TimeUnit.MILLISECONDS);
                } catch (TimeoutException ignored) {
                    // weiter warten, Abbruch prüfen
                } catch (java.util.concurrent.ExecutionException ee) {
                    Throwable c = ee.getCause();
                    if (c instanceof java.io.IOException) throw (java.io.IOException) c;
                    throw new java.io.IOException(c == null ? ee.toString() : c.toString(), c);
                }
            }
        } finally {
            running = null;
        }
    }

    static String httpError(String model, int status, String err) {
        if (status == 404 && err.toLowerCase().contains("not found")) {
            return "Ollama does not know the model \"" + model + "\" (HTTP 404). Download it with \"ollama pull " + model
                    + "\" or click Refresh and choose an installed model.";
        }
        if (err.toLowerCase().contains("does not support thinking")) {
            return model + " does not support thinking (HTTP " + status + "). Set Thinking to \"Model default\".";
        }
        return "Ollama error for " + model + " (HTTP " + status + "): " + (err.isEmpty() ? "no details" : err);
    }

    static String connectionError(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String what = root.getClass().getSimpleName() + (root.getMessage() == null ? "" : ": " + root.getMessage());
        return "Ollama not reachable at " + baseUrl() + " (" + what + "). Start Ollama (\"ollama serve\") or correct the "
                + "address under Settings….";
    }

    private static int num(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        try {
            return o == null ? -1 : (int) Double.parseDouble(String.valueOf(o));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String msg(String role, String content) {
        return "{\"role\":\"" + role + "\",\"content\":\"" + esc(content) + "\"}";
    }

    private static String esc(String s) {
        return GeminiExplanationService.escapeJson(s);
    }

    private void log(String m) {
        java.util.function.Consumer<String> l = statusListener;
        if (l != null) {
            try { l.accept(m); } catch (Throwable ignored) { }
        }
        if (m == null || m.isEmpty()) return;
        String prefixed = SysmlAiQaPlugin.LOG_PREFIX + m;
        try {
            javax.swing.SwingUtilities.invokeLater(() -> {
                try {
                    Application.getInstance().getGUILog().log(prefixed);
                } catch (Throwable ignored) { }
            });
        } catch (Throwable t) {
            System.out.println(prefixed);
        }
    }
}
