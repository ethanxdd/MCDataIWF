package org.nycu.mc.iwf.main;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

class ConfigLoaderTest {

    /** 欄位不足的行略過，不影響其他使用者 */
    @Test
    void shortLineIsSkipped() throws Exception {
        Path f = Files.createTempFile("iwf-config", ".txt");
        try {
            Files.write(f, Arrays.asList("# comment", "", "a,x,127.0.0.2", "b, x, 127.0.0.2, 127.0.0.1, 127.0.0.3, 7"));
            ConfigLoader c = new ConfigLoader(f.toString());
            assertEquals(1, c.getUsers().size());
            assertEquals("b", c.getUsers().get(0).getDisplayName());
            assertEquals("7", c.getUsers().get(0).getDeviceId());
            assertEquals("127.0.0.3", c.getRadioServerIp());
        } finally {
            Files.delete(f);
        }
    }
}
