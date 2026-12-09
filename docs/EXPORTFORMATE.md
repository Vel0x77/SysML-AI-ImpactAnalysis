# Exportformate und Aufbau einer Anfrage

Dieses Dokument beschreibt, **was genau** das Plugin an die KI schickt (Lastenheft NFR6, FR3, NFR3): den Umfang des Exports, die Formate (SysML v1 JSON und SysML-v2-Modell aus CATIA; dazu das frühere Format „SysML v2 umgewandelt aus v1“, seit 3.5.2 nicht mehr wählbar) und die Reihenfolge der Nachrichten. Die Struktur des Protokolls steht in [`evaluation/README.md`](../evaluation/README.md#3-ergebnisse).

Im Plugin zeigt **Show request…** genau diese Teile für die nächste Frage an und speichert sie auf Wunsch als Dateien.

---

## 1. Aufbau einer Anfrage

Jede Anfrage an das LLM (Google Gemini oder Ollama) besteht aus diesen Teilen, in dieser Reihenfolge:

| Nr. | Teil | Inhalt | Im Fenster sichtbar über |
| --- | --- | --- | --- |
| 1 | System-Prompt | Anweisung an die KI, je Format und Aufgabe (*Impact analysis* / *Free question*) eine eigene Fassung. `{idInstruction}` wird bei *Free question* mit *Cite element IDs* ersetzt | Feld **System prompt** im Hauptfenster, Show request (Tab 1) |
| 2 | Modelldaten | `# Model data (JSON export)`, `# Model data (SysML v2 textual notation)` bzw. `# Model data (SysML v2 textual notation, exported from CATIA)`, darunter der Export | Show request (Tab 2) |
| 3 | Bisheriger Chat | nur wenn *New chat per question* aus ist: frühere Fragen und Antworten | Show request (Tab 3) |
| 4 | Frage bzw. Szenario + Prompt | *Impact analysis*: `# Change scenario` (siehe §8), dann `# Prompt` und der Prompt. *Free question*: `# Question` und die Frage; bei *Mention selected element* steht bei der ersten Frage eines Chats davor `# Currently selected element` mit Name, Typ, ID und Besitzer | Feld **Prompt** bzw. **Your question**, Show request (Tab Question) |
| 5 | Parameter | Anbieter, Modell, Temperatur, maximale Antwortlänge, Denktiefe, Grounding (nur Gemini), Kontextfenster `num_ctx` (nur Ollama) | Show request (Tab Parameters) |

Mit *Upload model once* (nur Gemini) werden Teil 1 und 2 einmal als Gemini-Cache hochgeladen und danach nur noch referenziert. Der Inhalt ist identisch, nur der Transport ändert sich (Logspalte `model_transfer`). Ollama bekommt immer alle Teile mit jeder Anfrage (`/api/chat`: `system`, `user` Modelldaten, bisheriger Chat, `user` Frage).

Es wird nichts anderes gesendet. Der Antwortstil und die Antwortsprache werden nicht vorgegeben (NFR5): Die Sprache ergibt sich aus der Frage.

---

## 2. Umfang des Exports (FR1)

| Einstellung *Context* | Was exportiert wird | Logspalte `scope` | Wofür |
| --- | --- | --- | --- |
| **Whole model** | alle Elemente des Primärmodells außer SysML/UML-Bibliotheken, Profilen und den Einheitenbibliotheken ISO-80000 und QUDV | `FULL_MODEL` | Standard für Messungen: alle Fragen haben dieselbe Grundlage |
| **Selected packages / elements** | die mit **Choose…** gewählten Pakete oder Elemente, jeweils mit allem, was sie enthalten | `SELECTION` | Einfluss der Modellgröße: dasselbe Modell in Teilen, große Modelle unter das Eingabelimit bringen |
| **Selected element + surroundings** | ein Element, seine Besitzer, Nachbarn und über Beziehungen erreichbare Elemente bis zur eingestellten Tiefe | `FOCUS_NEIGHBOURHOOD` | Fragen zu einem Element, Einfluss des Kontexts |

**Tiefe** (nur bei *surroundings*): *relations* = Anzahl Beziehungsschritte vom Element aus (0–10, Standard 5), *neighbours* = über wie viele Besitzer-Ebenen Nachbarelemente gesammelt werden (0–5, Standard 3).

Der genaue Umfang steht in der Logspalte `export_scope_detail` (gewählte Elemente mit ID bzw. Tiefe).

**Warum ein einstellbarer Umfang?** Das Lastenheft fragt, ob das nötig ist. Begründung:

- Das *ganze Modell* ist die Referenz und bleibt Standard.
- Die Forschungsfrage verlangt den **Einfluss der Modellgröße**. Mit *Selected packages / elements* lässt sich dasselbe Modell in definierten Teilmengen senden, ohne für jede Größe ein eigenes CATIA-Modell zu bauen.
- Große Modelle können das **Eingabelimit** eines kleinen KI-Modells überschreiten. Dann ist ein kleinerer Umfang die einzige Möglichkeit, das Modell überhaupt zu testen.
- Die Element-Umgebung beantwortet die Frage, ob mehr Kontext hilft oder ablenkt (z. B. Structural Reasoning bei Tiefe 1 gegenüber 5).

Beziehungen zu Elementen außerhalb des Umfangs bleiben als ID erhalten. Die KI sieht dann, dass es eine Beziehung gibt, aber nicht, wohin sie führt. Das ist bei der Bewertung (Kategorie D, fehlende Informationen) zu berücksichtigen.

---

## 3. Format SysML v1: JSON-Export

Erzeugt von den Velocity-Templates `sysml_flat_export.vm` (ganzes Modell, Auswahl) und `sysml_partial_export.vm` (Umgebung eines Elements) im Plugin-Ordner `data_extraction`.

### So läuft der Export ab

1. **Start:** Die Klasse `DataExtractionService` startet die in CATIA eingebaute Velocity-Template-Engine (dieselbe wie im Report Wizard) mit dem geöffneten Projekt und einer der beiden Vorlagen. Die Vorlage liest das Modell über die SysML-v1/UML-Schnittstelle von CATIA und schreibt Text.
2. **Ganzes Modell bzw. Auswahl** (`sysml_flat_export.vm`):
   - Startpunkt: alle obersten Elemente des Primärmodells (*Whole model*) bzw. die gewählten Pakete/Elemente (*Selected packages / elements*; verschachtelte Auswahl wird vorher bereinigt).
   - Rekursiver Durchlauf durch alles, was ein Element enthält (`ownedElement`).
   - Filter 1 – Bibliotheken: Elemente, deren qualifizierter Name mit `SysML`, `UML`, `StandardProfile`, `PrimitiveTypes`, `Cameo`, `MD Customization`, `Simulation Profile`, `Metric Suite`, `Requirement Profile`, `ISO-80000` oder `QUDV` beginnt, werden übersprungen.
   - Filter 2 – nur bekannte SysML-v1-Typen (Liste siehe unten); Diagramme, Tabellen und Kommentare fehlen absichtlich.
   - Pro Element ein JSON-Objekt mit den Feldern aus der Tabelle unten. Ausgehende Abhängigkeiten (`clientDependency`: Satisfy, Verify, Refine, DeriveReqt, Allocate, Trace …) stehen mit Typ, Stereotyp und Ziel-ID in `outgoing_relations`.
3. **Element mit Umgebung** (`sysml_partial_export.vm`), ausgehend vom gewählten Element:
   - nach oben: die Besitzer-Hierarchie,
   - nach unten: die eigenen Kind-Elemente,
   - über Beziehungen in beide Richtungen (aus- und eingehende Abhängigkeiten, Assoziationen, Generalisierungen/Spezialisierungen, Attribute, Ports) bis zur Tiefe *Depth: relations* (Standard 5),
   - zur Seite: Nachbarelemente über die Besitzer bis *Depth: neighbours* (Standard 3).
   - Jedes Element erhält zusätzlich `partial_source` und `partial_depth` (über welchen Weg, in welcher Tiefe gefunden).
   - Ausführliches Beispiel mit Baum und Tabellen: [`HANDBUCH.md`, „Was gehört zur Umgebung?“](../HANDBUCH.md#was-gehört-zur-umgebung-depth-erklärt).
4. **Ausgabe:** `Dokumente\SysML-AI-QA\exports\export_<full|selection|focus>_<Zeit>.json` (wird beim Schließen von CATIA gelöscht).
5. **Weiterverarbeitung im Plugin** (`ModelExport`): Elemente und Beziehungen zählen, alle IDs für den ID-Check sammeln, Prüfsumme bilden (`export_sha`), je nach Format in SysML-v2-Text umwandeln (Abschnitt 4), exakte Tokens bei Google zählen. Beim ersten Senden wird der übertragene Inhalt im Archiv gespeichert.

**Wann exportiert wird:** nur beim Klick auf **Export model** bzw. **Resend model**. Nach einer Änderung von *Context* oder *Depth* sperrt das Plugin das Senden, bis neu exportiert wurde. Änderungen in CATIA erkennt das Plugin nicht von selbst.

```json
{
  "global_context": { "project_name": "Robot Demo", "export_info": "SysML Flat Graph Export for AI (v8.0)" },
  "elements": [
    { "id": "_19_0_…", "name": "Robot", "type": "Block", "stereotypes": ["Block"], "owner_id": "_19_0_…",
      "documentation": "…", "outgoing_relations": [
        { "relation_type": "Abstraction", "relation_stereotypes": ["Satisfy"], "target_id": "_19_0_…" } ] }
  ]
}
```

Jedes Element ist ein Objekt in einer flachen Liste. Die Hierarchie entsteht über `owner_id`, Beziehungen verweisen über IDs.

| Feld | Bei welchen Elementen | Inhalt |
| --- | --- | --- |
| `id`, `name`, `type` | alle | Kennung (CATIA-Element-ID), Name (außen getrimmt), CATIA-Typ |
| `stereotypes`, `owner_id` | alle, falls vorhanden | Stereotypen, Besitzer |
| `documentation` | alle, falls vorhanden | alle Kommentare des Elements (Dokumentation, z. B. Akzeptanzkriterium), mehrere mit ` \| ` verbunden |
| `tagged_values` | alle, falls vorhanden | gesetzte Tagged Values der Stereotypen, z. B. `{"Id":"12","verifyMethod":"Test"}`; `Text` und `direction` stehen in eigenen Feldern |
| `requirement_text` | Requirement und Spezialisierungen (z. B. Extended Requirement) | Anforderungstext (Tag `Text`) |
| `constraint_equation` | Constraint, Constraint Block, Constraint Property | Gleichung bzw. Bedingung (bei Block/Property die der zugehörigen Constraints) |
| `default_value` | Properties | Standardwert |
| `property_type_id`, `property_type_name` | typisierte Elemente | Typ (z. B. Block oder Value Type) |
| `aggregation`, `multiplicity` (`lower`, `upper`) | Properties; `multiplicity` nur, wenn im Modell angegeben | Komposition/Referenz, Multiplizität (`upper` = `*` für unbegrenzt) |
| `direction` | Flow Properties, Parameter (Ports nur, wenn dort gesetzt) | in, out, inout (Parameter auch return) |
| `item_flow_details` (`conveyed_id`, `realizing_connector_id`) | Item Flow | transportiertes Element, realisierender Konnektor |
| `represents_block_id` | Activity Partition | dargestellter Block |
| `routing_details` (`source_id`, `target_id`) | Flüsse, Transitionen, Messages, Usage, Interface Realization | Quelle und Ziel |
| `association_ends` | Association | Enden mit Property und Typ |
| `connector_details` (`role_name`, `role_id`, `part_id`) | Connector, Binding Connector | verbundene Rollen, ggf. über welchen Part |
| `outgoing_relations` (`relation_type`, `relation_stereotypes`, `target_id`) | alle, falls vorhanden | Abhängigkeiten mit dem Element als Client (satisfy, verify, refine, deriveReqt, trace, allocate, realization …), Include, Extend, Generalization |
| `partial_source`, `partial_depth` | nur Element-Umgebung | über welchen Weg und in welcher Tiefe das Element gefunden wurde |

**Leere Felder fehlen** (seit Export v8.0, Plugin 3.6.0): Ein Feld ohne Wert wird nicht geschrieben, statt `""`, `{}` oder `[]` zu enthalten. Ein fehlendes Feld heißt also „im Modell nicht gesetzt“. Das steht seit 3.6.0 auch im v1-System-Prompt (*Fields without a value are omitted …*).

**Werte und Escaping in Java** (seit Export v8.0): Die Templates lesen Werte über die Klasse `ExportHelper` (im Template `$x`), nicht mehr über Velocity-Makros. CATIA startet Velocity im Kompatibilitätsmodus zu Version 1.7; darin übernahm ein Makro-Argument ohne Wert einen fremden Wert aus dem Kontext. Bis Export v7.4 standen deshalb bei vielen Elementen der eigene Name in `multiplicity`, `default_value`, `direction` und `requirement_text`, die eigene ID in `property_type_id`, die Anforderungstexte fehlten, `tagged_values` war immer leer, und Makro-Quelltext machte die Datei zu ungültigem JSON. Exporte vor und nach v8.0 nicht direkt vergleichen (neue `export_sha`).

Exportiert werden nur SysML-v1-Elementtypen aus einer festen Liste (Blöcke, Interface Blocks, Interfaces, Ports, Properties, Value Types, Data Types, Enumerationen mit Literalen, Signale, Receptions, Operationen mit Parametern, Constraints, Anforderungen einschließlich Spezialisierungen wie Extended Requirement, Use Cases, Aktivitäten, Zustandsautomaten mit Events, Interaktionen, Pakete, Beziehungen). Diagramme, Tabellen und Bibliotheken fehlen absichtlich.

---

## 4. SysML v2, aus dem v1-Export geschrieben (nicht mehr wählbar)

> Seit Version 3.5.2 ist dieses Format im Plugin nicht mehr auswählbar. Für SysML v2 gibt es nur noch *SysML v2 model (CATIA export)* (Abschnitt 5). Der Code (`SysmlV2Writer`) und die Beschreibung bleiben für ältere Messungen erhalten (Log: `export_format = sysml_v2_text`).

Das Plugin übersetzt **denselben** v1-Export in die textuelle Notation von SysML v2 (Klasse `SysmlV2Writer`). Es ist also kein natives SysML-v2-Modell, sondern das v1-Modell in v2-Schreibweise. Für die Auswertung ist das gewollt: Inhalt gleich, nur die Darstellung ändert sich. So lässt sich der Einfluss der Notation isoliert messen (Vergleich SysML v1/v2 in der Aufgabenstellung).

Grenzen: Der Text wurde nicht gegen einen SysML-v2-Parser (z. B. die Pilot-Implementierung) validiert. Er folgt der Syntax, wo es eine direkte Entsprechung gibt. Wo es keine gibt, steht ein Kommentar mit dem v1-Typ. Ein natives v2-Modell (z. B. aus einem SysML-v2-Werkzeug) könnte anders aussehen.

Beispiel:

```sysml
// SysML v2 textual notation, generated from a SysML v1 model (CATIA Magic)
// by SysML AI Q&A 3.3-ws2627. Element ids are given as short names <...>.

package 'Robot Demo' {
    package <_pkg1> '01_Structure' {
        part def <_b1> Robot {
            doc /* The mobile robot. */
            part <_p1> battery : Battery;
            part <_p2> wheels : Wheel [4];
            attribute <_v1> 'total mass' : 'mass[kilogram]' = 12.5;
            connection <_c1> connect battery to wheels.pwr;
        }
        satisfy 'Operating Time' by Robot;
        #electrical part def <_b2> Battery :> 'Energy Source';
    }
    package <_pkg2> '02_Requirements' {
        requirement <_r1> 'Operating Time' {
            doc /* The robot shall operate for at least 4 h. */
            // tagged values: Id = "SYS-REQ_01"
        }
        dependency derives from 'Operating Time' to Mission;
    }
}
```

**Allgemeine Regeln**

- Jedes Element bekommt seine CATIA-ID als **Kurzname** in spitzen Klammern: `part def <_19_0_abc> Battery`. Dadurch funktioniert der ID-Check (*Cite element IDs*) auch für v2.
- Verweise auf andere Elemente stehen über deren **Namen** (lesbar); unbenannte Elemente über die ID.
- Namen mit Leerzeichen, Sonderzeichen oder SysML-v2-Schlüsselwörtern stehen in einfachen Anführungszeichen: `'total mass'`.
- Die Besitzstruktur folgt `owner_id`. Elemente, deren Besitzer nicht im Export ist, stehen direkt im Projektpaket.
- Beziehungen stehen direkt hinter dem Element, von dem sie ausgehen.
- Dokumentation → `doc /* … */`, Anforderungstext → `doc /* … */` (die Dokumentation dann als `comment`), Gleichungen → `comment /* Constraint expression (from SysML v1): … */`, Tagged Values → `// tagged values: …`.
- Stereotypen, die das Schlüsselwort nicht schon ausdrückt, stehen als Metadaten davor: `#electrical part def …`.

**Zuordnung der Elemente**

| SysML v1 (`type`) | SysML v2 |
| --- | --- |
| Package, Model | `package` |
| Block | `part def` |
| Value Type | `attribute def` |
| Constraint Block | `constraint def` |
| Requirement | `requirement` (mit `doc` = Anforderungstext) |
| Test Case | `verification def` |
| Use Case | `use case def` |
| Actor | `part def /* v1 Actor */` |
| Activity | `action def` |
| Action (alle Arten) | `action` |
| Decision / Merge / Fork / Join Node | `decide` / `merge` / `fork` / `join` |
| Initial, Final und andere Knoten | `action /* v1 … */` |
| State Machine | `state def` |
| State, Final State, Pseudostate | `state` (bei Pseudo- und Endzustand mit Kommentar) |
| Region | kein eigenes Element, Inhalt steht direkt im Zustandsautomaten |
| Interaction | `occurrence def` |
| Lifeline | `ref part /* v1 Lifeline */` |
| View / Viewpoint | `view def` / `viewpoint def` |
| Part Property | `part name : Typ [Multiplizität];` |
| Reference Property | `ref part` |
| Value Property | `attribute name : Typ = Standardwert;` |
| Constraint Property | `constraint` |
| Flow Property | `in item` / `out item` / `inout item` |
| Property (sonst) | `ref` |
| Port, Proxy Port, Full Port, Flow Port | `port` (Richtung als Kommentar) |
| Activity Partition | `part /* v1 Activity Partition */` mit `// represents …` |
| Connector | `connection connect a to b;` (Part.Port, wenn über einen Part verbunden) |
| Binding Connector | `binding bind a = b;` |
| Item Flow | `flow of Item from a to b;` |
| Control Flow | `succession first a then b;` |
| Object Flow | `flow from a to b;` |
| Transition | `transition first S1 accept Trigger then S2;` |
| Message | `message from a to b;` |
| Association | `connection def { end … : Typ; end … : Typ; }` |
| Usage, Interface Realization | `dependency from a to b; // v1 …` |
| Rationale, Problem | `comment /* Rationale: … */` |
| alles andere | Kommentar `// v1 <Typ> <Name> [id:…]` |

**Zuordnung der Beziehungen** (`outgoing_relations`)

| SysML v1 | SysML v2 |
| --- | --- |
| Satisfy | `satisfy Anforderung by Element;` |
| Allocate | `allocate Quelle to Ziel;` |
| Generalization | `:>` in der Deklaration (`part def B :> A`) |
| Verify | `dependency verifies from Testfall to Anforderung;` |
| Refine | `dependency refines from … to …;` |
| DeriveReqt | `dependency derives from abgeleitet to Quelle;` |
| Trace / Copy | `dependency traces …` / `dependency copies …` |
| Include / Extend | `dependency includes …` / `dependency extends …` |
| Realization | `dependency realizes …` |
| sonstige Dependency | `dependency <Stereotyp> from … to …;` (ohne Stereotyp: `depends`) |

SysML v2 hat für verify, refine, derive und trace keine eigenen Kurzschreibweisen wie `satisfy`. Die benannten `dependency`-Anweisungen halten die Bedeutung lesbar fest.

---

## 5. Format SysML v2: Modell aus CATIA

Für **SysML-v2-Projekte** in CATIA (*Format: SysML v2 model (CATIA export)*). Zwei Wege:

1. **Export model** (Standard): Das Plugin exportiert das geöffnete SysML-v2-Projekt selbst (`SysmlV2Extractor`), mit *Context* wie bei SysML v1:
   - *Whole model*: das ganze Modell ohne Bibliotheken.
   - *Selected packages / elements*: Pakete/Elemente aus dem Auswahlfenster (*Choose…*, `V2ElementPickerDialog`), jeweils mit allem, was sie enthalten.
   - *Selected element + surroundings*: das markierte Element (*Take CATIA selection*) mit Umgebung, *Depth* wie bei v1.
2. **Files…**: `.sysml`-Dateien lesen, die CATIA mit *File → Export To → SysML v2 Textual Notation* geschrieben hat (im Plugin über **Export in CATIA…**). Immer das ganze Modell; **Resend model** liest dieselben Dateien neu.

**Woher der Text kommt:** Das Plugin ruft CATIAs Textgenerator mit denselben Optionen wie *File → Export To* auf. Für *Whole model* ist der Text Byte für Byte gleich der exportierten Datei (geprüft am Field-Spray-Robot-Modell, 67 442 Zeichen). Der Generator liefert zu jedem Element seinen Textbereich; für die beiden anderen Umfänge bleiben nur die Bereiche der gesammelten Elemente. Ihre Besitzer bleiben als Rahmen stehen (Kopf- und Schlusszeile), damit die Verschachtelung gültig bleibt.

**Umgebung wie bei SysML v1:** Gesammelt wird nach denselben Regeln wie `sysml_partial_export.vm` (Abschnitt 3): Inhalt und Besitzer bis zur Beziehungstiefe, Nachbarn auf den Besitzer-Ebenen bis zur Nachbartiefe, Beziehungen je Elementart (Struktur: Part/Item/Attribute/Constraint Definition; Anforderungen: Requirement, Use Case, Verification Case; Verhalten: Action). Die SysML-v2-Konstrukte werden auf das abgebildet, was v1 sieht:

| SysML v2 | zählt wie in v1 als |
| --- | --- |
| `satisfy`, `verify`, `allocate`, `dependency` | Dependency (in beide Richtungen) |
| Spezialisierung (`:>` zwischen Definitionen) | Generalization |
| Typisierung eines Features in einer Definition (`attribute m : Mass`) | property_type bzw. port_type (nur ausgehend) |
| `connect`, `interface`, `flow`, `bind` in einer Definition | Connector, über die Enden (Ports, Attribute) |
| `first … then …` in Actions | Aktivitätsfluss |
| Transitionen, Zustandsautomaten | werden wie in v1 nicht verfolgt |

Jedes gesammelte Element steht wie ein v1-Datensatz nur mit **eigenen Angaben** im Text: Kopfzeile, `doc`/Kommentare, Gleichungen (`language "…" /* … */`, v1: `constraint_equation`), eigene `satisfy`-Zeilen und Dependencies, deren Quelle gesammelt ist (v1: `outgoing_relations`). Enthaltene Elemente nur, wenn sie selbst gesammelt sind; das ausgewählte Element steht ganz da. Der Kommentar am Modell selbst (Autor, Datum) wird wie bei v1 nicht gesendet.

Vergleich am Field-Spray-Robot-Modell, Element *Maximum Robot Mass*, Tiefe 2/1: v1 173 Elemente (davon 5 Tagged Values, die es in v2 nicht gibt), v2 168 benannte Elemente – dieselben Namen und Herkunft (Satisfy, Property-Typen, Connector-Enden). Text: v1 48 182 Zeichen JSON, v2 12 141 Zeichen.

**Grenzen:**

- Textgenerator und Textbereiche sind **keine dokumentierte CATIA-API** (eine Klasse hat einen verschleierten Namen). Mit einer neuen CATIA-Version kann der Export scheitern; das Plugin meldet das und verweist auf *Files…* (nur ganzes Modell).
- Unbenannte Elemente werden nach ihrer Reihenfolge im Text gezählt (`<Besitzer>::<Schlüsselwort>_<n>`, Abschnitt 8). In einem Ausschnitt kann sich diese Zählung gegenüber dem ganzen Modell verschieben.
- Abgeglichen mit v1 sind bisher Anforderungen, Part Definitions und Berechnungen; Actions und Use Cases noch nicht.

**Aufbau des gesendeten Texts bei *Files…*:** Die Dateien werden alphabetisch zusammengefügt. Bei mehreren Dateien beginnt jede mit `// ===== File: <Name> =====`. Zeilenenden werden vereinheitlicht, sonst bleibt der Text unverändert. Die Zusammenfassung liegt unter `exports\export_sysml2_<Zeit>.sysml` und im Archiv unter `archive\exports\<export_sha>.sysml`.

**Kennzahlen:** Das Plugin liest den Text mit einem einfachen Leser (`SysmlV2Reader`, kein vollständiger SysML-v2-Parser):

| Angabe | Bedeutung |
| --- | --- |
| *declarations* | benannte Definitionen und Usages (`part def`, `part`, `attribute`, `port`, `requirement`, `action`, `state`, …) |
| *relations* | satisfy, verify, allocate, connect, bind, flow, succession/then, transition, dependency, Spezialisierung (`:>`) |
| ID-Check | Die KI nennt qualifizierte Namen (`[id:RobotSystem::Battery]`); bekannt sind alle qualifizierten Namen und ihre Endstücke (`Battery`) |
| Schnellfragen | aus den gefundenen Elementen und Beziehungen |

Logspalten: `export_format = sysml_v2_native`. `scope` wie bei v1 (`FULL_MODEL`, `SELECTION`, `FOCUS_NEIGHBOURHOOD`, dazu `relation_depth`/`neighbour_depth`); nach *Files…* `SYSML_V2_FILES`. `export_scope_detail` = Umfang mit Zeichenzahl des Ausschnitts bzw. Dateinamen mit Änderungszeit. Exportdatei: `exports\export_sysml2_<full|selection|focus>_<Zeit>.sysml`.

---

## 6. Größe und Tokens (FR2)

Die Statuszeile zeigt nach jedem Export: Elemente, Beziehungen, Größe in KB, geschätzte Tokens (Zeichen / 2) und, sobald der Anbieter geantwortet hat, die **exakte** Tokenzahl der Modelldaten für das gewählte KI-Modell:

- **Gemini:** `countTokens` (zählt nicht gegen das Anfrage-Kontingent).
- **Ollama:** die Modelldaten werden einmal ohne Antwort verarbeitet (`/api/generate`, `prompt_eval_count`). Das dauert bei großen Modellen einige Sekunden. Passt der Export nicht ins Kontextfenster oder kam ein Teil aus Ollamas Zwischenspeicher, bleibt es bei der Schätzung.

Eingabelimit: Gemini `inputTokenLimit` des Modells, Ollama das Kontextfenster (*Settings… → Context window*, höchstens die Kontextlänge des Modells). Ist der Export größer, erscheint eine rote Warnung und **Send ist gesperrt**: Die Meldung nennt Tokenzahl und Limit (SYS-REQ_US_15_02).

Beide Werte stehen im Log: `export_tokens_est`, `export_tokens_exact`. Die tatsächlich verarbeiteten Tokens einer Anfrage (inkl. System-Prompt, Chat und Frage) stehen in `prompt_tokens`.

---

## 7. Wo die Dateien liegen

| Datei | Inhalt |
| --- | --- |
| `Dokumente\SysML-AI-QA\exports\export_*.json` / `.sysml` | aktuelle Exporte (werden beim Schließen von CATIA gelöscht) |
| `Dokumente\SysML-AI-QA\archive\exports\<export_sha>.json` / `.sysml` | jeder verwendete Export, genau der übertragene Inhalt; Dateiname = Logspalte `export_sha` |
| `Dokumente\SysML-AI-QA\archive\prompts\<system_prompt_sha>.md` | jeder verwendete System-Prompt im Wortlaut |
| `<Log-Ordner>\json\<run_id>.json` | vollständiges Protokoll jeder Anfrage (siehe [`evaluation/README.md`](../evaluation/README.md#6-json-protokoll)); Log-Ordner = `Dokumente\SysML-AI-QA` oder unter *Settings… → Log folder* |
| `Dokumente\SysML-AI-QA\prompts\System_Prompt*.md` | eigene, im Fenster bearbeitete Fassungen des System-Prompts (bleiben hier, auch wenn der Log-Ordner geändert wird) |
| `<Plugin-Ordner>\prompts\System_Prompt.md`, `System_Prompt_v2_native.md` | installierte Standardfassungen für *Free question* |
| `<Plugin-Ordner>\prompts\System_Prompt_Impact.md`, `System_Prompt_Impact_v2_native.md` | installierte Standardfassungen für *Impact analysis* |

---

## 8. Impact-Analyse: Szenario, Kennungen, Antwortschema

### Änderungsszenario (SYS-REQ_US_08_03)

Bei *Task: Impact analysis* steht vor dem Prompt:

```
# Change scenario
Changed element: <Kennung> (name: <Name>, type: <Typ>)
Type of change: Requirement text changed | Element deleted | Attribute value changed
New value: <neuer Wert> | (not given)

# Prompt
<Prompt>
```

Name und Typ stehen nur, wenn das Plugin sie kennt (Element aus CATIA übernommen bzw. Name im Export). Standard-Prompt (`PromptLoader.DEFAULT_IMPACT_PROMPT`): *Determine all model elements that are affected by the change scenario above. Answer only with the JSON object described in the system prompt.*

### Kennungen (SYS-REQ_US_05_01, SYS-REQ_US_05_02)

| Format | Kennung eines Elements |
| --- | --- |
| SysML v1 (JSON export) | CATIA-Element-ID, Feld `id` im Export, z. B. `_2026x_1_643020b_1794400811629_740656_5085` |
| SysML v2 (CATIA export) | qualifizierter Name, z. B. `RobotSystem::Power::battery` |

**Unbenannte Elemente in SysML v2** bekommen den Namen `<qualifizierter Name des Besitzers>::<Schlüsselwort>_<n>`:

- *Schlüsselwort* = Schlüsselwort der Deklaration, Leerzeichen durch `_` ersetzt, Definitionen mit `_def` (z. B. `part`, `use_case`, `connection`, `part_def`).
- *n* zählt die unbenannten Elemente mit diesem Schlüsselwort im selben Besitzer, in der Reihenfolge des Textes, ab 1.
- Beispiel: In `part def Drone { part : Battery; part : Battery; connection connect a to b; }` heißen die drei Elemente `Drone::part_1`, `Drone::part_2`, `Drone::connection_1`.

Dieselbe Regel steht im Standard-System-Prompt für SysML v2, damit das LLM dieselben Kennungen bildet. Der ID-Check akzeptiert zusätzlich den früheren Namen vom Typ (`Drone::Battery`).

### Antwortschema (SYS-REQ_US_12_01)

Der Standard-System-Prompt verlangt genau ein JSON-Objekt ohne weiteren Text:

```json
{
  "changed_element": "<Kennung des geänderten Elements>",
  "affected_elements": [
    {
      "id": "<Kennung genau wie in den Modelldaten>",
      "name": "<Name>",
      "class": "direct | indirect | semantic",
      "path": ["<Kennung des geänderten Elements>", "<Kennung>", "<Kennung dieses Elements>"],
      "reason": "<ein Satz, warum das Element betroffen ist>"
    }
  ]
}
```

| Feld | Bedeutung |
| --- | --- |
| `class` | Begriffe und Definitionen wie im Bewertungsblatt der Studie (*Impact Analysis Test Plan*, Blatt *Instructions*, Abschnitt 5): `direct` = mit dem geänderten Element über **eine** Beziehung verbunden; `indirect` = nur über **zwei oder mehr** Beziehungen erreicht (Zwischenelemente in `path`); `semantic` = betroffen, aber keine Beziehung im Modell führt hin (nur Text oder Fachwissen). |
| `path` | Weg vom geänderten Element zu diesem Element; danach richtet sich die Klasse |

**Beziehung** = im Modell modellierte Relation, auch Besitz (Containment). Eine Abhängigkeit, die nur im Text, in einem Wert oder im Fachwissen besteht, ist keine Beziehung. **Gemischter Pfad**: hat mindestens ein Schritt in `path` keine Beziehung, ist die Klasse `semantic`.

**Containment**: Ein Element ist nicht schon deshalb betroffen, weil es denselben Besitzer hat wie das geänderte oder ein betroffenes Element; Besitz zählt nur, wo die Änderung den Besitzer bzw. das enthaltene Element tatsächlich erreicht. Ein genanntes Paket oder Subsystem deckt die Elemente darin nicht ab (wie Zählregel 4 im Bewertungsblatt).

**Semantische Elemente**: Der Prompt verlangt ausdrücklich, Namen, Dokumentation, Anforderungstexte, Werte und Constraints zu lesen und Ingenieur- bzw. Fachwissen zu nutzen; genannt werden dürfen nur Elemente aus den Modelldaten.

**Richtung**: Beziehungen werden in beide Richtungen verfolgt. Betroffen sind Elemente, die vom geänderten Element abhängen (z. B. daraus abgeleitete Anforderungen, Elemente mit *satisfy*, *verify*, *refine*), und Elemente, von denen das geänderte Element abhängt, sofern die Änderung sie berührt (z. B. eine Quellanforderung, die durch ihre abgeleiteten Anforderungen nicht mehr vollständig abgedeckt ist).

**Ältere Fassungen** (bis 3.6.0) hatten statt `class` die Felder `impact` (`direct`/`indirect`) und `dependency` (`explicit`/`implicit`) und verlangten „nur Modelldaten“. Antworten damit sind nicht direkt vergleichbar (Prüfsumme des System-Prompts im Protokoll unterscheidet sie); das Fenster zeigt bei solchen Antworten weiter beide Felder an.

**Prüfung der Antwort** (`ImpactResult`, SYS-REQ_US_15_03): Pflicht sind nur das Array `affected_elements` und je Eintrag ein nicht leeres `id`. Ergebnis im Log (`json_status`):

| Wert | Bedeutung |
| --- | --- |
| `valid` | die Antwort ist genau ein gültiges JSON-Objekt nach Schema |
| `valid_extracted` | gültiges JSON, aber in ```` ```json ```` oder Text eingebettet – herausgelöst und ausgewertet |
| `invalid` | leer, kein gültiges JSON oder Schema verletzt; das Fenster zeigt den Grund, `run_status = invalid_response`, die Rohantwort steht im Protokoll |

Kennungen, die im Export nicht vorkommen, stehen in `unknown_ids` (JSON) bzw. `unknown_ids`/`ids_unknown` (CSV). Ob die Antwort *richtig* ist, bewertet das Plugin nicht (RB_SyS_06).

