package mcdataservice;

/** 舊程式，目前沒有使用。MSRP 封包解析使用 MsrpStreamParser。 */
public class MsrpFrame {
	 public final byte[] headerBytes;
   public final byte[] bodyBytes;
   public final byte[] delimiterBytes;

   public MsrpFrame(byte[] headerBytes, byte[] bodyBytes, byte[] delimiterBytes) {
       this.headerBytes = headerBytes;
       this.bodyBytes = bodyBytes;
       this.delimiterBytes = delimiterBytes;
   }
}
