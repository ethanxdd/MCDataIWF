package org.nycu.mc.iwf.xml_generator;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;

/**
 * 重複使用 XML factory。DocumentBuilderFactory.newInstance() / TransformerFactory.newInstance()
 * 每次都要做 service lookup，成本很高；高頻 SDS 時改為每條執行緒各留一份。
 * Factory 本身不保證執行緒安全，所以用 ThreadLocal。產出的 XML 與原本完全相同。
 */
public final class XmlFactories {
    private static final ThreadLocal<DocumentBuilderFactory> DOC =
            ThreadLocal.withInitial(DocumentBuilderFactory::newInstance);
    private static final ThreadLocal<TransformerFactory> TRANSFORMER =
            ThreadLocal.withInitial(TransformerFactory::newInstance);

    private XmlFactories() {}

    static DocumentBuilderFactory doc() {
        return DOC.get();
    }

    static TransformerFactory transformer() {
        return TRANSFORMER.get();
    }

    /** 解析收到的 XML 用：不接受 DOCTYPE，避免讀取本機檔案或連到外部網址（XXE）。 */
    public static DocumentBuilderFactory parser() {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        try {
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        } catch (javax.xml.parsers.ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
        return f;
    }
}
