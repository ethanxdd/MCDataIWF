package org.nycu.mc.iwf.xml_generator;

import java.io.StringWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.UUID;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** 產生 mcdata-signalling XML（conversationID、messageID 等）。標籤要與 server、App 一致。 */
public class try_mcdatasignalling_factory {
	/** 送出的 signalling XML 根節點。server 與 App 的範例拼成 mcdatasognalling；接收端只看內部標籤，兩種都能解析。 */
	public static final String ROOT_ELEMENT = "mcdatasignalling";

	public String string_try_mcdatasignalling_factory(String request_type, String client_id, String conversationid) {
		return string_try_mcdatasignalling_factory(request_type, client_id, conversationid, UUID.randomUUID().toString());
	}

	/** messageID 由呼叫端指定（SDS 壓測時用來對應送出端與接收端的 log）。 */
	public String string_try_mcdatasignalling_factory(String request_type, String client_id, String conversationid, String messageId) {
		String Strresult = "";
	    DocumentBuilderFactory docFactory = XmlFactories.doc();
	    try {
	      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
	      Document doc = docBuilder.newDocument();
	      Element rootElement = doc.createElement(ROOT_ELEMENT);
	      doc.appendChild(rootElement);
	      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
	      Element mcdata_params = doc.createElement("mcdata-Params");
	      rootElement.appendChild(mcdata_params);
	      Element type_request = doc.createElement("message-type");
	      mcdata_params.appendChild(type_request);
	      type_request.setTextContent("00000001");
	      Element mcdata_req_uri = doc.createElement("time");
	      mcdata_params.appendChild(mcdata_req_uri);
	      long time1 = Calendar.getInstance().getTimeInMillis();
	      String time = Long.toString(time1);
	      mcdata_req_uri.setTextContent(time);
	      
	      Element id_request = doc.createElement("mcdata-request-id");
	      mcdata_params.appendChild(id_request);
	      id_request.setAttribute("type", "normal");
//	      mcdata_params.appendChild(type_request);
	      Element messageID = doc.createElement("messageID");
	      messageID.setTextContent(messageId);
	      id_request.appendChild(messageID);
	      Element conversationID = doc.createElement("conversationID");
	      // 使用呼叫端依對象算好的固定 conversationID；沒給才退回隨機 UUID
	      if (conversationid == null || conversationid.trim().isEmpty()) {
	    	  conversationid = UUID.randomUUID().toString();
	    	  System.err.println("[WARN] conversationID 未指定，改用隨機 UUID: " + conversationid);
	      }
	      conversationID.setTextContent(conversationid);
	      id_request.appendChild(conversationID);
	      Element senderID = doc.createElement("sendermcdatauserID");
	      senderID.setTextContent(client_id);
	      id_request.appendChild(senderID);
	      /////2021/07/15 04:27:37 
	      TransformerFactory transformerFactory = XmlFactories.transformer();
	      Transformer transformer = transformerFactory.newTransformer();
	      DOMSource source = new DOMSource(doc);
	      StringWriter writer = new StringWriter();
	      StreamResult result = new StreamResult(writer);
	      transformer.transform(source, result);
	      Strresult = writer.toString();
	      return Strresult;
	    } catch (ParserConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerException e) {
	      e.printStackTrace();
	    } 
	    return null;
	   }
	
	public String string_try_mcdatasignalling_factory_fd(String request_type, String client_id, String conversationid, String fileurl, Boolean type, Boolean type2) {
		return string_try_mcdatasignalling_factory_fd(request_type, client_id, conversationid, fileurl, type, type2, UUID.randomUUID().toString());
	}

	/** messageID 由呼叫端指定，用來對應發送端與接收端的 log。 */
	public String string_try_mcdatasignalling_factory_fd(String request_type, String client_id, String conversationid, String fileurl, Boolean type, Boolean type2, String messageId) {
		String Strresult = "";
	    DocumentBuilderFactory docFactory = XmlFactories.doc();
	    try {
	      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
	      Document doc = docBuilder.newDocument();
	      Element rootElement = doc.createElement(ROOT_ELEMENT);
	      doc.appendChild(rootElement);
	      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
	      Element mcdata_params = doc.createElement("mcdata-Params");
	      rootElement.appendChild(mcdata_params);
	      Element type_request = doc.createElement("message-type");//
	      mcdata_params.appendChild(type_request);
	      type_request.setTextContent("00000010");
	      Element mcdata_req_uri = doc.createElement("time");//
	      mcdata_params.appendChild(mcdata_req_uri);
	      long time1 = Calendar.getInstance().getTimeInMillis();
	      String time = Long.toString(time1);
	      mcdata_req_uri.setTextContent(time);
	      
	      if(type2) {
		      Element mandatory = doc.createElement("mandatory-download");
		      mcdata_params.appendChild(mandatory);
		      mandatory.setTextContent("0001");
	      }

	      Element mcdata_payload = doc.createElement("payload");
	      mcdata_params.appendChild(mcdata_payload);
	      Element mcdata_content_type = doc.createElement("content-type");
	      mcdata_payload.appendChild(mcdata_content_type);
	      String pt="00000100";
	      
	      mcdata_content_type.setTextContent(pt);
	      Element mcdata_data = doc.createElement("data");
	      mcdata_payload.appendChild(mcdata_data);
	      // <data> 只放 file URL；原本的 "user, " / "application, " 前綴已移除（type 參數保留但不再使用）
	      mcdata_data.setTextContent(fileurl);//??the Payload content type set to "FILEURL

	      
	      
	      Element id_request = doc.createElement("mcdata-request-id");
	      mcdata_params.appendChild(id_request);
	      id_request.setAttribute("type", "normal");
	      mcdata_params.appendChild(type_request);
	      Element messageID = doc.createElement("messageID");//
	      // messageID 每則訊息都是新的隨機 UUID，與 conversationID 不同
	      messageID.setTextContent(messageId);
	      id_request.appendChild(messageID);
	      Element conversationID = doc.createElement("conversationID");//
//	      UUID conversationID_uuid = UUID.randomUUID();
//	      String conversationID_uuidAsString = conversationID_uuid.toString();
//	      conversationID.setTextContent(conversationID_uuidAsString);
	      conversationID.setTextContent(conversationid);
	      id_request.appendChild(conversationID);
	      /////2021/07/15 04:27:37 
	      TransformerFactory transformerFactory = XmlFactories.transformer();
	      Transformer transformer = transformerFactory.newTransformer();
	      DOMSource source = new DOMSource(doc);
	      StringWriter writer = new StringWriter();
	      StreamResult result = new StreamResult(writer);
	      transformer.transform(source, result);
	      Strresult = writer.toString();
	      return Strresult;
	    } catch (ParserConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerException e) {
	      e.printStackTrace();
	    } 
	    return null;
	   }
	
	public String string_try_mcdatasig_factory(String request_type, String receiver, String groupID, String initiater) {
	    String Strresult = "";
	    DocumentBuilderFactory docFactory = XmlFactories.doc();
	    try {
	      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
	      Document doc = docBuilder.newDocument();
	      Element rootElement = doc.createElement(ROOT_ELEMENT);
	      doc.appendChild(rootElement);
	      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
	      Element mcdata_params = doc.createElement("mcdata-Params");
	      rootElement.appendChild(mcdata_params);
	      Element type_request = doc.createElement("message-type");
	      mcdata_params.appendChild(type_request);
	      type_request.setTextContent("SDS SIGNALLING PAYLOAD");
	      Element mcdata_req_uri = doc.createElement("time");
	      mcdata_params.appendChild(mcdata_req_uri);
	      DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
	      String time = dtf.format(LocalDateTime.now());
	      mcdata_req_uri.setTextContent(time);
	      
	      Element id_request = doc.createElement("mcdata-request-id");
	      id_request.setAttribute("type", "normal");
	      mcdata_params.appendChild(type_request);
	      Element messageID = doc.createElement("messageID");
	      messageID.setTextContent("01010101-0101-0101-1001-010101010101");
	      id_request.appendChild(messageID);
	      Element conversationID = doc.createElement("conversationID");
	      conversationID.setTextContent("01010101-0101-0101-1001-010101010101");
	      id_request.appendChild(conversationID);
	      /////2021/07/15 04:27:37 
	      TransformerFactory transformerFactory = XmlFactories.transformer();
	      Transformer transformer = transformerFactory.newTransformer();
	      DOMSource source = new DOMSource(doc);
	      StringWriter writer = new StringWriter();
	      StreamResult result = new StreamResult(writer);
	      transformer.transform(source, result);
	      Strresult = writer.toString();
	      return Strresult;
	    } catch (ParserConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerException e) {
	      e.printStackTrace();
	    } 
	    return null;
	  }
}

