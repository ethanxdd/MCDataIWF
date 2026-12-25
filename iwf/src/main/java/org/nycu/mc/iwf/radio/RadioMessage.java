package org.nycu.mc.iwf.radio;

/** 舊的無線電訊息格式，沒有實際建立。 */
public class RadioMessage {
    private String from;
    private String type;
    private String content;

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
