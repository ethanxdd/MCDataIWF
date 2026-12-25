package org.nycu.mc.iwf.main.config;

/** config.txt 一行的內容（一個使用者）。含有密碼，不可輸出到 log。 */
public class ClientConfig {
//    private String userId;
    private String password;
    private String displayName;
    private String localip;
    private String serverip;
    private String radioserverip;
    private String deviceid;

    public ClientConfig(String displayName, String password, String localip, String serverip, String radioserverip, String deviceid) {
        this.displayName = displayName;
        this.password = password;
        this.displayName = displayName;
        this.localip = localip;
        this.serverip = serverip;
        this.radioserverip = radioserverip;
        this.deviceid = deviceid;
    }

//    public String getUserId() {
//        return userId;
//    }

    public String getPassword() {
        return password;
    }

    public String getDisplayName() {
        return displayName;
    }
    
    public String getLocalIp() {
        return localip;
    }
    
    public String getServerIp() {
        return serverip;
    }
    
    public String getRadioServerIp() {
    	return radioserverip;
    }
    
    public String getDeviceId() {
    	return deviceid;
    }

    @Override
    public String toString() {
        return displayName + " (" + displayName + "), localip: "+localip ;
    }
}

