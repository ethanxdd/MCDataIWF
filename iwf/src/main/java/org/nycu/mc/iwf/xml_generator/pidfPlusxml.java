package org.nycu.mc.iwf.xml_generator;


import java.io.File;
import java.io.IOException;
import java.io.StringReader;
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
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** 產生 affiliation / de-affiliation PUBLISH 用的 PIDF XML。 */
public class pidfPlusxml {
  public void pidf_Plus_xml_tuple_builder_without_mcpttPI(String xml, String title, String tuple_id) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    File xmlFile = new File(xml);
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(xmlFile);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Title.setAttribute("id", tuple_id);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StreamResult streamResult = new StreamResult(new File(xml));
    transformer.transform(domSource, streamResult);
  }
  
  public String string_pidf_Plus_xml_tuple_builder_without_mcpttPI(String xmlcontext, String title, String tuple_id) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    String Strresult = "";
    InputSource is = new InputSource(new StringReader(xmlcontext));
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(is);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Title.setAttribute("id", tuple_id);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StringWriter writer = new StringWriter();
    StreamResult result = new StreamResult(writer);
    transformer.transform(domSource, result);
    Strresult = writer.toString();
    return Strresult;
  }
  
  public void pidf_Plus_xml_group_builder(String xml, String title, String target, String sip_group, String stateid) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    File xmlFile = new File(xml);
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(xmlFile);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Element mcpttPI = document.createElement(target);
    Title.appendChild(mcpttPI);
    mcpttPI.setAttribute("group", sip_group);
    mcpttPI.setAttribute("status", stateid);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StreamResult streamResult = new StreamResult(new File(xml));
    transformer.transform(domSource, streamResult);
  }
  
  public String string_pidf_Plus_xml_group_builder(String xmlcontext, String title, String target, String sip_group, String stateid) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    String Strresult = "";
    InputSource is = new InputSource(new StringReader(xmlcontext));
    DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
    Document document = docBuilder.parse(is);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Element mcpttPI = document.createElement(target);
    Title.appendChild(mcpttPI);
    mcpttPI.setAttribute("group", sip_group);
    mcpttPI.setAttribute("status", stateid);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StringWriter writer = new StringWriter();
    StreamResult result = new StreamResult(writer);
    transformer.transform(domSource, result);
    Strresult = writer.toString();
    return Strresult;
  }
  
  public void pidf_Plus_xml_group_builder(String xml, String title, String target, String sip_group) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    File xmlFile = new File(xml);
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(xmlFile);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Element mcpttPI = document.createElement(target);
    Title.appendChild(mcpttPI);
    mcpttPI.setAttribute("group", sip_group);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StreamResult streamResult = new StreamResult(new File(xml));
    transformer.transform(domSource, streamResult);
  }
  
  public String string_pidf_Plus_xml_group_builder(String xmlcontext, String title, String target, String sip_group) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    String Strresult = "";
    InputSource is = new InputSource(new StringReader(xmlcontext));
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(is);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Element mcpttPI = document.createElement(target);
    Title.appendChild(mcpttPI);
    mcpttPI.setAttribute("group", sip_group);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StringWriter writer = new StringWriter();
    StreamResult result = new StreamResult(writer);
    transformer.transform(domSource, result);
    Strresult = writer.toString();
    return Strresult;
  }
  
  public void mcptt_adder(String xml, String pid, String title) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    File xmlFile = new File(xml);
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(xmlFile);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Title.setTextContent(pid);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StreamResult streamResult = new StreamResult(new File(xml));
    transformer.transform(domSource, streamResult);
  }
  
  public String string_mcptt_adder(String xmlcontext, String pid, String title) throws SAXException, IOException, ParserConfigurationException, TransformerException {
    String Strresult = "";
    InputSource is = new InputSource(new StringReader(xmlcontext));
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
    Document document = documentBuilder.parse(is);
    NodeList nList = document.getElementsByTagName(title);
    Node node = nList.item(0);
    Element Title = (Element)node;
    Title.setTextContent(pid);
    TransformerFactory factory = TransformerFactory.newInstance();
    Transformer transformer = factory.newTransformer();
    DOMSource domSource = new DOMSource(document);
    StringWriter writer = new StringWriter();
    StreamResult result = new StreamResult(writer);
    transformer.transform(domSource, result);
    Strresult = writer.toString();
    return Strresult;
  }
}
