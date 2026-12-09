package io.approov.shapes.java_okhttp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ProtectionTest {
    @Test
    public void v1IsApiKeyOnly() {
        Protection p = Protection.of("/v1/shapes", null);
        assertEquals("Protection: API key on, Approov off, Signature off", p.accessibilityLabel());
        assertEquals("API key only. Anyone who copies the key can call the API.", p.sentence);
    }

    @Test
    public void v3AddsApproov() {
        Protection p = Protection.of("/v3/shapes", "valid");
        assertEquals("Protection: API key on, Approov on, Signature off", p.accessibilityLabel());
        assertEquals("Only the genuine app on a safe device gets a shape.", p.sentence);
    }

    @Test
    public void v5BeforeFirstShape() {
        Protection p = Protection.of("/v5/shapes", null);
        assertEquals("Protection: API key on, Approov on, Signature off", p.accessibilityLabel());
        assertEquals("The API also checks request signatures when message signing is on.", p.sentence);
    }

    @Test
    public void v5WithValidSignature() {
        Protection p = Protection.of("/v5/shapes", "valid");
        assertEquals("Protection: API key on, Approov on, Signature on", p.accessibilityLabel());
        assertEquals("Each request is also signed by this app install.", p.sentence);
    }

    @Test
    public void v5WithSigningOff() {
        Protection p = Protection.of("/v5/shapes", "not_required");
        assertFalse(p.signature);
        assertEquals("Message signing is off for this app, so its requests are not signed.", p.sentence);
    }

    @Test
    public void otherPathHidesTheMeter() {
        Protection p = Protection.of("/v2/shapes", null);
        assertFalse(p.isKnown());
        assertNull(p.sentence);
    }
}
