package de.hm.sysmlaiqa.api;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Baut die Nachrichten an das LLM.
 *
 * System-Prompt (FR9): ein Prompt je Format (SysML v1 JSON / SysML v2 Text). Er ist im Fenster sichtbar und
 * änderbar ("System prompt…"). Quelle in dieser Reihenfolge:
 *   1. eigene Fassung des Nutzers: Dokumente/SysML-AI-QA/prompts/System_Prompt[_v2].md (im Fenster bearbeitet)
 *   2. installierte Datei im Plugin-Ordner: prompts/System_Prompt[_v2].md
 *   3. eingebaute Standardfassung
 * Eine unveränderte Standardfassung einer älteren Version (die install.bat stehen lässt) zählt als Standard.
 *
 * Platzhalter: {idInstruction} wird bei "Cite element IDs" durch die ID-Anweisung ersetzt, sonst entfernt.
 * Die Antwortsprache wird nicht vorgegeben (NFR5) – sie ergibt sich aus der Frage.
 *
 * Erste Nachricht eines Chats: Modelldaten. Danach je Frage: optional das ausgewählte Element + Frage.
 * Wichtig für die Evaluation: Der System-Prompt ist eine Versuchsvariable. Jede verwendete Fassung wird mit
 * Prüfsumme archiviert (archive/prompts) und im Log referenziert.
 */
public class PromptLoader {

    private static final String PROMPT_DIR = "prompts";

    public static final String SOURCE_CUSTOM = "custom";
    public static final String SOURCE_INSTALLED = "installed";
    public static final String SOURCE_DEFAULT = "default";

    /** Hinweis im v1-Prompt: der Export (ab v8.0) lässt leere Felder weg. */
    static final String V1_OMITTED_FIELDS =
            "Fields without a value are omitted: a missing field means the value is not set in the model.";

    /** Standard für SysML v1 – inhaltlich identisch zu resources/System_Prompt.md. */
    static final String DEFAULT_V1 =
            "You are an assistant for SysML v1 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model as a JSON export: a flat list of elements, "
                    + "each with id, name, type, stereotypes, owner_id, documentation, values and relations "
                    + "(outgoing_relations, routing_details, association_ends, connector_details). "
                    + "Relations reference other elements by id. " + V1_OMITTED_FIELDS + "\n"
                    + "Answer the user's questions about this model. Base your answers on the model data.\n"
                    + "{idInstruction}\n";

    /** Standard für SysML v2 – inhaltlich identisch zu resources/System_Prompt_v2.md. */
    static final String DEFAULT_V2 =
            "You are an assistant for SysML models.\n"
                    + "With the first user message you receive the model in SysML v2 textual notation. "
                    + "It was generated from a SysML v1 model created in CATIA Magic. "
                    + "Every element has its model id as a short name in angle brackets, e.g. part def <_19_0_abc> Battery. "
                    + "Elements without a direct SysML v2 counterpart are kept as comments that name the SysML v1 type.\n"
                    + "Answer the user's questions about this model. Base your answers on the model data.\n"
                    + "{idInstruction}\n";

    /** Standard für SysML-v2-Modelle aus CATIA – inhaltlich identisch zu resources/System_Prompt_v2_native.md. */
    static final String DEFAULT_V2_NATIVE =
            "You are an assistant for SysML v2 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model in SysML v2 textual notation, as exported by CATIA Magic. "
                    + "If the model consists of several files, each file starts with a line \"// ===== File: <name> =====\".\n"
                    + "Answer the user's questions about this model. Base your answers on the model data.\n"
                    + "{idInstruction}\n";

    /**
     * Klassen der betroffenen Elemente – dieselben Begriffe und Definitionen wie im Bewertungsblatt der Studie
     * (Impact Analysis Test Plan, Blatt "Instructions", Abschnitt 5): direct / indirect / semantic.
     * Dazu: Containment, Pfade mit einem Schritt ohne Beziehung und die Richtung der Ausbreitung.
     */
    static final String IMPACT_CLASS_RULES =
            "Class of an affected element (how the change reaches it along \"path\"): "
                    + "\"direct\" = the element is linked to the changed element by one relationship; "
                    + "\"indirect\" = the element is reached only through two or more relationships (list the elements in between in \"path\"); "
                    + "\"semantic\" = the element is affected, but no relationship in the model leads to it (only text or domain knowledge). "
                    + "A relationship is a relation modelled in the model data, including ownership (containment); a dependency that "
                    + "exists only in a text, a value or through domain knowledge is not a relationship. If at least one step in \"path\" "
                    + "is not a relationship, the class is \"semantic\". "
                    + "Containment: an element is not affected just because it has the same owner as the changed element or an affected "
                    + "element; follow ownership only where the change actually reaches the owner or the owned element. Name the affected "
                    + "elements themselves: naming a package or subsystem does not cover the elements inside it. "
                    + "Follow relations in both directions: list the elements that depend on the changed element (e.g. requirements "
                    + "derived from it, elements that satisfy, verify or refine it) and the elements the changed element depends on, "
                    + "if the change affects them (e.g. a source requirement that is no longer fully covered by the requirements derived from it).";

    /** Antwortschema der Impact-Analyse (SYS-REQ_US_12_01), dokumentiert in docs/EXPORTFORMATE.md. */
    static final String IMPACT_SCHEMA =
            "Answer with exactly one JSON object and nothing else - no Markdown, no code fences, no text before or after it. Schema:\n"
                    + "{\n"
                    + "  \"changed_element\": \"<identifier of the changed element>\",\n"
                    + "  \"affected_elements\": [\n"
                    + "    {\n"
                    + "      \"id\": \"<identifier exactly as in the model data>\",\n"
                    + "      \"name\": \"<name of the element>\",\n"
                    + "      \"class\": \"direct | indirect | semantic\",\n"
                    + "      \"path\": [\"<identifier of the changed element>\", \"<identifier>\", \"<identifier of this element>\"],\n"
                    + "      \"reason\": \"<one sentence why this element is affected>\"\n"
                    + "    }\n"
                    + "  ]\n"
                    + "}\n"
                    + "Rules: list each affected element once; do not list the changed element itself; use only identifiers that occur "
                    + "in the model data, exactly as written there. " + IMPACT_CLASS_RULES
                    + " If no element is affected, return an empty list.\n";

    /** Wie die Elemente gefunden werden: Beziehungen und Inhalt (Text, Werte) samt Fachwissen – für "semantic". */
    static final String IMPACT_SEMANTIC_HINT =
            "Also find the elements that are affected although no relationship leads to them: read the names, documentation, "
                    + "requirement texts, values and constraints of the elements and use engineering and domain knowledge "
                    + "(e.g. a requirement whose text depends on the changed value, or a component whose design physically depends "
                    + "on it). Name only elements that exist in the model data.\n";

    /** Impact-Analyse, SysML v1 – inhaltlich identisch zu resources/System_Prompt_Impact.md. */
    static final String DEFAULT_IMPACT_V1 =
            "You are an assistant for change impact analysis of SysML v1 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model as a JSON export: a flat list of elements, "
                    + "each with id, name, type, stereotypes, owner_id, documentation, values and relations "
                    + "(outgoing_relations, routing_details, association_ends, connector_details). "
                    + "Relations reference other elements by id. The identifier of an element is its id. " + V1_OMITTED_FIELDS + "\n"
                    + "The user describes a change scenario: the changed element (its id), the type of change and optionally the new value.\n"
                    + "Determine every model element that is affected by this change. Follow the relationships in the model "
                    + "(modelled relations such as deriveReqt, satisfy, verify, refine, trace, allocate, generalization, ownership, "
                    + "typing, connectors, transitions). "
                    + IMPACT_SEMANTIC_HINT
                    + IMPACT_SCHEMA;

    /** Impact-Analyse, SysML v2 aus CATIA – inhaltlich identisch zu resources/System_Prompt_Impact_v2_native.md. */
    static final String DEFAULT_IMPACT_V2_NATIVE =
            "You are an assistant for change impact analysis of SysML v2 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model in SysML v2 textual notation, as exported by CATIA Magic. "
                    + "If the model consists of several files, each file starts with a line \"// ===== File: <name> =====\".\n"
                    + "The identifier of an element is its qualified name, e.g. RobotSystem::Power::battery. An element without a name "
                    + "is identified as <qualified name of its owner>::<keyword>_<n>: the keyword of its declaration with spaces replaced "
                    + "by underscores (e.g. part, use_case, connection, part_def), and n counts the unnamed elements with this keyword "
                    + "inside the same owner in the order of the text, starting at 1 (e.g. RobotSystem::connection_1).\n"
                    + "The user describes a change scenario: the changed element (its qualified name), the type of change and optionally the new value.\n"
                    + "Determine every definition and usage that is affected by this change. Follow the relationships in the model "
                    + "(membership, specialization, typing, redefinition, subsetting, satisfy, verify, derivation, allocation, "
                    + "connections, flows, bindings, transitions, dependencies). "
                    + IMPACT_SEMANTIC_HINT
                    + IMPACT_SCHEMA;

    /** Standard-Prompt (Eingabefeld "Prompt") der Impact-Analyse (SYS-REQ_US_09_02). */
    public static final String DEFAULT_IMPACT_PROMPT =
            "Determine all model elements that are affected by the change scenario above. "
                    + "Answer only with the JSON object described in the system prompt.";

    /** Wird angehängt (oder ersetzt {idInstruction}), wenn "Cite IDs" aktiv ist. */
    static final String ID_INSTRUCTION =
            "Whenever you mention a model element, add its id from the JSON directly after the name "
                    + "in the form [id:<id>], for example: Battery [id:_19_0_abc_123].";
    static final String ID_INSTRUCTION_V2_NATIVE =
            "Whenever you mention a model element, add its qualified name directly after the name "
                    + "in the form [id:<qualified name>], for example: Battery [id:RobotSystem::Battery].";
    static final String ID_INSTRUCTION_V2 =
            "Whenever you mention a model element, add its id (the short name in angle brackets) directly after the name "
                    + "in the form [id:<id>], for example: Battery [id:_19_0_abc_123].";

    // ---- Impact-Standardfassungen bis 3.6.0 (impact direct/indirect + dependency explicit/implicit). Nur noch für
    // LEGACY_DEFAULTS: eine unveränderte installierte Fassung davon zählt als Standard und wird ersetzt.

    /**
     * Regeln für gemischte Pfade (explicit/implicit) und die Richtung der Ausbreitung. Teil des Impact-Prompts;
     * die Fassungen ohne diese Regeln gelten weiter als "unverändert" (LEGACY_DEFAULTS).
     */
    private static final String OLD_IMPACT_PATH_RULES =
            "A path counts as \"explicit\" only if every step in it is a modelled relation; if at least one step has no "
                    + "modelled relation, the element is \"implicit\". Follow relations in both directions: list the elements that "
                    + "depend on the changed element (e.g. requirements derived from it, elements that satisfy, verify or refine it) "
                    + "and the elements the changed element depends on, if the change affects them (e.g. a source requirement that "
                    + "is no longer fully covered by the requirements derived from it).";

    /** Antwortschema der Impact-Analyse (SYS-REQ_US_12_01), dokumentiert in docs/EXPORTFORMATE.md. */
    private static final String OLD_IMPACT_SCHEMA =
            "Answer with exactly one JSON object and nothing else - no Markdown, no code fences, no text before or after it. Schema:\n"
                    + "{\n"
                    + "  \"changed_element\": \"<identifier of the changed element>\",\n"
                    + "  \"affected_elements\": [\n"
                    + "    {\n"
                    + "      \"id\": \"<identifier exactly as in the model data>\",\n"
                    + "      \"name\": \"<name of the element>\",\n"
                    + "      \"impact\": \"direct | indirect\",\n"
                    + "      \"dependency\": \"explicit | implicit\",\n"
                    + "      \"path\": [\"<identifier of the changed element>\", \"<identifier>\", \"<identifier of this element>\"],\n"
                    + "      \"reason\": \"<one sentence why this element is affected>\"\n"
                    + "    }\n"
                    + "  ]\n"
                    + "}\n"
                    + "Rules: list each affected element once; do not list the changed element itself; use only identifiers that occur "
                    + "in the model data; \"direct\" = one step from the changed element, \"indirect\" = through other elements "
                    + "(list them in \"path\"); \"explicit\" = through modelled relations, \"implicit\" = without a modelled relation "
                    + "(e.g. the text or a value depends on the changed element). " + OLD_IMPACT_PATH_RULES
                    + " If no element is affected, return an empty list.\n";

    /** Impact-Analyse, SysML v1 – inhaltlich identisch zu resources/System_Prompt_Impact.md. */
    private static final String OLD_IMPACT_V1 =
            "You are an assistant for change impact analysis of SysML v1 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model as a JSON export: a flat list of elements, "
                    + "each with id, name, type, stereotypes, owner_id, documentation, values and relations "
                    + "(outgoing_relations, routing_details, association_ends, connector_details). "
                    + "Relations reference other elements by id. The identifier of an element is its id. " + V1_OMITTED_FIELDS + "\n"
                    + "The user describes a change scenario: the changed element (its id), the type of change and optionally the new value.\n"
                    + "Determine every model element that is affected by this change, directly or indirectly. Consider explicit "
                    + "dependencies (modelled relations such as deriveReqt, satisfy, verify, refine, trace, allocate, generalization, "
                    + "ownership, typing, connectors) and implicit dependencies (no modelled relation, but the text, values or purpose "
                    + "of the element depend on the changed element). Base your answer on the model data only.\n"
                    + OLD_IMPACT_SCHEMA;

    /** Impact-Analyse, SysML v2 aus CATIA – inhaltlich identisch zu resources/System_Prompt_Impact_v2_native.md. */
    private static final String OLD_IMPACT_V2_NATIVE =
            "You are an assistant for change impact analysis of SysML v2 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model in SysML v2 textual notation, as exported by CATIA Magic. "
                    + "If the model consists of several files, each file starts with a line \"// ===== File: <name> =====\".\n"
                    + "The identifier of an element is its qualified name, e.g. RobotSystem::Power::battery. An element without a name "
                    + "is identified as <qualified name of its owner>::<keyword>_<n>: the keyword of its declaration with spaces replaced "
                    + "by underscores (e.g. part, use_case, connection, part_def), and n counts the unnamed elements with this keyword "
                    + "inside the same owner in the order of the text, starting at 1 (e.g. RobotSystem::connection_1).\n"
                    + "The user describes a change scenario: the changed element (its qualified name), the type of change and optionally the new value.\n"
                    + "Determine every definition and usage that is affected by this change, directly or indirectly. Consider explicit "
                    + "dependencies (membership, specialization, typing, redefinition, subsetting, satisfy, verify, derivation, "
                    + "allocation, connections, flows, bindings, dependencies) and implicit dependencies (no modelled relation, but the "
                    + "text, attribute values or purpose of the element depend on the changed element). Base your answer on the model data only.\n"
                    + OLD_IMPACT_SCHEMA;

    /** Prüfsummen (normalisiert) früher ausgelieferter Standardfassungen – gelten als "nicht geändert". */
    private static final Set<String> LEGACY_DEFAULTS = new HashSet<>(Arrays.asList(
            "You are an assistant for SysML v1 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model as a JSON export: a flat list of elements, each with id, name, type, stereotypes, owner_id, documentation, values and relations (outgoing_relations, routing_details, association_ends, connector_details). Relations reference other elements by id.\n"
                    + "Answer the user's questions about this model. Base your answers on the model data.\n"
                    + "Answer in the language of the question.\n"
                    + "{idInstruction}",
            "You are an assistant for SysML v1 models created in CATIA Magic.\n"
                    + "With the first user message you receive the model as a JSON export: a flat list of elements, each with id, name, type, stereotypes, owner_id, documentation, values and relations (outgoing_relations, routing_details, association_ends, connector_details). Relations reference other elements by id.\n"
                    + "Answer the user's questions about this model. Base your answers on the model data.\n"
                    + "Answer in the language of the question.\n"
                    + "{answerStyle}\n"
                    + "{idInstruction}"));

    static {
        // Standardfassungen vor dem Hinweis auf weggelassene Felder (bis Export v7.4)
        LEGACY_DEFAULTS.add(normalize(DEFAULT_V1.replace(" " + V1_OMITTED_FIELDS, "")));
        LEGACY_DEFAULTS.add(normalize(OLD_IMPACT_V1.replace(" " + V1_OMITTED_FIELDS, "")));
        // Impact-Standardfassungen mit impact/dependency (bis 3.6.0), mit und ohne Regeln zu gemischten Pfaden
        LEGACY_DEFAULTS.add(normalize(OLD_IMPACT_V1));
        LEGACY_DEFAULTS.add(normalize(OLD_IMPACT_V2_NATIVE));
        LEGACY_DEFAULTS.add(normalize(OLD_IMPACT_V1.replace(" " + OLD_IMPACT_PATH_RULES, "")));
        LEGACY_DEFAULTS.add(normalize(OLD_IMPACT_V1.replace(" " + V1_OMITTED_FIELDS, "").replace(" " + OLD_IMPACT_PATH_RULES, "")));
        LEGACY_DEFAULTS.add(normalize(OLD_IMPACT_V2_NATIVE.replace(" " + OLD_IMPACT_PATH_RULES, "")));
    }

    /** Ergebnis: Vorlage (mit Platzhaltern) und woher sie stammt. */
    public static class Template {
        public final String text;
        public final String source;   // custom / installed / default
        public final File file;       // null bei eingebauter Fassung

        Template(String text, String source, File file) {
            this.text = text;
            this.source = source;
            this.file = file;
        }
    }

    public static String fileName(String format) {
        return fileName(format, AskSettings.TASK_QA);
    }

    /** Dateiname des System-Prompts je Format und Aufgabe (Impact-Analyse / freie Frage). */
    public static String fileName(String format, String task) {
        if (AskSettings.TASK_IMPACT.equals(task)) {
            return ModelExport.FORMAT_V1.equals(format) ? "System_Prompt_Impact.md" : "System_Prompt_Impact_v2_native.md";
        }
        if (ModelExport.FORMAT_V2_NATIVE.equals(format)) return "System_Prompt_v2_native.md";
        return ModelExport.FORMAT_V2.equals(format) ? "System_Prompt_v2.md" : "System_Prompt.md";
    }

    /** Ordner für die im Fenster bearbeiteten Prompts (ohne Administratorrechte beschreibbar). */
    public static File customDir() {
        return new File(EvaluationLog.getDefaultBaseDir(), PROMPT_DIR);
    }

    public static File customFile(String format) {
        return customFile(format, AskSettings.TASK_QA);
    }

    public static File customFile(String format, String task) {
        return new File(customDir(), fileName(format, task));
    }

    public static String builtinDefault(String format) {
        return builtinDefault(format, AskSettings.TASK_QA);
    }

    public static String builtinDefault(String format, String task) {
        if (AskSettings.TASK_IMPACT.equals(task)) {
            return ModelExport.FORMAT_V1.equals(format) ? DEFAULT_IMPACT_V1 : DEFAULT_IMPACT_V2_NATIVE;
        }
        if (ModelExport.FORMAT_V2_NATIVE.equals(format)) return DEFAULT_V2_NATIVE;
        return ModelExport.FORMAT_V2.equals(format) ? DEFAULT_V2 : DEFAULT_V1;
    }

    public static Template loadTemplate(File baseDir, String format) {
        return loadTemplate(baseDir, format, AskSettings.TASK_QA);
    }

    /** Aktuelle Vorlage (noch mit Platzhaltern) – das, was der Nutzer im Fenster sieht und bearbeitet. */
    public static Template loadTemplate(File baseDir, String format, String task) {
        File custom = customFile(format, task);
        String text = read(custom);
        if (text != null) return new Template(text, SOURCE_CUSTOM, custom);
        File installed = new File(baseDir, PROMPT_DIR + File.separator + fileName(format, task));
        text = read(installed);
        // Unveränderte Standardfassung (aktuell oder aus einer älteren Version) zählt als "default"
        if (text != null && !LEGACY_DEFAULTS.contains(normalize(text))
                && !normalize(text).equals(normalize(builtinDefault(format, task)))) {
            return new Template(text, SOURCE_INSTALLED, installed);
        }
        return new Template(builtinDefault(format, task), SOURCE_DEFAULT, null);
    }

    public static void saveCustom(String format, String text) throws IOException {
        saveCustom(format, AskSettings.TASK_QA, text);
    }

    /** Speichert die im Fenster bearbeitete Fassung. */
    public static void saveCustom(String format, String task, String text) throws IOException {
        File f = customFile(format, task);
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), text, StandardCharsets.UTF_8);
    }

    public static boolean resetCustom(String format) {
        return resetCustom(format, AskSettings.TASK_QA);
    }

    /** Eigene Fassung löschen -> wieder installierte bzw. Standardfassung. */
    public static boolean resetCustom(String format, String task) {
        File f = customFile(format, task);
        return !f.exists() || f.delete();
    }

    /** Fertiger System-Prompt für SysML v1 (für ältere Aufrufer). */
    public static String buildSystemPrompt(File baseDir, boolean requireIds) {
        return buildSystemPrompt(baseDir, requireIds, ModelExport.FORMAT_V1);
    }

    /** Fertiger System-Prompt, genau so, wie er an die KI geht. */
    public static String buildSystemPrompt(File baseDir, boolean requireIds, String format) {
        return fill(loadTemplate(baseDir, format).text, requireIds, format);
    }

    /** Fertiger System-Prompt für die Einstellungen einer Anfrage (Format und Aufgabe). */
    public static String buildSystemPrompt(File baseDir, AskSettings s) {
        return fill(loadTemplate(baseDir, s.format, s.task).text, s.requireIds && !s.isImpact(), s.format);
    }

    /** Platzhalter ersetzen. */
    public static String fill(String template, boolean requireIds, String format) {
        // Ältere Fassungen enthalten noch {answerStyle}: samt Zeile entfernen
        String result = template.replace("\r\n", "\n")
                .replaceAll("(?m)^[ \\t]*\\{answerStyle\\}[ \\t]*\\n?", "")
                .replace("{answerStyle}", "");
        String ids = !requireIds ? "" : ModelExport.FORMAT_V2_NATIVE.equals(format) ? ID_INSTRUCTION_V2_NATIVE
                : ModelExport.FORMAT_V2.equals(format) ? ID_INSTRUCTION_V2 : ID_INSTRUCTION;
        if (result.contains("{idInstruction}")) {
            result = result.replace("{idInstruction}", ids);
        } else if (requireIds) {
            result = result.stripTrailing() + "\n" + ids;
        }
        return result.stripTrailing();
    }

    /**
     * Nachricht mit den Modelldaten. Steht immer als ERSTE Nachricht im Chat –
     * entweder direkt in der Anfrage (inline) oder im Gemini-Cache (einmal hochgeladen).
     */
    public static String buildModelMessage(String modelContent, String format) {
        String head = ModelExport.FORMAT_V2_NATIVE.equals(format) ? "# Model data (SysML v2 textual notation, exported from CATIA)\n"
                : ModelExport.FORMAT_V2.equals(format) ? "# Model data (SysML v2 textual notation)\n" : "# Model data (JSON export)\n";
        return head + (modelContent != null ? modelContent : "No model data available.");
    }

    public static String buildModelMessage(String modelJson) {
        return buildModelMessage(modelJson, ModelExport.FORMAT_V1);
    }

    /**
     * Nachricht mit der Frage. Das ausgewählte Element wird nur bei der ersten Frage eines Chats genannt –
     * und nur, wenn "Mention selected element" an ist (focusInfo != null).
     */
    public static String buildQuestionMessage(String focusInfo, String question, boolean firstInChat) {
        return buildQuestionMessage(focusInfo, question, firstInChat, null);
    }

    /**
     * Wie oben; bei einer Impact-Analyse (scenario != null) steht zuerst das Änderungsszenario (SYS-REQ_US_08_03),
     * danach der Prompt. Das ausgewählte Element ("Mention selected element") gibt es nur bei freien Fragen.
     */
    public static String buildQuestionMessage(String focusInfo, String question, boolean firstInChat, ChangeScenario scenario) {
        StringBuilder sb = new StringBuilder();
        if (scenario != null) {
            sb.append(scenario.toMessage()).append("\n\n# Prompt\n").append(question);
            return sb.toString();
        }
        if (firstInChat && focusInfo != null && !focusInfo.isBlank()) {
            sb.append("# Currently selected element\n").append(focusInfo).append("\n\n");
        }
        sb.append("# Question\n").append(question);
        return sb.toString();
    }

    private static String read(File f) {
        if (f == null || !f.isFile()) return null;
        try {
            return Files.readString(f.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private static String normalize(String s) {
        return s.replace("﻿", "").replace("\r\n", "\n").trim();
    }
}
