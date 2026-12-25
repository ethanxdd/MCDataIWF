package org.nycu.mc.iwf.Session;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Timer;
import java.util.TimerTask;


/**
 * 保持連線：從一個 UDP socket 每 20 秒送一個空封包，每通通話的 RTP 與 RTCP 各用一個。
 * server 超過 90 秒沒收到會把成員移出通話，所以暫時性的送出失敗不會停止，只有 socket 關閉才停。
 */
public class MeaninglessSender{
	
    private Timer timer;///
    private long timePeriod;
    private String remoteIp;
    private int remotePort;
    private DatagramSocket udpSocket;
    private String tag;
    private boolean isStarted;
   
    public MeaninglessSender(DatagramSocket udpSocket, String remoteIp, int remotePort) {
    	System.out.println("----------------new meaninglesssender");
    	this.udpSocket = udpSocket;
    	this.remoteIp = remoteIp;
    	this.remotePort = remotePort;
	    init();
    }
   
    private void init() {
    	this.isStarted = false;
    	this.timePeriod = 20000L;
    	this.tag = null;
    }
   
	 public synchronized void start() {
		 if (!this.isStarted) {
			 this.timer = new Timer("McpttKeepAlive", true);
			 this.timer.schedule(new SenderTimerTask(), 0L, this.timePeriod);
			 this.isStarted = true;
		 } 
	 }
  
	 public synchronized void stop() {
		 if (this.isStarted) {
			 this.isStarted = false;
			 this.timer.cancel();
			 this.timer = null;
		 } 
	 }
  
	 public void setTag(String tag) {
		 this.tag = tag;
	 }
  
	 public long getTimePeriod() {
		 return this.timePeriod;
	 }
 
	 public void setTimePeriod(long timePeriod) {
		 this.timePeriod = timePeriod;
	 }
 
	 private class SenderTimerTask extends TimerTask {
		 public void run() {
			 DatagramPacket packet = new DatagramPacket(new byte[0], 0);
	   
			 try {
				 packet.setAddress(InetAddress.getByName(MeaninglessSender.this.remoteIp));
				 packet.setPort(MeaninglessSender.this.remotePort);
				 MeaninglessSender.this.udpSocket.send(packet);
			 } catch (UnknownHostException e) {
				 e.printStackTrace();
			 } catch (IOException e) {
				 if (MeaninglessSender.this.udpSocket.isClosed()) {   // 通話結束時會關閉 socket，屬正常
					 MeaninglessSender.this.stop();
				 } else {
					 // 網路暫時不通：下一個週期再送。停掉的話網路恢復後 server 會因 90 秒沒收到封包而移出通話
					 System.err.println("[MCPTT] keep-alive failed: " + e);
				 }
			 } 
		 }
		 
		 private SenderTimerTask() {}
	 }

	 public void printInfo() {}
}