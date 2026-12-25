package mcdataservice;


import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** 解析 MCData 的 multipart 本文，取出 payload、signalling、info、resource 各段 XML。boundary 固定為 boundary1。 */
public class McdataMultipartParser {
    private final Map<String, Document> partDocs = new HashMap<>();

    public McdataMultipartParser(String xmlContext) throws Exception {
        String boundary = "--boundary1"; // 可能需要從 Header 取得
        String[] parts = xmlContext.split(boundary);

        DocumentBuilderFactory factory = org.nycu.mc.iwf.xml_generator.XmlFactories.parser();
        DocumentBuilder builder = factory.newDocumentBuilder();

        for (String part : parts) {
            if (part.contains("Content-Type: application/vnd.3gpp.mcdata-payload")) {
                partDocs.put("payload", parseXml(part, builder));
            } else if (part.contains("Content-Type: application/vnd.3gpp.mcdata-signalling")) {
                partDocs.put("signalling", parseXml(part, builder));
            } else if (part.contains("Content-Type: application/vnd.3gpp.mcdata-info")) {
//            	System.out.println("[]info"+part);
                partDocs.put("info", parseXml(part, builder));
            } else if (part.contains("Content-Type: application/resource-lists+xml")) {
                partDocs.put("resource", parseXml(part, builder));
            }
        }
    }

    private Document parseXml(String part, DocumentBuilder builder) throws Exception {
        int xmlStart = part.indexOf("<?xml");
        if (xmlStart != -1) {
            String xml = part.substring(xmlStart).trim();
            return builder.parse(new InputSource(new StringReader(xml)));
        }
        return null;
    }
    
    public String getEntryUri() {
        Document doc = partDocs.get("resource");
        if (doc == null) return null;
        NodeList entries = doc.getElementsByTagName("entry");
        if (entries.getLength() > 0) {
            Element entry = (Element) entries.item(0);
            return entry.getAttribute("uri");
        }
        return null;
    }

    public String getPayloadData() {
        return getTagValue("data", partDocs.get("payload"));
    }

    public String getConversationId() {
        return getTagValue("conversationID", partDocs.get("signalling"));
    }

    public String getGroupUri() {
        Document doc = partDocs.get("info");
        if (doc == null) return null;

        NodeList requestUriNodes = doc.getElementsByTagName("mcdata-request-uri");
        for (int i = 0; i < requestUriNodes.getLength(); i++) {
            Element requestUriElem = (Element) requestUriNodes.item(i);
            NodeList mcdataUriNodes = requestUriElem.getElementsByTagName("mcdataURI");
            if (mcdataUriNodes.getLength() > 0) {
                return mcdataUriNodes.item(0).getTextContent();
            }
        }
        return null;
    }


    private String getTagValue(String tagName, Document doc) {
        if (doc == null) return null;
        NodeList nodes = doc.getElementsByTagName(tagName);
        return nodes.getLength() > 0 ? nodes.item(0).getTextContent() : null;
    }

	public String getContenttype() {
		return getTagValue("content-type", partDocs.get("payload"));
	}

	public String getSenderid() {
		return getTagValue("sendermcdatauserID", partDocs.get("signalling"));
	}

	public String getReuest_type() {
		return getTagValue("request-type", partDocs.get("info"));
	}
	
	public String getreceiver() {
	    String uri = getEntryUri(); // 例如 sip:LMRRO1@140.113.110.221
	    if (uri == null || !uri.startsWith("sip:")) return null;

	    // 移除 "sip:"，然後 split "@"
	    String withoutSip = uri.substring(4); // 去掉前綴 sip:
	    String[] parts = withoutSip.split("@");
	    return parts.length > 0 ? parts[0] : null; // 回傳使用者名稱部分
	}
}
