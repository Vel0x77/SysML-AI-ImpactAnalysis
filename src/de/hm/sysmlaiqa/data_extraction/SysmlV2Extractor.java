package de.hm.sysmlaiqa.data_extraction;

import com.nomagic.magicdraw.core.Project;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * SysML-v2-Export direkt aus dem geöffneten SysML-v2-Projekt (ohne Umweg über File → Export To).
 *
 * Drei Umfänge wie beim SysML-v1-Export ({@link DataExtractionService.Scope}):
 * - FULL_MODEL: das ganze Modell (ohne Bibliotheken) – derselbe Text wie CATIAs Export
 * - SELECTION: gewählte Pakete/Elemente, jeweils mit allem, was sie enthalten
 * - FOCUS_NEIGHBOURHOOD: Element + Umgebung nach denselben Regeln wie sysml_partial_export.vm (v1), damit v1 und v2
 *   dieselben Elemente liefern: Inhalt und Besitzer bis zur Beziehungstiefe, Nachbarn bis zur Nachbartiefe,
 *   Beziehungen je Elementart (Struktur / Anforderungen / Verhalten). v2-Konstrukte werden auf ihre Endelemente
 *   abgebildet (satisfy, verify, allocate = Dependency wie in v1; Typisierung = property_type/port_type; Connectors
 *   über ihre Enden).
 *
 * Text: CATIAs Textgenerator erzeugt das ganze Modell mit denselben Optionen wie File → Export To und liefert zu
 * jedem Element seinen Textbereich. Für SELECTION/FOCUS bleiben nur die Bereiche der gesammelten Elemente
 * (Besitzer als Rahmen, damit die Verschachtelung gültig bleibt).
 *
 * Alle Aufrufe per Reflection über den Classloader des SysML-v2-Plugins: plugin.xml braucht keine Abhängigkeit,
 * das Plugin lädt also auch ohne SysML v2. Teile davon (Textgenerator, Textbereiche) sind KEINE dokumentierte
 * CATIA-API und können sich mit einer neuen CATIA-Version ändern; dann bleibt der Weg über File → Export To.
 * Am Modell wird nichts geändert.
 */
public final class SysmlV2Extractor {

    private static final String SYSML2_PLUGIN_ID = "com.dassault_systemes.modeler.magic.sysml";

    /** Kategorien wie im v1-Template (Elementart → verfolgte Beziehungen). */
    private static final Set<String> CAT_A = new HashSet<>(Arrays.asList(
            "PartDefinition", "ItemDefinition", "AttributeDefinition", "ConstraintDefinition"));
    private static final Set<String> CAT_B = new HashSet<>(Arrays.asList(
            "RequirementDefinition", "RequirementUsage", "UseCaseDefinition", "UseCaseUsage",
            "VerificationCaseDefinition", "VerificationCaseUsage"));
    private static final Set<String> CAT_C = new HashSet<>(Arrays.asList(
            "ActionDefinition", "ActionUsage", "PerformActionUsage", "AcceptActionUsage", "SendActionUsage"));

    /** Ergebnis eines Exports. */
    public static final class Result {
        /** SysML-v2-Text, der an die KI geht. */
        public String text = "";
        /** Text des ganzen Modells (zum Vergleich mit dem Ausschnitt). */
        public int wholeModelChars;
        /** Anzahl gesammelter Elemente (bei FULL_MODEL: alle Modellelemente). */
        public int collected;
        /** Zusammenfassung für Anzeige und Protokoll. */
        public String detail = "";
    }

    private final ClassLoader cl;
    private Set<Object> modelElements;
    private final Map<Object, List<Edge>> edges = new IdentityHashMap<>();
    private final Map<Object, Hit> collected = new LinkedHashMap<>();
    private final Set<Object> structuralVisited = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Object> dependencyVisited = Collections.newSetFromMap(new IdentityHashMap<>());

    private static final class Edge {
        final Object from, to;
        final String kind, label;
        Edge(Object from, Object to, String kind, String label) {
            this.from = from; this.to = to; this.kind = kind; this.label = label;
        }
    }

    private static final class Hit {
        final int depth;
        final String source;
        Hit(int depth, String source) { this.depth = depth; this.source = source; }
    }

    private SysmlV2Extractor(ClassLoader cl) {
        this.cl = cl;
    }

    // =========================================================================================
    // Öffentliche Schnittstelle
    // =========================================================================================

    /** true, wenn o ein SysML-v2-Element (KerML) ist. */
    public static boolean isV2Element(Object o) {
        return o != null && isA(o, "Element") && find(o.getClass(), "getElementId", 0) != null;
    }

    /** Die im Containment Tree markierten SysML-v2-Elemente (leer, wenn keine). */
    public static List<Object> treeSelection(Project project) {
        List<Object> out = new ArrayList<>();
        if (project == null) return out;
        try {
            Object browser = project.getBrowser();
            for (String getter : new String[]{"getActiveTree", "getContainmentTree"}) {
                Object tree = browser.getClass().getMethod(getter).invoke(browser);
                if (tree == null) continue;
                Object nodes = tree.getClass().getMethod("getSelectedNodes").invoke(tree);
                if (nodes instanceof Object[]) {
                    for (Object node : (Object[]) nodes) {
                        Object user = node.getClass().getMethod("getUserObject").invoke(node);
                        if (isV2Element(user)) out.add(user);
                    }
                }
                if (!out.isEmpty()) break;
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** Name (getrimmt, leer wenn unbenannt). */
    public static String name(Object el) {
        Object n = call(el, "getName");
        return n == null ? "" : n.toString().trim();
    }

    /** Qualifizierter Name wie im Text (A::B::C), sonst der Name. */
    public static String qualifiedName(Object el) {
        Object q = call(el, "getQualifiedName");
        return q != null && !q.toString().isEmpty() ? q.toString() : name(el);
    }

    /** SysML-v2-Typ, z. B. PartDefinition, RequirementUsage. */
    public static String type(Object el) {
        try {
            Object ec = find(el.getClass(), "eClass", 0).invoke(el);
            return String.valueOf(find(ec.getClass(), "getName", 0).invoke(ec));
        } catch (Throwable t) {
            String n = el.getClass().getSimpleName();
            return n.endsWith("Impl") ? n.substring(0, n.length() - 4) : n;
        }
    }

    /**
     * Qualifizierter Name ohne Anführungszeichen ('02-System'::'Battery Pack' → 02-System::Battery Pack),
     * so wie SysmlV2Reader die Namen aus dem Text liest (ID-Check, Änderungsszenario).
     */
    public static String plainQualifiedName(Object el) {
        String q = qualifiedName(el);
        StringBuilder out = new StringBuilder();
        StringBuilder seg = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (quoted) {
                if (c == '\\' && i + 1 < q.length()) seg.append(q.charAt(++i));
                else if (c == '\'') quoted = false;
                else seg.append(c);
            } else if (c == '\'') {
                quoted = true;
            } else if (c == ':' && i + 1 < q.length() && q.charAt(i + 1) == ':') {
                out.append(seg.toString().trim()).append("::");
                seg.setLength(0);
                i++;
            } else {
                seg.append(c);
            }
        }
        return out.append(seg.toString().trim()).toString();
    }

    /** Wurzel des Nutzermodells (über ein beliebiges SysML-v2-Element oder den Containment Tree); null, wenn keins. */
    public static Object modelRoot(Project project, Object hint) {
        Object anchor = isV2Element(hint) ? hint : null;
        if (anchor == null) {
            List<Object> sel = treeSelection(project);
            if (!sel.isEmpty()) anchor = sel.get(0);
        }
        if (anchor == null) anchor = treeRootElement(project);
        return anchor == null ? null : rootOf(anchor);
    }

    /** Benannte enthaltene Elemente für eine Auswahlliste (ohne Beziehungen, Kommentare, Ansichten). */
    public static List<Object> ownedNamed(Object el) {
        List<Object> out = new ArrayList<>();
        for (Object c : list(call(el, "getOwnedElement"))) {
            if (name(c).isEmpty() || isA(c, "Relationship") || isA(c, "Comment") || isA(c, "ViewUsage")
                    || isA(c, "ViewDefinition")) continue;
            out.add(c);
        }
        return out;
    }

    /** Paket (auch Bibliothekspaket)? */
    public static boolean isPackage(Object el) {
        return isA(el, "Package");
    }

    /** Besitzer eines SysML-v2-Elements (null an der Wurzel). */
    public static Object owner(Object el) {
        return call(el, "getOwner");
    }

    /** Elemente entfernen, deren Besitzer (direkt oder indirekt) ebenfalls gewählt ist. */
    public static List<Object> topLevel(Collection<Object> selection) {
        Set<Object> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(selection);
        List<Object> out = new ArrayList<>();
        for (Object e : selection) {
            boolean nested = false;
            for (Object o = owner(e); o != null; o = owner(o)) if (set.contains(o)) { nested = true; break; }
            if (!nested && !out.contains(e)) out.add(e);
        }
        return out;
    }

    /**
     * Exportiert das SysML-v2-Modell als Text.
     *
     * @param anchor   ein beliebiges SysML-v2-Element des Projekts (z. B. Auswahl); bei FULL_MODEL darf es fehlen,
     *                 wenn im Containment Tree etwas markiert ist
     * @param roots    bei SELECTION: gewählte Pakete/Elemente
     * @param focus    bei FOCUS_NEIGHBOURHOOD: das ausgewählte Element
     */
    public static Result export(Project project, DataExtractionService.Scope scope, Object anchor, List<Object> roots,
                                Object focus, int relationDepth, int siblingDepth) throws Exception {
        if (anchor == null && focus != null) anchor = focus;
        if (anchor == null && roots != null && !roots.isEmpty()) anchor = roots.get(0);
        if (anchor == null) {
            List<Object> sel = treeSelection(project);
            if (!sel.isEmpty()) anchor = sel.get(0);
        }
        if (anchor == null) anchor = treeRootElement(project);
        if (!isV2Element(anchor)) {
            throw new IllegalStateException("No SysML v2 element found. Open a SysML v2 project and select any element "
                    + "in the containment tree.");
        }
        ClassLoader cl = sysml2PluginLoader();
        SysmlV2Extractor x = new SysmlV2Extractor(cl != null ? cl : anchor.getClass().getClassLoader());
        return x.run(scope, anchor, roots, focus, relationDepth, siblingDepth);
    }

    // =========================================================================================
    // Ablauf
    // =========================================================================================

    private Result run(DataExtractionService.Scope scope, Object anchor, List<Object> roots, Object focus,
                       int relDepth, int sibDepth) throws Exception {
        Object root = rootOf(anchor);
        List<Object> all = walk(root);
        modelElements = Collections.newSetFromMap(new IdentityHashMap<>());
        modelElements.addAll(all);

        Generated gen = generate(anchor, root);
        Result r = new Result();
        r.wholeModelChars = gen.text.length();

        if (scope == DataExtractionService.Scope.FULL_MODEL) {
            r.text = gen.text;
            r.collected = all.size();
            r.detail = "whole model (SysML v2, generated from the open project)";
            return r;
        }
        if (gen.ranges.isEmpty()) {
            throw new IllegalStateException("CATIA's text generator returned no element positions – "
                    + "use 'Whole model' or File → Export To → SysML v2 Textual Notation.");
        }
        boolean[] keep = new boolean[gen.text.length()];
        if (scope == DataExtractionService.Scope.SELECTION) {
            List<Object> top = topLevel(roots == null ? Collections.emptyList() : roots);
            for (Object el : top) {
                int[] rg = gen.ranges.get(el);
                if (rg != null) mark(keep, rg[0], rg[1]);
                collected.put(el, new Hit(0, "selection"));
            }
            Set<Object> frames = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Object el : top) for (Object o = owner(el); o != null; o = owner(o)) frames.add(o);
            for (Object f : frames) keepOwnText(keep, gen.ranges, f, false);
            r.collected = top.size();
            StringBuilder names = new StringBuilder();
            for (Object el : top) names.append(names.length() > 0 ? ", " : "").append(label(el));
            r.detail = top.size() + " selected (SysML v2): " + names;
        } else {
            if (focus == null) throw new IllegalStateException("No element selected.");
            for (Object el : all) indexEdges(el);
            structuralVisited.add(focus);
            dependencyVisited.add(focus);
            collected.put(focus, new Hit(0, "center"));
            collectOwned(focus, relDepth, 1);
            collectParents(focus, relDepth, sibDepth, 1);
            collectDependencyLinks(focus, relDepth, 1);
            // Mittelpunkt ganz; alle anderen und ihre Besitzer nur mit eigenen Angaben (wie ein v1-Datensatz)
            Set<Object> own = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Object el : collected.keySet()) {
                int[] rg = gen.ranges.get(el);
                if (rg == null) continue;
                if (el == focus) mark(keep, rg[0], rg[1]);
                else own.add(el);
            }
            for (Object el : new ArrayList<>(collected.keySet())) {
                for (Object o = owner(el); o != null; o = owner(o)) own.add(o);
            }
            for (Object h : own) keepOwnText(keep, gen.ranges, h, true);
            r.collected = collected.size();
            r.detail = "surroundings of " + label(focus) + " (SysML v2) · relation depth " + relDepth
                    + " · neighbour depth " + sibDepth + " · " + collected.size() + " elements";
        }
        r.text = keptLines(gen.text, keep);
        return r;
    }

    /**
     * Behält den eigenen Text eines Elements: Bereich ohne die Bereiche seiner enthaltenen Elemente.
     * Enthaltene Elemente, die selbst gesammelt sind, markieren ihren Bereich selbst.
     * @param ownStatements true: Doku, Gleichungen, eigene satisfy/Dependency-Zeilen bleiben (v1: documentation,
     *                      constraint_equation, outgoing_relations); false: nur Kopf- und Schlusszeile (Rahmen)
     */
    private void keepOwnText(boolean[] keep, Map<Object, int[]> ranges, Object el, boolean ownStatements) {
        int[] range = ranges.get(el);
        if (range == null) return;
        boolean[] mask = new boolean[range[1] - range[0]];
        Arrays.fill(mask, true);
        for (Object child : list(call(el, "getOwnedElement"))) {
            int[] c = ranges.get(child);
            if (c == null || (ownStatements && ownStatement(child))) continue;
            for (int i = Math.max(c[0], range[0]); i < Math.min(c[1], range[1]); i++) mask[i - range[0]] = false;
        }
        for (int i = 0; i < mask.length; i++) if (mask[i]) keep[range[0] + i] = true;
    }

    private boolean ownStatement(Object child) {
        Object owner = owner(child);
        if (isA(child, "Documentation") || isA(child, "Comment")) {
            return owner != null && owner(owner) != null;   // Kommentar am Modell selbst (Autor usw.): wie v1 nicht senden
        }
        if (isA(child, "TextualRepresentation")) return true;          // z. B. Gleichung einer calc def
        if (isA(child, "SatisfyRequirementUsage")) return true;
        if (isA(child, "Dependency")) {
            for (Object c : list(call(child, "getClient"))) if (collected.containsKey(anchorOf(c))) return true;
        }
        return false;
    }

    /** Zeilenweise: eine Zeile bleibt, wenn darin ein behaltenes Nicht-Leerzeichen steht. */
    private static String keptLines(String text, boolean[] keep) {
        StringBuilder out = new StringBuilder();
        int start = 0;
        while (start < text.length()) {
            int end = text.indexOf('\n', start);
            if (end < 0) end = text.length();
            boolean any = false;
            for (int i = start; i < end; i++) if (keep[i] && !Character.isWhitespace(text.charAt(i))) { any = true; break; }
            if (any) out.append(text, start, end).append('\n');
            start = end + 1;
        }
        return out.toString();
    }

    private static void mark(boolean[] keep, int s, int e) {
        for (int i = Math.max(0, s); i < Math.min(keep.length, e); i++) keep[i] = true;
    }

    // =========================================================================================
    // Text: CATIAs Textgenerator (wie File → Export To) und Textbereiche je Element
    // =========================================================================================

    private static final class Generated {
        String text = "";
        final Map<Object, int[]> ranges = new IdentityHashMap<>();
    }

    private Generated generate(Object anchor, Object root) throws Exception {
        Class<?> mep = Class.forName("com.dassault_systemes.modeler.foundation.project.ModelElementProject", true, cl);
        Object mProject = mep.getMethod("getProject", com.nomagic.magicdraw.uml.BaseElement.class).invoke(null, anchor);
        Object roots = Class.forName("com.dassault_systemes.modeler.kerml.model.RootNamespaces", true, cl)
                .getMethod("getAllRoots", mep).invoke(null, mProject);
        Object tp = Class.forName("com.dassault_systemes.modeler.sysml.textual.project.SysMLTextualProjectFactory", true, cl)
                .getMethod("createSysMLTextualProjectModelBased", mep).invoke(null, mProject);
        Object options;
        try {   // dieselben Optionen wie File → Export To (interne Klasse mit verschleiertem Namen)
            options = Class.forName("com.dassault_systemes.modeler.magic.sysml.textual.sysml2b", true, cl)
                    .getMethod("sysml2a", boolean.class).invoke(null, false);
        } catch (Throwable t) {
            options = Class.forName("com.dassault_systemes.modeler.sysml.textual.project.CompilationUnitOptions", true, cl)
                    .getConstructor().newInstance();
        }
        String id = (String) call(root, "getElementId");
        Generated g = new Generated();
        try {
            invoke(tp, "putAll", roots);
            if (invoke(tp, "get", id) == null) invoke(tp, "put", root);
            invoke(invoke(options, "getSysMLTextGeneratorOptions"), "timeout", -1.0d);
            invoke(invoke(tp, "get", id), "setOptions", options);
            String text = (String) invoke(tp, "open", id);
            g.text = text == null ? "" : text;
            Object cu = invoke(tp, "get", id);
            Class<?> rangeType = Class.forName("com.dassault_systemes.modeler.sysml.textual.core.ElementsRanges$RangeType", true, cl);
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object full = Enum.valueOf((Class) rangeType, "FULL");
            for (String getter : new String[]{"getEditedElementsRanges", "getTransientElementsRanges"}) {
                Object er = call(cu, getter);
                if (er == null) continue;
                for (Object el : modelElements) {
                    int[] rg = range(er, el, full);
                    if (rg != null) g.ranges.put(el, rg);
                }
                if (!g.ranges.isEmpty()) break;
                // sonst über die Kopie des Modells (gleiche elementId)
                Object copyRoot = call(cu, getter.equals("getEditedElementsRanges") ? "getEditedRootNs" : "getTransientRootNs");
                if (copyRoot == null) continue;
                Map<String, Object> copies = new HashMap<>();
                for (Object c : walk(copyRoot)) {
                    Object cid = call(c, "getElementId");
                    if (cid != null) copies.put(cid.toString(), c);
                }
                for (Object el : modelElements) {
                    Object c = copies.get(String.valueOf(call(el, "getElementId")));
                    int[] rg = c == null ? null : range(er, c, full);
                    if (rg != null) g.ranges.put(el, rg);
                }
                if (!g.ranges.isEmpty()) break;
            }
        } finally {
            try { invoke(tp, "close", id); } catch (Throwable ignored) { }
            try { invoke(tp, "dispose"); } catch (Throwable ignored) { }
        }
        return g;
    }

    private static int[] range(Object elementsRanges, Object el, Object full) {
        try {
            Object rr = find(elementsRanges.getClass(), "getRange", 2).invoke(elementsRanges, el, full);
            if (rr == null) return null;
            int s = ((Number) invoke(rr, "getStartIndex")).intValue();
            int e = ((Number) invoke(rr, "getEndIndex")).intValue();
            return s >= 0 && e > s ? new int[]{s, e} : null;
        } catch (Throwable t) {
            return null;
        }
    }

    // =========================================================================================
    // Beziehungsindex: v2-Konstrukte → Kanten zwischen benannten Modellelementen
    // =========================================================================================

    private void indexEdges(Object el) {
        String t = type(el);
        if (isA(el, "Dependency")) {
            for (Object c : list(call(el, "getClient")))
                for (Object s : list(call(el, "getSupplier"))) edge(anchorOf(c), anchorOf(s), "dependency", "dependency");
        } else if (t.equals("SatisfyRequirementUsage")) {
            Object req = anchorOf(call(el, "getSatisfiedRequirement"));
            Object by = anchorOf(call(el, "getSatisfyingFeature"));
            if (by == null || by == req || !modelElements.contains(by)) by = namedOwner(el);
            edge(by, req, "dependency", "satisfy");
        } else if (t.equals("RequirementVerificationMembership")) {
            Object req = anchorOf(call(el, "getVerifiedRequirement"));
            Object ver = null;
            for (Object o = owner(el); o != null; o = owner(o)) {
                if (type(o).startsWith("VerificationCase")) { ver = o; break; }
            }
            edge(ver != null ? ver : namedOwner(el), req, "dependency", "verify");
        } else if (isA(el, "AllocationUsage")) {
            List<Object> ends = anchors(call(el, "getRelatedFeature"));
            for (int i = 1; i < ends.size(); i++) edge(ends.get(0), ends.get(i), "dependency", "allocate");
        } else if (isA(el, "Connector")) {
            Object owner = namedOwner(el);
            boolean inAction = owner != null && (isA(owner, "ActionUsage") || isA(owner, "ActionDefinition"))
                    && !isA(owner, "StateUsage") && !isA(owner, "StateDefinition");
            String kind = isA(el, "Succession") || (inAction && isA(el, "FlowUsage")) ? "activity_flow" : "connector";
            Object src = anchorOf(call(el, "getSourceFeature"));
            for (Object tgt : anchors(call(el, "getTargetFeature"))) {
                if ("activity_flow".equals(kind)) edge(src, tgt, kind, type(el));
                else { edge(owner, src, kind, type(el)); edge(owner, tgt, kind, type(el)); }
            }
        } else if (t.equals("TransitionUsage")) {
            edge(anchorOf(call(el, "getSource")), anchorOf(call(el, "getTarget")), "transition", "transition");
        } else if (isA(el, "Association")) {
            List<Object> src = anchors(call(el, "getSource")), tgt = anchors(call(el, "getTarget"));
            for (Object s : src) for (Object g : tgt) edge(s, g, t.equals("FlowDefinition") ? "flow_definition" : "association", t);
        } else if (t.equals("Subclassification")) {
            edge(anchorOf(call(el, "getSpecific")), anchorOf(call(el, "getGeneral")), "generalization", "specializes");
        } else if (t.equals("FeatureTyping")) {
            Object f = call(el, "getTypedFeature");
            Object type = anchorOf(call(el, "getType"));
            Object owner = f == null ? null : owner(f);
            if (f != null && owner != null && isA(owner, "Definition") && !isA(f, "StateUsage")) {   // v1: Zustandsautomat ist keine Property
                edge(owner, type, isA(f, "PortUsage") ? "port_type" : "property_type", "typed by");
            }
            if (f != null && isA(f, "ActionUsage") && !name(f).isEmpty()) edge(f, type, "behavior_call", "action typed by");
        } else if (t.equals("PerformActionUsage")) {
            Object performed = anchorOf(call(el, "getPerformedAction"));
            edge(name(el).isEmpty() ? namedOwner(el) : el, performed, "behavior_call", "perform");
        }
    }

    private void edge(Object from, Object to, String kind, String label) {
        if (from == null || to == null || from == to) return;
        if (!modelElements.contains(from) || !modelElements.contains(to)) return;   // Bibliotheken auslassen
        Edge e = new Edge(from, to, kind, label);
        edges.computeIfAbsent(from, k -> new ArrayList<>()).add(e);
        edges.computeIfAbsent(to, k -> new ArrayList<>()).add(e);
    }

    /** Feature → das benannte Element, für das es steht (Feature-Kette, Referenz, sonst benannter Besitzer). */
    private Object anchorOf(Object el) {
        for (int guard = 0; el != null && guard < 20; guard++) {
            List<?> chain = list(call(el, "getChainingFeature"));
            if (!chain.isEmpty()) { el = chain.get(chain.size() - 1); continue; }
            boolean connectorEnd = isA(owner(el), "Connector");
            if (!name(el).isEmpty() && !connectorEnd) return el;
            Object ref = call(el, "getOwnedReferenceSubsetting");
            Object target = ref == null ? null : call(ref, "getReferencedFeature");
            if (target != null && target != el) { el = target; continue; }
            if (!name(el).isEmpty()) return el;
            return namedOwner(el);
        }
        return el;
    }

    private List<Object> anchors(Object l) {
        List<Object> out = new ArrayList<>();
        for (Object o : list(l)) { Object a = anchorOf(o); if (a != null) out.add(a); }
        return out;
    }

    private static Object namedOwner(Object el) {
        for (Object o = owner(el); o != null; o = owner(o)) if (!name(o).isEmpty()) return o;
        return null;
    }

    // =========================================================================================
    // Umgebung sammeln – Regeln aus sysml_partial_export.vm
    // =========================================================================================

    private void collectOwned(Object el, int maxDepth, int depth) {
        if (depth > maxDepth) return;
        for (Object child : list(call(el, "getOwnedElement"))) {
            if (structuralVisited.add(child)) {
                collected.put(child, new Hit(depth, "owned_element"));
                collectOwned(child, maxDepth, depth + 1);
            }
        }
    }

    private void collectParents(Object el, int maxDepth, int sibDepth, int depth) {
        if (depth > maxDepth) return;
        Object parent = owner(el);
        if (parent == null || !structuralVisited.add(parent)) return;
        collected.put(parent, new Hit(depth, "parent_hierarchy"));
        if (depth <= sibDepth) {
            for (Object sib : list(call(parent, "getOwnedElement"))) {
                if (sib != el && structuralVisited.add(sib)) collected.put(sib, new Hit(depth, "sibling_via_parent"));
            }
        }
        collectParents(parent, maxDepth, sibDepth, depth + 1);
    }

    private void collectDependencyLinks(Object el, int maxDepth, int depth) {
        if (depth > maxDepth) return;
        String cat = category(el);
        Set<String> follow;
        switch (cat) {
            case "A": follow = new HashSet<>(Arrays.asList("dependency", "association", "generalization",
                    "property_type", "port_type", "connector")); break;
            case "B": follow = new HashSet<>(Arrays.asList("dependency", "generalization")); break;
            case "C": follow = new HashSet<>(Arrays.asList("dependency", "activity", "behavior_call"));
                if (type(el).equals("ActionDefinition")) follow.add("generalization");
                break;
            default: follow = Collections.emptySet();
        }
        for (Edge e : edges.getOrDefault(el, Collections.emptyList())) {
            boolean out = e.from == el;
            Object other = out ? e.to : e.from;
            boolean ok = follow.contains(e.kind)
                    // nur ausgehend wie in v1: Typen von Properties/Ports, Connector-Enden, Aufrufe
                    && (out || e.kind.equals("dependency") || e.kind.equals("generalization") || e.kind.equals("association"));
            if (!ok || !dependencyVisited.add(other)) continue;
            String source = e.kind.equals("dependency") ? e.label + (out ? "_outgoing" : "_incoming")
                    : e.kind.equals("generalization") ? (out ? "generalization_super" : "generalization_sub") : e.kind;
            collected.put(other, new Hit(depth, source));   // wie v1: put überschreibt den früheren Eintrag
            if (!e.kind.equals("connector")) collectDependencyLinks(other, maxDepth, depth + 1);   // Connector-Enden: v1 ohne Rekursion
        }
        // Kategorie C: Knoten der Aktivität und Flüsse zwischen ihnen (v1: activity_node / activity_flow_*)
        if ("C".equals(cat)) {
            for (Object node : list(call(el, "getOwnedElement"))) {
                if (!isA(node, "ActionUsage") || isA(node, "TransitionUsage")) continue;
                if (dependencyVisited.add(node)) collected.put(node, new Hit(depth, "activity_node"));
                for (Edge e : edges.getOrDefault(node, Collections.emptyList())) {
                    if (!e.kind.equals("activity_flow")) continue;
                    Object other = e.from == node ? e.to : e.from;
                    if (!dependencyVisited.add(other)) continue;
                    collected.put(other, new Hit(depth, e.from == node ? "activity_flow_target" : "activity_flow_source"));
                    collectDependencyLinks(other, maxDepth, depth + 1);
                }
            }
        }
    }

    private static String category(Object el) {
        String t = type(el);
        return CAT_A.contains(t) ? "A" : CAT_B.contains(t) ? "B" : CAT_C.contains(t) ? "C" : "-";
    }

    // =========================================================================================
    // Hilfen
    // =========================================================================================

    private static Object rootOf(Object el) {
        Object root = el;
        for (Object o = owner(el); o != null; o = owner(o)) root = o;
        return root;
    }

    /** Ein SysML-v2-Element aus dem Containment Tree, auch ohne Auswahl (Wurzel oder deren Kinder). */
    private static Object treeRootElement(Project project) {
        try {
            Object browser = project.getBrowser();
            Object tree = browser.getClass().getMethod("getContainmentTree").invoke(browser);
            Object rootNode = tree.getClass().getMethod("getRootNode").invoke(tree);
            ArrayDeque<Object> q = new ArrayDeque<>();
            q.add(rootNode);
            for (int n = 0; !q.isEmpty() && n < 200; n++) {
                Object node = q.poll();
                if (!(node instanceof javax.swing.tree.TreeNode)) continue;
                Object user = node instanceof javax.swing.tree.DefaultMutableTreeNode
                        ? ((javax.swing.tree.DefaultMutableTreeNode) node).getUserObject() : null;
                if (isV2Element(user)) return user;
                javax.swing.tree.TreeNode tn = (javax.swing.tree.TreeNode) node;
                for (int i = 0; i < tn.getChildCount(); i++) q.add(tn.getChildAt(i));
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /** Besitzbaum: Element → besessene Beziehungen → deren besessene Elemente. */
    private static List<Object> walk(Object start) {
        List<Object> out = new ArrayList<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            Object el = stack.pop();
            if (el == null || !seen.add(el)) continue;
            out.add(el);
            for (Object c : list(call(el, "getOwnedRelatedElement"))) stack.push(c);
            for (Object rel : list(call(el, "getOwnedRelationship"))) stack.push(rel);
        }
        return out;
    }

    private static String label(Object o) {
        if (o == null) return "-";
        String q = qualifiedName(o);
        return q.isEmpty() ? "<unnamed " + type(o) + ">" : q;
    }

    private static final Map<Object, Set<String>> TYPE_CACHE = Collections.synchronizedMap(new IdentityHashMap<>());

    /** Ist o vom EMF-Typ name oder einem Untertyp davon? */
    private static boolean isA(Object o, String name) {
        if (o == null) return false;
        try {
            Method ecm = find(o.getClass(), "eClass", 0);
            if (ecm == null) return false;
            Object ec = ecm.invoke(o);
            Set<String> names = TYPE_CACHE.get(ec);
            if (names == null) {
                names = new HashSet<>();
                names.add(String.valueOf(find(ec.getClass(), "getName", 0).invoke(ec)));
                for (Object st : list(find(ec.getClass(), "getEAllSuperTypes", 0).invoke(ec))) {
                    names.add(String.valueOf(find(st.getClass(), "getName", 0).invoke(st)));
                }
                TYPE_CACHE.put(ec, names);
            }
            return names.contains(name);
        } catch (Throwable t) {
            return false;
        }
    }

    private static final Map<String, Method> METHODS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Method NONE;
    static {
        try {
            NONE = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** Öffentliche Methode über öffentliche Klassen/Interfaces suchen (Implementierungsklassen sind oft nicht öffentlich). */
    private static Method find(Class<?> c, String name, int params) {
        String key = c.getName() + "#" + name + "/" + params;
        Method cached = METHODS.get(key);
        if (cached != null) return cached == NONE ? null : cached;
        Method found = null;
        ArrayDeque<Class<?>> q = new ArrayDeque<>();
        Set<Class<?>> seen = new HashSet<>();
        q.add(c);
        while (!q.isEmpty() && found == null) {
            Class<?> k = q.poll();
            if (k == null || !seen.add(k)) continue;
            if (Modifier.isPublic(k.getModifiers())) {
                for (Method m : k.getMethods()) {
                    if (m.getName().equals(name) && m.getParameterCount() == params
                            && Modifier.isPublic(m.getDeclaringClass().getModifiers())) { found = m; break; }
                }
            }
            q.addAll(Arrays.asList(k.getInterfaces()));
            if (k.getSuperclass() != null) q.add(k.getSuperclass());
        }
        METHODS.put(key, found == null ? NONE : found);
        return found;
    }

    private static Object call(Object target, String method) {
        if (target == null) return null;
        try {
            Method m = find(target.getClass(), method, 0);
            return m == null ? null : m.invoke(target);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object invoke(Object target, String method, Object... args) throws Exception {
        Method m = find(target.getClass(), method, args.length);
        if (m == null) throw new NoSuchMethodException(target.getClass().getName() + "." + method);
        return m.invoke(target, args);
    }

    private static List<?> list(Object o) {
        if (o instanceof List) return (List<?>) o;
        if (o instanceof Collection) return new ArrayList<>((Collection<?>) o);
        return Collections.emptyList();
    }

    private static ClassLoader sysml2PluginLoader() {
        try {
            for (com.nomagic.magicdraw.plugins.Plugin p : com.nomagic.magicdraw.plugins.PluginUtils.getPlugins()) {
                if (p.getDescriptor() != null && SYSML2_PLUGIN_ID.equals(p.getDescriptor().getID())) {
                    return p.getClass().getClassLoader();
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }
}
