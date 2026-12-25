package org.nycu.mc.iwf.xml;

import java.io.ByteArrayOutputStream;

import org.xml.sax.SAXException;

/** 把 {@link ResourceList} 轉成 XML。 */
public class ResourceListXmlBuilder {
    private ResourceList resourceList;
    private XMLBuilder xmlBuilder;
    private String encode;

    public ResourceListXmlBuilder(String encode, ResourceList resourceList) {
        this.encode = encode;
        this.xmlBuilder = new XMLBuilder();
        this.resourceList = resourceList;
    }

    public ByteArrayOutputStream build() throws SAXException {
        this.xmlBuilder.setOutputProperty("encoding", this.encode);
        AttributeMap resourceListAttributeMap = new AttributeMap();
        for (String str : this.resourceList.getXmlnsCpList()) {
            resourceListAttributeMap.addAttribute("", "", "xmlns:cp", "String", str);
        }
        for (String str : this.resourceList.getXmlnsList()) {
            resourceListAttributeMap.addAttribute("", "", "xmlns", "String", str);
        }
        this.xmlBuilder.startElement("", "", "resource-lists", resourceListAttributeMap);
        this.xmlBuilder.startElement("", "", "list");
        for (String uri : this.resourceList.getEntryList()) {
            AttributeMap entryAttr = new AttributeMap();
            entryAttr.addAttribute("", "", "uri", "String", uri);
            entryAttr.addAttribute("", "", "cp:copyControl", "String", this.resourceList.getCpMap().get(uri));
            this.xmlBuilder.startElement("", "", "entry", entryAttr);
            this.xmlBuilder.endElement("", "", "entry");
        }
        this.xmlBuilder.endElement("", "", "list");
        this.xmlBuilder.endElement("", "", "resource-lists");
        return this.xmlBuilder.build();
    }
}


