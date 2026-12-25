package org.nycu.mc.iwf.http;

import java.util.ArrayList;
import java.util.HashMap;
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

/** 以 HTTP 查詢 server 的全部群組與顯示名稱。會阻塞，不可在 SIP 執行緒呼叫。 */
public class getGroupList {
    private static String result;
    private HashMap<String, String> Groupdictionary = new HashMap();
    private List<String> GroupdisplaynameList = new ArrayList<String>();

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    public void getGroupList(String serverIP) throws Throwable {
        HttpGet request = new HttpGet("http://" + serverIP + ":" + "8080" + "/restcomm/?cmd=GetAllGroupList");
        Throwable throwable = null;
        Object var4_5 = null;
        try {
            CloseableHttpClient httpClient = HttpClients.createDefault();
            try {
                try (CloseableHttpResponse response = httpClient.execute(request);){
                    HttpEntity entity = response.getEntity();
                    if (entity != null) {
                        result = EntityUtils.toString(entity);
                        this.paserresult(result, "Group-info");
                    }
                }
                if (httpClient == null) return;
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
            return;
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

    private String paserresult(String dataxml, String tittle) {
        String token = null;
        Document doc = Jsoup.parseBodyFragment(dataxml);
        for (Element e2 : doc.getElementsByTag(tittle)) {
            String displayname = e2.getElementsByTag("display-name").text();
            String uri = e2.getElementsByTag("group-uri").text();
            this.Groupdictionary.put(displayname, uri);
            this.GroupdisplaynameList.add(displayname);
        }
        return token;
    }

    public String getGroupuri(String displayname) {
        String GroupUri = this.Groupdictionary.get(displayname);
        return GroupUri;
    }

    public List<String> getAllGroupUri() {
        ArrayList<String> list = new ArrayList<String>();
        for (String e2 : this.GroupdisplaynameList) {
            list.add(this.Groupdictionary.get(e2));
        }
        return list;
    }

    public HashMap<String, String> getGroupdictionary() {
        return this.Groupdictionary;
    }

    public List<String> getAllGroupdisplayname() {
        return this.GroupdisplaynameList;
    }
}

