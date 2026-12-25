package org.nycu.mc.iwf.xml_generator;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;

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

/** 產生 mcdata-payload XML（訊息內容或檔案網址）。標籤要與 server、App 一致。 */
public class try_mcdatapayload_factory {
	public String string_try_mcdatapaylaod_factory(String request_type, String client_id, String content, String payloadtype, Boolean type) {
		String Strresult = "";
	    DocumentBuilderFactory docFactory = XmlFactories.doc();
	    try {
	      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
	      Document doc = docBuilder.newDocument();
	      Element rootElement = doc.createElement("mcdatapayload");
	      doc.appendChild(rootElement);
	      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
	      Element type_request = doc.createElement("message-type");
	      rootElement.appendChild(type_request);
	      type_request.setTextContent("00000011");
	      Element mcdata_num_payloads = doc.createElement("number-of-payloads");
	      rootElement.appendChild(mcdata_num_payloads);
	      mcdata_num_payloads.setTextContent("1");
	      Element mcdata_payload = doc.createElement("payload");
	      rootElement.appendChild(mcdata_payload);
	      Element mcdata_content_type = doc.createElement("content-type");
	      mcdata_payload.appendChild(mcdata_content_type);
	      String pt="";
	      switch(payloadtype.toUpperCase()) {
	      	case "TEXT":
	      		pt="00000001";
	      		break;
	      	case "BINARY":
	      		pt="00000010";
	      		break;
	      	case "HYPERLINKS":
	      		pt="00000011";
	      		break;
	      	case "FILEURL":
	      		pt="00000100";
	      		break;
	      }
	      mcdata_content_type.setTextContent(pt);
	      Element mcdata_data = doc.createElement("data");
	      mcdata_payload.appendChild(mcdata_data);
	      // <data> 只放內容本身；原本的 "user, " / "application, " 前綴沒有被任何一端使用，已移除（type 參數保留但不再使用）
	      mcdata_data.setTextContent(content);
//	      System.out.println("777"+content);
	      /////
	      TransformerFactory transformerFactory = XmlFactories.transformer();
	      Transformer transformer = transformerFactory.newTransformer();
	      
	      transformer.setOutputProperty("encoding", "UTF-8");
          transformer.setOutputProperty("indent", "yes");
          
          ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
          StreamResult result = new StreamResult(outputStream);
          DOMSource source = new DOMSource(doc);

          transformer.transform(source, result);

          // 将 ByteArrayOutputStream 转换为字符串
          try {
              Strresult = outputStream.toString("UTF-8");
              Strresult = new String(Strresult.getBytes("UTF-8"), "UTF-8");
          } catch (UnsupportedEncodingException e) {
              e.printStackTrace();  // 捕获异常并输出
          }
          
          return Strresult;
//	      DOMSource source = new DOMSource(doc);
//	      StringWriter writer = new StringWriter();
//	      StreamResult result = new StreamResult(writer);
//	      
//	      transformer.transform(source, result);
//	      Strresult = writer.toString();
//	      return Strresult;
	    } catch (ParserConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerConfigurationException e) {
	      e.printStackTrace();
	    } catch (TransformerException e) {
	      e.printStackTrace();
	    } 
	    return null;
	   }
	
	public static byte[] buildMcdataPayload(
	        String requestType, String clientId, String content, String payloadType, boolean isProtected) {

	    try {
	        // 1️⃣ Message Type (1 byte)
	        // 依照 3GPP TS 24.282 Table 15.2.2-1
	        byte messageType = 0b00000011; // SDS Signalling Payload


	        // 2️⃣ Number of Payloads (1 byte)
	        byte numberOfPayloads = 0x01; // 目前僅支援單一 payload

	        // 3️⃣ Payload IE (variable length)
	        byte[] payloadIE = buildPayloadIE(content, payloadType);

	        // 4️⃣ 將全部欄位組合成 signalling payload
	        ByteArrayOutputStream signalling = new ByteArrayOutputStream();

	        signalling.write(messageType);        // octet 1
	        signalling.write(numberOfPayloads);   // octet 2
	        signalling.write(payloadIE);          // octet 3–n

	        return signalling.toByteArray();

	    } catch (Exception e) {
	        e.printStackTrace();
	        return new byte[0];
	    }
	}
	
	public static byte[] buildPayloadIE(String content, String payloadType) throws IOException {
	    byte iei = (byte) 0x78;  // Payload IEI
	    byte type;

	    // 根據傳入的 payloadType 決定 type 值
	    switch (payloadType.toUpperCase()) {
	        case "TEXT":
	            type = 0x01;
	            break;
	        case "BINARY":
	            type = 0x02;
	            break;
	        case "FILEURL":
	            type = 0x04;
	            break;
	        case "LOCATION":
	            type = 0x05;
	            break;
	        default:
	            throw new IllegalArgumentException("Unsupported payload type: " + payloadType);
	    }

	    // 將內容轉成 byte[]（UTF-8）
	    byte[] contentBytes = content.getBytes("UTF-8");
	    
//	    contentBytes = new byte[1000];
//	    Arrays.fill(contentBytes, (byte) 0x41); // 0x41 = 'A'
//	    System.out.println("[Debug] Generated 1000-byte dummy payload for testing");

	    // Payload 內容 = content type + payload data
	    ByteArrayOutputStream payloadContent = new ByteArrayOutputStream();
	    payloadContent.write(type);
	    payloadContent.write(contentBytes);

	    byte[] payloadContentBytes = payloadContent.toByteArray();

	    // Length 欄位：2 bytes
	    int length = payloadContentBytes.length;
	    byte[] lengthBytes = new byte[] {
	        (byte) ((length >> 8) & 0xFF),
	        (byte) (length & 0xFF)
	    };

	    // 組合整個 IE
	    ByteArrayOutputStream ie = new ByteArrayOutputStream();
	    ie.write(iei);          // octet 1
	    ie.write(lengthBytes);  // octet 2–3
	    ie.write(payloadContentBytes); // octet 4–n

	    return ie.toByteArray();
	}
	
	
//	public String string_try_mcdatapaylaod_factory(String request_type, String receiver, String groupID, String initiater) {
//	    String Strresult = "";
//	    DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
//	    try {
//	      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
//	      Document doc = docBuilder.newDocument();
//	      Element rootElement = doc.createElement("mcdatapayload");
//	      doc.appendChild(rootElement);
//	      rootElement.setAttribute("xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
//	      Element type_request = doc.createElement("message-type");
//	      rootElement.appendChild(type_request);
//	      type_request.setTextContent("DATA PAYLOAD");
//	      Element mcdata_num_payloads = doc.createElement("number-of-payloads");
//	      rootElement.appendChild(mcdata_num_payloads);
//	      mcdata_num_payloads.setTextContent("1");
//	      Element mcdata_payload = doc.createElement("payload");
//	      rootElement.appendChild(mcdata_payload);
//	      Element mcdata_content_type = doc.createElement("content-type");
//	      mcdata_payload.appendChild(mcdata_content_type);
//	      mcdata_content_type.setTextContent("TEXT");
//	      Element mcdata_data = doc.createElement("data");
//	      mcdata_payload.appendChild(mcdata_data);
//	      mcdata_data.setTextContent("Hello my friend");
//	      
//	      /////
//	      TransformerFactory transformerFactory = TransformerFactory.newInstance();
//	      Transformer transformer = transformerFactory.newTransformer();
//	      DOMSource source = new DOMSource(doc);
//	      StringWriter writer = new StringWriter();
//	      StreamResult result = new StreamResult(writer);
//	      transformer.transform(source, result);
//	      Strresult = writer.toString();
//	      return Strresult;
//	    } catch (ParserConfigurationException e) {
//	      e.printStackTrace();
//	    } catch (TransformerConfigurationException e) {
//	      e.printStackTrace();
//	    } catch (TransformerException e) {
//	      e.printStackTrace();
//	    } 
//	    return null;
//	  }
}
