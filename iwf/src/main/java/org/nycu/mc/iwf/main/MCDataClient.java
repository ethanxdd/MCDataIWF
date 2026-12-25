package org.nycu.mc.iwf.main;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;

import mcdataservice.SdsConversation;
import mcdataservice.SdsDuplicateFilter;
import mcdataservice.SdsSdp;
import mcdataservice.SdsSessionManager;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.TooManyListenersException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.msrp.exceptions.InternalErrorException;
//import javax.net.msrp.exceptions.InternalErrorException;
import javax.sip.ClientTransaction;
import javax.sip.Dialog;
import javax.sip.DialogState;
import javax.sip.DialogTerminatedEvent;
import javax.sip.IOExceptionEvent;
import javax.sip.InvalidArgumentException;
import javax.sip.ListeningPoint;
import javax.sip.ObjectInUseException;
import javax.sip.PeerUnavailableException;
import javax.sip.RequestEvent;
import javax.sip.ResponseEvent;
import javax.sip.SipException;
import javax.sip.SipFactory;
import javax.sip.SipListener;
import javax.sip.SipProvider;
import javax.sip.SipStack;
import javax.sip.TimeoutEvent;
import javax.sip.Transaction;
import javax.sip.TransactionAlreadyExistsException;
import javax.sip.TransactionTerminatedEvent;
import javax.sip.TransactionUnavailableException;
import javax.sip.TransportAlreadySupportedException;
import javax.sip.TransportNotSupportedException;
import javax.sip.address.Address;
import javax.sip.address.AddressFactory;
import javax.sip.address.SipURI;
import javax.sip.address.URI;
import javax.sip.header.AcceptHeader;
import javax.sip.header.AllowHeader;
import javax.sip.header.CSeqHeader;
import javax.sip.header.CallIdHeader;
import javax.sip.header.ContactHeader;
import javax.sip.header.ContentDispositionHeader;
import javax.sip.header.ContentTypeHeader;
import javax.sip.header.EventHeader;
import javax.sip.header.ExpiresHeader;
import javax.sip.header.FromHeader;
import javax.sip.header.Header;
import javax.sip.header.HeaderFactory;
import javax.sip.header.MaxForwardsHeader;
import javax.sip.header.Parameters;
import javax.sip.header.RouteHeader;
import javax.sip.header.SIPIfMatchHeader;
import javax.sip.header.ToHeader;
import javax.sip.header.ViaHeader;
import javax.sip.message.MessageFactory;
import javax.sip.message.Request;
import javax.sip.message.Response;
import javax.swing.JOptionPane;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;

import org.nycu.mc.iwf.RTCP.RTCPSender;
import org.nycu.mc.iwf.Session.MediaSipSession;
import org.nycu.mc.iwf.Session.MySdpInfo;
import org.nycu.mc.iwf.Session.PeerInfo;
import org.nycu.mc.iwf.http.getDirectorytInfo;
import org.nycu.mc.iwf.http.getGroupList;
import org.nycu.mc.iwf.http.getGroupMember;
import org.nycu.mc.iwf.list.RemoteInfo;
import org.nycu.mc.iwf.main.config.ClientConfig;
import org.nycu.mc.iwf.proxy.OnRtcpConnectListener;
import org.nycu.mc.iwf.proxy.Proxy;
import org.nycu.mc.iwf.proxy.FloorControl;
import org.nycu.mc.iwf.proxy.RTCPProxy;
import org.nycu.mc.iwf.proxy.RTCPThread;
import org.nycu.mc.iwf.proxy.SymmetricIdentity;
import org.nycu.mc.iwf.radio.RadioMessage;
import org.nycu.mc.iwf.radio.WebSocketRouter;
import org.nycu.mc.iwf.redirect.handler;
import org.nycu.mc.iwf.sipMessageHandle.RequestObject;
import org.nycu.mc.iwf.sipMessageHandle.ResponseObject;
import org.nycu.mc.iwf.sipMessageHandle.SipMessageUtils;
import org.nycu.mc.iwf.xml.PIDFXmlBuilder;
import org.nycu.mc.iwf.xml.Pidf;
import org.nycu.mc.iwf.xml.ResourceList;
import org.nycu.mc.iwf.xml.ResourceListXmlBuilder;
import org.nycu.mc.iwf.xml_generator.try_mcdatainfo_factory;
import org.nycu.mc.iwf.xml_generator.try_mcdatapayload_factory;
import org.nycu.mc.iwf.xml_generator.try_mcdataresource_factory;
import org.nycu.mc.iwf.xml_generator.try_mcdatasignalling_factory;
import org.nycu.mc.iwf.xml_generator.try_mcpttinfo_factory;
import org.nycu.mc.iwf.xml_generator.try_parser;
import org.nycu.mc.iwf.xml_generator.try_pidf_factory;
import org.xml.sax.SAXException;

//import MSRP.ClientMsrpSession;
import gov.nist.javax.sip.SipStackExt;
import gov.nist.javax.sip.Utils;
import gov.nist.javax.sip.address.SipUri;
import gov.nist.javax.sip.clientauthutils.AccountManager;
import gov.nist.javax.sip.clientauthutils.AuthenticationHelper;
import gov.nist.javax.sip.header.ContentType;
import gov.nist.javax.sip.header.HeaderFactoryImpl;
import gov.nist.javax.sip.header.ReferTo;
import gov.nist.javax.sip.header.Require;
import gov.nist.javax.sip.header.Supported;
import gov.nist.javax.sip.header.UserAgent;
import gov.nist.javax.sip.header.ims.PAssertedIdentityHeader;
import gov.nist.javax.sip.header.ims.PPreferredIdentityHeader;
import gov.nist.javax.sip.message.Content;
import gov.nist.javax.sip.message.ContentImpl;
import gov.nist.javax.sip.message.MultipartMimeContentImpl;
import gov.nist.javax.sip.message.SIPRequest;
import gov.nist.javax.sip.message.SIPResponse;
import gov.nist.javax.sip.stack.SIPClientTransaction;
import gov.nist.javax.sip.stack.SIPClientTransactionImpl;
import gov.nist.javax.sip.stack.SIPDialog;
import gov.nist.javax.sip.stack.SIPServerTransactionImpl;
import mcdataservice.ClientMsrpSession;
import mcdataservice.MsrpThreadPoolManager;
import mcdataservice.SipTransactionss;
import mcdataservice.FailedMessageInfo;
import mcdataservice.FailedMessageLogger;
import mcdataservice.McdataMultipartParser;
import mcdataservice.mcdataSessionMode;
import messageprocesser.MessageProcessor;
import messageprocesser.MessageProcessorFactory;
//import netmsrp.Session;
//import sip.SipClient;
//import netmsrp.Session;
//import sip.SipClient.DownloadDecision;
//import ui.clientUI;



/**
 * 一個使用者的 SIP client：登入、affiliation、SDS 收送、群組通話與檔案傳送。
 * 由 {@link UserSession} 建立與呼叫。
 * <p>執行緒：{@link #processRequest} 與 {@link #processResponse} 在 SIP 收訊執行緒執行，不可阻塞；
 * 需要等待的工作（接聽、MSRP 連線、解析 SDS）都交給背景執行緒。
 * <p>注意：{@code RemoteIp}、{@code sipStack}、{@code accountManager} 等是 static，由同一個程式裡的全部使用者共用，
 * 而且每個本機 IP 的 5060 只能有一個使用者。
 * <p>流程與方法對照見 docs/程式導覽.md 第 4 節。
 */
public class MCDataClient implements SipListener{
    private ClientConfig config;
    private WebSocketRouter router;
    private UserSession session;
    
    private String localIp;
    private int localPort;
    private String localIpb;
    private int localPortb;

    private static String RemoteIp;
    private static int RemotePort;
    private String RemoteEndpoint;
    private String sipUserName;
    private String sipPassword;
    private String mySipUri;
    private String localEndpoint;
    private static String transport;
//    private String sipUserName;
//    private String sipPassword;
    
    private Map<String, SubscribeDialog> subscribeMap;
    public Map<String, MediaSipSession> mediaSipSessionMap = new ConcurrentHashMap<String, MediaSipSession>();
    private Map<String, MediaSipSession> groupNameToSessionMap = new ConcurrentHashMap<>();

    
    private AtomicInteger receivedMessageCount = new AtomicInteger(0);
    private String StunServer;
    private static AccountManager accountManager;
    public static SipStack sipStack;
    public SipFactory sipFactory;
    public SipProvider sipProvider;
    public SipProvider EMRProvider;
    public HeaderFactory headerFactory;
    public AddressFactory addressFactory;
    public MessageFactory messageFactory;
    public ListeningPoint udpListeningPoint;
    public ListeningPoint tcpListeningPoint;
    // ================= 登入狀態 / 續約排程 =================
    /** 登入狀態機，取代原本的 isRegister + registerCount。 */
    public enum RegState { IDLE, REGISTERING, REGISTERED, UNREGISTERING, FAILED }
    private final AtomicReference<RegState> regState = new AtomicReference<>(RegState.IDLE);

    /**
     * 全 IWF 共用的續約排程（取代每個 user 各一條 SipRegisterSender / SipPublishSender thread）。
     * 只做「送出 REGISTER / PUBLISH」這種很短的工作，2 條 thread 足夠。
     */
    private static final ScheduledExecutorService REFRESH_SCHEDULER = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "sip-refresh");
        t.setDaemon(true);
        return t;
    });
    private static final int DEFAULT_REGISTER_EXPIRES = 120;
    private static final int PRESENCE_EXPIRES = 120;
    /** 登出時等 REGISTER(expires=0) 200 OK 的最長時間。 */
    private static final long LOGOUT_TIMEOUT_MS = 3000;

    private volatile int registerExpires = DEFAULT_REGISTER_EXPIRES;
    private volatile ScheduledFuture<?> registerTask;
    private volatile ScheduledFuture<?> presenceTask;
    private volatile ScheduledFuture<?> logoutTimeoutTask;
    /** presence PUBLISH 的 ETag（每個 user 各自一份；原本 static sipPublishSender 會被多個 user 互相覆蓋）。 */
    private volatile String presenceETag;
    /** 登出用 REGISTER(expires=0) 的 CSeq，用來辨識它的 200 OK。 */
    private volatile long unregisterCSeq = -1;
    public javax.net.msrp.Session activeSession;
    
//    private Proxy proxy;
    private DatagramSocket socket;
    
    private volatile boolean loggedOut;
    
    private String registerContactAddress;
    public String registerCallId;
    public int registerCSeq;
    public String myTag;
    public String publishCallId;
    public int publishCSeq;
    /** aff / de-aff PUBLISH 專用 CSeq（每個 aff PUBLISH 都是新的 Call-ID，與 presence PUBLISH 分開，原子遞增）。 */
    private final AtomicInteger affPublishCSeq = new AtomicInteger(0);
    /** 尚未收到最終回應的 aff / de-aff PUBLISH：Call-ID -> "Affiliation:groupId" / "De-affiliation:groupId"。 */
    private final ConcurrentHashMap<String, String> pendingAffPublish = new ConcurrentHashMap<>();
    /** HeaderFactoryImpl 無狀態，重複使用即可。 */
    private static final HeaderFactoryImpl HEADER_FACTORY_IMPL = new HeaderFactoryImpl();
    private volatile int ErrorAccount = 0;
//    private int RtpPort = 0;

    private ClientTransaction inviteTransaction;
    private ClientTransaction publishTransaction;
    ConcurrentHashMap<String, SipTransactionss> txMap = new ConcurrentHashMap<>();
//    private handler Handler;
    private Boolean PESessionE= true;
    private int kyinfoValue = 0;
    private String pIP = "";
//    private int pRtcpPort = 0;
//    private int pRtpPort = 0;
//    private MySdpInfo mySdpInfo;

    private long sessinID = -1L;
    private List<RemoteInfo> remoteInfoList;
    private int inviteCSeq = 1;
    private int messageCSeq;
    private final AtomicInteger messageCSeqCounter = new AtomicInteger(0);
    
    private getGroupList grouplist;
    /** 進行中的 media plane 傳送／接收，key = SIP Call-ID；連線結束時由 ClientMsrpSession 自動移除 */
    final ConcurrentHashMap<String, ClientMsrpSession> clientSessionMap = new ConcurrentHashMap<>();
    /** 已送出、等最終回應的 SIP MESSAGE（SDS 與 FD HTTP 通知），key = Call-ID，value = {type, 對象, messageID, 送出時間, bytes}；收到回應或逾時移除 */
    private final ConcurrentHashMap<String, Object[]> pendingMessages = new ConcurrentHashMap<>();
    public int sequenceNumber;
    public int timestamp;
    public int ssrc;
    
    public String systemMode = "SIGNALLING_PLANE";
    
    static {
        transport = "tcp";
        RemoteIp = "n/a";
        RemotePort = -1;
//        mediaSipSessionMap = new HashMap<String, MediaSipSession>();
//        EMRmediaSipSessionMap = new HashMap<String, MediaSipSession>();
//        PESessionE = true;
//        sessinID = -1L;
    }

    
    public MCDataClient(ClientConfig config, WebSocketRouter router, UserSession session) throws SocketException {
        this.config = config;
        System.out.println("[DisplayName]"+config.getDisplayName());
        this.router = router;
        this.session = session;
        this.initialize(config.getDisplayName(), config.getPassword(), config.getServerIp(), config.getLocalIp());
    }
    
    private void initialize(String userName, String password, String sipServer, String privateIp) throws SocketException {
        int privatePort = 5060;
        localIp = privateIp;
        localIpb = privateIp;
        localPort = privatePort;
        localPortb = privatePort;
        System.out.println("[privateip]"+privateIp);
        this.subscribeMap = new HashMap<String, SubscribeDialog>();
        if (sipServer.contains(":")) {
            String[] hostPort = sipServer.split(":");
            RemoteIp = hostPort[0];
            RemotePort = Integer.parseInt(hostPort[1]);
        } else {
            RemoteIp = sipServer;
            RemotePort = 5060;
            this.StunServer = String.valueOf(RemoteIp) + ":3478";
            RemoteEndpoint = String.valueOf(RemoteIp) + ":" + RemotePort;
            sipUserName = userName;
            sipPassword = password;
            mySipUri = "sip:" + userName + "@" + sipServer;
            accountManager = new AccountManagerImpl(userName, RemoteEndpoint, sipPassword);
            sipStack = null;
//            this.inviteTransaction = null;
            sipFactory = SipFactory.getInstance();
            sipFactory.setPathName("gov.nist");
            this.setstack(privateIp);
            if (sipStack != null) {
                try {
                    headerFactory = sipFactory.createHeaderFactory();
                    addressFactory = sipFactory.createAddressFactory();
                    messageFactory = sipFactory.createMessageFactory();
                    this.setLocalEnpoint(privateIp, privatePort);
                    this.setListeningPoint(privateIp, privatePort);
                    sipProvider.setAutomaticDialogSupportEnabled(false);
//                    this.setEMRListeningPoint(this.EMR_parameters.LMRLocalIp, Integer.parseInt(this.EMR_parameters.LMRLocalPort));
//                    EMRProvider.setAutomaticDialogSupportEnabled(false);
                    registerCallId = sipProvider.getNewCallId().toString().replace("Call-ID:", "").trim();
                    registerCSeq = 0;
                    myTag = SipMessageUtils.generateNewTag();
                    publishCallId = sipProvider.getNewCallId().toString().replace("Call-ID:", "").trim();
                    publishCSeq = 0;
                }
                catch (PeerUnavailableException e2) {
                    e2.printStackTrace();
                }
                catch (Exception e3) {
                    e3.printStackTrace();
                }
            }
        }
    }
    
    /** true = 寫 SIP stack 訊息 log（clientlog.txt），壓測時請保持 false。 */
    private static final boolean SIP_STACK_TRACE = false;

    private void setstack(String privateIp) {
        Properties properties = new Properties();
        properties.setProperty("javax.sip.IP_ADDRESS", privateIp);
        properties.setProperty("javax.sip.STACK_NAME", "IWF");
        properties.setProperty("gov.nist.javax.sip.MAX_MESSAGE_SIZE", "1048576");
        if (SIP_STACK_TRACE) {
            properties.setProperty("gov.nist.javax.sip.DEBUG_LOG", String.valueOf(sipUserName) + "clientbug.txt");
            properties.setProperty("gov.nist.javax.sip.SERVER_LOG", String.valueOf(sipUserName) + "clientlog.txt");
        } else {
            // 壓測用：關閉 SIP stack 自己的訊息 log（clientlog.txt / clientbug.txt）
            properties.setProperty("gov.nist.javax.sip.TRACE_LEVEL", "0");
            properties.setProperty("gov.nist.javax.sip.LOG_MESSAGE_CONTENT", "false");
        }
        // 高頻 SDS：允許較多同時進行中的 client transaction
        properties.setProperty("gov.nist.javax.sip.MAX_CLIENT_TRANSACTIONS", "20000");
        properties.setProperty("gov.nist.javax.sip.CACHE_CLIENT_CONNECTIONS", "True");
        properties.setProperty("gov.nist.javax.sip.T1_TIMER", "500");
        properties.setProperty("gov.nist.javax.sip.DELIVER_UNSOLICITED_NOTIFY", "true");
        try {
            sipStack = sipFactory.createSipStack(properties);
        }
        catch (PeerUnavailableException e2) {
            System.err.println(e2.getMessage());
            e2.printStackTrace();
        }
    }
    
    public void setLocalEnpoint(String localIp, int localPort) {
        registerContactAddress = localEndpoint = (String.valueOf(localIp) + ":" + localPort).trim();
    }
    
    public void setListeningPoint(String privateIp, int port) throws InvalidArgumentException, TransportNotSupportedException, ObjectInUseException, TooManyListenersException, TransportAlreadySupportedException {
        tcpListeningPoint = sipStack.createListeningPoint(privateIp, port, "tcp");
        sipProvider = sipStack.createSipProvider(tcpListeningPoint);
        sipProvider.addSipListener(this);
    }
    
    // ================= Login / Logout =================

    public RegState getRegState() {
        return regState.get();
    }

    public boolean isRegistered() {
        return regState.get() == RegState.REGISTERED;
    }

    private void changeState(RegState newState, String reason) {
        RegState old = regState.getAndSet(newState);
        if (old != newState && session != null) {
            session.onRegStateChanged(newState, reason);
        }
    }

    /**
     * 登入：送 REGISTER，並依 expires/2 週期續約（與原本 SipRegisterSender 相同節奏）。
     * 只在 IDLE / FAILED 狀態有效，重複呼叫不會重送。
     */
    public void login(int expires) {
        RegState s = regState.get();
        if (s != RegState.IDLE && s != RegState.FAILED) {
            return;
        }
        if (sipStack == null) {
            changeState(RegState.FAILED, "SIP stack not ready");
            return;
        }
        if (sipProvider == null) {
            // 同一個本機 IP 的 5060 只能給一個使用者用（同一程式的另一個使用者，或另一個程式）
            changeState(RegState.FAILED, "本機 " + localIp + ":5060 無法使用，可能已被另一個使用者占用");
            return;
        }
        if (sdsSessions != null) {
            sdsSessions.start();
        }
        loggedOut = false;
        router.userLoggedIn(config.getDeviceId());
        this.ErrorAccount = 0;
        this.registerExpires = expires > 0 ? expires : DEFAULT_REGISTER_EXPIRES;
        changeState(RegState.REGISTERING, null);
        long period = Math.max(this.registerExpires / 2, 5);
        cancelTask(registerTask);
        registerTask = REFRESH_SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                sendRegister(this.registerExpires);
            } catch (Throwable t) {
                t.printStackTrace();   // 例外不可外拋，否則排程會被取消
            }
        }, 0, period, TimeUnit.SECONDS);
    }

    /**
     * 登出：停止續約 → 送 presence PUBLISH(closed, expires=0) → 送 REGISTER(expires=0)；
     * 收到 200 OK 或 3 秒逾時後回到 IDLE。SIP stack 保留，可以再 login()。
     */
    public void logout() {
        logout(java.util.Collections.<String>emptyList());
    }

    /** 登出前等待 de-aff PUBLISH 回應的最長時間。 */
    private static final long DEAFF_WAIT_MS = 2000;

    /**
     * 登出；登出前先對 groupIdsToDeaff 逐一送 de-affiliation PUBLISH，
     * 等它們收到最終回應（最多 2 秒）後再送 presence closed 與 REGISTER(expires=0)。
     * 會阻塞呼叫端，請在背景執行緒呼叫。
     */
    public void logout(List<String> groupIdsToDeaff) {
        RegState s = regState.get();
        if (s != RegState.REGISTERED && s != RegState.REGISTERING) {
            return;
        }
        changeState(RegState.UNREGISTERING, null);
        loggedOut = true;
        router.userLoggedOut(config.getDeviceId());
        endAllCalls();
        cancelTask(registerTask);
        cancelTask(presenceTask);
        registerTask = null;
        presenceTask = null;
        if (s == RegState.REGISTERED && groupIdsToDeaff != null && !groupIdsToDeaff.isEmpty()) {
            deaffAllAndWait(groupIdsToDeaff);
        }
        if (sdsSessions != null) {
            sdsSessions.stop();   // BYE 要在 REGISTER expires=0 之前送出
        }
        if (presenceETag != null) {
            sendPresencePublish("closed", 0, presenceETag);
        }
        unregisterCSeq = sendRegister(0);
        cancelTask(logoutTimeoutTask);
        logoutTimeoutTask = REFRESH_SCHEDULER.schedule(this::finishLogout, LOGOUT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
    }

    private void deaffAllAndWait(List<String> groupIds) {
        List<String> callIds = new ArrayList<>();
        for (String g : groupIds) {
            if (g == null || g.isEmpty()) {
                continue;
            }
            String groupId = g.split("@")[0];   // PIDF 內會自動補 "@server"
            try {
                callIds.add(sendPUBLISH(groupId, false));
                System.out.println("[logout] de-affiliation sent: " + groupId);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        long deadline = System.currentTimeMillis() + DEAFF_WAIT_MS;
        while (System.currentTimeMillis() < deadline) {
            boolean anyPending = false;
            for (String id : callIds) {
                if (pendingAffPublish.containsKey(id)) {
                    anyPending = true;
                    break;
                }
            }
            if (!anyPending) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        System.out.println("[logout] de-affiliation responses not all received within " + DEAFF_WAIT_MS + " ms, continue logout");
    }

    /** 已登出：不再接受或發起通話，也不再處理無線電端轉來的內容 */
    boolean isLoggedOut() {
        return loggedOut;
    }

    private void endAllCalls() {
        for (String callId : incomingCalls.keySet()) {
            rejectIncomingCall(callId, Response.TEMPORARILY_UNAVAILABLE);
        }
        session.releasesession();   // 送 BYE / CANCEL，並結束無線電端正在進行的發話
    }

    private void finishLogout() {
        if (regState.get() != RegState.UNREGISTERING) {
            return;
        }
        cancelTask(logoutTimeoutTask);
        logoutTimeoutTask = null;
        presenceETag = null;
        unregisterCSeq = -1;
        pendingAffPublish.clear();
        changeState(RegState.IDLE, null);
    }

    /** 登入失敗：停止續約並通知 UI。 */
    private void failLogin(String reason) {
        cancelTask(registerTask);
        cancelTask(presenceTask);
        registerTask = null;
        presenceTask = null;
        changeState(RegState.FAILED, reason);
    }

    /** 第一次 REGISTER 成功後開始 presence PUBLISH（每 expires/2 續約）。 */
    private void startPresence() {
        cancelTask(presenceTask);
        presenceETag = null;
        long period = Math.max(PRESENCE_EXPIRES / 2, 5);
        presenceTask = REFRESH_SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                sendPresencePublish("open", PRESENCE_EXPIRES, presenceETag);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }, 0, period, TimeUnit.SECONDS);
    }

    private static void cancelTask(ScheduledFuture<?> f) {
        if (f != null) {
            f.cancel(false);
        }
    }
    
    private ArrayList<ViaHeader> createViaHeader() {
        ArrayList<ViaHeader> viaHeaders = new ArrayList<ViaHeader>();
        try {
            ViaHeader myViaHeader = headerFactory.createViaHeader(registerContactAddress.split(":")[0], Integer.parseInt(registerContactAddress.split(":")[1]), transport, Utils.getInstance().generateBranchId());
            myViaHeader.setRPort();
            viaHeaders.add(myViaHeader);
        }
        catch (ParseException e2) {
            e2.printStackTrace();
        }
        catch (InvalidArgumentException e3) {
            e3.printStackTrace();
        }
        return viaHeaders;
    }
    
    private Address createContactAddress() {
        try {
            return addressFactory.createAddress("sip:" + sipUserName + "@" + registerContactAddress + ";transport=tcp");
        }
        catch (ParseException e2) {
            return null;
        }
    }
    
    private byte[] inputStreamToBytes(InputStream inputStream) throws IOException {
        int nRead;
        byte[] data = new byte[16384];
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, nRead);
        }
        buffer.flush();
        return buffer.toByteArray();
    }
    
    /** 送出 aff / de-aff PUBLISH，回傳 Call-ID。 */
    public String sendPUBLISH(String groupURI, boolean affiliation) throws ParseException, InvalidArgumentException, SipException {
//        AddressFactory addressFactory = addressFactory.addressFactory;
        SipProvider sipProvider = this.sipProvider;
//        MessageFactory messageFactory = SipClient.messageFactory;
//        HeaderFactory headerFactory = SipClient.headerFactory;
        URI publishURI = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp).getURI();
        CallIdHeader callIdheader = sipProvider.getNewCallId();
        CSeqHeader cSeqHeader = headerFactory.createCSeqHeader((long) affPublishCSeq.incrementAndGet(), "PUBLISH");
        Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
        String tag = Utils.getInstance().generateTag();
        FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, tag);
        ToHeader toHeader = headerFactory.createToHeader(fromAddress, null);
        ArrayList<ViaHeader> viaList = createPublishViaHeader();
        MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
        Request request = messageFactory.createRequest(publishURI, "PUBLISH", callIdheader, cSeqHeader, 
            fromHeader, toHeader, viaList, maxForwardsHeader);
        // Contact 與 REGISTER 使用同一個位址（NAT 修正後也一致）
        Address localAddress = this.createContactAddress();
        ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
        contactHeader.setParameter("isfocus", null);
        request.setHeader((Header)contactHeader);
        SIPRequest sipRequest = (SIPRequest)request;
        if (affiliation) {
          EventHeader eventHeader = headerFactory.createEventHeader("affiliation");
          sipRequest.setHeader((Header)eventHeader);
        } else {
          EventHeader eventHeader = headerFactory.createEventHeader("de-affiliation");
          sipRequest.setHeader((Header)eventHeader);
        } 
        AcceptHeader acceptheader = headerFactory.createAcceptHeader("application", "pidf+xml");
        sipRequest.setHeader((Header)acceptheader);
        SipURI userURI = addressFactory.createSipURI(sipUserName, RemoteIp);
        Address userURIaddr = addressFactory.createAddress((URI)userURI);
        PAssertedIdentityHeader PAI = HEADER_FACTORY_IMPL.createPAssertedIdentityHeader(userURIaddr);
        sipRequest.setHeader((Header)PAI);
        sipRequest.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcptt"));
        if (affiliation) {
          ExpiresHeader eh = headerFactory.createExpiresHeader(2147483647);
          sipRequest.setHeader((Header)eh);
        } else {
          ExpiresHeader eh = headerFactory.createExpiresHeader(0);
          sipRequest.setHeader((Header)eh);
        } 
        Content mcpttinfoContent = PublishMcpttinfocContent();
        Content pidfContent = PublishPidfContent(groupURI);
        List<Content> contents = new ArrayList<>();
        contents.add(mcpttinfoContent);
        contents.add(pidfContent);
        setMutiPartContents((Request)sipRequest, contents);
        if (SIP_STACK_TRACE) {
            System.out.println(sipRequest);
        }
        String callId = callIdheader.getCallId();
        pendingAffPublish.put(callId, (affiliation ? "Affiliation:" : "De-affiliation:") + groupURI);
        try {
            SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction((Request)sipRequest);
            transaction.sendRequest();
        } catch (SipException e) {
            pendingAffPublish.remove(callId);
            throw e;
        }
        return callId;
      }
    
    private ArrayList<ViaHeader> createPublishViaHeader() {
        ArrayList<ViaHeader> viaHeaders = new ArrayList<>();
        try {
          ViaHeader myViaHeader = headerFactory.createViaHeader(registerContactAddress.split(":")[0], 
              localPort, transport, SipMessageUtils.generateNewBranchCode());
          viaHeaders.add(myViaHeader);
        } catch (ParseException e) {
          e.printStackTrace();
        } catch (InvalidArgumentException e) {
          e.printStackTrace();
        } 
        return viaHeaders;
      }
    
    private Content PublishPidfContent(String GroupURI) {
        String pid = String.valueOf(sipUserName) + "0000000000001";
        String tuple_id = "sip:" + sipUserName + "@" + RemoteIp;
        ArrayList<String> group_list = new ArrayList<>();
        group_list.add(GroupURI+ "@" + RemoteIp);
        try_pidf_factory pidf = new try_pidf_factory();
        String pidfxml = pidf.string_try_pidf_factory(String.valueOf(sipUserName) + "@" + RemoteIp, tuple_id, group_list, pid);
        try {
          return createContent(pidfxml, "application", "pidf+xml", null);
        } catch (ParseException e) {
          e.printStackTrace();
          return null;
        } 
      }
      
      private Content PublishMcpttinfocContent() {
        try_mcpttinfo_factory mcpttinfo = new try_mcpttinfo_factory();
        String mcpttinfoxml = mcpttinfo.string_try_mcpttinfo_factory("Normal", String.valueOf(sipUserName) + "@" + RemoteIp);
        try {
          return createContent(mcpttinfoxml, "application", "vnd.3gpp.mcptt-info+xml", null);
        } catch (ParseException e) {
          e.printStackTrace();
          return null;
        } 
      }
    
    public void sendPresencePublish(String onlineStatus, int expires, String eTag) {
        try {
            CallIdHeader callIdHeader;
            SipProvider sipProvider = this.sipProvider;
            if (publishCallId == null) {
                callIdHeader = sipProvider.getNewCallId();
                publishCallId = callIdHeader.getCallId();
            } else {
                callIdHeader = headerFactory.createCallIdHeader(publishCallId);
            }
            SipUri requestUri = SipMessageUtils.createSipUri(sipUserName, RemoteIp, RemotePort, null);
            CSeqHeader cSeqHeader = headerFactory.createCSeqHeader((long)(++publishCSeq), "PUBLISH");
            Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
            FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, myTag);
            ToHeader toHeader = headerFactory.createToHeader(fromAddress, null);
            ArrayList<ViaHeader> viaList = this.createViaHeader();
            MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
            Address localAddress = this.createContactAddress();
            ContentTypeHeader contentTypeHeader = headerFactory.createContentTypeHeader("application", "pidf+xml");
            Pidf pidf = new Pidf();
            pidf.setTupleId(sipUserName);
            pidf.setNote("My PIDF");
            pidf.setStatus(onlineStatus);
            pidf.setContactPriority("0.8");
            pidf.setEntityName(String.valueOf(sipUserName) + "@" + RemoteIp);
            pidf.setContact(localAddress.toString());
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Date curDate = new Date(System.currentTimeMillis());
            String dateTime = formatter.format(curDate);
            pidf.setTimeStamp(dateTime);
            pidf.addXmlns("urn:ietf:params:xml:ns:pidf");
            PIDFXmlBuilder pidfXmlBuilder = new PIDFXmlBuilder(pidf, "UTF-8");
            pidfXmlBuilder.setDebugMode(true);
            ByteArrayInputStream inputStream = new ByteArrayInputStream(pidfXmlBuilder.build().toByteArray());
            byte[] xmlRaw = this.inputStreamToBytes(inputStream);
            Request request = messageFactory.createRequest((URI)requestUri, "PUBLISH", callIdHeader, cSeqHeader, fromHeader, toHeader, (List)viaList, maxForwardsHeader, contentTypeHeader, xmlRaw);
            ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
            request.setHeader(contactHeader);
            EventHeader eventHeader = headerFactory.createEventHeader("presence");
            request.setHeader(eventHeader);
            ExpiresHeader expiresHeader = headerFactory.createExpiresHeader(expires);
            request.setHeader(expiresHeader);
            if (eTag != null) {
                SIPIfMatchHeader sipIfMatchHeader = headerFactory.createSIPIfMatchHeader(eTag);
                request.setHeader(sipIfMatchHeader);
            }
            ClientTransaction clientTransaction = sipProvider.getNewClientTransaction(request);
            clientTransaction.sendRequest();
        }
        catch (ParseException e2) {
            e2.printStackTrace();
        }
        catch (InvalidArgumentException e3) {
            e3.printStackTrace();
        }
        catch (IOException e4) {
            e4.printStackTrace();
        }
        catch (SAXException e5) {
            e5.printStackTrace();
        }
        catch (TransactionUnavailableException e6) {
            e6.printStackTrace();
        }
        catch (SipException e7) {
            e7.printStackTrace();
        }
    }
    
    /** 舊方法，沒有呼叫端；登出使用 {@link #logout()}。 */
    public void leave() {
        try {
            if (sipProvider != null && sipStack != null && sipFactory != null && EMRProvider != null) {
                sipStack.deleteListeningPoint(tcpListeningPoint);
                sipStack.deleteListeningPoint(udpListeningPoint);
                sipProvider.removeSipListener(this);
                EMRProvider.removeSipListener(this);
                sipStack.deleteSipProvider(sipProvider);
                sipStack.deleteSipProvider(EMRProvider);
                sipFactory.resetFactory();
                sipStack = null;
                sipProvider = null;
                EMRProvider = null;
//                instance = null;
                this.inviteTransaction = null;
                headerFactory = null;
                addressFactory = null;
                messageFactory = null;
                tcpListeningPoint = null;
                udpListeningPoint = null;
//                System.out.println("[SipClient][leave()] clear");
            }
        }
        catch (ObjectInUseException e2) {
            e2.printStackTrace();
        }
    }

    /** 送 REGISTER，回傳此次的 CSeq（失敗回傳 -1）。由排程與 SIP 執行緒呼叫，用 synchronized 保護 CSeq。 */
    public synchronized long sendRegister(int expires) {
        if (sipStack == null) {
            return -1;
        }
        AddressFactory addressFactory = this.addressFactory;
        SipProvider sipProvider = this.sipProvider;
        HeaderFactory headerFactory = this.headerFactory;
        try {
            Request request = this.createRegisterRequest();
            SIPRequest sipRequest = (SIPRequest)request;
            Address contactAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + registerContactAddress + ";transport=tcp");
            request.addHeader(headerFactory.createContactHeader(contactAddress));
            this.addRequireHeader(sipRequest, "pref");
            ArrayList<String> uAgentList = new ArrayList<String>();
            uAgentList.add("IWF-Client");
            uAgentList.add("/3GPP");
            this.addUserAgentHeader(sipRequest, uAgentList);
            ExpiresHeader eh = headerFactory.createExpiresHeader(expires);
            request.addHeader(eh);
            ClientTransaction transaction = sipProvider.getNewClientTransaction(request);
            transaction.sendRequest();
            return ((CSeqHeader) request.getHeader(CSeqHeader.NAME)).getSeqNumber();
        }
        catch (Exception e2) {
            e2.printStackTrace();
            return -1;
        }
    }
    
    private Request createRegisterRequest() throws ParseException, InvalidArgumentException {
        CallIdHeader callIdHeader;
        Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
        FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, myTag);
        Address toAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
        ToHeader toHeader = headerFactory.createToHeader(toAddress, null);
        ArrayList<ViaHeader> viaHeaders = this.createViaHeader();
        URI requestURI = addressFactory.createAddress("sip:" + RemoteEndpoint).getURI();
        if (registerCallId == null) {
            callIdHeader = sipProvider.getNewCallId();
            registerCallId = callIdHeader.getCallId();
        } else {
            callIdHeader = headerFactory.createCallIdHeader(registerCallId);
        }
        CSeqHeader cSeqHeader = headerFactory.createCSeqHeader((long)(++registerCSeq), "REGISTER");
        MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
        return messageFactory.createRequest(requestURI, "REGISTER", callIdHeader, cSeqHeader, fromHeader, toHeader, viaHeaders, maxForwardsHeader);
    }
    
    /** 送出 SDS SIP MESSAGE，回傳此則訊息的 Call-ID（供實驗 log 對應 200 OK）。 */
    public String sendMESSAGE(String targetname, String content, Boolean sendToGroup, String conversationid, String LMRMCid) throws ParseException, InvalidArgumentException, SipException {
        return sendMESSAGEWithIds(targetname, content, sendToGroup, conversationid, LMRMCid)[0];
    }

    /**
     * 送出 SDS MESSAGE，回傳 {Call-ID, messageID}。
     * Server 轉發時會換 Call-ID，但 body 裡的 messageID 不變，用來對應送出端與接收端的 log。
     */
    public String[] sendMESSAGEWithIds(String targetname, String content, Boolean sendToGroup, String conversationid, String LMRMCid) throws ParseException, InvalidArgumentException, SipException {
        return sendMESSAGEWithIds(targetname, content, sendToGroup, conversationid, LMRMCid, java.util.UUID.randomUUID().toString());
    }

    /** 同上，messageID 由呼叫端指定（MSRP 失敗改走 SIP 時要沿用原本的 messageID）。 */
    String[] sendMESSAGEWithIds(String targetname, String content, Boolean sendToGroup, String conversationid, String LMRMCid, String messageId) throws ParseException, InvalidArgumentException, SipException {
        SENT_BY_IWF.add(messageId);
//    	long nowNano = System.currentTimeMillis();
//		System.out.println("[begin]"+nowNano);
    	AddressFactory addressFactory = this.addressFactory;
	    SipProvider sipProvider = this.sipProvider;
	    MessageFactory messageFactory = this.messageFactory;
	    HeaderFactory headerFactory = this.headerFactory;
	    
	    String siptargetname ="";
	    if (targetname.contains("@")) {
	    	siptargetname = "sip:" + targetname;
	    } else {
	    	siptargetname = "sip:" + targetname + "@" + RemoteIp;
	    }
    
	    CallIdHeader callIdheader = sipProvider.getNewCallId();
	    // 多執行緒同時送出時，CSeq 需以原子方式遞增
	    CSeqHeader cSeqHeader = headerFactory.createCSeqHeader(messageCSeqCounter.incrementAndGet(), "MESSAGE");
	    Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
//	    Address fromAddress = addressFactory.createAddress("sip:" + LMRMCid + "@" + RemoteIp);
	    String tag = Utils.getInstance().generateTag();
	    FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, tag);
//	    String sipServer="";
//	    if (RemoteIp.contains(":")) {
//	        // 如果 RemoteIp 包含端口號，提取出 IP 地址部分
//	        sipServer = RemoteIp.split(":")[0];
//	    } else {
//	        sipServer = RemoteIp;
//	    }	
	    Address toAddress = addressFactory.createAddress(siptargetname);
	    ToHeader toHeader = headerFactory.createToHeader(toAddress, null);
	    URI publishURI = addressFactory.createAddress(siptargetname).getURI();
	    ArrayList<ViaHeader> viaList = createMessageViaHeader();
	    MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
	    Request request = messageFactory.createRequest(publishURI, "MESSAGE", callIdheader, cSeqHeader, 
	        fromHeader, toHeader, viaList, maxForwardsHeader);
	    
	    Address localAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + localIp + ":" + localPort + ";transport=tcp");
	    ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
//	    contactHeader.setParameter("isfocus", null);
	    request.setHeader((Header)contactHeader);
	    SIPRequest sipRequest = (SIPRequest)request;
	    
	    String acceptContactValue = "*;g.3gpp.mcdata.sds;require;explicit";
        Header acceptContactHeader = headerFactory.createHeader("Accept-Contact", acceptContactValue);
        String acceptContactValue2 = "*;g.3gpp.icsi-ref=\"urn:urn-7:3gpp-service.ims.icsi.mcdata.sds\";require;explicit"; // 替换为实际需要的值
        Header acceptContactHeader2 = headerFactory.createHeader("Accept-Contact", acceptContactValue2);
        request.addHeader(acceptContactHeader);
        request.addHeader(acceptContactHeader2);
	    

	    sipRequest.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcdata.sds"));
	    List<Content> contents = new ArrayList<>();
	    if(!sendToGroup) {
	    	Content resourceContent = MessageDataresourcecontent(siptargetname);
	    	contents.add(resourceContent);
	    }
	    
	    // mcdata-info 的群組與 conversationID 用同一個 群組@網域，server 才對得起來
	    SdsConversation conversation = conversation(sendToGroup, targetname);
	    Content mcdatainfoContent = MessageMcdatainfocContent(conversation.target, sendToGroup, "sds", LMRMCid);
	    if (conversationid == null || conversationid.isEmpty()) {
	        conversationid = conversation.id;
	    }
	    Content signallingContent = MessageDatasignallingcontent(conversationid, LMRMCid, messageId);
	    Content DataPayloadContent = MessageDataPayloadcontent(content, "TEXT", true);
//	    Content DataPayloadContent = MessageDataPayloadcontentbyte(content, "text", true);//?text
//    
	    contents.add(mcdatainfoContent);//
	    contents.add(signallingContent);
	    contents.add(DataPayloadContent);
	    setMutiPartContents((Request)sipRequest, contents);
	     
//	    System.out.println("[sendmessage]"+sipRequest);
	    String sdsCallId = callIdheader.getCallId();
	    int sdsBytes = content.getBytes(StandardCharsets.UTF_8).length;
	    long sdsTime = System.currentTimeMillis();
	    TransferLog.write(sdsTime, "SEND_BEGIN", TransferLog.SDS_SIG, sipUserName, targetname, messageId, sdsCallId, 0, sdsBytes, 0, "ok", "");
	    pendingMessages.put(sdsCallId, new Object[] {TransferLog.SDS_SIG, targetname, messageId, sdsTime, sdsBytes});
	    try {
	        SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction((Request)sipRequest);
	        transaction.sendRequest();
	    } catch (SipException | RuntimeException e) {
	        logMessageEnd(sdsCallId, false, "send_error:" + e.getMessage());
	        throw e;
	    }
	    return new String[] { callIdheader.getCallId(), messageId };
    }
    
   
    
    private ArrayList<ViaHeader> createMessageViaHeader() {
	    ArrayList<ViaHeader> viaHeaders = new ArrayList<>();
	    try {
	      ViaHeader myViaHeader = headerFactory.createViaHeader(registerContactAddress.split(":")[0], 
	          localPort, transport, SipMessageUtils.generateNewBranchCode());
	      myViaHeader.setRPort();
	      viaHeaders.add(myViaHeader);
	    } catch (ParseException e) {
	      e.printStackTrace();
	    } catch (InvalidArgumentException e) {
	      e.printStackTrace();
	    } 
	    return viaHeaders;
	  }
    
    private Content MessageMcdatainfocContent(String GroupURI, Boolean sendToGroup) {
	    ArrayList<String> group_list = new ArrayList<>();
	    group_list.add(GroupURI);
	    try_mcdatainfo_factory pidf = new try_mcdatainfo_factory();
	    String pidfxml="";
	    if(sendToGroup) {
	    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal","",GroupURI, String.valueOf(sipUserName) + "@" + RemoteIp);
	    }else {
	    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",String.valueOf(sipUserName) + "@" + RemoteIp,"sds");
	    }
	    System.out.println("[pid]"+pidfxml);
	    try {
	    	return createContent(pidfxml, "application", "vnd.3gpp.mcdata-info+xml", null);
	    } catch (ParseException e) {
	    	e.printStackTrace();
	      	return null;
	    } 
	}
    
    private Content MessageMcdatainfocContent(String GroupURI, Boolean sendToGroup, String mcdatatype, String LMRMCid) {
	    try_mcdatainfo_factory pidf = new try_mcdatainfo_factory();
	    String pidfxml="";
	    if(sendToGroup) {
	    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",GroupURI, String.valueOf(sipUserName) + "@" + RemoteIp, mcdatatype);
//	    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",GroupURI, String.valueOf(LMRMCid) + "@" + RemoteIp, mcdatatype);
	    }else {
	    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",String.valueOf(sipUserName) + "@" + RemoteIp, mcdatatype);
//	    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",String.valueOf(LMRMCid) + "@" + RemoteIp, mcdatatype);
	    }
//	    System.out.println("[pid]"+pidfxml);
	    try {
	        return createContent(pidfxml, "application", "vnd.3gpp.mcdata-info+xml", null);
	    } catch (ParseException e) {
	        e.printStackTrace();
	        return null;
	    } 
	}
    

    private Content MessageDataresourcecontent(String receiver) {
  	  	try_mcdataresource_factory mcdatainfo = new try_mcdataresource_factory();
  		String mcpdatainfoxml = mcdatainfo.string_try_mcdataresource_factory("Normal", String.valueOf(receiver));
	    try {
	    	return createContent(mcpdatainfoxml, "application", "resource-lists+xml", null);
	    } catch (ParseException e) {
	    	e.printStackTrace();
	    	return null;
	    } 
    }
    
    private Content MessageDatasignallingcontent(String conversationid, String IWFID) {
        return MessageDatasignallingcontent(conversationid, IWFID, java.util.UUID.randomUUID().toString());
    }

    private Content MessageDatasignallingcontent(String conversationid, String IWFID, String messageId) {
  	  	try_mcdatasignalling_factory mcdatasignalling = new try_mcdatasignalling_factory();
//  	    String mcpdatasignallingxml = mcdatasignalling.string_try_mcdatasignalling_factory("Normal", String.valueOf(IWFID) + "@" + RemoteIp, conversationid);
  	  	String mcpdatasignallingxml = mcdatasignalling.string_try_mcdatasignalling_factory("Normal", String.valueOf(sipUserName) + "@" + RemoteIp, conversationid, messageId);
  	    try {
  	    	return createContent(mcpdatasignallingxml, "application", "vnd.3gpp.mcdata-signalling", null);
  	    } catch (ParseException e) {
  	    	e.printStackTrace();
  	    	return null;//application/vnd.3gpp.mcdata-payload
  	    } 
    }
    
    private Content MessageDataPayloadcontent(String content, String payloadtype, Boolean type) {
  	  	try_mcdatapayload_factory mcdatapayload = new try_mcdatapayload_factory();
  	    String mcpdatapayloadxml = mcdatapayload.string_try_mcdatapaylaod_factory("Normal", String.valueOf(sipUserName) + "@" + RemoteIp, content, payloadtype, type);
//  	    System.out.println(mcpdatapayloadxml);
  	    try {
  	    	return createContent(mcpdatapayloadxml, "application", "vnd.3gpp.mcdata-payload", null);
  	    } catch (ParseException e) {
  	    	e.printStackTrace();
  	      	return null;//application/vnd.3gpp.mcdata-payload
  	    } 
  	}
    
    private Content MessageDataPayloadcontentbyte(String content, String payloadtype, Boolean type) {
  		byte[] mcpdatapayload = try_mcdatapayload_factory.buildMcdataPayload("Normal", String.valueOf(sipUserName) + "@" + RemoteIp, content, payloadtype, type);
	    try {
	    	String base64Payload = Base64.getEncoder().encodeToString(mcpdatapayload);
	    	return createContent(base64Payload, "application", "vnd.3gpp.mcdata-payload", null);
	    } catch (ParseException e) {
	    	e.printStackTrace();
	    	return null;//application/vnd.3gpp.mcdata-payload
	    } 
  	}
    
    private void setMutiPartContents(Request request, List<Content> contents) throws ParseException {
        ContentType contentType = new ContentType("multipart", "mixed");
        contentType.setParameter("boundary", "boundary1");
        request.setContent(multipartBody(contents), contentType);
    }

    private static byte[] multipartBody(List<Content> contents) throws ParseException {
        ContentType contentType = new ContentType("multipart", "mixed");
        contentType.setParameter("boundary", "boundary1");
        MultipartMimeContentImpl multipartMimeContent = new MultipartMimeContentImpl(contentType);
        for (Content c2 : contents) {
            if (c2 == null) continue;
            multipartMimeContent.addContent(c2);
        }
        // 用 UTF-8 byte[] 設定 body：jain-sip 對物件型 content 用字元數算 Content-Length，含中文時會少算導致接收端 body 被截斷
        return multipartMimeContent.toString().getBytes(StandardCharsets.UTF_8);
    }
    
//    private void setMutiPartContents(Request request, List<Content> contents) throws ParseException {
//        ContentType contentType = new ContentType("multipart", "mixed");
//        // 🎯 1. 確保 boundary 名稱乾淨，可加上引號，避免接收端解析 Header 失敗
//        contentType.setParameter("boundary", "\"boundary1\"");
//        
//        MultipartMimeContentImpl multipartMimeContent = new MultipartMimeContentImpl(contentType);
//        
//        for (Content c2 : contents) {
//            if (c2 == null) continue;
//            multipartMimeContent.addContent(c2);
//        }
//        
//        request.setContent(multipartMimeContent, contentType);
//    }
    
    private Content createContent(String contentStr, String cType, String cSubType, String contentDisPosition) throws ParseException {
        ContentTypeHeader contentType = headerFactory.createContentTypeHeader(cType, cSubType);
        ContentImpl content = new ContentImpl(contentStr);
        content.setContentTypeHeader(contentType);
        if (contentDisPosition != null) {
            ContentDispositionHeader contentDispositionHeader = headerFactory.createContentDispositionHeader(contentDisPosition);
            content.setContentDispositionHeader(contentDispositionHeader);
        }
        return content;
    }
    
    public void sendInviteMSRP(String groupName, int expires, String message, String type, String receiver, mcdataSessionMode fileormessage) throws Throwable {
        sendInviteMSRP(groupName, expires, message, type, receiver, fileormessage,
                java.util.UUID.randomUUID().toString(), SEND_SLOT_WAIT_MS, null);
    }

    // ================= 共用的雙向 SDS session =================

    /** 收過的 SDS messageID（SIP 與 MSRP 共用），重複的不再處理 */
    private final SdsDuplicateFilter receivedSds = new SdsDuplicateFilter(20000);
    /** 這個 IWF（所有使用者）送出的 SDS messageID：之後從 MC 端收到同一則，不可再轉回無線電 */
    private static final SdsDuplicateFilter SENT_BY_IWF = new SdsDuplicateFilter(50000);
    /** 還沒有最終回應的共用 session INVITE，key = Call-ID */
    private final ConcurrentHashMap<String, ClientTransaction> sdsInvites = new ConcurrentHashMap<>();
    /** 由 server 邀請的共用 session：之後要主動離開時送的 BYE，key = Call-ID */
    private final ConcurrentHashMap<String, Request> sdsByes = new ConcurrentHashMap<>();
    private volatile SdsSessionManager sdsSessions;

    /** 由 UserSession 建立時呼叫一次 */
    SdsSessionManager createSdsSessions(mcdataservice.SdsRoutingManager routing) {
        sdsSessions = new SdsSessionManager(routing, new SdsSignalling(), sipUserName);
        return sdsSessions;
    }

    /** 與這個群組或使用者的對話；群組沒有帶網域時用 server 位址。 */
    SdsConversation conversation(boolean group, String target) {
        return SdsConversation.of(group, sipUserName, target, RemoteIp);
    }

    /** 共用 session 的 SEND 本文，與 SIP MESSAGE 的 signalling、payload 相同 */
    byte[] sdsMsrpBody(SdsConversation conversation, String text, String messageId) {
        SENT_BY_IWF.add(messageId);
        List<Content> contents = new ArrayList<>();
        contents.add(MessageDatasignallingcontent(conversation.id, "", messageId));
        contents.add(MessageDataPayloadcontent(text, "TEXT", true));
        try {
            return multipartBody(contents);
        } catch (ParseException e) {
            throw new IllegalStateException(e);
        }
    }

    private final class SdsSignalling implements SdsSessionManager.Signalling {
        @Override
        public String localIp() {
            return localIp;
        }

        @Override
        public String serverIp() {
            return RemoteIp;
        }

        @Override
        public String newCallId() {
            return sipProvider.getNewCallId().getCallId();
        }

        @Override
        public void invite(String callId, String conversation, boolean group, String target, String selfPath) throws Exception {
            String id = userPart(target);
            String type = group ? "group" : "one";
            SIPRequest invite = createSdsInvite(headerFactory.createCallIdHeader(callId), id, type, id, 70, mcdataSessionMode.MESSAGE);
            List<Content> contents = new ArrayList<>();
            if (!group) {
                contents.add(createResourceListmsrpContent("sip:" + id + "@" + RemoteIp));
            }
            contents.add(InviteMcdatainfocContent(target, type, "sds"));
            contents.add(MessageDatasignallingcontent(conversation, ""));
            contents.add(createContent(SdsSdp.local(localIp, selfPath), "application", "sdp", null));
            setMutiPartContents((Request) invite, contents);
            ClientTransaction transaction = sipProvider.getNewClientTransaction(invite);
            Dialog dialog = sipProvider.getNewDialog(transaction);
            sdsInvites.put(callId, transaction);
            try {
                dialog.sendRequest(transaction);
            } catch (Exception e) {
                sdsInvites.remove(callId);   // 沒送出去就不會有回應來移除它
                throw e;
            }
        }

        @Override
        public void cancel(String callId) {
            cancelInvite(sdsInvites.remove(callId));   // 之後才到的 200 會在 onInviteOK 回 ACK 與 BYE
        }

        @Override
        public void bye(String callId) {
            Request bye = sdsByes.remove(callId);
            if (bye == null) {
                sendMediaBye(callId);
                return;
            }
            try {
                sipProvider.getNewClientTransaction(bye).sendRequest();
            } catch (Exception e) {
                System.err.println("[SDS] send BYE failed: " + e);
            }
        }

        @Override
        public void answer(Object invite, String selfPath) throws Exception {
            ServerInvite in = (ServerInvite) invite;
            Response response = createMediaInviteOk(in.request, SdsSdp.local(localIp, selfPath));
            Request bye = createMcpttBye(in.request, response);
            String callId = in.request.getCallId().getCallId();
            if (bye != null) {
                sdsByes.put(callId, bye);
            }
            try {
                in.transaction.sendResponse(response);
            } catch (Exception e) {
                sdsByes.remove(callId);
                throw e;
            }
        }

        @Override
        public void reject(Object invite, int code) {
            ServerInvite in = (ServerInvite) invite;
            rejectMediaInvite(in.transaction, in.request, code);
        }

        @Override
        public void received(String callId, String messageId, byte[] body) {
            sdsReceived(TransferLog.SDS_MEDIA, new String(body, StandardCharsets.UTF_8), messageId, callId,
                    System.currentTimeMillis(), null);
        }
    }

    /** 等待最終回應的 server INVITE */
    private static final class ServerInvite {
        final SIPServerTransactionImpl transaction;
        final SIPRequest request;

        ServerInvite(SIPServerTransactionImpl transaction, SIPRequest request) {
            this.transaction = transaction;
            this.request = request;
        }
    }

    /** 對還沒有最終回應的 INVITE 送 CANCEL；server 還沒回過 1xx 時不能送，之後的 200 會以 ACK + BYE 結束。 */
    private void cancelInvite(ClientTransaction invite) {
        if (invite == null || invite.getState() != javax.sip.TransactionState.PROCEEDING) {
            return;
        }
        try {
            sipProvider.getNewClientTransaction(invite.createCancel()).sendRequest();
        } catch (Exception e) {
            System.err.println("[SIP] send CANCEL failed: " + e);
        }
    }

    /** SDS / FD media plane 的 INVITE（只有 header，內容由呼叫端設定） */
    private SIPRequest createSdsInvite(CallIdHeader callIdHeader, String groupName, String type, String receiver, int expires,
            mcdataSessionMode fileormessage) throws Exception {
        String service = fileormessage == mcdataSessionMode.FILE ? "fd" : "sds";
        URI to = addressFactory.createAddress("sip:" + ("one".equals(type) ? receiver : groupName) + "@" + RemoteIp).getURI();
        Request request = messageFactory.createRequest(to, Request.INVITE, callIdHeader,
                headerFactory.createCSeqHeader(++inviteCSeq, Request.INVITE),
                headerFactory.createFromHeader(addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp), myTag),
                headerFactory.createToHeader(addressFactory.createAddress(to.toString()), null),
                createInviteViaHeader(), headerFactory.createMaxForwardsHeader(70));
        ContactHeader contactHeader = headerFactory.createContactHeader(createContactAddress());
        contactHeader.setParameter("g.3gpp.mcdata." + service, null);
        contactHeader.setParameter("g.3gpp.icsi-ref", null);
        contactHeader.setParameter("isfocus", null);
        request.setHeader((Header) contactHeader);
        request.addHeader(headerFactory.createHeader("Accept-Contact",
                "*;g.3gpp.icsi-ref=\"urn:urn-7:3gpp-service.ims.icsi.mcdata." + service + "\";require;explicit"));
        request.addHeader(headerFactory.createHeader("Accept-Contact", "*;g.3gpp.mcdata.fd;require;explicit"));
        request.addHeader((Header) headerFactory.createExpiresHeader(expires));
        for (String method : new String[] {Request.INVITE, Request.ACK, Request.CANCEL, Request.OPTIONS, Request.REFER,
                Request.MESSAGE, Request.SUBSCRIBE, Request.INFO, Request.BYE}) {
            request.addHeader(headerFactory.createAllowHeader(method));
        }
        request.setHeader((Header) headerFactory.createAcceptHeader("application/sdp", "vnd.3gpp.mcptt-info+xml"));
        request.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcdata." + service));
        Supported supported = new Supported();
        supported.setOptionTag("timer");
        request.setHeader((Header) supported);
        return (SIPRequest) request;
    }

    private ClientMsrpSession sendInviteMSRP(String groupName, int expires, String message, String type, String receiver, mcdataSessionMode fileormessage,
            String messageId, long slotWaitMs, java.util.function.Consumer<FdHttpTransfer.Result> onResult) throws Exception {
      	ClientMsrpSession msrp = null;
      	try {
      		{	// 每則訊息一個 INVITE、一條連線；以 Call-ID 區分，等待接通期間送的訊息不會被丟掉
//      				System.out.println("[targetName]"+targetName);
//      				System.out.println("[targetName]"+groupName);
    	    		CallIdHeader callIdHeader = sipProvider.getNewCallId();
    	    		String callId = callIdHeader.getCallId();
    	    		SENT_BY_IWF.add(messageId);
    	    		msrp = openSendSession(TransferLog.SDS_MEDIA, receiver, messageId, callId, slotWaitMs);
    	    		msrp.setOnResult(onResult);
    	    		msrp.setPendingText(message);
    	    		msrp.begin();
    	    		SIPRequest sipRequest = createSdsInvite(callIdHeader, groupName, type, receiver, expires, fileormessage);
    				List<Content> contents = new ArrayList<>();
    				boolean msrpIsOne = "one".equals(type);
    				Content signallingContent = MessageDatasignallingcontent(
    						conversation(!msrpIsOne, msrpIsOne ? receiver : groupName).id, "", messageId);
    				contents.add(signallingContent);
    				if(fileormessage == mcdataSessionMode.FILE) {
    					Content mcdatainfoContent = InviteMcdatainfocContent(groupName+ "@" + RemoteIp ,type, "fd");
        				contents.add(mcdatainfoContent);
    				}else {
    					Content mcdatainfoContent = InviteMcdatainfocContent(groupName + "@" + RemoteIp,type, "sds");
        				contents.add(mcdatainfoContent);
    				}
    				
    				SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction(sipRequest);
    				Dialog dialog = sipProvider.getNewDialog(transaction);
    				long sessionId = System.currentTimeMillis();
    		
    				
    				Content sdpContent = createMsrpRequestSDPContent(sessionId, message, callIdHeader.toString());
    		
    		    
    				
					if(type.equals("one")) {
//						System.out.println("[one]");
    					Content resourceListContent = createResourceListmsrpContent("sip:" + receiver + "@" + RemoteIp);
    					contents.add(resourceListContent);
    				}
    				 // 将SDP内容添加到内容列表
    				contents.add(sdpContent);
    		
    				setMutiPartContents((Request)sipRequest, contents);
    	
    				this.inviteTransaction = (ClientTransaction)transaction;
    				dialog.sendRequest(transaction);
    				return msrp;
    			}
      	} catch (Exception p) {
      		if (msrp != null) {
      			msrp.fail("invite_error:" + p.getMessage());
      		}
      		throw p;   // 讓呼叫端計入失敗
      	}
          //return mediaSipSession;
      }

    /** 等送出名額的上限（呼叫端都是背景執行緒）；等不到就不送並記 skip */
    private static final long SEND_SLOT_WAIT_MS = Long.getLong("iwf.msrp.sendSlotWaitMs", 5000L);

    /**
     * 送 INVITE 之前先取得名額並登記（key = Call-ID）。名額已滿時記一行 SEND_END,...,skip 並丟例外。
     */
    private ClientMsrpSession openSendSession(String logType, String peer, String messageId, String callId, long waitMs) {
        long queueStart = System.currentTimeMillis();
        boolean got = false;
        try {
            got = MsrpThreadPoolManager.SEND_SLOTS.tryAcquire(waitMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!got) {
            TransferLog.write(System.currentTimeMillis(), "SEND_END", logType, sipUserName, peer, messageId, callId,
                    0, -1, 0, "skip", "no_send_slot");
            long now = System.currentTimeMillis();
            TransferLog.writeTiming(now, logType, sipUserName, peer, messageId, callId, 0, now - queueStart,
                    -1, -1, -1, -1, 0, "skip", "no_send_slot");
            throw new IllegalStateException("MSRP send slots full (" + MsrpThreadPoolManager.MAX_SEND + ")");
        }
        ClientMsrpSession s = new ClientMsrpSession(true, logType, RemoteIp, sipUserName, peer, messageId, callId,
                MsrpThreadPoolManager.SEND_SLOTS, x -> {
                    clientSessionMap.remove(callId, x);
                    endMediaDialog(callId, x.endedWithoutAck() ? NO_ACK_BYE_DELAY_MS : 0);
                });
        s.setQueueMs(System.currentTimeMillis() - queueStart);
        clientSessionMap.put(callId, s);
        return s;
    }
    
    private Content createMsrpRequestSDPContent(long sessionId, String message, String Call) throws ParseException, SocketException, UnknownHostException, InternalErrorException {
//		InetAddress myAddress = InetAddress.getByName(localIp);
//		activeSession = javax.net.msrp.Session.create(false, false, myAddress);
//		String[] parts1 = Call.split(":");
//		sessionmsrpmessageMap.put(parts1[1].trim(), message);
	
//		java.net.URI javaNetUri = activeSession.getURI();
//		String msrpuri = javaNetUri.toString();
//		String[] parts = msrpuri.split(":");
		String contenttype = "message";
		String sdpData = "v=0\r\n" +
				"o=- " + sessionId + " 1 IN IP4 " + RemoteIp + "\r\n" +
				"s= -\r\n" +
				"c=IN IP4 " + RemoteIp + "\r\n" +
				"t=0 0\r\n" +
//				"m="+contenttype+" "+parts[2]+" TCP/MSRP *\r\n" + 
//				"a=path:"+msrpuri+"\r\n"+
				"a=sendonly\r\n"+
				"a=accept-types:application/vnd.3gpp.mcdata-signalling application/vnd.3gpp.mcdata-payload\r\n"+
				"a=setup:active\r\n";     
      return createContent(sdpData, "application", "sdp", null); //}
  }
  
  private Content InviteMcdatainfocContent(String GroupURI, String grouptype, String sdsorfd) {
	  	ArrayList<String> group_list = new ArrayList<>();
		    group_list.add(GroupURI);
		    try_mcdatainfo_factory pidf = new try_mcdatainfo_factory();
		    String pidfxml="";
		    if("group".equals(grouptype)) {
//		    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal","",GroupURI, String.valueOf(sipUserName) + "@" + RemoteIp);
		    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",GroupURI,String.valueOf(sipUserName) + "@" + RemoteIp, sdsorfd);
//		    	System.out.println("[pidxml]");
	    	}else {
		    	pidfxml = pidf.string_try_mcdatainfo_factory("Normal",String.valueOf(sipUserName) + "@" + RemoteIp,sdsorfd);
		    }
//		    System.out.println("////////"+pidfxml);
		    try {
		      return createContent(pidfxml, "application", "vnd.3gpp.mcdata-info+xml", null);
		    } catch (ParseException e) {
		      e.printStackTrace();
		      return null;
		    } 
	    }
    
    /** 舊方法，沒有呼叫端；發起群組通話使用 {@link #sendInvite2}。 */
    public void sendInvite(String groupName, String sipServer, int expires) throws Throwable {

//    	System.out.println("[localIp]1 "+this.localIp);
//        MediaSipSession mediaSipSession = cancelMediaSession(sipUserName, sipServer);//避免有相同的session
//    	MediaSipSession mediaSipSession = cancelMediaSession(groupName, sipServer);
//    	MediaSipSession mediaSipSession = cancelMediaSession(sipUserName, sipServer);

//    	if (sipStack == null)
//        	return null; 
        try {
        	AddressFactory addressFactory = this.addressFactory;
        	SipProvider sipProvider = this.sipProvider;
        	MessageFactory messageFactory = this.messageFactory;
        	HeaderFactory headerFactory = this.headerFactory;
        	String conferenceFactoryUri = groupName;
        	conferenceFactoryUri = String.valueOf(conferenceFactoryUri) + "_preestablished";
        	SipUri sipUri1 = SipMessageUtils.createSipUri(conferenceFactoryUri, RemoteIp, RemotePort, null);
        	((Parameters)sipUri1).setParameter("session", "prearranged");
        	CallIdHeader callIdHeader = sipProvider.getNewCallId();
        	inviteCSeq++;
        	CSeqHeader cSeqHeader = headerFactory.createCSeqHeader(inviteCSeq, "INVITE");
        	Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
//        	 myTag = SipMessageUtils.generateNewTag();
        	FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, myTag);
        	if ((sipServer.split(":")).length == 2)
        		sipServer = sipServer.split(":")[0]; 
        	Address toAddress = addressFactory.createAddress("sip:" + groupName + "@" + sipServer);
        	ToHeader toHeader = headerFactory.createToHeader(toAddress, null);
        	ArrayList<ViaHeader> viaList = createInviteViaHeader();
        	MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
        	Request request = messageFactory.createRequest((URI)sipUri1, "INVITE", callIdHeader, cSeqHeader, 
        			fromHeader, toHeader, viaList, maxForwardsHeader);
        	
        	Address localAddress = createContactAddress();
        	ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
        	contactHeader.setParameter("isfocus", null);
        	request.setHeader((Header)contactHeader);
        	SIPRequest sipRequest = (SIPRequest)request;
        	AcceptHeader acceprheader = headerFactory.createAcceptHeader("application/sdp", "vnd.3gpp.mcptt-info+xml");
        	sipRequest.setHeader((Header)acceprheader);
        	SipURI userURI = addressFactory.createSipURI(sipUserName, RemoteIp);
        	Address userURIaddr = addressFactory.createAddress((URI)userURI);
        	HeaderFactoryImpl headerfactoryImpl = new HeaderFactoryImpl();
        	PAssertedIdentityHeader PAI = headerfactoryImpl.createPAssertedIdentityHeader(userURIaddr);
        	sipRequest.setHeader((Header)PAI);
        	sipRequest.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcptt"));
        	Supported supported = new Supported();
        	supported.setOptionTag("timer");
        	sipRequest.setHeader((Header)supported);
        	SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction((Request)sipRequest);
        	Dialog dialog = sipProvider.getNewDialog((Transaction)transaction);
        	String target = "sip:" + groupName + "@" + sipServer;
        	SipUri targetSipUri = SipMessageUtils.createSipUri(groupName, sipServer, -1, null);
        	long sessionId = System.currentTimeMillis();
        	
        	MediaSipSession mediaSipSession = new MediaSipSession(callIdHeader.getCallId(), myTag, null, target, 
        			targetSipUri, false);//begin
        	
        	Content mcpttinfoContent = InviteMcpttinfocContent();
//        	System.out.println("[proxy begin]");

        	Content sdpContent = createRequestSDPContent(sessionId, mediaSipSession);//socket無使用
//        	System.out.println("[proxy end]");
        	Content resourceListContent = createResourceListContent(target);
//        	if (sdpContent == null)
//        		return null; 
        	List<Content> contents = new ArrayList<>();
        	contents.add(mcpttinfoContent);
        	contents.add(sdpContent);
        	contents.add(resourceListContent);
        	setMutiPartContents((Request)sipRequest, contents);
          
        	mediaSipSession.setInviteTransacation((Transaction)transaction);
        	mediaSipSession.getUserActiveMap().put(fromAddress.getURI().toString(), "in");
        	mediaSipSessionMap.put(mediaSipSession.getCallId(), mediaSipSession);
        	groupNameToSessionMap.put(groupName+ "@" + sipServer, mediaSipSession);   
//        	ClientTransaction inviteTransaction = (ClientTransaction)transaction;
        	this.inviteTransaction = (ClientTransaction)transaction;
        	System.out.println("[SEND INVITE] Transaction: " + transaction);
        	System.out.println("[SEND INVITE] Transaction Branch ID: " + (transaction).getBranchId());
        	if (dialog != null) {
        	    System.out.println("[SEND INVITE] Dialog ID: " + dialog.getDialogId());
        	    System.out.println("[SEND INVITE] Dialog State: " + dialog.getState());
        	}
//        	transaction.sendRequest();
        	dialog.sendRequest((ClientTransaction)transaction);
        } catch (ParseException e) {
        	e.printStackTrace();
        } catch (InvalidArgumentException e) {
        	e.printStackTrace();
        } catch (Exception p) {
        	p.printStackTrace();
        } 
    }
    
    /**
     * 主動發起群組通話。之後有兩種接通方式：200 OK 帶 SDP 時直接建立媒體；
     * 沒帶時等 server 反向送來的 INVITE（同群組會取代這一通）。失敗或逾時會釋放資源並通知 UserSession。
     */
    public void sendInvite2(String groupName, String sipServer, int expires) throws Throwable {
        if (loggedOut) {
            return;
        }
        if (sipServer.split(":").length == 2) {
            sipServer = sipServer.split(":")[0];
        }
        CallIdHeader callIdHeader = sipProvider.getNewCallId();
        String fromTag = SipMessageUtils.generateNewTag();
        String target = "sip:" + groupName + "@" + sipServer;
        MediaSipSession call = new MediaSipSession(callIdHeader.getCallId(), fromTag, null, target,
                SipMessageUtils.createSipUri(groupName, sipServer, -1, null), false);
        // 先登記再準備 socket：準備期間登出或換群組時才結束得掉
        mediaSipSessionMap.put(call.getCallId(), call);
        groupNameToSessionMap.put(groupName + "@" + sipServer, call);
        call.setSetupTimer(MediaSipSession.TIMERS.schedule(() -> {
            if (!call.isActive()) {
                failCall(call, "timeout");
            }
        }, UserSession.LMR_SETUP_WAIT_MS, TimeUnit.MILLISECONDS));
        try {
            SipUri requestUri = SipMessageUtils.createSipUri(groupName + "_preestablished", RemoteIp, RemotePort, null);
            ((Parameters) requestUri).setParameter("session", "prearranged");
            Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
            inviteCSeq++;
            Request request = messageFactory.createRequest((URI) requestUri, Request.INVITE, callIdHeader,
                    headerFactory.createCSeqHeader((long) inviteCSeq, Request.INVITE),
                    headerFactory.createFromHeader(fromAddress, fromTag),
                    headerFactory.createToHeader(addressFactory.createAddress(target), null),
                    createInviteViaHeader(), headerFactory.createMaxForwardsHeader(70));
            ContactHeader contactHeader = headerFactory.createContactHeader(createContactAddress());
            contactHeader.setParameter("isfocus", null);
            request.setHeader(contactHeader);
            request.setHeader(headerFactory.createAcceptHeader("application/sdp", "vnd.3gpp.mcptt-info+xml"));
            request.setHeader(HEADER_FACTORY_IMPL.createPAssertedIdentityHeader(
                    addressFactory.createAddress(addressFactory.createSipURI(sipUserName, RemoteIp))));
            request.setHeader(headerFactory.createHeader("P-Preferred-Service", MCPTT_SERVICE));
            Supported supported = new Supported();
            supported.setOptionTag("timer");
            request.setHeader(supported);

            List<Content> contents = new ArrayList<>();
            contents.add(InviteMcpttinfocContent());
            contents.add(createRequestSDPContent(System.currentTimeMillis(), call));
            contents.add(createResourceListContent(target));
            setMutiPartContents(request, contents);
            call.getUserActiveMap().put(fromAddress.getURI().toString(), "in");

            ClientTransaction transaction = sipProvider.getNewClientTransaction(request);
            Dialog dialog = sipProvider.getNewDialog(transaction);   // 之後的 ACK 與 BYE 需要
            call.setInviteTransacation(transaction);
            if (!call.isEnded()) {
                dialog.sendRequest(transaction);
            }
        } catch (Exception e) {
            if (!call.isEnded()) {
                e.printStackTrace();
            }
            failCall(call, "cannot send INVITE: " + e);
        }
    }

    private Content createResourceListmsrpContent(String target) throws ParseException {
        try {
//          String groupName = target.substring(target.indexOf("sip:") + 4, target.indexOf("@"));
//          String domain = target.substring(target.indexOf("@") + 1, target.length());

              String str = createResourceListString(target);
              return createContent(str, "application", "resource-lists+xml", "recipient-list");
        } catch (Exception e) {
          e.printStackTrace();
        } 
        return null;
      }
    
    public void printsessioncount() {
		System.out.println("[media plane] 進行中連線: " + clientSessionMap.size()
				+ "，可用名額 送/收: " + MsrpThreadPoolManager.SEND_SLOTS.availablePermits()
				+ "/" + MsrpThreadPoolManager.RECV_SLOTS.availablePermits());
//	    String targetName2 = "2024_10_3_989299@140.113.110.221:LMRRO1";
//		ClientMsrpSession session2 = clientSessionMap.get(targetName2);
////		String targetName3 = "test2:LMRRO2";
////		ClientMsrpSession session3 = clientSessionMap.get(targetName3);
//		if (session2 != null) {
////	        System.out.println("receiver1 count: " + session2.getReceivedMessageCount());
//	    } else {
//	        System.out.println("receiver1 session not found for " + targetName2);
//	    }

	}
    
    private String createResourceListString(String remoteInfo) throws SAXException {
        ResourceList resourceList = new ResourceList();
        resourceList.addXmlns("urn:ietf:params:xml:ns:resource-lists");
        resourceList.addXmlnsCpList("urn:ietf:params:xml:ns:copycontrol");
//        for (String uri : remoteInfo.getUserEntries())
          resourceList.addEntry(remoteInfo, "to"); 
        ResourceListXmlBuilder listXmlBuilder = new ResourceListXmlBuilder("UTF-8", resourceList);
        byte[] bytes = listXmlBuilder.build().toByteArray();
        return new String(bytes);
      }
    
    private Content createResourceListContent(String target) throws Throwable {
        try {
            String groupName = target.substring(target.indexOf("sip:") + 4, target.indexOf("@"));
            String domain = target.substring(target.indexOf("@") + 1, target.length());
            getGroupMember groupmember = new getGroupMember();
            groupmember.getGroupMember(sipUserName, groupName, domain);
            this.remoteInfoList = getGroupMember.getgroupmember();
            Iterator<RemoteInfo> iterator = this.remoteInfoList.iterator();
            if (iterator.hasNext()) {
                RemoteInfo remoteInfo = iterator.next();
                if (remoteInfo.getSipAddr() != null && !remoteInfo.getSipAddr().equals(target)) {
                    String resourceListString = this.createResourceListString(remoteInfo);
                    return this.createContent(resourceListString, "application", "resource-list+xml", "recipient-list");
                }
                String resourceListString = this.createResourceListString(remoteInfo);
                return this.createContent(resourceListString, "application", "resource-list+xml", "recipient-list");
            }
        }
        catch (Exception e2) {
            e2.printStackTrace();
        }
        return null;
    }

    private String createResourceListString(RemoteInfo remoteInfo) throws SAXException {
        ResourceList resourceList = new ResourceList();
        resourceList.addXmlns("urn:ietf:params:xml:ns:resource-lists");
        resourceList.addXmlnsCpList("urn:ietf:params:xml:ns:copycontrol");
        for (String uri : remoteInfo.getUserEntries()) {
            resourceList.addEntry(uri, "to");
        }
        ResourceListXmlBuilder listXmlBuilder = new ResourceListXmlBuilder("UTF-8", resourceList);
        byte[] bytes = listXmlBuilder.build().toByteArray();
        return new String(bytes);
    }
    
    public Content createRequestSDPContent(long sessionId, MediaSipSession mediaSipSession) throws ParseException, SocketException {
        SimpleSessionDescription offerSDP = null;
        getPublicIpPort(mediaSipSession);
//	    offerSDP = createOffer(sessionId, this.pRtpPort, this.pRtcpPort, this.pIP);
        offerSDP = createOffer(sessionId, mediaSipSession.getprtpPport(), mediaSipSession.getprtcpPport(), this.pIP);
        if (offerSDP != null) {
            return createContent(offerSDP.encode(), "application", "sdp", null);
        }
        return null;
    }
    
    /** 建立這一通的 RTP / RTCP socket，並透過 STUN 取得對外位址；失敗時不留下 socket。 */
    public void getPublicIpPort(MediaSipSession mediaSipSession) throws SocketException {
        Random rand = new Random();
        for (int attempt = 1; ; attempt++) {
            int rtpPort = 12002 + 2 * rand.nextInt(5000);
            Proxy proxy = new Proxy();
            handler rtp = new handler();
            try {
                proxy.setting(this.localIpb, rtpPort, this.StunServer);
                rtp.setrouter(router);
                proxy.getRTCPProxy().getRTCPThread().setting(rtp, proxy, this.config.getDeviceId());
                rtp.getPublicIpPort(this.localIpb, rtpPort, this.StunServer);
            } catch (SocketException e) {   // 這組 port 有人在用
                proxy.stopProxy();
                if (attempt == 10) {
                    throw e;
                }
                continue;
            }
            synchronized (mediaSipSession) {
                if (mediaSipSession.isEnded()) {
                    proxy.stopProxy();
                    rtp.getRtpSocket().close();
                    throw new SocketException("call already ended");
                }
                mediaSipSession.setproxy(proxy);
                mediaSipSession.setrtpport(rtpPort);
                mediaSipSession.setrtcpport(rtpPort + 1);
                mediaSipSession.setrtpPport(rtp.getPublicPort());
                mediaSipSession.setrtcpPport(proxy.getRTCPProxyPort());
            }
            this.pIP = rtp.getPublicAddr();
            return;
        }
    }

    /** 舊方法，沒有呼叫端；結束通話使用 {@link #closeSession}。 */
    private MediaSipSession cancelMediaSession(String peergroupuri, String peerSipDomain) {
        MediaSipSession mediaSipSessionToCancelOrBye = null;
        Map<String, MediaSipSession> mediaSessionMap = null;
        mediaSessionMap = mediaSipSessionMap;
        for (String callId : mediaSessionMap.keySet()) {
            MediaSipSession mediaSipSession = mediaSessionMap.get(callId);
            System.out.println("[cancelMediaSession]"+mediaSipSession.getPeerInfo().getPeergroupuri());
            System.out.println("[cancelMediaSession]"+String.valueOf(peergroupuri) + "@" + peerSipDomain);
//            if (!mediaSipSession.getPeerInfo().getPeergroupuri().equals(String.valueOf(peergroupuri) + "@" + peerSipDomain)) continue;
            if (mediaSipSession.getPeerInfo().getPeerSipUri().getUserAtHostPort().equals(String.valueOf(peergroupuri) + "@" + peerSipDomain)) {
	            mediaSipSessionToCancelOrBye = mediaSipSession;
	            break;
            }
        }
        if (mediaSipSessionToCancelOrBye != null) {
            this.endSession(mediaSipSessionToCancelOrBye);
        }
        return mediaSipSessionToCancelOrBye;
    }
    
    public void endSession(MediaSipSession mediaSipSession) {
        // 可能同時由 BYE 與本機釋放呼叫；重複呼叫不會有副作用
        synchronized (mediaSipSession) {
            mediaSipSession.end();
            mediaSipSession.setIsActive(false);
            if (mediaSipSession.getMediaSessionState() != null) {
                mediaSipSession.getMediaSessionState().stop();
            }
            Proxy proxy = mediaSipSession.getproxy();
            if (proxy != null && proxy.getRTCPProxy() != null) {
                handler h = proxy.getRTCPProxy().getRTCPThread().getHandler();
                DatagramSocket rtpSocket = h == null ? null : h.getRtpSocket();
                proxy.stopProxy();
                if (rtpSocket != null) {
                    rtpSocket.close();   // RTP 收訊執行緒隨之結束
                }
            }
        }
        mcpttByes.remove(mediaSipSession.getCallId());
        // 只移除自己，不影響同群組後來建立的通話
        mediaSipSessionMap.remove(mediaSipSession.getCallId(), mediaSipSession);
        groupNameToSessionMap.values().remove(mediaSipSession);
    }

    /** 由 server 發起、我們已回 200 的 MCPTT 通話：之後要主動離開時送的 BYE，key = Call-ID */
    private final Map<String, Request> mcpttByes = new ConcurrentHashMap<>();

    /** 這個 SIP stack 沒有替 server 發起的通話建立 dialog，所以由 INVITE 與 200 OK 的 header 自己組 BYE。 */
    private Request createMcpttBye(SIPRequest invite, Response ok) {
        try {
            FromHeader peer = (FromHeader) invite.getHeader(FromHeader.NAME);
            ToHeader me = (ToHeader) ok.getHeader(ToHeader.NAME);
            URI uri = (URI) invite.getContactHeader().getAddress().getURI().clone();
            Request bye = messageFactory.createRequest(uri, Request.BYE,
                    (CallIdHeader) invite.getHeader(CallIdHeader.NAME),
                    headerFactory.createCSeqHeader(1L, Request.BYE),
                    headerFactory.createFromHeader(me.getAddress(), me.getTag()),
                    headerFactory.createToHeader(peer.getAddress(), peer.getTag()),
                    createInviteViaHeader(), headerFactory.createMaxForwardsHeader(70));
            toServer(bye);
            return bye;
        } catch (Exception e) {
            System.err.println("[MCPTT] 無法建立 BYE：" + e);
            return null;
        }
    }

    private static final String MCPTT_SERVICE = "urn:urn-7:3gpp-service.ims.icsi.mcptt";
    /** server 沒有送 RTCP Connect（或遺失）時，等這麼久就視為已接通 */
    private static final long CONNECT_WAIT_MS = Long.getLong("iwf.mcptt.connectWaitMs", 3000L);

    /** 還沒回最終回應的 server INVITE，key = Call-ID */
    private final ConcurrentHashMap<String, ServerInvite> incomingCalls = new ConcurrentHashMap<>();
    /** 我們的 INVITE 還沒有最終回應，就已被 server 反向 INVITE 取代：之後的 200 只回 ACK，不可 BYE */
    private final java.util.Set<String> replacedInvites = ConcurrentHashMap.newKeySet();
    /** 接聽要等 STUN（約 1 秒），不可佔住 SIP 收訊執行緒，否則 CANCEL 進不來 */
    private final java.util.concurrent.ThreadPoolExecutor callExecutor = createCallExecutor();

    private static java.util.concurrent.ThreadPoolExecutor createCallExecutor() {
        java.util.concurrent.ThreadPoolExecutor e = new java.util.concurrent.ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>(), r -> {
                    Thread t = new Thread(r, "McpttAnswer");
                    t.setDaemon(true);
                    return t;
                });
        e.allowCoreThreadTimeOut(true);
        return e;
    }

    private static boolean isMcpttInvite(Request invite) {
        Header service = invite.getHeader("P-Preferred-Service");
        return service != null && service.toString().contains("icsi.mcptt");
    }

    private static String groupOf(MediaSipSession call) {
        return call.getPeerInfo().getPeerSipUri().getUserAtHostPort();
    }

    /** 通話建立失敗：釋放資源並通知。已結束的不重複處理。 */
    private void failCall(MediaSipSession call, String reason) {
        if (!mediaSipSessionMap.containsKey(call.getCallId())) {
            return;
        }
        String group = groupOf(call);
        boolean isCurrent = groupNameToSessionMap.get(group) == call;
        closeSession(call);
        if (isCurrent) {
            session.onCallFailed(group, reason);
        }
    }

    /** 我們發起的群組通話收到 200 OK。 */
    private void onMcpttAnswer(ResponseObject responseObj, ResponseEvent responseEvent, String callId) {
        ackMediaInvite(responseObj, responseEvent.getClientTransaction().getDialog(), callId);
        if (replacedInvites.remove(callId)) {
            forgetDialog(callId);
            return;
        }
        MediaSipSession call = mediaSipSessionMap.get(callId);
        if (call == null) {
            sendMediaBye(callId);   // 已放棄（逾時、登出、換群組）後才接通
            return;
        }
        byte[] raw = responseEvent.getResponse().getRawContent();
        String body = raw == null ? "" : new String(raw, StandardCharsets.UTF_8);
        int start = body.indexOf("v=0");
        if (start < 0) {
            return;   // 沒有 SDP：等 server 反向 INVITE；一直沒來由接通逾時處理
        }
        int end = body.indexOf("\n--", start);
        try {
            MySdpInfo sdp = usableSdp(end < 0 ? body.substring(start) : body.substring(start, end));
            startMedia(call, sdp, responseObj.getToHeaderUserName(), responseObj.getToTag());
            onCallConnected(call);
        } catch (Exception e) {
            failCall(call, "bad answer: " + e);
        }
    }

    private static MySdpInfo usableSdp(String text) throws Exception {
        MySdpInfo sdp = getSDPInfo(text);
        if ("n/a".equals(sdp.getIp()) || sdp.getPort() <= 0 || sdp.getRtcpPort() <= 0) {
            throw new IOException("SDP has no usable audio address");
        }
        return sdp;
    }

    /** 發起與接聽共用：依 server SDP 啟動 RTP / RTCP、發言權控制與身分封包。 */
    private void startMedia(MediaSipSession call, MySdpInfo sdp, String peerUser, String peerTag) throws Exception {
        synchronized (call) {
            if (call.isEnded() || call.isActive()) {
                return;
            }
            String group = groupOf(call);
            PeerInfo peer = call.getPeerInfo();
            peer.setSDPInfo(sdp);
            peer.setPeerUserName(peerUser);
            peer.setPeerTag(peerTag);
            peer.setgroupuri("sip:" + group);

            Proxy proxy = call.getproxy();
            RTCPThread rtcp = proxy.getRTCPProxy().getRTCPThread();
            rtcp.getHandler().setSession(call);
            java.net.InetSocketAddress rtcpServer = new java.net.InetSocketAddress(InetAddress.getByName(sdp.getRtcpIp()), sdp.getRtcpPort());
            FloorControl floor = new FloorControl(proxy.getRTCPSocket(), rtcpServer, mySipUri, MediaSipSession.TIMERS,
                    new FloorControl.Listener() {
                        @Override
                        public boolean wantsFloor() {
                            return session.wantsFloor(group);
                        }

                        @Override
                        public void granted() {
                            session.onFloorGranted(group);
                        }

                        @Override
                        public void lost(String reason) {
                            session.onFloorLost(group, reason);
                        }
                    });
            call.setFloor(floor);
            rtcp.setFloor(floor);
            rtcp.setOnRtcpConnectListener(new OnRtcpConnectListener() {
                @Override
                public void onConnect(MediaSipSession ignored) {
                    onCallConnected(call);
                }

                @Override
                public void onDisconnect() {
                    call.clearConnected();
                }
            });
            activeMediaSipSession(call, "sip:" + group);
            if (sdp.isSymmetric()) {
                call.setIdentity(new SymmetricIdentity(MediaSipSession.TIMERS,
                        SymmetricIdentity.packet(new Random().nextInt(), mySipUri),
                        call.getMediaSessionState().getrtpSocket(),
                        new java.net.InetSocketAddress(InetAddress.getByName(sdp.getIp()), sdp.getPort()),
                        proxy.getRTCPSocket(), rtcpServer));
            }
            proxy.startProxy();
        }
    }

    private void onCallConnected(MediaSipSession call) {
        if (!call.isActive() || !call.markConnected()) {
            return;
        }
        call.getFloor().connected();
        session.onCallConnected(groupOf(call));
    }

    /** 被取代的通話不送 BYE：同一個群組通話由 server 的 INVITE 接手，送 BYE 可能讓 server 結束整通。 */
    private void replaceCall(MediaSipSession old) {
        Transaction invite = old.getInviteTransacation();
        String callId = old.getCallId();
        if (invite != null && !mediaDialogs.containsKey(callId)) {
            replacedInvites.add(callId);
        }
        endSession(old);
        forgetDialog(callId);
    }

    private void forgetDialog(String callId) {
        Dialog dialog = mediaDialogs.remove(callId);
        if (dialog != null) {
            dialog.delete();
        }
    }

    /** @return false 代表這個 INVITE 已經有最終回應 */
    private boolean rejectIncomingCall(String callId, int code) {
        ServerInvite in = incomingCalls.remove(callId);
        if (in == null) {
            return false;
        }
        rejectMediaInvite(in.transaction, in.request, code);
        return true;
    }

    /** 這個群組（id@host）目前有已接通、可送 floor 控制與語音的通話。 */
    boolean hasActiveMediaSession(String groupUri) {
        MediaSipSession s = groupNameToSessionMap.get(groupUri);
        return s != null && s.isActive();
    }

    private Content InviteMcpttinfocContent() {
        String clientURI = String.valueOf(sipUserName) + "@" + RemoteIp;
        try_mcpttinfo_factory mcpttinfo2 = new try_mcpttinfo_factory();
        String mcpttinfoxml = mcpttinfo2.string_try_mcpttinfo_factory("Normal", clientURI);
        try {
            return this.createContent(mcpttinfoxml, "application", "vnd.3gpp.mcptt-info+xml", null);
        }
        catch (ParseException e2) {
            e2.printStackTrace();
            return null;
        }
    }

    private ArrayList<ViaHeader> createInviteViaHeader() {
        ArrayList<ViaHeader> viaHeaders = new ArrayList<ViaHeader>();
        try {
            ViaHeader myViaHeader = headerFactory.createViaHeader(registerContactAddress.split(":")[0], localPort, transport, SipMessageUtils.generateNewBranchCode());
            myViaHeader.setRPort();
            viaHeaders.add(myViaHeader);
        }
        catch (ParseException e2) {
            e2.printStackTrace();
        }
        catch (InvalidArgumentException e3) {
            e3.printStackTrace();
        }
        return viaHeaders;
    }
    
    /**
     * REGISTER 200 OK。原本每次都呼叫 System.gc()（Full GC，會讓所有執行緒停頓），已移除。
     */
    private void onRegisterOK(ResponseObject responseObj) {
        this.ErrorAccount = 0;
        RegState s = regState.get();
        if (s == RegState.REGISTERING) {
            changeState(RegState.REGISTERED, null);
            startPresence();
        } else if (s == RegState.UNREGISTERING) {
            long cseq = responseObj.getCSeq().getSeqNumber();
            if (unregisterCSeq > 0 && cseq >= unregisterCSeq) {
                finishLogout();
            }
        }
        // REGISTERED：一般續約成功，不需處理
    }

    /** 從 MESSAGE body 取出 <messageID>…</messageID>（只做字串搜尋，不解析 XML）；找不到回傳空字串。 */
    private static String extractMessageId(SIPRequest req) {
        try {
            byte[] raw = req.getRawContent();
            if (raw == null) return "";
            String body = new String(raw, java.nio.charset.StandardCharsets.UTF_8);
            int s = body.indexOf("<messageID>");
            if (s < 0) return "";
            s += "<messageID>".length();
            int e = body.indexOf("</messageID>", s);
            return e < 0 ? "" : body.substring(s, e).trim();
        } catch (Exception ex) {
            return "";
        }
    }

    /**
     * true：收到 SDS MESSAGE 直接回 200 OK（replySdsDirectly），不看 body 內容，log / 統計在背景執行緒做；
     * false：走原本 onMessageRequest（處理完才回 200，body 不完整回 400）。
     */
    private static final boolean SDS_EARLY_200 = true;

    /** 回完 200 之後的工作（取 messageID、寫 log、統計）都在這條執行緒依序做，不佔 SIP 收訊執行緒。所有 user 共用。 */
    private static final java.util.concurrent.ExecutorService SDS_POST_POOL =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "sds-post");
                t.setDaemon(true);
                return t;
            });

    /**
     * SDS using signalling plane（MESSAGE + P-Preferred-Service mcdata.sds）：直接回 200 OK，不解析內容。
     * 是 SDS 就處理並回傳 true；不是回傳 false，交給原本流程。
     */
    private boolean replySdsDirectly(RequestEvent requestEvent) {
        Request request = requestEvent.getRequest();
        if (!Request.MESSAGE.equals(request.getMethod())) return false;
        Header service = request.getHeader("P-Preferred-Service");
        if (service == null || !service.toString().contains("mcdata.sds")) return false;

        final long recvTime = System.currentTimeMillis();   // kk log 的時間點 = 收到訊息（與原本相同）
        try {
            if (((SIPRequest) request).getMaxForwards() == null) {
                // 缺 Max-Forwards 時 jain-sip 不給建 transaction；沿用 RequestObject 補 70 並印 [MISSING_MAX_FORWARDS]
                parseRequestObj(requestEvent);
            }
            SIPServerTransactionImpl transaction = getSipServerTransaction(requestEvent);
            if (transaction != null) {
                sendOKFromRequest(request, transaction);
            } else {
                // 拿不到 server transaction（例如重送）也照樣回 200
                sipProvider.sendResponse(messageFactory.createResponse(200, request));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        final SIPRequest sipRequest = (SIPRequest) request;
        SDS_POST_POOL.execute(() -> logSdsReceived(sipRequest, recvTime));
        return true;
    }

    /** 背景執行緒：寫 END,kk log（格式不變）、流量統計；body 不完整時只記 parse_fail，不影響已回的 200。 */
    private void logSdsReceived(SIPRequest sipRequest, long recvTime) {
        try {
            String callId = sipRequest.getCallId().getCallId();
            String sdsMessageId = extractMessageId(sipRequest);
            session.logFDEnd2At("kk", recvTime, callId, sdsMessageId);

            byte[] raw = sipRequest.getRawContent();
            String body = raw == null ? null : new String(raw, StandardCharsets.UTF_8);
            sdsReceived(TransferLog.SDS_SIG, body, sdsMessageId.isEmpty() ? callId : sdsMessageId, callId, recvTime, sipRequest);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /**
     * 收到一則 SDS，SIP MESSAGE 與共用 session 都走這裡：寫 log、以 messageID 去重、計入切換門檻。
     * 傳送者一律取自 signalling 的 sendermcdatauserID。
     */
    private void sdsReceived(String type, String body, String messageId, String callId, long recvTime, SIPRequest sip) {
        String sender = SdsConversation.tag(body, "sendermcdatauserID");
        String conversationid = SdsConversation.tag(body, "conversationID");
        String signallingId = SdsConversation.tag(body, "messageID");
        String id = signallingId == null || signallingId.isEmpty() ? messageId : signallingId;
        if (sender == null || conversationid == null) {
            if (sip != null) {
                logSdsParseFail(sip, sender, conversationid);
                session.logFDEnd2("parse_fail", callId, id);
            }
            TransferLog.write(recvTime, "RECV_END", type, sipUserName, sender, id, callId, -1, -1, 0, "fail", "parse_fail");
            return;
        }
        String peer = userPart(sender);
        if (SdsConversation.isNotification(body)) {
            TransferLog.write(recvTime, "RECV_END", type, sipUserName, peer, id, callId, 0, 0, 0, "ok", "notification");
            return;
        }
        String data = extractTag(body, "data");
        long n = data == null ? -1 : stripDataPrefix(data).getBytes(StandardCharsets.UTF_8).length;
        if (!receivedSds.add(id)) {
            TransferLog.write(recvTime, "RECV_END", type, sipUserName, peer, id, callId, n, n, 0, "skip", "duplicate");
            return;
        }
        TransferLog.write(recvTime, "RECV_END", type, sipUserName, peer, id, callId, n, n, 0, "ok", "");
        receivedMessageCount.incrementAndGet();
        session.onSdsReceived(SdsConversation.ofReceived(sipUserName, body, sender, RemoteIp), id, SENT_BY_IWF.contains(id));
    }

    /**
     * 取出 <data> 的內容：相容舊格式 "user, xxx" / "application, xxx"（去掉前綴），
     * 新格式沒有前綴則整串回傳。null 回傳空字串。
     */
    /** FD payload content type：FILEURL（TS 24.282，值 4） */
    private static final String FD_PAYLOAD_FILEURL = "00000100";

    /**
     * 從 FD MESSAGE 的 mcdata-signalling 取出 &lt;payload&gt; 裡的 &lt;data&gt;（trim、還原 XML 跳脫字元）。
     * &lt;content-type&gt; 不是 00000100（FILEURL）時回傳空字串。
     */
    static String extractFdFileUrl(String body) {
        if (body == null) return "";
        int p = body.indexOf("<payload>");
        if (p < 0) p = body.indexOf("<payload ");
        if (p < 0) return "";
        int pe = body.indexOf("</payload>", p);
        String payload = pe < 0 ? body.substring(p) : body.substring(p, pe);
        String ct = xmlElementText(payload, "content-type");
        if (ct != null && !FD_PAYLOAD_FILEURL.equals(ct.trim())) {
            System.err.println("[FD_HTTP] payload content-type 不是 FILEURL: " + ct.trim());
            return "";
        }
        String data = xmlElementText(payload, "data");
        if (data == null) return "";
        data = data.trim()
                .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&amp;", "&");
        return stripDataPrefix(data);   // 相容舊格式 "user, URL"
    }

    private static String xmlElementText(String xml, String tag) {
        int s = xml.indexOf("<" + tag + ">");
        if (s < 0) return null;
        s += tag.length() + 2;
        int e = xml.indexOf("</" + tag + ">", s);
        return e < 0 ? null : xml.substring(s, e);
    }

    static String stripDataPrefix(String data) {
        if (data == null) return "";
        String s = data.trim();
        if (s.startsWith("user,")) return s.substring(5).trim();
        if (s.startsWith("application,")) return s.substring(12).trim();
        return s;
    }

    /** 去掉 sip: 與 @host */
    static String userPart(String id) {
        String s = id.startsWith("sip:") ? id.substring(4) : id;
        int at = s.indexOf('@');
        return at < 0 ? s : s.substring(0, at);
    }

    private static String extractTag(String body, String tag) {
        if (body == null) return null;
        String open = "<" + tag + ">";
        int s = body.indexOf(open);
        if (s < 0) return null;
        s += open.length();
        int e = body.indexOf("</" + tag + ">", s);
        return e < 0 ? null : body.substring(s, e).trim();
    }

    /** SDS body 解析失敗時印診斷資訊，用來判斷是連線中斷（尾端補 0x00）還是 Content-Length 少算。 */
    private void logSdsParseFail(SIPRequest req, String senderId, String conversationId) {
        try {
            byte[] raw = req.getRawContent();
            int rawLen = raw == null ? -1 : raw.length;
            int contentLength = req.getContentLength() == null ? -1 : req.getContentLength().getContentLength();
            int zeros = 0;
            if (raw != null) {
                for (int i = raw.length - 1; i >= 0 && raw[i] == 0; i--) zeros++;
            }
            StringBuilder hex = new StringBuilder();
            if (raw != null) {
                int end = raw.length - zeros;
                for (int i = Math.max(0, end - 80); i < end; i++) hex.append(String.format("%02x", raw[i] & 0xff));
            }
            Object via = req.getTopmostVia();
            System.out.println("[SDS_PARSE_FAIL] callId=" + req.getCallId().getCallId()
                    + " senderId=" + senderId + " conversationId=" + conversationId
                    + " Content-Length=" + contentLength + " rawLen=" + rawLen
                    + " trailingZeros=" + zeros
                    + " via=" + (via == null ? "null" : via.toString().trim())
                    + " last80hex=" + hex);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void onMessageRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction) throws ParseException, InvalidArgumentException, SipException, URISyntaxException {
    	try {
//    		long nowNano = System.currentTimeMillis();
//			System.out.println("[end]"+nowNano);
    		SIPRequest sIPRequest = requestObj.getSipRequest();
    		Header preferredServiceHeader = sIPRequest.getHeader("P-Preferred-Service");
    		String extractedValue = "";
            // 检查是否存在该头部
            if (preferredServiceHeader != null) {
                String preferredServiceValue = preferredServiceHeader.toString();
//                System.out.println("P-Preferred-Service: " + preferredServiceValue);
                Pattern pattern = Pattern.compile("mcdata\\.(\\S+)");
                Matcher matcher = pattern.matcher(preferredServiceValue);

                if (matcher.find()) {
                    extractedValue = matcher.group(1);
//                    System.out.println("Extracted value: " + extractedValue);
                } else {
                    System.out.println("No match found.");
                }
            } else {
            	String xmlString = requestObj.getContentString();
        	  	try_parser get1 = new try_parser();
        	  	String sdp = get1.string_try_mcdata_sdp(xmlString);
            }
    		
            if(extractedValue.equals("sds")) {
            	String callId = sIPRequest.getCallId().getCallId();
            	// 收到就先寫 END log（時間點 = 收到訊息），messageID 直接從 raw body 字串搜尋，不需等 XML 解析
            	String sdsMessageId = extractMessageId(sIPRequest);
            	session.logFDEnd2("kk", callId, sdsMessageId);
            	boolean replied = false;
            	// SDS_EARLY_200=true 時 SDS 已在 processRequest 開頭由 replySdsDirectly 回 200，不會走到這裡。
            	if (SDS_EARLY_200) {
            		sendOKFromRequest((Request)sIPRequest, sipServerTransaction);
            		replied = true;
            	}

	    		String eventType = getMessageEventType(requestObj);
	    		// 只解碼一次 body（UTF-8），用字串搜尋取 senderid / conversationid，不再各自 split + DOM 解析
	    		String xmlString = requestObj.getContentString();
	    		String emergencyind3 = extractTag(xmlString, "sendermcdatauserID");
	    		String conversationid = extractTag(xmlString, "conversationID");
//	    		String emergencyind5 = get1.string_try_mcdata_info_requesttype(xmlString);
//	    		String emergencyind6 = "";
//	    		
//
//	    		Conversation existing = repo.findById(conversationid);
//	    		if(emergencyind5.equals("one-to-one-sds")) {
//	//    	  		emergencyind6 = get1.string_try_mcdata_info_senderid(xmlString);
//	    			if (existing == null) {
//		    		    // 對方的 conversation 是新的，自己本地還沒記錄 → 新增
//		    		    Conversation newConvo = new Conversation(
//		    		        "one",
//		    		        sipUserName, // or derive targetId from sender/receiver
//		    		        emergencyind3
//		    		    );
//		    		    newConvo.setConversationId(conversationid); // 使用對方提供的 conversationId
//		    		    newConvo.setLastMessageTime(LocalDateTime.now());
//		    		    repo.save(newConvo);
//		    		} else {
//		    		    // 已存在，僅更新時間
//		    		    existing.setLastMessageTime(LocalDateTime.now());
//		    		}
//	    		}else {
//	    			emergencyind6 = get1.string_try_mcdata_info_groupuri(xmlString);
//	    			if (existing == null) {
//		    		    // 對方的 conversation 是新的，自己本地還沒記錄 → 新增
//		    		    Conversation newConvo = new Conversation(
//		    		        "group",
//		    		        emergencyind6, // or derive targetId from sender/receiver
//		    		        emergencyind3
//		    		    );
//		    		    newConvo.setConversationId(conversationid); // 使用對方提供的 conversationId
//		    		    newConvo.setLastMessageTime(LocalDateTime.now());
//		    		    repo.save(newConvo);
//		    		} else {
//		    		    // 已存在，僅更新時間
//		    		    existing.setLastMessageTime(LocalDateTime.now());
//		    		}
//	    		}
//	    		
//	    		String[] parts = emergencyind1.split(",");
//	    		String contenttype="";
//	    		switch(emergencyind2) {
//	    			case "00000001":
//			      		contenttype="TEXT";
//			      		break;
//			      	case "00000010":
//			      		contenttype="BINARY";
//			      		break;
//			      	case "00000011":
//			      		contenttype="HYPERLINKS";
//			      		break;
//			      	case "00000100":
//			      		contenttype="FILEURL";
//			      		break;
//		        }
//	    		String[] emergencyData = {parts[0], parts[1], contenttype, emergencyind3,conversationid,emergencyind5,emergencyind6};
//	    		support.firePropertyChange("MCDatasipMessage", null, emergencyData);
	    		if (emergencyind3 == null || conversationid == null) {
	    			// body 不完整（截斷）或格式不符：不再 split 造成 NPE，印診斷資訊並記錄 parse_fail
	    			logSdsParseFail(sIPRequest, emergencyind3, conversationid);
	    			session.logFDEnd2("parse_fail", callId, sdsMessageId);
	    			if (!replied) {
	    				try {
	    					sipServerTransaction.sendResponse(messageFactory.createResponse(400, (Request)sIPRequest));
	    				} catch (ParseException | SipException e) {
	    					e.printStackTrace();
	    				}
	    			}
	    			return;
	    		}
	    		String result = emergencyind3.split("@")[0];

	    		sdsReceived(TransferLog.SDS_SIG, xmlString, sdsMessageId.isEmpty() ? callId : sdsMessageId, callId, System.currentTimeMillis(), sIPRequest);
            	if (!replied) {
            		sendOKFromRequest((Request)sIPRequest, sipServerTransaction);
            	}
            }else {
            	session.logFDEnd2("kk", requestObj.getSipRequest().getCallId().getCallId(), extractMessageId(requestObj.getSipRequest()));
            	sendOKFromRequest((Request)requestObj.getSipRequest(), sipServerTransaction);
            	String xmlString = requestObj.getContentString();
	    		try_parser get1 = new try_parser();
	    		if(get1.string_try_mcdata_notification(xmlString)=="false") {
		    		String emergencyind = get1.string_try_mcdata_signalling_mandatory(xmlString);
		    		if(emergencyind=="true") {
		    			// 只取 <payload> 底下的 <data>，且 <content-type> 要是 00000100（FILEURL）。
		    			// 原本 try_parser 對 <payload> 做 getTextContent()，會把 content-type 接在 URL 前面（00000100http://...）
		    			String path = extractFdFileUrl(xmlString);
//		    			String callinguser = get1.string_try_mcdata_info_callinguser(xmlString);
		    			// 取得 "FDfile/" 之後的值
		    			String[] pathParts = path.split("FDfile/", 2);
		    			String fileName = pathParts.length > 1 ? pathParts[1] : "";
//		    			String conversationid = get1.string_try_mcdata_signalling_conversationid(xmlString);
//		    			String emergencyind5 = get1.string_try_mcdata_signalling_applicationid(xmlString);
//		    			String useruri = get1.string_try_mcdata_payload_fd_useruri(xmlString);
//		    			if(emergencyind5=="true") {
		    				//todo
//			    		}else {
	//		    			String emergencyind6 = get1.string_try_mcdata_signalling_payloadcontent(xmlString);
			    			//notify usere autodownload
//			    		}

//		    			String emergencyind6 = get1.string_try_mcdata_info_requesttype(xmlString);
//		    			String emergencyind1 = get1.string_try_mcdata_payload(xmlString);
//		    			String[] emergencyData = {emergencyind1, emergencyind6, "mandatory download", content, useruri};
//		    			support.firePropertyChange("MCDatasipMessageFD", null, emergencyData);
//		    			String groupuri = null;
//		    			if(emergencyind6.equals("group")){
//		    				groupuri=get1.string_try_mcdata_info_groupuri(xmlString);
//		    			}
//		    			startDownload(path, fileName, groupuri, conversationid,callinguser);
		    			SIPRequest fdReq = requestObj.getSipRequest();
		    			String fdFrom = ((SipURI) fdReq.getFrom().getAddress().getURI()).getUser();
		    			HTTP_fd_download(path, fileName, fdFrom, extractMessageId(fdReq), fdReq.getCallId().getCallId());
		    		}else {
//		    			String content =get1.string_try_mcdata_payload_fd_payload_content(xmlString);
//	//	    			System.out.println("[test1]"+content);
//		    			String[] parts = content.split(", ", 2);
//		    			String path = parts.length > 1 ? parts[1] : "";
//	
//		    			// 取得 "FDfile/" 之後的值
//		    			String[] pathParts = path.split("FDfile/", 2);
//		    			String fileName = pathParts.length > 1 ? pathParts[1] : "";
//	
////		    			System.out.println("完整路徑: " + path);
////		    			System.out.println("文件名稱: " + fileName);
//		    			String useruri = get1.string_try_mcdata_payload_fd_useruri(xmlString);
//	//	    			System.out.println("[test2]"+useruri);
//		    			String conversationid = get1.string_try_mcdata_signalling_conversationid(xmlString);
//		    			String apporuser = get1.string_try_mcdata_signalling_applicationid(xmlString);
//		    			if(apporuser=="true") {
//		    				//todo
//			    		}else {		    			
//			    			String emergencyind6 = get1.string_try_mcdata_signalling_payloadcontent(xmlString);//detect for user or not	    			
//			    		}
//	
//		    			String emergencyind6 = get1.string_try_mcdata_info_requesttype(xmlString);//null
//		    			String callinguser = get1.string_try_mcdata_info_callinguser(xmlString);
//		    			String emergencyind1 = get1.string_try_mcdata_payload(xmlString);
////		    			System.out.println("[emergencyind1]"+emergencyind1);
//		    			String[] emergencyData = {emergencyind1, emergencyind6, "not mandatory download", content, useruri};
//		    			support.firePropertyChange("MCDatasipMessageFD", null, emergencyData);
//		    			String groupuri = null;
//		    			if(emergencyind6.equals("group")){
//		    				groupuri=get1.string_try_mcdata_info_groupuri(xmlString);//
//		    			}
//		    			
//		    			//start  timer
//		
//		            	clientUI.showDownloadDialog(fileName, instance);
////		            	System.out.println("[start download]");
////		            	System.out.println("[downloadDecision2]"+instance.downloadDecision);
//		            	DownloadDecision  down = getDownloadDecision();
////		            	System.out.println("[start download]"+down);
//		            	switch (down) {
//		            		
//			                case ACCEPTED:
//			                    // 用户接受请求，执行下载
////			                	System.out.println("[getDownloadDecision] ACCEPTED");
//			                    startDownload(path, fileName, groupuri, conversationid,callinguser);
//			                    break;
//			                case REJECTED:
//			                    // 用户拒绝请求，取消操作
////			                	System.out.println("[getDownloadDecision] REJECTED");
//			                    cancelDownload(groupuri, conversationid,callinguser);
//			                    break;
//			                case DEFERRED:
//			                    // 用户选择稍后下载，可能存储状态或者提醒用户
////			                	System.out.println("[getDownloadDecision] DEFERRED");
//			                    deferDownload(groupuri, conversationid,callinguser);
//			                    break;
//			                default:
//			                    throw new IllegalStateException("Unexpected value: " + down);
//			            }
//	//	            	HTTP_fd_download(path,fileName);
//	//	    			sendmessage_notification("mcdataserver", groupuri, conversationid);
		    		}
		    		
	            }else {
//	    			String notificationtype = get1.string_try_mcdata_notification(xmlString);
//	    			String senderuser = get1.string_try_mcdata_sender(xmlString);
////	    			System.out.println("[senderuser] "+senderuser);
//	    			if(notificationtype.equals("00000001")) {
////	    				System.out.println("[getDownloadDecision] ACCEPTED"+senderuser);
//	    				String[] emergencyData = {"ACCEPTED",senderuser};
//	    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
////	    				accepted
//	    			}else if(notificationtype.equals("00000010")) {
////	    				System.out.println("[getDownloadDecision] REJECTED"+senderuser);
//
//	    				String[] emergencyData = {"REJECTED",senderuser};
//	    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
////	    				rejected
//	    			}else if(notificationtype.equals("00000011")) {
////	    				System.out.println("[getDownloadDecision] complete"+senderuser);
//
//	    				String[] emergencyData = {"complete",senderuser};
//	    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
////	    				completed
//	    			}else if(notificationtype.equals("00000100")) {
////	    				System.out.println("[getDownloadDecision] DEFERRED"+senderuser);
//	    				String[] emergencyData = {"DEFERRED",senderuser};
//	    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
//	    				deffered
	    			}
	    		}
    		
	    } catch (ParseException e) {
	        e.printStackTrace();
	    } 
    }
    
    private static final int AFF_QUERY_CONNECT_TIMEOUT_MS = 3000;
    private static final int AFF_QUERY_READ_TIMEOUT_MS = 5000;

    /**
     * 向 server 查詢 client 目前已 affiliation 的群組，回傳回應 XML。
     * 非 200、逾時、連線失敗一律丟 IOException，不可當成「沒有加入任何群組」。
     */
    public static String fetchClientAffGroup(String serverUrl, String clientUri) throws IOException {
        URL url = new URL(serverUrl + "?cmd=Getclientaffgroup&client=" + URLEncoder.encode(clientUri, "UTF-8"));
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        try {
            conn.setConnectTimeout(AFF_QUERY_CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(AFF_QUERY_READ_TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/xml");
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new IOException("Getclientaffgroup HTTP " + code);
            }
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    body.write(buf, 0, n);
                }
            }
            return new String(body.toByteArray(), responseCharset(conn.getContentType()));
        } finally {
            conn.disconnect();
        }
    }

    /** Content-Type 的 charset；沒有帶或不認得時用 UTF-8。 */
    private static java.nio.charset.Charset responseCharset(String contentType) {
        if (contentType != null) {
            Matcher m = Pattern.compile("charset\\s*=\\s*[\"']?([^\\s;\"']+)", Pattern.CASE_INSENSITIVE).matcher(contentType);
            if (m.find()) {
                try {
                    return java.nio.charset.Charset.forName(m.group(1));
                } catch (IllegalArgumentException e) {
                    System.out.println("[aff] unknown charset, use UTF-8: " + m.group(1));
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    /**
     * 解析 &lt;List&gt;&lt;Group-info&gt;&lt;group-uri&gt;id@host&lt;/group-uri&gt;...，回傳群組 ID（@ 前）。
     * &lt;List&gt;&lt;/List&gt; 回空清單；空白內容、非 XML、根元素不是 List、缺 group-uri 都丟 IOException。
     */
    static List<String> parseAffGroupIds(String xml) throws IOException {
        org.w3c.dom.Element root;
        try {
            javax.xml.parsers.DocumentBuilderFactory f = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            javax.xml.parsers.DocumentBuilder builder = f.newDocumentBuilder();
            builder.setErrorHandler(null);
            root = builder.parse(new org.xml.sax.InputSource(new java.io.StringReader(xml.trim()))).getDocumentElement();
        } catch (ParserConfigurationException | org.xml.sax.SAXException e) {
            throw new IOException("Getclientaffgroup response is not valid XML: " + e.getMessage(), e);
        }
        if (!"List".equals(root.getTagName())) {
            throw new IOException("Getclientaffgroup unexpected response <" + root.getTagName() + ">");
        }
        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        org.w3c.dom.NodeList infos = root.getElementsByTagName("Group-info");
        for (int i = 0; i < infos.getLength(); i++) {
            org.w3c.dom.Node uriNode = ((org.w3c.dom.Element) infos.item(i)).getElementsByTagName("group-uri").item(0);
            String uri = uriNode == null ? "" : uriNode.getTextContent().trim();
            if (uri.startsWith("sip:")) {
                uri = uri.substring(4);
            }
            int at = uri.indexOf('@');
            String id = at < 0 ? uri : uri.substring(0, at);
            if (id.isEmpty()) {
                throw new IOException("Getclientaffgroup response has a Group-info without group-uri");
            }
            ids.add(id);
        }
        return new ArrayList<>(ids);
    }
    
    /** 舊格式（FD URL 只有 server 路徑、不是完整網址）時用的下載前綴，-Diwf.fd.http.downloadUrl 可改 */
    private String fdLegacyDownloadPrefix() {
        return System.getProperty("iwf.fd.http.downloadUrl",
                "http://" + RemoteIp + ":8080/restcomm/?cmd=GetFDFile&filePath=");
    }

    /**
     * 收到 FD HTTP 通知後下載。原本在 SIP 收訊執行緒上同步下載（大檔或高頻時會卡住所有 SIP 處理），
     * 改成丟進 FdHttpTransfer 的有上限下載池；池滿就丟棄並記 log（END,dl_drop,...），不會無限排隊吃記憶體。
     * log：成功 END,<user>,時間,檔名（格式不變）；失敗 END,dl_fail,時間,檔名,code,錯誤。
     */
    private void HTTP_fd_download(String fileurl, String filename, String peer, String messageId, String callId) {
        final long begin = System.currentTimeMillis();
        TransferLog.write(begin, "RECV_BEGIN", TransferLog.FD_SIG, sipUserName, peer, messageId, callId, 0, -1, 0, "ok", "");
        final String url;
        if (fileurl != null && (fileurl.startsWith("http://") || fileurl.startsWith("https://"))) {
            // <data> 就是完整下載網址，直接 GET（已 encode，不要再 encode、不要重組）
            url = fileurl;
            filename = FdHttpTransfer.fileParam(fileurl);
        } else if (Boolean.getBoolean("iwf.fd.legacyGetFDFile")) {
            // 舊流程（MCData server GetFDFile，filePath 是 server 本機路徑）；預設關閉
            url = fdLegacyDownloadPrefix() + fileurl;
        } else {
            // 不是 URL：不再呼叫 GetFDFile，記失敗
            System.err.println("[FD_HTTP] FD URL 不是 http(s)，不下載: " + fileurl);
            session.logFDEnd("dl_fail", (filename == null ? "" : filename) + ",0,not_url:" + String.valueOf(fileurl).replace(',', ';'));
            logFdRecvEnd(begin, peer, messageId, callId, 0, false, "not_url:" + fileurl);
            return;
        }
        final String fname = filename;
        boolean queued = FdHttpTransfer.submitDownload(() -> {
            FdHttpTransfer.Result r = FdHttpTransfer.download(url, fname);
            FdHttpTransfer.DL_STATS.record(r);
            if (r.ok()) {
                session.logFDEnd(sipUserName, fname);
            } else {
                session.logFDEnd("dl_fail", fname + "," + r.code + "," + (r.error == null ? "" : r.error.replace(',', ';')));
            }
            logFdRecvEnd(begin, peer, messageId, callId, r.bytes, r.ok(), r.ok() ? fname : "http_" + r.code + ":" + r.error + " " + fname);
        });
        if (!queued) {
            session.logFDEnd("dl_drop", fname);
            logFdRecvEnd(begin, peer, messageId, callId, 0, false, "dl_queue_full " + fname);
        }
    }

    /** elapsedMs = 收到通知到下載結束（含排隊時間） */
    private void logFdRecvEnd(long begin, String peer, String messageId, String callId, long bytes, boolean ok, String detail) {
        long now = System.currentTimeMillis();
        TransferLog.write(now, "RECV_END", TransferLog.FD_SIG, sipUserName, peer, messageId, callId, bytes, ok ? bytes : -1,
                now - begin, ok ? "ok" : "fail", detail);
    }
    
//    private void onMessageRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction) throws ParseException, InvalidArgumentException, SipException, URISyntaxException {
//  		try {
////  			 System.out.println("[SipClient][onMessageRequest()]");
//  	        String xmlContent = requestObj.getContentString();
//  	        String messageType = getMessageType(requestObj); // SDS 或 FD
//  	        MessageProcessor processor = MessageProcessorFactory.getProcessor(messageType, messageFactory, router, sipUserName);
//  	        processor.setdeviceid(this.config.getDeviceId());
//  	        processor.process(requestObj, sipServerTransaction, xmlContent);
//
//  	    } catch (Exception e) {
////  	        logger.error("Error processing message request", e);
//  	    }
//  	}
  
  
    private String getMessageType(RequestObject requestObj) {
    	SIPRequest sipRequest = requestObj.getSipRequest();
		Header preferredServiceHeader = sipRequest.getHeader("P-Preferred-Service");
        if (preferredServiceHeader != null) {
            String preferredServiceValue = preferredServiceHeader.toString();
            Pattern pattern = Pattern.compile("mcdata\\.(\\S+)");
            Matcher matcher = pattern.matcher(preferredServiceValue);

            if (matcher.find()) {
            	return matcher.group(1);
            } 
        }
		return null;
	}

    
//    private void onMessageRequest1(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction) throws ParseException, InvalidArgumentException, SipException, URISyntaxException {
//    	try {
//
//            System.out.println("onMessageRequest" );
//    		SIPRequest sIPRequest = requestObj.getSipRequest();
//    		
//    		Header preferredServiceHeader = sIPRequest.getHeader("P-Preferred-Service");
//    		String extractedValue = "";
//            // 检查是否存在该头部
//            if (preferredServiceHeader != null) {
//                String preferredServiceValue = preferredServiceHeader.toString();
//                System.out.println("P-Preferred-Service: " + preferredServiceValue);
//                Pattern pattern = Pattern.compile("mcdata\\.(\\S+)");
//                Matcher matcher = pattern.matcher(preferredServiceValue);
//
//                if (matcher.find()) {
//                    extractedValue = matcher.group(1);
//                    System.out.println("Extracted value: " + extractedValue);
//                } else {
//                    System.out.println("No match found.");
//                }
//            } else {
//            	String xmlString = requestObj.getContentString();
//        	  	try_parser get1 = new try_parser();
//        	  	String sdp = get1.string_try_mcdata_sdp(xmlString);
//        	  	System.out.println("[sdp]"+sdp);
//                System.out.println("P-Preferred-Service header not found.");
////    	                System.out.println("[session]"+sessionMap.size());
////    	        	  	System.out.println("[session]"+sessionMap.get("1"));
////    	                Session activesession = sessionMap.get("1");
////    	                
////    	                
////    	                
////    	                ArrayList<java.net.URI> toList = new ArrayList<java.net.URI>();
////    	                java.net.URI sdpUri = new java.net.URI(sdp);
////    	    	    	toList.add(sdpUri);
////    	    	    	System.out.println("[addlist]");
////    	    	    	try {
////    	    	    		activesession.setToPath(toList);
////    	    			} catch (Exception e) {
////    	    				e.printStackTrace();
////    	    			}
////    	    	    	System.out.println("[sendmessage begin]");
////    	    	    	String message = "test message";
////    	    	    	Message sendMsg = activeSession.sendMessage("text/plain", (message).getBytes());
////    	    	    	System.out.println("[sendmessage finish]");
//            }
//    		
//            if(extractedValue.equals("sds")) {
//	    		String eventType = getMessageEventType(requestObj);
//	    		String xmlString = requestObj.getContentString();
//	    		try_parser get1 = new try_parser();
//	    		String emergencyind1 = get1.string_try_mcdata_payload(xmlString);
//	    		String emergencyind2 = get1.string_try_mcdata_payload_content_type(xmlString);
//	    		String emergencyind3 = get1.string_try_mcdata_signalling_senderid(xmlString);
//	    		String emergencyind4 = get1.string_try_mcdata_signalling_conversationid(xmlString);
//	    		String emergencyind5 = get1.string_try_mcdata_info_requesttype(xmlString);
//	    		String emergencyind6 = "";
//	    		Boolean  grouporone=false;
//	    		if(emergencyind5.equals("one-to-one-sds")) {
//	//    	  		emergencyind6 = get1.string_try_mcdata_info_senderid(xmlString);
//	    			System.out.println("grouporone");
//	    		}else {
//	    			emergencyind6 = get1.string_try_mcdata_info_groupuri(xmlString);
//	    			grouporone = true;
//	    		}
//	    		System.out.println("response"+grouporone);
//	//      System.out.println("66"+emergencyind6);
//	    		String[] parts = emergencyind1.split(",");
//	    		String contenttype="";
//	    		switch(emergencyind2) {
//	    			case "00000001":
//			      		contenttype="TEXT";
//			      		break;
//			      	case "00000010":
//			      		contenttype="BINARY";
//			      		break;
//			      	case "00000011":
//			      		contenttype="HYPERLINKS";
//			      		break;
//			      	case "00000100":
//			      		contenttype="FILEURL";
//			      		break;
//		        }
//	    		Response response = null;
//		        try {
//		        	response = messageFactory.createResponse(200, (Request)sIPRequest);
//		        	sipServerTransaction.sendResponse(response);
//		        } catch (ParseException e) {
//		        	e.printStackTrace();
//		        } catch (SipException e) {
//		        	e.printStackTrace();
//		        } 
////    		    		router.sendMessage2(sipUserName,"sds", parts[1], grouporone);
//	    		if(emergencyind5.equals("one-to-one-sds")) {
//	    			String receiver = get1.string_try_mcdata_resource_receiver(xmlString);
//
//	    			System.out.println("[onmessage] onereceiver"+receiver+","+parts[1]);
////	    			router.sendMessage2(receiver,"sds", parts[1], grouporone, sipUserName);
//	    			//需改成收到之client id
//	    		}else {
//	    			System.out.println("[onmessage] groupreceiver"+emergencyind6+","+parts[1]);
////	    			router.sendMessage2(emergencyind6,"sds", parts[1], grouporone, sipUserName);
//	    		}
//	    		String[] emergencyData = {parts[0], parts[1], contenttype, emergencyind3,emergencyind4,emergencyind5,emergencyind6};
////    		    		support.firePropertyChange("MCDatasipMessage", null, emergencyData);
////    		    		sendHttpsPostRequest(parts[1]);
//		        
//		        
////    	            }else {
////    	            	
////    	            	sendOKFromRequest((Request)requestObj.getSipRequest(), sipServerTransaction);
////    	            	String xmlString = requestObj.getContentString();
////    		    		try_parser get1 = new try_parser();
////    		    		if(get1.string_try_mcdata_notification(xmlString)=="false") {
////    			    		String emergencyind = get1.string_try_mcdata_signalling_mandatory(xmlString);
////    			    		if(emergencyind=="true") {
////    			    			String content =get1.string_try_mcdata_payload_fd_payload_content(xmlString);
////    			    			String[] parts = content.split(", ", 2);
////    			    			String path = parts.length > 1 ? parts[1] : "";
////    			    			String callinguser = get1.string_try_mcdata_info_callinguser(xmlString);
////    			    			// 取得 "FDfile/" 之後的值
////    			    			String[] pathParts = path.split("FDfile/", 2);
////    			    			String fileName = pathParts.length > 1 ? pathParts[1] : "";
////    			    			String conversationid = get1.string_try_mcdata_signalling_conversationid(xmlString);
////    			    			String emergencyind5 = get1.string_try_mcdata_signalling_applicationid(xmlString);
////    			    			String useruri = get1.string_try_mcdata_payload_fd_useruri(xmlString);
////    			    			if(emergencyind5=="true") {
////    			    				//todo
////    				    		}else {
////    		//		    			String emergencyind6 = get1.string_try_mcdata_signalling_payloadcontent(xmlString);
////    				    			//notify usere autodownload
////    				    		}
////    		//	    			generate an FD NOTIFICATION indicating
////    		//	    			shall attempt to download the file
////    			    			String emergencyind6 = get1.string_try_mcdata_info_requesttype(xmlString);
////    			    			String emergencyind1 = get1.string_try_mcdata_payload(xmlString);
////    			    			String[] emergencyData = {emergencyind1, emergencyind6, "mandatory download", content, useruri};
////    			    			support.firePropertyChange("MCDatasipMessageFD", null, emergencyData);
////    			    			String groupuri = null;
////    			    			if(emergencyind6.equals("group")){
////    			    				groupuri=get1.string_try_mcdata_info_groupuri(xmlString);
////    			    			}
////    			    			startDownload(path, fileName, groupuri, conversationid,callinguser);
////    			    		}else {
////    			    			String content =get1.string_try_mcdata_payload_fd_payload_content(xmlString);
////    		//	    			System.out.println("[test1]"+content);
////    			    			String[] parts = content.split(", ", 2);
////    			    			String path = parts.length > 1 ? parts[1] : "";
////    		
////    			    			// 取得 "FDfile/" 之後的值
////    			    			String[] pathParts = path.split("FDfile/", 2);
////    			    			String fileName = pathParts.length > 1 ? pathParts[1] : "";
////    		
////    			    			System.out.println("完整路徑: " + path);
////    			    			System.out.println("文件名稱: " + fileName);
////    			    			String useruri = get1.string_try_mcdata_payload_fd_useruri(xmlString);
////    		//	    			System.out.println("[test2]"+useruri);
////    			    			String conversationid = get1.string_try_mcdata_signalling_conversationid(xmlString);
////    			    			String apporuser = get1.string_try_mcdata_signalling_applicationid(xmlString);
////    			    			if(apporuser=="true") {
////    			    				//todo
////    				    		}else {		    			
////    				    			String emergencyind6 = get1.string_try_mcdata_signalling_payloadcontent(xmlString);//detect for user or not	    			
////    				    		}
////    		
////    			    			String emergencyind6 = get1.string_try_mcdata_info_requesttype(xmlString);//null
////    			    			String callinguser = get1.string_try_mcdata_info_callinguser(xmlString);
////    			    			String emergencyind1 = get1.string_try_mcdata_payload(xmlString);
////    			    			System.out.println("[emergencyind1]"+emergencyind1);
////    			    			String[] emergencyData = {emergencyind1, emergencyind6, "not mandatory download", content, useruri};
////    			    			support.firePropertyChange("MCDatasipMessageFD", null, emergencyData);
////    			    			String groupuri = null;
////    			    			if(emergencyind6.equals("group")){
////    			    				groupuri=get1.string_try_mcdata_info_groupuri(xmlString);//
////    			    			}
////    			    			
////    			    			//start  timer
////    			
////    			            	clientUI.showDownloadDialog(fileName, instance);
////    			            	System.out.println("[start download]");
////    			            	System.out.println("[downloadDecision2]"+instance.downloadDecision);
////    			            	DownloadDecision  down = getDownloadDecision();
////    			            	System.out.println("[start download]"+down);
////    			            	switch (down) {
////    			            		
////    				                case ACCEPTED:
////    				                    // 用户接受请求，执行下载
////    				                	System.out.println("[getDownloadDecision] ACCEPTED");
////    				                    startDownload(path, fileName, groupuri, conversationid,callinguser);
////    				                    break;
////    				                case REJECTED:
////    				                    // 用户拒绝请求，取消操作
////    				                	System.out.println("[getDownloadDecision] REJECTED");
////    				                    cancelDownload(groupuri, conversationid,callinguser);
////    				                    break;
////    				                case DEFERRED:
////    				                    // 用户选择稍后下载，可能存储状态或者提醒用户
////    				                	System.out.println("[getDownloadDecision] DEFERRED");
////    				                    deferDownload(groupuri, conversationid,callinguser);
////    				                    break;
////    				                default:
////    				                    throw new IllegalStateException("Unexpected value: " + down);
////    				            }
////    		//	            	HTTP_fd_download(path,fileName);
////    		//	    			sendmessage_notification("mcdataserver", groupuri, conversationid);
////    			    		}
////    			    		
////    		            }else {
////    		    			String notificationtype = get1.string_try_mcdata_notification(xmlString);
////    		    			String senderuser = get1.string_try_mcdata_sender(xmlString);
////    		    			System.out.println("[senderuser] "+senderuser);
////    		    			if(notificationtype.equals("00000001")) {
////    		    				System.out.println("[getDownloadDecision] ACCEPTED"+senderuser);
////    		    				String[] emergencyData = {"ACCEPTED",senderuser};
////    		    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
//////    		    				accepted
////    		    			}else if(notificationtype.equals("00000010")) {
////    		    				System.out.println("[getDownloadDecision] REJECTED"+senderuser);
////
////    		    				String[] emergencyData = {"REJECTED",senderuser};
////    		    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
//////    		    				rejected
////    		    			}else if(notificationtype.equals("00000011")) {
////    		    				System.out.println("[getDownloadDecision] complete"+senderuser);
////
////    		    				String[] emergencyData = {"complete",senderuser};
////    		    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
//////    		    				completed
////    		    			}else if(notificationtype.equals("00000100")) {
////    		    				System.out.println("[getDownloadDecision] DEFERRED"+senderuser);
////    		    				String[] emergencyData = {"DEFERRED",senderuser};
////    		    				support.firePropertyChange("MCDatasipMessageFDnotification", null, emergencyData);
//////    		    				deffered
////    		    			}
////    		    		}
//    		}
//	    } catch (ParseException e) {
//	        e.printStackTrace();
//	    } 
//    }
    
    //sdsmsrp
//    private void onInviteOK(ResponseObject responseObj, ResponseEvent responseEvent) throws IOException, InterruptedException {
//  		try {
////  			System.out.println("[receive oninviteok]");
//			Response response = responseEvent.getResponse();
//			ToHeader toHeader = (ToHeader) response.getHeader(ToHeader.NAME);
//			String[] parts = toHeader.toString().split(":|@");
//			
//			String xmlString = response.toString();
//			try_parser get1 = new try_parser();
//	    	Address address = toHeader.getAddress();
//	
//	    	 // 從 URI 中取得 user 部分
//	    	SipURI sipURI = (SipURI) address.getURI();
//	    	String toUser = sipURI.getUser();
//	    	 
//	    	CallIdHeader callIdHeader = (CallIdHeader) response.getHeader(CallIdHeader.NAME);
////	    	callIdHeader.getCallId()
//			String sdp1 = get1.string_try_mcdata_sdp(xmlString);
//    	  	String temp = sdp1.substring("msrp://".length());
//	    	 // 分割出 IP 和 port
//	    	 String[] parts1 = temp.split("[:/]");
//	    	 String port = parts1[1];
//	    	 session.onOutboundInviteSuccess(toUser, port);
////	    	 String targetName = sipUserName+":"+toUser;
////    		session.setport(Integer.valueOf(port));
////    		session.connect();
////    		session.sendPendingFile();
//			
//			ClientTransaction clientTransaction = responseEvent.getClientTransaction();
//	        Dialog dialog = clientTransaction.getDialog();
//			SIPRequest ack = (SIPRequest)dialog.createAck(responseObj.getCSeq().getSeqNumber());
//
////		    System.out.println("ack request sent successfully."+ack);
////			ack.setRequestURI((URI)SipMessageUtils.createSipUri(parts[2], RemoteIp, RemotePort, null));
//			dialog.sendAck((Request)ack);
//			 try {
//		          Thread.sleep(4000); // 2000毫秒 = 2秒
//		      } catch (InterruptedException e) {
//		          e.printStackTrace();
//		      }
//			try {
//			    // 创建 BYE 请求
//			    Request byeRequest = dialog.createRequest(Request.BYE);
//			    byeRequest.removeHeader(RouteHeader.NAME);
//			    ClientTransaction byeTransaction = sipProvider.getNewClientTransaction(byeRequest);
//
//			    if (dialog.getState() == DialogState.CONFIRMED) {
////			        dialog.sendRequest(byeTransaction);
//			    }
//
////			    System.out.println("BYE request sent successfully."+byeRequest);
//			} catch (Exception e) {
//			    e.printStackTrace();
////			    System.out.println("Failed to send BYE request.");
//			}
//
//	    } catch (InvalidArgumentException e) {
//	    	e.printStackTrace();
//	    } catch (SipException e) {
//	    	e.printStackTrace();
//	    }
//    }
    
//    // msrp
    /**
     * INVITE 收到 200 OK：以 Call-ID 找出對應的傳送，在背景連線並送出內容（不佔用 SIP 收訊執行緒）。
     * MCData 的 INVITE 一律先回 ACK（server 沒收到 ACK 約 60 秒會結束通話）；MCPTT 維持原本行為。
     */
    private void onInviteOK(ResponseObject responseObj, ResponseEvent responseEvent) throws IOException, InterruptedException {
        Response response = responseEvent.getResponse();
        String callId = ((CallIdHeader) response.getHeader(CallIdHeader.NAME)).getCallId();
        if (isMcpttInvite(responseEvent.getClientTransaction().getRequest())) {
            onMcpttAnswer(responseObj, responseEvent, callId);
            return;
        }
        if (isMcdataInvite(responseEvent.getClientTransaction().getRequest())) {
            ackMediaInvite(responseObj, responseEvent.getClientTransaction().getDialog(), callId);
        }
        sdsInvites.remove(callId);
        byte[] answer = response.getRawContent();
        if (sdsSessions != null && sdsSessions.onAnswer(callId, answer == null ? "" : new String(answer, StandardCharsets.UTF_8))) {
            return;
        }
        ClientMsrpSession msrp = clientSessionMap.get(callId);   // 要在 ACK 之後取：這之後才結束的傳送會自己送 BYE
        if (msrp == null) {
            // 傳送已結束（例如等太久已判定失敗）才收到 200 OK，或不是由 sendInviteMSRP / sendFDmediaplane 發起：
            // 有回 ACK 的就接著 BYE，不讓 server 空等；MCPTT 不在 mediaDialogs 裡，不受影響
            endMediaDialog(callId, 0);
            return;
        }
        if (!msrp.markAnswered()) {
            return;   // 重送的 200 OK，已經在連線或傳送中
        }
        try {
            String sdp = new try_parser().string_try_mcdata_sdp(response.toString());   // msrp://ip:port/...
            msrp.setServerSdp(sdp, response.toString().contains("a=setup:passive"));
            MsrpThreadPoolManager.SEND_CONNECT_POOL.execute(() -> {
                try {
                    msrp.connect();
                    msrp.sendPending();
                } catch (IOException e) {
                    System.err.println("[MSRP] connect failed: " + e.getMessage());   // 已寫 log 並釋放
                }
            });
        } catch (RuntimeException e) {
            msrp.fail("bad_invite_answer:" + e);
        }
    }

    /** 已接通、還沒結束的 media plane 發送通話，key = Call-ID；收到或送出 BYE 時移除 */
    private final ConcurrentHashMap<String, Dialog> mediaDialogs = new ConcurrentHashMap<>();
    /** 舊 server（不回 MSRP 200）會自己 BYE；等這麼久還沒有才由 client 送 */
    private static final long NO_ACK_BYE_DELAY_MS = 5000L;

    /** 只送 BYE，與 REGISTER / PUBLISH 續約分開，互不拖累 */
    private static final ScheduledExecutorService BYE_SCHEDULER = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "msrp-bye");
        t.setDaemon(true);
        return t;
    });

    private static boolean isMcdataInvite(Request invite) {
        Header service = invite.getHeader("P-Preferred-Service");
        return service != null && service.toString().contains("mcdata.");
    }

    private void ackMediaInvite(ResponseObject responseObj, Dialog dialog, String callId) {
        try {
            Request ack = dialog.createAck(responseObj.getCSeq().getSeqNumber());
            toServer(ack);
            mediaDialogs.put(callId, dialog);
            dialog.sendAck(ack);
        } catch (Exception e) {
            System.err.println("[MSRP] send ACK failed: " + e);
        }
    }

    /** server 重送 INVITE 的 200 代表沒收到 ACK */
    private void resendAck(ResponseObject responseObj, Response response) {
        CSeqHeader cseq = (CSeqHeader) response.getHeader(CSeqHeader.NAME);
        CallIdHeader callId = (CallIdHeader) response.getHeader(CallIdHeader.NAME);
        if (response.getStatusCode() / 100 != 2 || cseq == null || callId == null || !Request.INVITE.equals(cseq.getMethod())) {
            return;
        }
        Dialog dialog = mediaDialogs.get(callId.getCallId());
        if (dialog != null) {
            ackMediaInvite(responseObj, dialog, callId.getCallId());
        }
    }

    /** ACK / BYE 一律送到設定的 server（與 INVITE 相同），不依賴 server Contact 裡的 IP 是否連得到。 */
    private void toServer(Request request) throws ParseException, InvalidArgumentException {
        URI uri = (URI) request.getRequestURI().clone();
        if (uri instanceof SipURI) {
            ((SipURI) uri).setHost(RemoteIp);
            ((SipURI) uri).setPort(RemotePort);
            ((SipURI) uri).setTransportParam(transport);
            request.setRequestURI(uri);
        }
    }

    /** 結束發送通話：送 BYE。server 已先 BYE、或通話沒有接通時不做事。 */
    private void endMediaDialog(String callId, long delayMs) {
        if (!mediaDialogs.containsKey(callId)) {
            return;
        }
        BYE_SCHEDULER.schedule(() -> sendMediaBye(callId), delayMs, TimeUnit.MILLISECONDS);
    }

    private void sendMediaBye(String callId) {
        Dialog dialog = mediaDialogs.remove(callId);
        if (dialog == null || dialog.getState() == DialogState.TERMINATED) {
            return;
        }
        try {
            Request bye = dialog.createRequest(Request.BYE);
            toServer(bye);
            dialog.sendRequest(sipProvider.getNewClientTransaction(bye));
        } catch (Exception e) {
            System.err.println("[MSRP] send BYE failed: " + e);
            dialog.delete();
        }
    }

//    
//    group call
//    private void onInviteOK(ResponseObject responseObj, ResponseEvent responseEvent) {//groupcall
////    	System.out.println("oninviteok begin");
//    	Dialog dialog = responseEvent.getDialog();
//    	String domain = responseObj.getCallIdString();
//    	domain = domain.substring(domain.indexOf("@") + 1, domain.length());
//    	ToHeader toHeader = (ToHeader) responseObj.getTo();
//    	String toURI = "";
//        if (toHeader != null) {
//            Address address = toHeader.getAddress();
//            toURI = address.getURI().toString();  // 例如：sip:user@domain.com
////            System.out.println("[toHeader URI] " + toURI);
//        }
//        if (toURI.startsWith("sip:")) {
//            toURI = toURI.substring(4);  // 去掉前面4個字元 "sip:"
//        }
//
//    	try { 	
//    		if (responseObj.getEventHeader() != null) {
//    			String EventHeader = responseObj.getEventHeader();
//    			EventHeader = EventHeader.replaceAll("\\s+", "");
//    			if (EventHeader.equals("MEGC")) {
//    				MediaSipSession mediaSipSession = mediaSipSessionMap.get(responseObj.getCallIdString());
//    				if (mediaSipSession == null)
//    					return; 
//    				SIPDialog sipDialog = (SIPDialog)mediaSipSession.getDialog();
//    				sendACK(responseObj, (Dialog)sipDialog);
//    			} 
//    		} else {
////    			MySdpInfo mySdpInfo = getSDPInfo(new String(responseObj.getRawContent()));//將Server端rtcp存到mysdpinfo中
////      		Map<String, MediaSipSession> sessionMap = mediaSipSessionMap;
//    			MediaSipSession mediaSipSession = mediaSipSessionMap.get(responseObj.getCallIdString());
//    			mediaSipSession.setDialog(dialog);
////    			mediaSipSession.setproxy(proxy);//在send的時候就可以執行
////    			System.out.println("[ session]"+mediaSipSession);
//    			if (mediaSipSession == null)
//    				return; 
//    			if (mediaSipSession.isActive())
//    				return; 
//    			String GroupURI = mediaSipSession.getPeerInfo().getPeerSipUri().toString().split("sip:")[1];
//    			this.GroupName = GroupURI.split("@")[0];
//    			SIPDialog sipDialog = (SIPDialog)responseEvent.getDialog();
//    			sendACK(responseObj, (Dialog)sipDialog);//單純sendack
//    			setPeerInfoFromResponse(responseObj, mediaSipSession, GroupURI);
//				activeMediaSipSession(mediaSipSession, toURI);
//				 Proxy proxy = mediaSipSession.getproxy();
//				 RTCPThread rtcpThread = proxy.getRTCPProxy().getRTCPThread();
//				 rtcpThread.setOnRtcpConnectListener(new OnRtcpConnectListener() {
//					    @Override
//					    public void onConnect(MediaSipSession session2) {
//					        System.out.println("RTCP CONNECTED → 開始 Floor Request");
//					        // proxy.startSendingAudio(session);
//					        if(nobutton) {
//			    				System.out.println("[setSessionsetuptrue begin]"+GroupName);
//			    				try {
////									groupcallsov(GroupName+"@140.113.110.221", "");
////									groupcallsov(GroupName+"@140.113.110.221");
//								} catch (Exception e) {
//									// 
//									e.printStackTrace();
//								}
//			
//			    				System.out.println("[setSessionsetuptrue]");
//			    				session.setSessionsetupok(true);
//			    			}
//					    }
//					});
//    			String GroupName = getTarget(MediaSipSession.getSipTarget()).split("@")[0];
//    			String ServerIP = getTarget(MediaSipSession.getSipTarget()).split("@")[1];
////    			sendReferPRG2(GroupName, ServerIP, mediaSipSession);
//    			sendReferPRG(GroupName, ServerIP, mediaSipSession);
//    			
////    			System.out.println("[nobutton]"+nobutton);
////    			if(nobutton) {
////    				System.out.println("[setSessionsetuptrue begin]");
////    				groupcallsov(GroupName, "");
////
////    				System.out.println("[setSessionsetuptrue]");
////    				session.setSessionsetupok(true);
////    			}
//    		} 
//    	} catch (Exception e) {
//    		e.printStackTrace();
//    	} 
//    }
    
    private void onNotifyRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction) throws PeerUnavailableException, ParseException, IOException {
    	System.out.println("receive notify");
    	sendOKFromRequest((Request)requestObj.getSipRequest(), sipServerTransaction);
    	
        String eventType = getNotifyEventType(requestObj);
        if (eventType != null && 
        		!eventType.equals("presence"))
        	if (!eventType.equals("conference"))
        		if (!eventType.contains("xcap-diff"))
        			if (eventType.equals("affiliation") || eventType.equals("de-affiliation")) {
        				ParserResult(requestObj.getSipRequest());    
        			}else if(eventType.equals("mcpttgroupcall")) {
  						System.out.println("groupcallnotify");
  						notifyIWFgroupcall(requestObj);
//  						router.sendSOV(eventType, eventType);
  					}
    }
    
    private void notifyIWFgroupcall(RequestObject requestObj) {
    	SIPRequest request = requestObj.getSipRequest(); // 依你實作的方法名稱調整

    	FromHeader fromHeader = (FromHeader) request.getHeader(FromHeader.NAME);

    	SipURI sipUri = (SipURI) fromHeader.getAddress().getURI();

    	String result = sipUri.getUser() + "@" + sipUri.getHost();
    	System.out.println("[test]"+result);
    	try {
			session.groupcallsov(result);
		} catch (Exception e) {
			// 
			e.printStackTrace();
		}
    }

	private String getNotifyEventType(RequestObject requestObj) {
        if (!requestObj.getSipRequest().hasHeader("Event")) {
            return null;
        }
        return ((EventHeader)requestObj.getSipRequest().getHeader("Event")).getEventType();
    }

    private void sendOKFromRequest(Request request, SIPServerTransactionImpl transaction) {
        try {    	
        	Response response = messageFactory.createResponse(200, request);
        	SIPResponse response1 = (SIPResponse)response;
        	transaction.sendResponse(response);
        } catch (ParseException e) {
        	e.printStackTrace();
        } catch (SipException e) {
        	e.printStackTrace();
        } 
    }
    
    /**
     * 解析 affiliation / de-affiliation NOTIFY 的結果。
     * 原本用 JOptionPane 在 SIP 執行緒上彈出 modal 視窗，會卡住該 user 的 SIP 事件處理，
     * 改為回呼 UserSession → UI 訊息區顯示。群組名稱查不到時改用 URI，不再丟例外。
     */
    private void ParserResult(SIPRequest sipRequest) throws PeerUnavailableException, ParseException, IOException {
        String eventType = ((EventHeader)sipRequest.getHeader("Event")).getEventType();
        boolean isAffiliation = "affiliation".equals(eventType);
        RequestObject read = RequestObject.parse(sipRequest);
        read.onMutiPartContent(sipRequest);
        String pidf = read.get_pidf();
        try_parser get = new try_parser();
        List<String> pidf_grouplist = get.string_try_pidf_get(pidf);
        if (pidf_grouplist == null || pidf_grouplist.size() < 2) {
            session.onAffResult(isAffiliation, "?", "", "Cannot parse " + eventType + " result.", true);
            return;
        }
        String groupURI = pidf_grouplist.get(0);
        String status = pidf_grouplist.get(1);
        String groupName = lookupGroupName(groupURI);
        String result;
        switch (status) {
            case "1": result = "The result of affiliation is successful. [" + groupName + "]"; break;
            case "2": result = "The result of de-affiliation is successful. [" + groupName + "]"; break;
            case "3": result = "The number of MCPTT group [" + groupName + "] exceeds the upper limit."; break;
            case "4": result = "The selected MCPTT group [" + groupName + "] has been affiliated before."; break;
            case "5": result = "The selected MCPTT group [" + groupName + "] has not been affiliated yet."; break;
            case "6": result = "The selected MCPTT group [" + groupName + "] does not exist."; break;
            case "7": result = "The number of MCPTT group [" + groupName + "] members cannot be less than two."; break;
            default:  result = eventType + " result status=" + status + " [" + groupName + "]"; break;
        }
        boolean isWarning = !("1".equals(status) || "2".equals(status));
        session.onAffResult(isAffiliation, groupName, status, result, isWarning);
    }

    /** 由 Group URI 反查 display name；群組清單尚未載入或查不到時回傳 URI 本身。 */
    private String lookupGroupName(String groupURI) {
        HashMap<String, String> dict = this.getGroupdictionary();
        if (dict != null) {
            List<String> keys = this.getKeyList(dict, groupURI);
            if (!keys.isEmpty()) {
                return keys.get(0);
            }
        }
        return groupURI;
    }
    
    public HashMap<String, String> getGroupdictionary() {
        getGroupList gl = this.grouplist;   // 尚未按過 Refresh 時為 null
        return gl == null ? new HashMap<String, String>() : gl.getGroupdictionary();
    }

    public List<String> getKeyList(HashMap<String, String> map, String value) {
        ArrayList<String> keyList = new ArrayList<String>();
        for (String getKey : map.keySet()) {
            if (value == null || !value.equals(map.get(getKey))) continue;
            keyList.add(getKey);
        }
        return keyList;
    }
    
    private void sendACK(ResponseObject responseObject, Dialog dialog) {
        try {
            SIPRequest ack = (SIPRequest)dialog.createAck(responseObject.getCSeq().getSeqNumber());
            ack.setRequestURI(SipMessageUtils.createSipUri(sipUserName, RemoteIp, RemotePort, null));
            dialog.sendAck(ack);
        }
        catch (InvalidArgumentException e2) {
            e2.printStackTrace();
        }
        catch (SipException e3) {
            e3.printStackTrace();
        }
    }
    
    static MySdpInfo getSDPInfo(String sessionDescription) throws Exception {
//    	System.out.println("-----------------------------------------");
//    	System.out.println(sessionDescription);
//    	System.out.println("---------------------------------------------");
    	
        String[] lines = sessionDescription.trim().replaceAll(" +", " ").split("[\r\n]+");
        String mediaType = "";
        String peerIP = "n/a";
        int peerPort = -1;
        int peerRtcpPort = -1;
        String peerRtcpIp = null;
        boolean symmetric = false;
        boolean inMedia = false;
        String[] stringArray = lines;
        int n2 = lines.length;
        int n3 = 0;
        while (n3 < n2) {
            String lineRtcp;
            List<String> matched;
            String line = stringArray[n3];
            if (line.startsWith("m=")) {
                inMedia = true;
            } else if (!inMedia && line.trim().equals("a=x-mcptt-symmetric:1")) {
                symmetric = true;
            }
            if (line.charAt(0) == 'c') {
                String linec = line;
                matched = getMatched(linec, "IP[0-9]* [0-9.]*");
                if (matched.size() != 1) throw new Exception("content/IP error!!");
                peerIP = matched.get(0).replace("IP4", "").replace("IP6", "").trim();
            } else if (line.charAt(0) == 'm') {
                String linem = line;
                matched = getMatched(linem, "(m=audio [0-9]* RTP/AVP)|(m=video [0-9]* RTP/AVP)");
                if (matched.size() == 1) {
                    mediaType = getMatched(matched.get(0), "audio|video").get(0);
                    peerPort = Integer.parseInt(matched.get(0).replace("m=audio", "").replace("m=video", "").replace("RTP/AVP", "").trim());
                }
            } else if (line.charAt(0) == 'a' && (matched = getMatched(lineRtcp = line, "a=rtcp:[0-9]+")).size() == 1) {
                Matcher rtcpIp = Pattern.compile("a=rtcp:[0-9]+ IN IP4 ([0-9.]+)").matcher(line);   // RFC 3605，可帶不同 IP
                if (rtcpIp.find()) {
                    peerRtcpIp = rtcpIp.group(1);
                }
                peerRtcpPort = Integer.parseInt(matched.get(0).replace("a=rtcp:", "").trim());
            }
            ++n3;
        }
        MySdpInfo mySdpInfo = new MySdpInfo();
        mySdpInfo.setIp(peerIP);
        mySdpInfo.setPort(peerPort);
        mySdpInfo.setRtcpPort(peerRtcpPort > 0 || peerPort <= 0 ? peerRtcpPort : peerPort + 1);   // 沒有 a=rtcp 時用 RTP 的下一個 port
        mySdpInfo.setSymmetric(symmetric);
        mySdpInfo.setRtcpIp(peerRtcpIp);
        mySdpInfo.setMediaType(mediaType);
        return mySdpInfo;
    }
    
    private static List<String> getMatched(String s, String regex1) {
        ArrayList<String> matchList = new ArrayList<String>();
        Pattern pattern1 = Pattern.compile(regex1);
        Matcher matcher = pattern1.matcher(s);
        while (matcher.find()) {
            matchList.add(matcher.group());
        }
        return matchList;
    }
    
    private void activeMediaSipSession(MediaSipSession mediaSipSession, String toURI) {
    	System.out.println("[activeMediaSipSession]to URI: "+toURI);
        try {
            PeerInfo peerInfo = mediaSipSession.getPeerInfo();
//            System.out.println("[activeMediaSipSession]peerInfo"+peerInfo.getPeerIp()+", "+peerInfo.getPeerRtpPort());
            if (!peerInfo.getPeerIp().equals("n/a") && peerInfo.getPeerRtpPort() != -1) {
                String peerIp = peerInfo.getPeerIp();
                int peerPort = peerInfo.getPeerRtcpPort();
                Proxy proxy = mediaSipSession.getproxy();
                proxy.getRTCPProxy().getRTCPThread().setMediaSipSessionMap(mediaSipSessionMap);
//                System.out.println("[proxy]thread"+proxy.getRTCPProxy());
                RTCPProxy rtcpProxy = proxy.getRTCPProxy();
                RTCPThread rtcpThread = rtcpProxy.getRTCPThread();
//                rtcpProxy.getRTCPThread().setuserid(config.getDisplayName());
                
                rtcpProxy.getRTCPThread().setgroupname(toURI);
                
                rtcpProxy.getRTCPThread().setrouter(router);
                rtcpThread.setMediaSipSessionMap(mediaSipSessionMap);
                mediaSipSession.getMediaSessionState().setRtpport(mediaSipSession.getRtpPort());
                mediaSipSession.getMediaSessionState().setrtpSocket(proxy.getRTCPProxy().getRTCPThread().getHandler().getRtpSocket());
                mediaSipSession.getMediaSessionState().changeState(2, "", this.localIpb);//啟動RTP
                mediaSipSession.setIsActive(true);//啟動RTcP
                
                Thread receiver = new Thread(() -> {
                    byte[] buffer = new byte[1500];
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

                    DatagramSocket rtpSocket = mediaSipSession.getMediaSessionState().getrtpSocket();
                    while (true) {
                        try {
                            packet.setLength(buffer.length);
                            rtpSocket.receive(packet);

                            int packetLength = packet.getLength();
                            byte[] receivedData = packet.getData();
                            
                            // RTP header 是 12 bytes（不含擴充）→ 跳過前 12 bytes
                            int rtpHeaderSize = 12;
                            if (packetLength <= rtpHeaderSize) continue; // 無有效 payload

                            int payloadLength = packetLength - rtpHeaderSize;
                            byte[] g711Payload = new byte[payloadLength];
                            System.arraycopy(receivedData, rtpHeaderSize, g711Payload, 0, payloadLength);

                            String base64Pcm = g711ToBase64PCM(g711Payload);

//                            System.out.println(sipUserName+"收到 RTP 封包，大小: " + packetLength + "，轉換後 Base64 PCM: " + base64Pcm);
//                            System.out.println(sipUserName+"收到 RTP 封包");
                            // [暫停 IWF→LMR，測試 LMR→IWF 用；恢復時拿掉註解] router.sendVOICE(config.getDisplayName(), base64Pcm, this.config.getDeviceId());
                            
//                            router.sendVOICE("groupname", base64Pcm);

                        } catch (IOException e) {
                            if (!rtpSocket.isClosed()) {   // 通話結束時會關閉 socket，屬正常
                                e.printStackTrace();
                            }
                            break;
                        }
                    }
                }, "RTPReceiver");
                receiver.setDaemon(true);
                receiver.start();

            }
        }
        catch (Exception e2) {
            e2.printStackTrace();
        }
    }
    
//    public void sendText(String text) {
//        RadioMessage msg = new RadioMessage();
//        msg.setFrom(config.getDisplayName());
//        msg.setType("text");
//        msg.setContent(text);
//
////        router.sendMessage2(config.getDisplayName(), msg);
//    }
    
    /** 要求發言權；結果由 UserSession 的 onFloorGranted / onFloorLost 通知。還沒接通時不做事，接通後才要求。 */
    public void groupcallsov(String groupname) {
        MediaSipSession call = groupNameToSessionMap.get(groupname);
        if (call == null || !call.isActive() || !call.isConnectNotified()) {
            return;
        }
        sequenceNumber = 0;
        timestamp = 0;
        ssrc = new Random().nextInt();
        call.getFloor().request();
    }

    public void groupcallsovnobutton(String groupname) throws Exception {
        try {
            sendInvite2(groupname, RemoteIp, 70);
        } catch (Throwable e) {
            e.printStackTrace();
            session.onCallFailed(groupname + "@" + RemoteIp, String.valueOf(e));
        }
    }

    /** 結束發話（或取消還沒有結果的要求）。 */
    public void groupcalleov(String groupname, String groupuri) {
        MediaSipSession call = groupNameToSessionMap.get(groupname);
        FloorControl floor = call == null ? null : call.getFloor();
        if (floor != null) {
            floor.release();
        }
    }

    boolean hasCall(String groupname) {
        return groupNameToSessionMap.containsKey(groupname);
    }

    /** 放棄還沒接通的通話；已接通的不動。 */
    void abandonCall(String groupname) {
        MediaSipSession call = groupNameToSessionMap.get(groupname);
        if (call != null && !call.isActive()) {
            closeSession(call);
        }
    }

    /** 舊的測試方法，沒有呼叫端。 */
    public static void sendRTPTestPacket(DatagramSocket socket, String peerIp, int peerPort) throws Exception {
        byte[] rtpPacket = new byte[12 + 160]; // 12 bytes RTP header + 160 bytes payload (e.g., 20ms PCM data)

        // 建立 RTP Header
        rtpPacket[0] = (byte) 0x80; // Version=2, Padding=0, Extension=0, CC=0
        rtpPacket[1] = (byte) 0x60; // Marker=0, PayloadType=96 (dynamic)
        
        // 序號
        int sequenceNumber = 1000;
        rtpPacket[2] = (byte) ((sequenceNumber >> 8) & 0xFF);
        rtpPacket[3] = (byte) (sequenceNumber & 0xFF);

        // 時戳
        int timestamp = 16000;
        rtpPacket[4] = (byte) ((timestamp >> 24) & 0xFF);
        rtpPacket[5] = (byte) ((timestamp >> 16) & 0xFF);
        rtpPacket[6] = (byte) ((timestamp >> 8) & 0xFF);
        rtpPacket[7] = (byte) (timestamp & 0xFF);

        // SSRC
        int ssrc = 0x12345678;
        rtpPacket[8] = (byte) ((ssrc >> 24) & 0xFF);
        rtpPacket[9] = (byte) ((ssrc >> 16) & 0xFF);
        rtpPacket[10] = (byte) ((ssrc >> 8) & 0xFF);
        rtpPacket[11] = (byte) (ssrc & 0xFF);

        // Payload 填入假音訊資料
        for (int i = 12; i < rtpPacket.length; i++) {
            rtpPacket[i] = (byte) 0x7F; // 模擬靜音資料
        }

        // 傳送封包
        InetAddress destAddr = InetAddress.getByName(peerIp);
        DatagramPacket packet = new DatagramPacket(rtpPacket, rtpPacket.length, destAddr, peerPort);
        socket.send(packet);
        System.out.println("Local RTP socket bound to: " + socket.getLocalAddress() + ":" + socket.getLocalPort());

        System.out.println("RTP 測試封包已送出到 " + peerIp + ":" + peerPort);
    }
    
    public void sendHexG711Packet(DatagramSocket socket, String peerIp, int peerPort, String hexG711Data) throws Exception {
        byte[] g711Payload = hexStringToByteArray(hexG711Data.replaceAll("\\s+", ""));

        int maxPayloadSize = 160;//431
        
        InetAddress destAddr = InetAddress.getByName(peerIp);

        for (int offset = 0; offset < g711Payload.length; offset += maxPayloadSize) {
            int payloadLength = Math.min(maxPayloadSize, g711Payload.length - offset);
            
            byte[] rtpPacket = new byte[12 + payloadLength];
            
            // RTP Header
            rtpPacket[0] = (byte) 0x80; // Version: 2, no padding, no extension, no CSRC
//            rtpPacket[1] = (byte) ((offset == 0 ? 0x80 : 0x00) | 8);
            rtpPacket[1] = (byte) 0x00; // Marker=0, PayloadType=0 (G.711 μ-law)
            rtpPacket[2] = (byte) ((sequenceNumber >> 8) & 0xFF);
            rtpPacket[3] = (byte) (sequenceNumber & 0xFF);
            rtpPacket[4] = (byte) ((timestamp >> 24) & 0xFF);
            rtpPacket[5] = (byte) ((timestamp >> 16) & 0xFF);
            rtpPacket[6] = (byte) ((timestamp >> 8) & 0xFF);
            rtpPacket[7] = (byte) (timestamp & 0xFF);
            rtpPacket[8] = (byte) ((ssrc >> 24) & 0xFF);
            rtpPacket[9] = (byte) ((ssrc >> 16) & 0xFF);
            rtpPacket[10] = (byte) ((ssrc >> 8) & 0xFF);
            rtpPacket[11] = (byte) (ssrc & 0xFF);

            // Payload
            System.arraycopy(g711Payload, offset, rtpPacket, 12, payloadLength);
//            for (int i = 0; i < payloadLength; i++) {
//                System.out.printf("%02X ", rtpPacket[12 + i]); // 12 是 RTP header 長度
//            }
            // 傳送封包
            DatagramPacket packet = new DatagramPacket(rtpPacket, rtpPacket.length, destAddr, peerPort);
            socket.send(packet);

            // 累加 RTP header 資訊
            sequenceNumber++;
            timestamp += payloadLength; // 1 byte = 1 sample at 8kHz

            // 可選：模擬語音播放速率 (20ms 封包 = 160 bytes)
            Thread.sleep(20);

        }

//        System.out.println("G.711 RTP 封包已完成傳送，共分 " + ((g711Payload.length + maxPayloadSize - 1) / maxPayloadSize) + " 包");
    }


    // 工具：將 hex 字串轉成 byte[]
    public static byte[] hexStringToByteArray(String s) {
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                                 + Character.digit(s.charAt(i+1), 16));
        }
        return data;
    }

    /** 舊方法，沒有呼叫端。 */
    public void sendReferPRG2(String groupName, String sipServer, MediaSipSession mediaSipSession) throws ParseException, InvalidArgumentException, SipException, ParserConfigurationException, TransformerException {
    	String groupUri =  groupName + "@" + sipServer;

        String groupuri = String.valueOf(groupName) + "@" + sipServer;
    	String temp = "sip:" + groupuri;
//        MediaSipSession mediaSipSession2 = null;
//        for (String key : mediaSipSessionMap.keySet()) {
//            MediaSipSession session = mediaSipSessionMap.get(key);
//            System.out.println("[]"+session.getPeerInfo().getPeerSipUri().toString());
//            if (!session.getPeerInfo().getPeerSipUri().toString().equals(temp)) continue;
//            mediaSipSession2 = session;
//        }
        // --------- 建立 Request-URI ---------
        SipURI requestURI = addressFactory.createSipURI(null, groupUri);

        // --------- Via Header ---------
        ArrayList<ViaHeader> viaHeaders = this.createViaHeader();

        // --------- From / To ---------
        SipURI fromURI = addressFactory.createSipURI(sipUserName, sipServer);
        Address fromAddress = addressFactory.createAddress(fromURI);
        myTag = SipMessageUtils.generateNewTag();
        FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, myTag);

        SipURI toURI = addressFactory.createSipURI(null, groupUri);
        Address toAddress = addressFactory.createAddress(toURI);
        ToHeader toHeader = headerFactory.createToHeader(toAddress, null);

        // --------- Call-ID ---------
        CallIdHeader callIdHeader = sipProvider.getNewCallId();

        // --------- CSeq ---------
        CSeqHeader cSeqHeader = headerFactory.createCSeqHeader(1L, Request.REFER);

        // --------- Max-Forwards ---------
        MaxForwardsHeader maxForwards = headerFactory.createMaxForwardsHeader(70);

        // --------- Contact Header ---------
        Address contactAddress = this.createContactAddress();
        ContactHeader contactHeader = headerFactory.createContactHeader(contactAddress);

        // --------- Request 建立 ---------
        Request referRequest = messageFactory.createRequest(
            requestURI,
            Request.REFER,
            callIdHeader,
            cSeqHeader,
            fromHeader,
            toHeader,
            viaHeaders,
            maxForwards
        );
        referRequest.addHeader(contactHeader);

        // --------- Refer-To Header ---------
        String referToTarget = MediaSipSession.getSipTarget();
        Address referToAddr = addressFactory.createAddress(referToTarget);
        ReferTo referTo = (ReferTo)headerFactory.createReferToHeader(referToAddr);
        referTo.setParameter("session", "prearranged");
        referRequest.setHeader(referTo);
        // --------- P-Preferred-Identity ---------
//        Address ppiAddr = addressFactory.createAddress(fromURI);
//        PPreferredIdentityHeader ppi = headerFactory.createPPreferredIdentityHeader(ppiAddr);
//        referRequest.addHeader(ppi);

        SipURI userURI = addressFactory.createSipURI(sipUserName, localIp);
        Address userURIaddr = addressFactory.createAddress(userURI);

        HeaderFactoryImpl headerfactoryImpl = new HeaderFactoryImpl();
        PPreferredIdentityHeader PPI = headerfactoryImpl.createPPreferredIdentityHeader(userURIaddr);
        referRequest.setHeader(PPI);
        // --------- P-Preferred-Service ---------
        Header pps = headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcptt");
        referRequest.addHeader(pps);

        // --------- Multipart Content (MCPTT-info + SDP) ---------
//        ArrayList<Content> contents = new ArrayList<>();
//        contents.add(ReferMcpttinfocContent(groupName));
//        contents.add(createReferSDPContent(sessinID, socket, null));
//        setMutiPartContents(referRequest, contents);

        
        Content mcpttinfoContent = this.ReferMcpttinfocContent(groupName);
        Content sdpContent = this.createReferSDPContent(sessinID, this.socket, mediaSipSession);
        ArrayList<Content> contents = new ArrayList<Content>();
        contents.add(mcpttinfoContent);
        contents.add(sdpContent);
        this.setMutiPartContents(referRequest, contents);
        // --------- 發送 ---------
        ClientTransaction transaction = sipProvider.getNewClientTransaction(referRequest);
        transaction.sendRequest();

        System.out.println("[Out-of-Dialog REFER] Sent.");
        Proxy proxy = mediaSipSession.getproxy();
//        if (!this.getPESessionE()) {//應該不會走這
        if(false) {
        	System.out.println("[refer]2");
            proxy.getRTCPProxy().getRTCPThread().getHandler().setSession(mediaSipSession);
            proxy.startProxy();
//            instance = this;
//            proxy.getRTCPProxy().getRTCPThread().getHandler().setTwoModeHandler(1, mySdpInfo.getIp(), mySdpInfo.getPort(), this.EMR_parameters.MCPTTUserlocalIp, this.getRtpPort(), this.EMR_parameters.LMRLocalIp, 12001, EMRSdpInfo.getIp(), EMRSdpInfo.getPort());
            System.out.println("[refer]22");
        } else {
        	System.out.println("[refer]3");
        	System.out.println("proxy = " + proxy);
            System.out.println("rtcpProxy = " + proxy.getRTCPProxy());
            System.out.println("rtcpThread = " + proxy.getRTCPProxy().getRTCPThread());
            System.out.println("handler = " + proxy.getRTCPProxy().getRTCPThread().getHandler());
//            System.out.println("mediaSipSession 2= " + mediaSipSession2);
            System.out.println("mediaSipSession = " + mediaSipSession);
//            proxy.getRTCPProxy().getRTCPThread().getHandler().setAllParm(1024, mySdpInfo.getIp(), mySdpInfo.getPort(), this.EMR_parameters.MCPTTUserlocalIp, this.getRtpPort(), this.EMR_parameters.LMRLocalIp, 12001, "255.255.255.255", 30000);
            proxy.getRTCPProxy().getRTCPThread().getHandler().setSession(mediaSipSession);
            
            proxy.startProxy();
            System.out.println("[refer]33");
        }
    }
    
    /** 舊方法，沒有呼叫端。 */
    public void sendReferPRG(String groupName, String sipServer, MediaSipSession mediaSipSession2) throws ParseException, InvalidArgumentException, SipException, ParserConfigurationException, TransformerException {
        AddressFactory addressFactory = this.addressFactory;
        SipProvider sipProvider = this.sipProvider;
        MessageFactory messageFactory = this.messageFactory;
        HeaderFactory headerFactory = this.headerFactory;
        String groupuri = String.valueOf(groupName) + "@" + sipServer;
        String temp = "sip:" + groupuri;
//        MediaSipSession mediaSipSession = null;
//        for (String key : mediaSipSessionMap.keySet()) {
//            MediaSipSession session = mediaSipSessionMap.get(key);
//            System.out.println("[]"+session.getPeerInfo().getPeerSipUri().toString());
//            if (!session.getPeerInfo().getPeerSipUri().toString().equals(temp)) continue;
//            mediaSipSession = session;
//        }
        SIPDialog sipDialog = (SIPDialog)mediaSipSession2.getDialog();
        SIPRequest sipRequest = (SIPRequest)sipDialog.createRequest("REFER");
        sipRequest.getRequestLine().setUri(mediaSipSession2.getPeerInfo().getPeerSipUri());
        Address localAddress = this.createContactAddress();
        ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
        contactHeader.setParameter("isfocus", null);
        sipRequest.setHeader(contactHeader);
        String referToTarget = MediaSipSession.getSipTarget();
        Address referToAddr = addressFactory.createAddress(referToTarget);
        ReferTo referTo = (ReferTo)headerFactory.createReferToHeader(referToAddr);
        referTo.setParameter("session", "prearranged");
        sipRequest.setHeader(referTo);
        SipURI userURI = addressFactory.createSipURI(sipUserName, localIp);
        Address userURIaddr = addressFactory.createAddress(userURI);
        HeaderFactoryImpl headerfactoryImpl = new HeaderFactoryImpl();
        PPreferredIdentityHeader PPI = headerfactoryImpl.createPPreferredIdentityHeader(userURIaddr);
        sipRequest.setHeader(PPI);
        sipRequest.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcptt"));
        Content mcpttinfoContent = this.ReferMcpttinfocContent(groupName);
        Content sdpContent = this.createReferSDPContent(sessinID, this.socket, mediaSipSession2);
        ArrayList<Content> contents = new ArrayList<Content>();
        contents.add(mcpttinfoContent);
        contents.add(sdpContent);
        this.setMutiPartContents(sipRequest, contents);
        sipRequest.getTopmostViaHeader().setRPort();
        SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction(sipRequest);
        mediaSipSession2.getDialog().sendRequest(transaction);
        System.out.println("[refer]");
        Proxy proxy = mediaSipSession2.getproxy();
//        if (!this.getPESessionE()) {//應該不會走這
        if(false) {
        	System.out.println("[refer]2");
            proxy.getRTCPProxy().getRTCPThread().getHandler().setSession(mediaSipSession2);
            proxy.startProxy();
//            instance = this;
//            proxy.getRTCPProxy().getRTCPThread().getHandler().setTwoModeHandler(1, mySdpInfo.getIp(), mySdpInfo.getPort(), this.EMR_parameters.MCPTTUserlocalIp, this.getRtpPort(), this.EMR_parameters.LMRLocalIp, 12001, EMRSdpInfo.getIp(), EMRSdpInfo.getPort());
            System.out.println("[refer]22");
        } else {
        	System.out.println("[refer]3");
            System.out.println("mediaSipSession = " + mediaSipSession2);
//            proxy.getRTCPProxy().getRTCPThread().getHandler().setAllParm(1024, mySdpInfo.getIp(), mySdpInfo.getPort(), this.EMR_parameters.MCPTTUserlocalIp, this.getRtpPort(), this.EMR_parameters.LMRLocalIp, 12001, "255.255.255.255", 30000);
            proxy.getRTCPProxy().getRTCPThread().getHandler().setSession(mediaSipSession2);
            
            proxy.startProxy();
//            System.out.println("[refer]33");
        }
    }

    private Content ReferMcpttinfocContent(String groupName) throws ParserConfigurationException, TransformerException {
        String clientURI = String.valueOf(sipUserName) + "@" + RemoteIp;
        String groupURI = String.valueOf(groupName) + "@" + RemoteIp;
        try_mcpttinfo_factory mcpttinfo2 = new try_mcpttinfo_factory();
        String mcpttinfoxml = mcpttinfo2.string_try_mcpttinfo_factory("Normal", clientURI, groupURI);
        try {
            return this.createContent(mcpttinfoxml, "application", "vnd.3gpp.mcptt-info+xml", null);
        }
        catch (ParseException e2) {
            e2.printStackTrace();
            return null;
        }
    }
    
    private Content createReferSDPContent(long sessionId, DatagramSocket socket, MediaSipSession mediaSipSession) throws ParseException {
        SimpleSessionDescription offerSDP = null;
        offerSDP = this.createOffer(sessionId, mediaSipSession.getprtpPport(), mediaSipSession.getprtcpPport() , this.pIP);
        if (offerSDP != null) {
        	System.out.println("[offerSDP]"+offerSDP);
            return this.createContent(offerSDP.encode(), "application", "sdp", null);
        }
        return null;
    }
    
    private SimpleSessionDescription createOffer(long sessionId, int streamLocalPort, int rtcpPort, String localIPAddr) {
        SimpleSessionDescription offer = new SimpleSessionDescription("IWF", sessionId, localIPAddr);
        SimpleSessionDescription.Media media = null;
        media = offer.newMedia("audio", streamLocalPort, 1, "RTP/AVP");
        media.setRtpPayload(0, "PCMU/8000", null);
        media.setRtpPayload(8, "PCMA/8000", null);
        SimpleSessionDescription.Media mediaRTCP = offer.newMedia("application", rtcpPort, 1, "udp RTCP");
        media.setRtpPayload(127, "telephone-event/8000", "0-15");
        offer.setAttribute("rtcp", String.valueOf(rtcpPort));
        offer.setAttribute("fmtp", "MCPTT mc_queueing;mc_priority=4;mc_granted;mc_implicit_request");
        offer.setAttribute("inactive", "inactive");
        return offer;
    }
    
    public void onMessage(RadioMessage msg) {
//        session.receiveMessage("From " + msg.getFrom() + ": " + msg.getContent());
    }
    
    private String getMessageEventType(RequestObject requestObj) {
        if (!requestObj.getSipRequest().hasHeader("Event"))
            return null; 
        return ((EventHeader)requestObj.getSipRequest().getHeader("Event")).getEventType().replaceAll("\\s+", "");
    }

    public void processRequest(RequestEvent requestEvent) {
//    	System.out.println("processrequest");
        // SDS using signalling plane：最先判斷，直接回 200 OK，不做任何解析
        if (SDS_EARLY_200 && replySdsDirectly(requestEvent)) {
            return;
        }
        RequestObject requestObj = this.parseRequestObj(requestEvent);
        if (requestObj == null) {
            // request 缺必要 header 等無法解析，前面已印出 stack trace；直接略過避免 NPE
            return;
        }
        String domain = requestObj.getCallIdString();
        domain = domain.substring(domain.indexOf("@") + 1, domain.length());
        SIPServerTransactionImpl sipServerTransaction = null;
//        System.out.println("processrequest");
        SIPDialog sipDialog = null;
        if (requestObj == null) {
            return;
        }
        String requestMethod = requestObj.getMethod();
//        System.out.println("processrequest");
        if (requestMethod.equals("INVITE")) {
            try {
            	sipServerTransaction = getSipServerTransaction(requestEvent);
                this.onInviteRequest(requestObj, sipServerTransaction, sipDialog);
            }
            catch (Throwable e) {
				e.printStackTrace();
			}
        } else if (requestMethod.equals("BYE")) {
            try {
            	sipServerTransaction = getSipServerTransaction(requestEvent);
            	// 一定要回 200：不回的話 server 會一直重送，而且 transaction 會留在 SIP stack 裡佔記憶體
            	onByeRequest(requestObj.getSipRequest(), sipServerTransaction);
            } catch (Throwable e) {
				e.printStackTrace();
			}
        } else if (requestMethod.equals("NOTIFY")) {
            sipServerTransaction = getSipServerTransaction(requestEvent);
//                this.onNotifyRequest(requestObj, sipServerTransaction);
                try {
					onNotifyRequest(requestObj, sipServerTransaction);
				} catch (PeerUnavailableException e) {
					// 
					e.printStackTrace();
				} catch (ParseException e) {
					// 
					e.printStackTrace();
				} catch (IOException e) {
					// 
					e.printStackTrace();
				}
        } else if (requestMethod.equals("MESSAGE")) {
            try {
            	sipServerTransaction = getSipServerTransaction(requestEvent);
    	        onMessageRequest(requestObj, sipServerTransaction);
//                this.onMessageRequest(requestObj, sipServerTransaction);
            }
            catch (ParseException e8) {
                e8.printStackTrace();
            } catch (InvalidArgumentException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (SipException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (URISyntaxException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
        } else if (requestMethod.equals("ACK")) {
//            sipServerTransaction = getSipServerTransaction(requestEvent);
			if (sdsSessions == null || !sdsSessions.onAck(requestObj.getSipRequest().getCallId().getCallId())) {
				onACKRequest(requestObj, sipServerTransaction);
			}
//                this.onMessageRequest(requestObj, sipServerTransaction);
        } else if (!requestMethod.equals("REGISTER") && !requestMethod.equals("ACK")) {
            if (requestMethod.equals("CANCEL")) {
                onCancelRequest(requestObj.getSipRequest(), getSipServerTransaction(requestEvent));
            } else if (requestMethod.equals("INFO")) {
//                this.onInfo(requestObj, sipServerTransaction);
            }
        }
    }
    
    private void onACKRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction) {
        try {
            System.out.println("Client B 收到 ACK，確認對話建立完成。");
            
            // 1. 取得對應的 Dialog
            // 註：如果你的 requestObj 可以取得當前的 RequestEvent，請改用 event.getDialog()
            // 這裡以 JAIN SIP 標準作法示範：
            if (sipServerTransaction != null) {
                Dialog dialog = sipServerTransaction.getDialog();
                if (dialog != null) {
//                    logger.info("當前 Dialog 狀態變更為: " + dialog.getState());
                    // 在正常 NIST SIP 運作下，收到 ACK 後 Dialog 狀態會自動轉為 CONFIRMED
                }
            }
            
            // 2. 如果你有維護自己的通話狀態機 (Call State)，要在這裡把狀態改為 "CONNECTED" (已接通)
            // updateCallState(requestObj.getCallIdString(), "CONNECTED");

        } catch (Exception e) {
//            logger.severe("處理 ACK 請求時發生錯誤: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /** CANCEL 一律先回 200；邀請還沒有最終回應時，再對 INVITE 回 487。 */
    private void onCancelRequest(SIPRequest cancel, SIPServerTransactionImpl transaction) {
        try {
            Response ok = messageFactory.createResponse(Response.OK, (Request) cancel);
            if (transaction != null) {
                transaction.sendResponse(ok);
            } else {
                sipProvider.sendResponse(ok);
            }
        } catch (Exception e) {
            System.err.println("[SIP] reply CANCEL failed: " + e);
        }
        String callId = cancel.getCallId().getCallId();
        if (sdsSessions != null) {
            sdsSessions.onCancel(callId);
        }
        rejectIncomingCall(callId, Response.REQUEST_TERMINATED);
    }

    private void onByeRequest(SIPRequest sipRequest, SIPServerTransactionImpl sipServerTransaction) {
        try {
            // 1. 從 BYE Request 中取得 CallIdHeader
            CallIdHeader callIdHeader = (CallIdHeader) sipRequest.getHeader(CallIdHeader.NAME);
            String callId = callIdHeader.getCallId();
            
//            System.out.println(" [SIP BYE] 收到來自 Server 的 BYE 請求, Call-ID: " + callId);

            // 2. 傳輸中的連線：讓已在路上的資料收完再關（早已結束的找不到是正常的）
            mediaDialogs.remove(callId);   // server 已結束，不用再由我們送 BYE
            sdsByes.remove(callId);
            if (sdsSessions != null) {
                sdsSessions.onBye(callId, sipRequest.getHeader("Reason") != null);
            }
            ClientMsrpSession session = clientSessionMap.get(callId);
            if (session != null) {
                session.onRemoteBye();
            }
            rejectIncomingCall(callId, Response.REQUEST_TERMINATED);
            MediaSipSession mcptt = mediaSipSessionMap.get(callId);   // MCPTT 群組通話
            if (mcptt != null) {
                String groupUri = mcptt.getPeerInfo().getPeerSipUri().getUserAtHostPort();
                boolean isCurrent = groupNameToSessionMap.get(groupUri) == mcptt;
                endSession(mcptt);
                if (isCurrent) {
                    this.session.onMediaSessionEnded(groupUri);
                }
            }

            // 3. 依照 SIP 規範，收到 BYE Request 後必須回覆 200 OK
            Response okResponse = messageFactory.createResponse(Response.OK, (Request) sipRequest);
            if (sipServerTransaction != null) {
                sipServerTransaction.sendResponse(okResponse);
            } else {
                sipProvider.sendResponse(okResponse);
            }
//            System.out.println(" [SIP BYE] 已成功回覆 200 OK 給 Server。");

        } catch (Exception e) {
            System.err.println(" ❌ 處理 BYE Request 時發生異常:");
            e.printStackTrace();
        }
    }


    private void onInviteRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction, SIPDialog sipDialog) throws Exception {
//    	System.out.println("[invite request-1]");
//    	long nowNano = System.currentTimeMillis();
//			System.out.println("[mid]"+nowNano);
//    	System.out.println("[onInviteRequest]");
    	String domain = requestObj.getCallIdString();
	  	domain = domain.substring(domain.indexOf("@") + 1, domain.length());
	  	SIPRequest siprequest = requestObj.getSipRequest();
	  	ContactHeader contact = siprequest.getContactHeader();
//	  	 send100Trying(siprequest, sipServerTransaction);
	  	if (contact != null) {
	  	    String contactValue = contact.toString().toLowerCase();
	  	    if (contactValue.contains("mcptt")) {
	  	    	onInvitemcpttrequest(requestObj, sipServerTransaction, sipDialog, siprequest);
	  	    }
	  	    if (contactValue.contains("mcdata")) {
//	  	    	 if (Math.random() < 0.9) {
	  	           onInvitemcdataRequest(requestObj, sipServerTransaction, sipDialog, siprequest);
//	  	       }
	  	    }
	  	}

  	}
    
    private void send100Trying(
            SIPRequest request,
            SIPServerTransactionImpl serverTransaction) throws Exception {

        Response trying = messageFactory.createResponse(
                Response.TRYING,
                request
        );

        serverTransaction.sendResponse(trying);
    }
//  	sdsmsrp
//    private void onInvitemcdataRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction,
//			SIPDialog sipDialog, SIPRequest siprequest) throws IOException {
//    	Response response = null;
//	  	Response response1 = null;
//	  	try {
//	  		response1 = messageFactory.createResponse(100, (Request)siprequest);
//	  		sipServerTransaction.sendResponse(response1);
//	  		response = messageFactory.createResponse(200, (Request)siprequest);
//	  		FromHeader fromHeader = (FromHeader) siprequest.getHeader(FromHeader.NAME);
//	  		CallIdHeader callIdHeader = (CallIdHeader) response.getHeader(CallIdHeader.NAME);
//	  		Header xServiceHeader = headerFactory.createHeader("X-MC-Service", "mcdata"); // 或 mcptt
//  		    response.addHeader(xServiceHeader);
//	    	 // 取得 Address 物件
//  		    Address address = fromHeader.getAddress();
//	
//	    	 // 從 URI 中取得 user 部分
//  		    SipURI sipURI = (SipURI) address.getURI();
//  		    String fromUser = sipURI.getUser();
//  		    ToHeader toHeader = (ToHeader) response.getHeader(ToHeader.NAME);
//  		    myTag = SipMessageUtils.generateNewTag();
//	  	  	toHeader.setTag(myTag);
//	  	  	response.addHeader(headerFactory.createRequireHeader("timer"));
//	  	  	ExpiresHeader sessionExpiresHeader = headerFactory.createExpiresHeader(1800); // 1800 表示 30 分钟的计时器，可根据需求调整
//	//	       	ExpiresHeader.setRefresher(ExpiresHeader.REFRESHER_UAC);
//	  	  	response.addHeader(sessionExpiresHeader);	
//	  	  	Address contactAddress = addressFactory.createAddress("sip:" + sipUserName + 
//		              "@" + registerContactAddress + ";transport=tcp");
//	  	  	response.addHeader((Header)headerFactory.createContactHeader(contactAddress));
//	
//	  	  	String xmlString = requestObj.getContentString();
//	  	  	try_parser get1 = new try_parser();
//	  	  	String sdp1 = get1.string_try_mcdata_sdp(xmlString);
//	  	  	String groupuri = get1.string_try_mcdata_info_groupuri(xmlString);
//	  	  	String temp = sdp1.substring("msrp://".length());
//	    	 // 分割出 IP 和 port
//	    	 String[] parts = temp.split("[:/]");
//	    	 String ip = parts[0];
//				String port = parts[1];
//	    	 String requesttype = get1.string_try_mcdata_info_requesttype(xmlString);
//	    	 String tmpTargetName = fromUser;
////	    	 if(groupuri != null) {
////	    		 tmpTargetName = groupuri;
////	    	 }
//	    	 System.out.println("[targetname]"+tmpTargetName);
//	    	 session.onInboundInviteReceived(tmpTargetName, port);
//	    	 String sdpData = "v=0\r\n" +
//                "s= -\r\n" +
//                "c=IN IP4 " + RemoteIp + "\r\n" +
//                "t=0 0\r\n" +
//                "a=sendonly\r\n"+
//                "a=accept-types:application/vnd.3gpp.mcdata-signalling application/vnd.3gpp.mcdata-payload\r\n"+
//                "a=setup:actpass\r\n";      // 指定音频编码格式      // 指定音频编码格式
//
//	      	Content sdpContent = createContent(sdpData, "application", "sdp", null);
//
//	      
//	      	List<Content> contents = new ArrayList<>();
//	      	contents.add(sdpContent);
////	      	setMutiPartContents2((Response)response, contents);
//	      	Dialog dialog = sipServerTransaction.getDialog();
////	      	System.out.println("[sendResponse]"+response);
//	      	sipServerTransaction.sendResponse(response);
//	  	} catch (ParseException e) {
//	  		e.printStackTrace();
//	  	} catch (SipException e) {
//	  		e.printStackTrace();
//	  	} catch (InvalidArgumentException e) {
//			e.printStackTrace();
//	  	}
//		
//	}
//    fdmsrp
    /** 收到 INVITE 後等接收名額的上限；超過就回 486，讓發送端知道沒收 */
    private static final long RECV_SLOT_WAIT_MS = Long.getLong("iwf.msrp.recvSlotWaitMs", 20000L);

    /**
     * 收到 SDS / FD media plane 的 INVITE。等名額、連線、回 200 都在背景做，
     * SIP 收訊執行緒不會被卡住；同時接收數受 RECV_SLOTS 限制，排隊數也有上限。
     */
    private void onInvitemcdataRequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction,
			SIPDialog sipDialog, SIPRequest siprequest) throws IOException {
        if (sipServerTransaction == null) {
            return;   // 重送的 INVITE，原本那筆還在處理
        }
        final long recvTime = System.currentTimeMillis();
        final String callId = siprequest.getCallId().getCallId();
        final String messageId = extractMessageId(siprequest);
        final String fromUser = ((SipURI) siprequest.getFrom().getAddress().getURI()).getUser();
        final String logType = mediaTypeOf(siprequest);
        byte[] raw = siprequest.getRawContent();
        String body = raw == null ? "" : new String(raw, StandardCharsets.UTF_8);
        if (TransferLog.SDS_MEDIA.equals(logType) && sdsSessions != null && SdsSdp.isShared(body)) {
            SdsConversation c = SdsConversation.ofReceived(sipUserName, body, fromUser, RemoteIp);
            String signalled = SdsConversation.tag(body, "conversationID");
            if (signalled != null && !signalled.equals(c.id)) {
                System.err.println("[SDS] server INVITE 的 conversationID " + signalled + " 與計算結果 " + c.id + " 不同");
            }
            sdsSessions.onInvite(new ServerInvite(sipServerTransaction, siprequest), callId, c.id, c.group,
                    c.target == null ? fromUser : c.target, body);
            return;
        }
        try {
            MsrpThreadPoolManager.RECV_CONNECT_POOL.execute(() ->
                    acceptMediaInvite(requestObj, sipServerTransaction, siprequest, recvTime, callId, messageId, fromUser, logType));
        } catch (java.util.concurrent.RejectedExecutionException e) {
            rejectMediaInvite(sipServerTransaction, siprequest, Response.SERVICE_UNAVAILABLE);
            logRecvRefused(logType, fromUser, messageId, callId, recvTime, "recv_queue_full");
        }
    }

    private void acceptMediaInvite(RequestObject requestObj, SIPServerTransactionImpl tx, SIPRequest invite,
                                   long recvTime, String callId, String messageId, String fromUser, String logType) {
        boolean got = false;
        try {
            long wait = Math.max(0, recvTime + RECV_SLOT_WAIT_MS - System.currentTimeMillis());
            got = MsrpThreadPoolManager.RECV_SLOTS.tryAcquire(wait, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!got) {
            rejectMediaInvite(tx, invite, Response.BUSY_HERE);
            logRecvRefused(logType, fromUser, messageId, callId, recvTime, "no_recv_slot");
            return;
        }
        ClientMsrpSession msrp = new ClientMsrpSession(false, logType, RemoteIp, sipUserName, fromUser, messageId, callId,
                MsrpThreadPoolManager.RECV_SLOTS, x -> clientSessionMap.remove(callId, x));
        clientSessionMap.put(callId, msrp);
        boolean connected = false;
        try {
            if (TransferLog.SDS_MEDIA.equals(logType)) {
                // 舊 server 的單向 session：一則訊息的本文是純文字，對話由 INVITE 決定
                SdsConversation conversation = SdsConversation.ofReceived(sipUserName, requestObj.getContentString(), fromUser, RemoteIp);
                msrp.setOnMessage(id -> {
                    if (receivedSds.add(id)) {
                        session.onSdsReceived(conversation, id, SENT_BY_IWF.contains(id));
                    }
                });
            }
            msrp.begin();
            String sdp = new try_parser().string_try_mcdata_sdp(requestObj.getContentString());   // msrp://ip:port/...
            msrp.setServerSdp(sdp, requestObj.getContentString().contains("a=setup:passive"));
            msrp.connect();   // 先連線：SDP 的 a=path 要填實際的本地 port
            Response response = createMediaInviteOk(invite, "v=0\r\n" +
                    "o=- " + System.currentTimeMillis() + " 1 IN IP4 " + localIp + "\r\n" +
                    "s=-\r\n" +
                    "c=IN IP4 " + localIp + "\r\n" +
                    "t=0 0\r\n" +
                    "a=recvonly\r\n" +
                    "a=accept-types:application/vnd.3gpp.mcdata-signalling application/vnd.3gpp.mcdata-payload *\r\n" +
                    "a=path:" + msrp.getSelfPath() + "\r\n" +
                    "a=setup:active\r\n");
            connected = true;
            tx.sendResponse(response);
        } catch (Throwable e) {
            System.err.println("[MSRP] accept INVITE failed: " + e);
            msrp.fail("accept_error:" + e.getMessage());   // 已結束的話不會重複寫 log
            if (!connected) {
                rejectMediaInvite(tx, invite, Response.SERVER_INTERNAL_ERROR);
            }
        }
    }

    /** MCData INVITE 的 200 OK；SDP 帶自己的 MSRP path，TCP 由我們主動連到 server（setup:active） */
    private Response createMediaInviteOk(SIPRequest invite, String sdp) throws Exception {
        Response response = messageFactory.createResponse(200, (Request) invite);
        response.addHeader(headerFactory.createHeader("X-MC-Service", "mcdata"));
        ((ToHeader) response.getHeader(ToHeader.NAME)).setTag(SipMessageUtils.generateNewTag());
        response.addHeader(headerFactory.createRequireHeader("timer"));
        response.addHeader(headerFactory.createExpiresHeader(1800));
        Address contactAddress = addressFactory.createAddress("sip:" + sipUserName +
                "@" + registerContactAddress + ";transport=tcp");
        response.addHeader((Header) headerFactory.createContactHeader(contactAddress));
        response.setContent(sdp, headerFactory.createContentTypeHeader("application", "sdp"));
        return response;
    }

    private void rejectMediaInvite(SIPServerTransactionImpl tx, SIPRequest invite, int code) {
        try {
            Response response = messageFactory.createResponse(code, (Request) invite);
            ((ToHeader) response.getHeader(ToHeader.NAME)).setTag(SipMessageUtils.generateNewTag());
            tx.sendResponse(response);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void logRecvRefused(String logType, String fromUser, String messageId, String callId, long recvTime, String why) {
        long now = System.currentTimeMillis();
        TransferLog.write(now, "RECV_END", logType, sipUserName, fromUser, messageId, callId, 0, -1, now - recvTime, "fail", why);
    }

    /** 從 INVITE 判斷是 SDS 還是 FD：先看 P-Preferred-Service / P-Asserted-Service，再看 mcdata-info 的 request-type。 */
    private static String mediaTypeOf(SIPRequest invite) {
        for (String name : new String[] {"P-Preferred-Service", "P-Asserted-Service"}) {
            Header h = invite.getHeader(name);
            if (h != null && h.toString().contains("mcdata.fd")) return TransferLog.FD_MEDIA;
            if (h != null && h.toString().contains("mcdata.sds")) return TransferLog.SDS_MEDIA;
        }
        byte[] raw = invite.getRawContent();
        String body = raw == null ? "" : new String(raw, StandardCharsets.UTF_8);
        if (body.contains("-fd<") || body.contains("fileurl")) return TransferLog.FD_MEDIA;
        if (body.contains("-sds<")) return TransferLog.SDS_MEDIA;
        return "MEDIA";
    }

    /** server 送來的群組通話 INVITE：先回 100，其餘在另一個執行緒處理，期間仍收得到 CANCEL。 */
    private void onInvitemcpttrequest(RequestObject requestObj, SIPServerTransactionImpl sipServerTransaction,
            SIPDialog sipDialog, SIPRequest siprequest) throws Exception {
        String callId = siprequest.getCallId().getCallId();
        if (sipServerTransaction == null || incomingCalls.containsKey(callId)) {
            return;   // 重送
        }
        MediaSipSession existing = mediaSipSessionMap.get(callId);
        if (existing != null && existing.isActive()) {   // 通話中的 re-INVITE（session 更新）：媒體不變
            sipServerTransaction.sendResponse(createMcpttOk(siprequest, existing));
            return;
        }
        if (loggedOut) {
            rejectMediaInvite(sipServerTransaction, siprequest, Response.TEMPORARILY_UNAVAILABLE);
            return;
        }
        sipServerTransaction.sendResponse(messageFactory.createResponse(Response.TRYING, (Request) siprequest));
        ServerInvite in = new ServerInvite(sipServerTransaction, siprequest);
        incomingCalls.put(callId, in);
        String sdp = requestObj.getSdp();
        callExecutor.execute(() -> answerCall(in, callId, sdp));
    }

    private void answerCall(ServerInvite in, String callId, String offer) {
        SipURI from = (SipURI) ((FromHeader) in.request.getHeader(FromHeader.NAME)).getAddress().getURI();
        String group = from.getUser() + "@" + from.getHost();
        MediaSipSession call = null;
        try {
            if (!incomingCalls.containsKey(callId)) {
                return;   // 排隊時已被取消
            }
            MySdpInfo sdp = usableSdp(offer == null ? "" : offer);
            session.changenowgroupname(group);
            String target = "sip:" + group;
            call = new MediaSipSession(callId, SipMessageUtils.generateNewTag(), null, target,
                    SipMessageUtils.createSipUri(from.getUser(), from.getHost(), -1, null), false);
            call.setAnswerSdp(createRequestSDPContent(System.currentTimeMillis(), call).getContent().toString());
            call.getUserActiveMap().put(from.toString(), "in");
            Response ok = createMcpttOk(in.request, call);
            Request bye = createMcpttBye(in.request, ok);

            if (!incomingCalls.remove(callId, in)) {
                endSession(call);   // 準備期間收到 CANCEL / BYE 或已登出，當時已回最終回應
                session.onIncomingCallCancelled(group);
                return;
            }
            // 先登記再回 200：之後的 BYE 與登出才找得到這一通
            mediaSipSessionMap.put(callId, call);
            MediaSipSession replaced = groupNameToSessionMap.put(group, call);
            if (replaced != null) {
                replaceCall(replaced);   // 我們送出的邀請，或同群組的舊通話
            }
            if (bye != null) {
                mcpttByes.put(callId, bye);
            }
            in.transaction.sendResponse(ok);
            startMedia(call, sdp, from.getUser(), ((FromHeader) in.request.getHeader(FromHeader.NAME)).getTag());
            MediaSipSession accepted = call;
            MediaSipSession.TIMERS.schedule(() -> onCallConnected(accepted), CONNECT_WAIT_MS, TimeUnit.MILLISECONDS);
            if (loggedOut) {
                closeSession(call);
            }
        } catch (Exception e) {
            System.err.println("[MCPTT] 無法接聽群組通話 " + group + "：" + e);
            boolean rejected = rejectIncomingCall(callId, Response.NOT_ACCEPTABLE_HERE);
            if (call != null) {
                if (rejected) {
                    endSession(call);
                } else {
                    failCall(call, "cannot answer: " + e);
                }
            }
            session.onIncomingCallCancelled(group);
        }
    }

    private Response createMcpttOk(SIPRequest invite, MediaSipSession call) throws Exception {
        Response response = messageFactory.createResponse(Response.OK, (Request) invite);
        response.addHeader(headerFactory.createHeader("X-MC-Service", "mcptt"));
        ((ToHeader) response.getHeader(ToHeader.NAME)).setTag(call.getMyTag());
        response.addHeader(headerFactory.createRequireHeader("timer"));
        response.addHeader(headerFactory.createExpiresHeader(1800));
        response.addHeader(headerFactory.createContactHeader(
                addressFactory.createAddress("sip:" + sipUserName + "@" + registerContactAddress + ";transport=tcp")));
        response.setContent(call.getAnswerSdp(), headerFactory.createContentTypeHeader("application", "sdp"));
        return response;
    }

    private void setSdpContent(Response response, Content sdpContent)
            throws ParseException {

        ContentTypeHeader sdpType =
            headerFactory.createContentTypeHeader("application", "sdp");

        response.setContent(sdpContent.getContent(), sdpType);
    }

    
	private void setMutiPartContents2(Response response, List<Content> contents) throws ParseException {
	    ContentType contentType = new ContentType("multipart", "mixed");
	    contentType.setParameter("boundary", "boundary1");
	    MultipartMimeContentImpl multipartMimeContent = new MultipartMimeContentImpl((ContentTypeHeader)contentType);
	    for (Content c : contents) {
	      if (c != null)
	        multipartMimeContent.addContent(c); 
	    } 
	    response.setContent(multipartMimeContent, (ContentTypeHeader)contentType);
	  }
    
    @Override
    public void processResponse(ResponseEvent responseEvent) {
        ClientTransaction tid = null;
        tid = responseEvent.getClientTransaction() != null ? responseEvent.getClientTransaction() : null;
        ResponseObject responseObj = ResponseObject.parse(responseEvent.getResponse());
        if (tid == null) {
            resendAck(responseObj, responseEvent.getResponse());   // 重送的回應，原本的 transaction 已結束
            return;
        }
        Request req = tid.getRequest();
        onMediaOrNotifyResponse(req, responseObj.getStatusCode());
  
//        System.out.println("[dsdgs]"+responseObj.getStatusCode());
        String method = req.getMethod();
//        System.out.println("[dsdgs]"+method);
        if (handleAffPublishResponse(method, responseObj.getStatusCode(), responseEvent)) {
            return;
        }
        if (responseObj.getStatusCode() == 200 || responseObj.getStatusCode() == 202) {
//        	System.out.println("[1]"+method);
            try {
//            	String xmlContent = new String(req.getRawContent(), StandardCharsets.UTF_8);
//                McdataMultipartParser parser = null;
//        		try {
//        			parser = new McdataMultipartParser(xmlContent);
//        		} catch (Exception e1) {
//        			// TODO Auto-generated catch block
//        			e1.printStackTrace();
//        		}
//            	String payload = parser.getPayloadData();
//            	String groupUri = "";
//            	String senderid = parser.getSenderid();
//            	String receiver = parser.getreceiver();
//            	String[] parts = payload.split(",");
//            	String result ="";
//            	if (parts.length >= 2) {
//            	    result = parts[1].trim(); // 去除
//            	}
//                FailedMessageInfo info = new FailedMessageInfo(
//                	sipUserName,
//                	sipUserName,
//                	receiver,
//                    "ToMC",
//                    result,
//                    responseObj.getStatusCode(),
//                    responseEvent.getResponse().getReasonPhrase()
//                );
//
//                FailedMessageLogger.getInstance().addFailedMessage(info);
				this.on2xxResponse(responseObj, responseEvent);
//				System.out.println("[2]"+method);
			} catch (UnknownHostException | InternalErrorException | InterruptedException| ParseException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (IOException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
        } else if(method.equalsIgnoreCase("MESSAGE") && responseObj.getStatusCode() >= 300) {
//        	System.out.println("[2]"+method);
        	String xmlContent = new String(req.getRawContent(), StandardCharsets.UTF_8);
            McdataMultipartParser parser = null;
    		try {
    			parser = new McdataMultipartParser(xmlContent);
    		} catch (Exception e1) {
    			// TODO Auto-generated catch block
    			e1.printStackTrace();
    		}
        	if (parser == null) {
        		return;   // 內容無法解析，已印出原因
        	}
        	String payload = parser.getPayloadData();
        	String groupUri = "";
        	String senderid = parser.getSenderid();
        	String receiver = parser.getreceiver();
        	String result = stripDataPrefix(payload);
            FailedMessageInfo info = new FailedMessageInfo(
            	sipUserName,
            	sipUserName,
            	receiver,
                "ToMC",
                result,
                responseObj.getStatusCode(),
                responseEvent.getResponse().getReasonPhrase()
            );

            FailedMessageLogger.getInstance().addFailedMessage(info);
        } else if (responseObj.getStatusCode() == 180) {
//            this.onRingingResponse(responseObj);
        } else if (responseObj.getStatusCode() == 100) {
//            this.onTryingResponse(responseObj);
        } else if (responseObj.getStatusCode() == 404) {
//            this.on404Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 412) {
//            this.on412Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 401 || responseObj.getStatusCode() == 407) {
            this.on401or407Response(responseObj, tid);
        } else if (responseObj.getStatusCode() == 487) {
//            this.on487Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 480) {
//            this.on480Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 403) {
//            this.on403Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 486) {
//            this.on486Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 503) {
//            this.on503Response(responseObj, responseEvent);
        } else if (responseObj.getStatusCode() == 481) {
//            this.on481Response(responseObj, responseEvent);
        
        }
    }

    /** media plane INVITE 失敗時釋放該次傳送；FD HTTP 通知收到最終回應時寫 log。2xx INVITE 由 onInviteOK 處理。 */
    private void onMediaOrNotifyResponse(Request req, int code) {
        if (code < 200) {
            return;
        }
        String callId = ((CallIdHeader) req.getHeader(CallIdHeader.NAME)).getCallId();
        if (Request.INVITE.equals(req.getMethod())) {
            ClientMsrpSession msrp = code >= 300 ? clientSessionMap.get(callId) : null;
            if (msrp != null) {
                msrp.fail("invite_rejected_" + code);
            }
            if (code >= 300 && code != 401 && code != 407) {
                replacedInvites.remove(callId);
                MediaSipSession call = mediaSipSessionMap.get(callId);
                if (call != null) {
                    failCall(call, "SIP " + code);
                }
                sdsInvites.remove(callId);
                if (sdsSessions != null) {
                    sdsSessions.onInviteFailed(callId, code);
                }
            }
        } else if (Request.MESSAGE.equals(req.getMethod())) {
            logMessageEnd(callId, code < 300, "sip_" + code);
        }
    }

    private void logMessageEnd(String callId, boolean ok, String detail) {
        Object[] p = pendingMessages.remove(callId);
        if (p != null) {
            long now = System.currentTimeMillis();
            boolean sds = TransferLog.SDS_SIG.equals(p[0]);
            long n = (Integer) p[4];
            TransferLog.write(now, sds ? "SEND_END" : "NOTIFY_END", (String) p[0], sipUserName, (String) p[1], (String) p[2],
                    callId, sds && !ok ? 0 : n, sds ? n : -1, now - (Long) p[3], ok ? "ok" : "fail", detail);
        }
    }

    /**
     * aff / de-aff PUBLISH 的最終回應：2xx 只清掉 pending（結果等 NOTIFY）；
     * 失敗（非 401/407）時通知 UI。回傳 true 代表已處理完，不需再往下走。
     */
    private boolean handleAffPublishResponse(String method, int code, ResponseEvent responseEvent) {
        if (!"PUBLISH".equalsIgnoreCase(method) || code < 200 || code == 401 || code == 407) {
            return false;   // 401/407 交給原本的認證流程，認證後同一 Call-ID 會再送
        }
        String callId = ((CallIdHeader) responseEvent.getResponse().getHeader(CallIdHeader.NAME)).getCallId();
        String info = pendingAffPublish.remove(callId);
        if (info == null) {
            return false;   // presence PUBLISH，走原本流程
        }
        if (code < 300) {
            return true;    // 已送達，結果由 NOTIFY 回報
        }
        notifyAffPublishFailed(info, code + " " + responseEvent.getResponse().getReasonPhrase());
        return true;
    }

    private void notifyAffPublishFailed(String info, String reason) {
        int idx = info.indexOf(':');
        String label = info.substring(0, idx);
        String groupId = info.substring(idx + 1);
        session.onAffResult("Affiliation".equals(label), groupId, "",
                label + " PUBLISH failed [" + groupId + "]: " + reason, true);
    }

    @Override
    public void processTimeout(TimeoutEvent timeout) {
        if (timeout.isServerTransaction()) {
            return;
        }
        Request request = timeout.getClientTransaction().getRequest();
        String requestMethod = request.getMethod();
        String timeoutCallId = ((CallIdHeader) request.getHeader(CallIdHeader.NAME)).getCallId();
        ClientMsrpSession timeoutMsrp = "INVITE".equals(requestMethod) ? clientSessionMap.get(timeoutCallId) : null;
        if (timeoutMsrp != null) {
            timeoutMsrp.fail("invite_timeout");
        }
        if ("INVITE".equals(requestMethod)) {
            sdsInvites.remove(timeoutCallId);
            replacedInvites.remove(timeoutCallId);
            MediaSipSession call = mediaSipSessionMap.get(timeoutCallId);
            if (call != null) {
                failCall(call, "SIP timeout");
            }
            if (sdsSessions != null) {
                sdsSessions.onInviteFailed(timeoutCallId, 408);
            }
        }
        logMessageEnd(timeoutCallId, false, "sip_timeout");
        if ("PUBLISH".equals(requestMethod)) {
            String info = pendingAffPublish.remove(((CallIdHeader) request.getHeader(CallIdHeader.NAME)).getCallId());
            if (info != null) {
                notifyAffPublishFailed(info, "timeout");
                return;
            }
        }
        if (requestMethod.equals("INVITE")) {
            String[] CallID2 = request.getHeader("Call-ID").toString().split("Call-ID:");
            String callID = CallID2[1].replaceAll("\\s+", "");
//            MediaSipSession mediaSipSession = mediaSipSessionMap.get(callID);
//            MediaSipSession EMRmediaSipSession = mediaSipSessionMap.get(callID);
//            if (mediaSipSession != null) {
//                this.endSession(mediaSipSession);
//            }
//            if (EMRmediaSipSession != null) {
//                this.endEMRSession(EMRmediaSipSession);
//            }
        }else if(requestMethod.equals("MESSAGE")) {
        	System.out.println("timeo");
//        	String xmlContent = new String(request.getRawContent(), StandardCharsets.UTF_8);
//            McdataMultipartParser parser = null;
//    		try {
//    			parser = new McdataMultipartParser(xmlContent);
//    		} catch (Exception e1) {
//    			// TODO Auto-generated catch block
//    			e1.printStackTrace();
//    		}
//        	String payload = parser.getPayloadData();
//        	String groupUri = "";
//        	String senderid = parser.getSenderid();
//        	String receiver = parser.getreceiver();
//        	String[] parts = payload.split(",");
//        	String result ="";
//        	if (parts.length >= 2) {
//        	    result = parts[1].trim(); // 去除
//        	}
//            FailedMessageInfo info = new FailedMessageInfo(
//            	sipUserName,
//            	sipUserName,
//            	receiver,
//                "ToMC",
//                result,
//                -1,
//                "processtimeout"
//            );
//
//            FailedMessageLogger.getInstance().addFailedMessage(info);
        } else if (!(requestMethod.equals("REGISTER") || requestMethod.equals("BYE") || requestMethod.equals("REFER"))) {
            requestMethod.equals("PUBLISH");
        }
//        JOptionPane.showMessageDialog(null, "Timeout: SIP " + requestMethod + " request", "Error: <" + sipUserName + "> ", 0);
    }

	@Override
	public void processIOException(IOExceptionEvent exceptionEvent) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void processTransactionTerminated(TransactionTerminatedEvent transactionTerminatedEvent) {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void processDialogTerminated(DialogTerminatedEvent dialogTerminatedEvent) {
		// TODO Auto-generated method stub
		
	}
	
	public double calculateSuccessRate(long windowMs) {

	    long now = System.currentTimeMillis();

	    long total = 0;
	    long success = 0;

	    long GRACE_PERIOD = 3000; // 3 seconds

	    for (SipTransactionss tx : txMap.values()) {

	        long age = now - tx.getSendTimestamp();

	        // 1. 必須在 window 內
	        if (age <= windowMs) {

	            // 2. 排除太新的 transaction（grace period）
	            if (age < GRACE_PERIOD) {
	                continue;
	            }

	            total++;

	            if (tx.isResponded() &&
	                tx.getResponseCode() >= 200 &&
	                tx.getResponseCode() < 300) {
	                success++;
	            }
	        }
	    }

	    if (total == 0) return 1.0;

	    return (double) success / total;
	}
	
	public void cleanup(long windowMs) {
	    long now = System.currentTimeMillis();

	    txMap.entrySet().removeIf(entry ->
	        now - entry.getValue().getSendTimestamp() > windowMs * 2
	    );
	}
	
	private void on2xxResponse(ResponseObject responseObj, ResponseEvent responseEvent) throws InternalErrorException, ParseException, IOException, InterruptedException {
        String cSeqMethod = responseObj.getCSeq().getMethod();
//        System.out.println("[1]"+cSeqMethod);
//        System.out.println("[1]"+cSeqMethod.equals("MESSAGE"));
        if (cSeqMethod.equals("REGISTER")) {
//        	System.out.println("[1]");
            this.onRegisterOK(responseObj);
        } 
        else if (cSeqMethod.equals("INVITE")) {
//        	System.out.println("[2]");
            this.onInviteOK(responseObj, responseEvent);
        }else if(cSeqMethod.equals("MESSAGE")) {
//        	System.out.println("[5]");
//        	System.out.println("receive sds message 200 ok");
        	session.logFDEnd2("ok", ((CallIdHeader) responseEvent.getResponse().getHeader(CallIdHeader.NAME)).getCallId());
//        	Response response = responseEvent.getResponse();
//        	String callId = ((CallIdHeader) response.getHeader("Call-ID")).getCallId();
//        	long cseq = parseCseq(response.getHeader("CSeq"));
//        	int code = response.getStatusCode();
//        	String key = callId + ":" + cseq;
//
//        	SipTransactionss tx = txMap.get(key);
//        	if (tx != null) {
//        	    tx.setResponded(true);
//        	    tx.setResponseCode(code);
//        	}
        } else if (!cSeqMethod.equals("SUBSCRIBE")) {
//        	System.out.println("[3]");
            if (cSeqMethod.equals("PUBLISH")) {
//            	System.out.println("[4]");
                this.onPublishOK(responseObj);
//            } else if (!cSeqMethod.equals("CANCEL") && !cSeqMethod.equals("MESSAGE")) {
//                if (cSeqMethod.equals("BYE")) {
//                    this.onByeok(responseObj);
//                } else if (!cSeqMethod.equals("INFO")) {
//                    cSeqMethod.equals("REFER");
//                }
            }
        }
    }
	
	/** presence PUBLISH 200 OK：記下 ETag 供下次續約使用。登出流程由 logout() 自己送 REGISTER(0)。 */
	private void onPublishOK(ResponseObject responseObj) {
	    String callid = responseObj.getSipResponse().getCallId().getCallId();
	    if (!callid.equals(publishCallId) || regState.get() != RegState.REGISTERED) {
	        return;
	    }
	    String et = responseObj.getSIPETagString();
	    if (et != null && !et.isEmpty()) {
	        presenceETag = et;
	    }
	}
	
	private long parseCseq(Header cseqHeader) {
	    CSeqHeader header = (CSeqHeader) cseqHeader;
	    return header.getSeqNumber();
	}
	
	private void on401or407Response(ResponseObject responseObj, ClientTransaction tid) {
//		System.out.println("[401]");
        ViaHeader viaHeader = responseObj.getSipResponse().getTopmostViaHeader();
        String viaReceivedRPort = String.valueOf(viaHeader.getReceived()) + ":" + viaHeader.getRPort();
        // server 沒有回 received / rport 時沿用原本的位址，不可把 "null:-1" 當成自己的位址
        if (viaHeader.getReceived() == null || viaHeader.getRPort() <= 0 || registerContactAddress.equals(viaReceivedRPort)) {
//        	System.out.println("[402]");
            ++this.ErrorAccount;
            	if (this.ErrorAccount >= 3) {
	                // 認證連續失敗：停止續約並通知 UI（原本只停 sender，UI 不知道）
	                failLogin("Authentication failed (" + responseObj.getStatusCode() + ")");
	//                IWFUI.sipRegisterSender.stopSend();
	//                JOptionPane.showMessageDialog(null, "MCPTT user name is not correct. Please check the config.txt.", "Error: " + sipUserName, 0);
	            } else {
//	            	System.out.println("[404]"+this.ErrorAccount);
	//            	System.out.println("456");
	                this.doAuthentication(responseObj, tid);
	            }
//        	}
        } else {
//        	System.out.println("[405]");
            registerContactAddress = viaReceivedRPort;
            localIp = registerContactAddress.split(":")[0];
            localPort = Integer.parseInt(registerContactAddress.split(":")[1]);
            this.sendRegister(regState.get() == RegState.UNREGISTERING ? 0 : this.registerExpires);
        }
    }
	
	private void doAuthentication(ResponseObject responseObj, ClientTransaction tid) {
        AuthenticationHelper authenticationHelper = ((SipStackExt)sipStack).getAuthenticationHelper(accountManager, headerFactory);
        try {
            if (tid != null) {
                ClientTransaction inviteTid = authenticationHelper.handleChallenge(responseObj.getSipResponse(), tid, sipProvider, 0, true);
//                inviteTid.getRequest();
                Request authRequest = inviteTid.getRequest();

                // ✅ 印出要送出的 Request 詳細內容（包含 Authorization header）
//                System.out.println("======= AUTHENTICATED REGISTER REQUEST =======");
//                System.out.println(authRequest.toString());
//                System.out.println("==============================================");
                inviteTid.sendRequest();
            }
        }
        catch (SipException e2) {
            e2.printStackTrace();
        }
    }
	
	private SIPServerTransactionImpl getSipServerTransaction(RequestEvent requestEvent) {
        SIPServerTransactionImpl sipServerTransaction = (SIPServerTransactionImpl)requestEvent.getServerTransaction();
        if (sipServerTransaction == null) {
            try {
                sipServerTransaction = (SIPServerTransactionImpl)sipProvider.getNewServerTransaction(requestEvent.getRequest());
            }
            catch (TransactionAlreadyExistsException e2) {
                e2.printStackTrace();
            }
            catch (TransactionUnavailableException e3) {
                e3.printStackTrace();
            }
        }
        return sipServerTransaction;
    }

	
	 private RequestObject parseRequestObj(RequestEvent requestEvent) {
        RequestObject requestObj = null;
        try {
            requestObj = RequestObject.parse(requestEvent.getRequest());
        }
        catch (PeerUnavailableException e2) {
            e2.printStackTrace();
        }
        catch (ParseException e3) {
            e3.printStackTrace();
        }
        return requestObj;
    }
	 
	 private void addRequireHeader(Request request, String OptionTag2) throws ParseException {
	        Require require = new Require();
	        require.setOptionTag(OptionTag2);
	        request.setHeader(require);
	 }

	 private void addUserAgentHeader(Request request, List<String> userAgentList) throws ParseException {
	        UserAgent userAgent = new UserAgent();
	        userAgent.setProduct(userAgentList);
	        request.setHeader(userAgent);
	 }
	 /** 主動結束：釋放本機資源，再依通話狀態送 BYE 或 CANCEL。 */
	 public void closeSession(MediaSipSession mediaSipSession) {
	        if (mediaSipSession == null) {
	            return;
	        }
	        String callId = mediaSipSession.getCallId();
	        Request bye = mcpttByes.remove(callId);   // server 發起的通話
	        this.endSession(mediaSipSession);
	        if (bye != null) {
	            try {
	                sipProvider.getNewClientTransaction(bye).sendRequest();
	            }
	            catch (SipException e) {
	                System.err.println("[MCPTT] 送 BYE 失敗：" + e);
	            }
	        } else if (mediaDialogs.containsKey(callId)) {
	            sendMediaBye(callId);
	        } else if (mediaSipSession.getInviteTransacation() instanceof ClientTransaction) {
	            cancelInvite((ClientTransaction) mediaSipSession.getInviteTransacation());   // 之後才到的 200 會回 ACK + BYE
	        }
	    }
	 
	/** 相容舊程式：true 代表已登入。 */
 	public boolean getisRegister() {
        return isRegistered();
    }
 	
 	private String getTarget(String target) {
        return target.split("sip:")[1];
    }
 	

	/** 只有取得發言權時才送語音。 */
	public void groupcallvoice(String groupname, String voiceData) throws Exception {
		MediaSipSession call = groupNameToSessionMap.get(groupname);
		if (call == null || call.getFloor() == null || !call.getFloor().isGranted()) {
			return;
		}
		sendHexG711Packet(call.getMediaSessionState().getrtpSocket(), call.getPeerInfo().getPeerIp(),
				call.getPeerInfo().getPeerRtpPort(), base64PCMToG711HexString(voiceData));
	}
	
	public static String base64PCMToG711HexString(String base64Input) {
//	    System.out.println("[轉換前 Base64] " + base64Input);

	    byte[] pcmBytes = java.util.Base64.getDecoder().decode(base64Input);
	    byte[] g711Bytes = pcm16ToG711(pcmBytes);

	    StringBuilder hexBuilder = new StringBuilder();
	    for (byte b : g711Bytes) {
	        hexBuilder.append(String.format("%02X ", b));
	    }

	    String hexResult = hexBuilder.toString().trim();
//	    System.out.println("[轉換後 HEX] " + hexResult);
	    return hexResult;
	}

	public static byte linearToMuLawSample(short sample) {
	    final int BIAS = 0x84;
	    final int CLIP = 32635;

	    int sign = (sample >> 8) & 0x80;
	    if (sign != 0) sample = (short) -sample;
	    if (sample > CLIP) sample = CLIP;
	    sample += BIAS;

	    int exponent = 7;
	    for (int expMask = 0x4000; (sample & expMask) == 0 && exponent > 0; exponent--, expMask >>= 1);

	    int mantissa = (sample >> (exponent + 3)) & 0x0F;
	    int muLawByte = ~(sign | (exponent << 4) | mantissa);
	    return (byte) muLawByte;
	}

	public static byte[] pcm16ToG711(byte[] pcmData) {
	    ByteArrayOutputStream g711 = new ByteArrayOutputStream();
	    for (int i = 0; i < pcmData.length - 1; i += 2) {
	        short pcmSample = (short) ((pcmData[i + 1] << 8) | (pcmData[i] & 0xFF));
	        g711.write(linearToMuLawSample(pcmSample));
	    }
	    return g711.toByteArray();
	}
	
	public static String g711ToBase64PCM(byte[] g711Bytes) {
	    byte[] pcmBytes = g711ToPCM16(g711Bytes);
	    return Base64.getEncoder().encodeToString(pcmBytes);
	}


	
	public static byte[] g711ToPCM16(byte[] g711Data) {
	    ByteArrayOutputStream pcmOut = new ByteArrayOutputStream();
	    for (byte b : g711Data) {
	        short pcmSample = muLawToLinearSample(b);
	        pcmOut.write(pcmSample & 0xFF);         // little-endian 低位元在前
	        pcmOut.write((pcmSample >> 8) & 0xFF);  // 高位元
	    }
	    return pcmOut.toByteArray();
	}

	public static short muLawToLinearSample(byte muLawByte) {
	    final int BIAS = 0x84;
	    muLawByte = (byte) ~muLawByte;

	    int sign = (muLawByte & 0x80);
	    int exponent = (muLawByte & 0x70) >> 4;
	    int mantissa = muLawByte & 0x0F;
	    int sample = ((mantissa << 3) + 0x84) << (exponent);

	    return (short) (sign != 0 ? -sample : sample);
	}

	
	 public List<String> getAllGroupDisplayName(String serverIP) throws Throwable {
		 getGroupList gl = new getGroupList();
		 gl.getGroupList(serverIP);
		 // 查詢失敗或回空時保留上一份字典，畫面上既有的群組才仍查得到 URI
		 if (this.grouplist == null || !gl.getGroupdictionary().isEmpty()) {
			 this.grouplist = gl;
		 }
		 return gl.getAllGroupdisplayname();
    }	
	 
	 /** server 目前認定 username 已 affiliation 的群組 ID；查詢失敗丟 IOException，空清單只代表真的沒加入。 */
	 public List<String> getAffiliatedGroup(String username, String serverip) throws IOException {
		 return parseAffGroupIds(fetchClientAffGroup("http://" + serverip + ":8080/restcomm/", username + "@" + serverip));
    }

	 /** username 名下有群組文件的群組 ID（XCAP directory.xml）。不是 affiliation 狀態。 */
	 public List<String> getDirectoryGroupIds(String username, String serverip) throws Throwable {
		 getDirectorytInfo directinfo = new getDirectorytInfo();
		 directinfo.getDirectorytInfo(username, serverip);
		 return directinfo.AffiliatedGroup();
    }

	public void sendFDHTTP(File targetFile, String serverfileurl, String receiver, String groupname, String type) throws ParseException, InvalidArgumentException, SipException, IOException {

		String messageId = java.util.UUID.randomUUID().toString();
		boolean isGroup = "group".equals(type);
		FdHttpTransfer.Result r = uploadWithLog(FdHttpTransfer.Source.ofFile(targetFile), targetFile.getName(), groupname,
				isGroup ? groupname : receiver, isGroup, false, messageId);
		targetFile.delete();   // 原本行為：送出的是測試產生的暫存檔
		if (r.ok()) {
			// API：SIP MESSAGE 的 FD URL = http://<server>:8899 + 回應的 url（server 產生的唯一檔名）
			sendFDHttpNotify(fdBaseUrl() + r.serverUrl, receiver, groupname, type, messageId);
		} else {
			System.err.println("[FD_HTTP] upload failed: code=" + r.code + " " + r.error);
		}
	}

	// ===================== FD HTTP 壓測 =====================
	/** FD HTTP server，-Diwf.fd.http.base 可改，預設 http://<server>:8899 */
	private String fdBaseUrl() {
		return System.getProperty("iwf.fd.http.base", "http://" + RemoteIp + ":8899");
	}

	private String fdUploadUrl() {
		return fdBaseUrl() + "/upload";
	}

	/**
	 * 壓測用：上傳（串流，不刪來源、不產生暫存檔），成功後可選擇送 SIP MESSAGE 通知。
	 * 通知裡的 FD URL 用 server 回應的 url（http://<server>:8899/download?file=<server 產生的 name>）。
	 * 由 UI 的壓測排程器在背景執行緒呼叫；不丟例外，結果用回傳值表示。
	 *
	 * @param uploadName 上傳時帶的原始檔名（filename）；server 會另外產生唯一的 name
	 * @param notify     true：上傳成功後送 FD SIP MESSAGE（完整 FD 流程）；false：只測 HTTP server
	 */
	public FdHttpTransfer.Result sendFDHTTPStress(FdHttpTransfer.Source src, String uploadName, String serverfileurl,
			String receiver, String groupname, String type, boolean notify, boolean keepAlive) {
		boolean isGroup = "group".equals(type);
		String messageId = java.util.UUID.randomUUID().toString();
		FdHttpTransfer.Result r = uploadWithLog(src, uploadName, groupname, isGroup ? groupname : receiver, isGroup, keepAlive, messageId);
		if (r.ok() && notify) {
			try {
				sendFDHttpNotify(fdBaseUrl() + r.serverUrl, receiver, groupname, type, messageId);
			} catch (Exception e) {
				// 上傳已成功，通知失敗另外計（由呼叫端統計 notifyFail）
				return new FdHttpTransfer.Result(-2, r.elapsedMs, r.bytes,
						"notify:" + e.getClass().getSimpleName() + ":" + e.getMessage(), r.serverName, r.serverUrl);
			}
		}
		return r;
	}

	/** 上傳完成後送 FD 的 SIP MESSAGE（內容與原本 sendFDHTTP 相同） */
	private void sendFDHttpNotify(String fileUrl, String receiver, String groupname, String type, String messageId) throws ParseException, InvalidArgumentException, SipException {
		boolean isGroup = "group".equals(type);
		URI requestURI;
		ToHeader toHeader;
		if (isGroup) {
			requestURI = addressFactory.createAddress("sip:" + groupname+ "@" + RemoteIp).getURI();
			toHeader = headerFactory.createToHeader(addressFactory.createAddress("sip:" + groupname+ "@" + RemoteIp), null);
		} else {
			requestURI = addressFactory.createAddress("sip:" + receiver + "@" + RemoteIp).getURI();
			toHeader = headerFactory.createToHeader(addressFactory.createAddress("sip:" + receiver + "@" + RemoteIp), null);
		}
		CallIdHeader callIdheader = sipProvider.getNewCallId();
		CSeqHeader cSeqHeader = headerFactory.createCSeqHeader(messageCSeqCounter.incrementAndGet(), "MESSAGE");
		Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
		String tag = Utils.getInstance().generateTag();
		FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, tag);
		List<Content> contents = new ArrayList<>();

		ArrayList<ViaHeader> viaList = createMessageViaHeader();
		MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
		Request request = messageFactory.createRequest(requestURI, "MESSAGE", callIdheader, cSeqHeader,
				fromHeader, toHeader, viaList, maxForwardsHeader);

		Address localAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + localIp + ":" + localPort + ";transport=tcp");
		ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
		request.setHeader((Header)contactHeader);
		SIPRequest sipRequest = (SIPRequest)request;

		//6.2.4.1
		Header acceptContactHeader = headerFactory.createHeader("Accept-Contact", "*;g.3gpp.mcdata.fd;require;explicit");
		Header acceptContactHeader2 = headerFactory.createHeader("Accept-Contact", "*;g.3gpp.icsi-ref=\"urn:urn-7:3gpp-service.ims.icsi.mcdata.fd\";require;explicit");
		request.addHeader(acceptContactHeader);
		request.addHeader(acceptContactHeader2);
		sipRequest.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcdata.fd"));

		if (!isGroup) {
			contents.add(MessageDataresourcecontent("sip:" + receiver + "@" + RemoteIp));
		}
		Content mcdatainfoContent = MessageMcdatainfocContent(groupname+ "@" + RemoteIp, isGroup, "fd" , "");
		String conversationid = conversation(isGroup, isGroup ? groupname : receiver).id;
		Content signallingContent = MessageDatasignallingcontent_fd(conversationid, fileUrl, true, true, messageId);
		contents.add(mcdatainfoContent);
		contents.add(signallingContent);
		setMutiPartContents((Request)sipRequest, contents);
		String notifyCallId = callIdheader.getCallId();
		pendingMessages.put(notifyCallId, new Object[] {TransferLog.FD_SIG, isGroup ? groupname : receiver, messageId, System.currentTimeMillis(), 0});
		try {
			SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction((Request)sipRequest);
			transaction.sendRequest();
		} catch (SipException | RuntimeException e) {
			logMessageEnd(notifyCallId, false, "send_error:" + e.getMessage());
			throw e;
		}
	}

	/** FD HTTP 上傳並寫 SEND_BEGIN / SEND_END；detail 是 server 檔名（成功）或錯誤原因 */
	private FdHttpTransfer.Result uploadWithLog(FdHttpTransfer.Source src, String uploadName, String groupname,
			String peer, boolean isGroup, boolean keepAlive, String messageId) {
		long begin = System.currentTimeMillis();
		TransferLog.write(begin, "SEND_BEGIN", TransferLog.FD_SIG, sipUserName, peer, messageId, "", 0, src.length(), 0, "ok", uploadName);
		FdHttpTransfer.Result r = FdHttpTransfer.upload(fdUploadUrl(), RemoteIp, src, uploadName,
				isGroup, sipUserName + "@" + RemoteIp, groupname + "@" + RemoteIp, keepAlive);
		TransferLog.write(begin + r.elapsedMs, "SEND_END", TransferLog.FD_SIG, sipUserName, peer, messageId, "", r.bytes, src.length(),
				r.elapsedMs, r.ok() ? "ok" : "fail", r.ok() ? r.serverName : "http_" + r.code + ":" + r.error);
		return r;
	}
	
	 private Content MessageDatasignallingcontent_fd(String conversationid, String fileurl, Boolean type, Boolean type2, String messageId) {
		    try_mcdatasignalling_factory mcdatasignalling = new try_mcdatasignalling_factory();
		    String mcpdatasignallingxml = mcdatasignalling.string_try_mcdatasignalling_factory_fd("Normal", String.valueOf(sipUserName) + "@" + RemoteIp, conversationid, fileurl, type, type2, messageId);
		    try {
		        return createContent(mcpdatasignallingxml, "application", "vnd.3gpp.mcdata-signalling", null);
		    } catch (ParseException e) {
		        e.printStackTrace();
		        return null;//application/vnd.3gpp.mcdata-payload
		    } 
		}
	 
	 /**
	  * 上傳（multipart/form-data，全程串流，不會把檔案讀進記憶體）。
	  * 回傳 HTTP status 字串（-3 = 回 200 但回應內容不對）；連線失敗丟 IOException。收到 response 後刪除 file（原本行為）。
	  */
	 public static String uploadFile(String urlStr, File file, String host,
		        boolean isGroup, String mcdataId, String groupId) throws IOException {
		    FdHttpTransfer.Result r = FdHttpTransfer.upload(urlStr, host, FdHttpTransfer.Source.ofFile(file),
		            file.getName(), isGroup, mcdataId, groupId, false);
		    if (r.code == -1) {
		        throw new IOException(r.error);
		    }
		    file.delete();
		    return r.code + "";
		}

	  // 下載文件 (GET)：串流讀取後丟棄（-Diwf.fd.dl.saveDir=目錄 時串流寫檔），不會整個放進記憶體
	  public static String downloadFile(String urlStr, String savePath) throws IOException {
	      FdHttpTransfer.Result r = FdHttpTransfer.download(urlStr, new File(savePath).getName());
	      if (r.code < 0) {
	          throw new IOException(r.error);
	      }
	      if (r.code == 404) {
	          return "File not found on server.";
	      }
	      return r.code + "";
	  }

	/** 原介面：送出 targetFile 大小的內容後刪除 targetFile（測試暫存檔） */
	public void sendFDmediaplane(File targetFile, String serverfileurl, String receiver, String groupname, String type) {
		long size = targetFile.length();
		String name = targetFile.getName();
		targetFile.delete();
		try {
			startFDmediaplane(name, size, serverfileurl, receiver, groupname, type);
		} catch (Exception e) {
			System.err.println("[FD_MEDIA] " + e.getMessage());   // 已寫入 transfer log
		}
	}

	/** 壓測用：送出一筆並等結果（送完、失敗或逾時）。不碰硬碟，不丟例外。 */
	public FdHttpTransfer.Result sendFDmediaStress(String fileName, long size, String receiver, String groupname, String type) {
		long t0 = System.currentTimeMillis();
		try {
			return startFDmediaplane(fileName, size, "", receiver, groupname, type).awaitResult();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new FdHttpTransfer.Result(-1, System.currentTimeMillis() - t0, 0, "interrupted");
		} catch (Exception e) {
			return new FdHttpTransfer.Result(-1, System.currentTimeMillis() - t0, 0, e.toString());
		}
	}

	/** 取得名額 → 送 INVITE；收到 200 OK 後由 onInviteOK 連線並送出 size bytes。 */
	private ClientMsrpSession startFDmediaplane(String fileName, long size, String serverfileurl, String receiver, String groupname, String type) throws Exception {
		ClientMsrpSession msrp = null;
		try {
  			if (receiver.contains("@")) {
  			    receiver = receiver.substring(0, receiver.indexOf("@"));
  			}
  			URI requestURI;
  			ToHeader toHeader;

  			if ("group".equals(type)) {
  			    requestURI = addressFactory.createAddress("sip:" + groupname+ "@" + RemoteIp).getURI(); // 群組通常不帶 IP
  			    toHeader = headerFactory.createToHeader(addressFactory.createAddress("sip:" + groupname+ "@" + RemoteIp), null);
  			} else {
  			    requestURI = addressFactory.createAddress("sip:" + receiver + "@" + RemoteIp).getURI();
  			    toHeader = headerFactory.createToHeader(addressFactory.createAddress("sip:" + receiver + "@" + RemoteIp), null);
  			}
    		String sipServer = RemoteIp;
    		CallIdHeader callIdHeader = sipProvider.getNewCallId();
    		inviteCSeq++;
    		CSeqHeader cSeqHeader = headerFactory.createCSeqHeader(inviteCSeq, "INVITE");
    		Address fromAddress = addressFactory.createAddress("sip:" + sipUserName + "@" + RemoteIp);
    		String fromTag = SipMessageUtils.generateNewTag();   // 不改共用的 myTag，多執行緒同時送時才不會互相覆蓋
    		FromHeader fromHeader = headerFactory.createFromHeader(fromAddress, fromTag);
    		if ((sipServer.split(":")).length == 2) {
    			sipServer = sipServer.split(":")[0];
  			}
    		String messageId = java.util.UUID.randomUUID().toString();
    		msrp = openSendSession(TransferLog.FD_MEDIA, "group".equals(type) ? groupname : receiver, messageId, callIdHeader.getCallId(), SEND_SLOT_WAIT_MS);
    		msrp.setPendingFileSize(size);
    		msrp.begin();
    		
    		//			ToHeader toHeader = headerFactory.createToHeader(addressFactory.createAddress("sip:"+receiver+"@" + RemoteIp), null);
//			URI publishURI = addressFactory.createAddress("sip:" + receiver + "@" + RemoteIp).getURI();
    		
    		ArrayList<ViaHeader> viaList = createInviteViaHeader();
    		MaxForwardsHeader maxForwardsHeader = headerFactory.createMaxForwardsHeader(70);
    		Request request = messageFactory.createRequest(requestURI, "INVITE", callIdHeader, cSeqHeader, 
			fromHeader, toHeader, viaList, maxForwardsHeader);
    		Address localAddress = createContactAddress();
        	ContactHeader contactHeader = headerFactory.createContactHeader(localAddress);
        	contactHeader.setParameter("g.3gpp.mcdata.fd", null);  // 添加 g.3gpp.mcdata.sds 标签
//        	contactHeader.setParameter("g.3gpp.icsi-ref", "urn:urn-7:3gpp-service.ims.icsi.mcdata.sds"); 
        	contactHeader.setParameter("g.3gpp.icsi-ref", null); 
        	contactHeader.setParameter("isfocus", null);
        	request.setHeader((Header)contactHeader);
        	ExpiresHeader eh = headerFactory.createExpiresHeader(70);
        	request.addHeader((Header)eh);
        	SIPRequest sipRequest = (SIPRequest)request;
    
        	AllowHeader allow1 = headerFactory.createAllowHeader(Request.INVITE);
			sipRequest.addHeader(allow1);
			AllowHeader allow2 = headerFactory.createAllowHeader(Request.ACK);
			sipRequest.addHeader(allow2);
			AllowHeader allow3 = headerFactory.createAllowHeader(Request.CANCEL);
			sipRequest.addHeader(allow3);
			AllowHeader allow4 = headerFactory.createAllowHeader(Request.OPTIONS);
			sipRequest.addHeader(allow4);
			AllowHeader allow5 = headerFactory.createAllowHeader(Request.REFER);
			sipRequest.addHeader(allow5);
			AllowHeader allow6 = headerFactory.createAllowHeader(Request.MESSAGE);
			sipRequest.addHeader(allow6);
			AllowHeader allow7 = headerFactory.createAllowHeader(Request.SUBSCRIBE);
			sipRequest.addHeader(allow7);
			AllowHeader allow8 = headerFactory.createAllowHeader(Request.INFO);
			sipRequest.addHeader(allow8);
			AllowHeader allow9 = headerFactory.createAllowHeader(Request.BYE);
			sipRequest.addHeader(allow9);
	    
			String acceptContactValue = "*;g.3gpp.mcdata.sds;require;explicit";
			Header acceptContactHeader = headerFactory.createHeader("Accept-Contact", acceptContactValue);
			String acceptContactValue2 = "*;g.3gpp.icsi-ref=\"urn:urn-7:3gpp-service.ims.icsi.mcdata.fd\";require;explicit"; // 替换为实际需要的值
			Header acceptContactHeader2 = headerFactory.createHeader("Accept-Contact", acceptContactValue2);
			request.addHeader(acceptContactHeader);
			request.addHeader(acceptContactHeader2);
    

			AcceptHeader acceprheader = headerFactory.createAcceptHeader("application/sdp", "vnd.3gpp.mcdata-info+xml");
			sipRequest.setHeader((Header)acceprheader);
	
			sipRequest.setHeader(headerFactory.createHeader("P-Preferred-Service", "urn:urn-7:3gpp-service.ims.icsi.mcdata.fd"));
			Supported supported = new Supported();
			supported.setOptionTag("timer");
			sipRequest.setHeader((Header)supported);
	    
	    
			SIPClientTransaction transaction = (SIPClientTransaction)sipProvider.getNewClientTransaction(sipRequest);
			Dialog dialog = sipProvider.getNewDialog(transaction);   // 之後送 ACK / BYE 需要
			long sessionId = System.currentTimeMillis();
	
			Content mcdatainfoContent = InviteMcdatainfocContent(groupname+ "@" + RemoteIp ,type, "fd");
			Content sdpContent = createMsrpRequestSDPContent(sessionId, callIdHeader.toString());
	
	    
			List<Content> contents = new ArrayList<>();
			contents.add(mcdatainfoContent);
			boolean fdIsGroup = "group".equals(type);
		    String conversationid = conversation(fdIsGroup, fdIsGroup ? groupname : receiver).id;
//		    this.session.logFDBegin2(conversationid);	    
			Content signallingContent = MessageDatasignallingcontent_fd(conversationid, serverfileurl+fileName, true, true, messageId);
			if(type.equals("one")) {
				Content resourceListContent = createResourceListmsrpContent("sip:" + receiver + "@" + sipServer);
				contents.add(resourceListContent);
			}
			contents.add(signallingContent);
			
			 // 将SDP内容添加到内容列表
			contents.add(sdpContent);
	
			setMutiPartContents((Request)sipRequest, contents);
//			System.out.println("[request"+sipRequest);
			this.inviteTransaction = (ClientTransaction)transaction;
			dialog.sendRequest(transaction);
			return msrp;
		} catch (Exception e) {
			if (msrp != null) {
				msrp.fail("invite_error:" + e.getMessage());
			}
			throw e;
		}
	}	
	
	
	private Content createMsrpRequestSDPContent(long sessionId, String Call) throws ParseException, SocketException, UnknownHostException, InternalErrorException {

		String contenttype = "message";
		String sdpData = "v=0\r\n" +
				"o=- " + sessionId + " 1 IN IP4 " + RemoteIp + "\r\n" +
				"s= -\r\n" +
				"c=IN IP4 " + RemoteIp + "\r\n" +
				"t=0 0\r\n" +
//				"m="+contenttype+" "+parts[2]+" TCP/MSRP *\r\n" + 
//				"a=path:"+msrpuri+"\r\n"+
				"a=sendonly\r\n"+
				"a=accept-types:application/vnd.3gpp.mcdata-signalling application/vnd.3gpp.mcdata-payload\r\n"+
				"a=setup:active\r\n";     
      return createContent(sdpData, "application", "sdp", null); //}
  }

	/** 舊方法，沒有呼叫端。 */
	public void startsdscal() {

	    // Thread 1: success rate monitor
	    Thread monitorThread = new Thread(() -> {
	        while (true) {
	            try {
	                double sr = calculateSuccessRate(10000); // 10s window
//	                System.out.println("[sr]"+sr);
	                if (sr < 0.95) {
	                    systemMode = "MEDIA_PLANE";
	                } else if (sr > 0.98) {
	                    systemMode = "SIGNALLING_PLANE";
	                }

	                Thread.sleep(2000); // 每 1 秒更新一次
	            } catch (InterruptedException e) {
	                break;
	            }
	        }
	    });

	    // Thread 2: cleanup thread
	    Thread cleanupThread = new Thread(() -> {
	        while (true) {
	            try {
	                cleanup(10000);
	                Thread.sleep(5000); // 每 5 秒清一次
	            } catch (InterruptedException e) {
	                break;
	            }
	        }
	    });

	    monitorThread.setDaemon(true);
	    cleanupThread.setDaemon(true);

	    monitorThread.start();
	    cleanupThread.start();
	}

	int receivedSdsCount() {
		return receivedMessageCount.get();
	}

	public void printsessioncountsignalling() {
		// TODO Auto-generated method stub
		System.out.println("[receivesigmessagecount]"+ receivedMessageCount);
	}
  
	 
}
