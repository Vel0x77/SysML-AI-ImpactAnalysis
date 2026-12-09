# Gap-Analyse: Anforderungen ↔ Plugin

Stand: **Version 3.6.0-impact** (24.11.2026), Anforderungen aus [`REQUIREMENTS.md`](REQUIREMENTS.md) (Modell vom 18.11.2026: 63 Anforderungen, 62 `DeriveReqt`, 34 Akzeptanzkriterien).

**Status:** **erfüllt** (mit Nachweis im Code oder in einer Datei) · **teilweise** · **offen** · **nur in CATIA prüfbar** (umgesetzt, aber das Akzeptanzkriterium lässt sich nur in CATIA prüfen; der manuelle Prüfschritt steht in der Spalte „Anmerkungen“).

Die 34 `SYS-REQ_*` sind gegen ihr Akzeptanzkriterium bewertet. Vision, Ziele und User Stories bekommen ihren Status aus den abgeleiteten SYS-REQs; `US_17` und die `RB_SyS_*` sind direkt bewertet.

**Getestet außerhalb von CATIA** (24.11.2026, gegen die echten CATIA-Bibliotheken kompiliert): Prüfung der JSON-Antwort, Namensregel für SysML v2, JSON-Protokoll sowie Gemini und Ollama gegen einen nachgebildeten Server (Parameter im Request, Timeout, Abbruch, fehlendes Modell, keine Verbindung, HTTP 429, kein API-Schlüssel in den Protokollen). **In CATIA ist noch nichts geprüft.**

Klassen ohne Paket stehen in `src/de/hm/sysmlaiqa/` (`api/`, `ui/`, `core/`).

## System-Anforderungen

| Anforderung | Status | Nachweis | Anmerkungen / manueller Prüfschritt |
| --- | --- | --- | --- |
| SYS-REQ_US_01_01 | nur in CATIA prüfbar | `data_extraction/sysml_flat_export.vm`, `DataExtractionService.exportModel` (Context *Whole model*) | Testmodell mit bekannter Anzahl N exportieren, Statuszeile *N elements* bzw. `export_elements` im Log mit N vergleichen. SysML/UML-, ISO-80000- und QUDV-Bibliotheken werden bewusst weggelassen (nicht „vom Nutzer modelliert“). Seit Export v8.0 (`ExportHelper`) stehen Anforderungstexte, Tagged Values (z. B. `Id`, `verifyMethod`) und alle Kommentare (Dokumentation, Akzeptanzkriterien) im Export; Extended Requirements werden mit exportiert. Interface Blocks, Interfaces, Signale, Receptions, Enumerationen, Data Types, Operationen, Parameter, Constraints und Events stehen seit 3.6.0 in der Typ-Whitelist; Kommentare stehen nicht als eigene Elemente, sondern in `documentation` des kommentierten Elements. |
| SYS-REQ_US_02_01 | nur in CATIA prüfbar | Format *SysML v1 (JSON export)*, `ModelExport.fromFile`; Format dokumentiert in `docs/EXPORTFORMATE.md` §3 | v1-Testmodell exportieren, *Show request… → Save all…*, Datei gegen EXPORTFORMATE §3 prüfen (zusätzlich: Datei ist gültiges JSON; bis Export v7.4 war sie es nicht). |
| SYS-REQ_US_02_02 | nur in CATIA prüfbar | Format *SysML v2 model (CATIA export)*: direkt aus dem Projekt `SysmlV2Extractor.export` (CATIAs Textgenerator, ganzes Modell byteweise gleich *File → Export To*; Ausschnitte über die Textbereiche der Elemente, Besitzer als Rahmen) → `ModelExport.fromSysmlText`; oder Dateien `ModelExport.fromSysmlFiles` (unverändert, bei mehreren Dateien nur Kommentarzeilen `// ===== File: … =====` dazwischen) | Gespeicherten v2-Text (`2_model_data.sysml`) für alle drei *Context*-Umfänge mit einem SysML-v2-Parser (z. B. SysML v2 Pilot Implementation) einlesen. Ausschnitte: bisher nur Klammerbilanz geprüft (Field Spray Robot, *Maximum Robot Mass*, Tiefe 2/1: 45/45). Textgenerator ist keine dokumentierte CATIA-API. |
| SYS-REQ_US_03_01 | nur in CATIA prüfbar | `ExplanationDialog.exportStatusText` (*N elements / declarations*), Log `export_elements`, JSON `model_export.element_count` | Testmodell exportieren, angezeigten Wert mit der bekannten Anzahl vergleichen. |
| SYS-REQ_US_03_02 | nur in CATIA prüfbar | Gemini: `GeminiExplanationService.countTokens` (Zähler des Anbieters, `countTokens`). Ollama: `OllamaExplanationService.countTokens` (`prompt_eval_count` eines Durchlaufs ohne Antwort) | Gemini: Abweichung 0 per Konstruktion. Ollama: Wert mit `prompt_eval_count` einer echten Anfrage vergleichen. **Risiko:** Hat Ollama Teile im Zwischenspeicher, ist die Zählung unvollständig – dann zeigt das Plugin nur die Schätzung (*~*), die Grenze 1 %* ist damit nicht einhaltbar. |
| SYS-REQ_US_04_01 | nur in CATIA prüfbar | `RequestDialog` (Tab *2 Model data*) | Demonstration: *Show request…* öffnen, Export vollständig durchscrollen. |
| SYS-REQ_US_04_02 | erfüllt | `RequestDialog.saveAll` schreibt `export.content` nach `2_model_data.json/.sysml`; gesendet wird derselbe `export.content` (`PromptLoader.buildModelMessage`); `EvaluationLog.archive` legt ihn als `archive/exports/<export_sha>` ab; JSON-Protokoll `model_export.content` | SHA-256 der gespeicherten Datei beginnt mit `export_sha` im Log (das Log speichert eine gekürzte Prüfsumme). |
| SYS-REQ_US_05_01 | nur in CATIA prüfbar | `sysml_flat_export.vm` (Feld `id` = CATIA-Element-ID je Element) | Export prüfen: jedes Element hat `id`, keine doppelten IDs (z. B. `jq '[.[].id] | length == (unique | length)'`). |
| SYS-REQ_US_05_02 | nur in CATIA prüfbar | `SysmlV2Reader.unnamedName`: unbenannte Elemente heißen `<Besitzer>::<Schlüsselwort>_<n>`; dieselbe Regel steht im Standard-Prompt (`PromptLoader.DEFAULT_IMPACT_V2_NATIVE`), dokumentiert in `docs/EXPORTFORMATE.md` §8 | Namensregel mit dem Nutzer abgestimmt (Klärungsfrage 24.11.2026: „einfach und verständlich“, keine Vorgabe). Offline getestet. In CATIA: v2-Modell mit unbenannten Elementen einlesen, ID-Check der Antwort prüfen. |
| SYS-REQ_US_06_01 | nur in CATIA prüfbar | *Provider* (Gemini/OpenRouter/Ollama) und *AI model* im Hauptfenster; `OpenRouterExplanationService` | Dasselbe Szenario mit Gemini (z. B. `gemini-3.8-flash`) und mit OpenRouter *NVIDIA Nemotron 3 Ultra (free)* senden, beide antworten. |
| SYS-REQ_US_06_02 | teilweise | `GeminiExplanationService`, `OllamaExplanationService` (`/api/chat`); zusätzlich `OpenRouterExplanationService` | Ollama ist angebunden, aber die Betreuer stellen kein Ollama-Modell bereit – ein erfolgreicher Lauf mit Ollama ist nicht möglich. Betreuer und Team haben stattdessen OpenRouter (NVIDIA Nemotron 3 Ultra, free) festgelegt. **Widerspruch:** Die Anforderung nennt ausdrücklich Ollama – im Modell anpassen (z. B. „ein zweites LLM, lokal oder kostenloser Cloud-Anbieter“). |
| SYS-REQ_US_07_01 | nur in CATIA prüfbar | `ExplanationService.temperatureRange`, `ExplanationDialog.updateCapabilities` (Grenzen des Spinners), `installTemperatureCheck` (Meldung bei Werten außerhalb) | 0 und 2 eintippen → angenommen; 2.5 und -1 → Meldung *Temperature … rejected*, Wert springt zurück. Bereich für Ollama ebenfalls 0–2 (Ollama nennt keine feste Grenze). |
| SYS-REQ_US_07_02 | nur in CATIA prüfbar | `supportsThinking` (Gemini: ab 2.5; Ollama: Fähigkeit `thinking` aus `/api/show`), `ExplanationDialog.updateCapabilities` sperrt *Thinking* | Ollama: `qwen3` → Feld aktiv, `llama3.1` → gesperrt. Gemini 3.x → aktiv. |
| SYS-REQ_US_07_03 | erfüllt | Gemini `buildRequestBody`, Ollama `ask` (`options.temperature/num_predict/num_ctx`, `think`); Temperatur wird nicht mehr auf 0,1 gerundet (`ExplanationDialog.currentSettings`) | Gegen nachgebildeten Server geprüft: Request enthielt exakt die eingestellten Werte. |
| SYS-REQ_US_08_01 | nur in CATIA prüfbar | *Change scenario → Use CATIA selection* (`ExplanationDialog.useSelectionForScenario`; v1 `scenarioIdFor`, v2 `SysmlV2Extractor.treeSelection` + `v2Id`) | Element im Containment Tree wählen, Knopf klicken: ID (v1) bzw. qualifizierter Name (v2) steht im Feld, grün *found in the exported model*. v2: der qualifizierte Name kommt jetzt vom SysML-v2-Element selbst (bisher wurde im v2-Projekt kein Element erkannt); in CATIA noch zu prüfen. |
| SYS-REQ_US_08_02 | nur in CATIA prüfbar | `ChangeScenario.CHANGE_TYPES` (Requirement text changed, Element deleted, Attribute value changed), Feld *New value (optional)* | Alle drei Arten wählen, je einmal mit und ohne neuen Wert senden. |
| SYS-REQ_US_08_03 | nur in CATIA prüfbar | `ChangeScenario.toMessage` → `PromptLoader.buildQuestionMessage`; *Show request…* Tab *Question*; JSON-Protokoll `change_scenario` und `user_message`, CSV `change_*` | Protokoll offline geprüft. In CATIA: *Show request…* zeigt `# Change scenario`. |
| SYS-REQ_US_09_01 | nur in CATIA prüfbar | Feld *System prompt* im Hauptfenster (`createSystemPromptPanel`, `commitSystemPrompt`), Feld *Prompt* unten | Beide Felder ändern, senden, im JSON-Protokoll `system_prompt.text` und `prompt` prüfen. Der frühere Dialog *System prompt…* ist entfallen. |
| SYS-REQ_US_09_02 | erfüllt | `PromptLoader.DEFAULT_IMPACT_V1`, `DEFAULT_IMPACT_V2_NATIVE`, `DEFAULT_IMPACT_PROMPT`; Dateien `resources/System_Prompt_Impact*.md`; dokumentiert in `docs/EXPORTFORMATE.md` §1, §8 | – |
| SYS-REQ_US_10_01 | erfüllt | Gemini `buildRequestBody`/`ensureCache`: `"tools":[{"google_search":{}}]` nur bei *Grounding*; Log `grounding` | – |
| SYS-REQ_US_10_02 | nur in CATIA prüfbar | `OllamaExplanationService.supportsGrounding() = false`, `updateCapabilities` sperrt das Feld | *Provider: Ollama* → *Grounding* grau und aus. |
| SYS-REQ_US_11_01 | teilweise | Analyseanfragen nur über *Send* bzw. *Run test suite…* | **Klären:** Hilfsanfragen laufen nach anderen Klicks ohne *Send*: Tokenzählung nach *Export model*, Modellliste bei *Refresh*/Anbieterwechsel, Fähigkeiten des Modells bei Modellwechsel. Bei Ollama ist die Tokenzählung ein Durchlauf des Modells. Ist das mit „explizite Nutzeraktion“ vereinbar? |
| SYS-REQ_US_11_02 | nur in CATIA prüfbar | *Send* wird zu *Stop*; `sendCancellable` prüft alle 200 ms (beide Anbieter) | Offline: Abbruch nach 10 ms, Log `status = cancelled`. In CATIA: lange Anfrage, *Stop*, Meldung *■ Cancelled by user.* nach ≤ 2 s. |
| SYS-REQ_US_11_03 | nur in CATIA prüfbar | Anfragen in `SwingWorker`, Fenster nicht modal | Während eines Laufs im Containment Tree navigieren. |
| SYS-REQ_US_12_01 | erfüllt | `PromptLoader.IMPACT_SCHEMA` im Standard-System-Prompt; Schema in `docs/EXPORTFORMATE.md` §8 | Kennung = Form des Exports (v1 ID, v2 qualifizierter Name). |
| SYS-REQ_US_13_01 | erfüllt | `EvaluationRecord.toJson`, `EvaluationLog.writeJson`, aufgerufen in `Evaluation.run` für jede gesendete Anfrage | Offline geprüft für erfolgreich, ungültig, fehlgeschlagen, abgebrochen: alle Felder befüllt. Nicht gesendete Anfragen (über dem Token-Limit, ohne Szenario) erzeugen keinen Eintrag. |
| SYS-REQ_US_13_02 | erfüllt | `<Log-Ordner>/json/<run_id>.json`; Ordner unter *Settings… → Log folder* (`EvaluationLog.getBaseDir`); Felder in `evaluation/README.md` §6 | CSV/XLSX bleiben daneben (Entscheidung 24.11.2026). |
| SYS-REQ_US_13_03 | erfüllt | Gemini-Schlüssel im Header `x-goog-api-key` statt in der URL; `EvaluationLog.redact` für JSON, CSV und Archiv | Offline geprüft: Schlüssel in keiner Protokolldatei. |
| SYS-REQ_US_14_01 | nur in CATIA prüfbar | Impact-Anfrage = System-Prompt + Modelldaten + Szenario + Prompt (offline mitgeschnitten: genau diese 3 Nachrichten); *Show request…* zeigt alles | Im System-Prompt-Feld steht die Vorlage; bei *Free question* ersetzt das Plugin `{idInstruction}` (in *Show request…* sichtbar). In CATIA: *Show request… → Save all…* mit JSON-Protokoll `user_message`/`system_prompt.text` vergleichen. |
| SYS-REQ_US_15_01 | nur in CATIA prüfbar | Gemini `sendWithRateLimit`/`connectionError`, Ollama `connectionError`/`httpError`; Zeitlimit 120 s (*Settings… → Timeout*) | Offline: keine Verbindung, HTTP 404, HTTP 429, Timeout geben je eine passende Meldung. In CATIA: Netzwerk trennen, ungültiges Modell, hängende API. |
| SYS-REQ_US_15_02 | nur in CATIA prüfbar | `ExplanationDialog.tokenLimitProblem` vor jedem Senden; Limit Gemini `inputTokenLimit`, Ollama = Kontextfenster | Ollama-Kontextfenster auf 2048 setzen, großes Modell exportieren, *Send*: Meldung mit Tokenzahl und Limit, kein Request. Ist das Limit unbekannt (z. B. Gemini nicht erreichbar), wird nicht gesperrt. |
| SYS-REQ_US_15_03 | nur in CATIA prüfbar | `ImpactResult.check` (strenger JSON-Leser), `ExplanationDialog.impactHtml`, Log `status = invalid_response`, `response.text` | Offline: Freitextantwort → *invalid_response*, Rohantwort im Protokoll. JSON in ```json oder Text eingebettet gilt als `valid_extracted`. |
| SYS-REQ_US_16_01 | nur in CATIA prüfbar | Java Preferences: Anbieter, Modell je Anbieter, Parameter, Grounding, Aufgabe, Ollama-Adresse/Kontextfenster, Zeitlimit, Log-Ordner, API-Schlüssel | CATIA neu starten, alle Werte prüfen. |
| SYS-REQ_US_16_02 | nur in CATIA prüfbar | `SettingsDialog` (`JPasswordField`, *Show* nur auf Klick) | *Settings…* öffnen: Schlüssel als Punkte. |

## Stakeholder-Anforderungen

| Anforderung | Status | Nachweis | Anmerkungen |
| --- | --- | --- | --- |
| US_01 | nur in CATIA prüfbar | SYS-REQ_US_01_01 | – |
| US_02 | nur in CATIA prüfbar | SYS-REQ_US_02_01, _02_02 | – |
| US_03 | nur in CATIA prüfbar | SYS-REQ_US_03_01, _03_02 | Risiko bei der Ollama-Tokenzählung, siehe _03_02. |
| US_04 | nur in CATIA prüfbar | SYS-REQ_US_04_01, _04_02 | – |
| US_05 | nur in CATIA prüfbar | SYS-REQ_US_05_01, _05_02 | – |
| US_06 | nur in CATIA prüfbar | SYS-REQ_US_06_01, _06_02 | – |
| US_07 | nur in CATIA prüfbar | SYS-REQ_US_07_01 … _07_03 | – |
| US_08 | nur in CATIA prüfbar | SYS-REQ_US_08_01 … _08_03 | Im Testlauf gilt das Szenario des Fensters für alle Testfälle; Szenarien aus der CSV fehlen noch. |
| US_09 | nur in CATIA prüfbar | SYS-REQ_US_09_01, _09_02 | – |
| US_10 | nur in CATIA prüfbar | SYS-REQ_US_10_01, _10_02 | – |
| US_11 | teilweise | SYS-REQ_US_11_01 … _11_03 | Klärung zu _11_01 offen. |
| US_12 | erfüllt | SYS-REQ_US_12_01 | – |
| US_13 | erfüllt | SYS-REQ_US_13_01 … _13_03 | – |
| US_14 | nur in CATIA prüfbar | SYS-REQ_US_14_01 | – |
| US_15 | nur in CATIA prüfbar | SYS-REQ_US_15_01 … _15_03 | – |
| US_16 | nur in CATIA prüfbar | SYS-REQ_US_16_01, _16_02 | – |
| US_17 | erfüllt | `INSTALL.md` (inkl. Ollama), `docs/EXPORTFORMATE.md` (Formate, Antwortschema, Kennungen), `evaluation/README.md` (CSV-Spalten, JSON-Protokoll), `HANDBUCH.md`, Quellcode kommentiert | Inspection. Bilder im Handbuch zeigen noch das Fenster von 3.5.2. |
| RB_SyS_01 | teilweise | Menü *Ask AI*, Kontextmenüs in Baum/Diagrammen/Tabellen, Selektion über Containment Tree (`ShowExplanationAction.currentSelection`) | **Widerspruch:** Das Fenster ist ein eigenes, nicht andockbares Fenster (`JFrame`), kein andockbares CATIA-Fenster. Läuft in CATIA Magic 2026x (bisherige Versionen). |
| RB_SyS_02 | erfüllt | Alle Texte in `ui/*` und Meldungen der Dienste englisch | Excel-Spaltenbeschreibungen (`ExcelExport`) sind deutsch – das ist eine Ausgabedatei, keine Oberfläche. |
| RB_SyS_03 | erfüllt | v1-Prompts: element, id, relations; v2-Prompt: definitions/usages, qualified name, specialization, typing … (`PromptLoader`) | Oberfläche nutzt neutrale Begriffe (*element*, *identifier*), die in beiden Versionen gelten; v2-Status zählt *declarations*. |
| RB_SyS_04 | erfüllt | Gemini (kostenlose API-Stufe), OpenRouter (Modelle `:free`) und Ollama (lokal, ohne Schlüssel) | Kostenlose OpenRouter-Modelle: ca. 50 Anfragen pro Tag ohne Credits. |
| RB_SyS_05 | erfüllt | Fork von „Schrödingers Block“, Weiterentwicklung im selben Code | – |
| RB_SyS_06 | erfüllt | Plugin liefert JSON und Kennungen; Spalten `rating`/`rating_notes` bleiben leer | Der ID-Check meldet nur Kennungen, die es im Modell nicht gibt – das ist eine Formatprüfung, kein Abgleich mit der Ground Truth. |
| RB_SyS_07 | teilweise | Grounding standardmäßig aus, nur Gemini; Tooltip nennt die Grenze | Das Plugin zählt Grounding-Anfragen nicht und warnt nicht vor der Grenze von 5.000 pro Monat (Auswertung über `grounding` im Log möglich). |

## Vision und Ziele

| Anforderung | Status | Nachweis | Anmerkungen |
| --- | --- | --- | --- |
| Ziel_1 | teilweise | US_01, US_06 … US_11, RB_SyS_07 | Offen: Klärung SYS-REQ_US_11_01, Zählung Grounding (RB_SyS_07); Rest nur in CATIA prüfbar. |
| Ziel_2 | nur in CATIA prüfbar | US_03, US_04, US_13, US_14 | – |
| Ziel_3 | nur in CATIA prüfbar | US_02, US_05, US_12, RB_SyS_03, RB_SyS_06 | – |
| Ziel_4 | teilweise | US_15, US_16, US_17, RB_SyS_01, _02, _04, _05 | Fenster nicht andockbar (RB_SyS_01). |
| Vision | teilweise | Ziel_1 … Ziel_4 | Funktional umgesetzt; Abnahme in CATIA steht aus. |

## Widersprüche zwischen Plugin und Anforderungen

- **RB_SyS_01:** Fenster ist nicht andockbar (eigenes `JFrame`).
- **SYS-REQ_US_11_01:** Hilfsanfragen (Tokenzählung, Modellliste, Modellfähigkeiten) ohne *Send*-Klick – siehe oben.
- **Protokollformat (aufgelöst):** Bisher nur CSV/XLSX; jetzt zusätzlich JSON je Anfrage (SYS-REQ_US_13_02), CSV/XLSX bleiben.
- **Anbieter (aufgelöst):** Bisher nur Gemini; jetzt auch Ollama (SYS-REQ_US_06_02).
- **SYS-REQ_US_06_02 – Ollama vs. OpenRouter:** Mangels Ollama-Modell nutzt das Team OpenRouter (NVIDIA Nemotron 3 Ultra, free) als zweites LLM. Die Anforderung verlangt ein lokal betriebenes LLM über Ollama; OpenRouter ist ein Cloud-Anbieter. Anforderung im Modell anpassen oder die Abweichung mit den Betreuern festhalten.
- **Zeitlimit (aufgelöst):** Bisher 180 s, jetzt 120 s* (SYS-REQ_US_15_01), unter *Settings…* änderbar.

## Offene Punkte (`*`-Werte)

Übernommen wie im Modell (Entscheidung 24.11.2026): Tokenabweichung ≤ 1 %* (SYS-REQ_US_03_02), Abbruch ≤ 2 s* (SYS-REQ_US_11_02), Timeout 120 s* (SYS-REQ_US_15_01).
