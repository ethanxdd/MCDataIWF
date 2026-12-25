package org.nycu.mc.iwf.xml;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** resource-lists 的內容：INVITE 的對象清單。 */
public class ResourceList {
    public static final String RESOURCE_LISTS = "resource-lists";
    public static final String LIST = "list";
    public static final String ENTRY = "entry";
    public static final String UTF8 = "UTF-8";
    public static final String URI = "uri";
    public static final String COPY_CONTROL = "cp:copyControl";
    public static final String XMLNS = "xmlns";
    public static final String XMLNS_CP = "xmlns:cp";
    private List<String> xmlnsList = new ArrayList<String>();
    private List<String> xmlnsCpList = new ArrayList<String>();
    private List<String> entryList = new ArrayList<String>();
    private Map<String, String> cpMap = new HashMap<String, String>();

    public List<String> getXmlnsCpList() {
        return this.xmlnsCpList;
    }

    public List<String> getXmlnsList() {
        return this.xmlnsList;
    }

    public List<String> getEntryList() {
        return this.entryList;
    }

    public void addXmlns(String xmlns) {
        this.xmlnsList.add(xmlns);
    }

    public void addXmlnsCpList(String xmlnsCp) {
        this.xmlnsCpList.add(xmlnsCp);
    }

    public void addEntry(String entry, String cp) {
        this.entryList.add(entry);
        this.cpMap.put(entry, cp);
    }

    public Map<String, String> getCpMap() {
        return this.cpMap;
    }
}

