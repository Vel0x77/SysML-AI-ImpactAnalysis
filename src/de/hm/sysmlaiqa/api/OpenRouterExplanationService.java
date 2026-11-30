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
 * Anbindung an OpenRouter (https://openrouter.ai), OpenAI-kompatible REST-API /api/v1/chat/completions.
 * Ersatz für Ollama, weil kein lokales Modell bereitsteht. Standard ist das kostenlose NVIDIA Nemotron 3 Ultra.
 *
 * Gesprächsaufbau wie bei Gemini/Ollama: System-Prompt, Modelldaten, bisheriger Chat, Frage – alles mit jeder Anfrage
 * (kein Upload-Cache). Kein Grounding, kein Fallback-Modell. Thinking über den Parameter "reasoning", wenn OpenRouter
 * ihn für das Modell meldet. Eingabelimit = context_length aus der Modellliste von OpenRouter.
 *
 * Kostenlose Modelle (":free") haben enge Limits (pro Minute und pro Tag); Rate-Limits werden wie bei Gemini
 * kurz abgewartet und erneut versucht, ein Tageslimit wird als solches gemeldet.
 */
public class OpenRouterExplanationService implements ExplanationService {

    public static final String BASE_URL = "https://openrouter.ai/api/v1";
    /** NVIDIA Nemotron 3 Ultra (free) – Vorgabe von Betreuern und Team. */
    public static final String DEFAULT_MODEL = "nvidia/nemotron-3-ultra-550b-a55b:free";
    /** Name der Anwendung, den OpenRouter in seiner Übersicht anzeigt (enthält keine persönlichen Daten). */
    private static final String APP_TITLE = "SysML AI Impact Analysis (CATIA plugin)";

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final List<String[]> history = Collections.synchronizedList(new ArrayList<>());   // {role, content}
    private boolean focusSentInChat = false;
    private volatile boolean cancelled = false;
    private volatile CompletableFuture<HttpResponse<String>> running;
    /** Modell-ID → {context_length, max_completion_tokens, reasoning (1/0)}; aus /models, einmal geladen. */
    private final Map<String, int[]> modelInfo = new HashMap<>();
    private volatile boolean modelInfoLoaded = false;
    private final Set<String> knownModels = new HashSet<>();
    private volatile java.util.function.Consumer<String> statusListener;

    // ═══════════════════════════════════════════════════════════════════════
    // Einstellungen
    // ═══════════════════════════════════════════════════════════════════════

    public static String apiKey() {
        return Preferences.userNodeForPackage(SysmlAiQaPlugin.class).get(SysmlAiQaPlugin.OPENROUTER_API_KEY_PREF, "").trim();
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ExplanationService
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public String providerLabel() {
        return "OpenRouter";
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
        String key = apiKey();
        if (key.isEmpty()) {
            return Answer.error("No OpenRouter API key configured. Enter it under \"Settings…\" (section OpenRouter).", 0);
        }
        if (s.freshChat) resetConversation();
        int previousTurns = previousTurns();
        boolean firstInChat = history.isEmpty();
        String questionText = PromptLoader.buildQuestionMessage(focusInfo, question, firstInChat || !focusSentInChat,
                s.isImpact() ? s.scenario : null);
        String systemPrompt = PromptLoader.buildSystemPrompt(GeminiExplanationService.getBaseDirectory(), s);
        String modelMessage = PromptLoader.buildModelMessage(modelContent, s.format);
        String reasoning = reasoningJson(s.model, s.thinkingLevel);

        StringBuilder body = new StringBuilder("{\"model\":\"").append(esc(s.model)).append("\",\"stream\":false,\"messages\":[");
        body.append(msg("system", systemPrompt)).append(',').append(msg("user", modelMessage));
        synchronized (history) {
            for (String[] h : history) body.append(',').append(msg(h[0], h[1]));
        }
        body.append(',').append(msg("user", questionText)).append("],");
        body.append("\"temperature\":").append(s.temperature).append(",\"max_tokens\":").append(s.maxOutputTokens);
        if (reasoning != null) body.append(",\"reasoning\":").append(reasoning);
        body.append('}');

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .header("X-Title", APP_TITLE)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .timeout(Duration.ofSeconds(s.timeoutSec))
                .build();

        Answer result = null;
        int waited = 0;
        try {
            for (int attempt = 0; result == null; attempt++) {
                if (cancelled) throw new InterruptedException("cancelled");
                log("Sending request to OpenRouter " + s.model + " (" + String.format("%.1f", body.length() / 1024.0) + " KB)"
                        + (attempt > 0 ? ", attempt " + (attempt + 1) : "") + " ...");
                HttpResponse<String> resp = sendCancellable(req);
                Map<String, Object> json = parseObj(resp.body());
                Map<String, Object> error = Json.obj(json.get("error"));
                int status = resp.statusCode();
                if (status == 200 && !error.isEmpty()) status = num(error.get("code")) > 0 ? num(error.get("code")) : 502;
                if (status == 200) {
                    result = success(json, s, reasoning, start);
                    if (result.success) {
                        history.add(new String[]{"user", questionText});
                        history.add(new String[]{"assistant", result.text});
                        if (focusInfo != null) focusSentInChat = true;
                    }
                    break;
                }
                String err = errorText(error, resp.body());
                boolean daily = status == 429 && err.toLowerCase().contains("per-day");
                if (status == 429 && !daily && attempt < s.max429Retries) {
                    int wait = Math.min(s.max429WaitSec, retryAfter(resp, error));
                    if (wait > 0) {
                        log("Rate limit at OpenRouter (" + shorten(err) + ") – waiting " + wait + " s ...");
                        sleepCancellable(wait);
                        waited += wait;
                        continue;
                    }
                }
                result = Answer.error(httpError(s.model, status, err, daily), System.currentTimeMillis() - start);
                result.dailyLimit = daily;
                if (status == 400 && err.toLowerCase().contains("context length")) result.tooLarge = true;
            }
        } catch (InterruptedException | java.util.concurrent.CancellationException e) {
            result = new Answer(GeminiExplanationService.CANCELLED, "-", false, System.currentTimeMillis() - start, -1, -1, "CANCELLED");
        } catch (java.net.http.HttpTimeoutException e) {
            result = Answer.error("Timeout: " + s.model + " did not answer within " + s.timeoutSec + " s. Free models on OpenRouter "
                    + "can be slow: increase the timeout under Settings…, lower \"Thinking\", or choose a smaller context.",
                    System.currentTimeMillis() - start);
        } catch (java.io.IOException e) {
            result = Answer.error(connectionError(e), System.currentTimeMillis() - start);
        }
        result.rateLimitWaitSec = waited;
        result.userMessage = questionText;
        result.previousTurns = previousTurns;
        return result;
    }

    /** Antwort mit HTTP 200 auswerten. */
    private Answer success(Map<String, Object> json, AskSettings s, String reasoning, long start) {
        List<Object> choices = Json.arr(json.get("choices"));
        Map<String, Object> choice = choices.isEmpty() ? new HashMap<>() : Json.obj(choices.get(0));
        Map<String, Object> message = Json.obj(choice.get("message"));
        String text = Json.str(message.get("content"));
        String finish = Json.str(choice.get("finish_reason"));
        Map<String, Object> usage = Json.obj(json.get("usage"));
        int promptTokens = num(usage.get("prompt_tokens"));
        int answerTokens = num(usage.get("completion_tokens"));
        if (text.isBlank()) {
            return Answer.error("Empty answer from " + s.model + " (finish_reason=" + (finish.isEmpty() ? "none" : finish) + "). "
                    + ("length".equals(finish) ? "The output limit was used up before any text was written (the model may have "
                    + "spent it on reasoning). Increase \"Max tokens\" or lower \"Thinking\"."
                    : "The model returned no text. Try again or choose another model."), System.currentTimeMillis() - start);
        }
        if ("length".equals(finish)) text += "\n\n[Answer cut off: max. output tokens reached. Increase \"Max tokens\".]";
        Answer a = new Answer(text, s.model, true, System.currentTimeMillis() - start, promptTokens, answerTokens,
                finish.isEmpty() ? "stop" : finish);
        a.modelVersion = Json.str(json.get("model"));
        String provider = Json.str(json.get("provider"));
        if (!provider.isEmpty()) a.modelVersion += " via " + provider;
        a.totalTokens = num(usage.get("total_tokens"));
        a.thoughtsTokens = num(Json.obj(usage.get("completion_tokens_details")).get("reasoning_tokens"));
        a.cachedTokens = num(Json.obj(usage.get("prompt_tokens_details")).get("cached_tokens"));
        a.transfer = "inline";
        a.thinkingUsed = reasoning == null ? "default" : s.thinkingLevel;
        String thoughts = Json.str(message.get("reasoning"));
        if (!thoughts.isEmpty()) a.note = "The model reasoned before answering (" + thoughts.length() + " characters, not part of the answer).";
        log("OpenRouter " + s.model + " answered in " + (System.currentTimeMillis() - start) + " ms, tokens in/out: "
                + promptTokens + "/" + answerTokens);
        return a;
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
        String reasoning = reasoningCached(s.model, s.thinkingLevel);
        p.generationConfig = "provider: OpenRouter (" + BASE_URL + ")\nmodel: " + s.model + "\ntemperature: " + s.temperature
                + "\nmax_tokens: " + s.maxOutputTokens
                + "\nreasoning: " + (reasoning == null ? "not sent (model default)" : reasoning)
                + "\ngrounding: not available\ntimeout: " + s.timeoutSec + " s";
        p.transferNote = "System prompt, model data and question are sent with every request (no upload cache with OpenRouter). "
                + "Free models: the hosting provider may log or use prompts – check your privacy settings at openrouter.ai.";
        return p;
    }

    /** Kostenlose Modelle (":free") laut OpenRouter, das Standardmodell zuerst. */
    @Override
    public List<String> listAvailableModels() {
        loadModelInfo(true);
        List<String> out = new ArrayList<>();
        synchronized (modelInfo) {
            for (String id : knownModels) if (id.endsWith(":free")) out.add(id);
        }
        Collections.sort(out);
        if (out.remove(DEFAULT_MODEL)) out.add(0, DEFAULT_MODEL);
        return out;
    }

    @Override
    public boolean supportsThinking(String model) {
        int[] info = info(model);
        return info != null && info[2] == 1;
    }

    @Override
    public boolean isUnknownModel(String model) {
        loadModelInfo(false);
        synchronized (modelInfo) {
            return modelInfoLoaded && !knownModels.contains(model);
        }
    }

    @Override
    public int inputTokenLimit(String model) {
        int[] info = info(model);
        return info != null && info[0] > 0 ? info[0] : -1;
    }

    /** Prüft den Schlüssel (GET /key). Gibt eine lesbare Beschreibung zurück; wirft bei Fehlern eine Exception mit Meldung. */
    public static String testKey(String key) throws Exception {
        HttpResponse<String> resp = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build().send(
                HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/key")).header("Authorization", "Bearer " + key)
                        .timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofString());
        Map<String, Object> json = parseObj(resp.body());
        if (resp.statusCode() != 200) {
            throw new Exception("OpenRouter rejected the key (HTTP " + resp.statusCode() + "): "
                    + errorText(Json.obj(json.get("error")), resp.body()));
        }
        Map<String, Object> d = Json.obj(json.get("data"));
        boolean freeTier = Boolean.parseBoolean(Json.str(d.get("is_free_tier")));
        return "The key is valid." + (freeTier
                ? "\nFree tier (no credits bought): free models allow about 20 requests per minute and 50 per day."
                : "\nCredits on the account: free models allow more requests per day.");
    }

    // ═══════════════════════════════════════════════════════════════════════
    // Hilfsfunktionen
    // ═══════════════════════════════════════════════════════════════════════

    private int[] info(String model) {
        loadModelInfo(false);
        synchronized (modelInfo) {
            return modelInfo.get(model);
        }
    }

    /** GET /models (öffentlich, ohne Schlüssel): Kontextlänge und Reasoning-Fähigkeit aller Modelle. */
    private void loadModelInfo(boolean force) {
        if (modelInfoLoaded && !force) return;
        try {
            HttpResponse<String> resp = httpClient.send(HttpRequest.newBuilder().uri(URI.create(BASE_URL + "/models"))
                    .timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log("Could not load the OpenRouter model list (HTTP " + resp.statusCode() + ")");
                return;
            }
            Map<String, int[]> info = new HashMap<>();
            for (Object o : Json.arr(parseObj(resp.body()).get("data"))) {
                Map<String, Object> m = Json.obj(o);
                String id = Json.str(m.get("id"));
                if (id.isEmpty()) continue;
                Map<String, Object> top = Json.obj(m.get("top_provider"));
                int ctx = num(top.get("context_length")) > 0 ? num(top.get("context_length")) : num(m.get("context_length"));
                boolean reasoning = false;
                for (Object p : Json.arr(m.get("supported_parameters"))) if ("reasoning".equals(Json.str(p))) reasoning = true;
                info.put(id, new int[]{ctx, num(top.get("max_completion_tokens")), reasoning ? 1 : 0});
            }
            synchronized (modelInfo) {
                modelInfo.clear();
                modelInfo.putAll(info);
                knownModels.clear();
                knownModels.addAll(info.keySet());
                modelInfoLoaded = true;
            }
        } catch (Exception e) {
            log(connectionError(e));
        }
    }

    /** Wert für "reasoning" (JSON) oder null = nicht senden. Nur bei Modellen, für die OpenRouter "reasoning" meldet. */
    private String reasoningJson(String model, String level) {
        if (level == null || "default".equals(level) || !supportsThinking(model)) return null;
        return reasoningFor(level);
    }

    private String reasoningCached(String model, String level) {
        if (level == null || "default".equals(level)) return null;
        int[] i;
        synchronized (modelInfo) { i = modelInfo.get(model); }
        return i != null && i[2] == 1 ? reasoningFor(level) : null;
    }

    /** minimal = Reasoning aus; low/medium/high = Stufe. */
    private static String reasoningFor(String level) {
        return "minimal".equals(level) ? "{\"enabled\":false}" : "{\"effort\":\"" + level + "\"}";
    }

    /** Wartezeit in Sekunden laut Retry-After bzw. X-RateLimit-Reset; sonst 20 s (Minutenlimit der Free-Modelle). */
    private static int retryAfter(HttpResponse<String> resp, Map<String, Object> error) {
        try {
            String ra = resp.headers().firstValue("Retry-After").orElse("");
            if (!ra.isEmpty()) return Math.max(1, (int) Math.ceil(Double.parseDouble(ra)));
            Map<String, Object> headers = Json.obj(Json.obj(error.get("metadata")).get("headers"));
            String reset = Json.str(headers.get("X-RateLimit-Reset"));
            if (!reset.isEmpty()) {
                long ms = Long.parseLong(reset) - System.currentTimeMillis();
                return (int) Math.max(1, Math.min(120, (ms + 999) / 1000));
            }
        } catch (RuntimeException ignored) { }
        return 20;
    }

    private void sleepCancellable(int seconds) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            if (cancelled) throw new InterruptedException("cancelled");
            Thread.sleep(200);
        }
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

    /** Fehlermeldung von OpenRouter inkl. der Meldung des eigentlichen Anbieters (metadata.raw), falls vorhanden. */
    static String errorText(Map<String, Object> error, String body) {
        String m = Json.str(error.get("message"));
        String raw = Json.str(Json.obj(error.get("metadata")).get("raw"));
        if (!raw.isEmpty() && !m.contains(raw)) m += " – " + raw;
        if (m.isEmpty()) m = body == null ? "" : body.length() > 300 ? body.substring(0, 300) + " …" : body;
        return m.trim();
    }

    static String httpError(String model, int status, String err, boolean daily) {
        String e = err.toLowerCase();
        if (status == 401) return "OpenRouter rejected the API key (HTTP 401). Check the key under Settings… (OpenRouter → Test).";
        if (daily) {
            return "Daily limit of free requests at OpenRouter reached (HTTP 429). Try again tomorrow; buying at least 10 credits "
                    + "raises the limit of free models. Details: " + shorten(err);
        }
        if (status == 429) {
            return "Rate limit at OpenRouter for " + model + " (HTTP 429). Free models allow about 20 requests per minute, and the "
                    + "hosting provider may be busy. Wait a moment and send again. Details: " + shorten(err);
        }
        if (status == 404 && e.contains("data policy")) {
            return "OpenRouter has no endpoint for " + model + " that matches your privacy settings (HTTP 404). Free models need "
                    + "\"Enable free endpoints that may train on inputs\" (or similar) at openrouter.ai → Settings → Privacy. "
                    + "Note: the model data is then sent to a provider that may log it.";
        }
        if (status == 404 || (status == 400 && e.contains("not a valid model"))) {
            return "OpenRouter does not know the model \"" + model + "\" (HTTP " + status + "). Click Refresh and choose a listed model.";
        }
        if (status == 402) return "OpenRouter: insufficient credits for " + model + " (HTTP 402). Choose a model ending in \":free\".";
        if (status == 400 && e.contains("context length")) {
            return "The request is too long for " + model + " (HTTP 400): " + shorten(err)
                    + " Choose a smaller context (selected packages or element surroundings).";
        }
        return "OpenRouter error for " + model + " (HTTP " + status + "): " + (err.isEmpty() ? "no details" : shorten(err));
    }

    static String connectionError(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String what = root.getClass().getSimpleName() + (root.getMessage() == null ? "" : ": " + root.getMessage());
        return "OpenRouter not reachable at " + BASE_URL + " (" + what + "). Check the internet connection or proxy.";
    }

    /** JSON-Objekt der Antwort; leer, wenn die Antwort kein JSON ist (z. B. HTML-Fehlerseite eines Proxys). */
    private static Map<String, Object> parseObj(String body) {
        try {
            return Json.obj(Json.parse(body));
        } catch (RuntimeException e) {
            return new HashMap<>();
        }
    }

    private static String shorten(String s) {
        return s.length() > 400 ? s.substring(0, 400) + " …" : s;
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
        String prefixed = SysmlAiQaPlugin.LOG_PREFIX + EvaluationLog.redact(m);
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
