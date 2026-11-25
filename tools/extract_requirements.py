#!/usr/bin/env python3
"""Liest die Anforderungen aus dem CATIA-Modell (.mdzip) und schreibt
docs/requirements/REQUIREMENTS.md.

Nur Python-Standardbibliothek. Aufruf (aus dem Repo-Wurzelverzeichnis):

    python3 tools/extract_requirements.py [MODELL.mdzip] [AUSGABE.md]

Die .mdzip-Datei wird nur gelesen, nie verändert.
"""
import re
import sys
import zipfile
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
DEFAULT_MODEL = REPO / "Catia_Model" / "AI-based-Impact-Analysis-in-MBSE.mdzip"
DEFAULT_OUT = REPO / "docs" / "requirements" / "REQUIREMENTS.md"
MODEL_ENTRY = "com.nomagic.magicdraw.uml_model.model"

XMI = "http://www.omg.org/spec/XMI/20131001"
UML = "http://www.omg.org/spec/UML/20131001"
SYSML = "http://www.omg.org/spec/SysML/20181001/SysML"
X_ID, X_TYPE, X_IDREF = f"{{{XMI}}}id", f"{{{XMI}}}type", f"{{{XMI}}}idref"

REQ_KINDS = {"Requirement", "extendedRequirement"}
REL_KINDS = {"DeriveReqt", "Satisfy", "Refine", "Trace", "Verify", "Copy"}
# Sollwerte für die Plausibilitätsprüfung (Stand 18.11.2026)
EXPECTED = {"Requirement": 29, "extendedRequirement": 34, "DeriveReqt": 62, "criteria": 34}


def text_of(el, name):
    """Wert eines Stereotyp-Attributs: als XML-Attribut oder Kind-Element."""
    if el.get(name) is not None:
        return el.get(name)
    vals = [c.text or "" for c in el if c.tag == name]
    return ", ".join(v.strip() for v in vals if v.strip()) or None


def refs_of(el, name):
    out = []
    if el.get(name):
        out += el.get(name).split()
    for c in el:
        if c.tag == name:
            out += [c.get(X_IDREF)] if c.get(X_IDREF) else (c.text or "").split()
    return [r for r in out if r]


def load(model_path):
    with zipfile.ZipFile(model_path) as z:
        root = ET.fromstring(z.read(MODEL_ENTRY))

    # Paketbaum: id -> (Element, Pfad)
    elements, path = {}, {}

    def walk(el, trail):
        eid = el.get(X_ID)
        name = (el.get("name") or "").strip()
        if eid:
            elements[eid] = el
            path[eid] = trail
        for c in el:
            if c.tag in ("packagedElement",) or c.tag == f"{{{UML}}}Model":
                walk(c, trail + ([name] if name and el.get(X_TYPE) in ("uml:Package", "uml:Model") else []))

    for model in root.iter(f"{{{UML}}}Model"):
        walk(model, [])

    reqs, rels, unknown = {}, [], defaultdict(int)
    abstractions = {eid: el for eid, el in elements.items() if el.get(X_TYPE) == "uml:Abstraction"}
    stereo_of_abs = {}

    for st in root:
        if not st.tag.startswith(f"{{{SYSML}}}"):
            continue
        kind = st.tag.split("}")[1]
        if kind in REQ_KINDS:
            cls = elements.get(st.get("base_Class"))
            if cls is None:
                continue
            reqs[cls.get(X_ID)] = {
                "kind": kind,
                "name": (cls.get("name") or "").strip(),
                "id": text_of(st, "Id"),
                "text": text_of(st, "Text"),
                "verifyMethod": text_of(st, "verifyMethod"),
                "source": text_of(st, "source"),
                "package": "/".join(path.get(cls.get(X_ID), [])),
                "criteria": [(c.get("body") or "").strip() for c in cls if c.tag == "ownedComment"],
            }
        elif st.get("base_Abstraction"):
            stereo_of_abs[st.get("base_Abstraction")] = kind

    for aid, ab in abstractions.items():
        kind = stereo_of_abs.get(aid, "uml:Abstraction (ohne Stereotyp)")
        client = [c.get(X_IDREF) for c in ab if c.tag == "client"]
        supplier = [c.get(X_IDREF) for c in ab if c.tag == "supplier"]
        if kind not in REL_KINDS:
            unknown[kind] += 1
        for c in client:
            for s in supplier:
                rels.append((kind, c, s))
    return reqs, rels, unknown, elements


def label(eid, reqs, elements):
    if eid in reqs:
        return reqs[eid]["name"]
    el = elements.get(eid)
    return (el.get("name") or eid).strip() if el is not None else eid


def main():
    model = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_MODEL
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else DEFAULT_OUT
    reqs, rels, unknown, elements = load(model)

    parents, children = defaultdict(list), defaultdict(list)
    for kind, c, s in rels:
        parents[c].append((kind, s))
        children[s].append((kind, c))

    counts = defaultdict(int)
    for r in reqs.values():
        counts[r["kind"]] += 1
    rel_counts = defaultdict(int)
    for kind, _, _ in rels:
        rel_counts[kind] += 1
    n_crit = sum(len(r["criteria"]) for r in reqs.values())
    orphans = sorted(reqs[e]["name"] for e in reqs if not parents[e] and not children[e])

    open_points = []
    for e, r in reqs.items():
        for where, txt in [("Text", r["text"])] + [("Akzeptanzkriterium", c) for c in r["criteria"]]:
            for m in re.finditer(r"[^\s,;()]*[\d\w%]\s*[^\s,;()]*\*", txt or ""):
                open_points.append((r["name"], where, m.group(0).strip()))

    name = lambda e: label(e, reqs, elements)
    L = ["# Anforderungen (aus dem CATIA-Modell)", "",
         f"> Automatisch erzeugt von `tools/extract_requirements.py` aus `{model.name}`. "
         "Nicht von Hand bearbeiten – bei Modelländerungen das Skript erneut ausführen.", "",
         f"- Anforderungen: {len(reqs)} ({counts['Requirement']} `Requirement`, "
         f"{counts['extendedRequirement']} `extendedRequirement`)",
         "- Beziehungen: " + ", ".join(f"{v}× `{k}`" for k, v in sorted(rel_counts.items())),
         f"- Akzeptanzkriterien: {n_crit}", ""]

    by_pkg = defaultdict(list)
    for e, r in reqs.items():
        by_pkg[r["package"]].append(e)
    for pkg in sorted(by_pkg):
        L += [f"## {pkg or '(ohne Paket)'}", ""]
        for e in sorted(by_pkg[pkg], key=lambda e: reqs[e]["name"]):
            r = reqs[e]
            L += [f"### {r['name']}", "", f"- **Id:** {r['id'] or '–'}",
                  f"- **Typ:** {r['kind']}", f"- **Text:** {(r['text'] or '–').strip()}"]
            if r["kind"] == "extendedRequirement":
                L += [f"- **verifyMethod:** {r['verifyMethod'] or '–'}", f"- **source:** {r['source'] or '–'}"]
            L.append("- **abgeleitet von:** " + (", ".join(
                f"{name(s)}" + ("" if k == "DeriveReqt" else f" ({k})") for k, s in parents[e]) or "–"))
            L.append("- **abgeleitete Anforderungen:** " + (", ".join(
                f"{name(c)}" + ("" if k == "DeriveReqt" else f" ({k})")
                for k, c in sorted(children[e], key=lambda x: name(x[1]))) or "–"))
            L.append("- **Akzeptanzkriterium:** " + (" / ".join(r["criteria"]) or "–"))
            L.append("")

    L += ["## Trace-Tabelle", "", "| Anforderung | Beziehung | abgeleitet von / Ziel |", "|---|---|---|"]
    for kind, c, s in sorted(rels, key=lambda x: (name(x[1]), name(x[2]))):
        L.append(f"| {name(c)} | {kind} | {name(s)} |")
    L += ["", "## Offene Punkte (`*`-Werte, noch nicht final)", ""]
    if open_points:
        L += ["| Anforderung | Stelle | Wert |", "|---|---|---|"]
        L += [f"| {n} | {w} | `{v}` |" for n, w, v in sorted(open_points)]
    else:
        L.append("Keine.")
    L.append("")

    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(L), encoding="utf-8")

    # Plausibilitätsprüfung
    actual = {"Requirement": counts["Requirement"], "extendedRequirement": counts["extendedRequirement"],
              "DeriveReqt": rel_counts["DeriveReqt"], "criteria": n_crit}
    print(f"{out} geschrieben.")
    for k, v in EXPECTED.items():
        flag = "OK" if actual[k] == v else f"ABWEICHUNG (erwartet {v})"
        print(f"  {k}: {actual[k]}  {flag}")
    for k, v in unknown.items():
        print(f"  WARNUNG: unbekannte Beziehungsart {k}: {v}×")
    if orphans:
        print("  WARNUNG: Anforderungen ohne Beziehung: " + ", ".join(orphans))
    print(f"  offene Punkte (*): {len(open_points)}")


if __name__ == "__main__":
    main()
