package org.nycu.mc.iwf.ui;

/** 舊程式，目前沒有使用。 */
class GroupInfo {
    String displayName;   // 給 UI 看
    String groupUri;      // 給 function 用
    String lmrGroupId;    // 對應 LMR

    GroupInfo(String displayName, String groupUri, String lmrGroupId) {
        this.displayName = displayName;
        this.groupUri = groupUri;
        this.lmrGroupId = lmrGroupId;
    }
}

