package org.nycu.mc.iwf.xml_generator;

import java.io.IOException;
import java.util.List;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import org.xml.sax.SAXException;

/** 產生 affiliation / de-affiliation PUBLISH 的 PIDF 內容，由 {@code MCDataClient} 呼叫。 */
public class try_pidf_factory {
  public try_pidf_factory() {}
  
  public try_pidf_factory(String clientURI, String tuple_id, List<String> sip_group, List<String> status, String pid) {
    XMLbase message = new XMLbase();
    message.base_pidfPlusxml_XML(clientURI);
    try {
      pidfPlusxml rewrite = new pidfPlusxml();
      rewrite.pidf_Plus_xml_tuple_builder_without_mcpttPI("test_pidf.xml", "tuple", tuple_id);
      for (int i = 0; i < sip_group.size(); i++)
        rewrite.pidf_Plus_xml_group_builder("test_pidf.xml", "status", "mcpttPI10:affiliation", "sip:" + (String)sip_group.get(i), status.get(i)); 
      rewrite.mcptt_adder("test_pidf.xml", pid, "mcpttPI10:p-id");
    } catch (SAXException e) {
      e.printStackTrace();
    } catch (IOException e) {
      e.printStackTrace();
    } catch (ParserConfigurationException e) {
      e.printStackTrace();
    } catch (TransformerException e) {
      e.printStackTrace();
    } 
  }
  
  public try_pidf_factory(String clientURI, String tuple_id, List<String> sip_group, String pid) {
    XMLbase message = new XMLbase();
    message.base_pidfPlusxml_XML(clientURI);
    try {
      pidfPlusxml rewrite = new pidfPlusxml();
      rewrite.pidf_Plus_xml_tuple_builder_without_mcpttPI("test_pidf.xml", "tuple", tuple_id);
      for (int i = 0; i < sip_group.size(); i++)
        rewrite.pidf_Plus_xml_group_builder("test_pidf.xml", "status", "mcpttPI10:affiliation", "sip:" + (String)sip_group.get(i)); 
      rewrite.mcptt_adder("test_pidf.xml", pid, "mcpttPI10:p-id");
    } catch (SAXException e) {
      e.printStackTrace();
    } catch (IOException e) {
      e.printStackTrace();
    } catch (ParserConfigurationException e) {
      e.printStackTrace();
    } catch (TransformerException e) {
      e.printStackTrace();
    } 
  }
  
  public String string_try_pidf_factory(String clientURI, String tuple_id, List<String> sip_group, List<String> status, String pid) {
    XMLbase message = new XMLbase();
    String xmlstring = message.string_base_pidfPlusxml_XML(clientURI);
    try {
      pidfPlusxml rewrite = new pidfPlusxml();
      xmlstring = rewrite.string_pidf_Plus_xml_tuple_builder_without_mcpttPI(xmlstring, "tuple", tuple_id);
      for (int i = 0; i < sip_group.size(); i++)
        xmlstring = rewrite.string_pidf_Plus_xml_group_builder(xmlstring, "status", "mcpttPI10:affiliation", "sip:" + (String)sip_group.get(i), status.get(i)); 
      xmlstring = rewrite.string_mcptt_adder(xmlstring, pid, "mcpttPI10:p-id");
    } catch (SAXException e) {
      e.printStackTrace();
    } catch (IOException e) {
      e.printStackTrace();
    } catch (ParserConfigurationException e) {
      e.printStackTrace();
    } catch (TransformerException e) {
      e.printStackTrace();
    } 
    return xmlstring;
  }
  
  public String string_try_pidf_factory(String clientURI, String tuple_id, List<String> sip_group, String pid) {
    XMLbase message = new XMLbase();
    String xmlbody = message.string_base_pidfPlusxml_XML(clientURI);
    try {
      pidfPlusxml rewrite = new pidfPlusxml();
      xmlbody = rewrite.string_pidf_Plus_xml_tuple_builder_without_mcpttPI(xmlbody, "tuple", tuple_id);
      for (int i = 0; i < sip_group.size(); i++)
        xmlbody = rewrite.string_pidf_Plus_xml_group_builder(xmlbody, "status", "mcpttPI10:affiliation", "sip:" + (String)sip_group.get(i)); 
      xmlbody = rewrite.string_mcptt_adder(xmlbody, pid, "mcpttPI10:p-id");
    } catch (SAXException e) {
      e.printStackTrace();
    } catch (IOException e) {
      e.printStackTrace();
    } catch (ParserConfigurationException e) {
      e.printStackTrace();
    } catch (TransformerException e) {
      e.printStackTrace();
    } 
    return xmlbody;
  }
}
