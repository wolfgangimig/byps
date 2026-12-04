package byps.test;

/* USE THIS FILE ACCORDING TO THE COPYRIGHT RULES IN LICENSE.TXT WHICH IS PART OF THE SOURCE CODE PACKAGE */
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import byps.RemoteException;
import byps.http.HConstants;
import byps.http.HWireClient;
import byps.test.api.BClient_Testser;
import byps.test.api.prim.PrimitiveTypes;

/**
 * Tests for interface functions with primitive types.
 * Same tests as in {@link TestRemotePrimitiveTypes}, but all functions are 
 * called via the REST API described in bypstest-ser/res/openapi.json:
 * POST [url]/rest/RemotePrimitiveTypes/[function] with a JSON body.
 * 
 * This test requires the webapp bypstest-srv to be started. 
 */
public class TestRemotePrimitiveTypesRest {

  private static final String INTERFACE = "RemotePrimitiveTypes";

  private final Logger log = LoggerFactory.getLogger(TestRemotePrimitiveTypesRest.class);
  private final Gson gson = new Gson();
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(60)).build();

  /**
   * A BYPS client is only used to open an authenticated HTTP session. 
   * The session cookie is sent with each REST request.
   */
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

  // ---------------------------------------------------------------------------
  // REST helpers
  // ---------------------------------------------------------------------------

  private HttpRequest buildRequest(String function, JsonObject params) {
    return HttpRequest.newBuilder(URI.create(TestUtilsHttp.url + "/rest/" + INTERFACE + "/" + function))
        .timeout(Duration.ofSeconds(60))
        .header("Content-Type", "application/json; charset=UTF-8")
        .header("Accept", "application/json")
        .header("Cookie", sessionCookie)
        .POST(HttpRequest.BodyPublishers.ofString(params != null ? params.toString() : "{}", StandardCharsets.UTF_8))
        .build();
  }

  private JsonObject parseResponse(String function, HttpResponse<String> resp) {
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

  /**
   * Invoke function and return the response object.
   */
  private JsonObject call(String function, JsonObject params) throws RemoteException {
    try {
      HttpResponse<String> resp = http.send(buildRequest(function, params), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      return parseResponse(function, resp);
    }
    catch (IOException e) {
      throw new RemoteException(e.toString(), e);
    }
    catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RemoteException(e.toString(), e);
    }
  }

  private JsonElement callGet(String function) throws RemoteException {
    JsonObject res = call(function, null);
    JsonElement el = res.get("result");
    return el != null ? el : JsonNull.INSTANCE;
  }

  private static JsonObject params(String name, Object value) {
    JsonObject p = new JsonObject();
    if (value instanceof Boolean) p.addProperty(name, (Boolean) value);
    else if (value instanceof Character) p.addProperty(name, (Character) value);
    else if (value instanceof Number) p.addProperty(name, (Number) value);
    else if (value instanceof String) p.addProperty(name, (String) value);
    else if (value instanceof JsonElement) p.add(name, (JsonElement) value);
    return p;
  }

  private void set(String function, Object value) throws RemoteException {
    call(function, params("v", value));
  }

  private JsonElement toJson(Object obj) {
    return gson.toJsonTree(obj);
  }

  // Getters
  private boolean getBool() throws RemoteException { return callGet("getBool").getAsBoolean(); }
  private byte getByte() throws RemoteException { return callGet("getByte").getAsByte(); }
  private char getChar() throws RemoteException {
    // char is transferred as string by Gson, but accept a number as well (see openapi.json).
    var el = callGet("getChar").getAsJsonPrimitive();
    return el.isNumber() ? (char) el.getAsInt() : el.getAsString().charAt(0);
  }
  private short getShort() throws RemoteException { return callGet("getShort").getAsShort(); }
  private int getInt() throws RemoteException { return callGet("getInt").getAsInt(); }
  private long getLong() throws RemoteException { return callGet("getLong").getAsLong(); }
  private float getFloat() throws RemoteException { return callGet("getFloat").getAsFloat(); }
  private double getDouble() throws RemoteException { return callGet("getDouble").getAsDouble(); }
  private String getString() throws RemoteException {
    JsonElement el = callGet("getString");
    return el.isJsonNull() ? null : el.getAsString();
  }
  private PrimitiveTypes getPrimitiveTypes() throws RemoteException {
    JsonElement el = callGet("getPrimitiveTypes");
    return el.isJsonNull() ? null : gson.fromJson(el, PrimitiveTypes.class);
  }
  private PrimitiveTypes getObjectAsPrimitiveTypes() throws RemoteException {
    JsonElement el = callGet("getObject");
    return el.isJsonNull() ? null : gson.fromJson(el, PrimitiveTypes.class);
  }
  private List<String> getStringsWithSpecialChars() throws RemoteException {
    JsonArray arr = callGet("getStringsWithSpecialChars").getAsJsonArray();
    List<String> ret = new ArrayList<>();
    arr.forEach(e -> ret.add(e.getAsString()));
    return ret;
  }

  // ---------------------------------------------------------------------------
  // Tests
  // ---------------------------------------------------------------------------

  /**
   * The REST API does not support deferred loading of class members.
   * Test the function that provides the deferred value.
   */
  @Test
  public void testLazyLoadMember() throws RemoteException {
    log.info("testLazyLoadMember(");

    int value = 4455;
    set("setInt", value);

    JsonObject p = new JsonObject();
    p.addProperty("param1", 123);
    p.addProperty("param2", "abc");
    int valueR = call("getDeferredValueFromServer", p).get("result").getAsInt();

    TestUtils.assertEquals(log, "deferredValue", value, valueR);

    log.info(")testLazyLoadMember");
  }

  @Test
  public void testRemotePrimitiveTypes() throws RemoteException {
    log.info("testRemotePrimitiveTypes(");

    set("setBool", true);
    TestUtils.assertEquals(log, "bool", true, getBool());
    set("setBool", false);
    TestUtils.assertEquals(log, "bool", false, getBool());
    set("setByte", (byte) 11);
    TestUtils.assertEquals(log, "byte", (byte) 11, getByte());
    set("setChar", '€');
    TestUtils.assertEquals(log, "char", '€', getChar());
    set("setShort", (short) 1234);
    TestUtils.assertEquals(log, "short", (short) 1234, getShort());
    set("setInt", 5678);
    TestUtils.assertEquals(log, "int", 5678, getInt());
    set("setLong", "890"); // 64-bit integers are transferred as strings
    TestUtils.assertEquals(log, "long", 890L, getLong());
    set("setFloat", 1.2f);
    TestUtils.assertEquals(log, "float", 1.2f, getFloat());
    set("setDouble", 1.8);
    TestUtils.assertEquals(log, "double", 1.8, getDouble());
    set("setString", "ABC");
    TestUtils.assertEquals(log, "String", "ABC", getString());

    PrimitiveTypes pt = TestUtils.createObjectPrimitiveTypes();
    set("setPrimitiveTypes", toJson(pt));
    TestUtils.assertEquals(log, "PrimitiveTypes", pt, getPrimitiveTypes());

    log.info(")testRemotePrimitiveTypes");
  }

  @Test
  public void testReadStringWithSpecialChars() throws RemoteException {
    log.info("testReadStringWithSpecialChars(");

    List<String> strs = getStringsWithSpecialChars();
    String[] strsE = PrimitiveTypes.STRING_WITH_SPECIAL_CHARS.split("-");

    TestUtils.assertEquals(log, "Number of strings", strsE.length, strs.size());
    for (int i = 0; i < strsE.length; i++) {
      TestUtils.assertEquals(log, "Special chars", strsE[i], strs.get(i));
    }

    log.info(")testReadStringWithSpecialChars");
  }

  @Test
  public void testRemotePrimitvieTypesSendAsObjectType() throws RemoteException {
    log.info("testRemotePrimitvieTypesSendAsObjectType(");

    PrimitiveTypes pt = TestUtils.createObjectPrimitiveTypes();
    set("setObject", toJson(pt));
    TestUtils.assertEquals(log, "Object", pt, getObjectAsPrimitiveTypes());

    log.info(")testRemotePrimitvieTypesSendAsObjectType");
  }

  @Test
  public void testRemotePrimitiveTypesSendAll() throws RemoteException {
    log.info("testRemotePrimitiveTypesSendAll(");

    PrimitiveTypes pt = TestUtils.createObjectPrimitiveTypes();
    PrimitiveTypes pt2 = TestUtils.createObjectPrimitiveTypes();

    JsonObject p = new JsonObject();
    p.addProperty("b", true);
    p.addProperty("c", "Q");
    p.addProperty("s", (short) 34);
    p.addProperty("i", 56);
    p.addProperty("l", "45");
    p.addProperty("f", 7.4f);
    p.addProperty("d", 9.8);
    p.addProperty("str", "23");
    p.add("pt", toJson(pt));
    p.add("o", toJson(pt2));
    call("sendAllTypes", p);

    TestUtils.assertEquals(log, "bool", true, getBool());
    TestUtils.assertEquals(log, "char", 'Q', getChar());
    TestUtils.assertEquals(log, "short", (short) 34, getShort());
    TestUtils.assertEquals(log, "int", 56, getInt());
    TestUtils.assertEquals(log, "long", 45L, getLong());
    TestUtils.assertEquals(log, "float", 7.4f, getFloat());
    TestUtils.assertEquals(log, "double", 9.8, getDouble());
    TestUtils.assertEquals(log, "String", "23", getString());
    TestUtils.assertEquals(log, "PrimtitiveTypes", pt, getPrimitiveTypes());
    TestUtils.assertEquals(log, "Object", pt2, getObjectAsPrimitiveTypes());

    log.info(")testRemotePrimitiveTypesSendAll");
  }

  /**
   * JSON has no object identity. Both members are sent as separate (equal) objects.
   */
  @Test
  public void testPrimitiveTypesReferenceToOtherObject() throws RemoteException {
    log.info("testPrimitiveTypesReferenceToOtherObject(");

    PrimitiveTypes obj1 = new PrimitiveTypes();
    obj1.intVal = 123;
    obj1.objVal = obj1.objVal2 = new PrimitiveTypes();

    set("setPrimitiveTypes", toJson(obj1));
    PrimitiveTypes objR = getPrimitiveTypes();

    TestUtils.assertEquals(log, "intVal", obj1.intVal, objR.intVal);
    TestUtils.assertTrue(log, "objVal != null", objR.objVal != null);
    TestUtils.assertTrue(log, "objVal2 != null", objR.objVal2 != null);

    log.info(")testPrimitiveTypesReferenceToOtherObject");
  }

  /**
   * Tests asynchronous invocation.
   */
  @Test
  public void testRemoteAsync() throws Exception {
    log.info("testRemoteAsync(");

    CompletableFuture<Boolean> future = http
        .sendAsync(buildRequest("setBool", params("v", true)), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        .thenCompose(resp -> {
          parseResponse("setBool", resp);
          return http.sendAsync(buildRequest("getBool", null), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        })
        .thenApply(resp -> parseResponse("getBool", resp).get("result").getAsBoolean());

    boolean ret = future.get(10, TimeUnit.SECONDS);
    TestUtils.assertEquals(log, "wrong bool", true, ret);

    log.info(")testRemoteAsync");
  }

  /**
   * Tests asynchronous invocation without evaluating the result.
   */
  @Test
  public void testRemoteAsyncNull() throws Exception {
    log.info("testRemoteAsyncNull(");

    http.sendAsync(buildRequest("setBool", params("v", true)), HttpResponse.BodyHandlers.discarding());
    Thread.sleep(1000);

    log.info(")testRemoteAsyncNull");
  }

}
