package de.hm.sysmlaiqa.api;

/**
 * Änderungsszenario einer Impact-Analyse (US_08): welches Element ändert sich, wie, und optional der neue Wert.
 *
 * - SYS-REQ_US_08_01: {@link #elementId} kommt aus der CATIA-Selektion (oder wird von Hand eingetragen)
 * - SYS-REQ_US_08_02: {@link #changeType} aus {@link #CHANGE_TYPES}, {@link #newValue} optional
 * - SYS-REQ_US_08_03: {@link #toMessage()} ist genau der Text, der in der Anfrage steht (Show request, Protokoll)
 *
 * Die Kennung hat die Form des Exports: SysML v1 = CATIA-Element-ID, SysML v2 = qualifizierter Name.
 */
public class ChangeScenario {

    public static final String REQUIREMENT_TEXT_CHANGED = "Requirement text changed";
    public static final String ELEMENT_DELETED = "Element deleted";
    public static final String ATTRIBUTE_VALUE_CHANGED = "Attribute value changed";

    /** Wählbare Änderungsarten (SYS-REQ_US_08_02: mindestens diese drei). */
    public static final String[] CHANGE_TYPES = {REQUIREMENT_TEXT_CHANGED, ELEMENT_DELETED, ATTRIBUTE_VALUE_CHANGED};

    public String elementId = "";
    public String elementName = "";
    public String elementType = "";
    public String changeType = REQUIREMENT_TEXT_CHANGED;
    /** Optional; leer = nicht angegeben. */
    public String newValue = "";

    public boolean hasElement() {
        return elementId != null && !elementId.isBlank();
    }

    public boolean hasNewValue() {
        return newValue != null && !newValue.isBlank();
    }

    /** Abschnitt der Anfrage, wie er an das LLM geht. */
    public String toMessage() {
        StringBuilder sb = new StringBuilder("# Change scenario\n");
        sb.append("Changed element: ").append(elementId);
        if (!elementName.isBlank() || !elementType.isBlank()) {
            sb.append(" (");
            if (!elementName.isBlank()) sb.append("name: ").append(elementName);
            if (!elementName.isBlank() && !elementType.isBlank()) sb.append(", ");
            if (!elementType.isBlank()) sb.append("type: ").append(elementType);
            sb.append(')');
        }
        sb.append("\nType of change: ").append(changeType);
        sb.append("\nNew value: ").append(hasNewValue() ? newValue.trim() : "(not given)");
        return sb.toString();
    }

    /** Einzeilige Kurzform für Chat und CSV. */
    public String summary() {
        return elementId + (elementName.isBlank() ? "" : " (" + elementName + ")") + " · " + changeType
                + (hasNewValue() ? " · new value: " + newValue.trim() : "");
    }
}
