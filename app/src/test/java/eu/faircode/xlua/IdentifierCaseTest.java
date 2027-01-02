package eu.faircode.xlua;

import eu.faircode.xlua.utilities.IdentifierCase;
import org.junit.Test;
import java.util.Locale;
import static org.junit.Assert.*;

public class IdentifierCaseTest {
    @Test public void identifierMatchingDoesNotDependOnTurkishDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("com.example.input", IdentifierCase.fold("COM.EXAMPLE.INPUT"));
            assertTrue(IdentifierCase.fold("Identifier").contains(IdentifierCase.fold("ID")));
            assertTrue(IdentifierCase.inCollection("INPUT.DeviceID", "input"));
            assertTrue(IdentifierCase.inCollection("input.DeviceID", "INPUT"));
            assertFalse(IdentifierCase.inCollection("inputExtra.DeviceID", "input"));
            assertTrue(IdentifierCase.isInterceptGroup("INTERCEPT.Location"));
            assertFalse(IdentifierCase.isInterceptGroup("INTERCEPTION.Location"));
            assertEquals("device_id", IdentifierCase.groupResourceSuffix("Device.ID"));
            String query = IdentifierCase.fold("Identifier");
            assertTrue(IdentifierCase.containsFolded("Device Model Identifier", query));
            assertTrue(IdentifierCase.containsFolded("Identifier Inventory", query));
            assertFalse(IdentifierCase.containsFolded(null, query));
            assertFalse(IdentifierCase.containsFolded("Device model", query));
        } finally {
            Locale.setDefault(previous);
        }
    }
}
