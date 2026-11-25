# Anforderungen (aus dem CATIA-Modell)

> Automatisch erzeugt von `tools/extract_requirements.py` aus `AI-based-Impact-Analysis-in-MBSE.mdzip`. Nicht von Hand bearbeiten – bei Modelländerungen das Skript erneut ausführen.

- Anforderungen: 63 (29 `Requirement`, 34 `extendedRequirement`)
- Beziehungen: 62× `DeriveReqt`
- Akzeptanzkriterien: 34

## Model/00_SH_Level/001_Requirements/0001_Vision_Ziele

### Vision

- **Id:** 9
- **Typ:** Requirement
- **Text:** Das Plugin „Schrödingers Block“ ermöglicht in CATIA Magic konfigurierbare, LLM-gestützte Impact-Analysen für SysML-v1- und SysML-v2-Modelle: Es übergibt Modell, Änderungsszenario und Prompt an wählbare LLMs, liefert die betroffenen Elemente in abgleichbarer Form zurück und protokolliert jeden Lauf vollständig.
- **abgeleitet von:** –
- **abgeleitete Anforderungen:** Ziel_1, Ziel_2, Ziel_3, Ziel_4
- **Akzeptanzkriterium:** –

### Ziel_1

- **Id:** 5
- **Typ:** Requirement
- **Text:** Bereitstellung frei konfigurierbarer Impact-Analyse-Läufe (Modell, Änderungsszenario, Prompt, LLM und Parameter) in CATIA Magic.
- **abgeleitet von:** Vision
- **abgeleitete Anforderungen:** RB_SyS_07, US_01, US_06, US_07, US_08, US_09, US_10, US_11
- **Akzeptanzkriterium:** –

### Ziel_2

- **Id:** 6
- **Typ:** Requirement
- **Text:** Gewährleistung, dass jeder Analyselauf vollständig protokolliert und mit identischem Input wiederholbar ist.
- **abgeleitet von:** Vision
- **abgeleitete Anforderungen:** US_03, US_04, US_13, US_14
- **Akzeptanzkriterium:** –

### Ziel_3

- **Id:** 7
- **Typ:** Requirement
- **Text:** Ausgabe der betroffenen Elemente in einem maschinenlesbaren Format mit eindeutigen Kennungen, für SysML v1 und v2 gleichermaßen.
- **abgeleitet von:** Vision
- **abgeleitete Anforderungen:** RB_SyS_03, RB_SyS_06, US_02, US_05, US_12
- **Akzeptanzkriterium:** –

### Ziel_4

- **Id:** 8
- **Typ:** Requirement
- **Text:** Gewährleistung einer robusten, bedienbaren und weiterentwickelbaren Werkzeugbasis.
- **abgeleitet von:** Vision
- **abgeleitete Anforderungen:** RB_SyS_01, RB_SyS_02, RB_SyS_04, RB_SyS_05, US_15, US_16, US_17
- **Akzeptanzkriterium:** –

## Model/00_SH_Level/002_UserStories/0002_UserStories

### US_01

- **Id:** 10
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich das gesamte SysML-Modell an ein LLM übergeben, damit das LLM die Auswirkungen auf Basis des vollständigen Modellkontexts bestimmt.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_01_01
- **Akzeptanzkriterium:** –

### US_02

- **Id:** 11
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich gleichwertige Modelle in SysML v1 und SysML v2 analysieren lassen, damit ich die Qualität der Impact-Analyse zwischen beiden Versionen vergleichen kann.
- **abgeleitet von:** Ziel_3
- **abgeleitete Anforderungen:** SYS-REQ_US_02_01, SYS-REQ_US_02_02
- **Akzeptanzkriterium:** –

### US_03

- **Id:** 12
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich vor dem Senden die Größe des Exports sehen, damit ich den Einfluss der Modellgröße auswerten und Token-Limits vorab erkennen kann.
- **abgeleitet von:** Ziel_2
- **abgeleitete Anforderungen:** SYS-REQ_US_03_01, SYS-REQ_US_03_02
- **Akzeptanzkriterium:** –

### US_04

- **Id:** 13
- **Typ:** Requirement
- **Text:** Als Auswertende/r möchte ich den exakt übergebenen Modellinhalt einsehen und speichern, damit ich jeden Lauf mit genau diesem Input wiederholen kann.
- **abgeleitet von:** Ziel_2
- **abgeleitete Anforderungen:** SYS-REQ_US_04_01, SYS-REQ_US_04_02
- **Akzeptanzkriterium:** –

### US_05

- **Id:** 14
- **Typ:** Requirement
- **Text:** Als Auswertende/r möchte ich, dass jedes Element in Export und Antwort dieselbe eindeutige Kennung trägt, damit ich die Antwort ohne Interpretation gegen die Ground Truth abgleichen kann.
- **abgeleitet von:** Ziel_3
- **abgeleitete Anforderungen:** SYS-REQ_US_05_01, SYS-REQ_US_05_02
- **Akzeptanzkriterium:** –

### US_06

- **Id:** 15
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich zwischen mehreren LLMs unterschiedlicher Leistungsklassen wählen, damit ich die Ergebnisse verschiedener LLMs vergleichen kann.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_06_01, SYS-REQ_US_06_02
- **Akzeptanzkriterium:** –

### US_07

- **Id:** 75
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich Temperature und Thinking-Einstellungen festlegen, damit ich deren Einfluss untersuchen und Läufe mit gleichen Parametern wiederholen kann.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_07_01, SYS-REQ_US_07_02, SYS-REQ_US_07_03
- **Akzeptanzkriterium:** –

### US_08

- **Id:** 17
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich ein Änderungsszenario (Element, Art der Änderung, optional neuer Wert) in der GUI festlegen, damit ich verschiedene Änderungen systematisch testen kann.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_08_01, SYS-REQ_US_08_02, SYS-REQ_US_08_03
- **Akzeptanzkriterium:** –

### US_09

- **Id:** 18
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich Prompt und System-Prompt in der GUI anpassen, damit ich verschiedene Prompt-Varianten vergleichen kann.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_09_01, SYS-REQ_US_09_02
- **Akzeptanzkriterium:** –

### US_10

- **Id:** 19
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich LLM-Grounding ein- und ausschalten, damit ich dessen Einfluss auf die Ergebnisse untersuchen kann.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_10_01, SYS-REQ_US_10_02
- **Akzeptanzkriterium:** –

### US_11

- **Id:** 20
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich eine Analyse gezielt starten und bei Bedarf abbrechen, damit ich die Kontrolle über Laufzeit und API-Kontingent behalte.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** SYS-REQ_US_11_01, SYS-REQ_US_11_02, SYS-REQ_US_11_03
- **Akzeptanzkriterium:** –

### US_12

- **Id:** 21
- **Typ:** Requirement
- **Text:** Als Auswertende/r möchte ich die betroffenen Elemente als Liste von Kennungen in einem festen Format erhalten, damit ich den Abgleich manuell oder automatisiert durchführen kann.
- **abgeleitet von:** Ziel_3
- **abgeleitete Anforderungen:** SYS-REQ_US_12_01
- **Akzeptanzkriterium:** –

### US_13

- **Id:** 22
- **Typ:** Requirement
- **Text:** Als Auswertende/r möchte ich, dass jede Anfrage mit allen Einstellungen, Inhalten und der vollständigen Antwort protokolliert wird, damit jeder Lauf nachvollziehbar und reproduzierbar ist.
- **abgeleitet von:** Ziel_2
- **abgeleitete Anforderungen:** SYS-REQ_US_13_01, SYS-REQ_US_13_02, SYS-REQ_US_13_03
- **Akzeptanzkriterium:** –

### US_14

- **Id:** 23
- **Typ:** Requirement
- **Text:** Als Betreuer/in möchte ich sicher sein, dass dem LLM nur die in der GUI sichtbaren Inhalte übermittelt werden, damit die Ergebnisse nicht durch versteckte Zusätze verfälscht werden.
- **abgeleitet von:** Ziel_2
- **abgeleitete Anforderungen:** SYS-REQ_US_14_01
- **Akzeptanzkriterium:** –

### US_15

- **Id:** 24
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich bei technischen Problemen eine konkrete Fehlermeldung erhalten, damit ich weiß, warum ein Lauf nicht funktioniert hat und was ich ändern muss.
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** SYS-REQ_US_15_01, SYS-REQ_US_15_02, SYS-REQ_US_15_03
- **Akzeptanzkriterium:** –

### US_16

- **Id:** 25
- **Typ:** Requirement
- **Text:** Als Anwender/in möchte ich, dass meine Einstellungen zwischen Sitzungen erhalten bleiben, damit ich sie nicht bei jedem Start neu eingeben muss.
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** SYS-REQ_US_16_01, SYS-REQ_US_16_02
- **Akzeptanzkriterium:** –

### US_17

- **Id:** 26
- **Typ:** Requirement
- **Text:** Als nachfolgende/r Entwickler/in möchte ich Installationsanleitung, Beschreibung von Exportformaten und Protokollstruktur sowie den Quellcode erhalten, damit ich Plugin und Daten weiterverwenden kann.
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

## Model/00_SH_Level/003_Rahmenbedigungen

### RB_SyS_01

- **Id:** 27
- **Typ:** Requirement
- **Text:** Das Plugin läuft in CATIA Magic 2026 und hält dessen Bedienkonzepte ein (andockbares Fenster, Menüintegration, Selektion über Containment-Baum).
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

### RB_SyS_02

- **Id:** 28
- **Typ:** Requirement
- **Text:** Alle sichtbaren Texte der Oberfläche (Buttons, Menüs, Tooltips, Fehlermeldungen) sind englisch. Die Sprache der LLM-Antworten ist nicht vorgeschrieben und ergibt sich aus dem Prompt.
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

### RB_SyS_03

- **Id:** 29
- **Typ:** Requirement
- **Text:** Begriffe in Oberfläche und Standard-Prompts verwenden die Nomenklatur der jeweils analysierten SysML-Version (v1 oder v2) ohne Vermischung.
- **abgeleitet von:** Ziel_3
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

### RB_SyS_04

- **Id:** 30
- **Typ:** Requirement
- **Text:** Das Plugin ist ohne LLM-API-Kosten betreibbar (kostenlose API-Stufe bzw. lokales LLM)
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

### RB_SyS_05

- **Id:** 31
- **Typ:** Requirement
- **Text:** Der vorhandene Code von „Schrödingers Block“ (GitHub-Fork) ist Grundlage der Weiterentwicklung.
- **abgeleitet von:** Ziel_4
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

### RB_SyS_06

- **Id:** 32
- **Typ:** Requirement
- **Text:** Die Bewertung der LLM-Antworten ist nicht Teil des Plugins; das Plugin liefert nur abgleichbare Ergebnisse.
- **abgeleitet von:** Ziel_3
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

### RB_SyS_07

- **Id:** 33
- **Typ:** Requirement
- **Text:** Grounding steht mit maximal 5.000 Anfragen pro Monat zur Verfügung.
- **abgeleitet von:** Ziel_1
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** –

## Model/01_SYS_Level/011_Requirements

### SYS-REQ_US_01_01

- **Id:** 34
- **Typ:** extendedRequirement
- **Text:** Das System muss alle vom Nutzer modellierten Elemente des geöffneten Projekts einschließlich ihrer Beziehungen und Dokumentationstexte in den Export aufnehmen.
- **verifyMethod:** Test
- **source:** FR1
- **abgeleitet von:** US_01
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Testmodell mit bekannter Anzahl N an Elementen, Beziehungen und Kommentaren: Export enthält genau N Elemente.

### SYS-REQ_US_02_01

- **Id:** 36
- **Typ:** extendedRequirement
- **Text:** Das System muss SysML-v1-Modelle aus CATIA Magic 2026 in ein dokumentiertes Textformat exportieren.
- **verifyMethod:** Test
- **source:** FR7
- **abgeleitet von:** US_02
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** v1-Testmodell wird fehlerfrei exportiert; Format entspricht der Dokumentation (US_17).

### SYS-REQ_US_02_02

- **Id:** 37
- **Typ:** extendedRequirement
- **Text:** Das System muss SysML-v2-Modelle in textueller SysML-v2-Notation an das LLM übergeben.
- **verifyMethod:** Test
- **source:** FR8
- **abgeleitet von:** US_02
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Exportierter v2-Text ist mit einem SysML-v2-Parser fehlerfrei einlesbar.

### SYS-REQ_US_03_01

- **Id:** 40
- **Typ:** extendedRequirement
- **Text:** Das System muss vor dem Senden die Anzahl der exportierten Elemente anzeigen.
- **verifyMethod:** Test
- **source:** FR2
- **abgeleitet von:** US_03
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Angezeigter Wert = bekannte Elementanzahl des Testmodells.

### SYS-REQ_US_03_02

- **Id:** 41
- **Typ:** extendedRequirement
- **Text:** Das System muss vor dem Senden die Tokenzahl des Exports für das gewählte LLM anzeigen.
- **verifyMethod:** Test
- **source:** FR2
- **abgeleitet von:** US_03
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Abweichung zum Tokenzähler des Anbieters ≤ 1 %*.

### SYS-REQ_US_04_01

- **Id:** 43
- **Typ:** extendedRequirement
- **Text:** Das System muss den zu übertragenden Modellexport vor dem Senden im Plugin-Fenster anzeigen.
- **verifyMethod:** Demonstration
- **source:** FR3
- **abgeleitet von:** US_04
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Export ist vor dem Senden vollständig einsehbar.

### SYS-REQ_US_04_02

- **Id:** 45
- **Typ:** extendedRequirement
- **Text:** Das System muss den Export auf Nutzeraktion als Datei speichern, deren Inhalt identisch mit dem an die API übertragenen Modellinhalt ist.
- **verifyMethod:** Test
- **source:** FR3
- **abgeleitet von:** US_04
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** SHA-256-Hash der Datei = Hash des gesendeten Modellinhalts.

### SYS-REQ_US_05_01

- **Id:** 46
- **Typ:** extendedRequirement
- **Text:** Das System muss im SysML-v1-Export jedes Element mit seiner CATIA-Magic-Element-ID kennzeichnen.
- **verifyMethod:** Test
- **source:** FR4
- **abgeleitet von:** US_05
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** 100 % der Elemente haben eine ID, keine Duplikate.

### SYS-REQ_US_05_02

- **Id:** 47
- **Typ:** extendedRequirement
- **Text:** Das System muss im SysML-v2-Export jedes Element über seinen qualifizierten Namen identifizierbar machen.
- **verifyMethod:** Test
- **source:** FR4
- **abgeleitet von:** US_05
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** 100 % der Elemente haben einen eindeutigen qualifizierten Namen (unbenannte Elemente: siehe Klärungsfragen).

### SYS-REQ_US_06_01

- **Id:** 49
- **Typ:** extendedRequirement
- **Text:** Das System muss in der GUI die Auswahl zwischen mindestens zwei LLMs unterschiedlicher Leistungsklassen ermöglichen.
- **verifyMethod:** Test
- **source:** FR5, Aufgabenstellung
- **abgeleitet von:** US_06
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Beide LLMs liefern auf dasselbe Szenario eine Antwort.

### SYS-REQ_US_06_02

- **Id:** 50
- **Typ:** extendedRequirement
- **Text:** Das System muss mindestens ein Cloud-LLM (Google Gemini API) und ein lokal betriebenes LLM (Ollama) anbinden.
- **verifyMethod:** Test
- **source:** Canvas
- **abgeleitet von:** US_06
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Erfolgreicher Lauf mit beiden Anbietern.

### SYS-REQ_US_07_01

- **Id:** 52
- **Typ:** extendedRequirement
- **Text:** Das System muss die Temperature des gewählten LLM innerhalb des vom Anbieter zulässigen Wertebereichs einstellbar machen.
- **verifyMethod:** Test
- **source:** FR6
- **abgeleitet von:** US_07
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Grenzwerte werden angenommen, ein Wert außerhalb wird abgewiesen.

### SYS-REQ_US_07_02

- **Id:** 53
- **Typ:** extendedRequirement
- **Text:** Das System muss Thinking-Einstellungen einstellbar machen, wenn das gewählte LLM sie unterstützt, und sie andernfalls sperren.
- **verifyMethod:** Test
- **source:** FR6
- **abgeleitet von:** US_07
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Thinking-fähiges LLM: Felder aktiv; LLM ohne Thinking: Felder gesperrt.

### SYS-REQ_US_07_03

- **Id:** 54
- **Typ:** extendedRequirement
- **Text:** Das System muss die eingestellten Parameter unverändert an die API übergeben.
- **verifyMethod:** Test
- **source:** FR6
- **abgeleitet von:** US_07
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Mitgeschnittener Request enthält exakt die GUI-Werte.

### SYS-REQ_US_08_01

- **Id:** 55
- **Typ:** extendedRequirement
- **Text:** Das System muss das geänderte Element aus der aktuellen Selektion im Containment-Baum oder Diagramm übernehmen.
- **verifyMethod:** Test
- **source:** FR9
- **abgeleitet von:** US_08
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Kennung des selektierten Elements erscheint im Szenario.

### SYS-REQ_US_08_02

- **Id:** 56
- **Typ:** extendedRequirement
- **Text:** Das System muss die Änderungsart aus einer Liste wählbar machen (mindestens: Anforderungstext geändert, Element gelöscht, Attributwert geändert) und die optionale Eingabe eines neuen Werts ermöglichen.
- **verifyMethod:** Test
- **source:** FR9
- **abgeleitet von:** US_08
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Alle drei Arten wählbar; Lauf mit und ohne neuen Wert möglich.

### SYS-REQ_US_08_03

- **Id:** 57
- **Typ:** extendedRequirement
- **Text:** Das System muss das Szenario (Kennung, Änderungsart, neuer Wert) sichtbar in die Anfrage übernehmen.
- **verifyMethod:** Test
- **source:** FR9, NFR3
- **abgeleitet von:** US_08
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Szenario steht in der GUI-Anzeige der Anfrage und im Protokoll.

### SYS-REQ_US_09_01

- **Id:** 58
- **Typ:** extendedRequirement
- **Text:** Das System muss System-Prompt und Prompt in getrennten, editierbaren Textfeldern bereitstellen.
- **verifyMethod:** Test
- **source:** FR10
- **abgeleitet von:** US_09
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Beide Felder editierbar; Änderung erscheint im gesendeten Request.

### SYS-REQ_US_09_02

- **Id:** 59
- **Typ:** extendedRequirement
- **Text:** Das System muss beide Felder mit einem Standardwert vorbelegen.
- **verifyMethod:** Inspection
- **source:** FR10
- **abgeleitet von:** US_09
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Standardwerte vorhanden und dokumentiert.

### SYS-REQ_US_10_01

- **Id:** 60
- **Typ:** extendedRequirement
- **Text:** Das System muss Grounding in der GUI ein- und ausschaltbar machen.
- **verifyMethod:** Test
- **source:** FR12
- **abgeleitet von:** US_10
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Zustand wirkt sich nachweislich auf den Request aus.

### SYS-REQ_US_10_02

- **Id:** 61
- **Typ:** extendedRequirement
- **Text:** Das System muss die Grounding-Option sperren, wenn das gewählte LLM kein Grounding unterstützt.
- **verifyMethod:** Test
- **source:** Team
- **abgeleitet von:** US_10
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Bei Ollama ist die Option gesperrt.

### SYS-REQ_US_11_01

- **Id:** 62
- **Typ:** extendedRequirement
- **Text:** Das System muss eine Anfrage ausschließlich nach expliziter Nutzeraktion senden.
- **verifyMethod:** Test
- **source:** FR13
- **abgeleitet von:** US_11
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Netzwerkmitschnitt: keine Requests ohne Klick.

### SYS-REQ_US_11_02

- **Id:** 63
- **Typ:** extendedRequirement
- **Text:** Das System muss eine laufende Anfrage auf Nutzeraktion abbrechen und innerhalb von 2 s* beenden.
- **verifyMethod:** Test
- **source:** NFR4
- **abgeleitet von:** US_11
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Abbruch-Button während des Laufs aktiv; Status „abgebrochen“ nach ≤ 2 s.

### SYS-REQ_US_11_03

- **Id:** 64
- **Typ:** extendedRequirement
- **Text:** Das System muss CATIA Magic während einer laufenden Anfrage bedienbar halten.
- **verifyMethod:** Test
- **source:** NFR4
- **abgeleitet von:** US_11
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Navigation im Modell während eines Laufs möglich.

### SYS-REQ_US_12_01

- **Id:** 65
- **Typ:** extendedRequirement
- **Text:** Das System muss das LLM im sichtbaren Standard-Prompt anweisen, die betroffenen Elemente als JSON nach einem dokumentierten Schema zurückzugeben, das je Element die Kennung in der Form des Exports enthält.
- **verifyMethod:** Inspection
- **source:** FR11, FR4
- **abgeleitet von:** US_12
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Anweisung und Schema sind im Standard-Prompt enthalten.

### SYS-REQ_US_13_01

- **Id:** 66
- **Typ:** extendedRequirement
- **Text:** Das System muss für jede Anfrage, auch für fehlgeschlagene und abgebrochene, automatisch einen Protokolleintrag speichern mit: Lauf-ID, Zeitstempel (ISO 8601), LLM-Bezeichnung, Parametern, Grounding-Status, System-Prompt, Prompt, Änderungsszenario, exaktem Modellexport, Elementanzahl, Tokenzahl, Laufstatus und vollständiger Antwort.
- **verifyMethod:** Test
- **source:** FR14, FR12
- **abgeleitet von:** US_13
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Erfolgreicher, fehlgeschlagener und abgebrochener Lauf: alle Felder befüllt.

### SYS-REQ_US_13_02

- **Id:** 67
- **Typ:** extendedRequirement
- **Text:** Das System muss Protokolle in einem dokumentierten, maschinenlesbaren Format (JSON) in einem konfigurierbaren Verzeichnis ablegen.
- **verifyMethod:** Test
- **source:** FR14
- **abgeleitet von:** US_13
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Protokoll ist mit Standard-Parser einlesbar und liegt im eingestellten Verzeichnis.

### SYS-REQ_US_13_03

- **Id:** 68
- **Typ:** extendedRequirement
- **Text:** Das System darf keine API-Schlüssel in Protokolle oder Exporte schreiben.
- **verifyMethod:** Inspection
- **source:** Team
- **abgeleitet von:** US_13
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Suche nach dem Schlüssel in allen Dateien: kein Treffer.

### SYS-REQ_US_14_01

- **Id:** 69
- **Typ:** extendedRequirement
- **Text:** Das System muss dem LLM ausschließlich System-Prompt, Prompt, Änderungsszenario und Modellexport übermitteln, wie sie in der GUI angezeigt werden.
- **verifyMethod:** Test
- **source:** NFR3
- **abgeleitet von:** US_14
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Mitgeschnittener Request enthält keinen Text, der nicht in der GUI steht.

### SYS-REQ_US_15_01

- **Id:** 70
- **Typ:** extendedRequirement
- **Text:** Das System muss eine Fehlermeldung mit Ursache (keine Verbindung, HTTP-Status, Kontingent überschritten, Timeout nach 120 s*) anzeigen, wenn die API nicht erreichbar ist oder nicht antwortet.
- **verifyMethod:** Test
- **source:** FR15
- **abgeleitet von:** US_15
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Netzwerk getrennt, simulierter HTTP-429-Status und hängende API: jeweils passende Meldung, kein Absturz.

### SYS-REQ_US_15_02

- **Id:** 71
- **Typ:** extendedRequirement
- **Text:** Das System muss das Senden verhindern und eine Fehlermeldung anzeigen, wenn die Tokenzahl das Token-Limit des gewählten LLM überschreitet.
- **verifyMethod:** Test
- **source:** FR15
- **abgeleitet von:** US_15
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Export über dem Limit: kein Request, Meldung nennt Tokenzahl und Limit.

### SYS-REQ_US_15_03

- **Id:** 72
- **Typ:** extendedRequirement
- **Text:** Das System muss bei leerer Antwort oder Antwort ohne gültiges JSON eine Fehlermeldung anzeigen und die Rohantwort protokollieren.
- **verifyMethod:** Test
- **source:** FR15
- **abgeleitet von:** US_15
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Simulierte leere Antwort und Freitextantwort: Meldung erscheint, Rohantwort im Protokoll.

### SYS-REQ_US_16_01

- **Id:** 73
- **Typ:** extendedRequirement
- **Text:** Das System muss gewähltes LLM, Parameter, Grounding-Status und API-Zugang zwischen Sitzungen speichern und beim Start wiederherstellen.
- **verifyMethod:** Test
- **source:** NFR2
- **abgeleitet von:** US_16
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Neustart von CATIA Magic: alle Werte unverändert.

### SYS-REQ_US_16_02

- **Id:** 74
- **Typ:** extendedRequirement
- **Text:** Das System muss API-Schlüssel in der GUI maskiert anzeigen.
- **verifyMethod:** Test
- **source:** Team
- **abgeleitet von:** US_16
- **abgeleitete Anforderungen:** –
- **Akzeptanzkriterium:** Schlüssel ist nicht im Klartext sichtbar.

## Trace-Tabelle

| Anforderung | Beziehung | abgeleitet von / Ziel |
|---|---|---|
| RB_SyS_01 | DeriveReqt | Ziel_4 |
| RB_SyS_02 | DeriveReqt | Ziel_4 |
| RB_SyS_03 | DeriveReqt | Ziel_3 |
| RB_SyS_04 | DeriveReqt | Ziel_4 |
| RB_SyS_05 | DeriveReqt | Ziel_4 |
| RB_SyS_06 | DeriveReqt | Ziel_3 |
| RB_SyS_07 | DeriveReqt | Ziel_1 |
| SYS-REQ_US_01_01 | DeriveReqt | US_01 |
| SYS-REQ_US_02_01 | DeriveReqt | US_02 |
| SYS-REQ_US_02_02 | DeriveReqt | US_02 |
| SYS-REQ_US_03_01 | DeriveReqt | US_03 |
| SYS-REQ_US_03_02 | DeriveReqt | US_03 |
| SYS-REQ_US_04_01 | DeriveReqt | US_04 |
| SYS-REQ_US_04_02 | DeriveReqt | US_04 |
| SYS-REQ_US_05_01 | DeriveReqt | US_05 |
| SYS-REQ_US_05_02 | DeriveReqt | US_05 |
| SYS-REQ_US_06_01 | DeriveReqt | US_06 |
| SYS-REQ_US_06_02 | DeriveReqt | US_06 |
| SYS-REQ_US_07_01 | DeriveReqt | US_07 |
| SYS-REQ_US_07_02 | DeriveReqt | US_07 |
| SYS-REQ_US_07_03 | DeriveReqt | US_07 |
| SYS-REQ_US_08_01 | DeriveReqt | US_08 |
| SYS-REQ_US_08_02 | DeriveReqt | US_08 |
| SYS-REQ_US_08_03 | DeriveReqt | US_08 |
| SYS-REQ_US_09_01 | DeriveReqt | US_09 |
| SYS-REQ_US_09_02 | DeriveReqt | US_09 |
| SYS-REQ_US_10_01 | DeriveReqt | US_10 |
| SYS-REQ_US_10_02 | DeriveReqt | US_10 |
| SYS-REQ_US_11_01 | DeriveReqt | US_11 |
| SYS-REQ_US_11_02 | DeriveReqt | US_11 |
| SYS-REQ_US_11_03 | DeriveReqt | US_11 |
| SYS-REQ_US_12_01 | DeriveReqt | US_12 |
| SYS-REQ_US_13_01 | DeriveReqt | US_13 |
| SYS-REQ_US_13_02 | DeriveReqt | US_13 |
| SYS-REQ_US_13_03 | DeriveReqt | US_13 |
| SYS-REQ_US_14_01 | DeriveReqt | US_14 |
| SYS-REQ_US_15_01 | DeriveReqt | US_15 |
| SYS-REQ_US_15_02 | DeriveReqt | US_15 |
| SYS-REQ_US_15_03 | DeriveReqt | US_15 |
| SYS-REQ_US_16_01 | DeriveReqt | US_16 |
| SYS-REQ_US_16_02 | DeriveReqt | US_16 |
| US_01 | DeriveReqt | Ziel_1 |
| US_02 | DeriveReqt | Ziel_3 |
| US_03 | DeriveReqt | Ziel_2 |
| US_04 | DeriveReqt | Ziel_2 |
| US_05 | DeriveReqt | Ziel_3 |
| US_06 | DeriveReqt | Ziel_1 |
| US_07 | DeriveReqt | Ziel_1 |
| US_08 | DeriveReqt | Ziel_1 |
| US_09 | DeriveReqt | Ziel_1 |
| US_10 | DeriveReqt | Ziel_1 |
| US_11 | DeriveReqt | Ziel_1 |
| US_12 | DeriveReqt | Ziel_3 |
| US_13 | DeriveReqt | Ziel_2 |
| US_14 | DeriveReqt | Ziel_2 |
| US_15 | DeriveReqt | Ziel_4 |
| US_16 | DeriveReqt | Ziel_4 |
| US_17 | DeriveReqt | Ziel_4 |
| Ziel_1 | DeriveReqt | Vision |
| Ziel_2 | DeriveReqt | Vision |
| Ziel_3 | DeriveReqt | Vision |
| Ziel_4 | DeriveReqt | Vision |

## Offene Punkte (`*`-Werte, noch nicht final)

| Anforderung | Stelle | Wert |
|---|---|---|
| SYS-REQ_US_03_02 | Akzeptanzkriterium | `1 %*` |
| SYS-REQ_US_11_02 | Text | `2 s*` |
| SYS-REQ_US_15_01 | Text | `120 s*` |
