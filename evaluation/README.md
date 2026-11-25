# Evaluation mit dem Plugin

## 1. Testfälle anlegen
Vorlage: `testcases_template.csv` (in Excel öffnen, Trennzeichen `;`). Die Beispiel-Fragen beziehen sich auf ein ausgedachtes Roboter-Modell – bitte durch Fragen zu **eurem** Testmodell ersetzen.

| Spalte | Pflicht | Inhalt |
|---|---|---|
| `test_id` | nein | z. B. `A-01` (fehlt sie, wird `T01`, `T02` … vergeben) |
| `category` | nein | `A` Retrieval, `B` Structure, `C` Semantics, `D` Uncertainty |
| `question` | **ja** | die Frage, genau so wie sie an die KI geht |
| `expected_answer` | empfohlen | Referenzantwort (Ground Truth) |
| `notes` | nein | z. B. warum die Frage gestellt wird |

Deutsche Spaltennamen (`id`, `kategorie`, `frage`, `erwartete_antwort`) gehen auch. Zeilen mit `#` am Anfang der ID werden übersprungen.

## 2. Testlauf starten
„Ask AI…“ → Einstellungen wählen → **Export model** → **Run test suite…** → CSV auswählen.
Im Dialog: mehrere Modelle mit Komma trennen (z. B. `gemini-3.8-flash, gemini-3.5-flash-lite`).
- Jede Frage läuft in einem **neuen Chat**, ohne Fallback-Modell.
- **Repetitions** > 1: jede Frage wird mehrfach gestellt → Konsistenz messbar (Spalte `answer_sha`: gleiche Prüfsumme = wortgleiche Antwort).
- **Modell nur einmal hochladen** („Upload model once“, Standard): Das Modell geht pro KI-Modell einmal als Gemini-Cache hoch (60 min gültig), danach nur noch die Fragen. Nicht jedes Modell erlaubt das im Free Tier (laut Google z. B. die Flash-Lite-Modelle nicht) – dann wird automatisch inline gesendet; Spalte `model_transfer` zeigt, was passiert ist.
- **Pause:** Standard 0. Meldet Google ein Rate-Limit pro Minute (HTTP 429), wartet das Plugin genau die von Google genannte Zeit und versucht es erneut (Spalte `rate_limit_wait_s`). Bei einem **Tageslimit** werden die restlichen Fragen für dieses Modell übersprungen.
- „Stop test run“ bricht sofort ab, auch die gerade laufende Anfrage (steht mit `finish_reason = CANCELLED` im Log); bisherige Ergebnisse bleiben gespeichert.
- Der Testlauf nutzt Format (SysML v1 oder SysML-v2-Modell aus CATIA), Umfang und System-Prompt, wie sie gerade im Fenster eingestellt sind.

## 3. Ergebnisse
Ordner `Dokumente/SysML-AI-QA/` oder der unter *Settings… → Log folder* gewählte Ordner (Button „Open results“):

| Datei | Inhalt |
|---|---|
| `json/<run_id>.json` | **vollständiges Protokoll jeder Anfrage** als JSON, auch fehlgeschlagene und abgebrochene (siehe [§6](#6-json-protokoll)) |
| `runs/run_<datum-zeit>.xlsx` | ein Testlauf, formatiert für Excel – **diese Datei bewerten** |
| `answers_log.xlsx` | alles, auch Chat-Fragen (`run_id = chat`), formatiert – wird nach jeder Antwort neu erzeugt |
| `runs/run_<datum-zeit>.csv`, `answers_log.csv` | dieselben Daten als Rohdaten (Quelle für die .xlsx, für Auswertungen mit Python/R) |
| `archive/prompts/<sha>.md` | System-Prompt im Wortlaut, Dateiname = `system_prompt_sha` |
| `archive/exports/<sha>.json` / `.sysml` | Modell-Export genau wie gesendet (SysML v1 JSON bzw. SysML v2 Text), Dateiname = `export_sha` |

Wichtige Spalten: `model_used`, `model_version` (**tatsächlich antwortendes Modell** – Google leitet Aliase um, z. B. `gemini-3.5-flash` → `gemini-3.6-flash`; für den Modellvergleich diese Spalte nehmen), `model_transfer` (`inline` / `cache` / `cache_new`), `cached_tokens`, `temperature`, `system_prompt_sha`, `export_sha`, `export_elements`, `export_relations`, `prompt_tokens`, `answer_tokens`, `finish_reason` (`MAX_TOKENS` = abgeschnitten), `duration_s`, `thinking_level` / `thinking_used` / `thoughts_tokens` (Denktiefe: eingestellt / tatsächlich / verbrauchte Denk-Tokens).

Neu ab 3.3 bzw. 3.3.1 (Lastenheft FR11):

| Spalte | Inhalt |
|---|---|
| `system_prompt_source` | `default` = Standardfassung, `custom` = im Fenster geändert, `installed` = Datei im Plugin-Ordner |
| `export_format` | `sysml_v1_json` (SysML v1), `sysml_v2_text` (v1-Modell als SysML-v2-Text, früheres Format bis 3.5.1) oder `sysml_v2_native` (SysML-v2-Modell aus CATIA) |
| `scope` | `FULL_MODEL`, `SELECTION` (gewählte Pakete/Elemente), `FOCUS_NEIGHBOURHOOD` oder `SYSML_V2_FILES` (SysML-v2-Dateien aus CATIA) |
| `export_scope_detail` | gewählte Pakete/Elemente mit ID bzw. Element und Tiefe |
| `export_tokens_est` / `export_tokens_exact` | Tokens der Modelldaten: geschätzt (Zeichen / 4) / exakt laut Google mit Modellname |
| `previous_turns` | Frage/Antwort-Paare davor im selben Chat (0 = neuer Chat) |
| `user_message` | exakte Frage-Nachricht an die KI, inkl. ausgewähltem Element |
| `focus_element` | ausgewähltes Element, wie es der KI genannt wurde; leer, wenn *Mention selected element* aus war |
| `allow_fallback`, `upload_once`, `mention_focus` | Schalter *Fallback model*, *Upload model once*, *Mention selected element* |
| `repetitions_set`, `pause_s` | eingestellte Wiederholungen, Extra-Pause im Testlauf |
| `relation_depth`, `neighbour_depth` | *Depth* bei *Selected element + surroundings* (sonst leer) |
| `tool_tokens` | Tokens der Google-Suche (nur bei Grounding) |
| `total_tokens` | insgesamt verbrauchte Tokens der Anfrage laut Google (Eingabe inkl. Cache + Antwort + Denken + Suche) |

Neu ab 3.6 (Impact-Analyse):

| Spalte | Inhalt |
|---|---|
| `run_uid` | eindeutige Lauf-ID der Anfrage = Dateiname des JSON-Protokolls (`json_log`) |
| `run_status` | `success`, `failed`, `cancelled` oder `invalid_response` (Antwort ohne gültiges JSON nach Schema) |
| `provider` | `gemini` oder `ollama` |
| `task` | `impact` (Impact-Analyse) oder `qa` (freie Frage) |
| `change_element`, `change_type`, `change_new_value` | Änderungsszenario |
| `json_status` | `valid`, `valid_extracted` oder `invalid` (siehe [`EXPORTFORMATE.md` §8](../docs/EXPORTFORMATE.md#8-impact-analyse-szenario-kennungen-antwortschema)) |
| `affected_count`, `affected_ids` | betroffene Elemente laut Antwort |
| `json_log` | Dateiname des JSON-Protokolls |

Bei der Impact-Analyse zählen `ids_cited`/`ids_unknown`/`unknown_ids` die Kennungen aus `affected_elements`.

Die `.xlsx` hat zusätzlich das Blatt **Tokens** mit Summen je antwortendem Modell (`model_version`) und insgesamt. Unbekannte Tokenzahlen (z. B. bei Fehlern) sind leer statt `-1`, damit Summen stimmen.

Alle Spalten mit Erklärung stehen im Blatt **Columns** jeder `.xlsx`. Formate und Aufbau einer Anfrage: [`docs/EXPORTFORMATE.md`](../docs/EXPORTFORMATE.md).

**Bewertung:** Die Spalten `rating` und `rating_notes` sind leer – dort tragt ihr eure Bewertung ein. Das Schema legt ihr selbst fest (z. B. `correct / partial / wrong / hallucinated / correctly_refused`). Es sollte vor dem ersten Lauf feststehen und von zwei Personen unabhängig angewendet werden.

### Bearbeiten und Löschen
Alles sind normale Dateien – ihr dürft sie bearbeiten und löschen:
- **Testfälle** (eure CSV): beliebig ändern, Zeilen löschen/hinzufügen. Das Plugin liest sie bei jedem Start eines Testlaufs neu.
- **Ergebnisdateien**: Das Plugin hängt nur Zeilen an und liest sie nie zurück. Zeilen oder ganze Dateien löschen ist kein Problem.
- **Empfehlung zum Bewerten:** in `runs/run_….xlsx` bewerten (Spalte `rating` hat eine Auswahlliste). Diese Datei wird nach dem Testlauf nicht mehr verändert. Die CSV bleibt als unveränderte Rohdaten erhalten. `answers_log.xlsx` wird bei jeder Antwort neu erzeugt – dort nicht bewerten.
- Ist eine Ergebnisdatei gerade in Excel geöffnet, kann das Plugin nicht hineinschreiben (Windows sperrt sie). Dann landet die Zeile in `…_while-open.csv` und im Chat erscheint ein Hinweis.
- Die Kopfzeile nicht umbenennen – sonst legt das Plugin eine neue Datei an und benennt die alte in `…_old_….csv` um.
- `archive/` nur löschen, wenn ihr die Prüfsummen nicht mehr nachschlagen müsst.

## 4. ID-Check (Halluzinationen)
„Cite element IDs“ ergänzt den System-Prompt: Die KI soll zu jedem genannten Element `[id:...]` angeben. Das Plugin prüft, ob es diese IDs im Export gibt:
- `ids_cited`, `ids_found`, `ids_unknown`, `unknown_ids`
- Unbekannte IDs = **sicher erfundene** Elemente bzw. Referenzen.

Grenzen:
- Eine **echte** ID mit **falscher Aussage** dazu fällt nicht auf → weiterhin manuell bewerten.
- Nennt die KI ein Element ohne ID, wird es nicht geprüft (`ids_cited` vergleichen).
- Der Schalter **verändert den Prompt** (andere `system_prompt_sha`). Innerhalb eines Experiments konstant lassen. Ob die ID-Pflicht die Antwortqualität verändert, wäre eine eigene Versuchsfrage.

## 5. Reproduzierbarkeit
Zwei Antworten sind nur dann direkt vergleichbar, wenn `system_prompt_sha`, `export_sha` (enthält Format und Umfang), `model_version`, `thinking_used`, `temperature`, `max_tokens`, `grounding`, `require_ids`, `previous_turns` und `focus_element` gleich sind. `model_transfer` (Cache oder inline) ändert den Gesprächsaufbau nicht – sollte sich trotzdem ein Unterschied zeigen, ist das eine Beobachtung wert. Variiert pro Experiment genau **eine** Größe, z. B. nur `model_used` oder nur das Testmodell.

## 6. JSON-Protokoll

Für jede gesendete Anfrage schreibt das Plugin `json/<run_id>.json` (UTF-8, mit jedem Standard-JSON-Parser lesbar). Auch fehlgeschlagene und abgebrochene Anfragen werden protokolliert; nicht gesendete (z. B. Export über dem Token-Limit) nicht. API-Schlüssel stehen nie in den Dateien.

| Feld | Inhalt |
| --- | --- |
| `run_id` | eindeutige Lauf-ID, z. B. `20261124-153012-123-a3f9` (= Dateiname, CSV-Spalte `run_uid`) |
| `timestamp` | ISO 8601 mit Zeitzone, z. B. `2026-11-24T15:30:12.123+01:00` |
| `plugin_version` | Version des Plugins |
| `status` | `success`, `failed`, `cancelled`, `invalid_response` |
| `error` | Fehlermeldung bzw. Grund für `invalid_response`, sonst leer |
| `test_run_id`, `test_id`, `category`, `repetition` | Testlauf (`chat` bei Einzelanfragen), Testfall, Wiederholung |
| `task` | `impact` oder `qa` |
| `llm` | `provider`, `model_requested`, `model_used`, `model_version` |
| `parameters` | `temperature`, `max_output_tokens`, `thinking_level`, `thinking_used`, `num_ctx` (nur Ollama), `timeout_s`, `fresh_chat`, `allow_fallback`, `upload_once`, `require_ids`, `repetitions` |
| `grounding` | Grounding an/aus |
| `system_prompt` | `sha`, `source` (`default`/`installed`/`custom`) und `text` – der System-Prompt im Wortlaut, wie gesendet |
| `prompt` | Prompt bzw. Frage aus dem Eingabefeld |
| `change_scenario` | `element_id`, `element_name`, `element_type`, `change_type`, `new_value` (`null` = nicht angegeben); `null` bei freien Fragen |
| `focus_element` | bei freien Fragen mit *Mention selected element*, sonst `null` |
| `user_message` | exakte letzte Nachricht an das LLM (Szenario + Prompt bzw. Frage) |
| `previous_turns` | Frage/Antwort-Paare davor im selben Chat |
| `model_export` | `format`, `scope`, `scope_detail`, `relation_depth`, `neighbour_depth`, `sha`, `file`, `element_count`, `relation_count`, `size_kb` und `content` – **der exakte Modellexport** |
| `tokens` | `export_estimated`, `export_exact`, `export_exact_model`, `prompt`, `cached`, `answer`, `thoughts`, `tool`, `total` (`null` = unbekannt) |
| `response` | `text` (**vollständige Rohantwort**), `finish_reason`, `duration_s`, `rate_limit_wait_s`, `model_transfer`, `note` |
| `result` | Impact-Analyse: `json_status`, `error`, `changed_element`, `affected_ids`, `unknown_ids`, `parsed` (die geparste Antwort). Freie Frage mit ID-Check: `ids_cited`, `unknown_ids`. Sonst `null` |

Auswertung z. B. mit Python:

```python
import json, glob
runs = [json.load(open(f, encoding="utf-8")) for f in glob.glob("json/*.json")]
ok = [r for r in runs if r["task"] == "impact" and r["status"] == "success"]
for r in ok:
    print(r["change_scenario"]["element_id"], r["llm"]["model_used"], r["result"]["affected_ids"])
```

