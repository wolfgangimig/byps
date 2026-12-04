package byps.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import byps.RemoteException;
import byps.http.HConstants;
import byps.http.HWireClient;
import byps.test.api.BClient_Testser;

/**
 * Tests for RemoteProcessingEx, called via the REST API:
 * POST [url]/rest/RemoteProcessingEx/[function] with a JSON body.
 * 
 * This test requires the webapp bypstest-srv to be started.
 * BYPS-98: Provide request object as ThreadLocal variable in REST requests, e.g. to check the client IP inside the method.
 */
public class TestRemoteProcessingExRest {

  private static final String INTERFACE = "RemoteProcessingEx";

  private final Logger log = LoggerFactory.getLogger(TestRemoteProcessingExRest.class);
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(60)).build();

  private BClient_Testser client;
  private String sessionCookie;

  @Before
  public void setUp() throws RemoteException {
    client = TestUtilsHttp.createClient(0);
    HWireClient wire = (HWireClient) client.getTransport().getWire();
    sessionCookie = HConstants.HTTP_COOKIE_JSESSIONID + "=" + wire.getHttpCookie(HConstants.HTTP_COOKIE_JSESSIONID).getValue();
  }

  @After
  public void tearDown() {
    if (client != null) {
      client.done();
    }
  }

  private JsonObject call(String function, JsonObject params) throws RemoteException {
    HttpRequest req = HttpRequest.newBuilder(URI.create(TestUtilsHttp.url + "/rest/" + INTERFACE + "/" + function))
        .timeout(Duration.ofSeconds(60))
        .header("Content-Type", "application/json; charset=UTF-8")
        .header("Accept", "application/json")
        .header("Cookie", sessionCookie)
        .POST(HttpRequest.BodyPublishers.ofString(params != null ? params.toString() : "{}", StandardCharsets.UTF_8))
        .build();
    try {
      HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (resp.statusCode() != 200) {
        throw new IllegalStateException("REST call " + function + " failed, HTTP status=" + resp.statusCode());
      }
      String body = resp.body();
      JsonObject obj = (body == null || body.isEmpty()) ? new JsonObject() : JsonParser.parseString(body).getAsJsonObject();
      if (obj.has("exception")) {
        throw new IllegalStateException("REST call " + function + " failed: " + obj.get("exception").getAsString());
      }
      return obj;
    }
    catch (IOException e) {
      throw new RemoteException(e.toString(), e);
    }
    catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RemoteException(e.toString(), e);
    }
  }

  @Test
  public void testGetClientIp() throws RemoteException {
    log.info("testGetClientIp(");

    JsonObject res = call("getClientIp", null);
    JsonElement el = res.get("result");
    assertNotNull("result", el);
    String clientIp = el.isJsonNull() ? null : el.getAsString();
    log.info("clientIp=" + clientIp);
    assertNotNull("clientIp", clientIp);
    assertFalse("clientIp is empty", clientIp.isEmpty());

    log.info(")testGetClientIp");
  }
}
