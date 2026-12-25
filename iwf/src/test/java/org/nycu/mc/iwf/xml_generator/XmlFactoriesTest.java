package org.nycu.mc.iwf.xml_generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.StringReader;

import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

class XmlFactoriesTest {

    @Test
    void parserRejectsDoctypeButAcceptsNormalXml() throws Exception {
        assertEquals("a", XmlFactories.parser().newDocumentBuilder()
                .parse(new InputSource(new StringReader("<a>1</a>"))).getDocumentElement().getTagName());
        assertThrows(SAXException.class, () -> XmlFactories.parser().newDocumentBuilder()
                .parse(new InputSource(new StringReader("<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///nope\">]><a>&x;</a>"))));
    }
}
