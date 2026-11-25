package de.hm.sysmlaiqa.api;

import java.io.File;

/**
 * Führt EINE Anfrage aus und macht daraus einen vollständigen Datensatz:
 * Antwort + ID-Check + Prüfsummen + Archivierung + Log-Eintrag.
 * Wird vom Chat und vom Testlauf gleichermaßen genutzt, damit beide identisch protokolliert werden.
 */
public final class Evaluation {

    private Evaluation() { }

    /**
     * @param repetition aktuelle Wiederholung (1-basiert); ab der 2. Wiederholung wird immer ein neuer Chat
     *                   begonnen, damit die Wiederholungen unabhängig voneinander sind.
     * @param runFile    Datei des Testlaufs oder null (Chat)
     */
    public static EvaluationRecord run(ExplanationService service, AskSettings settings, ModelExport export,
                                       String question, String focusInfo, TestSuite.TestCase testCase,
                                       String runId, int repetition, File runFile) {
        AskSettings s = settings.copy();
        if (repetition > 1 || settings.repetitions > 1) s.freshChat = true;
        s.format = export.format;   // System-Prompt und Modelldaten passen immer zum Format des Exports
        s.modelTokens = export.exactTokens >= 0 && settings.model.equals(export.exactTokensModel)
                ? export.exactTokens : export.approxTokens();

        if (!s.isImpact()) s.scenario = null;
        if (s.isImpact()) s.requireIds = false;   // Kennungen stehen ohnehin im JSON
        PromptLoader.Template tpl = PromptLoader.loadTemplate(GeminiExplanationService.getBaseDirectory(), s.format, s.task);
        String systemPrompt = PromptLoader.fill(tpl.text, s.requireIds, s.format);

        EvaluationRecord r = new EvaluationRecord();
        r.runId = runId;
        r.repetition = repetition;
        r.question = question;
        r.focusElement = focusInfo;
        r.settings = s;
        r.export = export;
        r.systemPromptSha = Hashing.sha256Short(systemPrompt);
        r.systemPromptSource = tpl.source;
        r.systemPrompt = systemPrompt;
        if (testCase != null) {
            r.testId = testCase.id;
            r.category = testCase.category;
            r.expectedAnswer = testCase.expectedAnswer;
        }

        r.answer = service.ask(question, export.content, s.isImpact() ? null : focusInfo, s);
        if (r.answer.success && s.isImpact()) {
            // SYS-REQ_US_15_03: Antwort gegen das JSON-Schema prüfen; die Rohantwort bleibt im Protokoll
            r.impact = ImpactResult.check(r.answer.text, export.knownIds);
            if (r.impact.isValid()) r.idCheck = new IdChecker.Result(new java.util.ArrayList<>(r.impact.affectedIds),
                    new java.util.ArrayList<>(r.impact.unknownIds));
        } else if (r.answer.success) {
            r.idCheck = IdChecker.check(r.answer.text, export.knownIds);
        }

        EvaluationLog.archive(r.systemPromptSha, systemPrompt, export);
        String jsonWarning = EvaluationLog.writeJson(r);   // zuerst: die CSV verweist auf die JSON-Datei
        String csvWarning = EvaluationLog.append(r, runFile);
        r.logWarning = jsonWarning == null ? csvWarning : csvWarning == null ? jsonWarning : jsonWarning + " " + csvWarning;
        return r;
    }
}
