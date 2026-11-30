# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is
## Goal of this fork

This fork adapts the plugin for **AI-based impact analysis**: when a requirement changes, which other requirements and model elements are affected, and how reliably can an LLM detect these dependencies (explicit traces as well as implicit ones)? The existing Q&A/evaluation features stay, but new work serves this goal.

## Requirements model (source of truth for what to build)

`Catia_Model/AI-based-Impact-Analysis-in-MBSE.mdzip` – edited only by the user in CATIA. **Never modify `.mdzip` files.**

### How to read it
- A `.mdzip` is a ZIP archive. The model is the XMI file `com.nomagic.magicdraw.uml_model.model` inside it (namespaces: `xmi`/`uml` = `http://www.omg.org/spec/XMI|UML/20131001`, `sysml` = `http://www.omg.org/spec/SysML/20181001/SysML`). All other files in the archive (`proxy.local__*`, project options, `Binaries.properties`) are standard profiles and settings – ignore them.
- **Requirements** are the stereotype applications `sysml:Requirement` and `sysml:extendedRequirement` (direct children of the XMI root). Join them via `base_Class` to the `packagedElement xmi:type="uml:Class"` that carries the name and sits in the package tree.
  - Both have `Id` (number as string) and `Text`. `extendedRequirement` additionally has `verifyMethod` (Test / Inspection / Demonstration) and `source` (references to the original requirements list, e.g. `FR9, NFR3`, or `Team`, `Canvas`, `Aufgabenstellung`).
  - Trim names – some have trailing spaces (e.g. `"Vision "`).
- **Relations** are `packagedElement xmi:type="uml:Abstraction"` with `client`/`supplier` children (`xmi:idref`). The stereotype application tells the kind; currently all are `sysml:DeriveReqt` (`base_Abstraction`): **client = derived requirement, supplier = the requirement it is derived from.** Handle `Satisfy`, `Refine`, `Trace`, `Verify`, `Copy` generically as well, and report any relation kind you do not recognise instead of dropping it.
- **Acceptance criteria:** an `ownedComment` owned by a requirement class is its acceptance criterion (`body`). The comment on `Model` itself is only author metadata – ignore it.
- A `*` after a value in a text or criterion (e.g. `2 s*`, `120 s*`, `1 %*`) marks a value that is not final yet. Keep it verbatim and list it under "Open points". The model refers to "Klärungsfragen" that are not part of the model – ask the user instead of guessing.
- Ignore `RequirementTable`, `DiagramTable`, `DiagramInfo` (these are only table views).

### Structure (state 18.11.2026)
```
Model/
  00_SH_Level/                      stakeholder level
    001_Requirements/0001_Vision_Ziele   Vision, Ziel_1 … Ziel_4
    002_UserStories/0002_UserStories     US_01 … US_17
    003_Rahmenbedigungen                 RB_SyS_01 … RB_SyS_07 (constraints)
  01_SYS_Level/011_Requirements          SYS-REQ_US_<us>_<n> (extendedRequirement, testable)
```
Trace chain: `Vision ← Ziel_x ← US_xx / RB_SyS_xx ← SYS-REQ_US_xx_yy`.
Sanity check after every extraction: 63 requirements (29 `Requirement` + 34 `extendedRequirement`), 62 `DeriveReqt`, 34 acceptance criteria, no requirement without a relation. If the numbers change, report the difference to the user (the model may have been edited) instead of silently accepting it.

### Derived files (German, like the other docs; never edit them by hand)
- `tools/extract_requirements.py` – reads the `.mdzip` directly (Python standard library only) and writes the file below. Re-run it whenever the model changes.
- `docs/requirements/REQUIREMENTS.md` – one section per package, requirements sorted by name. Per requirement: name, Id, text, verifyMethod, source, "abgeleitet von", "abgeleitete Anforderungen", acceptance criterion. At the end a trace table (requirement → derived from) and the list of open points (`*` values).

### Gap analysis
`docs/requirements/GAP_ANALYSIS.md` – one row per requirement: status, evidence, notes.
- Status values: **erfüllt / teilweise / offen / nur in CATIA prüfbar**.
- Assess the 34 `SYS-REQ_*` against their acceptance criterion – that criterion decides, not the general wording. Stakeholder requirements (Vision, Ziele, US) get their status from their derived SYS-REQs. `US_17` (documentation) and the `RB_SyS_*` constraints have no SYS-REQ – assess them directly.
- "erfüllt" only with concrete evidence (file + class/method). When the criterion can only be checked by running CATIA (e.g. verifyMethod `Demonstration`, timing, UI behaviour), use "nur in CATIA prüfbar" and write down the manual test step.
- Explicitly flag where the existing plugin contradicts a requirement (e.g. different log format or provider).
- Keep the file up to date whenever a requirement is implemented; reference requirement names (e.g. `SYS-REQ_US_08_02`) in commit messages and in `AENDERUNGEN.md`.

## Working rules

- After every Java change run `./deploy.sh` and fix compile errors yourself. The user restarts CATIA and tests.
- Never run `update.bat` / `update.ps1`: they download `main` of this fork from GitHub, replace the installed plugin with the pushed state and overwrite the local copies of the install scripts (they used to point at the upstream repo `yeser-ch/SysML-AI`). Windows users deploy with `build.bat` (local code) or `update.bat` (latest pushed state); keep both in sync with `deploy.sh`.
- CATIA API: the real libraries are in `$CATIA_HOME/lib` and `$CATIA_HOME/plugins` (path in `deploy.env`). Look up signatures with `javap` instead of guessing.
- You cannot operate CATIA. After each change, tell the user briefly what to check in CATIA (menu entry, dialog, Notification Window).
- Never commit API keys, `deploy.env` or files from the CATIA installation – this repository is public.
