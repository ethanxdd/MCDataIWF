package org.nycu.mc.iwf.xml_generator;

import java.io.File;
import java.io.StringWriter;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** 產生 XML 的基底類別，供 affiliation 的 PIDF 使用。 */
public class XMLbase {
  public void base_pidfPlusxml_XML(String clientURI) {
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("presence");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:ietf:params:xml:ns:pidf");
      rootElement.setAttribute("entity", "sip:" + clientURI);
      rootElement.setAttribute("xmlns:mcpttPI10", "urn:3gpp:ns:mcpttPresInfo:1.0");
      Element affliType = doc.createElement("tuple");
      rootElement.appendChild(affliType);
      Element statusType = doc.createElement("status");
      affliType.appendChild(statusType);
      Element pid = doc.createElement("mcpttPI10:p-id");
      rootElement.appendChild(pid);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StreamResult result = new StreamResult(new File("test_pidf.xml"));
      transformer.transform(source, result);
      System.out.println("File saved!");
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
  }
  
  public String string_base_pidfPlusxml_XML(String clientURI) {
    String Strresult = "";
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("presence");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:ietf:params:xml:ns:pidf");
      rootElement.setAttribute("entity", "sip:" + clientURI);
      rootElement.setAttribute("xmlns:mcpttPI10", "urn:3gpp:ns:mcpttPresInfo:1.0");
      Element affliType = doc.createElement("tuple");
      rootElement.appendChild(affliType);
      Element statusType = doc.createElement("status");
      affliType.appendChild(statusType);
      Element pid = doc.createElement("mcpttPI10:p-id");
      rootElement.appendChild(pid);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StringWriter writer = new StringWriter();
      StreamResult result = new StreamResult(writer);
      transformer.transform(source, result);
      Strresult = writer.toString();
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
    return Strresult;
  }
  
  public void base_mcpttinfo_XML() {
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("mcpttinfo");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:3gpp:ns:mcpttInfo:1.0");
      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
      Element mcptt_params = doc.createElement("mcptt-Params");
      rootElement.appendChild(mcptt_params);
      Element mcptt_req_uri = doc.createElement("mcptt-request-uri");
      mcptt_params.appendChild(mcptt_req_uri);
      Element mcptt_uri = doc.createElement("mcpttURI");
      mcptt_req_uri.appendChild(mcptt_uri);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StreamResult result1 = new StreamResult(new File("test_mcpttinfo.xml"));
      StreamResult result2 = new StreamResult(new File("mcpttinfo.xml"));
      transformer.transform(source, result1);
      transformer.transform(source, result2);
      System.out.println("File saved!");
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
  }
  
  public String string_base_mcpttinfo_XML() {
    String Strresult = "";
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("mcpttinfo");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:3gpp:ns:mcpttInfo:1.0");
      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
      Element mcptt_params = doc.createElement("mcptt-Params");
      rootElement.appendChild(mcptt_params);
      Element mcptt_req_uri = doc.createElement("mcptt-request-uri");
      mcptt_params.appendChild(mcptt_req_uri);
      Element mcptt_uri = doc.createElement("mcpttURI");
      mcptt_req_uri.appendChild(mcptt_uri);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StringWriter writer = new StringWriter();
      StreamResult result = new StreamResult(writer);
      transformer.transform(source, result);
      Strresult = writer.toString();
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
    return Strresult;
  }
  
  public void refer_mcpttinfo_XML() {
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("mcpttinfo");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:3gpp:ns:mcpttInfo:1.0");
      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
      Element mcptt_params = doc.createElement("mcptt-Params");
      rootElement.appendChild(mcptt_params);
      Element mcptt_req_uri = doc.createElement("mcptt-request-uri");
      mcptt_params.appendChild(mcptt_req_uri);
      Element mcptt_uri = doc.createElement("mcpttURI");
      mcptt_req_uri.appendChild(mcptt_uri);
      Element mcptt_client_id = doc.createElement("mcptt-client-id");
      mcptt_params.appendChild(mcptt_client_id);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StreamResult result = new StreamResult(new File("test_mcpttinfo.xml"));
      transformer.transform(source, result);
      System.out.println("File saved!");
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
  }
  
  public String string_refer_mcpttinfo_XML() {
    String Strresult = "";
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("mcpttinfo");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:3gpp:ns:mcpttInfo:1.0");
      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
      Element mcptt_params = doc.createElement("mcptt-Params");
      rootElement.appendChild(mcptt_params);
      Element mcptt_req_uri = doc.createElement("mcptt-request-uri");
      mcptt_params.appendChild(mcptt_req_uri);
      Element mcptt_uri = doc.createElement("mcpttURI");
      mcptt_req_uri.appendChild(mcptt_uri);
      Element mcptt_client_id = doc.createElement("mcptt-client-id");
      mcptt_params.appendChild(mcptt_client_id);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StringWriter writer = new StringWriter();
      StreamResult result = new StreamResult(writer);
      transformer.transform(source, result);
      Strresult = writer.toString();
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
    return Strresult;
  }
  
  public String string_refer_mcpttinfo_EMGC_XML() {
    String Strresult = "";
    try {
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.newDocument();
      Element rootElement = doc.createElement("mcpttinfo");
      Element URI_type = doc.createElement("mcpttURI");
      Element Boolean_type = doc.createElement("mcpttBoolean");
      doc.appendChild(rootElement);
      rootElement.setAttribute("xmlns", "urn:3gpp:ns:mcpttInfo:1.0");
      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
      Element mcptt_params = doc.createElement("mcptt-Params");
      rootElement.appendChild(mcptt_params);
      Element mcptt_req_uri = doc.createElement("mcptt-request-uri");
      mcptt_params.appendChild(mcptt_req_uri);
      Element mcptt_client_id = doc.createElement("mcptt-client-id");
      mcptt_params.appendChild(mcptt_client_id);
      Element mcptt_calling_id = doc.createElement("mcptt-calling-user-id");
      mcptt_params.appendChild(mcptt_calling_id);
      Element mcptt_callinggroup_id = doc.createElement("mcptt-calling-group-id");
      mcptt_params.appendChild(mcptt_callinggroup_id);
      Element mcptt_emergency_ind = doc.createElement("emergency-ind");
      mcptt_params.appendChild(mcptt_emergency_ind);
      Element mcptt_emergency_alert_ind = doc.createElement("alert-ind");
      mcptt_params.appendChild(mcptt_emergency_alert_ind);
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = transformerFactory.newTransformer();
      DOMSource source = new DOMSource(doc);
      StringWriter writer = new StringWriter();
      StreamResult result = new StreamResult(writer);
      transformer.transform(source, result);
      Strresult = writer.toString();
    } catch (ParserConfigurationException pce) {
      pce.printStackTrace();
    } catch (TransformerException tfe) {
      tfe.printStackTrace();
    } 
    return Strresult;
  }
}
