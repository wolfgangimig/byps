package byps.test.servlet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import byps.RemoteException;
import byps.http.HRequestContext;
import byps.http.HThreadRequestContext;
import byps.test.api.remote.BSkeleton_RemoteProcessingEx;

public class MyRemoteProcessingEx extends BSkeleton_RemoteProcessingEx {
  
  private static final Logger log = LoggerFactory.getLogger(MyRemoteProcessingEx.class);

  @Override
  public boolean getValueAfterProcessingExceptions(int sleepSeconds) throws RemoteException {
    try {
      Thread.sleep((long) sleepSeconds * 1000L);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RemoteException(e.toString());
    }
    return true;
  }
  
  @Override
  public String getClientIp() throws RemoteException {
    // BYPS-98: Check that the client IP address is available in the server method.
    HRequestContext rctxt = HThreadRequestContext.get();
    log.info("rctxt={}", rctxt);
    return rctxt.getRequest().getRemoteAddr();
  }

}
