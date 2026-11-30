# SysML AI Q&A – Installation

SysML AI Q&A ist ein Plugin für **CATIA Magic / Magic Systems of Systems Architect 2026x**. Es stellt einer KI (Google Gemini, ein kostenloses Modell über OpenRouter oder ein lokales Modell über Ollama) Fragen zum geöffneten SysML-Modell, führt Impact-Analysen durch und protokolliert jede Antwort für die Auswertung. Entwickelt im Projekt „How well does AI understand the SysML model?“ (Systems Engineering Project, HM München, WS 2026/27), weiterentwickelt für die KI-gestützte Impact-Analyse.

Es gibt zwei Wege:

| Weg | Für wen | Braucht |
| --- | --- | --- |
| **A – Aus dem Quellcode installieren** (Standard) | alle Nutzer, Betreuer, Teammitglieder | CATIA, Adminrechte, Java JDK 17+ |
| **B – Weitergegebenes Paket installieren** | wer kein JDK installieren kann | CATIA, Adminrechte und eine ZIP, die ein Teammitglied gebaut hat |

Ein fertiges Paket unter *Releases* auf GitHub gibt es für dieses Repository **nicht**: GitHub kann das Plugin ohne CATIA nicht bauen, und die dafür nötigen CATIA-Signaturen werden bewusst nicht veröffentlicht. Deshalb baut das Skript `build.bat` das Plugin auf dem eigenen PC – das dauert etwa eine Minute.

---

## Weg A – Aus dem Quellcode installieren

**Voraussetzungen**

- Windows-PC mit installiertem CATIA Magic / Magic Systems of Systems Architect 2026x
- Administratorrechte (das Plugin wird in den Programmordner von CATIA kopiert)
- Internetverbindung und ein API-Key für Google Gemini oder OpenRouter (siehe [Erster Start](#erster-start))

Dauer: etwa 10 Minuten beim ersten Mal (davon das meiste für das JDK).

### Schritt 1 – Java JDK installieren (einmalig)

1. *Eclipse Temurin JDK 21* (Windows, `.msi`) von <https://adoptium.net> herunterladen.
2. Bei der Installation den Punkt **Set JAVA_HOME variable** auf „Will be installed“ stellen.
3. Prüfen: Eingabeaufforderung öffnen und `javac -version` eingeben. Es muss **17 oder höher** erscheinen. Steht dort `1.8`, ist noch ein altes Java aktiv. Das Build-Skript sucht zwar selbst nach einem passenden JDK, mit JAVA_HOME klappt es aber sicherer.

### Schritt 2 – Quellcode herunterladen

Auf der Startseite des Repositorys <https://github.com/Vel0x77/SysML-AI-ImpactAnalysis> auf den grünen Button **Code → Download ZIP** klicken. Wer Git benutzt, kann stattdessen klonen:

```
git clone https://github.com/Vel0x77/SysML-AI-ImpactAnalysis.git
```

Die ZIP im Explorer mit **Rechtsklick → Alle extrahieren… → Extrahieren** entpacken. Es entsteht ein Ordner `SysML-AI-ImpactAnalysis-main` mit `build.bat`, `update.bat`, `install.bat`, dem Ordner `src` und dieser Anleitung. Windows blendet die Endungen `.bat` und `.ps1` oft aus; gestartet wird immer die **Windows-Batchdatei**, nicht das PowerShell-Skript mit gleichem Namen.

![Rechtsklick auf die ZIP und „Alle extrahieren“](docs/images/install-02-extract.png)

> Die `.bat` **nicht** direkt in der ZIP doppelklicken (Windows zeigt ZIP-Dateien wie Ordner an). Dann fehlen die anderen Dateien.

| Datei | Was sie tut |
| --- | --- |
| `build.bat` | baut das Plugin aus diesem Ordner und installiert es in CATIA |
| `update.bat` | lädt zuerst den neuesten Stand von `main` von GitHub, baut ihn und installiert ihn (für spätere Updates, siehe [Update](#plugin-aktualisieren-update)) |
| `install.bat` | installiert nur eine fertig gebaute ZIP (Weg B) |

### Schritt 3 – CATIA schließen

CATIA komplett beenden, auch weitere geöffnete CATIA-Fenster. Solange CATIA läuft, ist die Plugin-Datei gesperrt.

### Schritt 4 – `build.bat` starten

Im entpackten Ordner **`build.bat` doppelklicken**.

**4a – Windows-Warnung.** Weil die Datei aus dem Internet kommt, warnt Windows meist: *„Der Herausgeber konnte nicht verifiziert werden. Möchten Sie diese Software ausführen?“* → **Ausführen** klicken. (Bei der Variante *„Der Computer wurde durch Windows geschützt“*: **Weitere Informationen** → **Trotzdem ausführen**.)

![Windows-Warnung beim ersten Start](docs/images/install-04-windows-warning.png)

**4b – Administratorrechte.** Die Frage *„Möchten Sie zulassen, dass durch diese App Änderungen an Ihrem Gerät vorgenommen werden?“* (App: *Windows-Befehlsprozessor*) mit **Ja** beantworten. Achtung: Vorausgewählt ist *Nein*, also nicht einfach Enter drücken. Ohne Adminrechte kann das Plugin nicht in den CATIA-Ordner kopiert werden.

![Abfrage der Administratorrechte](docs/images/install-05-uac.png)

### Schritt 5 – Bauen und Installation abwarten

Ein schwarzes Fenster öffnet sich und arbeitet diese Schritte ab:

| Schritt im Fenster | Was passiert |
| --- | --- |
| `1/6 CATIA-Installation suchen` | findet CATIA automatisch (meist `C:\Program Files\Magic Systems of Systems Architect`) |
| `2/6 Java JDK suchen` | findet das JDK aus Schritt 1 |
| `3/6 Code kompilieren`, `4/6 JAR erstellen` | baut das Plugin gegen die CATIA-Bibliotheken |
| `5/6 Installationspaket erstellen` | legt zusätzlich `dist\SysML-AI-QA_v….zip` für Weg B an |
| `6/6 In CATIA installieren` | ruft `install.ps1` auf, das wiederum vier Schritte zeigt: |
| `1/4 CATIA-Installation suchen` | wie oben |
| `2/4 Plugin-Ordner bestimmen` | *Neuinstallation* oder *Vorhandene Installation gefunden – sie wird aktualisiert* |
| `3/4 Ältere Version … entfernen` | nur bei einer sehr alten Version mit anderer Plugin-ID: Sie wird nach `Dokumente\SysML-AI-QA\backup\` verschoben. Sonst steht dort *Keine gefunden* |
| `4/4 Dateien kopieren` | kopiert das Plugin; eine vorhandene JAR wird als `.bak` gesichert |

Am Ende steht in Grün **„Fertig! SysML AI Q&A … ist installiert.“** Eine beliebige Taste drücken, das Fenster schließt sich.

![Installation abgeschlossen](docs/images/install-06-done.png)

Steht dort stattdessen `FEHLER: …` in Rot, hilft die Tabelle [Wenn etwas nicht klappt](#wenn-etwas-nicht-klappt).

**Optionen**, falls die automatische Suche nicht klappt (in einer Eingabeaufforderung im Ordner ausführen):

```
build.bat -CatiaDir "C:\Program Files\Magic Systems of Systems Architect"
build.bat -PluginDir "C:\Program Files\Magic Systems of Systems Architect\plugins\de.hm.sysmlaiqa.plugin"
build.bat -JdkDir "C:\Program Files\Eclipse Adoptium\jdk-21…"
build.bat -NoInstall        (nur bauen und Paket für Weg B erstellen, nichts installieren)
```

Dieselben Optionen funktionieren auch mit `update.bat`. Mit `install.bat` gehen `-CatiaDir` und `-PluginDir`.

**Linux:** Statt `build.bat` baut und installiert `./deploy.sh`. Den CATIA-Ordner einmalig in eine Datei `deploy.env` neben dem Skript eintragen (`CATIA_HOME="/pfad/zu/CATIA"`, siehe Kommentar am Anfang von `deploy.sh`).

---

## Weg B – Weitergegebenes Paket installieren (ohne Java)

Für alle, die kein JDK installieren können oder dürfen. Ein Teammitglied mit JDK baut das Paket mit `build.bat -NoInstall` (oder einfach `build.bat`); es liegt danach unter `dist\SysML-AI-QA_v<Version>.zip` und wird z. B. per Teams, Moodle oder USB-Stick weitergegeben.

![Die fertige ZIP im Ordner dist](docs/images/team-01-dist-folder.png)

1. Die ZIP **entpacken** (Rechtsklick → **Alle extrahieren**). Es entsteht ein Ordner `SysML-AI-QA_v…` mit `install.bat`, `install.ps1`, dem Ordner `plugin\` (JAR, `plugin.xml`, Export-Vorlagen, System-Prompts) sowie `INSTALL.md`, `HANDBUCH.md` und `docs\`.

   ![Entpackter Ordner mit install.bat](docs/images/install-03-folder.png)

2. **CATIA schließen** und im entpackten Ordner **`install.bat` doppelklicken**. Windows-Warnung und Administratorrechte wie in [Schritt 4](#schritt-4--buildbat-starten) bestätigen.
3. Das Fenster zeigt die vier Schritte `1/4` … `4/4` aus der Tabelle in [Schritt 5](#schritt-5--bauen-und-installation-abwarten) und endet mit **„Fertig! … ist installiert.“**

> Wer das Paket weitergibt, sollte dazusagen, welcher Stand es ist (Versionsnummer im Dateinamen, ggf. Datum). Ein Update ist bei Weg B immer: neue ZIP + `install.bat`.

---

## Erster Start

### Schritt 6 – API-Key besorgen (einmalig)

Das Plugin braucht einen persönlichen Schlüssel für die Gemini-API von Google. Er ist im Free Tier kostenlos. Wer nur OpenRouter nutzen will (z. B. NVIDIA Nemotron 3 Ultra, free), überspringt diesen Schritt und folgt [Optional – OpenRouter](#optional--openrouter-z-b-nvidia-nemotron-3-ultra-free).

1. <https://aistudio.google.com/apikey> öffnen und mit dem Google-Konto anmelden.
2. Oben rechts **API-Schlüssel erstellen** klicken (englische Oberfläche: *Create API key*). Unter *Abrechnungsstufe* sollte **Kostenlose Stufe** stehen.
3. Den angezeigten Key **kopieren** (Strg+C). Der Key ist wie ein Passwort: nicht weitergeben und nicht auf Screenshots zeigen.

![API-Key in Google AI Studio erstellen](docs/images/start-01-aistudio-key.png)

### Schritt 7 – CATIA starten und zwei Fragen beantworten

Beim **ersten Start von CATIA nach der Installation** erscheinen nacheinander zwei Fenster:

**Datenschutzhinweis:** Mit **Yes** zustimmen. Das Plugin schickt das Modell an den gewählten KI-Anbieter (Google, bei OpenRouter an den Anbieter des Modells). Deshalb nur Modelle ohne vertrauliche Inhalte verwenden.

![Datenschutzhinweis](docs/images/first-start-privacy.png)

**API-Key:** Den kopierten Key einfügen (Strg+V) → **OK**. Er wird nur lokal auf diesem PC gespeichert.

![Abfrage des API-Keys](docs/images/first-start-api-key.png)

Wer hier *No* oder *Abbrechen* klickt (z. B. weil nur OpenRouter genutzt wird), wird beim ersten Öffnen des Plugins noch einmal gefragt, solange als Provider Google Gemini eingestellt ist. Alle Keys lassen sich später jederzeit unter **Ask AI → Settings…** oder mit dem Button **Settings…** im Plugin-Fenster eintragen oder ändern.

> Wurde vorher schon eine ältere Version benutzt, entfallen beide Fragen: Zustimmung und Key werden übernommen.

### Schritt 8 – Prüfen, ob das Plugin geladen ist

In CATIA oben im Menü **Window → Notification Window** öffnen (oder **Strg+M**).

![Menü Window → Notification Window](docs/images/start-02a-window-menu.png)

Im Notification Window muss eine Zeile stehen wie:

```
[SysML AI Q&A] Plugin loaded (version 3.5.1-ws2627, 17/17 diagram/table types)
```

Die Versionsnummer hängt vom installierten Stand ab; das Bild unten zeigt eine ältere Version.

![Notification Window mit der Kontrollzeile](docs/images/start-02-notification-window.png)

Fehlt die Zeile, ist das Plugin nicht geladen (siehe [Wenn etwas nicht klappt](#wenn-etwas-nicht-klappt)).

### Schritt 9 – Plugin öffnen

Ein Projekt öffnen. Dann gibt es zwei Wege:

**Rechtsklick** auf ein Element im Containment Tree oder in einem Diagramm → **Ask AI (SysML AI Q&A)** → **Ask AI…**. Das angeklickte Element wird mitgegeben; im Fenster wählst du unter *Context*, ob das ganze Modell, ausgewählte Pakete oder nur dieses Element mit Umgebung an die KI geht.

![Rechtsklick-Menü im Containment Tree](docs/images/start-03-context-menu.png)

**Menüleiste:** ganz rechts **Ask AI** → *Ask AI…* oder *SysML AI Q&A – API key…*. Das gerade markierte Element wird mitgegeben, auch eine Zeile in einer Tabelle.

![Menüleiste mit „Ask AI“](docs/images/start-04-menu-bar.png)

Es öffnet sich das Fenster **SysML AI Q&A**, zunächst **ohne Export**. *Context* und *Format* wählen, dann **Export model** klicken. Sobald im Einstellungsbereich **Model ready: …** steht, kann man Fragen stellen oder einen Testlauf starten.

![Das Fenster direkt nach dem Öffnen: Context und Format wählen, dann Export model](docs/images/start-06-plugin-window-model.png)

![Das Fenster nach Export model](docs/images/start-05-plugin-window.png)

Das Fenster hat oben rechts Minimieren, Maximieren und Schließen und passt sich beim Öffnen an den Bildschirm an. Es bleibt vor CATIA, auch wenn man in CATIA klickt oder ein Export läuft; minimiert holt es ein Klick auf seinen Eintrag in der Taskleiste zurück.

**Tipp für den Anfang:** Mit einem kleinen *Context* beginnen (*Selected packages / elements* oder *Selected element + surroundings*) und auf die Tokenzahl in der Statuszeile achten. Mit `gemini-3.8-flash` wird das Modell einmal hochgeladen; bei Flash-Lite geht es mit jeder Frage mit, und große Modelle stoßen im Free Tier schnell an das Minutenlimit.

Wie es weitergeht und was jede Einstellung bedeutet, steht im **[Benutzerhandbuch](HANDBUCH.md)**.

### Optional – OpenRouter, z. B. NVIDIA Nemotron 3 Ultra (free)

Kostenlose Modelle über <https://openrouter.ai>, ohne lokale Installation.

1. Bei openrouter.ai anmelden und unter **Keys** einen API-Key anlegen.
2. Im Plugin **Settings…** öffnen, den Key im Abschnitt **OpenRouter** eintragen, **Test** klicken, **Save**.
3. Im Plugin-Fenster **Provider: OpenRouter (cloud)** wählen. Vorgewählt ist `nvidia/nemotron-3-ultra-550b-a55b:free`; **Refresh** zeigt alle kostenlosen Modelle.
4. Meldet eine Anfrage *data policy* (HTTP 404): openrouter.ai → Settings → Privacy, kostenlose Endpunkte zulassen. Deren Anbieter dürfen Eingaben (also die Modelldaten) protokollieren.

Kostenlose Modelle: etwa 20 Anfragen pro Minute und 50 pro Tag; mit mindestens 10 gekauften Credits mehr pro Tag.

### Optional – lokales LLM mit Ollama (ab 3.6)

Statt Gemini kann ein LLM auf dem eigenen Rechner antworten, ohne API-Key und ohne Kosten.

1. Ollama installieren: <https://ollama.com/download> (Windows, macOS, Linux). Ollama läuft danach im Hintergrund unter `http://localhost:11434`.
2. Ein Modell laden, z. B. in der Eingabeaufforderung: `ollama pull llama3.1:8b` (ohne Thinking) oder `ollama pull qwen3:8b` (mit Thinking). Größere Modelle brauchen mehr Arbeitsspeicher.
3. Im Plugin-Fenster **Provider: Ollama (local)** wählen, **Refresh** zeigt die installierten Modelle.
4. Unter **Settings…** lassen sich Adresse, **Context window** und **Timeout** ändern; **Test** prüft die Verbindung.

Wichtig: Das **Context window** (Standard 32 768 Tokens) muss größer sein als die Modelldaten (Tokenzahl in der Statuszeile), sonst sperrt das Plugin *Send*. Ein größeres Fenster braucht mehr Arbeitsspeicher; lokale Modelle sind außerdem langsamer – bei Timeouts das Zeitlimit unter *Settings…* erhöhen.

---

## Neue Version verteilen (Team)

- **Code ändern und auf `main` pushen.** Wer Weg A nutzt, holt sich den neuen Stand mit `update.bat` (siehe unten) – sonst muss niemand etwas tun.
- **Versionsnummer:** Bei einer neuen Version `PLUGIN_VERSION` in `src/de/hm/sysmlaiqa/api/EvaluationRecord.java` und `version` in `plugin.xml` erhöhen und in `AENDERUNGEN.md` einen Abschnitt `## v<Version> – …` ergänzen. Die Nummer steht nach dem Start im Notification Window, so sieht jeder, welcher Stand läuft.
- **Für Weg B:** `build.bat -NoInstall` ausführen und `dist\SysML-AI-QA_v<Version>.zip` weitergeben. Die ZIP gehört **nicht** in den Code (sie steht in `.gitignore`). Wer sie trotzdem auf GitHub anbieten will, kann sie von Hand an ein Release hängen: **Releases → Draft a new release**, Tag `v<Version>`, ZIP in *Attach binaries by dropping them here* ziehen → **Publish release**.

---

## Plugin aktualisieren (Update)

Eine neue Version installiert man über die bestehende alte. API-Keys, Einstellungen und alle Ergebnisse unter `Dokumente\SysML-AI-QA\` bleiben erhalten.

### Variante 1 – mit `update.bat` (empfohlen, holt automatisch den neuesten Stand)

**Wo liegt `update.bat`?** In dem Ordner aus [Schritt 2](#schritt-2--quellcode-herunterladen), also dort, wo auch `build.bat` und `install.bat` liegen. Wenn du ihn nicht mehr findest: im Explorer oben rechts nach `update.bat` suchen.

Es gibt zwei Dateien mit dem Namen *update*. Starte die mit dem Typ **Windows-Batchdatei** (Zahnrad-Symbol), nicht die PowerShell-Datei:

![update.bat im Projektordner](docs/images/update-01-files.png)

1. **CATIA komplett schließen.**
2. **`update.bat` doppelklicken** (Typ *Windows-Batchdatei*).
3. Die Frage nach Administratorrechten mit **Ja** beantworten (wie in [Schritt 4b](#schritt-4--buildbat-starten)).
4. Abwarten: Das schwarze Fenster zeigt zuerst *Neuesten Stand von GitHub laden (Vel0x77/SysML-AI-ImpactAnalysis, Branch main)*, baut das Plugin und installiert es (etwa 1–2 Minuten). Am Ende steht in Grün **„Fertig! … ist installiert.“**
5. **CATIA starten** und im **Window → Notification Window** prüfen, dass die neue Version geladen wurde: *„Plugin loaded (version …)“*.

Hinweise:

- Es ist egal, wie alt der Ordner mit `update.bat` ist: Der Code wird immer frisch von GitHub geladen, und die Skripte im Ordner werden dabei gleich mit aktualisiert. Eigene, nicht gepushte Änderungen im Ordner werden dabei **nicht** gebaut – dafür `build.bat` nehmen.
- Steht in der ersten Zeile `yeser-ch/SysML-AI`, ist es eine ältere Kopie aus dem Original-Repository; sie lädt dessen Stand ohne Impact-Analyse und OpenRouter. Dann den Ordner einmal neu herunterladen ([Schritt 2](#schritt-2--quellcode-herunterladen)); danach aktualisiert sich das Skript selbst.
- Meldet das Fenster *Eigene System-Prompts gefunden*, nutzt das Plugin weiter deine im Fenster bearbeitete Fassung. Für die neue Standardfassung im Plugin-Fenster beim System-Prompt **Reset to default** klicken.
- Meldet das Fenster, dass `System_Prompt.md` *von euch geändert* wurde und erhalten bleibt, ist das in Ordnung. Die neue Fassung liegt daneben als `System_Prompt.md.new`.

### Variante 2 – mit `build.bat` (eigener Ordner, z. B. nach `git pull`)

Wer mit Git arbeitet: `git pull`, dann `build.bat`. Ohne Git: den Quellcode neu herunterladen ([Schritt 2](#schritt-2--quellcode-herunterladen)) und `build.bat` starten. Baut genau den Stand im Ordner, also auch eigene, noch nicht gepushte Änderungen.

### Variante 3 – mit einem weitergegebenen Paket (ohne Java)

Neue ZIP vom Team besorgen, entpacken und `install.bat` starten (siehe [Weg B](#weg-b--weitergegebenes-paket-installieren-ohne-java)).

---

## Zurück zur alten Version, Deinstallation

- **Zurück zur vorherigen Version:** im Plugin-Ordner `sysml-ai-qa.jar` löschen und `sysml-ai-qa.jar.bak` in `sysml-ai-qa.jar` umbenennen.
- **Deinstallation:** CATIA schließen und den Ordner `<CATIA-Ordner>\plugins\de.hm.sysmlaiqa.plugin` löschen (braucht Adminrechte). Die Ergebnisse unter `Dokumente\SysML-AI-QA\` bleiben erhalten und können von Hand gelöscht werden.

Der Plugin-Ordner liegt normalerweise unter `C:\Program Files\Magic Systems of Systems Architect\plugins\de.hm.sysmlaiqa.plugin`. Das Installationsskript zeigt den genauen Pfad an.

---

## Wenn etwas nicht klappt

| Meldung / Beobachtung | Ursache | Lösung |
| --- | --- | --- |
| `install.ps1 wurde nicht gefunden`, `fehlen Dateien` oder `build.ps1 muss im Hauptordner … liegen` | ZIP nicht (vollständig) entpackt | Rechtsklick auf die ZIP → **Alle extrahieren**, dann im entpackten Ordner starten |
| `CATIA wurde nicht automatisch gefunden` | CATIA liegt an einem ungewöhnlichen Ort | Startmenü → Rechtsklick auf CATIA → **Dateispeicherort öffnen** → nochmal Rechtsklick auf die Verknüpfung → **Dateispeicherort öffnen** → eine Ebene hoch. Diesen Ordner (mit `bin`, `lib`, `plugins`) ins Fenster einfügen |
| `Keine Schreibrechte` / `Zugriff verweigert` | ohne Adminrechte gestartet oder CATIA läuft noch | CATIA schließen; Rechtsklick auf die `.bat` → **Als Administrator ausführen** |
| `CATIA läuft noch` | ein CATIA-Fenster ist noch offen | alle CATIA-Fenster schließen, ggf. im Task-Manager beenden, dann Enter |
| Nach dem Start kein Menüeintrag „Ask AI“ | Plugin in eine andere CATIA-Installation kopiert oder Ladefehler | Pfad aus dem Installationsfenster mit dem CATIA-Startpfad vergleichen; im Notification Window nach `SysML AI Q&A` suchen und die Meldung ans Team schicken |
| Rechtsklick in einer **Requirement-Tabelle** zeigt keinen Eintrag | bekannte Einschränkung | Zeile markieren und oben in der Menüleiste **Ask AI → Ask AI…** wählen, oder **Alt+B** (Select in Containment Tree) und dort Rechtsklick |
| `HTTP 429` | Free-Tier-Limit erreicht | Minutenlimit: das Plugin wartet selbst (rechts neben *Your question:* steht, wie lange). Tageslimit: bis morgen warten oder ein anderes KI-Modell wählen |
| *„The model data … is larger than the input limit per minute …“* | eine einzelne Anfrage ist größer als das Minutenkontingent des API-Keys – sie käme nie durch | kleineren *Context* wählen oder `gemini-3.8-flash` (lädt das Modell einmal hoch) |
| Frage oder Testlauf „hängt“ minutenlang | das Plugin wartet auf ein Google-Limit oder Google ist überlastet | den Live-Status rechts neben *Your question:* ansehen; mit **Stop** abbrechen. Meist hilft ein kleinerer *Context* oder `gemini-3.8-flash` |
| `HTTP 503` / `HTTP 500` („high demand“) | Google-Server überlastet | wird automatisch wiederholt (Chat bis zu 3-mal, Testlauf bis etwa 3 Minuten); sonst später erneut versuchen oder ein anderes Modell wählen |
| `HTTP 404` „… is not found“ oder *„Google does not know this model name“* | Modellname falsch geschrieben (z. B. `gemini-3.5` statt `gemini-3.5-flash-lite`) | Namen korrigieren; **Refresh** zeigt die Modelle des eigenen API-Keys |
| `HTTP 400` / `HTTP 403` mit „API key“ (Gemini) oder `HTTP 401` (OpenRouter) | API-Key falsch oder gelöscht | unter **Settings…** einen neuen Key eintragen; bei OpenRouter prüft **Test** den Key |
| OpenRouter: *Daily limit of free requests* | Tageslimit der kostenlosen Modelle (etwa 50 Anfragen ohne Credits) | bis morgen warten oder bei OpenRouter mindestens 10 Credits kaufen |
| OpenRouter: *data policy* (HTTP 404) | kostenlose Endpunkte in den Datenschutz-Einstellungen gesperrt | openrouter.ai → Settings → Privacy, kostenlose Endpunkte zulassen |
| `Kein Java JDK` oder `javac 1.8` (bei `build.bat` / `update.bat`) | kein oder zu altes JDK | Temurin JDK 21 installieren ([Schritt 1](#schritt-1--java-jdk-installieren-einmalig)) |

Hilft das nicht: den Text aus dem schwarzen Fenster bzw. aus **Window → Notification Window** kopieren und an das Team schicken.
