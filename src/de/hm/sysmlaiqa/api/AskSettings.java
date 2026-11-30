package de.hm.sysmlaiqa.api;

/**
 * Alle Einstellungen einer Anfrage – kommen direkt aus dem "Ask AI about the model"-Fenster.
 * Werden pro Antwort ins Evaluations-Log geschrieben, damit Versuche reproduzierbar sind.
 */
public class AskSettings {
    public static final String PROVIDER_GEMINI = "gemini";
    public static final String PROVIDER_OLLAMA = "ollama";
    public static final String PROVIDER_OPENROUTER = "openrouter";
    public static final String TASK_IMPACT = "impact";
    public static final String TASK_QA = "qa";

    /** LLM-Anbieter: {@link #PROVIDER_GEMINI} (Cloud), {@link #PROVIDER_OPENROUTER} (Cloud) oder {@link #PROVIDER_OLLAMA} (lokal, SYS-REQ_US_06_02). */
    public String provider = PROVIDER_GEMINI;
    /** Aufgabe: Impact-Analyse (Änderungsszenario, JSON-Antwort) oder freie Frage (bisheriges Q&A). */
    public String task = TASK_IMPACT;
    /** Änderungsszenario (nur bei Impact-Analyse, sonst null). */
    public ChangeScenario scenario;
    /** Ollama: Kontextfenster (num_ctx) in Tokens – zugleich das Eingabelimit (SYS-REQ_US_15_02). */
    public int numCtx = 32768;
    /** Zeitlimit einer Anfrage in Sekunden (SYS-REQ_US_15_01). */
    public int timeoutSec = 120;
    public String model = "gemini-3.8-flash";
    public double temperature = 0.0;
    public int maxOutputTokens = 8192;
    public boolean grounding = false;        // Google-Suche (verfälscht Evaluation, daher Standard aus)
    public boolean freshChat = true;         // jede Frage in einem neuen Chat (unabhängige Antworten)
    public boolean allowFallback = false;    // bei Überlastung automatisch anderes Modell nutzen
    public boolean requireIds = false;       // KI soll Element-IDs als [id:...] angeben (Halluzinations-Check)
    public int repetitions = 1;              // wie oft jede Frage gestellt wird (Konsistenz)
    /** Denktiefe des Modells: "default", "minimal", "low", "medium", "high". Weniger = schneller, evtl. schlechter. */
    public String thinkingLevel = "default";
    public boolean cacheModel = true;        // Modell einmal hochladen (Gemini-Cache) statt bei jeder Frage mitschicken
    public int max429WaitSec = 30;           // bei Rate-Limit (pro Minute) höchstens so lange auf Google warten
    public int max429Retries = 2;            // so oft nach einem Rate-Limit erneut versuchen
    public String scope = "FULL_MODEL";      // nur fürs Log: FULL_MODEL, SELECTION, FOCUS_NEIGHBOURHOOD
    /** Format der Modelldaten: ModelExport.FORMAT_V1 (JSON) oder FORMAT_V2 (SysML-v2-Text). Bestimmt auch den System-Prompt. */
    public String format = ModelExport.FORMAT_V1;
    /** Nur fürs Log: weitere Einstellungen des Fensters bzw. Testlaufs. */
    public boolean mentionFocus = false;     // "Mention selected element"
    public int relationDepth = -1;           // Depth: relations (nur bei Element + Umgebung, sonst -1)
    public int siblingDepth = -1;            // Depth: neighbours (nur bei Element + Umgebung, sonst -1)
    public int pauseSec = 0;                 // Testlauf: Extra-Pause zwischen Anfragen
    /** Nicht im Log: Tokens der Modelldaten (genau, sonst geschätzt) – zum Erkennen, dass eine Anfrage nie ins Minutenlimit passt. */
    public long modelTokens = -1;
    /** Nicht im Log: so oft bei Überlastung (HTTP 503 "high demand") erneut versuchen; Testlauf geduldiger. */
    public int maxOverloadRetries = 3;

    public boolean isOllama() {
        return PROVIDER_OLLAMA.equals(provider);
    }

    public boolean isImpact() {
        return TASK_IMPACT.equals(task);
    }

    public AskSettings copy() {
        AskSettings c = new AskSettings();
        c.model = model;
        c.temperature = temperature;
        c.maxOutputTokens = maxOutputTokens;
        c.grounding = grounding;
        c.freshChat = freshChat;
        c.allowFallback = allowFallback;
        c.requireIds = requireIds;
        c.repetitions = repetitions;
        c.cacheModel = cacheModel;
        c.thinkingLevel = thinkingLevel;
        c.max429WaitSec = max429WaitSec;
        c.max429Retries = max429Retries;
        c.scope = scope;
        c.format = format;
        c.mentionFocus = mentionFocus;
        c.relationDepth = relationDepth;
        c.siblingDepth = siblingDepth;
        c.pauseSec = pauseSec;
        c.modelTokens = modelTokens;
        c.maxOverloadRetries = maxOverloadRetries;
        c.provider = provider;
        c.task = task;
        c.scenario = scenario;
        c.numCtx = numCtx;
        c.timeoutSec = timeoutSec;
        return c;
    }
}
