package org.nycu.mc.iwf.proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SymmetricIdentityTest {

    @Test
    void packetMatchesTheAgreedVector() {
        StringBuilder hex = new StringBuilder();
        for (byte b : SymmetricIdentity.packet(0x12345678, "sip:test1@example.com")) hex.append(String.format("%02X ", b));
        assertEquals("88 CC 00 24 12 34 56 78 4D 43 50 54 06 15 73 69 70 3A 74 65 73 74 31 40 65 78 61 6D 70 6C 65 2E 63 6F 6D 00",
                hex.toString().trim());
    }

    @Test
    void lengthIsAlwaysAMultipleOfFour() {
        for (String id : new String[] {"sip:a@b", "sip:ab@b", "sip:abc@b", "sip:abcd@b", "sip:王@b"}) {
            byte[] p = SymmetricIdentity.packet(1, id);
            assertEquals(0, p.length % 4);
            assertEquals(p.length, (p[2] & 0xff) << 8 | p[3] & 0xff);
        }
    }
}
