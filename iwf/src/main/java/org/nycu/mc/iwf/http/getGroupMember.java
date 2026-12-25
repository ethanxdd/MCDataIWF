package org.nycu.mc.iwf.http;

import java.util.ArrayList;
import java.util.List;

import org.nycu.mc.iwf.list.RemoteInfo;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import java.util.ArrayList;
import java.util.List;

/** 以 HTTP 查詢群組成員，建立群組 INVITE 的 resource list 時使用。結果放在 static 欄位，不支援多人同時查詢。 */
public class getGroupMember {
    private String result;
    private static List<String> member_list;
    private static List<RemoteInfo> remoteInfoList;

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    public void getGroupMember(String username, String groupname, String serverIP) throws Throwable {
        HttpGet request = new HttpGet("http://" + serverIP + ":" + "15060" + "/xcap-root/org.openmobilealliance.poc-groups/" + "users/sip:" + username + "@" + serverIP + "/" + groupname + ".xml");
        Throwable throwable = null;
        Object var6_7 = null;
        try {
            CloseableHttpClient httpClient = HttpClients.createDefault();
            try {
                try (CloseableHttpResponse response = httpClient.execute(request);){
                    HttpEntity entity = response.getEntity();
                    if (entity != null) {
                        this.result = EntityUtils.toString(entity);
                        getGroupMember.paserresult(this.result);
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

    private static void paserresult(String groupmemberxml) {
        member_list = new ArrayList<String>();
        Document doc = Jsoup.parseBodyFragment(groupmemberxml);
        for (Element e2 : doc.getElementsByTag("entry")) {
            String friendUri = e2.attr("uri");
            friendUri = friendUri.substring(friendUri.indexOf("sip:") + 4, friendUri.length());
            member_list.add(friendUri);
        }
        getGroupMember.setremoteinfo(member_list);
    }

    private static void setremoteinfo(List member_list) {
        remoteInfoList = new ArrayList<RemoteInfo>();
        RemoteInfo member = new RemoteInfo();
        int i2 = 1;
        while (i2 <= member_list.size()) {
            member.setDisplayName(((String)member_list.get(i2 - 1)).split("@")[0]);
            member.setSipAddr(((String)member_list.get(i2 - 1)).split("@")[1]);
            member.usersInGroup.add((String)member_list.get(i2 - 1));
            remoteInfoList.add(member);
            ++i2;
        }
    }

    public static List<RemoteInfo> getgroupmember() {
        return remoteInfoList;
    }
}

