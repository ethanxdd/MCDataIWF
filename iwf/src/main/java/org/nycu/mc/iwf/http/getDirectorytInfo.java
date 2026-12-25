package org.nycu.mc.iwf.http;

import java.util.ArrayList;
import java.util.List;

import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

/** 以 HTTP 查詢使用者名下的群組文件（XCAP directory）。這不是 affiliation 狀態。會阻塞，不可在 SIP 執行緒呼叫。 */
public class getDirectorytInfo {
    private String result;
    private String UserURI;
    private List<String> AffiliatedGroupList = new ArrayList<String>();

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    public String getDirectorytInfo(String username, String serverIP) throws Throwable {
        HttpGet request = new HttpGet("http://" + serverIP + ":" + "8080" + "/restcomm/?cmd=GetData&Parm=" + serverIP + ":" + "15060/xcap-root/org.openmobilealliance.xcap-directory/" + "users/sip:" + username + "@" + serverIP + "/" + "directory.xml");
        this.UserURI = String.valueOf(username) + "@" + serverIP;
        Throwable throwable = null;
        Object var5_6 = null;
        try {
            CloseableHttpClient httpClient = HttpClients.createDefault();
            try {
                try (CloseableHttpResponse response = httpClient.execute(request);){
                    HttpEntity entity = response.getEntity();
                    if (entity != null) {
                        this.result = EntityUtils.toString(entity);
                        this.paserresult(this.result, "folder");
                    }
                }
                if (httpClient == null) return null;
            }
            catch (Throwable throwable2) {
                if (throwable == null) {
                    throwable = throwable2;
                } else if (throwable != throwable2) {
                    throwable.addSuppressed(throwable2);
                }
                if (httpClient == null) throw throwable;
                httpClient.close();
                throw throwable;
            }
            httpClient.close();
            return null;
        }
        catch (Throwable throwable3) {
            if (throwable == null) {
                throwable = throwable3;
                throw throwable;
            } else {
                if (throwable == throwable3) throw throwable;
                throwable.addSuppressed(throwable3);
            }
            throw throwable;
        }
    }

    private void paserresult(String dataxml, String tittle) {
        String token = null;
        String GroupName = null;
        Document doc = Jsoup.parseBodyFragment(dataxml);
        for (Element e2 : doc.getElementsByTag(tittle)) {
            Elements elements = e2.getElementsByAttributeValueMatching("auid", "org.openmobilealliance.poc-groups");
            Elements elementss = elements.select("entry");
            if (elementss.toString().isEmpty()) continue;
            for (Element d2 : elementss) {
                token = d2.toString();
                String g2 = token.substring(0, token.indexOf(".xml"));
                GroupName = g2.substring(g2.indexOf(this.UserURI) + this.UserURI.length() + 1, g2.length());
                this.AffiliatedGroupList.add(GroupName);
            }
        }
    }

    public List<String> AffiliatedGroup() {
        return this.AffiliatedGroupList;
    }
}

