#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# deploy.sh – baut "SysML AI Q&A" und aktualisiert die installierte Version
#             in CATIA Magic unter Linux (Gegenstück zu build.bat/build.ps1).
#
# Nutzung:
#   ./deploy.sh               Java neu bauen + alles ins Plugin kopieren
#                             (danach CATIA neu starten)
#   ./deploy.sh --resources   nur System-Prompts (.md) und Export-Templates
#                             (.vm) kopieren, ohne Build und ohne Neustart
#
# Einmalig einrichten: Datei "deploy.env" neben diesem Skript anlegen
# (wird nicht committet), z. B.:
#   CATIA_HOME="/opt/Magic Systems of Systems Architect"
#   # optional, falls das Plugin woanders liegt:
#   # PLUGIN_DIR="$HOME/.magic.systems.of.systems.architect/2026x/plugins/de.hm.sysmlaiqa.plugin"
# ---------------------------------------------------------------------------
set -euo pipefail

PLUGIN_ID="de.hm.sysmlaiqa.plugin"
JAR_NAME="sysml-ai-qa.jar"
LEGACY_PLUGIN_ID="com.schroedingersblock.plugin"   # Ausgangsversion, darf nicht parallel liegen
RELEASE=17                                         # wie build.ps1

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
[[ -f "$REPO/deploy.env" ]] && source "$REPO/deploy.env"

CATIA_HOME="${CATIA_HOME:?CATIA_HOME ist nicht gesetzt (siehe deploy.env)}"
PLUGIN_DIR="${PLUGIN_DIR:-$CATIA_HOME/plugins/$PLUGIN_ID}"
BUILD="$REPO/build"
USER_DIR="$HOME/Documents/SysML-AI-QA"   # hier legt das Plugin Logs, Exporte und eigene Prompts ab

PROMPTS=(System_Prompt.md System_Prompt_v2.md System_Prompt_v2_native.md System_Prompt_Impact.md System_Prompt_Impact_v2_native.md)
TEMPLATES=(sysml_flat_export.vm sysml_partial_export.vm)
TEMPLATE_SRC="$REPO/src/de/hm/sysmlaiqa/data_extraction"

# Kopiert über eine temporäre Datei und benennt dann um. So bekommt ein
# laufendes CATIA nie eine halb geschriebene Datei zu sehen.
install_file() {
    local src="$1" dest="$2"
    mkdir -p "$(dirname "$dest")"
    cp "$src" "$dest.tmp"
    mv -f "$dest.tmp" "$dest"
    echo "  -> ${dest#"$PLUGIN_DIR"/}"
}

check_writable() {
    mkdir -p "$PLUGIN_DIR" 2>/dev/null && [[ -w "$PLUGIN_DIR" ]] || {
        echo "Keine Schreibrechte in $PLUGIN_DIR"
        echo "Einmalig beheben mit:  sudo chown -R \"$USER\" \"$CATIA_HOME/plugins\""
        exit 1
    }
}

copy_resources() {
    echo "Kopiere System-Prompts und Export-Templates nach $PLUGIN_DIR"
    for f in "${PROMPTS[@]}"; do
        install_file "$REPO/resources/$f" "$PLUGIN_DIR/prompts/$f"
        # Eine im Plugin-Fenster bearbeitete Fassung hat Vorrang vor der installierten Datei.
        if [[ -f "$USER_DIR/prompts/$f" ]]; then
            echo "     ACHTUNG: $USER_DIR/prompts/$f existiert und wird statt dieser Datei verwendet."
            echo "              Löschen (oder im Fenster zurücksetzen), damit die Repo-Fassung gilt."
        fi
    done
    for f in "${TEMPLATES[@]}"; do
        install_file "$TEMPLATE_SRC/$f" "$PLUGIN_DIR/data_extraction/$f"
    done
}

# Die Ausgangsversion (andere Plugin-ID) würde CATIA zusätzlich laden.
# Wie install.ps1: nicht löschen, sondern in den Backup-Ordner verschieben.
remove_legacy() {
    local d dest i=0
    for d in "$CATIA_HOME/plugins/$LEGACY_PLUGIN_ID" "$HOME"/.magic*/*/plugins/"$LEGACY_PLUGIN_ID"; do
        [[ -d "$d" ]] || continue
        i=$((i + 1))
        dest="$USER_DIR/backup/old-plugin_$(date +%Y%m%d-%H%M%S)_$i"
        mkdir -p "$USER_DIR/backup"
        mv "$d" "$dest"
        echo "Ältere Version ($LEGACY_PLUGIN_ID) verschoben nach: $dest"
    done
}

run_javac() {   # $1 = mit --release (true/false)
    {
        echo "-encoding"; echo "UTF-8"; echo "-nowarn"
        [[ "$1" == true ]] && { echo "--release"; echo "$RELEASE"; }
        echo "-d"; echo "\"$BUILD/classes\""
        echo "-cp"; echo "\"$CLASSPATH_CATIA\""
        find "$REPO/src" -name '*.java' | sed 's/.*/"&"/'
    } > "$BUILD/javac-args.txt"
    javac @"$BUILD/javac-args.txt" > "$BUILD/javac.log" 2>&1
}

build_jar() {
    command -v javac >/dev/null || { echo "javac fehlt (sudo pacman -S jdk21-openjdk)"; exit 1; }
    [[ -d "$CATIA_HOME/lib" ]] || { echo "Kein lib-Ordner unter CATIA_HOME=$CATIA_HOME"; exit 1; }

    echo "Baue $JAR_NAME"
    rm -rf "$BUILD/classes"
    mkdir -p "$BUILD/classes"

    # Alle CATIA-Bibliotheken (lib + plugins), ohne eigenes Plugin (auch alte Versionen)
    CLASSPATH_CATIA="$(find "$CATIA_HOME/lib" "$CATIA_HOME/plugins" -name '*.jar' 2>/dev/null \
                        | grep -v -E 'sysmlaiqa|schroedingersblock' | paste -sd: -)"
    [[ -n "$CLASSPATH_CATIA" ]] || { echo "Keine .jar-Dateien in $CATIA_HOME/lib gefunden"; exit 1; }

    if ! run_javac true; then
        if grep -q -E 'wrong version|class file has wrong' "$BUILD/javac.log"; then
            echo "  CATIA-Bibliotheken sind für ein neueres Java gebaut – kompiliere ohne --release $RELEASE"
            rm -rf "$BUILD/classes"; mkdir -p "$BUILD/classes"
            run_javac false || { cat "$BUILD/javac.log"; echo "Kompilieren fehlgeschlagen."; exit 1; }
        else
            cat "$BUILD/javac.log"
            grep -q 'package com.nomagic' "$BUILD/javac.log" && echo "Hinweis: CATIA-Bibliotheken nicht gefunden – stimmt CATIA_HOME?"
            echo "Kompilieren fehlgeschlagen – an der installierten Version wurde nichts geändert."
            exit 1
        fi
    fi

    rm -f "$BUILD/$JAR_NAME"
    jar --create --file "$BUILD/$JAR_NAME" -C "$BUILD/classes" .
    echo "  fertig: build/$JAR_NAME"
}

if [[ "${1:-}" == "--resources" ]]; then
    check_writable
    copy_resources
    echo "Fertig. Templates gelten ab dem nächsten Export, System-Prompts ab dem nächsten neuen Chat."
    exit 0
fi

build_jar
check_writable
remove_legacy
echo "Aktualisiere Plugin in $PLUGIN_DIR"
if [[ -f "$PLUGIN_DIR/$JAR_NAME" ]]; then
    cp "$PLUGIN_DIR/$JAR_NAME" "$PLUGIN_DIR/$JAR_NAME.bak"
    echo "  alte JAR gesichert als $JAR_NAME.bak"
fi
install_file "$BUILD/$JAR_NAME" "$PLUGIN_DIR/$JAR_NAME"
install_file "$REPO/plugin.xml" "$PLUGIN_DIR/plugin.xml"
copy_resources

# Läuft CATIA? = ein Java-Prozess, der aus dem CATIA-Ordner gestartet wurde
catia_running() {
    local pid exe cmd
    for pid in $(pgrep java 2>/dev/null); do
        exe="$(readlink "/proc/$pid/exe" 2>/dev/null)" || continue
        [[ "$(basename "$exe")" == java ]] || continue
        cmd="$(tr '\0' ' ' < "/proc/$pid/cmdline" 2>/dev/null)"
        [[ "$exe" == "$CATIA_HOME"/* || "$cmd" == *"$CATIA_HOME"* ]] && return 0
    done
    return 1
}

if catia_running; then
    echo "Fertig. CATIA läuft noch – jetzt neu starten, damit der neue Java-Code geladen wird."
else
    echo "Fertig. Beim nächsten Start von CATIA ist die neue Version aktiv."
fi
echo "Kontrolle in CATIA: Window -> Notification Window zeigt \"Plugin loaded (version ...)\"."
